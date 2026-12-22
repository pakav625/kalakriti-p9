package com.example.data.supabase

import android.util.Log
import com.example.data.repository.DataError
import com.example.data.repository.DataResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

private const val TAG = "SupabaseRestClient"
private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
private val OPTIONAL_EXTENSION_TABLES = setOf("ai_conversations", "ai_messages", "orders", "product_reviews")

/**
 * Provides the active Supabase Bearer JWT and supports a single transparent
 * refresh attempt when PostgREST responds with HTTP 401.
 */
interface SessionTokenProvider {
    fun getAccessToken(): String?
    suspend fun ensureAccessToken(): String? = getAccessToken() ?: refreshAccessToken()
    suspend fun refreshAccessToken(): String?
}

/**
 * Centralized PostgREST transport client for all Supabase PostgreSQL table repositories.
 * - Encodes every query parameter safely via OkHttp [HttpUrl.Builder].
 * - Attaches `apikey` and `Authorization: Bearer <jwt>` automatically so RLS applies.
 * - Never logs access tokens, refresh tokens, or request/response bodies.
 */
class SupabaseRestClient(
    private val tokenProvider: SessionTokenProvider
) {
    private fun tableUrl(
        table: String,
        queryParams: List<Pair<String, String>> = emptyList()
    ): HttpUrl {
        val safeTable = table.filter { it.isLetterOrDigit() || it == '_' }
        return "${SupabaseConfig.url}/rest/v1/$safeTable".toHttpUrl()
            .newBuilder()
            .apply {
                queryParams.forEach { (key, value) ->
                    addQueryParameter(key, value)
                }
            }
            .build()
    }

    suspend fun getArray(
        table: String,
        queryParams: List<Pair<String, String>> = emptyList(),
        requireAuth: Boolean = true
    ): DataResult<JSONArray> = executeJson(
        method = "GET",
        url = tableUrl(table, queryParams),
        body = null,
        prefer = null,
        requireAuth = requireAuth
    ).map { raw -> if (raw.isBlank()) JSONArray() else JSONArray(raw) }

    suspend fun getSingleOrNull(
        table: String,
        queryParams: List<Pair<String, String>>,
        requireAuth: Boolean = true
    ): DataResult<JSONObject?> = getArray(
        table = table,
        queryParams = queryParams + ("limit" to "1"),
        requireAuth = requireAuth
    ).map { arr -> if (arr.length() > 0) arr.getJSONObject(0) else null }

    suspend fun insertReturning(
        table: String,
        payload: JSONObject
    ): DataResult<JSONObject> = executeJson(
        method = "POST",
        url = tableUrl(table),
        body = payload,
        prefer = "return=representation",
        requireAuth = true
    ).map { raw -> JSONArray(raw).getJSONObject(0) }

    suspend fun insertIgnoreDuplicates(
        table: String,
        payload: JSONObject
    ): DataResult<Unit> = executeJson(
        method = "POST",
        url = tableUrl(table),
        body = payload,
        prefer = "resolution=ignore-duplicates",
        requireAuth = true
    ).map { }

    suspend fun upsertReturning(
        table: String,
        payload: JSONObject,
        onConflict: String = "id"
    ): DataResult<JSONObject> = executeJson(
        method = "POST",
        url = tableUrl(table, listOf("on_conflict" to onConflict)),
        body = payload,
        prefer = "resolution=merge-duplicates,return=representation",
        requireAuth = true
    ).map { raw -> JSONArray(raw).getJSONObject(0) }

    suspend fun patch(
        table: String,
        queryParams: List<Pair<String, String>>,
        payload: JSONObject
    ): DataResult<Unit> = executeJson(
        method = "PATCH",
        url = tableUrl(table, queryParams),
        body = payload,
        prefer = null,
        requireAuth = true
    ).map { }

    suspend fun patchReturning(
        table: String,
        queryParams: List<Pair<String, String>>,
        payload: JSONObject
    ): DataResult<JSONObject?> = executeJson(
        method = "PATCH",
        url = tableUrl(table, queryParams),
        body = payload,
        prefer = "return=representation",
        requireAuth = true
    ).map { raw ->
        val arr = if (raw.isBlank()) JSONArray() else JSONArray(raw)
        if (arr.length() > 0) arr.getJSONObject(0) else null
    }

    suspend fun delete(
        table: String,
        queryParams: List<Pair<String, String>>
    ): DataResult<Unit> = executeJson(
        method = "DELETE",
        url = tableUrl(table, queryParams),
        body = null,
        prefer = null,
        requireAuth = true
    ).map { }

    /**
     * Invokes a PostgREST RPC function under `/rest/v1/rpc/<functionName>` returning a scalar text or null.
     * Used for least-privilege helpers like `get_seller_whatsapp`.
     */
    suspend fun rpcScalarText(
        functionName: String,
        payload: JSONObject,
        requireAuth: Boolean = true
    ): DataResult<String?> {
        val safeFn = functionName.filter { it.isLetterOrDigit() || it == '_' }
        val url = "${SupabaseConfig.url}/rest/v1/rpc/$safeFn".toHttpUrl()
        return executeJson(
            method = "POST",
            url = url,
            body = payload,
            prefer = null,
            requireAuth = requireAuth
        ).map { raw ->
            val trimmed = raw.trim()
            when {
                trimmed.isEmpty() || trimmed.equals("null", ignoreCase = true) -> null
                trimmed.startsWith("\"") && trimmed.endsWith("\"") ->
                    runCatching { JSONArray("[$trimmed]").getString(0) }
                        .getOrElse { trimmed.trim('"') }
                        .trim()
                        .takeIf { it.isNotBlank() && it != "null" }
                else -> trimmed.takeIf { it.isNotBlank() && it != "null" }
            }
        }
    }

    @Volatile
    var knownJwtKeyMismatch: Boolean = false
        private set

    @Volatile
    var knownMissingSchema: Boolean = false
        private set

    /** Clears cached setup-failure flags so explicit user Retry re-tests live Supabase endpoints cleanly. */
    fun resetJwtKeyMismatchHint() {
        knownJwtKeyMismatch = false
        knownMissingSchema = false
    }

    private fun isJwtKeyConfigMismatch(serverCode: String, serverMessage: String): Boolean =
        serverCode.equals("PGRST301", ignoreCase = true) && (
            serverMessage.contains("No suitable key", ignoreCase = true) ||
                serverMessage.contains("wrong key type", ignoreCase = true) ||
                serverMessage.contains("JWKS", ignoreCase = true)
            )

    private fun isMissingSchemaError(httpCode: Int, serverCode: String, serverMessage: String): Boolean =
        httpCode == 404 && (
            serverCode.equals("PGRST205", ignoreCase = true) ||
                serverMessage.contains("schema cache", ignoreCase = true)
            )

    private fun isTablePermissionDenied(serverCode: String, serverMessage: String): Boolean =
        serverCode == "42501" && serverMessage.contains("permission denied", ignoreCase = true)

    private suspend fun executeJson(
        method: String,
        url: HttpUrl,
        body: JSONObject?,
        prefer: String?,
        requireAuth: Boolean,
        didRetryAfterRefresh: Boolean = false,
        forceAnonymous: Boolean = false
    ): DataResult<String> = withContext(Dispatchers.IO) {
        val useAuthHeader = !forceAnonymous && (requireAuth || !knownJwtKeyMismatch)
        val accessToken = if (useAuthHeader) tokenProvider.ensureAccessToken() else null
        if (requireAuth && accessToken.isNullOrBlank()) {
            return@withContext DataResult.Error(
                DataError.Unauthorized("Please sign in with Google to continue.")
            )
        }

        val reqBuilder = Request.Builder()
            .url(url)
            .header("apikey", SupabaseConfig.publishableKey)
        if (!accessToken.isNullOrBlank() && useAuthHeader) {
            reqBuilder.header("Authorization", "Bearer $accessToken")
        }
        if (!prefer.isNullOrBlank()) {
            reqBuilder.header("Prefer", prefer)
        }

        when (method) {
            "GET" -> reqBuilder.get()
            "DELETE" -> reqBuilder.delete()
            "POST" -> reqBuilder
                .header("Content-Type", "application/json")
                .post((body ?: JSONObject()).toString().toRequestBody(JSON_MEDIA_TYPE))
            "PATCH" -> reqBuilder
                .header("Content-Type", "application/json")
                .patch((body ?: JSONObject()).toString().toRequestBody(JSON_MEDIA_TYPE))
            else -> return@withContext DataResult.Error(
                DataError.Unknown("Unsupported HTTP method: $method")
            )
        }

        try {
            SupabaseConfig.httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (resp.isSuccessful) {
                    if (useAuthHeader && !accessToken.isNullOrBlank()) {
                        knownJwtKeyMismatch = false
                    }
                    knownMissingSchema = false
                    if (method != "GET") {
                        Log.d(TAG, "PostgREST $method ${url.encodedPath} succeeded with HTTP ${resp.code}")
                    }
                    return@withContext DataResult.Success(raw)
                }

                val serverCode = extractServerCode(raw)
                val serverMessage = extractServerMessage(raw)
                val tableName = url.pathSegments.lastOrNull().orEmpty()
                val isKeyMismatch = resp.code == 401 && isJwtKeyConfigMismatch(serverCode, serverMessage)
                if (isKeyMismatch) {
                    knownJwtKeyMismatch = true
                }
                val isMissingSchema = isMissingSchemaError(resp.code, serverCode, serverMessage)
                val isRpcCall = url.pathSegments.contains("rpc")
                val isMissingRpc = isRpcCall && (serverCode.equals("PGRST202", ignoreCase = true) || resp.code == 404)
                val isOptionalMissingTable = isMissingSchema && tableName in OPTIONAL_EXTENSION_TABLES
                if (isMissingSchema && !isOptionalMissingTable && !isMissingRpc) {
                    knownMissingSchema = true
                }

                // Public endpoints (e.g., categories & published products) should still load via apikey
                // even when Firebase Third-Party Auth hasn't been enabled in Supabase yet.
                if (resp.code == 401 && !requireAuth && !forceAnonymous && useAuthHeader) {
                    Log.w(
                        TAG,
                        "PostgREST $method ${url.encodedPath} rejected JWT (HTTP 401 $serverCode); retrying anonymously."
                    )
                    return@withContext executeJson(
                        method = method,
                        url = url,
                        body = body,
                        prefer = prefer,
                        requireAuth = false,
                        didRetryAfterRefresh = true,
                        forceAnonymous = true
                    )
                }

                // Only refresh the Firebase ID token for genuine token expiry, never for JWKS/key-type
                // mismatches or Postgres table GRANT errors (42501 "permission denied for table ...").
                val isPermissionDenied = isTablePermissionDenied(serverCode, serverMessage)
                if (resp.code == 401 && requireAuth && !didRetryAfterRefresh && !isKeyMismatch && !isPermissionDenied) {
                    val refreshed = tokenProvider.refreshAccessToken()
                    if (!refreshed.isNullOrBlank()) {
                        return@withContext executeJson(
                            method = method,
                            url = url,
                            body = body,
                            prefer = prefer,
                            requireAuth = true,
                            didRetryAfterRefresh = true,
                            forceAnonymous = false
                        )
                    }
                }

                val isRecoverableMissingColumn = (serverCode.equals("PGRST204", ignoreCase = true) || serverCode == "42703") &&
                    (tableName == "profiles" || tableName == "orders" || tableName == "products")
                if (isOptionalMissingTable) {
                    Log.w(
                        TAG,
                        "Optional table $tableName not yet provisioned in Supabase (HTTP ${resp.code}, code=${serverCode.ifBlank { "none" }}); using local persistence."
                    )
                } else if (isMissingRpc) {
                    Log.w(
                        TAG,
                        "RPC function $tableName not yet provisioned in Supabase (HTTP ${resp.code}, code=${serverCode.ifBlank { "none" }}); falling back."
                    )
                } else if (isRecoverableMissingColumn) {
                    Log.w(
                        TAG,
                        "Legacy schema detected on $tableName (HTTP ${resp.code}, code=$serverCode); retrying with legacy columns: ${serverMessage.take(180)}"
                    )
                } else {
                    Log.e(
                        TAG,
                        "PostgREST $method ${url.encodedPath} failed: HTTP ${resp.code}, code=${serverCode.ifBlank { "none" }}, msg=${serverMessage.take(180)}"
                    )
                }
                DataResult.Error(mapHttpError(resp.code, serverCode, serverMessage))
            }
        } catch (e: IOException) {
            Log.w(TAG, "Network failure during PostgREST $method ${url.encodedPath}: ${e.javaClass.simpleName} ${e.message}")
            DataResult.Error(DataError.Network(cause = e, serverErrorCode = e.javaClass.simpleName))
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected error during PostgREST $method ${url.encodedPath}", e)
            DataResult.Error(DataError.Unknown(cause = e))
        }
    }

    private fun extractServerCode(raw: String): String {
        if (raw.isBlank()) return ""
        return runCatching { JSONObject(raw).optString("code") }.getOrDefault("")
    }

    private fun extractServerMessage(raw: String): String {
        if (raw.isBlank()) return ""
        return runCatching {
            val json = JSONObject(raw)
            json.optString("message")
                .ifBlank { json.optString("hint") }
                .ifBlank { json.optString("error_description") }
        }.getOrDefault("")
    }

    private fun mapHttpError(code: Int, serverCode: String, serverMessage: String): DataError {
        val codeArg = serverCode.ifBlank { null }
        return when (code) {
            400, 422 -> DataError.Validation(
                message = serverMessage.ifBlank { "Please check the entered details and try again. (HTTP $code)" },
                httpStatusCode = code,
                serverErrorCode = codeArg
            )
            401 -> DataError.Unauthorized(
                message = when {
                    serverCode.equals("PGRST301", ignoreCase = true) ||
                        serverMessage.contains("JWT", ignoreCase = true) ||
                        serverMessage.contains("signature", ignoreCase = true) ||
                        serverMessage.contains("No suitable key", ignoreCase = true) ||
                        serverMessage.contains("wrong key type", ignoreCase = true) ->
                        "Enable Firebase Third-Party Auth (gen-lang-client-0784315203) in Supabase Dashboard (HTTP 401${codeArg?.let { " $it" }.orEmpty()}) and tap Retry."
                    isTablePermissionDenied(serverCode, serverMessage) ->
                        "Database table permissions missing (HTTP 401 42501). Run the latest supabase/schema.sql in Supabase SQL Editor and tap Retry."
                    else ->
                        serverMessage.ifBlank { "Your session expired (HTTP 401). Please sign in with Google again." }
                },
                httpStatusCode = 401,
                serverErrorCode = codeArg
            )
            403 -> DataError.Forbidden(
                message = serverMessage.ifBlank { "Access denied by security policy (HTTP 403)." },
                httpStatusCode = 403,
                serverErrorCode = codeArg
            )
            404 -> if (serverCode.equals("PGRST205", ignoreCase = true) ||
                serverMessage.contains("schema cache", ignoreCase = true)
            ) {
                DataError.Server(
                    message = "Supabase tables are missing (HTTP 404${codeArg?.let { " $it" }.orEmpty()}). Run supabase/schema.sql in your Supabase SQL Editor.",
                    httpStatusCode = 404,
                    serverErrorCode = codeArg
                )
            } else {
                DataError.NotFound(
                    message = serverMessage.ifBlank { "The requested record could not be found (HTTP 404)." },
                    httpStatusCode = 404,
                    serverErrorCode = codeArg
                )
            }
            409 -> DataError.Conflict(
                message = serverMessage.ifBlank { "A conflicting record already exists (HTTP 409)." },
                httpStatusCode = 409,
                serverErrorCode = codeArg
            )
            in 500..599 -> DataError.Server(
                message = serverMessage.ifBlank { "Supabase server error (HTTP $code). Please retry." },
                httpStatusCode = code,
                serverErrorCode = codeArg
            )
            else -> DataError.Unknown(
                message = serverMessage.ifBlank { "Request failed (HTTP $code)." },
                httpStatusCode = code,
                serverErrorCode = codeArg
            )
        }
    }
}
