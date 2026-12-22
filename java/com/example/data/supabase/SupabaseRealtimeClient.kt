package com.example.data.supabase

import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

private const val TAG = "SupabaseRealtime"
private const val REALTIME_TOPIC = "realtime:public"
private const val HEARTBEAT_INTERVAL_MS = 25_000L
private const val MAX_RECONNECT_DELAY_MS = 30_000L

enum class RealtimeTable {
    MESSAGES,
    CONVERSATIONS,
    ENQUIRIES,
    ORDERS,
    NOTIFICATIONS;

    companion object {
        fun fromName(raw: String): RealtimeTable? = when (raw.lowercase()) {
            "messages" -> MESSAGES
            "conversations" -> CONVERSATIONS
            "enquiries" -> ENQUIRIES
            "orders" -> ORDERS
            "notifications" -> NOTIFICATIONS
            else -> null
        }
    }
}

sealed interface RealtimeEvent {
    data class RowChanged(
        val table: RealtimeTable,
        val eventType: String,
        val record: JSONObject?
    ) : RealtimeEvent
}

/**
 * Lightweight OkHttp WebSocket client speaking Supabase Realtime's Phoenix Channels protocol.
 * Subscribes to `postgres_changes` for `messages`, `conversations`, `enquiries`, and
 * `notifications`, authenticating with the active Firebase ID token (`access_token`).
 *
 * Security notes:
 * - Never logs access tokens, headers, or row payloads.
 * - Uses `wss://` strictly via [SupabaseConfig.buildRealtimeWebSocketUrl].
 * - Gracefully disconnects on sign-out and ViewModel clear.
 */
