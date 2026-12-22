package com.example.ui.screens.buyer

import androidx.activity.compose.BackHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import com.example.domain.model.ProductReview
import com.example.ui.screens.shared.CreateOrderRequestDialog
import com.example.ui.util.ShareCardHelper
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.CraftCategory
import com.example.domain.model.Product
import com.example.domain.model.ProductStatus
import com.example.domain.model.UserRole
import com.example.ui.components.AiBadge
import com.example.ui.components.AvatarInitials
import com.example.ui.components.DemoDataBanner
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ExploreFeedSkeleton
import com.example.ui.components.KalakrutiLogoBadge
import com.example.ui.components.KalakrutiTopBar
import com.example.ui.components.PrimaryHeritageButton
import com.example.ui.components.ProductImageView
import com.example.ui.components.SecondaryHeritageButton
import com.example.ui.components.SectionHeader
import com.example.ui.components.formatInr
import com.example.ui.components.tactileClickable
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.screens.auth.heritageTextFieldColors
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.AntiqueGoldDark
import com.example.ui.theme.CardSurface
import com.example.ui.theme.DarkBrown
import com.example.ui.theme.DeepMaroon
import com.example.ui.theme.DeepMaroonSoft
import com.example.ui.theme.FrostedCardSurface
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.HeritageGreen
import com.example.ui.theme.MutedBrown
import com.example.ui.theme.SandBeige
import com.example.ui.theme.SubtleCardBorder
import com.example.ui.theme.WarmIvory

