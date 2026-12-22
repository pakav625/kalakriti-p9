package com.example.ui.components

import android.graphics.Bitmap
import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.ripple
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Scale
import com.example.R
import com.example.domain.model.EnquiryStatus
import com.example.domain.model.ProductStatus
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.AntiqueGoldLight
import com.example.ui.theme.CardSurface
import com.example.ui.theme.DarkBrown
import com.example.ui.theme.DeepMaroon
import com.example.ui.theme.DeepMaroonSoft
import com.example.ui.theme.FloatingNavBorder
import com.example.ui.theme.FloatingNavIndicator
import com.example.ui.theme.FloatingNavSurface
import com.example.ui.theme.FrostedHairline
import com.example.ui.theme.FrostedIvory
import com.example.ui.theme.GlassGoldSpecular
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.HeritageAmber
import com.example.ui.theme.HeritageAmberBg
import com.example.ui.theme.HeritageError
import com.example.ui.theme.HeritageErrorBg
import com.example.ui.theme.HeritageGreen
import com.example.ui.theme.HeritageGreenBg
import com.example.ui.theme.MutedBrown
import com.example.ui.theme.SandBeige
import com.example.ui.theme.WarmIvory
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.viewmodel.BuyerTab
import com.example.ui.viewmodel.SellerTab
import java.text.NumberFormat
import java.util.Locale

fun formatInr(amount: Double): String {
    val nf = NumberFormat.getNumberInstance(Locale("en", "IN"))
    nf.maximumFractionDigits = 0
    return "₹${nf.format(amount)}"
}

@Composable
fun KalakrutiLogoBadge(
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    darkSurface: Boolean = false
) {
    Surface(
        modifier = modifier.size(size),
        shape = RoundedCornerShape(size * 0.30f),
        color = if (darkSurface) DeepMaroon else CardSurface,
        border = BorderStroke(1.dp, if (darkSurface) AntiqueGold.copy(alpha = 0.45f) else HairlineBorder),
        shadowElevation = if (darkSurface) 2.dp else 1.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(size * 0.14f),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(
                    id = if (darkSurface) R.drawable.img_kalakruti_icon_ivory else R.drawable.img_kalakruti_icon
                ),
                contentDescription = "Kalakriti emblem",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit
            )
        }
    }
}

@Composable
fun KalakritiBrandLockup(
    modifier: Modifier = Modifier,
    size: Dp = 112.dp,
    useWordmark: Boolean = false,
    darkSurface: Boolean = false
) {
    if (useWordmark) {
        Image(
            painter = painterResource(
                id = if (darkSurface) R.drawable.img_kalakriti_lockup_ivory else R.drawable.img_kalakriti_lockup
            ),
            contentDescription = "Kalakriti",
            modifier = modifier.height(size),
            contentScale = ContentScale.Fit
        )
    } else {
        Surface(
            modifier = modifier.size(size),
            shape = RoundedCornerShape(size * 0.28f),
            color = if (darkSurface) DeepMaroon else CardSurface,
            border = BorderStroke(1.2.dp, AntiqueGold.copy(alpha = 0.40f)),
            shadowElevation = 6.dp
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(size * 0.14f),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(
                        id = if (darkSurface) R.drawable.img_kalakruti_icon_ivory else R.drawable.img_kalakruti_icon
                    ),
                    contentDescription = "Kalakriti",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit
                )
            }
        }
    }
}

@Composable
fun GlassIconBadge(
    icon: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    iconSize: Dp = 20.dp,
    tint: Color = DeepMaroon,
    containerColor: Color = WarmIvory.copy(alpha = 0.86f),
    borderColor: Color = AntiqueGold.copy(alpha = 0.38f),
    shape: Shape = RoundedCornerShape(13.dp)
) {
    Surface(
        modifier = modifier.size(size),
        shape = shape,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 2.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.45f),
                            Color.Transparent
                        )
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

@Composable
fun HeritageDivider(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        HorizontalDivider(modifier = Modifier.weight(1f), color = HairlineBorder)
        Box(
            modifier = Modifier
                .size(6.dp)
                .background(AntiqueGold, RoundedCornerShape(1.dp))
        )
        HorizontalDivider(modifier = Modifier.weight(1f), color = HairlineBorder)
    }
}

