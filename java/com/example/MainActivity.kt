package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.UserRole
import com.example.firebase.configureAppCheck
import com.example.ui.components.BuyerBottomNavigation
import com.example.ui.components.KalakrutiImageLoader
import com.example.ui.components.RetryBanner
import com.example.ui.components.SellerBottomNavigation
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.i18n.stringsFor
import com.example.ui.screens.auth.AuthScreen
import com.example.ui.screens.auth.OnboardingScreen
import com.example.ui.screens.auth.RoleSelectionScreen
import com.example.ui.screens.auth.SplashScreen
import com.example.ui.screens.auth.WelcomeScreen
import com.example.ui.screens.buyer.BuyerExploreScreen
import com.example.ui.screens.buyer.CategoriesGridScreen
import com.example.ui.screens.buyer.CategoryProductsScreen
import com.example.ui.screens.buyer.ProductDetailScreen
import com.example.ui.screens.seller.AddProductChooserScreen
import com.example.ui.screens.seller.AiProductWorkflowScreen
import com.example.ui.screens.seller.ManualProductFormScreen
import com.example.ui.screens.seller.ProductImageEditorScreen
import com.example.ui.screens.seller.ProductPreviewScreen
import com.example.ui.screens.seller.PublishSuccessScreen
import com.example.ui.screens.seller.SellerHomeScreen
import com.example.ui.screens.seller.SellerInventoryScreen
import com.example.ui.screens.shared.ContactSupportScreen
import com.example.ui.screens.shared.EditProfileScreen
import com.example.ui.screens.shared.BuyerOrderConfirmationDialog
import com.example.ui.screens.shared.InfoDocumentScreen
import com.example.ui.screens.shared.KalakrutiAiChatScreen
import com.example.ui.screens.shared.LanguageSettingsScreen
import com.example.ui.screens.shared.OrderDetailScreen
import com.example.ui.screens.shared.OrdersListScreen
import com.example.ui.screens.shared.ProfileScreen
import com.example.ui.screens.shared.SavedProductsScreen
import com.example.ui.utils.WhatsAppLaunchResult
import com.example.ui.theme.CardSurface
import com.example.ui.theme.DarkBrown
import com.example.ui.theme.DeepMaroon
import com.example.ui.theme.KalakrutiTheme
import com.example.ui.theme.MutedBrown
import com.example.ui.theme.SubtleCardBorder
import com.example.ui.theme.WarmIvory
import com.example.ui.utils.WhatsAppLauncher
import com.example.ui.viewmodel.AppDestination
import com.example.ui.viewmodel.BuyerTab
import com.example.ui.viewmodel.KalakrutiViewModel
import com.example.ui.viewmodel.SellerTab
import com.example.ui.viewmodel.WhatsAppHandoffState

class MainActivity : ComponentActivity() {
    private val kalakrutiViewModel: KalakrutiViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Retain Firebase App Check solely for Gemini product cataloguing via Firebase AI Logic.
        configureAppCheck(this, intent)
        KalakrutiImageLoader.ensureConfigured(applicationContext)

        enableEdgeToEdge()
        setContent {
            KalakrutiTheme {
                KalakrutiRootApp(vm = kalakrutiViewModel)
            }
        }
    }
}