@Composable
fun BuyerExploreScreen(
    products: List<Product>,
    searchQuery: String,
    selectedCategory: CraftCategory?,
    savedIds: Set<String>,
    onSearchChange: (String) -> Unit,
    onCategoryFilter: (CraftCategory?) -> Unit,
    onOpenCategory: (CraftCategory) -> Unit,
    onOpenProduct: (String) -> Unit,
    onToggleSave: (String) -> Unit,
    onSeeAllCategories: () -> Unit,
    isLoading: Boolean = false
) {
    val s = LocalAppStrings.current
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    var filterState by remember { mutableStateOf(DiscoveryFilterState()) }
    var showFilterSheet by remember { mutableStateOf(false) }

    val published = remember(products) {
        products.filter { it.status == ProductStatus.PUBLISHED }
    }
    val availableRegions = remember(published) {
        published.mapNotNull { it.sellerLocation.substringAfterLast(",").trim().takeIf(String::isNotBlank) }.distinct()
    }
    val filtered = remember(published, searchQuery, selectedCategory, filterState, s) {
        val base = published.filter { p ->
            val catOk = selectedCategory == null || p.category == selectedCategory
            val q = searchQuery.trim().lowercase()
            val qOk = q.isBlank() ||
                p.title.lowercase().contains(q) ||
                p.sellerName.lowercase().contains(q) ||
                p.sellerLocation.lowercase().contains(q) ||
                p.category.displayName.lowercase().contains(q) ||
                s.categoryName(p.category).lowercase().contains(q) ||
                p.tags.any { it.contains(q) }
            catOk && qOk
        }
        applyDiscoveryFilters(base, filterState)
    }
    val featuredList = remember(published) { published.filter { it.isFeatured }.ifEmpty { published } }
    val heroProduct = featuredList.firstOrNull()
    val secondaryFeatured = remember(featuredList, heroProduct) {
        featuredList.filterNot { it.id == heroProduct?.id }
    }
    val catalogFeed = remember(published, heroProduct) {
        published.filterNot { it.id == heroProduct?.id }.ifEmpty { published }
    }
    val isFilteringActive = searchQuery.isNotBlank() || selectedCategory != null || filterState.activeFilterCount > 0

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmIvory)
            .statusBarsPadding(),
        contentPadding = PaddingValues(bottom = 104.dp + navBarBottom),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Editorial header + Pill Search + Circular Maroon Filter button
        item {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        KalakrutiLogoBadge(size = 42.dp)
                        Column {
                            Text(
                                text = s.appName,
                                style = MaterialTheme.typography.headlineMedium,
                                color = DarkBrown
                            )
                            Text(
                                text = s.exploreSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedBrown
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = CardSurface,
                        border = BorderStroke(1.dp, HairlineBorder),
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .clickable(onClick = onSeeAllCategories)
                    ) {
                        Text(
                            text = s.navCategories,
                            style = MaterialTheme.typography.labelMedium,
                            color = DeepMaroon,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchChange,
                        placeholder = {
                            Text(
                                text = s.searchPlaceholder,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Outlined.Search, contentDescription = null, tint = DeepMaroon)
                        },
                        trailingIcon = {
                            if (searchQuery.isNotBlank()) {
                                IconButton(onClick = { onSearchChange("") }) {
                                    Icon(Icons.Outlined.Close, contentDescription = s.cancel, tint = MutedBrown)
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("explore_search_input"),
                        shape = RoundedCornerShape(28.dp),
                        colors = heritageTextFieldColors().copy(
                            focusedContainerColor = CardSurface,
                            unfocusedContainerColor = CardSurface,
                            focusedIndicatorColor = DeepMaroon,
                            unfocusedIndicatorColor = HairlineBorder
                        )
                    )

                    Box(contentAlignment = Alignment.TopEnd) {
                        Surface(
                            onClick = { showFilterSheet = true },
                            shape = CircleShape,
                            color = DeepMaroon,
                            shadowElevation = 3.dp,
                            modifier = Modifier
                                .size(52.dp)
                                .testTag("explore_filter_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.Tune,
                                    contentDescription = "Filter crafts",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        if (filterState.activeFilterCount > 0) {
                            Surface(
                                shape = CircleShape,
                                color = AntiqueGold,
                                border = BorderStroke(1.5.dp, Color.White),
                                modifier = Modifier.size(18.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "${filterState.activeFilterCount}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                val hasLiveProducts = products.any { !it.id.startsWith("prod_demo_") && !it.sellerId.startsWith("seller_demo_") }
                if (!hasLiveProducts) {
                    DemoDataBanner(text = s.demoCatalogBanner)
                }
            }
        }

        // Clean capsule category selector
        item {
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ExploreCategoryPill(
                    label = s.allCrafts,
                    selected = selectedCategory == null,
                    onClick = { onCategoryFilter(null) }
                )
                CraftCategory.entries.forEach { cat ->
                    ExploreCategoryPill(
                        label = s.categoryShortName(cat),
                        selected = selectedCategory == cat,
                        onClick = { onCategoryFilter(if (selectedCategory == cat) null else cat) }
                    )
                }
            }
        }

        if (isFilteringActive) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${filtered.size} ${s.craftsFoundSuffix}",
                        style = MaterialTheme.typography.titleMedium,
                        color = DarkBrown
                    )
                    if (filterState.activeFilterCount > 0 || selectedCategory != null || searchQuery.isNotBlank()) {
                        TextButton(
                            onClick = {
                                onSearchChange("")
                                onCategoryFilter(null)
                                filterState = DiscoveryFilterState()
                            }
                        ) {
                            Text(s.cancel, color = DeepMaroon)
                        }
                    }
                }
            }
            if (filtered.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Outlined.Search,
                        title = s.noMatchingCraftsTitle,
                        message = s.noMatchingCraftsBody,
                        actionLabel = s.all,
                        onAction = {
                            onSearchChange("")
                            onCategoryFilter(null)
                            filterState = DiscoveryFilterState()
                        }
                    )
                }
            } else {
                items(filtered, key = { it.id }) { product ->
                    MarketplaceListCard(
                        product = product,
                        isSaved = product.id in savedIds,
                        onOpen = { onOpenProduct(product.id) },
                        onToggleSave = { onToggleSave(product.id) },
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }
            }
        } else if (isLoading && published.isEmpty()) {
            item(key = "explore_loading_skeleton") {
                ExploreFeedSkeleton()
            }
        } else if (published.isEmpty()) {
            item(key = "explore_empty_catalog") {
                EmptyStatePanel(
                    icon = Icons.Outlined.Search,
                    title = s.noMatchingCraftsTitle,
                    message = s.noMatchingCraftsBody,
                    actionLabel = s.all,
                    onAction = onSeeAllCategories
                )
            }
        } else {
            // Editorial Featured Hero Showcase Card (Reference 1)
            if (heroProduct != null) {
                item(key = "hero_${heroProduct.id}") {
                    Column(
                        modifier = Modifier.padding(horizontal = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SectionHeader(title = s.featuredCreations)
                        ExploreHeroCard(
                            product = heroProduct,
                            isSaved = heroProduct.id in savedIds,
                            onOpen = { onOpenProduct(heroProduct.id) },
                            onToggleSave = { onToggleSave(heroProduct.id) }
                        )
                    }
                }
            }

            // Secondary Featured horizontal shelf (only distinct items)
            if (secondaryFeatured.isNotEmpty()) {
                item(key = "shelf_featured") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                            SectionHeader(
                                title = s.recommendedForYou,
                                actionLabel = s.all,
                                onAction = onSeeAllCategories
                            )
                        }
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            items(secondaryFeatured, key = { "feat_${it.id}" }) { product ->
                                FeaturedProductCard(
                                    product = product,
                                    isSaved = product.id in savedIds,
                                    onOpen = { onOpenProduct(product.id) },
                                    onToggleSave = { onToggleSave(product.id) }
                                )
                            }
                        }
                    }
                }
            }

            // Deduplicated Catalog List
            item(key = "header_catalog") {
                Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                    SectionHeader(
                        title = s.recentlyAddedByArtisans,
                        actionLabel = s.navCategories,
                        onAction = { onOpenCategory(CraftCategory.POTTERY) }
                    )
                }
            }
            items(catalogFeed, key = { "pub_${it.id}" }, contentType = { "product_row" }) { product ->
                MarketplaceListCard(
                    product = product,
                    isSaved = product.id in savedIds,
                    onOpen = { onOpenProduct(product.id) },
                    onToggleSave = { onToggleSave(product.id) },
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }
        }
    }

    if (showFilterSheet) {
        DiscoveryFilterBottomSheet(
            current = filterState,
            availableRegions = availableRegions,
            onApply = { updated ->
                filterState = updated
                showFilterSheet = false
            },
            onDismiss = { showFilterSheet = false }
        )
    }
}