@Composable
fun DemoDataBanner(
    text: String? = null,
    modifier: Modifier = Modifier
) {
    val s = LocalAppStrings.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = AntiqueGoldLight.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .background(AntiqueGold, CircleShape)
            )
            Text(
                text = text ?: s.previewBannerDefault,
                style = MaterialTheme.typography.bodySmall,
                color = DarkBrown
            )
        }
    }
}

@Composable
fun PrimaryHeritageButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    testTag: String? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        modifier = modifier
            .pressScale(interactionSource, enabled = enabled)
            .height(52.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = DeepMaroon,
            contentColor = Color.White,
            disabledContainerColor = HairlineBorder,
            disabledContentColor = MutedBrown
        ),
        contentPadding = PaddingValues(horizontal = 20.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(text = text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun SecondaryHeritageButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    testTag: String? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        modifier = modifier
            .pressScale(interactionSource, enabled = enabled)
            .height(52.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.2.dp, if (enabled) DeepMaroon else HairlineBorder),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = DeepMaroon,
            containerColor = CardSurface
        ),
        contentPadding = PaddingValues(horizontal = 20.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(text = text, style = MaterialTheme.typography.labelLarge)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KalakrutiTopBar(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable () -> Unit = {}
) {
    TopAppBar(
        title = {
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = DarkBrown,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedBrown,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        navigationIcon = {
            if (onBack != null) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = LocalAppStrings.current.backContentDesc,
                        tint = DarkBrown
                    )
                }
            }
        },
        actions = { actions() },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = WarmIvory,
            titleContentColor = DarkBrown
        )
    )
}

@Composable
fun ProductImageView(
    @DrawableRes imageResId: Int?,
    imageUri: String?,
    bitmap: Bitmap? = null,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    BoxWithConstraints(
        modifier = modifier.background(SandBeige),
        contentAlignment = Alignment.Center
    ) {
        val targetW = if (constraints.hasBoundedWidth) constraints.maxWidth.coerceIn(96, 1080) else 720
        val targetH = if (constraints.hasBoundedHeight) constraints.maxHeight.coerceIn(96, 1080) else 720
        val coilScale = if (contentScale == ContentScale.Fit) Scale.FIT else Scale.FILL

        when {
            bitmap != null -> {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = contentDescription,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = contentScale
                )
            }
            !imageUri.isNullOrBlank() -> {
                val context = LocalContext.current
                val request = remember(imageUri, targetW, targetH, coilScale, context) {
                    ImageRequest.Builder(context)
                        .data(imageUri)
                        .size(targetW, targetH)
                        .scale(coilScale)
                        .crossfade(120)
                        .build()
                }
                AsyncImage(
                    model = request,
                    contentDescription = contentDescription,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = contentScale
                )
            }
            imageResId != null -> {
                val context = LocalContext.current
                val request = remember(imageResId, targetW, targetH, coilScale, context) {
                    ImageRequest.Builder(context)
                        .data(imageResId)
                        .size(targetW, targetH)
                        .scale(coilScale)
                        .crossfade(120)
                        .build()
                }
                AsyncImage(
                    model = request,
                    contentDescription = contentDescription,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = contentScale
                )
            }
            else -> {
                Icon(
                    imageVector = Icons.Outlined.Inventory2,
                    contentDescription = contentDescription,
                    tint = MutedBrown,
                    modifier = Modifier.size(32.dp)
                )
            }
        }
    }
}