@Composable
private fun KalakrutiRootApp(vm: KalakrutiViewModel) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val products by vm.products.collectAsStateWithLifecycle()
    val aiMessages by vm.aiMessages.collectAsStateWithLifecycle()
    val savedIds by vm.savedProductIds.collectAsStateWithLifecycle()
    val activity by vm.sellerActivity.collectAsStateWithLifecycle()
    val orders by vm.orders.collectAsStateWithLifecycle()
    val pendingSyncOrderIds by vm.pendingSyncOrderIds.collectAsStateWithLifecycle()
    val reviews by vm.reviews.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val appStrings = remember(state.appLanguage) { stringsFor(state.appLanguage) }

    LaunchedEffect(Unit) {
        vm.toastEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(Unit) {
        vm.attemptSilentSignInIfNeeded(context)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> vm.onAppResumed()
                Lifecycle.Event.ON_PAUSE -> vm.onAppPaused()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            vm.onAppPaused()
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val pendingHandoff = state.whatsAppHandoff
    LaunchedEffect(pendingHandoff) {
        if (pendingHandoff is WhatsAppHandoffState.ReadyToLaunch) {
            val result = WhatsAppLauncher.launchOrderMessage(
                context = context,
                rawSellerPhone = pendingHandoff.sellerPhone,
                message = pendingHandoff.message
            )
            vm.reportWhatsAppLaunchResult(pendingHandoff, result)
        }
    }

    val sellerStateHolder = rememberSaveableStateHolder()
    val buyerStateHolder = rememberSaveableStateHolder()

    val isShellDestination = state.currentDestination is AppDestination.SellerShell ||
        state.currentDestination is AppDestination.BuyerShell

    var initialExploreSkeletonActive by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf(true)
    }
    LaunchedEffect(
        products.isNotEmpty(),
        state.retryBanner,
        state.isSupabaseConfigured,
        state.isSupabaseSetupPending
    ) {
        if (products.isNotEmpty() ||
            state.retryBanner != null ||
            !state.isSupabaseConfigured ||
            state.isSupabaseSetupPending
        ) {
            initialExploreSkeletonActive = false
        } else {
            kotlinx.coroutines.delay(900L)
            initialExploreSkeletonActive = false
        }
    }
    val showExploreSkeleton = initialExploreSkeletonActive &&
        products.isEmpty() &&
        state.isSupabaseConfigured &&
        !state.isSupabaseSetupPending &&
        state.retryBanner == null

    CompositionLocalProvider(LocalAppStrings provides appStrings) {
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = WarmIvory,
        snackbarHost = {
            val isBannerVisible = state.retryBanner != null &&
                state.currentDestination !is AppDestination.Splash &&
                state.currentDestination !is AppDestination.Welcome
            val hasBottomBar = isShellDestination || when (state.currentDestination) {
                is AppDestination.ProductDetail,
                is AppDestination.OrderDetail,
                is AppDestination.KalakrutiAiChat -> true
                else -> false
            }
            val snackbarBottomOffset = when {
                isBannerVisible && hasBottomBar -> 172.dp
                isBannerVisible -> 88.dp
                hasBottomBar -> 94.dp
                else -> 8.dp
            }
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = DarkBrown,
                    contentColor = WarmIvory,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(
                            start = 12.dp,
                            end = 12.dp,
                            top = 8.dp,
                            bottom = snackbarBottomOffset
                        )
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = if (isShellDestination) 0.dp else innerPadding.calculateBottomPadding())
        ) {
            AnimatedContent(
                targetState = state.currentDestination,
                transitionSpec = {
                    val isShellOrSplashTransition =
                        initialState is AppDestination.Splash ||
                            targetState is AppDestination.SellerShell ||
                            targetState is AppDestination.BuyerShell ||
                            targetState is AppDestination.Auth ||
                            targetState is AppDestination.Welcome
                    if (isShellOrSplashTransition) {
                        fadeIn(tween(150, easing = FastOutSlowInEasing)) togetherWith
                            fadeOut(tween(120, easing = FastOutSlowInEasing))
                    } else {
                        val isBackNavigation = targetState in state.backStack
                        if (isBackNavigation) {
                            (slideInHorizontally(tween(200, easing = FastOutSlowInEasing)) { -it / 5 } +
                                fadeIn(tween(180))) togetherWith
                                (slideOutHorizontally(tween(180, easing = FastOutSlowInEasing)) { it / 4 } +
                                    fadeOut(tween(140)))
                        } else {
                            (slideInHorizontally(tween(200, easing = FastOutSlowInEasing)) { it / 5 } +
                                fadeIn(tween(180))) togetherWith
                                (slideOutHorizontally(tween(180, easing = FastOutSlowInEasing)) { -it / 6 } +
                                    fadeOut(tween(140)))
                        }
                    }
                },
                label = "destination_transition"
            ) { dest ->
            when (dest) {
                is AppDestination.Splash -> SplashScreen()

                is AppDestination.Welcome -> WelcomeScreen(
                    onGetStarted = { vm.navigateTo(AppDestination.Auth) },
                    onOpenLanguage = { vm.navigateTo(AppDestination.LanguageSettings) },
                    selectedLanguage = state.appLanguage
                )

                is AppDestination.Auth -> AuthScreen(
                    isBusy = state.isAuthBusy,
                    errorMessage = state.authError,
                    onBack = { vm.navigateTo(AppDestination.Welcome, clearStack = true) },
                    onGoogleSignIn = { vm.signInWithGoogle(context) },
                    onClearError = vm::clearAuthError,
                    selectedLanguage = state.appLanguage,
                    onOpenLanguage = { vm.navigateTo(AppDestination.LanguageSettings) }
                )

                is AppDestination.RoleSelection -> RoleSelectionScreen(
                    onSelectRole = vm::selectRole,
                    onBack = vm::signOut,
                    isMandatory = true
                )

                is AppDestination.Onboarding -> OnboardingScreen(
                    role = dest.role,
                    initialName = state.profile?.fullName.orEmpty(),
                    initialWhatsApp = state.profile?.phoneNumber.orEmpty(),
                    initialShippingAddress = state.profile?.shippingAddress.orEmpty(),
                    initialCity = state.profile?.city.orEmpty(),
                    initialState = state.profile?.state.orEmpty(),
                    initialPinCode = state.profile?.pinCode.orEmpty(),
                    isBusy = state.isAuthBusy,
                    onBack = vm::navigateBack,
                    onSignOut = vm::signOut,
                    onFinish = { role, name, whatsapp, shippingAddress, city, stateName, pinCode, specialty, bio ->
                        vm.completeOnboarding(
                            role = role,
                            fullName = name,
                            whatsappNumber = whatsapp,
                            shippingAddress = shippingAddress,
                            city = city,
                            state = stateName,
                            pinCode = pinCode,
                            specialty = specialty,
                            bio = bio
                        )
                    }
                )

                is AppDestination.SellerShell -> {
                    val baseProfile = state.profile ?: return@AnimatedContent
                    val notifications by vm.notifications.collectAsStateWithLifecycle()
                    val profile = if (!state.pendingAvatarUri.isNullOrBlank()) {
                        baseProfile.copy(avatarUrl = state.pendingAvatarUri)
                    } else baseProfile
                    val sellerProducts = remember(products, profile.id) {
                        products.filter { it.sellerId == profile.id }
                    }
                    val sellerOrders = remember(orders, profile.id) {
                        orders.filter { it.sellerId == profile.id }
                    }
                    val activeOrdersCount = remember(sellerOrders) {
                        sellerOrders.count {
                            it.status != com.example.domain.model.OrderStatus.DELIVERED &&
                                it.status != com.example.domain.model.OrderStatus.CANCELLED
                        }
                    }
                    Crossfade(
                        targetState = state.sellerTab,
                        animationSpec = tween(140, easing = FastOutSlowInEasing),
                        label = "seller_tab_crossfade"
                    ) { tab ->
                        sellerStateHolder.SaveableStateProvider("seller_${tab.name}") {
                            when (tab) {
                                SellerTab.HOME -> SellerHomeScreen(
                                    profile = profile,
                                    sellerProducts = sellerProducts,
                                    recentActivity = activity,
                                    onAddManual = vm::startManualProductCreation,
                                    onAddWithAi = vm::startAiProductWorkflow,
                                    onViewInventory = { vm.selectSellerTab(SellerTab.MY_PRODUCTS) },
                                    onOpenProfile = { vm.selectSellerTab(SellerTab.PROFILE) },
                                    recentOrders = sellerOrders,
                                    activeOrdersCount = activeOrdersCount,
                                    onOpenOrders = { vm.navigateTo(AppDestination.OrdersList) },
                                    onOpenOrder = { id -> vm.navigateTo(AppDestination.OrderDetail(id)) },
                                    pendingDraftBackupTitle = state.pendingDraftBackupTitle,
                                    onRestoreDraft = vm::restoreDraftBackup,
                                    onDiscardDraft = vm::discardDraftBackup,
                                    isSupabaseConfigured = state.isSupabaseConfigured,
                                    isSupabaseSetupPending = state.isSupabaseSetupPending,
                                    notifications = notifications,
                                    onMarkNotificationRead = vm::markNotificationRead,
                                    onMarkAllNotificationsRead = vm::markAllNotificationsRead
                                )
                                SellerTab.MY_PRODUCTS -> SellerInventoryScreen(
                                    products = sellerProducts,
                                    onAddProduct = { vm.selectSellerTab(SellerTab.ADD_PRODUCT) },
                                    onEditProduct = vm::startEditProduct,
                                    onDeleteProduct = vm::deleteProduct,
                                    onOpenProductDetail = { id -> vm.navigateTo(AppDestination.ProductDetail(id)) }
                                )
                                SellerTab.ADD_PRODUCT -> AddProductChooserScreen(
                                    onStartAi = vm::startAiProductWorkflow,
                                    onStartManual = vm::startManualProductCreation
                                )
                                SellerTab.AI_ASSISTANT -> KalakrutiAiChatScreen(
                                    messages = aiMessages,
                                    isGenerating = state.isAiAssistantGenerating,
                                    streamingText = state.aiAssistantStreamingText,
                                    errorMessage = state.aiAssistantError,
                                    appLanguage = state.appLanguage,
                                    onTranscribeVoiceAudio = vm::transcribeVoiceAudioForMessage,
                                    onBack = { vm.selectSellerTab(SellerTab.HOME) },
                                    onSendMessage = { text, imageUri, imageMime ->
                                        vm.sendKalakrutiAiMessage(text, imageUri, imageMime)
                                    },
                                    onRetryLast = vm::retryLastKalakrutiAiPrompt,
                                    onClearConversation = vm::clearKalakrutiAiConversation,
                                    onShowToast = vm::emitToast,
                                    showBackButton = false,
                                    bottomBarClearance = 82.dp
                                )
                                SellerTab.PROFILE -> ProfileScreen(
                                    profile = profile,
                                    savedCount = savedIds.size,
                                    orderCount = sellerOrders.size,
                                    selectedLanguage = state.appLanguage,
                                    isSyncPending = state.isSupabaseSetupPending || state.pendingSyncCount > 0,
                                    onEditProfile = { vm.navigateTo(AppDestination.EditProfile) },
                                    onOpenOrders = { vm.navigateTo(AppDestination.OrdersList) },
                                    onOpenSaved = { vm.navigateTo(AppDestination.SavedProducts) },
                                    onOpenLanguage = { vm.navigateTo(AppDestination.LanguageSettings) },
                                    onOpenSettings = { vm.navigateTo(AppDestination.AccountSettings) },
                                    onOpenPrivacy = { vm.navigateTo(AppDestination.PrivacyPolicy) },
                                    onOpenTerms = { vm.navigateTo(AppDestination.TermsConditions) },
                                    onOpenSupport = { vm.navigateTo(AppDestination.ContactSupport) },
                                    onSwitchRolePreview = vm::switchRolePreview,
                                    onSignOut = vm::signOut,
                                    onDeleteAccount = vm::deleteAccount
                                )
                            }
                        }
                    }
                }

                is AppDestination.BuyerShell -> {
                    val baseProfile = state.profile ?: return@AnimatedContent
                    val profile = if (!state.pendingAvatarUri.isNullOrBlank()) {
                        baseProfile.copy(avatarUrl = state.pendingAvatarUri)
                    } else baseProfile
                    Crossfade(
                        targetState = state.buyerTab,
                        animationSpec = tween(140, easing = FastOutSlowInEasing),
                        label = "buyer_tab_crossfade"
                    ) { tab ->
                        buyerStateHolder.SaveableStateProvider("buyer_${tab.name}") {
                            when (tab) {
                                BuyerTab.EXPLORE -> BuyerExploreScreen(
                                    products = products,
                                    searchQuery = state.exploreQuery,
                                    selectedCategory = state.selectedFilterCategory,
                                    savedIds = savedIds,
                                    onSearchChange = vm::updateExploreQuery,
                                    onCategoryFilter = vm::selectFilterCategory,
                                    onOpenCategory = { cat -> vm.navigateTo(AppDestination.CategoryProducts(cat)) },
                                    onOpenProduct = { id -> vm.navigateTo(AppDestination.ProductDetail(id)) },
                                    onToggleSave = vm::toggleSavedProduct,
                                    onSeeAllCategories = { vm.selectBuyerTab(BuyerTab.CATEGORIES) },
                                    isLoading = showExploreSkeleton
                                )
                                BuyerTab.CATEGORIES -> CategoriesGridScreen(
                                    products = products,
                                    onOpenCategory = { cat -> vm.navigateTo(AppDestination.CategoryProducts(cat)) }
                                )
                                BuyerTab.SAVED -> SavedProductsScreen(
                                    products = products,
                                    savedIds = savedIds,
                                    onBack = { vm.selectBuyerTab(BuyerTab.EXPLORE) },
                                    onOpenProduct = { id -> vm.navigateTo(AppDestination.ProductDetail(id)) },
                                    onToggleSave = vm::toggleSavedProduct,
                                    onExploreCrafts = { vm.selectBuyerTab(BuyerTab.EXPLORE) },
                                    showBackButton = false
                                )
                                BuyerTab.PROFILE -> {
                                    val buyerOrdersCount = remember(orders, profile.id) {
                                        orders.count { it.buyerId == profile.id }
                                    }
                                    ProfileScreen(
                                    profile = profile,
                                    savedCount = savedIds.size,
                                    orderCount = buyerOrdersCount,
                                    selectedLanguage = state.appLanguage,
                                    isSyncPending = state.isSupabaseSetupPending || state.pendingSyncCount > 0,
                                    onEditProfile = { vm.navigateTo(AppDestination.EditProfile) },
                                    onOpenOrders = { vm.navigateTo(AppDestination.OrdersList) },
                                    onOpenSaved = { vm.navigateTo(AppDestination.SavedProducts) },
                                    onOpenLanguage = { vm.navigateTo(AppDestination.LanguageSettings) },
                                    onOpenSettings = { vm.navigateTo(AppDestination.AccountSettings) },
                                    onOpenPrivacy = { vm.navigateTo(AppDestination.PrivacyPolicy) },
                                    onOpenTerms = { vm.navigateTo(AppDestination.TermsConditions) },
                                    onOpenSupport = { vm.navigateTo(AppDestination.ContactSupport) },
                                    onSwitchRolePreview = vm::switchRolePreview,
                                    onSignOut = vm::signOut,
                                    onDeleteAccount = vm::deleteAccount
                                )
                                }
                            }
                        }
                    }
                }

                is AppDestination.AiProductWorkflow -> AiProductWorkflowScreen(
                    draft = state.productDraft,
                    step = state.aiStep,
                    aiState = state.aiCatalogState,
                    onBack = vm::navigateBack,
                    onSetStep = vm::setAiStep,
                    onImageUriPicked = vm::setDraftImageFromUri,
                    onBitmapCaptured = vm::setDraftImageFromBitmap,
                    onSampleSelected = vm::setDraftSampleDrawable,
                    onPresetSelected = vm::applyEnhancementPreset,
                    onGenerateWithAi = vm::generateListingWithAi,
                    onUpdateDraft = { title, cat, desc, tagsText, price, qty, mat, status ->
                        vm.updateDraftFields(title, cat, desc, tagsText, state.productDraft.tags, price, qty, mat, status)
                    },
                    onPreview = { vm.proceedToPreview() },
                    onRotatePrimaryImage = vm::rotateDraftPrimaryImage,
                    onEditPrimaryImage = vm::openPrimaryImageEditor,
                    onShowMessage = vm::emitToast
                )

                is AppDestination.ManualProductForm -> ManualProductFormScreen(
                    isEditing = false,
                    draft = state.productDraft,
                    onBack = vm::navigateBack,
                    onImageUriPicked = vm::setDraftImageFromUri,
                    onSampleSelected = vm::setDraftSampleDrawable,
                    onUpdateDraft = { title, cat, desc, tagsText, price, qty, mat, status ->
                        vm.updateDraftFields(title, cat, desc, tagsText, state.productDraft.tags, price, qty, mat, status)
                    },
                    onPreview = { vm.proceedToPreview() },
                    onAddAdditionalImage = vm::addDraftAdditionalImage,
                    onRemoveAdditionalImage = vm::removeDraftAdditionalImage,
                    onRotatePrimaryImage = vm::rotateDraftPrimaryImage,
                    onRotateAdditionalImage = vm::rotateDraftAdditionalImage,
                    onEditPrimaryImage = vm::openPrimaryImageEditor,
                    onEditAdditionalImage = vm::openAdditionalImageEditor,
                    onPresetSelected = vm::applyEnhancementPreset
                )

                is AppDestination.EditProduct -> ManualProductFormScreen(
                    isEditing = true,
                    draft = state.productDraft,
                    onBack = vm::navigateBack,
                    onImageUriPicked = vm::setDraftImageFromUri,
                    onSampleSelected = vm::setDraftSampleDrawable,
                    onUpdateDraft = { title, cat, desc, tagsText, price, qty, mat, status ->
                        vm.updateDraftFields(title, cat, desc, tagsText, state.productDraft.tags, price, qty, mat, status)
                    },
                    onPreview = { vm.proceedToPreview() },
                    onAddAdditionalImage = vm::addDraftAdditionalImage,
                    onRemoveAdditionalImage = vm::removeDraftAdditionalImage,
                    onRotatePrimaryImage = vm::rotateDraftPrimaryImage,
                    onRotateAdditionalImage = vm::rotateDraftAdditionalImage,
                    onEditPrimaryImage = vm::openPrimaryImageEditor,
                    onEditAdditionalImage = vm::openAdditionalImageEditor,
                    onPresetSelected = vm::applyEnhancementPreset
                )

                is AppDestination.ProductImageEditor -> {
                    val editorSession = state.imageEditorSession
                    val lastSession = remember { androidx.compose.runtime.mutableStateOf(editorSession) }
                    if (editorSession != null) {
                        lastSession.value = editorSession
                    }
                    val activeSession = editorSession ?: lastSession.value
                    if (activeSession != null) {
                        ProductImageEditorScreen(
                            session = activeSession,
                            onApply = vm::applyImageEditorChanges,
                            onCancel = vm::cancelImageEditor,
                            onClearError = vm::clearImageEditorError
                        )
                    }
                    LaunchedEffect(state.currentDestination, editorSession) {
                        if (state.currentDestination is AppDestination.ProductImageEditor && editorSession == null) {
                            vm.navigateBack()
                        }
                    }
                }

                is AppDestination.ProductPreview -> {
                    val profile = state.profile ?: return@AnimatedContent
                    ProductPreviewScreen(
                        draft = state.productDraft,
                        sellerName = profile.fullName,
                        sellerLocation = profile.studioOrCity,
                        isPublishing = state.isPublishing,
                        onBack = vm::navigateBack,
                        onPublish = { vm.publishDraft(asDraft = false) },
                        onSaveDraft = { vm.publishDraft(asDraft = true) }
                    )
                }

                is AppDestination.PublishSuccess -> PublishSuccessScreen(
                    productTitle = dest.title,
                    onBackToInventory = { vm.selectSellerTab(SellerTab.MY_PRODUCTS) },
                    onOpenProductDetail = {
                        vm.navigateTo(AppDestination.ProductDetail(dest.productId), clearStack = false)
                    }
                )

                is AppDestination.CategoryProducts -> CategoryProductsScreen(
                    category = dest.category,
                    products = products,
                    savedIds = savedIds,
                    onBack = vm::navigateBack,
                    onOpenProduct = { id -> vm.navigateTo(AppDestination.ProductDetail(id)) },
                    onToggleSave = vm::toggleSavedProduct
                )

                is AppDestination.ProductDetail -> {
                    val product = products.firstOrNull { it.id == dest.productId }
                    if (product != null) {
                        val profile = state.profile
                        val isVerified = profile != null && orders.any {
                            it.productId == product.id &&
                                it.buyerId == profile.id &&
                                it.status == com.example.domain.model.OrderStatus.DELIVERED
                        }
                        ProductDetailScreen(
                            product = product,
                            viewerRole = profile?.role ?: UserRole.BUYER,
                            isSaved = product.id in savedIds,
                            reviews = reviews.filter { it.productId == product.id },
                            isVerifiedBuyer = isVerified,
                            defaultShippingAddress = profile?.formattedShippingAddress().orEmpty(),
                            onBack = vm::navigateBack,
                            onToggleSave = { vm.toggleSavedProduct(product.id) },
                            onRequestOrder = { qty, addr, note ->
                                vm.createOrderRequest(product, qty, addr, note)
                            },
                            onSubmitReview = { rating, comment ->
                                vm.submitProductReview(product.id, rating, comment)
                            },
                            onEditAsSeller = { vm.startEditProduct(product) }
                        )
                    }
                }

                is AppDestination.OrdersList -> {
                    val activeProfile = state.profile
                    val viewerRole = activeProfile?.role ?: UserRole.BUYER
                    val scopedOrders = remember(orders, activeProfile?.id, viewerRole) {
                        val uid = activeProfile?.id
                        if (uid.isNullOrBlank()) emptyList()
                        else if (viewerRole == UserRole.SELLER) orders.filter { it.sellerId == uid }
                        else orders.filter { it.buyerId == uid }
                    }
                    OrdersListScreen(
                        orders = scopedOrders,
                        viewerRole = viewerRole,
                        onBack = vm::navigateBack,
                        onOpenOrder = { order -> vm.navigateTo(AppDestination.OrderDetail(order.id)) },
                        onSendSms = { order -> vm.sendOrderSms(context, order) },
                        onOpenWhatsApp = { order -> vm.openOrderWhatsAppChat(context, order) },
                        onCallBuyer = { order -> vm.callOrderCounterparty(context, order) },
                        onRefresh = { vm.refreshOrdersAndNotifications(showFeedbackToast = true) },
                        isRefreshing = state.isOrdersRefreshing,
                        pendingSyncOrderIds = pendingSyncOrderIds
                    )
                }

                is AppDestination.OrderDetail -> {
                    val activeProfile = state.profile
                    val order = orders.firstOrNull {
                        it.id == dest.orderId && (
                            activeProfile == null ||
                                it.buyerId == activeProfile.id ||
                                it.sellerId == activeProfile.id
                            )
                    }
                    if (order != null) {
                        OrderDetailScreen(
                            order = order,
                            viewerRole = activeProfile?.role ?: UserRole.BUYER,
                            onBack = vm::navigateBack,
                            onAdvanceStatus = { nextStatus, note ->
                                vm.advanceOrderStatus(order.id, nextStatus, note)
                            },
                            onCancelOrder = { vm.cancelOrder(order.id) },
                            onOpenProduct = { vm.navigateTo(AppDestination.ProductDetail(order.productId)) },
                            onOpenWhatsApp = { vm.openOrderOnWhatsApp(order) },
                            onCopyOrderMessage = {
                                val text = vm.buildOrderShareMessage(order)
                                WhatsAppLauncher.copyToClipboard(context, "Kalakriti Order ${order.displayReference}", text)
                                vm.emitToast("Order message copied to clipboard.")
                            },
                            onSendSms = { vm.sendOrderSms(context, order) },
                            isPendingCloudSync = order.id in pendingSyncOrderIds,
                            onRetrySync = { vm.refreshOrdersAndNotifications(showFeedbackToast = true) }
                        )
                    }
                }

                is AppDestination.KalakrutiAiChat -> {
                    val profile = state.profile
                    if (profile?.role == UserRole.SELLER) {
                        KalakrutiAiChatScreen(
                            messages = aiMessages,
                            isGenerating = state.isAiAssistantGenerating,
                            streamingText = state.aiAssistantStreamingText,
                            errorMessage = state.aiAssistantError,
                            appLanguage = state.appLanguage,
                            onTranscribeVoiceAudio = vm::transcribeVoiceAudioForMessage,
                            onBack = vm::navigateBack,
                            onSendMessage = { text, imageUri, imageMime ->
                                vm.sendKalakrutiAiMessage(text, imageUri, imageMime)
                            },
                            onRetryLast = vm::retryLastKalakrutiAiPrompt,
                            onClearConversation = vm::clearKalakrutiAiConversation,
                            onShowToast = vm::emitToast
                        )
                    } else {
                        LaunchedEffect(Unit) {
                            vm.navigateBack()
                        }
                    }
                }

                is AppDestination.EditProfile -> {
                    val baseProfile = state.profile ?: return@AnimatedContent
                    val profile = if (!state.pendingAvatarUri.isNullOrBlank()) {
                        baseProfile.copy(avatarUrl = state.pendingAvatarUri)
                    } else baseProfile
                    EditProfileScreen(
                        profile = profile,
                        isUploadingAvatar = state.isUpdatingAvatar,
                        onBack = vm::navigateBack,
                        onPickAvatar = vm::updateProfileAvatar,
                        onSave = { name, studioLocation, phone, specialty, bio, shippingAddress, city, stateName, pinCode ->
                            vm.updateProfile(
                                fullName = name,
                                studioOrCity = studioLocation,
                                phone = phone,
                                specialty = specialty,
                                bio = bio,
                                shippingAddress = shippingAddress,
                                city = city,
                                state = stateName,
                                pinCode = pinCode
                            )
                        }
                    )
                }

                is AppDestination.SavedProducts -> SavedProductsScreen(
                    products = products,
                    savedIds = savedIds,
                    onBack = vm::navigateBack,
                    onOpenProduct = { id -> vm.navigateTo(AppDestination.ProductDetail(id)) },
                    onToggleSave = vm::toggleSavedProduct,
                    onExploreCrafts = {
                        vm.selectBuyerTab(BuyerTab.EXPLORE)
                        vm.navigateTo(AppDestination.BuyerShell)
                    }
                )

                is AppDestination.LanguageSettings -> LanguageSettingsScreen(
                    selectedLanguage = state.appLanguage,
                    onSelectLanguage = vm::setAppLanguage,
                    onBack = vm::navigateBack
                )

                is AppDestination.AccountSettings -> InfoDocumentScreen(
                    title = appStrings.accountSettings,
                    subtitle = appStrings.settingsSubtitle,
                    sections = listOf(
                        appStrings.docLangHeading to appStrings.docLangBody(state.appLanguage.displayLabel),
                        appStrings.docAuthHeading to appStrings.docAuthBody,
                        appStrings.docDbHeading to when {
                            state.isSupabaseSetupPending -> appStrings.docDbPendingBody
                            state.isSupabaseConfigured -> appStrings.docDbConnectedBody
                            else -> appStrings.docDbLocalBody
                        },
                        appStrings.docStorageHeading to appStrings.docStorageBody,
                        appStrings.docAiHeading to appStrings.docAiBody
                    ),
                    onBack = vm::navigateBack
                )

                is AppDestination.PrivacyPolicy -> InfoDocumentScreen(
                    title = appStrings.privacyPolicy,
                    subtitle = appStrings.privacySubtitle,
                    sections = listOf(
                        appStrings.privacyPhotoHeading to appStrings.privacyPhotoBody,
                        appStrings.privacyDbHeading to appStrings.privacyDbBody,
                        appStrings.privacyAiHeading to appStrings.privacyAiBody,
                        appStrings.privacyDeleteHeading to appStrings.privacyDeleteBody
                    ),
                    onBack = vm::navigateBack
                )

                is AppDestination.TermsConditions -> InfoDocumentScreen(
                    title = appStrings.termsConditions,
                    subtitle = appStrings.termsSubtitle,
                    sections = listOf(
                        appStrings.termsAuthenticHeading to appStrings.termsAuthenticBody,
                        appStrings.termsPricingHeading to appStrings.termsPricingBody,
                        appStrings.termsEnquiriesHeading to appStrings.termsEnquiriesBody
                    ),
                    onBack = vm::navigateBack
                )

                is AppDestination.ContactSupport -> ContactSupportScreen(
                    onBack = vm::navigateBack,
                    onSendTicket = {
                        vm.emitToast(appStrings.supportNoteToast)
                        vm.navigateBack()
                    }
                )
            }
            }

            state.retryBanner?.let { banner ->
                if (state.currentDestination !is AppDestination.Splash &&
                    state.currentDestination !is AppDestination.Welcome &&
                    state.currentDestination !is AppDestination.ProductImageEditor
                ) {
                    val bottomClearance = when {
                        isShellDestination -> 94.dp
                        state.currentDestination is AppDestination.ProductDetail ||
                            state.currentDestination is AppDestination.OrderDetail ||
                            state.currentDestination is AppDestination.KalakrutiAiChat -> 84.dp
                        else -> 12.dp
                    }
                    RetryBanner(
                        visible = true,
                        message = banner.message,
                        actionLabel = banner.actionLabel,
                        onRetry = vm::retryLastBannerAction,
                        onDismiss = vm::dismissRetryBanner,
                        isRetrying = banner.isRetrying,
                        errorCodeLabel = banner.errorCodeLabel,
                        supabaseHost = com.example.data.supabase.SupabaseConfig.url,
                        modifier = Modifier
                            .align(androidx.compose.ui.Alignment.BottomCenter)
                            .then(if (isShellDestination) Modifier.navigationBarsPadding() else Modifier)
                            .padding(start = 16.dp, end = 16.dp, bottom = bottomClearance)
                    )
                }
            }

            if (isShellDestination) {
                Box(
                    modifier = Modifier.align(androidx.compose.ui.Alignment.BottomCenter)
                ) {
                    when (state.currentDestination) {
                        is AppDestination.SellerShell -> SellerBottomNavigation(
                            activeTab = state.sellerTab,
                            onSelect = vm::selectSellerTab
                        )
                        is AppDestination.BuyerShell -> BuyerBottomNavigation(
                            activeTab = state.buyerTab,
                            onSelect = vm::selectBuyerTab
                        )
                        else -> Unit
                    }
                }
            }

            when (val handoff = pendingHandoff) {
                is WhatsAppHandoffState.ConfirmationDialog -> {
                    BuyerOrderConfirmationDialog(
                        handoff = handoff,
                        onViewOrder = {
                            vm.dismissWhatsAppHandoff()
                            vm.navigateTo(AppDestination.OrderDetail(handoff.order.id))
                        },
                        onOpenWhatsAppAgain = {
                            val result = WhatsAppLauncher.launchOrderMessage(
                                context = context,
                                rawSellerPhone = handoff.sellerPhone,
                                message = handoff.message
                            )
                            if (result is WhatsAppLaunchResult.Launched) {
                                vm.emitToast("WhatsApp re-opened.")
                            } else {
                                vm.reportWhatsAppLaunchResult(
                                    WhatsAppHandoffState.ReadyToLaunch(
                                        order = handoff.order,
                                        sellerPhone = handoff.sellerPhone,
                                        message = handoff.message
                                    ),
                                    result
                                )
                            }
                        },
                        onSendSms = {
                            vm.sendOrderSms(context, handoff.order)
                        },
                        onDismiss = vm::dismissWhatsAppHandoff
                    )
                }
                is WhatsAppHandoffState.FallbackDialog -> {
                    WhatsAppFallbackDialog(
                        handoff = handoff,
                        onCopyMessage = {
                            WhatsAppLauncher.copyToClipboard(
                                context = context,
                                label = "Kalakriti Order ${handoff.order.displayReference}",
                                text = handoff.message
                            )
                            vm.emitToast("Order message copied. Paste it into WhatsApp to send.")
                        },
                        onOpenWebFallback = handoff.webUrl?.let { url ->
                            {
                                val opened = WhatsAppLauncher.openWebFallback(context, url)
                                if (opened) {
                                    vm.emitToast("Browser opened. Please send the message manually.")
                                    vm.dismissWhatsAppHandoff()
                                } else {
                                    vm.emitToast("No browser available. Use Copy Message instead.")
                                }
                            }
                        },
                        onDismiss = vm::dismissWhatsAppHandoff
                    )
                }
                else -> Unit
            }
        }
    }
    }
}