@Composable
private fun ExploreCategoryPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        color = if (selected) DeepMaroon else CardSurface,
        border = BorderStroke(1.dp, if (selected) DeepMaroon else HairlineBorder),
        shadowElevation = if (selected) 2.dp else 0.dp
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) Color.White else DarkBrown,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
        )
    }
}

@Composable
private fun ExploreHeroCard(
    product: Product,
    isSaved: Boolean,
    onOpen: () -> Unit,
    onToggleSave: () -> Unit
) {
    val s = LocalAppStrings.current
    val bookmarkScale by animateFloatAsState(
        targetValue = if (isSaved) 1.15f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "hero_bookmark_scale"
    )
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(280.dp)
            .clip(RoundedCornerShape(26.dp))
            .tactileClickable(pressedScale = 0.98f, onClick = onOpen)
            .testTag("explore_hero_card_${product.id}"),
        shape = RoundedCornerShape(26.dp),
        color = CardSurface,
        border = BorderStroke(1.dp, HairlineBorder),
        shadowElevation = 4.dp
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            ProductImageView(
                imageResId = product.imageResId,
                imageUri = product.localImageUri,
                contentDescription = product.title,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to Color.Black.copy(alpha = 0.06f),
                                0.45f to Color.Black.copy(alpha = 0.14f),
                                1.0f to Color.Black.copy(alpha = 0.78f)
                            )
                        )
                    )
            )
            // Floating frosted bookmark button
            IconButton(
                onClick = onToggleSave,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.92f),
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = s.savedProducts,
                            tint = if (isSaved) DeepMaroon else DarkBrown,
                            modifier = Modifier
                                .size(19.dp)
                                .graphicsLayer {
                                    scaleX = bookmarkScale
                                    scaleY = bookmarkScale
                                }
                        )
                    }
                }
            }
            // Category badge top-start
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color.White.copy(alpha = 0.92f),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(16.dp)
            ) {
                Text(
                    text = s.categoryName(product.category),
                    style = MaterialTheme.typography.labelSmall,
                    color = DeepMaroon,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
            // Bottom editorial info + pill CTA bar
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = product.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "${product.sellerName} • ${product.sellerLocation}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.88f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (product.reviewCount > 0) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Star,
                                    contentDescription = null,
                                    tint = AntiqueGold,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "%.1f".format(product.averageRating),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = Color.Black.copy(alpha = 0.56f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 18.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = formatInr(product.priceInr),
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = s.craftDetailsTitle,
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White
                            )
                            Surface(
                                shape = CircleShape,
                                color = Color.White,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = s.craftDetailsTitle,
                                        tint = DeepMaroon,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FeaturedProductCard(
    product: Product,
    isSaved: Boolean,
    onOpen: () -> Unit,
    onToggleSave: () -> Unit
) {
    val s = LocalAppStrings.current
    val bookmarkScale by animateFloatAsState(
        targetValue = if (isSaved) 1.14f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "featured_bookmark_scale"
    )
    val bookmarkTint by animateColorAsState(
        targetValue = if (isSaved) DeepMaroon else MutedBrown,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "featured_bookmark_tint"
    )
    Surface(
        modifier = Modifier
            .width(236.dp)
            .clip(RoundedCornerShape(18.dp))
            .tactileClickable(pressedScale = 0.965f, onClick = onOpen)
            .testTag("featured_card_${product.id}"),
        shape = RoundedCornerShape(18.dp),
        color = FrostedCardSurface,
        border = BorderStroke(1.dp, SubtleCardBorder)
    ) {
        Column {
            Box {
                ProductImageView(
                    imageResId = product.imageResId,
                    imageUri = product.localImageUri,
                    contentDescription = product.title,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(164.dp)
                )
                IconButton(
                    onClick = onToggleSave,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = WarmIvory.copy(alpha = 0.92f),
                        border = BorderStroke(1.dp, SubtleCardBorder),
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = s.savedProducts,
                                tint = bookmarkTint,
                                modifier = Modifier
                                    .size(18.dp)
                                    .graphicsLayer {
                                        scaleX = bookmarkScale
                                        scaleY = bookmarkScale
                                    }
                            )
                        }
                    }
                }
            }
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = s.categoryName(product.category),
                    style = MaterialTheme.typography.labelSmall,
                    color = AntiqueGoldDark,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = product.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = DarkBrown,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${s.byPrefix} ${product.sellerName} • ${product.sellerLocation}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedBrown,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = formatInr(product.priceInr),
                    style = MaterialTheme.typography.titleMedium,
                    color = DeepMaroon,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun MarketplaceListCard(
    product: Product,
    isSaved: Boolean,
    onOpen: () -> Unit,
    onToggleSave: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalAppStrings.current
    val bookmarkScale by animateFloatAsState(
        targetValue = if (isSaved) 1.16f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "list_bookmark_scale"
    )
    val bookmarkTint by animateColorAsState(
        targetValue = if (isSaved) DeepMaroon else MutedBrown,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "list_bookmark_tint"
    )
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .tactileClickable(pressedScale = 0.975f, onClick = onOpen)
            .testTag("product_card_${product.id}"),
        shape = RoundedCornerShape(16.dp),
        color = FrostedCardSurface,
        border = BorderStroke(1.dp, SubtleCardBorder)
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ProductImageView(
                imageResId = product.imageResId,
                imageUri = product.localImageUri,
                contentDescription = product.title,
                modifier = Modifier
                    .size(88.dp)
                    .clip(RoundedCornerShape(12.dp))
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = s.categoryName(product.category),
                        style = MaterialTheme.typography.labelSmall,
                        color = AntiqueGoldDark,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (product.createdWithAi) AiBadge(s.aiBadgeShort)
                }
                Text(
                    text = product.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = DarkBrown,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${product.sellerName} • ${product.sellerLocation}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedBrown,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = formatInr(product.priceInr),
                    style = MaterialTheme.typography.titleMedium,
                    color = DeepMaroon,
                    fontWeight = FontWeight.Bold
                )
            }
            IconButton(onClick = onToggleSave) {
                Icon(
                    imageVector = if (isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                    contentDescription = s.savedProducts,
                    tint = bookmarkTint,
                    modifier = Modifier.graphicsLayer {
                        scaleX = bookmarkScale
                        scaleY = bookmarkScale
                    }
                )
            }
        }
    }
}

@Composable
fun CategoriesGridScreen(
    products: List<Product>,
    onOpenCategory: (CraftCategory) -> Unit
) {
    val s = LocalAppStrings.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmIvory)
            .statusBarsPadding()
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(14.dp))
        Text(
            text = s.craftCategoriesTitle,
            style = MaterialTheme.typography.headlineLarge,
            color = DarkBrown
        )
        Text(
            text = s.craftCategoriesSubtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MutedBrown
        )
        Spacer(Modifier.height(16.dp))

        val countsByCategory = remember(products) {
            products
                .filter { it.status == ProductStatus.PUBLISHED }
                .groupingBy { it.category }
                .eachCount()
        }

        val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 104.dp + navBarBottom)
        ) {
            items(CraftCategory.entries, key = { it.name }) { category ->
                val count = countsByCategory[category] ?: 0
                val thumbRes = when (category) {
                    CraftCategory.POTTERY -> R.drawable.img_cat_pottery
                    CraftCategory.HANDLOOM -> R.drawable.img_cat_handloom
                    CraftCategory.METALCRAFT -> R.drawable.img_cat_brass
                    CraftCategory.WOODCRAFT -> R.drawable.img_cat_woodcraft
                    CraftCategory.PAINTING -> R.drawable.img_cat_folk_painting
                    CraftCategory.JEWELLERY -> R.drawable.img_cat_jewellery
                }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .tactileClickable(pressedScale = 0.965f) { onOpenCategory(category) }
                        .testTag("category_card_${category.name.lowercase()}"),
                    shape = RoundedCornerShape(18.dp),
                    color = FrostedCardSurface,
                    border = BorderStroke(1.dp, SubtleCardBorder)
                ) {
                    Column {
                        ProductImageView(
                            imageResId = thumbRes,
                            imageUri = null,
                            contentDescription = s.categoryName(category),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(104.dp)
                        )
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = s.categoryName(category),
                                style = MaterialTheme.typography.titleMedium,
                                color = DarkBrown,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = s.categoryRegion(category),
                                style = MaterialTheme.typography.labelSmall,
                                color = AntiqueGoldDark,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = s.listingCountText(count),
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedBrown
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CategoryProductsScreen(
    category: CraftCategory,
    products: List<Product>,
    savedIds: Set<String>,
    onBack: () -> Unit,
    onOpenProduct: (String) -> Unit,
    onToggleSave: (String) -> Unit
) {
    val s = LocalAppStrings.current
    BackHandler(onBack = onBack)
    var filterState by remember { mutableStateOf(DiscoveryFilterState()) }
    var showFilterSheet by remember { mutableStateOf(false) }
    val categoryItems = remember(products, category) {
        products.filter { it.status == ProductStatus.PUBLISHED && it.category == category }
    }
    val availableRegions = remember(categoryItems) {
        categoryItems.mapNotNull { it.sellerLocation.substringAfterLast(",").trim().takeIf(String::isNotBlank) }.distinct().sorted()
    }
    val itemsList = remember(categoryItems, filterState) {
        applyDiscoveryFilters(categoryItems, filterState)
    }

    if (showFilterSheet) {
        DiscoveryFilterBottomSheet(
            current = filterState,
            availableRegions = availableRegions,
            onApply = { filterState = it },
            onDismiss = { showFilterSheet = false }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmIvory)
            .navigationBarsPadding()
    ) {
        KalakrutiTopBar(
            title = s.categoryName(category),
            subtitle = s.categoryRegion(category),
            onBack = onBack
        )
        if (categoryItems.isNotEmpty()) {
            SortFilterBar(
                filter = filterState,
                resultCount = itemsList.size,
                onOpenSheet = { showFilterSheet = true },
                onQuickSortSelect = { option -> filterState = filterState.copy(sortOption = option) },
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
            )
        }
        if (itemsList.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.Outlined.Search,
                title = s.noCategoryListingsTitle,
                message = s.noCategoryListingsBody
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(itemsList, key = { it.id }) { product ->
                    MarketplaceListCard(
                        product = product,
                        isSaved = product.id in savedIds,
                        onOpen = { onOpenProduct(product.id) },
                        onToggleSave = { onToggleSave(product.id) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProductDetailScreen(
    product: Product,
    viewerRole: UserRole,
    isSaved: Boolean,
    reviews: List<ProductReview> = emptyList(),
    isVerifiedBuyer: Boolean = false,
    defaultShippingAddress: String = "",
    onBack: () -> Unit,
    onToggleSave: () -> Unit,
    onRequestOrder: (quantity: Int, shippingAddress: String, buyerNote: String) -> Unit = { _, _, _ -> },
    onSubmitReview: (rating: Int, comment: String) -> Unit = { _, _ -> },
    onEditAsSeller: () -> Unit
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    BackHandler(onBack = onBack)
    var showOrderDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CardSurface)
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
        ) {
            // Full-bleed hero image gallery with floating circular white controls (Reference 1)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(330.dp)
            ) {
                ProductImageGallery(
                    product = product,
                    modifier = Modifier.fillMaxSize()
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("back_button")
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.94f),
                            shadowElevation = 3.dp,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = s.backContentDesc,
                                    tint = DarkBrown,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        IconButton(
                            onClick = { ShareCardHelper.shareProductCard(context, product) },
                            modifier = Modifier.testTag("detail_share_card_button")
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.94f),
                                shadowElevation = 3.dp,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.Share,
                                        contentDescription = "Share craft card",
                                        tint = DeepMaroon,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }
                        if (viewerRole == UserRole.BUYER) {
                            val detailBookmarkScale by animateFloatAsState(
                                targetValue = if (isSaved) 1.16f else 1f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMedium
                                ),
                                label = "detail_bookmark_scale"
                            )
                            val detailBookmarkTint by animateColorAsState(
                                targetValue = if (isSaved) DeepMaroon else DarkBrown,
                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                label = "detail_bookmark_tint"
                            )
                            IconButton(onClick = onToggleSave) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color.White.copy(alpha = 0.94f),
                                    shadowElevation = 3.dp,
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                            contentDescription = s.savedProducts,
                                            tint = detailBookmarkTint,
                                            modifier = Modifier
                                                .size(19.dp)
                                                .graphicsLayer {
                                                    scaleX = detailBookmarkScale
                                                    scaleY = detailBookmarkScale
                                                }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Crisp white overlapping detail sheet
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .offset(y = (-24).dp),
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                color = CardSurface
            ) {
                Column(
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(shape = RoundedCornerShape(16.dp), color = SandBeige) {
                        Text(
                            text = s.categoryName(product.category),
                            style = MaterialTheme.typography.labelMedium,
                            color = DarkBrown,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    if (product.createdWithAi) AiBadge(s.aiBadgeCatalogued)
                    RatingSummaryPill(
                        averageRating = product.averageRating,
                        reviewCount = product.reviewCount
                    )
                }

                Text(
                    text = product.title,
                    style = MaterialTheme.typography.headlineLarge,
                    color = DarkBrown
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = formatInr(product.priceInr),
                        style = MaterialTheme.typography.displaySmall,
                        color = DeepMaroon
                    )
                    Text(
                        text = if (product.availableQuantity > 0) {
                            "${product.availableQuantity} ${s.inStockSuffix}"
                        } else {
                            s.statusOutOfStock
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = if (product.availableQuantity > 0) HeritageGreen else MutedBrown
                    )
                }

                Text(
                    text = product.description,
                    style = MaterialTheme.typography.bodyLarge,
                    color = DarkBrown
                )

                if (product.materialsNote.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = SandBeige.copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = s.materialsFinishTitle,
                                style = MaterialTheme.typography.labelLarge,
                                color = DeepMaroon
                            )
                            Text(
                                text = product.materialsNote,
                                style = MaterialTheme.typography.bodySmall,
                                color = DarkBrown
                            )
                        }
                    }
                }

                if (product.tags.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        product.tags.forEach { tag ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = CardSurface,
                                border = BorderStroke(1.dp, SubtleCardBorder)
                            ) {
                                Text(
                                    text = "#$tag",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MutedBrown,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }

                // Artisan card
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = CardSurface,
                    border = BorderStroke(1.dp, SubtleCardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AvatarInitials(
                            name = product.sellerName,
                            size = 48.dp,
                            avatarUrl = product.sellerAvatarUrl
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = product.sellerName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = DarkBrown
                                )
                                Icon(
                                    Icons.Outlined.Verified,
                                    contentDescription = s.verifiedArtisan,
                                    tint = AntiqueGold,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.LocationOn,
                                    contentDescription = null,
                                    tint = MutedBrown,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = product.sellerLocation,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MutedBrown
                                )
                            }
                        }
                    }
                }

                // Verified Buyer Reviews
                ProductReviewsSection(
                    reviews = reviews,
                    canWriteReview = viewerRole == UserRole.BUYER,
                    isVerifiedBuyer = isVerifiedBuyer,
                    onSubmitReview = onSubmitReview
                )
                }
            }
        }

        // Bottom CTA bar
        Surface(
            color = CardSurface,
            shadowElevation = 6.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (viewerRole == UserRole.SELLER) {
                    PrimaryHeritageButton(
                        text = s.editThisListing,
                        onClick = onEditAsSeller,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "detail_edit_button"
                    )
                } else {
                    val isInStock = product.availableQuantity > 0 &&
                        product.status != com.example.domain.model.ProductStatus.OUT_OF_STOCK
                    PrimaryHeritageButton(
                        text = stringResource(if (isInStock) R.string.action_order_now else R.string.status_out_of_stock),
                        icon = Icons.Outlined.ShoppingBag,
                        enabled = isInStock,
                        onClick = { showOrderDialog = true },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "detail_request_order_button"
                    )
                }
            }
        }
    }

    if (showOrderDialog) {
        CreateOrderRequestDialog(
            product = product,
            defaultAddress = defaultShippingAddress,
            onDismiss = { showOrderDialog = false },
            onSubmit = { qty, addr, note ->
                showOrderDialog = false
                onRequestOrder(qty, addr, note)
            }
        )
    }
}