class SupabaseRealtimeClient(
    private val tokenProvider: SessionTokenProvider
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val refCounter = AtomicInteger(1)
    private val shouldStayConnected = AtomicBoolean(false)

    private var webSocket: WebSocket? = null
    private var heartbeatJob: Job? = null
    private var reconnectJob: Job? = null
    private var reconnectAttempts = 0

    private val _events = MutableSharedFlow<RealtimeEvent>(extraBufferCapacity = 32)
    val events: SharedFlow<RealtimeEvent> = _events.asSharedFlow()

    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    private val _isChannelJoined = MutableStateFlow(false)
    val isChannelJoined: StateFlow<Boolean> = _isChannelJoined.asStateFlow()

    fun connect() {
        if (!SupabaseConfig.isConfigured) return
        if (shouldStayConnected.getAndSet(true) && webSocket != null) return
        openSocket()
    }

    fun refreshAccessToken(newIdToken: String) {
        if (newIdToken.isBlank()) return
        val ws = webSocket ?: return
        val payload = JSONObject()
            .put("topic", REALTIME_TOPIC)
            .put("event", "access_token")
            .put("payload", JSONObject().put("access_token", newIdToken))
            .put("ref", refCounter.getAndIncrement().toString())
        ws.send(payload.toString())
    }

    fun disconnect() {
        shouldStayConnected.set(false)
        heartbeatJob?.cancel()
        heartbeatJob = null
        reconnectJob?.cancel()
        reconnectJob = null
        webSocket?.close(1000, "Signed out")
        webSocket = null
        _isConnected.value = false
        _isChannelJoined.value = false
        reconnectAttempts = 0
    }

    fun dispose() {
        disconnect()
        scope.cancel()
    }

    private fun openSocket() {
        if (!shouldStayConnected.get()) return
        val accessToken = tokenProvider.getAccessToken()
        if (accessToken.isNullOrBlank()) {
            Log.w(TAG, "Realtime connect skipped: missing Firebase ID token.")
            return
        }

        val wsUrl = runCatching { SupabaseConfig.buildRealtimeWebSocketUrl() }.getOrElse {
            Log.w(TAG, "Realtime URL unavailable; skipping live socket.")
            return
        }

        webSocket?.cancel()
        val request = Request.Builder()
            .url(wsUrl)
            .build()

        webSocket = SupabaseConfig.httpClient.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(ws: WebSocket, response: Response) {
                reconnectAttempts = 0
                _isConnected.value = true
                val latestToken = tokenProvider.getAccessToken().orEmpty()
                ws.send(buildJoinFrame(latestToken))
                startHeartbeat(ws)
            }

            override fun onMessage(ws: WebSocket, text: String) {
                val frameEvent = parseChannelStatus(text)
                when (frameEvent) {
                    ChannelStatusSignal.JOINED -> {
                        _isChannelJoined.value = true
                        _isConnected.value = true
                    }
                    ChannelStatusSignal.ERROR -> {
                        _isChannelJoined.value = false
                        Log.w(TAG, "Realtime channel rejected or errored; refreshing token and reconnecting.")
                        ws.close(1011, "Channel error")
                    }
                    null -> parseRealtimeFrame(text)?.let { _events.tryEmit(it) }
                }
            }

            override fun onClosing(ws: WebSocket, code: Int, reason: String) {
                _isConnected.value = false
                _isChannelJoined.value = false
                ws.close(1000, null)
            }

            override fun onClosed(ws: WebSocket, code: Int, reason: String) {
                _isConnected.value = false
                _isChannelJoined.value = false
                heartbeatJob?.cancel()
                if (webSocket === ws) webSocket = null
                scheduleReconnect()
            }

            override fun onFailure(ws: WebSocket, t: Throwable, response: Response?) {
                _isConnected.value = false
                _isChannelJoined.value = false
                heartbeatJob?.cancel()
                if (webSocket === ws) webSocket = null
                Log.w(TAG, "Realtime connection interrupted (${response?.code ?: "network"}). Will retry.")
                scheduleReconnect()
            }
        })
    }

    private fun startHeartbeat(ws: WebSocket) {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch {
            while (isActive && shouldStayConnected.get()) {
                delay(HEARTBEAT_INTERVAL_MS)
                val hb = JSONObject()
                    .put("topic", "phoenix")
                    .put("event", "heartbeat")
                    .put("payload", JSONObject())
                    .put("ref", refCounter.getAndIncrement().toString())
                ws.send(hb.toString())
            }
        }
    }

    private fun scheduleReconnect() {
        if (!shouldStayConnected.get()) return
        reconnectJob?.cancel()
        val delayMs = (2_000L shl reconnectAttempts.coerceAtMost(4))
            .coerceAtMost(MAX_RECONNECT_DELAY_MS)
        reconnectAttempts++
        reconnectJob = scope.launch {
            delay(delayMs)
            if (shouldStayConnected.get()) {
                // Attempt to refresh Firebase ID token before rejoining.
                tokenProvider.refreshAccessToken()
                openSocket()
            }
        }
    }

    internal fun buildJoinFrame(accessToken: String): String {
        val changes = JSONArray().apply {
            SupabaseConfig.REALTIME_TABLES.forEach { table ->
                put(
                    JSONObject()
                        .put("event", "*")
                        .put("schema", "public")
                        .put("table", table)
                )
            }
        }
        val config = JSONObject()
            .put("broadcast", JSONObject().put("self", false))
            .put("presence", JSONObject().put("key", ""))
            .put("postgres_changes", changes)
        val payload = JSONObject()
            .put("config", config)
            .apply {
                if (accessToken.isNotBlank()) put("access_token", accessToken)
            }
        return JSONObject()
            .put("topic", REALTIME_TOPIC)
            .put("event", "phx_join")
            .put("payload", payload)
            .put("ref", refCounter.getAndIncrement().toString())
            .toString()
    }

    enum class ChannelStatusSignal {
        JOINED,
        ERROR
    }

    companion object {
        /** Detects `phx_reply` join acknowledgements and `phx_error` frames without logging payloads. */
        fun parseChannelStatus(rawJson: String): ChannelStatusSignal? {
            if (rawJson.isBlank()) return null
            return runCatching {
                val json = JSONObject(rawJson)
                when (json.optString("event")) {
                    "phx_reply" -> {
                        val topic = json.optString("topic")
                        val status = json.optJSONObject("payload")?.optString("status")
                        when {
                            topic == REALTIME_TOPIC && status == "ok" -> ChannelStatusSignal.JOINED
                            topic == REALTIME_TOPIC && status == "error" -> ChannelStatusSignal.ERROR
                            else -> null
                        }
                    }
                    "phx_error" -> ChannelStatusSignal.ERROR
                    else -> null
                }
            }.getOrNull()
        }

        /** Parses a raw Supabase Realtime Phoenix JSON frame into a typed [RealtimeEvent], if relevant. */
        fun parseRealtimeFrame(rawJson: String): RealtimeEvent? {
            if (rawJson.isBlank()) return null
            return runCatching {
                val json = JSONObject(rawJson)
                if (json.optString("event") != "postgres_changes") return null
                val data = json.optJSONObject("payload")?.optJSONObject("data") ?: return null
                val table = RealtimeTable.fromName(data.optString("table")) ?: return null
                val eventType = data.optString("type", "").ifBlank { return null }
                val record = data.optJSONObject("record")?.takeIf { it.length() > 0 }
                    ?: data.optJSONObject("old_record")?.takeIf { it.length() > 0 }
                RealtimeEvent.RowChanged(
                    table = table,
                    eventType = eventType,
                    record = record
                )
            }.getOrNull()
        }
    }
}
