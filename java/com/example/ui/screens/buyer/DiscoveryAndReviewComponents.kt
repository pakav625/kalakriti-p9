package com.example.ui.screens.buyer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.RateReview
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.Product
import com.example.domain.model.ProductReview
import com.example.domain.model.ProductSortOption
import com.example.ui.components.AvatarInitials
import com.example.ui.components.ProductImageView
import com.example.ui.components.formatInr
import com.example.ui.screens.auth.heritageTextFieldColors
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.CardSurface
import com.example.ui.theme.DarkBrown
import com.example.ui.theme.DeepMaroon
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.HeritageGreen
import com.example.ui.theme.MutedBrown
import com.example.ui.theme.SandBeige
import com.example.ui.theme.WarmIvory

data class DiscoveryFilterState(
    val sortOption: ProductSortOption = ProductSortOption.FEATURED,
    val selectedRegion: String? = null,
    val maxPriceInr: Double? = null,
    val inStockOnly: Boolean = false
) {
    val activeFilterCount: Int
        get() = listOfNotNull(selectedRegion, maxPriceInr).size + if (inStockOnly) 1 else 0
}

fun applyDiscoveryFilters(
    items: List<Product>,
    filter: DiscoveryFilterState
): List<Product> {
    val filtered = items.filter { product ->
        val matchesRegion = filter.selectedRegion == null ||
            product.sellerLocation.contains(filter.selectedRegion, ignoreCase = true)
        val matchesPrice = filter.maxPriceInr == null || product.priceInr <= filter.maxPriceInr
        val matchesStock = !filter.inStockOnly || product.availableQuantity > 0
        matchesRegion && matchesPrice && matchesStock
    }
    return when (filter.sortOption) {
        ProductSortOption.FEATURED -> filtered.sortedByDescending { it.isFeatured }
        ProductSortOption.PRICE_LOW_HIGH -> filtered.sortedBy { it.priceInr }
        ProductSortOption.PRICE_HIGH_LOW -> filtered.sortedByDescending { it.priceInr }
        ProductSortOption.TOP_RATED -> filtered.sortedByDescending {
            it.averageRating * 10 + it.reviewCount.coerceAtMost(9)
        }
        ProductSortOption.NEWEST -> filtered
    }
}