@Composable
fun ProductStatusBadge(status: ProductStatus) {
    val s = LocalAppStrings.current
    val (bg, fg) = when (status) {
        ProductStatus.PUBLISHED -> HeritageGreenBg to HeritageGreen
        ProductStatus.DRAFT -> HeritageAmberBg to HeritageAmber
        ProductStatus.OUT_OF_STOCK -> HeritageErrorBg to HeritageError
    }
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = bg
    ) {
        Text(
            text = s.productStatus(status),
            style = MaterialTheme.typography.labelMedium,
            color = fg,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun EnquiryStatusBadge(status: EnquiryStatus) {
    val s = LocalAppStrings.current
    val (bg, fg) = when (status) {
        EnquiryStatus.PENDING -> HeritageAmberBg to HeritageAmber
        EnquiryStatus.REPLIED -> HeritageGreenBg to HeritageGreen
        EnquiryStatus.CLOSED -> SandBeige to MutedBrown
    }
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = bg
    ) {
        Text(
            text = s.enquiryStatus(status),
            style = MaterialTheme.typography.labelMedium,
            color = fg,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun AiBadge(label: String? = null) {
    val s = LocalAppStrings.current
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = DeepMaroonSoft
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = DeepMaroon,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = label ?: s.aiBadgeDefault,
                style = MaterialTheme.typography.labelSmall,
                color = DeepMaroon,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun AvatarInitials(
    name: String,
    size: Dp = 44.dp,
    containerColor: Color = DeepMaroonSoft,
    avatarUrl: String? = null
) {
    val initials = name.trim()
        .split(" ")
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercaseChar().toString() }
        .ifBlank { "K" }
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(containerColor)
            .border(1.dp, AntiqueGold.copy(alpha = 0.4f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initials,
            style = MaterialTheme.typography.titleMedium,
            color = DeepMaroon,
            fontWeight = FontWeight.Bold
        )
        if (!avatarUrl.isNullOrBlank()) {
            val context = LocalContext.current
            val request = remember(avatarUrl, context) {
                ImageRequest.Builder(context)
                    .data(avatarUrl)
                    .crossfade(100)
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = "$name profile picture",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
            )
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = DarkBrown
        )
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = DeepMaroon
                )
            }
        }
    }
}

@Composable
fun EmptyStatePanel(
    icon: ImageVector,
    title: String,
    message: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(SandBeige),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = DeepMaroon,
                modifier = Modifier.size(30.dp)
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = DarkBrown,
            textAlign = TextAlign.Center
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MutedBrown,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(4.dp))
            PrimaryHeritageButton(text = actionLabel, onClick = onAction)
        }
    }
}

@Composable
fun ConfirmActionDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    isDestructive: Boolean = true
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardSurface,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = DarkBrown
            )
        },
        text = {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MutedBrown
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isDestructive) HeritageError else DeepMaroon,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(LocalAppStrings.current.cancel, color = DarkBrown)
            }
        }
    )
}

private data class FloatingNavItemSpec(
    val key: String,
    val label: String,
    val icon: ImageVector,
    val selected: Boolean,
    val showBadge: Boolean,
    val testTag: String,
    val onClick: () -> Unit
)

