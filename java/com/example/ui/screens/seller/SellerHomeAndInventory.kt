package com.example.ui.screens.seller

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.MarkChatUnread
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.ActivityItem
import com.example.domain.model.AppNotification
import com.example.domain.model.Enquiry
import com.example.domain.model.EnquiryStatus
import com.example.domain.model.Product
import com.example.domain.model.ProductStatus
import com.example.domain.model.UserProfile
import com.example.ui.components.AiBadge
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Brush
import com.example.ui.components.AvatarInitials
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.DemoDataBanner
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.EnquiryStatusBadge
import com.example.ui.components.GlassIconBadge
import com.example.ui.components.PrimaryHeritageButton
import com.example.ui.components.ProductImageView
import com.example.ui.components.ProductStatusBadge
import com.example.ui.components.SecondaryHeritageButton
import com.example.ui.components.SectionHeader
import com.example.ui.components.formatInr
import com.example.ui.components.tactileClickable
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.AntiqueGoldDark
import com.example.ui.theme.AntiqueGoldLight
import com.example.ui.theme.CardSurface
import com.example.ui.theme.DarkBrown
import com.example.ui.theme.DeepMaroon
import com.example.ui.theme.DeepMaroonSoft
import com.example.ui.theme.FrostedCardSurface
import com.example.ui.theme.FrostedHairline
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.HeritageError
import com.example.ui.theme.MutedBrown
import com.example.ui.theme.SandBeige
import com.example.ui.theme.SubtleCardBorder
import com.example.ui.theme.SubtleGoldBorder
import com.example.ui.theme.WarmIvory