@Composable
fun SortFilterBar(
    filter: DiscoveryFilterState,
    resultCount: Int,
    onOpenSheet: () -> Unit,
    onQuickSortSelect: (ProductSortOption) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            modifier = Modifier
                .clip(RoundedCornerShape(18.dp))
                .clickable(onClick = onOpenSheet)
                .testTag("discovery_filter_button"),
            shape = RoundedCornerShape(18.dp),
            color = if (filter.activeFilterCount > 0) DeepMaroon else CardSurface,
            border = BorderStroke(
                1.dp,
                if (filter.activeFilterCount > 0) DeepMaroon else HairlineBorder
            )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.FilterList,
                    contentDescription = "Filters",
                    tint = if (filter.activeFilterCount > 0) Color.White else DeepMaroon,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (filter.activeFilterCount > 0) {
                        "Filters (${filter.activeFilterCount})"
                    } else {
                        "Filters"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = if (filter.activeFilterCount > 0) Color.White else DarkBrown
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = SandBeige
        ) {
            Text(
                text = "$resultCount crafts",
                style = MaterialTheme.typography.labelMedium,
                color = DarkBrown,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
            )
        }

        ProductSortOption.entries.forEach { option ->
            val selected = filter.sortOption == option
            FilterChip(
                selected = selected,
                onClick = { onQuickSortSelect(option) },
                label = {
                    Text(
                        text = option.label,
                        style = MaterialTheme.typography.labelMedium
                    )
                },
                leadingIcon = if (selected) {
                    {
                        Icon(
                            imageVector = Icons.Outlined.SwapVert,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                } else {
                    null
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = DeepMaroon.copy(alpha = 0.12f),
                    selectedLabelColor = DeepMaroon,
                    selectedLeadingIconColor = DeepMaroon
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = selected,
                    borderColor = HairlineBorder,
                    selectedBorderColor = DeepMaroon.copy(alpha = 0.5f)
                )
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscoveryFilterBottomSheet(
    current: DiscoveryFilterState,
    availableRegions: List<String>,
    onApply: (DiscoveryFilterState) -> Unit,
    onDismiss: () -> Unit
) {
    var sortOption by remember { mutableStateOf(current.sortOption) }
    var selectedRegion by remember { mutableStateOf(current.selectedRegion) }
    var maxPriceSlider by remember {
        mutableFloatStateOf((current.maxPriceInr ?: 25000.0).toFloat().coerceIn(500f, 25000f))
    }
    var useMaxPrice by remember { mutableStateOf(current.maxPriceInr != null) }
    var inStockOnly by remember { mutableStateOf(current.inStockOnly) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = WarmIvory
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Sort & Filter Crafts",
                    style = MaterialTheme.typography.headlineSmall,
                    color = DarkBrown
                )
                TextButton(
                    onClick = {
                        sortOption = ProductSortOption.FEATURED
                        selectedRegion = null
                        useMaxPrice = false
                        maxPriceSlider = 25000f
                        inStockOnly = false
                    }
                ) {
                    Text("Reset", color = DeepMaroon)
                }
            }

            Text(
                text = "Sort by",
                style = MaterialTheme.typography.labelLarge,
                color = DarkBrown
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ProductSortOption.entries.forEach { option ->
                    FilterChip(
                        selected = sortOption == option,
                        onClick = { sortOption = option },
                        label = { Text(option.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = DeepMaroon,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }

            if (availableRegions.isNotEmpty()) {
                Text(
                    text = "Region / Craft Cluster",
                    style = MaterialTheme.typography.labelLarge,
                    color = DarkBrown
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = selectedRegion == null,
                        onClick = { selectedRegion = null },
                        label = { Text("All Regions") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = DeepMaroon,
                            selectedLabelColor = Color.White
                        )
                    )
                    availableRegions.forEach { region ->
                        FilterChip(
                            selected = selectedRegion == region,
                            onClick = { selectedRegion = if (selectedRegion == region) null else region },
                            label = { Text(region) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = DeepMaroon,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Maximum Price",
                        style = MaterialTheme.typography.labelLarge,
                        color = DarkBrown
                    )
                    Text(
                        text = if (useMaxPrice) "Up to ${formatInr(maxPriceSlider.toDouble())}" else "Any price",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedBrown
                    )
                }
                Switch(
                    checked = useMaxPrice,
                    onCheckedChange = { useMaxPrice = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = DeepMaroon
                    )
                )
            }
            if (useMaxPrice) {
                Slider(
                    value = maxPriceSlider,
                    onValueChange = { maxPriceSlider = it },
                    valueRange = 500f..25000f,
                    colors = SliderDefaults.colors(
                        thumbColor = DeepMaroon,
                        activeTrackColor = DeepMaroon,
                        inactiveTrackColor = HairlineBorder
                    )
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "In-stock only",
                    style = MaterialTheme.typography.labelLarge,
                    color = DarkBrown
                )
                Switch(
                    checked = inStockOnly,
                    onCheckedChange = { inStockOnly = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = DeepMaroon
                    )
                )
            }

            Button(
                onClick = {
                    onApply(
                        DiscoveryFilterState(
                            sortOption = sortOption,
                            selectedRegion = selectedRegion,
                            maxPriceInr = if (useMaxPrice) maxPriceSlider.toDouble() else null,
                            inStockOnly = inStockOnly
                        )
                    )
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = DeepMaroon,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("apply_discovery_filters_button")
            ) {
                Text("Apply Filters")
            }
        }
    }
}

@Composable
fun ProductImageGallery(
    product: Product,
    modifier: Modifier = Modifier
) {
    val slides = remember(product.imageResId, product.localImageUri, product.additionalImageUris) {
        buildList<Pair<Int?, String?>> {
            add(product.imageResId to product.localImageUri)
            product.additionalImageUris.forEach { uri ->
                if (uri.isNotBlank() && uri != product.localImageUri) {
                    add(null to uri)
                }
            }
        }
    }
    val pagerState = rememberPagerState(pageCount = { slides.size })

    Box(modifier = modifier.fillMaxWidth()) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val (resId, uri) = slides[page]
            ProductImageView(
                imageResId = resId,
                imageUri = uri,
                contentDescription = "${product.title} photo ${page + 1}",
                modifier = Modifier.fillMaxSize()
            )
        }

        if (slides.size > 1) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = DarkBrown.copy(alpha = 0.72f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
            ) {
                Text(
                    text = "${pagerState.currentPage + 1} / ${slides.size}",
                    style = MaterialTheme.typography.labelSmall,
                    color = WarmIvory,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }

            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 12.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(DarkBrown.copy(alpha = 0.45f))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(slides.size) { idx ->
                    val active = pagerState.currentPage == idx
                    Box(
                        modifier = Modifier
                            .size(if (active) 8.dp else 6.dp)
                            .clip(CircleShape)
                            .background(if (active) WarmIvory else WarmIvory.copy(alpha = 0.5f))
                    )
                }
            }
        }
    }
}

@Composable
fun RatingSummaryPill(
    averageRating: Double,
    reviewCount: Int,
    modifier: Modifier = Modifier
) {
    if (reviewCount <= 0) return
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = SandBeige
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Star,
                contentDescription = null,
                tint = AntiqueGold,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = "${"%.1f".format(averageRating)} ($reviewCount)",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = DarkBrown
            )
        }
    }
}

@Composable
fun ProductReviewsSection(
    reviews: List<ProductReview>,
    canWriteReview: Boolean,
    isVerifiedBuyer: Boolean,
    onSubmitReview: (rating: Int, comment: String) -> Unit
) {
    var showReviewDialog by remember { mutableStateOf(false) }
    val avg = remember(reviews) {
        if (reviews.isEmpty()) 0.0 else reviews.map { it.rating }.average()
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = CardSurface,
        border = BorderStroke(1.dp, HairlineBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Buyer Reviews",
                        style = MaterialTheme.typography.titleMedium,
                        color = DarkBrown
                    )
                    if (reviews.isNotEmpty()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Star,
                                contentDescription = null,
                                tint = AntiqueGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "${"%.1f".format(avg)} • ${reviews.size} ${if (reviews.size == 1) "review" else "reviews"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedBrown
                            )
                        }
                    } else {
                        Text(
                            text = "No reviews yet — be the first to share",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedBrown
                        )
                    }
                }
                if (canWriteReview) {
                    TextButton(
                        onClick = { showReviewDialog = true },
                        modifier = Modifier.testTag("write_review_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.RateReview,
                            contentDescription = null,
                            tint = DeepMaroon,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Write Review", color = DeepMaroon)
                    }
                }
            }

            reviews.forEach { review ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = WarmIvory,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AvatarInitials(
                                name = review.reviewerName,
                                size = 30.dp,
                                avatarUrl = review.reviewerAvatarUrl
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = review.reviewerName,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = DarkBrown
                                    )
                                    if (review.isVerifiedBuyer) {
                                        Icon(
                                            imageVector = Icons.Outlined.Verified,
                                            contentDescription = "Verified Buyer",
                                            tint = HeritageGreen,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "Verified",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = HeritageGreen
                                        )
                                    }
                                }
                                Text(
                                    text = review.createdAtLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MutedBrown
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                                repeat(5) { idx ->
                                    Icon(
                                        imageVector = if (idx < review.rating) {
                                            Icons.Filled.Star
                                        } else {
                                            Icons.Outlined.StarOutline
                                        },
                                        contentDescription = null,
                                        tint = AntiqueGold,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                        if (review.comment.isNotBlank()) {
                            Text(
                                text = review.comment,
                                style = MaterialTheme.typography.bodySmall,
                                color = DarkBrown
                            )
                        }
                    }
                }
            }
        }
    }

    if (showReviewDialog) {
        WriteReviewDialog(
            isVerifiedBuyer = isVerifiedBuyer,
            onDismiss = { showReviewDialog = false },
            onSubmit = { rating, comment ->
                showReviewDialog = false
                onSubmitReview(rating, comment)
            }
        )
    }
}

