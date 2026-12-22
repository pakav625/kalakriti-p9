package com.example.data.supabase.repositories

import com.example.data.repository.AiAssistantRepository
import com.example.data.repository.CloudUrlPolicy
import com.example.data.repository.DataError
import com.example.data.repository.DataResult
import com.example.data.supabase.SupabaseRestClient
import com.example.data.supabase.repositories.SupabaseMappers.toAiChatMessage
import com.example.data.supabase.repositories.SupabaseMappers.toAiConversation
import com.example.data.supabase.repositories.SupabaseMappers.toAiMessageJson
import com.example.domain.model.AiChatMessage
import com.example.domain.model.AiConversation
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

private const val TABLE_AI_CONVERSATIONS = "ai_conversations"
private const val TABLE_AI_MESSAGES = "ai_messages"

/**
 * Supabase PostgreSQL repository for `public.ai_conversations` and `public.ai_messages`.
 * Backend RLS policies restrict all reads and writes to authenticated SELLER profiles.
 */
/**
 * ============================================================================
 * Kalakruti AI Assistant Repository
 * ============================================================================
 * Manages persistent storage and retrieval for seller-buyer AI interactions
 * using Supabase PostgreSQL (`public.ai_conversations` and `public.ai_messages`).
 *
 * Architecture & Security:
 * - Scoped strictly to authenticated artisanal sellers via Supabase RLS policies.
 * - Graceful local fallback handling if database tables are unprovisioned (PGRST205).
 * ============================================================================
 */
class SupabaseAiAssistantRepository(
    private val client: SupabaseRestClient
) : AiAssistantRepository {

    @Volatile
    private var remoteSchemaUnavailable: Boolean = false

    fun resetSchemaAvailability() {
        remoteSchemaUnavailable = false
    }

    private fun isMissingAiSchemaError(error: DataError): Boolean =
        error.serverErrorCode.equals("PGRST205", ignoreCase = true) ||
            (error.httpStatusCode == 404 && error.userMessage.contains("schema", ignoreCase = true))

    private fun missingSchemaResult(): DataResult.Error = DataResult.Error(
        DataError.Server(
            message = "Supabase AI tables are not yet provisioned (HTTP 404 PGRST205); using on-device persistence.",
            httpStatusCode = 404,
            serverErrorCode = "PGRST205"
        )
    )

    private fun <T> handleResult(res: DataResult<T>): DataResult<T> {
        if (res is DataResult.Error && isMissingAiSchemaError(res.error)) {
            remoteSchemaUnavailable = true
        }
        return res
    }

    override suspend fun getOrCreateConversation(userId: String): DataResult<AiConversation> {
        val cleanUid = userId.trim()
        if (cleanUid.isBlank()) {
            return DataResult.Error(DataError.Validation("User ID is required."))
        }
        if (remoteSchemaUnavailable) return missingSchemaResult()
        val existingRes = handleResult(
            client.getSingleOrNull(
                table = TABLE_AI_CONVERSATIONS,
                queryParams = listOf(
                    "user_id" to "eq.$cleanUid",
                    "select" to "*"
                )
            )
        )
        when (existingRes) {
            is DataResult.Error -> return existingRes
            is DataResult.Success -> {
                val row = existingRes.data
                if (row != null) {
                    return DataResult.Success(row.toAiConversation())
                }
            }
        }
        val payload = JSONObject()
            .put("id", UUID.randomUUID().toString())
            .put("user_id", cleanUid)
            .put("title", "Kalakriti AI")
            .put("last_message", "")
        return handleResult(
            client.upsertReturning(
                table = TABLE_AI_CONVERSATIONS,
                payload = payload,
                onConflict = "user_id"
            ).map { it.toAiConversation() }
        )
    }

    override suspend fun getMessages(conversationId: String): DataResult<List<AiChatMessage>> {
        if (remoteSchemaUnavailable) return missingSchemaResult()
        return handleResult(
            client.getArray(
                table = TABLE_AI_MESSAGES,
                queryParams = listOf(
                    "conversation_id" to "eq.$conversationId",
                    "select" to "*",
                    "order" to "created_at.asc"
                )
            ).map { arr -> (0 until arr.length()).map { arr.getJSONObject(it).toAiChatMessage() } }
        )
    }

    override suspend fun saveMessage(message: AiChatMessage): DataResult<AiChatMessage> {
        val trimmed = message.content.trim()
        val cloudImage = CloudUrlPolicy.sanitizeForCloud(message.imageUri)
        if (trimmed.isBlank() && cloudImage == null) {
            return DataResult.Error(DataError.Validation("AI message cannot be empty."))
        }
        if (remoteSchemaUnavailable) return missingSchemaResult()
        return handleResult(
            client.insertReturning(
                table = TABLE_AI_MESSAGES,
                payload = message.toAiMessageJson()
            ).map { it.toAiChatMessage() }
        )
    }

    override suspend fun updateConversationPreview(
        conversationId: String,
        lastMessage: String
    ): DataResult<Unit> {
        if (remoteSchemaUnavailable) return missingSchemaResult()
        val nowIso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.format(Date())
        val patch = JSONObject()
            .put("last_message", lastMessage.trim().take(180))
            .put("last_message_at", nowIso)
        return handleResult(
            client.patch(
                table = TABLE_AI_CONVERSATIONS,
                queryParams = listOf("id" to "eq.$conversationId"),
                payload = patch
            )
        )
    }

    override suspend fun clearConversation(
        conversationId: String,
        userId: String
    ): DataResult<Unit> {
        if (remoteSchemaUnavailable) return missingSchemaResult()
        val delRes = handleResult(
            client.delete(
                table = TABLE_AI_MESSAGES,
                queryParams = listOf(
                    "conversation_id" to "eq.$conversationId",
                    "user_id" to "eq.$userId"
                )
            )
        )
        if (delRes is DataResult.Error) return delRes
        return handleResult(
            client.patch(
                table = TABLE_AI_CONVERSATIONS,
                queryParams = listOf(
                    "id" to "eq.$conversationId",
                    "user_id" to "eq.$userId"
                ),
                payload = JSONObject().put("last_message", "")
            )
        )
    }
}