@Composable
fun SellerHomeScreen(
    profile: UserProfile,
    sellerProducts: List<Product>,
    recentActivity: List<ActivityItem>,
    onAddManual: () -> Unit,
    onAddWithAi: () -> Unit,
    onViewInventory: () -> Unit,
    onOpenProfile: () -> Unit,
    recentOrders: List<com.example.domain.model.OrderRequest> = emptyList(),
    activeOrdersCount: Int = 0,
    onOpenOrders: () -> Unit = {},
    onOpenOrder: (String) -> Unit = {},
    pendingDraftBackupTitle: String? = null,
    onRestoreDraft: () -> Unit = {},
    onDiscardDraft: () -> Unit = {},
    isSupabaseConfigured: Boolean = false,
    isSupabaseSetupPending: Boolean = false,
    notifications: List<AppNotification> = emptyList(),
    onMarkNotificationRead: (String) -> Unit = {},
    onMarkAllNotificationsRead: () -> Unit = {}
) {
    val s = LocalAppStrings.current
    val activeCount = sellerProducts.count { it.status == ProductStatus.PUBLISHED }
    val unreadNotificationsCount = remember(notifications) { notifications.count { !it.isRead } }
    var showNotificationsSheet by remember { mutableStateOf(false) }

    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmIvory),
        contentPadding = PaddingValues(bottom = 104.dp + navBarBottom),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(DeepMaroon)
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clickable(onClick = onOpenProfile)
                    ) {
                        AvatarInitials(
                            name = profile.fullName,
                            size = 46.dp,
                            containerColor = WarmIvory,
                            avatarUrl = profile.avatarUrl
                        )
                        Column {
                            Text(
                                text = s.namaste,
                                style = MaterialTheme.typography.bodySmall,
                                color = AntiqueGoldLight
                            )
                            Text(
                                text = profile.fullName,
                                style = MaterialTheme.typography.headlineSmall,
                                color = WarmIvory,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = profile.studioOrCity,
                                style = MaterialTheme.typography.labelSmall,
                                color = WarmIvory.copy(alpha = 0.8f)
                            )
                        }
                    }
                    IconButton(
                        onClick = { showNotificationsSheet = true },
                        modifier = Modifier.testTag("seller_notifications_button")
                    ) {
                        Box(
                            modifier = Modifier.size(38.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(WarmIvory.copy(alpha = 0.15f))
                                    .border(1.dp, WarmIvory.copy(alpha = 0.28f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.NotificationsNone,
                                    contentDescription = if (unreadNotificationsCount > 0) {
                                        "Notifications, $unreadNotificationsCount unread"
                                    } else {
                                        "Notifications"
                                    },
                                    tint = WarmIvory,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            if (unreadNotificationsCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(top = 5.dp, end = 5.dp)
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(AntiqueGoldLight)
                                        .border(1.5.dp, DeepMaroon, CircleShape)
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatTile(
                        label = s.statTotalCrafts,
                        value = "${sellerProducts.size}",
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        label = s.statActive,
                        value = "$activeCount",
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        label = "Orders",
                        value = "$activeOrdersCount",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val bannerText = if (isSupabaseSetupPending) {
                    "Offline mode • Changes saved locally and will auto-sync"
                } else null
                if (bannerText != null) {
                    DemoDataBanner(text = bannerText)
                }
                if (pendingDraftBackupTitle != null) {
                    com.example.ui.components.DraftBackupBanner(
                        draftTitle = pendingDraftBackupTitle,
                        onRestore = onRestoreDraft,
                        onDiscard = onDiscardDraft
                    )
                }
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = FrostedCardSurface,
                    border = BorderStroke(1.dp, FrostedHairline),
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .tactileClickable(pressedScale = 0.975f, onClick = onOpenOrders)
                ) {
                    Row(
                        modifier = Modifier
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.White.copy(alpha = 0.40f),
                                        Color.Transparent
                                    )
                                )
                            )
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GlassIconBadge(
                            icon = Icons.Outlined.Inventory2,
                            contentDescription = null,
                            size = 40.dp,
                            iconSize = 20.dp,
                            tint = DeepMaroon,
                            containerColor = WarmIvory.copy(alpha = 0.92f),
                            borderColor = FrostedHairline
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Orders & Dispatch",
                                style = MaterialTheme.typography.titleMedium,
                                color = DarkBrown
                            )
                            Text(
                                text = if (activeOrdersCount > 0) {
                                    "$activeOrdersCount active order ${if (activeOrdersCount == 1) "request" else "requests"} to track"
                                } else {
                                    "Manage buyer order requests & shipping updates"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedBrown
                            )
                        }
                        Text(
                            text = "$activeOrdersCount",
                            style = MaterialTheme.typography.headlineSmall,
                            color = DeepMaroon
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = FrostedCardSurface,
                    border = BorderStroke(1.dp, FrostedHairline),
                    shadowElevation = 2.dp
                ) {
                    Column(
                        modifier = Modifier
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.White.copy(alpha = 0.45f),
                                        Color.Transparent
                                    )
                                )
                            )
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            GlassIconBadge(
                                icon = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                size = 36.dp,
                                iconSize = 18.dp,
                                tint = AntiqueGoldDark,
                                containerColor = WarmIvory.copy(alpha = 0.92f),
                                borderColor = AntiqueGold.copy(alpha = 0.40f),
                                shape = RoundedCornerShape(11.dp)
                            )
                            Text(
                                text = s.quickAddTitle,
                                style = MaterialTheme.typography.headlineSmall,
                                color = DarkBrown
                            )
                        }
                        Text(
                            text = s.quickAddBody,
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedBrown
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            PrimaryHeritageButton(
                                text = s.createWithAi,
                                icon = Icons.Rounded.AutoAwesome,
                                onClick = onAddWithAi,
                                modifier = Modifier.weight(1f),
                                testTag = "seller_home_ai_add_button"
                            )
                            SecondaryHeritageButton(
                                text = s.manualLabel,
                                icon = Icons.Rounded.Add,
                                onClick = onAddManual,
                                modifier = Modifier.weight(0.75f),
                                testTag = "seller_home_manual_add_button"
                            )
                        }
                    }
                }
            }
        }

        item {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SectionHeader(
                    title = "Recent Order Requests",
                    actionLabel = "All Orders",
                    onAction = onOpenOrders
                )
                if (recentOrders.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = SandBeige.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No order requests yet. Share your craft listings so buyers can order via WhatsApp.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedBrown,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                } else {
                    recentOrders.take(3).forEach { order ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .tactileClickable(pressedScale = 0.975f) { onOpenOrder(order.id) },
                            shape = RoundedCornerShape(16.dp),
                            color = FrostedCardSurface,
                            border = BorderStroke(1.dp, SubtleCardBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                ProductImageView(
                                    imageResId = order.productImageResId,
                                    imageUri = order.productImageUri,
                                    contentDescription = order.productTitle,
                                    modifier = Modifier
                                        .size(56.dp)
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
                                        Text(
                                            text = order.buyerName,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = DarkBrown
                                        )
                                        Text(
                                            text = order.status.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = DeepMaroon
                                        )
                                    }
                                    Text(
                                        text = "${order.productTitle} • Qty ${order.quantity}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = DeepMaroon,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${order.displayReference} • ${formatInr(order.grandTotalInr)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MutedBrown,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SectionHeader(
                    title = s.recentActivity,
                    actionLabel = s.myProductsTitle,
                    onAction = onViewInventory
                )
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SandBeige.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, SubtleCardBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 6.dp)
                    ) {
                        recentActivity.take(4).forEachIndexed { idx, item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                GlassIconBadge(
                                    icon = if (item.title.contains("enquiry", true)) {
                                        Icons.Outlined.MarkChatUnread
                                    } else {
                                        Icons.Outlined.Inventory2
                                    },
                                    contentDescription = null,
                                    size = 36.dp,
                                    iconSize = 17.dp,
                                    tint = DeepMaroon,
                                    containerColor = WarmIvory.copy(alpha = 0.90f),
                                    borderColor = FrostedHairline,
                                    shape = RoundedCornerShape(11.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = DarkBrown
                                    )
                                    Text(
                                        text = item.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MutedBrown
                                    )
                                }
                                Text(
                                    text = item.timestamp,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MutedBrown
                                )
                            }
                            if (idx < recentActivity.take(4).lastIndex) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp)
                                        .height(1.dp)
                                        .background(HairlineBorder.copy(alpha = 0.6f))
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNotificationsSheet) {
        SellerNotificationsSheet(
            notifications = notifications,
            unreadCount = unreadNotificationsCount,
            onDismiss = { showNotificationsSheet = false },
            onMarkAllRead = onMarkAllNotificationsRead,
            onSelectNotification = { notif ->
                onMarkNotificationRead(notif.id)
                showNotificationsSheet = false
                val typeUpper = notif.type.uppercase()
                if (typeUpper.contains("ORDER")) {
                    val ref = notif.referenceId
                    if (!ref.isNullOrBlank()) {
                        onOpenOrder(ref)
                    } else {
                        onOpenOrders()
                    }
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SellerNotificationsSheet(
    notifications: List<AppNotification>,
    unreadCount: Int,
    onDismiss: () -> Unit,
    onMarkAllRead: () -> Unit,
    onSelectNotification: (AppNotification) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CardSurface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Notifications",
                        style = MaterialTheme.typography.headlineSmall,
                        color = DarkBrown
                    )
                    Text(
                        text = if (unreadCount > 0) "$unreadCount unread updates" else "You're all caught up",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedBrown
                    )
                }
                if (unreadCount > 0) {
                    TextButton(
                        onClick = onMarkAllRead,
                        modifier = Modifier.testTag("notifications_mark_all_read")
                    ) {
                        Text(
                            text = "Mark all read",
                            style = MaterialTheme.typography.labelLarge,
                            color = DeepMaroon
                        )
                    }
                }
            }

            if (notifications.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = WarmIvory,
                    border = BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(DeepMaroonSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.NotificationsNone,
                                contentDescription = null,
                                tint = DeepMaroon,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Text(
                            text = "No notifications yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = DarkBrown
                        )
                        Text(
                            text = "Buyer enquiries, messages, and order updates will appear here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedBrown
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height((notifications.size * 84).coerceIn(96, 380).dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(notifications, key = { it.id }) { notif ->
                        val typeUpper = notif.type.uppercase()
                        val icon = when {
                            typeUpper.contains("ORDER") -> Icons.Outlined.ShoppingBag
                            typeUpper.contains("MESSAGE") || typeUpper.contains("CHAT") || typeUpper.contains("ENQUIRY") ->
                                Icons.Outlined.MarkChatUnread
                            else -> Icons.Outlined.NotificationsNone
                        }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (notif.isRead) CardSurface else WarmIvory,
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (notif.isRead) HairlineBorder else AntiqueGold.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onSelectNotification(notif) }
                                .testTag("notification_item_${notif.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(if (notif.isRead) SandBeige else DeepMaroonSoft),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        tint = if (notif.isRead) MutedBrown else DeepMaroon,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = notif.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = if (notif.isRead) FontWeight.Medium else FontWeight.SemiBold,
                                            color = DarkBrown,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        if (!notif.isRead) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(AntiqueGold)
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = "Read",
                                                tint = MutedBrown.copy(alpha = 0.45f),
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = notif.body,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MutedBrown,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = notif.createdAtLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MutedBrown.copy(alpha = 0.78f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            HorizontalDivider(color = Color.Transparent, thickness = 1.dp)
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = WarmIvory.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, WarmIvory.copy(alpha = 0.24f))
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.14f),
                            Color.Transparent
                        )
                    )
                )
                .padding(vertical = 12.dp, horizontal = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = WarmIvory,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = AntiqueGoldLight,
                maxLines = 1
            )
        }
    }
}

@Composable
fun SellerInventoryScreen(
    products: List<Product>,
    onAddProduct: () -> Unit,
    onEditProduct: (Product) -> Unit,
    onDeleteProduct: (String) -> Unit,
    onOpenProductDetail: (String) -> Unit
) {
    val s = LocalAppStrings.current
    var pendingDelete by remember { mutableStateOf<Product?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmIvory)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = s.myProductsTitle,
                    style = MaterialTheme.typography.headlineLarge,
                    color = DarkBrown
                )
                Text(
                    text = "${products.size} ${s.inventorySubtitleSuffix}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedBrown
                )
            }
            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .tactileClickable(pressedScale = 0.96f, onClick = onAddProduct)
                    .testTag("inventory_add_button"),
                shape = RoundedCornerShape(12.dp),
                color = DeepMaroon
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = s.add,
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White
                    )
                }
            }
        }

        if (products.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.Outlined.AddPhotoAlternate,
                title = s.emptyInventoryTitle,
                message = s.emptyInventoryBody,
                actionLabel = s.addFirstProduct,
                onAction = onAddProduct,
                modifier = Modifier.padding(top = 36.dp)
            )
        } else {
            val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            LazyColumn(
                contentPadding = PaddingValues(
                    start = 20.dp,
                    end = 20.dp,
                    top = 6.dp,
                    bottom = 104.dp + navBarBottom
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(products, key = { it.id }) { product ->
                    SellerInventoryCard(
                        product = product,
                        onOpen = { onOpenProductDetail(product.id) },
                        onEdit = { onEditProduct(product) },
                        onDelete = { pendingDelete = product }
                    )
                }
            }
        }
    }

    pendingDelete?.let { target ->
        ConfirmActionDialog(
            title = s.deleteProductTitle,
            message = s.deleteProductMessage(target.title),
            confirmLabel = s.delete,
            onConfirm = {
                onDeleteProduct(target.id)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null }
        )
    }
}

