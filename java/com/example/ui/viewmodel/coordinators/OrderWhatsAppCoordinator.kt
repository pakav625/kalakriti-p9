package com.example.ui.viewmodel.coordinators

import com.example.domain.model.AppNotification
import com.example.domain.model.OrderRequest
import com.example.domain.model.OrderStatus

/**
 * Pure coordinator handling order merge precedence across legacy and Phase 2 Supabase schemas
 * and reconciling seller/buyer in-app notifications with synced orders.
 */
object OrderWhatsAppCoordinator {

    fun mergeOrders(
        local: List<OrderRequest>,
        remote: List<OrderRequest>
    ): List<OrderRequest> {
        val remoteIds = remote.map { it.id }.toSet()
        val unsyncedLocal = local.filter { it.id !in remoteIds }
        return remote.map { r ->
            val l = local.firstOrNull { it.id == r.id }
            val bestSubtotal = when {
                r.subtotalInr > 0.0 -> r.subtotalInr
                (l?.subtotalInr ?: 0.0) > 0.0 -> l!!.subtotalInr
                else -> r.unitPriceInr * r.quantity.coerceAtLeast(1)
            }
            val bestShipping = if (r.orderReference.isNotBlank() || l == null) r.shippingInr else l.shippingInr
            val bestGrandTotal = when {
                r.grandTotalInr > 0.0 -> r.grandTotalInr
                (l?.grandTotalInr ?: 0.0) > 0.0 -> l!!.grandTotalInr
                else -> r.totalPriceInr
            }
            r.copy(
                productImageResId = r.productImageResId ?: l?.productImageResId,
                productImageUri = r.productImageUri ?: l?.productImageUri,
                hasReview = r.hasReview || (l?.hasReview == true),
                buyerAvatarUrl = r.buyerAvatarUrl ?: l?.buyerAvatarUrl,
                sellerAvatarUrl = r.sellerAvatarUrl ?: l?.sellerAvatarUrl,
                orderReference = r.orderReference.ifBlank { l?.orderReference.orEmpty() },
                subtotalInr = bestSubtotal,
                shippingInr = bestShipping,
                grandTotalInr = bestGrandTotal,
                totalPriceInr = bestGrandTotal,
                buyerPhone = r.buyerPhone.ifBlank { l?.buyerPhone.orEmpty() },
                sellerPhone = r.sellerPhone.ifBlank { l?.sellerPhone.orEmpty() }
            )
        } + unsyncedLocal
    }

    /**
     * Reconciles remote `public.notifications` rows with active [orders] so the seller's bell
     * sheet and buyer status alerts never stay empty when orders arrive through the live
     * `enquiries` bridge (which does not fire `orders` DB triggers).
     */
    fun reconcileNotificationsWithOrders(
        userId: String,
        orders: List<OrderRequest>,
        remoteNotifications: List<AppNotification>,
        readNotificationIds: Set<String>
    ): List<AppNotification> {
        if (userId.isBlank()) return emptyList()
        val realRemote = remoteNotifications
            .filterNot { it.type.equals("PROFILE_META", ignoreCase = true) }
            .map { notif ->
                if (notif.id in readNotificationIds) notif.copy(isRead = true) else notif
            }

        val synthesized = buildList {
            orders.forEach { order ->
                if (order.sellerId == userId) {
                    val hasServerSellerAlert = realRemote.any {
                        it.referenceId == order.id &&
                            (it.type.equals("ORDER", ignoreCase = true) ||
                                it.title.contains("Order", ignoreCase = true))
                    }
                    if (!hasServerSellerAlert) {
                        val notifId = "order_notif_${order.id}"
                        val isCancelled = order.status == OrderStatus.CANCELLED
                        add(
                            AppNotification(
                                id = notifId,
                                userId = userId,
                                title = if (isCancelled) "Order Cancelled" else "New Order Request",
                                body = if (isCancelled) {
                                    "Order ${order.displayReference} for \"${order.productTitle}\" was cancelled."
                                } else {
                                    "Buyer ${order.buyerName.ifBlank { "Kalakriti Buyer" }} placed order ${order.displayReference} for \"${order.productTitle}\" (Qty: ${order.quantity})."
                                },
                                type = "ORDER",
                                referenceId = order.id,
                                isRead = notifId in readNotificationIds || order.status == OrderStatus.DELIVERED,
                                createdAtLabel = order.createdAtLabel.ifBlank { "Just now" }
                            )
                        )
                    }
                } else if (order.buyerId == userId && order.status != OrderStatus.REQUESTED) {
                    val statusLabel = order.status.label
                    val hasServerStatusAlert = realRemote.any {
                        it.referenceId == order.id && it.title.contains(statusLabel, ignoreCase = true)
                    }
                    if (!hasServerStatusAlert) {
                        val notifId = "order_status_${order.id}_${order.status.name}"
                        add(
                            AppNotification(
                                id = notifId,
                                userId = userId,
                                title = "Order $statusLabel",
                                body = "Your order ${order.displayReference} for \"${order.productTitle}\" is now $statusLabel.",
                                type = "ORDER",
                                referenceId = order.id,
                                isRead = notifId in readNotificationIds,
                                createdAtLabel = order.updatedAtLabel.ifBlank { "Just now" }
                            )
                        )
                    }
                }
            }
        }

        return (synthesized + realRemote).distinctBy { it.id }
    }
}
