package com.example.data.supabase.repositories

import com.example.data.repository.DataError
import com.example.data.repository.DataResult
import com.example.data.repository.NotificationRepository
import com.example.data.supabase.SupabaseRestClient
import com.example.data.supabase.repositories.SupabaseMappers.toNotification
import com.example.domain.model.AppNotification
import org.json.JSONObject

private const val TABLE_NOTIFICATIONS = "notifications"

/** Supabase PostgreSQL repository for `public.notifications`. */
class SupabaseNotificationRepository(
    private val client: SupabaseRestClient
) : NotificationRepository {

    override suspend fun getNotifications(userId: String): DataResult<List<AppNotification>> {
        if (userId.isBlank()) {
            return DataResult.Error(DataError.Validation("User ID is required."))
        }
        return client.getArray(
            table = TABLE_NOTIFICATIONS,
            queryParams = listOf(
                "user_id" to "eq.$userId",
                "type" to "neq.PROFILE_META",
                "select" to "*",
                "order" to "created_at.desc",
                "limit" to "50"
            )
        ).map { arr ->
            (0 until arr.length())
                .map { arr.getJSONObject(it).toNotification() }
                .filterNot { it.type.equals("PROFILE_META", ignoreCase = true) }
        }
    }

    override suspend fun markAsRead(notificationId: String): DataResult<Unit> {
        if (notificationId.isBlank()) {
            return DataResult.Error(DataError.Validation("Notification ID is required."))
        }
        return client.patch(
            table = TABLE_NOTIFICATIONS,
            queryParams = listOf("id" to "eq.$notificationId"),
            payload = JSONObject().put("is_read", true)
        )
    }
}