@Composable
private fun FloatingHeritageBottomBar(
    items: List<FloatingNavItemSpec>,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(66.dp),
            shape = RoundedCornerShape(33.dp),
            color = FloatingNavSurface,
            border = BorderStroke(1.2.dp, FrostedHairline),
            shadowElevation = 8.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = 0.40f),
                                Color.Transparent
                            )
                        )
                    )
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                items.forEach { item ->
                    val pillColor by animateColorAsState(
                        targetValue = if (item.selected) FloatingNavIndicator else Color.Transparent,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "nav_pill_${item.key}"
                    )
                    val contentColor by animateColorAsState(
                        targetValue = if (item.selected) DeepMaroon else MutedBrown,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "nav_tint_${item.key}"
                    )
                    val iconScale by animateFloatAsState(
                        targetValue = if (item.selected) 1.08f else 1f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium
                        ),
                        label = "nav_scale_${item.key}"
                    )
                    val interactionSource = remember { MutableInteractionSource() }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(26.dp))
                            .background(pillColor)
                            .then(
                                if (item.selected) {
                                    Modifier.border(
                                        1.dp,
                                        AntiqueGold.copy(alpha = 0.35f),
                                        RoundedCornerShape(26.dp)
                                    )
                                } else Modifier
                            )
                            .clickable(
                                interactionSource = interactionSource,
                                indication = ripple(bounded = true, color = DeepMaroon.copy(alpha = 0.16f)),
                                onClick = item.onClick
                            )
                            .testTag(item.testTag),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp)
                        ) {
                            Box(
                                modifier = Modifier.graphicsLayer {
                                    scaleX = iconScale
                                    scaleY = iconScale
                                }
                            ) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = item.label,
                                    tint = contentColor,
                                    modifier = Modifier.size(22.dp)
                                )
                                if (item.showBadge) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(DeepMaroon)
                                            .border(1.dp, WarmIvory, CircleShape)
                                            .align(Alignment.TopEnd)
                                    )
                                }
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = item.label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = contentColor,
                                fontWeight = if (item.selected) FontWeight.Bold else FontWeight.Medium,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SellerBottomNavigation(
    activeTab: SellerTab,
    onSelect: (SellerTab) -> Unit
) {
    val strings = LocalAppStrings.current
    val items = SellerTab.entries.map { tab ->
        val selected = tab == activeTab
        val localizedLabel = when (tab) {
            SellerTab.HOME -> strings.navHome
            SellerTab.MY_PRODUCTS -> strings.navProducts
            SellerTab.ADD_PRODUCT -> strings.navAdd
            SellerTab.AI_ASSISTANT -> "AI"
            SellerTab.PROFILE -> strings.navProfile
        }
        val icon = when (tab) {
            SellerTab.HOME -> if (selected) Icons.Filled.Home else Icons.Outlined.Home
            SellerTab.MY_PRODUCTS -> if (selected) Icons.Filled.Inventory2 else Icons.Outlined.Inventory2
            SellerTab.ADD_PRODUCT -> if (selected) Icons.Filled.AddCircle else Icons.Outlined.AddCircleOutline
            SellerTab.AI_ASSISTANT -> if (selected) Icons.Rounded.AutoAwesome else Icons.Outlined.AutoAwesome
            SellerTab.PROFILE -> if (selected) Icons.Filled.Person else Icons.Outlined.Person
        }
        FloatingNavItemSpec(
            key = tab.name,
            label = localizedLabel,
            icon = icon,
            selected = selected,
            showBadge = false,
            testTag = "seller_nav_${tab.name.lowercase()}",
            onClick = { onSelect(tab) }
        )
    }
    FloatingHeritageBottomBar(items = items)
}

@Composable
fun BuyerBottomNavigation(
    activeTab: BuyerTab,
    onSelect: (BuyerTab) -> Unit
) {
    val strings = LocalAppStrings.current
    val items = BuyerTab.entries.map { tab ->
        val selected = tab == activeTab
        val localizedLabel = when (tab) {
            BuyerTab.EXPLORE -> strings.navExplore
            BuyerTab.CATEGORIES -> strings.navCategories
            BuyerTab.SAVED -> "Saved"
            BuyerTab.PROFILE -> strings.navProfile
        }
        val icon = when (tab) {
            BuyerTab.EXPLORE -> if (selected) Icons.Filled.Explore else Icons.Outlined.Explore
            BuyerTab.CATEGORIES -> if (selected) Icons.Filled.Category else Icons.Outlined.Category
            BuyerTab.SAVED -> if (selected) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder
            BuyerTab.PROFILE -> if (selected) Icons.Filled.Person else Icons.Outlined.Person
        }
        FloatingNavItemSpec(
            key = tab.name,
            label = localizedLabel,
            icon = icon,
            selected = selected,
            showBadge = false,
            testTag = "buyer_nav_${tab.name.lowercase()}",
            onClick = { onSelect(tab) }
        )
    }
    FloatingHeritageBottomBar(items = items)
}

@Composable
fun SettingsRowItem(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    onClick: () -> Unit,
    tint: Color = DeepMaroon,
    testTag: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .tactileClickable(pressedScale = 0.985f, onClick = onClick)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        GlassIconBadge(
            icon = icon,
            contentDescription = null,
            size = 40.dp,
            iconSize = 20.dp,
            tint = tint,
            containerColor = SandBeige.copy(alpha = 0.72f),
            borderColor = FrostedHairline,
            shape = RoundedCornerShape(12.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = if (tint == HeritageError) HeritageError else DarkBrown
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedBrown
                )
            }
        }
    }
}