@Composable
private fun WhatsAppFallbackDialog(
    handoff: WhatsAppHandoffState.FallbackDialog,
    onCopyMessage: () -> Unit,
    onOpenWebFallback: (() -> Unit)?,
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
            val maxDialogHeight = (maxHeight * 0.90f).coerceAtLeast(320.dp)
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
                    Text(
                        text = handoff.title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = DarkBrown
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = handoff.reason,
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedBrown
                        )
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = WarmIvory,
                            border = BorderStroke(1.dp, SubtleCardBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 200.dp)
                        ) {
                            Text(
                                text = handoff.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = DarkBrown,
                                modifier = Modifier
                                    .verticalScroll(rememberScrollState())
                                    .padding(12.dp)
                            )
                        }
                        Text(
                            text = stringResource(R.string.whatsapp_fallback_status_note),
                            style = MaterialTheme.typography.labelSmall,
                            color = DeepMaroon,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    HorizontalDivider(color = SubtleCardBorder)
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onCopyMessage,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = DeepMaroon,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("whatsapp_fallback_copy_button")
                        ) {
                            Text(
                                text = stringResource(R.string.whatsapp_fallback_copy_message),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (onOpenWebFallback != null) {
                            OutlinedButton(
                                onClick = onOpenWebFallback,
                                border = BorderStroke(1.dp, DeepMaroon.copy(alpha = 0.5f)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("whatsapp_fallback_web_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.whatsapp_fallback_open_web),
                                    color = DeepMaroon,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("whatsapp_fallback_dismiss_button")
                        ) {
                            Text(
                                text = stringResource(R.string.whatsapp_fallback_view_saved_order),
                                color = DarkBrown,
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