@Composable
private fun WriteReviewDialog(
    isVerifiedBuyer: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (Int, String) -> Unit
) {
    var selectedRating by remember { mutableIntStateOf(5) }
    var comment by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardSurface,
        title = {
            Column {
                Text(
                    text = "Share Your Review",
                    style = MaterialTheme.typography.headlineSmall,
                    color = DarkBrown
                )
                if (isVerifiedBuyer) {
                    Text(
                        text = "Verified purchase badge will be added",
                        style = MaterialTheme.typography.labelSmall,
                        color = HeritageGreen
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    (1..5).forEach { star ->
                        IconButton(
                            onClick = { selectedRating = star },
                            modifier = Modifier.testTag("review_star_$star")
                        ) {
                            Icon(
                                imageVector = if (star <= selectedRating) {
                                    Icons.Filled.Star
                                } else {
                                    Icons.Outlined.StarOutline
                                },
                                contentDescription = "$star stars",
                                tint = AntiqueGold,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = comment,
                    onValueChange = { comment = it },
                    label = { Text("Craftsmanship, finish & packaging") },
                    minLines = 3,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("review_comment_input"),
                    colors = heritageTextFieldColors()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(selectedRating, comment.trim()) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = DeepMaroon,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("submit_review_button")
            ) {
                Text("Post Review")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = DarkBrown)
            }
        }
    )
}
