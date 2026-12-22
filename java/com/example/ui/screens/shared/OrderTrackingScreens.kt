package com.example.ui.screens.shared

import androidx.activity.compose.BackHandler
import androidx.compose.ui.res.stringResource
import com.example.R
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForwardIos
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.RateReview
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import com.example.ui.components.GlassIconBadge
import com.example.ui.viewmodel.WhatsAppHandoffState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.domain.model.OrderRequest
import com.example.domain.model.OrderStatus
import com.example.domain.model.Product
import com.example.domain.model.UserRole
import com.example.ui.components.AvatarInitials
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.KalakrutiTopBar
import com.example.ui.components.PrimaryHeritageButton
import com.example.ui.components.ProductImageView
import com.example.ui.components.SecondaryHeritageButton
import com.example.ui.components.formatInr
import com.example.ui.screens.auth.heritageTextFieldColors
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.CardSurface
import com.example.ui.theme.DarkBrown
import com.example.ui.theme.DeepMaroon
import com.example.ui.theme.DeepMaroonSoft
import com.example.ui.theme.FrostedCardSurface
import com.example.ui.theme.FrostedHairline
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.HeritageGreen
import com.example.ui.theme.MutedBrown
import com.example.ui.theme.SandBeige
import com.example.ui.theme.WarmIvory

private enum class OrderListFilter(val label: String) {
    ALL("All"),
    PENDING("Pending"),
    DISPATCHED("Dispatched"),
    DELIVERED("Delivered"),
    CANCELLED("Cancelled")
}