@Composable
private fun SellerInventoryCard(
    product: Product,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val s = LocalAppStrings.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .tactileClickable(pressedScale = 0.975f, onClick = onOpen),
        shape = RoundedCornerShape(18.dp),
        color = FrostedCardSurface,
        border = BorderStroke(1.dp, SubtleCardBorder)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ProductImageView(
                    imageResId = product.imageResId,
                    imageUri = product.localImageUri,
                    contentDescription = product.title,
                    modifier = Modifier
                        .size(86.dp)
                        .clip(RoundedCornerShape(14.dp))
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
                        ProductStatusBadge(product.status)
                        if (product.createdWithAi) {
                            AiBadge()
                        }
                    }
                    Text(
                        text = product.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = DarkBrown,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = s.categoryName(product.category),
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedBrown
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = formatInr(product.priceInr),
                            style = MaterialTheme.typography.titleMedium,
                            color = DeepMaroon,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = s.qtyText(product.availableQuantity),
                            style = MaterialTheme.typography.labelMedium,
                            color = DarkBrown
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SandBeige.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onEdit)
                        .testTag("edit_product_${product.id}"),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = "${s.edit} ${product.title}",
                        tint = DeepMaroon,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = s.edit,
                        style = MaterialTheme.typography.labelLarge,
                        color = DeepMaroon
                    )
                }
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(24.dp)
                        .align(Alignment.CenterVertically)
                        .background(HairlineBorder)
                )
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onDelete)
                        .testTag("delete_product_${product.id}"),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "${s.delete} ${product.title}",
                        tint = HeritageError,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = s.delete,
                        style = MaterialTheme.typography.labelLarge,
                        color = HeritageError
                    )
                }
            }
        }
    }
}