@Composable
fun OrdersListScreen(
    orders: List<OrderRequest>,
    viewerRole: UserRole,
    onBack: () -> Unit,
    onOpenOrder: (OrderRequest) -> Unit,
    onSendSms: ((OrderRequest) -> Unit)? = null,
    onOpenWhatsApp: ((OrderRequest) -> Unit)? = null,
    onCallBuyer: ((OrderRequest) -> Unit)? = null,
    onRefresh: (() -> Unit)? = null,
    isRefreshing: Boolean = false,
    pendingSyncOrderIds: Set<String> = emptySet()
) {
    BackHandler(onBack = onBack)
    var activeFilter by remember { mutableStateOf(OrderListFilter.ALL) }
    var selectedOrderForAction by remember { mutableStateOf<OrderRequest?>(null) }

    val filtered = remember(orders, activeFilter) {
        when (activeFilter) {
            OrderListFilter.ALL -> orders
            OrderListFilter.PENDING -> orders.filter {
                it.status == OrderStatus.REQUESTED || it.status == OrderStatus.CONFIRMED || it.status == OrderStatus.PACKED
            }
            OrderListFilter.DISPATCHED -> orders.filter {
                it.status == OrderStatus.SHIPPED
            }
            OrderListFilter.DELIVERED -> orders.filter {
                it.status == OrderStatus.DELIVERED
            }
            OrderListFilter.CANCELLED -> orders.filter {
                it.status == OrderStatus.CANCELLED
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmIvory)
            .navigationBarsPadding()
    ) {
        KalakrutiTopBar(
            title = if (viewerRole == UserRole.SELLER) "Orders & Dispatch" else "My Orders",
            subtitle = "${orders.size} total ${if (orders.size == 1) "order" else "orders"}",
            onBack = onBack,
            actions = {
                if (onRefresh != null) {
                    IconButton(
                        onClick = onRefresh,
                        enabled = !isRefreshing,
                        modifier = Modifier.testTag("orders_refresh_button")
                    ) {
                        if (isRefreshing) {
                            CircularProgressIndicator(
                                color = DeepMaroon,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = "Refresh orders",
                                tint = DeepMaroon
                            )
                        }
                    }
                }
            }
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OrderListFilter.entries.forEach { tab ->
                val selected = activeFilter == tab
                FilterChip(
                    selected = selected,
                    onClick = { activeFilter = tab },
                    label = { Text(tab.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = DeepMaroon,
                        selectedLabelColor = Color.White
                    )
                )
            }
        }

        if (filtered.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.Outlined.ShoppingBag,
                title = "No orders here yet",
                message = if (viewerRole == UserRole.SELLER) {
                    "When buyers place an order request on your crafts, you can confirm, pack, and track shipping here."
                } else {
                    "Tap Request Order on any craft listing or convert an enquiry to track delivery step by step."
                },
                actionLabel = if (activeFilter != OrderListFilter.ALL) {
                    "Show All Orders"
                } else if (onRefresh != null) {
                    "Refresh Orders"
                } else null,
                onAction = if (activeFilter != OrderListFilter.ALL) {
                    { activeFilter = OrderListFilter.ALL }
                } else onRefresh
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(filtered, key = { it.id }) { order ->
                    OrderSummaryCard(
                        order = order,
                        viewerRole = viewerRole,
                        isPendingSync = order.id in pendingSyncOrderIds,
                        onClick = {
                            if (viewerRole == UserRole.SELLER) {
                                selectedOrderForAction = order
                            } else {
                                onOpenOrder(order)
                            }
                        },
                        onOpenDetails = { onOpenOrder(order) },
                        onSendSms = onSendSms?.let { cb -> { cb(order) } }
                    )
                }
            }
        }
    }

    selectedOrderForAction?.let { order ->
        SellerOrderActionDialog(
            order = order,
            onOpenOrder = {
                selectedOrderForAction = null
                onOpenOrder(order)
            },
            onSendSms = {
                selectedOrderForAction = null
                onSendSms?.invoke(order)
            },
            onOpenWhatsApp = {
                selectedOrderForAction = null
                onOpenWhatsApp?.invoke(order)
            },
            onCallBuyer = if (order.buyerPhone.isNotBlank() && onCallBuyer != null) {
                {
                    selectedOrderForAction = null
                    onCallBuyer(order)
                }
            } else null,
            onDismiss = { selectedOrderForAction = null }
        )
    }
}

@Composable
private fun OrderSummaryCard(
    order: OrderRequest,
    viewerRole: UserRole,
    isPendingSync: Boolean = false,
    onClick: () -> Unit,
    onOpenDetails: (() -> Unit)? = null,
    onSendSms: (() -> Unit)? = null
) {
    val counterpartyName = if (viewerRole == UserRole.SELLER) order.buyerName else order.sellerName
    val counterpartyAvatarUrl = if (viewerRole == UserRole.SELLER) order.buyerAvatarUrl else order.sellerAvatarUrl

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("order_card_${order.id}"),
        shape = RoundedCornerShape(18.dp),
        color = FrostedCardSurface,
        border = BorderStroke(1.dp, FrostedHairline),
        shadowElevation = 2.dp
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ProductImageView(
                imageResId = order.productImageResId,
                imageUri = order.productImageUri,
                contentDescription = order.productTitle,
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(12.dp))
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OrderStatusChip(order.status)
                        if (isPendingSync) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = AntiqueGold.copy(alpha = 0.22f)
                            ) {
                                Text(
                                    text = "Sync pending",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = DarkBrown,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = order.updatedAtLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedBrown
                    )
                }
                Text(
                    text = order.productTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = DarkBrown,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AvatarInitials(
                        name = counterpartyName,
                        size = 22.dp,
                        avatarUrl = counterpartyAvatarUrl
                    )
                    Text(
                        text = if (viewerRole == UserRole.SELLER) {
                            "Buyer: ${order.buyerName} • Qty ${order.quantity}"
                        } else {
                            "Artisan: ${order.sellerName} • Qty ${order.quantity}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedBrown,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = formatInr(order.grandTotalInr),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = DeepMaroon
                    )
                    Text(
                        text = order.displayReference,
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedBrown
                    )
                }

                if (viewerRole == UserRole.SELLER) {
                    androidx.compose.material3.HorizontalDivider(
                        color = HairlineBorder.copy(alpha = 0.5f),
                        modifier = Modifier.padding(top = 2.dp, bottom = 2.dp)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenDetails ?: onClick,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, DeepMaroon.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .weight(1f)
                                .height(34.dp)
                                .testTag("order_card_open_${order.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Inventory2,
                                contentDescription = null,
                                tint = DeepMaroon,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Open Order",
                                style = MaterialTheme.typography.labelSmall,
                                color = DeepMaroon
                            )
                        }
                        if (onSendSms != null) {
                            OutlinedButton(
                                onClick = onSendSms,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.7f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(34.dp)
                                    .testTag("order_card_sms_${order.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Sms,
                                    contentDescription = null,
                                    tint = DarkBrown,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "Send SMS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = DarkBrown
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OrderStatusChip(status: OrderStatus) {
    val (bg, fg) = when (status) {
        OrderStatus.REQUESTED -> SandBeige to DarkBrown
        OrderStatus.CONFIRMED -> AntiqueGold.copy(alpha = 0.22f) to DarkBrown
        OrderStatus.PACKED -> DeepMaroon.copy(alpha = 0.12f) to DeepMaroon
        OrderStatus.SHIPPED -> DeepMaroon.copy(alpha = 0.16f) to DeepMaroon
        OrderStatus.DELIVERED -> HeritageGreen.copy(alpha = 0.16f) to HeritageGreen
        OrderStatus.CANCELLED -> MutedBrown.copy(alpha = 0.15f) to MutedBrown
    }
    Surface(shape = RoundedCornerShape(10.dp), color = bg) {
        Text(
            text = status.label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = fg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun OrderDetailScreen(
    order: OrderRequest,
    viewerRole: UserRole,
    onBack: () -> Unit,
    onAdvanceStatus: (OrderStatus, String) -> Unit,
    onCancelOrder: () -> Unit,
    onOpenProduct: () -> Unit,
    onOpenWhatsApp: () -> Unit = {},
    onCopyOrderMessage: () -> Unit = {},
    onSendSms: () -> Unit = {},
    isPendingCloudSync: Boolean = false,
    onRetrySync: (() -> Unit)? = null
) {
    BackHandler(onBack = onBack)
    var trackingNote by remember(order.id, order.trackingNote) {
        mutableStateOf(order.trackingNote)
    }

    val nextStatus = when (order.status) {
        OrderStatus.REQUESTED -> OrderStatus.CONFIRMED
        OrderStatus.CONFIRMED -> OrderStatus.PACKED
        OrderStatus.PACKED -> OrderStatus.SHIPPED
        OrderStatus.SHIPPED -> OrderStatus.DELIVERED
        OrderStatus.DELIVERED, OrderStatus.CANCELLED -> null
    }

    val timelineSteps = listOf(
        OrderStatus.REQUESTED to "Order request saved (awaiting WhatsApp confirmation)",
        OrderStatus.CONFIRMED to "Accepted & confirmed by studio",
        OrderStatus.PACKED to "Carefully hand-packed for transit",
        OrderStatus.SHIPPED to "Dispatched with tracking update",
        OrderStatus.DELIVERED to "Delivered to buyer"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmIvory)
            .navigationBarsPadding()
    ) {
        KalakrutiTopBar(
            title = "Order ${order.displayReference}",
            subtitle = order.status.label,
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (isPendingCloudSync) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = AntiqueGold.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("order_pending_sync_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CloudOff,
                            contentDescription = null,
                            tint = DarkBrown,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Saved on device — cloud sync pending. The artisan will see this order in-app once synced.",
                            style = MaterialTheme.typography.labelSmall,
                            color = DarkBrown,
                            modifier = Modifier.weight(1f)
                        )
                        if (onRetrySync != null) {
                            TextButton(
                                onClick = onRetrySync,
                                modifier = Modifier.testTag("order_retry_sync_button")
                            ) {
                                Text("Retry", color = DeepMaroon, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
            val counterpartyName = if (viewerRole == UserRole.SELLER) order.buyerName else order.sellerName
            val counterpartyAvatarUrl = if (viewerRole == UserRole.SELLER) order.buyerAvatarUrl else order.sellerAvatarUrl
            val counterpartyRoleLabel = if (viewerRole == UserRole.SELLER) "Buyer" else "Artisan Studio"

            // Product summary
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(onClick = onOpenProduct),
                shape = RoundedCornerShape(18.dp),
                color = FrostedCardSurface,
                border = BorderStroke(1.dp, FrostedHairline),
                shadowElevation = 2.dp
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ProductImageView(
                        imageResId = order.productImageResId,
                        imageUri = order.productImageUri,
                        contentDescription = order.productTitle,
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        OrderStatusChip(order.status)
                        Text(
                            text = order.productTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = DarkBrown
                        )
                        Text(
                            text = "${order.quantity} × ${formatInr(order.unitPriceInr)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedBrown
                        )
                        Text(
                            text = "Subtotal ${formatInr(order.subtotalInr)} + Shipping ${formatInr(order.shippingInr)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedBrown
                        )
                        Text(
                            text = "Est. Total: ${formatInr(order.grandTotalInr)}",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = DeepMaroon
                        )
                    }
                }
            }

            // Counterparty strip
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = FrostedCardSurface,
                border = BorderStroke(1.dp, FrostedHairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AvatarInitials(
                        name = counterpartyName,
                        size = 44.dp,
                        avatarUrl = counterpartyAvatarUrl
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = counterpartyRoleLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedBrown
                        )
                        Text(
                            text = counterpartyName,
                            style = MaterialTheme.typography.titleSmall,
                            color = DarkBrown,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Timeline card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = FrostedCardSurface,
                border = BorderStroke(1.dp, FrostedHairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LocalShipping,
                            contentDescription = null,
                            tint = DeepMaroon,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Order Tracking Timeline",
                            style = MaterialTheme.typography.titleMedium,
                            color = DarkBrown
                        )
                    }

                    if (order.status == OrderStatus.CANCELLED) {
                        Text(
                            text = "This order request was cancelled.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedBrown
                        )
                    } else {
                        timelineSteps.forEachIndexed { idx, (step, caption) ->
                            val reached = order.status.stepIndex >= step.stepIndex
                            val isCurrent = order.status == step
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (reached) HeritageGreen.copy(alpha = 0.16f) else SandBeige
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (reached) {
                                                Icons.Outlined.CheckCircle
                                            } else {
                                                Icons.Outlined.RadioButtonUnchecked
                                            },
                                            contentDescription = null,
                                            tint = if (reached) HeritageGreen else MutedBrown,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    if (idx < timelineSteps.lastIndex) {
                                        Box(
                                            modifier = Modifier
                                                .width(2.dp)
                                                .height(22.dp)
                                                .background(if (order.status.stepIndex > step.stepIndex) HeritageGreen else HairlineBorder)
                                        )
                                    }
                                }
                                Column {
                                    Text(
                                        text = step.label,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (reached) DarkBrown else MutedBrown
                                    )
                                    Text(
                                        text = caption,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MutedBrown
                                    )
                                }
                            }
                        }
                    }

                    if (order.trackingNote.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = SandBeige.copy(alpha = 0.7f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Inventory2,
                                    contentDescription = null,
                                    tint = DeepMaroon,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = order.trackingNote,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = DarkBrown
                                )
                            }
                        }
                    }
                }
            }

            // Shipping & notes card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = FrostedCardSurface,
                border = BorderStroke(1.dp, FrostedHairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LocationOn,
                            contentDescription = null,
                            tint = AntiqueGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Delivery Details",
                            style = MaterialTheme.typography.titleSmall,
                            color = DarkBrown
                        )
                    }
                    Text(
                        text = order.shippingAddress,
                        style = MaterialTheme.typography.bodyMedium,
                        color = DarkBrown
                    )
                    if (order.buyerNote.isNotBlank()) {
                        Text(
                            text = "Note: ${order.buyerNote}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedBrown
                        )
                    }
                }
            }

            // Seller fulfillment controls
            if (viewerRole == UserRole.SELLER && nextStatus != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SandBeige.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Update Fulfillment Status",
                            style = MaterialTheme.typography.titleSmall,
                            color = DeepMaroon
                        )
                        OutlinedTextField(
                            value = trackingNote,
                            onValueChange = { trackingNote = it },
                            label = { Text("Courier / tracking ID or studio note") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            colors = heritageTextFieldColors()
                        )
                        PrimaryHeritageButton(
                            text = "Mark as ${nextStatus.label}",
                            onClick = { onAdvanceStatus(nextStatus, trackingNote.trim()) },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "order_advance_status_button"
                        )
                        TextButton(
                            onClick = onCancelOrder,
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        ) {
                            Text(stringResource(R.string.order_cancel_request), color = MutedBrown)
                        }
                    }
                }
            } else if (viewerRole == UserRole.BUYER && order.status == OrderStatus.DELIVERED && !order.hasReview) {
                SecondaryHeritageButton(
                    text = "Leave a Verified Review",
                    icon = Icons.Outlined.RateReview,
                    onClick = onOpenProduct,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "order_leave_review_button"
                )
            }
        }

        Surface(
            color = CardSurface,
            shadowElevation = 6.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (viewerRole == UserRole.BUYER) {
                    PrimaryHeritageButton(
                        text = "Open WhatsApp",
                        icon = Icons.AutoMirrored.Outlined.Chat,
                        onClick = onOpenWhatsApp,
                        modifier = Modifier.weight(1f),
                        testTag = "order_whatsapp_button"
                    )
                    TextButton(
                        onClick = onCopyOrderMessage,
                        modifier = Modifier.testTag("order_copy_message_button")
                    ) {
                        Text("Copy", color = DeepMaroon)
                    }
                } else {
                    PrimaryHeritageButton(
                        text = "Send SMS",
                        icon = Icons.Outlined.Sms,
                        onClick = onSendSms,
                        modifier = Modifier.weight(1f),
                        testTag = "seller_order_send_sms_button"
                    )
                    OutlinedButton(
                        onClick = onOpenWhatsApp,
                        border = BorderStroke(1.dp, DeepMaroon.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("seller_order_whatsapp_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Chat,
                            contentDescription = null,
                            tint = DeepMaroon,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "WhatsApp",
                            color = DeepMaroon,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    IconButton(
                        onClick = onCopyOrderMessage,
                        modifier = Modifier.testTag("order_copy_message_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ContentCopy,
                            contentDescription = "Copy Order Summary",
                            tint = DarkBrown
                        )
                    }
                }
                if (viewerRole == UserRole.BUYER && order.status == OrderStatus.REQUESTED) {
                    TextButton(onClick = onCancelOrder) {
                        Text("Cancel", color = MutedBrown)
                    }
                }
            }
        }
    }
}

@Composable
fun CreateOrderRequestDialog(
    product: Product,
    defaultQuantity: Int = 1,
    defaultAddress: String = "",
    onDismiss: () -> Unit,
    onSubmit: (quantity: Int, shippingAddress: String, buyerNote: String) -> Unit
) {
    val maxStock = product.availableQuantity.coerceAtLeast(0)
    var quantityText by remember {
        mutableStateOf(if (maxStock > 0) defaultQuantity.coerceIn(1, maxStock).toString() else "0")
    }
    var shippingAddress by remember { mutableStateOf(defaultAddress) }
    var buyerNote by remember { mutableStateOf("") }
    var showError by remember { mutableStateOf(false) }

    val parsedQty = quantityText.toIntOrNull() ?: 0
    val qtyError = com.example.domain.model.OrderPricing.validateQuantity(parsedQty, maxStock)
    val safeQty = if (maxStock > 0) parsedQty.coerceIn(1, maxStock) else 0
    val breakdown = com.example.domain.model.OrderPricing.compute(product.priceInr, safeQty.coerceAtLeast(1))
    val addressError = if (shippingAddress.trim().length < 8) {
        "Please enter a complete delivery address with PIN code."
    } else null
    val canSubmit = maxStock > 0 && qtyError == null && addressError == null

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            val maxDialogHeight = (maxHeight * 0.90f).coerceAtLeast(360.dp)
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = CardSurface,
                tonalElevation = 6.dp,
                shadowElevation = 10.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
                    .heightIn(max = maxDialogHeight)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Order via WhatsApp",
                            style = MaterialTheme.typography.headlineSmall,
                            color = DarkBrown
                        )
                        Text(
                            text = "Your order request is saved as Requested before opening WhatsApp.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedBrown
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = WarmIvory,
                            border = BorderStroke(1.dp, HairlineBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ProductImageView(
                                    imageResId = product.imageResId,
                                    imageUri = product.enhancedImageUrl ?: product.localImageUri,
                                    contentDescription = product.title,
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = product.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = DarkBrown,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${formatInr(product.priceInr)} each • ${product.availableQuantity} in stock",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = DeepMaroon
                                    )
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = DeepMaroonSoft.copy(alpha = 0.6f),
                                border = BorderStroke(1.dp, FrostedHairline)
                            ) {
                                IconButton(
                                    onClick = {
                                        val next = (safeQty - 1).coerceAtLeast(1)
                                        quantityText = next.toString()
                                    },
                                    enabled = safeQty > 1,
                                    modifier = Modifier.testTag("order_qty_decrement")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Remove,
                                        contentDescription = "Decrease quantity",
                                        tint = if (safeQty > 1) DeepMaroon else MutedBrown,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = quantityText,
                                onValueChange = { raw ->
                                    val digits = raw.filter(Char::isDigit)
                                    quantityText = digits.take(4)
                                },
                                label = { Text("Qty (max $maxStock)") },
                                isError = qtyError != null && (showError || quantityText.isNotEmpty()),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("order_quantity_input"),
                                colors = heritageTextFieldColors()
                            )
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = DeepMaroonSoft.copy(alpha = 0.6f),
                                border = BorderStroke(1.dp, FrostedHairline)
                            ) {
                                IconButton(
                                    onClick = {
                                        val next = (safeQty + 1).coerceAtMost(maxStock)
                                        quantityText = next.toString()
                                    },
                                    enabled = safeQty < maxStock,
                                    modifier = Modifier.testTag("order_qty_increment")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "Increase quantity",
                                        tint = if (safeQty < maxStock) DeepMaroon else MutedBrown,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                        if (qtyError != null && (showError || quantityText.isNotEmpty())) {
                            Text(
                                text = qtyError,
                                style = MaterialTheme.typography.labelSmall,
                                color = com.example.ui.theme.HeritageError
                            )
                        }

                        OutlinedTextField(
                            value = shippingAddress,
                            onValueChange = { shippingAddress = it },
                            label = { Text("Shipping address, city, state & PIN *") },
                            isError = showError && addressError != null,
                            supportingText = if (showError && addressError != null) {
                                { Text(addressError, color = com.example.ui.theme.HeritageError) }
                            } else null,
                            minLines = 2,
                            maxLines = 3,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("order_address_input"),
                            colors = heritageTextFieldColors()
                        )
                        OutlinedTextField(
                            value = buyerNote,
                            onValueChange = { buyerNote = it },
                            label = { Text(stringResource(R.string.order_customization_note_label)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            colors = heritageTextFieldColors()
                        )

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = WarmIvory,
                            border = BorderStroke(1.dp, HairlineBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = stringResource(
                                            R.string.order_subtotal_format,
                                            safeQty.coerceAtLeast(1),
                                            formatInr(product.priceInr)
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MutedBrown
                                    )
                                    Text(
                                        text = formatInr(breakdown.subtotalInr),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = DarkBrown
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = stringResource(R.string.order_estimated_shipping_flat),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MutedBrown
                                    )
                                    Text(
                                        text = formatInr(breakdown.shippingInr),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = DarkBrown
                                    )
                                }
                                HorizontalDivider(color = HairlineBorder)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = stringResource(R.string.order_estimated_grand_total),
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = DarkBrown
                                    )
                                    Text(
                                        text = formatInr(breakdown.grandTotalInr),
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = DeepMaroon,
                                        modifier = Modifier.testTag("order_grand_total_value")
                                    )
                                }
                            }
                        }
                        Text(
                            text = stringResource(R.string.order_whatsapp_manual_send_notice),
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedBrown
                        )
                    }

                    HorizontalDivider(color = HairlineBorder)
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                showError = true
                                if (canSubmit) {
                                    onSubmit(safeQty, shippingAddress.trim(), buyerNote.trim())
                                }
                            },
                            enabled = maxStock > 0,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = DeepMaroon,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("confirm_order_request_button")
                        ) {
                            Text(
                                text = stringResource(R.string.order_submit_open_whatsapp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Text(stringResource(R.string.action_cancel), color = DarkBrown)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BuyerOrderConfirmationDialog(
    handoff: WhatsAppHandoffState.ConfirmationDialog,
    onViewOrder: () -> Unit,
    onOpenWhatsAppAgain: () -> Unit,
    onSendSms: () -> Unit,
    onDismiss: () -> Unit
) {
    val order = handoff.order
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            val maxDialogHeight = (maxHeight * 0.90f).coerceAtLeast(360.dp)
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = CardSurface,
                tonalElevation = 6.dp,
                shadowElevation = 10.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 440.dp)
                    .heightIn(max = maxDialogHeight)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(HeritageGreen.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                tint = HeritageGreen,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.order_confirmation_title),
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = DarkBrown
                            )
                            Text(
                                text = order.displayReference,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = AntiqueGold
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OrderStatusChip(order.status)

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = WarmIvory,
                            border = BorderStroke(1.dp, HairlineBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ProductImageView(
                                    imageResId = order.productImageResId,
                                    imageUri = order.productImageUri,
                                    contentDescription = order.productTitle,
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = order.productTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = DarkBrown,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Qty ${order.quantity} • Total ${formatInr(order.grandTotalInr)}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = DeepMaroon
                                    )
                                    Text(
                                        text = "Artisan: ${order.sellerName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MutedBrown,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = SandBeige.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.LocationOn,
                                    contentDescription = null,
                                    tint = AntiqueGold,
                                    modifier = Modifier.size(16.dp).padding(top = 2.dp)
                                )
                                Text(
                                    text = order.shippingAddress,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = DarkBrown,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (handoff.isPendingCloudSync) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = AntiqueGold.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.55f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.CloudOff,
                                        contentDescription = null,
                                        tint = DarkBrown,
                                        modifier = Modifier.size(16.dp).padding(top = 2.dp)
                                    )
                                    Text(
                                        text = "Saved on this device — cloud sync is pending. We will retry automatically so the artisan sees it in-app.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = DarkBrown
                                    )
                                }
                            }
                        }

                        Text(
                            text = stringResource(R.string.order_confirmation_notice),
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedBrown
                        )
                    }

                    HorizontalDivider(color = HairlineBorder)
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        PrimaryHeritageButton(
                            text = stringResource(R.string.order_confirmation_view_order),
                            icon = Icons.Outlined.LocalShipping,
                            onClick = onViewOrder,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                            testTag = "order_confirmation_view_order_button"
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onOpenWhatsAppAgain,
                                border = BorderStroke(1.dp, DeepMaroon.copy(alpha = 0.5f)),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("order_confirmation_reopen_whatsapp_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.Chat,
                                    contentDescription = null,
                                    tint = DeepMaroon,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "WhatsApp",
                                    color = DeepMaroon,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            OutlinedButton(
                                onClick = onSendSms,
                                border = BorderStroke(1.dp, DeepMaroon.copy(alpha = 0.5f)),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("order_confirmation_send_sms_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Sms,
                                    contentDescription = null,
                                    tint = DeepMaroon,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "SMS",
                                    color = DeepMaroon,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("order_confirmation_dismiss_button")
                        ) {
                            Text(
                                text = stringResource(R.string.order_confirmation_done),
                                color = DarkBrown,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SellerOrderActionDialog(
    order: OrderRequest,
    onOpenOrder: () -> Unit,
    onSendSms: () -> Unit,
    onOpenWhatsApp: () -> Unit,
    onCallBuyer: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            val maxDialogHeight = (maxHeight * 0.90f).coerceAtLeast(360.dp)
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = CardSurface,
                tonalElevation = 6.dp,
                shadowElevation = 10.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 440.dp)
                    .heightIn(max = maxDialogHeight)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        GlassIconBadge(
                            icon = Icons.Outlined.Inventory2,
                            contentDescription = null,
                            size = 40.dp,
                            iconSize = 20.dp,
                            tint = DeepMaroon,
                            containerColor = SandBeige.copy(alpha = 0.7f),
                            borderColor = FrostedHairline
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.seller_order_action_dialog_title),
                                style = MaterialTheme.typography.headlineSmall,
                                color = DarkBrown
                            )
                            Text(
                                text = order.displayReference,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = DeepMaroon
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = WarmIvory,
                            border = BorderStroke(1.dp, HairlineBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ProductImageView(
                                    imageResId = order.productImageResId,
                                    imageUri = order.productImageUri,
                                    contentDescription = order.productTitle,
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OrderStatusChip(order.status)
                                        Text(
                                            text = formatInr(order.grandTotalInr),
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = DeepMaroon
                                        )
                                    }
                                    Text(
                                        text = order.productTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = DarkBrown,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Buyer: ${order.buyerName} • Qty ${order.quantity}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MutedBrown,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = SandBeige.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.LocationOn,
                                    contentDescription = null,
                                    tint = AntiqueGold,
                                    modifier = Modifier.size(16.dp).padding(top = 2.dp)
                                )
                                Text(
                                    text = order.shippingAddress,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = DarkBrown,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Text(
                            text = stringResource(R.string.seller_order_action_prompt),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = DarkBrown
                        )

                        // 1. Open Order Details
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = CardSurface,
                            border = BorderStroke(1.dp, DeepMaroon.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(onClick = onOpenOrder)
                                .testTag("seller_action_open_order")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(DeepMaroon.copy(alpha = 0.12f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Inventory2,
                                        contentDescription = null,
                                        tint = DeepMaroon,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.seller_order_action_open_details),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = DarkBrown
                                    )
                                    Text(
                                        text = stringResource(R.string.seller_order_action_open_details_caption),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MutedBrown
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.ArrowForwardIos,
                                    contentDescription = null,
                                    tint = MutedBrown,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }

                        // 2. Send SMS to Buyer
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = CardSurface,
                            border = BorderStroke(1.dp, DeepMaroon.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(onClick = onSendSms)
                                .testTag("seller_action_send_sms")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(AntiqueGold.copy(alpha = 0.18f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Sms,
                                        contentDescription = null,
                                        tint = DarkBrown,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.seller_order_action_send_sms),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = DarkBrown
                                    )
                                    Text(
                                        text = stringResource(R.string.seller_order_action_send_sms_caption),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MutedBrown
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.ArrowForwardIos,
                                    contentDescription = null,
                                    tint = MutedBrown,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }

                        // 3. Message on WhatsApp
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = CardSurface,
                            border = BorderStroke(1.dp, FrostedHairline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(onClick = onOpenWhatsApp)
                                .testTag("seller_action_open_whatsapp")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(HeritageGreen.copy(alpha = 0.15f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.Chat,
                                        contentDescription = null,
                                        tint = HeritageGreen,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.seller_order_action_open_whatsapp),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = DarkBrown
                                    )
                                    Text(
                                        text = stringResource(R.string.seller_order_action_open_whatsapp_caption),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MutedBrown
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.ArrowForwardIos,
                                    contentDescription = null,
                                    tint = MutedBrown,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }

                        // 4. Call Buyer (optional if available)
                        if (onCallBuyer != null) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = CardSurface,
                                border = BorderStroke(1.dp, FrostedHairline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(onClick = onCallBuyer)
                                    .testTag("seller_action_call_buyer")
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(DarkBrown.copy(alpha = 0.1f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Phone,
                                            contentDescription = null,
                                            tint = DarkBrown,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = stringResource(R.string.seller_order_action_call_buyer),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = DarkBrown
                                        )
                                        Text(
                                            text = order.buyerPhone.ifBlank { "Dial buyer directly" },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MutedBrown
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.ArrowForwardIos,
                                        contentDescription = null,
                                        tint = MutedBrown,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = HairlineBorder)
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("seller_order_action_dismiss_button")
                    ) {
                        Text(stringResource(R.string.seller_order_action_dismiss), color = DarkBrown)
                    }
                }
            }
        }
    }
}

