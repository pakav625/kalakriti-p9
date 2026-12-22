package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.ImageEnhancementProcessor
import com.example.data.ai.KalakrutiAiService
import com.example.data.auth.AuthenticatedIdentity
import com.example.data.auth.FirebaseGoogleAuthHelper
import com.example.data.auth.FirebaseGoogleSignInResult
import com.example.data.repository.AuthRepository
import com.example.data.repository.CategoryRecord
import com.example.data.repository.CloudUrlPolicy
import com.example.data.repository.DataError
import com.example.data.repository.DataResult
import com.example.data.repository.KalakrutiDataLayer
import com.example.data.repository.KalakrutiDataLayerFactory
import com.example.data.repository.LocalMarketplaceStore
import com.example.data.repository.PendingSyncOperation
import com.example.data.repository.SessionPreferences
import com.example.data.repository.StoredSession
import com.example.data.supabase.RealtimeEvent
import com.example.data.supabase.RealtimeTable
import com.example.data.supabase.SessionTokenProvider
import com.example.data.supabase.SupabaseConfig
import com.example.data.supabase.SupabaseRealtimeClient
import com.example.data.supabase.repositories.SupabaseMappers.toChatMessage
import com.example.data.supabase.repositories.SupabaseMappers.toConversation
import com.example.data.supabase.repositories.SupabaseMappers.toOrderRequest
import com.example.data.supabase.repositories.SupabaseMappers.toOrderRequestFromEnquiryOrNull
import com.example.ui.util.ChatImageHelper
import com.example.ui.util.ImageRotationHelper
import com.example.ui.util.ProductImageCropEngine
import com.example.domain.model.ActivityItem
import com.example.domain.model.AiChatMessage
import com.example.domain.model.AiConversation
import com.example.domain.model.AiGeneratedListing
import com.example.domain.model.AiMessageRole
import com.example.domain.model.AppLanguage
import com.example.domain.model.AppNotification
import com.example.domain.model.AuthMethod
import com.example.domain.model.ChatMessage
import com.example.domain.model.Conversation
import com.example.domain.model.CraftCategory
import com.example.domain.model.Enquiry
import com.example.domain.model.EnquiryStatus
import com.example.domain.model.ImageCropState
import com.example.domain.model.ImageEnhancementPreset
import com.example.domain.model.OnboardingValidation
import com.example.domain.model.OrderPricing
import com.example.domain.model.OrderRequest
import com.example.domain.model.OrderStatus
import com.example.domain.model.Product
import com.example.domain.model.ProductDraft
import com.example.domain.model.ProductReview
import com.example.domain.model.ProductStatus
import com.example.domain.model.RetryBannerState
import com.example.domain.model.UserProfile
import com.example.domain.model.UserRole
import com.example.domain.model.WhatsAppOrderFormatter
import com.example.ui.utils.WhatsAppLaunchResult
import com.example.ui.viewmodel.coordinators.CatalogReviewCoordinator
import com.example.ui.viewmodel.coordinators.OrderWhatsAppCoordinator
import com.example.ui.viewmodel.coordinators.ProfileAuthCoordinator
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

private const val TAG = "KalakrutiVM"

enum class SellerTab(val label: String) {
    HOME("Home"),
    MY_PRODUCTS("Products"),
    ADD_PRODUCT("Add"),
    AI_ASSISTANT("AI Assistant"),
    PROFILE("Profile")
}

enum class BuyerTab(val label: String) {
    EXPLORE("Explore"),
    CATEGORIES("Categories"),
    SAVED("Saved"),
    PROFILE("Profile")
}

sealed interface AppDestination {
    data object Splash : AppDestination
    data object Welcome : AppDestination
    data object Auth : AppDestination
    data object RoleSelection : AppDestination
    data class Onboarding(val role: UserRole) : AppDestination
    data object SellerShell : AppDestination
    data object BuyerShell : AppDestination

    data object ManualProductForm : AppDestination
    data object AiProductWorkflow : AppDestination
    data class EditProduct(val productId: String) : AppDestination
    data object ProductImageEditor : AppDestination
    data object ProductPreview : AppDestination
    data class PublishSuccess(val productId: String, val title: String) : AppDestination

    data class CategoryProducts(val category: CraftCategory) : AppDestination
    data class ProductDetail(val productId: String) : AppDestination
    data object OrdersList : AppDestination
    data class OrderDetail(val orderId: String) : AppDestination
    data object KalakrutiAiChat : AppDestination
    data object EditProfile : AppDestination
    data object SavedProducts : AppDestination
    data object AccountSettings : AppDestination
    data object LanguageSettings : AppDestination
    data object PrivacyPolicy : AppDestination
    data object TermsConditions : AppDestination
    data object ContactSupport : AppDestination
}

sealed interface ImageEditTarget {
    data object Primary : ImageEditTarget
    data class Additional(val currentUri: String) : ImageEditTarget
}

data class ImageEditorSession(
    val target: ImageEditTarget,
    val initialCropState: ImageCropState,
    val baseBitmap: Bitmap? = null,
    val isLoading: Boolean = false,
    val isApplying: Boolean = false,
    val errorMessage: String? = null
)

sealed interface AiCatalogUiState {
    data object Idle : AiCatalogUiState
    data object Loading : AiCatalogUiState
    data class Success(val result: AiGeneratedListing) : AiCatalogUiState
    data class Error(val message: String) : AiCatalogUiState
}

sealed interface WhatsAppHandoffState {
    data class ReadyToLaunch(
        val order: OrderRequest,
        val sellerPhone: String,
        val message: String,
        val launchNonce: Long = System.nanoTime()
    ) : WhatsAppHandoffState

    data class FallbackDialog(
        val order: OrderRequest,
        val title: String,
        val reason: String,
        val message: String,
        val webUrl: String?
    ) : WhatsAppHandoffState

    data class ConfirmationDialog(
        val order: OrderRequest,
        val sellerPhone: String,
        val message: String,
        val isPendingCloudSync: Boolean = false
    ) : WhatsAppHandoffState
}

data class KalakrutiUiState(
    val currentDestination: AppDestination = AppDestination.Splash,
    val backStack: List<AppDestination> = emptyList(),
    val sellerTab: SellerTab = SellerTab.HOME,
    val buyerTab: BuyerTab = BuyerTab.EXPLORE,
    val profile: UserProfile? = null,
    val storedRole: UserRole? = null,
    val isAuthBusy: Boolean = false,
    val authError: String? = null,
    val exploreQuery: String = "",
    val selectedFilterCategory: CraftCategory? = null,
    val productDraft: ProductDraft = ProductDraft(),
    val imageEditorSession: ImageEditorSession? = null,
    val aiCatalogState: AiCatalogUiState = AiCatalogUiState.Idle,
    val aiStep: Int = 1,
    val isPublishing: Boolean = false,
    val isUpdatingAvatar: Boolean = false,
    val isSupabaseConfigured: Boolean = SupabaseConfig.isConfigured,
    val isSupabaseSetupPending: Boolean = false,
    val isRealtimeConnected: Boolean = false,
    val isDemoDataSource: Boolean = !SupabaseConfig.isConfigured,
    val appLanguage: AppLanguage = AppLanguage.ENGLISH,
    val retryBanner: RetryBannerState? = null,
    val pendingDraftBackupTitle: String? = null,
    val pendingAvatarUri: String? = null,
    val pendingSyncCount: Int = 0,
    val lastSyncErrorCode: String? = null,
    val isAiConversationLoading: Boolean = false,
    val isAiAssistantGenerating: Boolean = false,
    val aiAssistantStreamingText: String = "",
    val aiAssistantError: String? = null,
    val whatsAppHandoff: WhatsAppHandoffState? = null,
    val isOrdersRefreshing: Boolean = false
)

private data class RefreshSyncReport(
    val confirmed2xxCount: Int = 0,
    val firstError: DataError? = null
) {
    val allSucceeded: Boolean get() = firstError == null && confirmed2xxCount > 0
}

private data class QueueFlushReport(
    val confirmed2xxCount: Int = 0,
    val remainingCount: Int = 0,
    val firstError: DataError? = null
)

class KalakrutiViewModel(application: Application) : AndroidViewModel(application) {
    private val sessionPreferences = SessionPreferences(application.applicationContext)
    private val localStore = LocalMarketplaceStore(application.applicationContext)
    private val aiService = KalakrutiAiService()
    private val firebaseAuthHelper = FirebaseGoogleAuthHelper(application.applicationContext)
    private val authRepository = AuthRepository(sessionPreferences, firebaseAuthHelper)

    private var cachedSession: StoredSession = StoredSession()
    @Volatile
    private var activeFirebaseIdToken: String? = null
    @Volatile
    private var silentSignInAttempted: Boolean = false
    @Volatile
    private var hasNotifiedSetupPending: Boolean = false
    @Volatile
    private var isRefreshingData: Boolean = false

    private val pendingSyncQueue = mutableListOf<PendingSyncOperation>()
    private val pendingAvatarPaths = mutableMapOf<String, String>()
    private val readNotificationIds = mutableSetOf<String>()
    private val knownSellerOrderIds = mutableSetOf<String>()
    @Volatile
    private var seededSellerOrdersUserId: String? = null
    @Volatile
    private var isAppForegrounded: Boolean = true
    private var foregroundPollingJob: kotlinx.coroutines.Job? = null
    private var enhancementJob: kotlinx.coroutines.Job? = null
    private var aiGenerationJob: kotlinx.coroutines.Job? = null
    private var aiListingJob: kotlinx.coroutines.Job? = null
    private var lastAiPromptText: String = ""
    private var lastAiPromptImageUri: String? = null

    private fun isSupabaseSetupPendingError(error: DataError): Boolean =
        authRepository.currentIdentity() != null && (
            error is DataError.Unauthorized ||
                error is DataError.Forbidden ||
                error is DataError.Server ||
                error is DataError.Network
            )

    private fun buildSyncBanner(
        error: DataError? = null,
        customMessage: String? = null,
        isRetrying: Boolean = false
    ): RetryBannerState {
        val pendingCount = synchronized(pendingSyncQueue) { pendingSyncQueue.size }
        val keyMismatch = dataLayer.hasKnownJwtKeyMismatch
        val missingSchema = dataLayer.hasKnownMissingSchema
        val codeLabel = when {
            keyMismatch && missingSchema -> "HTTP 401 PGRST301 • 404 PGRST205"
            keyMismatch -> "HTTP 401 • PGRST301"
            missingSchema -> "HTTP 404 • PGRST205"
            else -> error?.formatCodeLabel()?.takeIf { it.isNotBlank() }
                ?: _uiState.value.lastSyncErrorCode?.takeIf { it.isNotBlank() }
        }
        val pendingSuffix = if (pendingCount > 0) {
            " ($pendingCount pending)"
        } else {
            ""
        }
        val baseMessage = customMessage ?: when {
            keyMismatch || missingSchema ->
                "Saved locally — Supabase setup needed$pendingSuffix"
            else ->
                "Cloud sync paused — saved locally$pendingSuffix"
        }
        return RetryBannerState(
            id = "supabase_sync",
            message = baseMessage,
            actionLabel = "Retry",
            isRetrying = isRetrying,
            errorCodeLabel = codeLabel
        )
    }

    private fun markSupabaseSetupPending(
        reason: String,
        error: DataError? = null,
        notify: Boolean = true
    ) {
        val codeInfo = error?.formatCodeLabel()?.takeIf { it.isNotBlank() } ?: "unknown"
        Log.e(TAG, "Cloud sync unavailable [$codeInfo]: $reason")
        _uiState.update {
            it.copy(
                isSupabaseSetupPending = true,
                isRealtimeConnected = false,
                lastSyncErrorCode = codeInfo.takeUnless { c -> c == "unknown" } ?: it.lastSyncErrorCode,
                pendingSyncCount = synchronized(pendingSyncQueue) { pendingSyncQueue.size },
                retryBanner = buildSyncBanner(error = error, isRetrying = false)
            )
        }
        if (notify && !hasNotifiedSetupPending) {
            hasNotifiedSetupPending = true
            emitToast("Working locally ($codeInfo) until cloud sync succeeds.")
        }
    }

    private fun updatePendingSyncOrderIdsLocked() {
        val ids = pendingSyncQueue.mapNotNull { op ->
            when (op) {
                is PendingSyncOperation.CreateOrder -> op.orderId
                is PendingSyncOperation.UpdateOrderStatus -> op.orderId
                else -> null
            }
        }.toSet()
        _pendingSyncOrderIds.value = ids
    }

    private fun enqueueSyncOperation(op: PendingSyncOperation) {
        synchronized(pendingSyncQueue) {
            when (op) {
                is PendingSyncOperation.UpsertProfile ->
                    pendingSyncQueue.removeAll { it is PendingSyncOperation.UpsertProfile && it.userId == op.userId }
                is PendingSyncOperation.UploadAvatar ->
                    pendingSyncQueue.removeAll { it is PendingSyncOperation.UploadAvatar && it.userId == op.userId }
                is PendingSyncOperation.UpsertProduct ->
                    pendingSyncQueue.removeAll { it is PendingSyncOperation.UpsertProduct && it.productId == op.productId }
                is PendingSyncOperation.CreateOrder ->
                    pendingSyncQueue.removeAll { it is PendingSyncOperation.CreateOrder && it.orderId == op.orderId }
                is PendingSyncOperation.UpdateOrderStatus ->
                    pendingSyncQueue.removeAll { it is PendingSyncOperation.UpdateOrderStatus && it.orderId == op.orderId }
            }
            pendingSyncQueue.add(op)
            localStore.savePendingSyncQueue(pendingSyncQueue.toList())
            updatePendingSyncOrderIdsLocked()
        }
        _uiState.update { it.copy(pendingSyncCount = synchronized(pendingSyncQueue) { pendingSyncQueue.size }) }
    }

    private fun removeSyncOperation(opId: String) {
        synchronized(pendingSyncQueue) {
            pendingSyncQueue.removeAll { it.id == opId }
            localStore.savePendingSyncQueue(pendingSyncQueue.toList())
            updatePendingSyncOrderIdsLocked()
        }
        _uiState.update { it.copy(pendingSyncCount = synchronized(pendingSyncQueue) { pendingSyncQueue.size }) }
    }

    private fun updateSyncOperation(op: PendingSyncOperation) {
        synchronized(pendingSyncQueue) {
            val idx = pendingSyncQueue.indexOfFirst { it.id == op.id }
            if (idx >= 0) {
                pendingSyncQueue[idx] = op
            } else {
                pendingSyncQueue.add(op)
            }
            localStore.savePendingSyncQueue(pendingSyncQueue.toList())
        }
    }

    private fun persistLocalChatMessages() {
        localStore.saveChatMessages(_messagesByConversation.value)
    }

    private fun mergeProfilesPreservingData(
        remote: UserProfile?,
        local: StoredSession?,
        identity: AuthenticatedIdentity?,
        queuedProfile: UserProfile?
    ): UserProfile? = ProfileAuthCoordinator.mergeProfilesPreservingData(
        remote = remote,
        local = local,
        identity = identity,
        queuedProfile = queuedProfile
    )

    private fun savePendingAvatarPointer(userId: String, filePath: String?) {
        if (filePath.isNullOrBlank()) {
            pendingAvatarPaths.remove(userId)
        } else {
            pendingAvatarPaths[userId] = filePath
        }
        localStore.savePendingAvatarPath(userId, filePath)
        val uriStr = filePath?.takeIf { java.io.File(it).exists() }?.let { Uri.fromFile(java.io.File(it)).toString() }
        _uiState.update { state ->
            if (state.profile?.id == userId || state.profile == null) {
                state.copy(pendingAvatarUri = uriStr)
            } else state
        }
    }

    private val tokenProvider: SessionTokenProvider = object : SessionTokenProvider {
        override fun getAccessToken(): String? = activeFirebaseIdToken

        override suspend fun ensureAccessToken(): String? {
            val cached = activeFirebaseIdToken
            if (!cached.isNullOrBlank()) return cached
            val fetched = authRepository.getIdToken(forceRefresh = false)
            if (!fetched.isNullOrBlank()) {
                activeFirebaseIdToken = fetched
            }
            return fetched
        }

        override suspend fun refreshAccessToken(): String? {
            val fresh = authRepository.getIdToken(forceRefresh = true)
            if (!fresh.isNullOrBlank()) {
                activeFirebaseIdToken = fresh
                if (::realtimeClient.isInitialized) {
                    realtimeClient.refreshAccessToken(fresh)
                }
            }
            return fresh
        }
    }

    // Centralized data-access layer unifying profiles, categories, products, enquiries, messaging, notifications & storage.
    private val dataLayer: KalakrutiDataLayer = KalakrutiDataLayerFactory.create(tokenProvider)
    private lateinit var realtimeClient: SupabaseRealtimeClient

    private val authStateListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        val user = firebaseAuth.currentUser
        if (user == null) {
            activeFirebaseIdToken = null
            if (::realtimeClient.isInitialized) {
                realtimeClient.disconnect()
            }
        }
    }

    private val _uiState = MutableStateFlow(
        KalakrutiUiState(
            isSupabaseConfigured = dataLayer.isRemoteBackendActive,
            isDemoDataSource = !dataLayer.isRemoteBackendActive
        )
    )
    val uiState: StateFlow<KalakrutiUiState> = _uiState.asStateFlow()

    private val _categories = MutableStateFlow<List<CategoryRecord>>(emptyList())
    val categories: StateFlow<List<CategoryRecord>> = _categories.asStateFlow()

    private val _products = MutableStateFlow<List<Product>>(emptyList())
    val products: StateFlow<List<Product>> = _products.asStateFlow()

    private val _enquiries = MutableStateFlow<List<Enquiry>>(emptyList())
    val enquiries: StateFlow<List<Enquiry>> = _enquiries.asStateFlow()

    private val _conversations = MutableStateFlow<List<Conversation>>(emptyList())
    val conversations: StateFlow<List<Conversation>> = _conversations.asStateFlow()

    private val _messagesByConversation = MutableStateFlow<Map<String, List<ChatMessage>>>(emptyMap())
    val messagesByConversation: StateFlow<Map<String, List<ChatMessage>>> =
        _messagesByConversation.asStateFlow()

    private val _aiConversation = MutableStateFlow<AiConversation?>(null)
    val aiConversation: StateFlow<AiConversation?> = _aiConversation.asStateFlow()

    private val _aiMessages = MutableStateFlow<List<AiChatMessage>>(emptyList())
    val aiMessages: StateFlow<List<AiChatMessage>> = _aiMessages.asStateFlow()

    private val _notifications = MutableStateFlow<List<AppNotification>>(emptyList())
    val notifications: StateFlow<List<AppNotification>> = _notifications.asStateFlow()

    private val _savedProductIds = MutableStateFlow<Set<String>>(emptySet())
    val savedProductIds: StateFlow<Set<String>> = _savedProductIds.asStateFlow()

    private val _sellerActivity = MutableStateFlow<List<ActivityItem>>(emptyList())
    val sellerActivity: StateFlow<List<ActivityItem>> = _sellerActivity.asStateFlow()

    private val _orders = MutableStateFlow<List<OrderRequest>>(emptyList())
    val orders: StateFlow<List<OrderRequest>> = _orders.asStateFlow()

    private val _pendingSyncOrderIds = MutableStateFlow<Set<String>>(emptySet())
    val pendingSyncOrderIds: StateFlow<Set<String>> = _pendingSyncOrderIds.asStateFlow()

    private val _reviews = MutableStateFlow<List<ProductReview>>(emptyList())
    val reviews: StateFlow<List<ProductReview>> = _reviews.asStateFlow()

    private var galleryByProductId: MutableMap<String, List<String>> = mutableMapOf()
    private val cachedProfileAvatars: MutableMap<String, String> = mutableMapOf()
    private var lastPublishAsDraft: Boolean = false

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastEvents: SharedFlow<String> = _toastEvents.asSharedFlow()

    init {
        realtimeClient = SupabaseRealtimeClient(tokenProvider)
        runCatching { Firebase.auth.addAuthStateListener(authStateListener) }

        viewModelScope.launch {
            realtimeClient.isChannelJoined.collect { joined ->
                _uiState.update { it.copy(isRealtimeConnected = joined) }
            }
        }

        viewModelScope.launch {
            realtimeClient.events.collect { event ->
                handleRealtimeEvent(event)
            }
        }

        viewModelScope.launch {
            val (
                loadedSession,
                savedOrders,
                savedReviews,
                savedMessages,
                loadedQueue,
                loadedPendingAvatars,
                loadedProfileAvatars,
                loadedGallery,
                backupDraft
            ) = withContext(Dispatchers.IO) {
                InitialLocalLoad(
                    session = sessionPreferences.sessionFlow.first(),
                    orders = localStore.loadOrders(),
                    reviews = localStore.loadReviews(),
                    messages = localStore.loadChatMessages(),
                    queue = localStore.loadPendingSyncQueue(),
                    pendingAvatars = localStore.loadPendingAvatarPaths(),
                    profileAvatars = localStore.loadProfileAvatars(),
                    gallery = localStore.loadProductGallery(),
                    backupDraft = localStore.loadDraftBackup()
                )
            }
            cachedSession = loadedSession
            val savedLanguage = AppLanguage.fromCode(cachedSession.appLanguageCode)
            pendingAvatarPaths.clear()
            pendingAvatarPaths.putAll(loadedPendingAvatars)
            cachedProfileAvatars.clear()
            cachedProfileAvatars.putAll(loadedProfileAvatars)
            synchronized(pendingSyncQueue) {
                pendingSyncQueue.clear()
                pendingSyncQueue.addAll(loadedQueue)
                updatePendingSyncOrderIdsLocked()
            }
            galleryByProductId = loadedGallery.toMutableMap()
            _orders.value = savedOrders
            _reviews.value = savedReviews
            _messagesByConversation.value = savedMessages
            _uiState.update {
                it.copy(
                    appLanguage = savedLanguage,
                    pendingDraftBackupTitle = backupDraft?.title ?: backupDraft?.let { "" },
                    pendingSyncCount = loadedQueue.size,
                    retryBanner = if (loadedQueue.isNotEmpty() && dataLayer.isRemoteBackendActive) {
                        buildSyncBanner(
                            customMessage = "Cloud sync pending — ${loadedQueue.size} local ${if (loadedQueue.size == 1) "change" else "changes"} queued for retry."
                        )
                    } else it.retryBanner
                )
            }

            val existingFirebaseIdentity = authRepository.currentIdentity()
            if (existingFirebaseIdentity != null) {
                val fastProfile = buildProfileFromSession(cachedSession)
                if (cachedSession.userId == existingFirebaseIdentity.uid && fastProfile.hasCompleteOnboarding()) {
                    val targetShell = if (fastProfile.role == UserRole.SELLER) {
                        AppDestination.SellerShell
                    } else {
                        AppDestination.BuyerShell
                    }
                    _uiState.update {
                        it.copy(
                            profile = fastProfile,
                            storedRole = fastProfile.role,
                            currentDestination = targetShell,
                            sellerTab = SellerTab.HOME,
                            buyerTab = BuyerTab.EXPLORE
                        )
                    }
                }
                activeFirebaseIdToken = authRepository.getIdToken(forceRefresh = false)
                handleAuthenticatedIdentity(existingFirebaseIdentity, isSilentRestore = true)
                return@launch
            }

            if (!dataLayer.isRemoteBackendActive) {
                refreshAllData(userId = null)
            }
            if (_uiState.value.currentDestination == AppDestination.Splash) {
                _uiState.update {
                    it.copy(
                        storedRole = cachedSession.role,
                        currentDestination = AppDestination.Welcome
                    )
                }
            }
        }
    }

    override fun onCleared() {
        foregroundPollingJob?.cancel()
        foregroundPollingJob = null
        runCatching { Firebase.auth.removeAuthStateListener(authStateListener) }
        realtimeClient.dispose()
        super.onCleared()
    }

    fun setAppLanguage(language: AppLanguage) {
        _uiState.update { it.copy(appLanguage = language) }
        viewModelScope.launch {
            sessionPreferences.saveLanguage(language.code)
        }
        emitToast("${com.example.ui.i18n.stringsFor(language).languageSavedNotice}: ${language.displayLabel}")
    }

    /**
     * Attempts silent Credential Manager Google sign-in once on startup if no Firebase user is cached yet.
     */
    fun attemptSilentSignInIfNeeded(context: Context) {
        if (silentSignInAttempted) return
        silentSignInAttempted = true
        if (authRepository.currentIdentity() != null) return
        viewModelScope.launch {
            val identity = authRepository.attemptSilentSignIn(context) ?: return@launch
            // Only auto-enter if still on Splash or Welcome so we never interrupt active user flows.
            val current = _uiState.value.currentDestination
            if (current == AppDestination.Splash || current == AppDestination.Welcome) {
                activeFirebaseIdToken = authRepository.getIdToken(forceRefresh = false)
                handleAuthenticatedIdentity(identity, isSilentRestore = true)
            }
        }
    }

    private fun applyReconciledNotifications(
        userId: String,
        ordersList: List<OrderRequest>,
        remoteNotifications: List<AppNotification>? = null
    ) {
        val remoteBase = (remoteNotifications ?: _notifications.value)
            .filterNot { it.id.startsWith("order_notif_") || it.id.startsWith("order_status_") }
        _notifications.value = OrderWhatsAppCoordinator.reconcileNotificationsWithOrders(
            userId = userId,
            orders = ordersList,
            remoteNotifications = remoteBase,
            readNotificationIds = readNotificationIds.toSet()
        )
    }

    private fun trackSellerOrderArrivals(
        userId: String,
        ordersList: List<OrderRequest>,
        seedOnly: Boolean
    ) {
        val sellerOrders = ordersList.filter { it.sellerId == userId }
        if (!seedOnly) {
            val newlyArrivedRequested = sellerOrders.filter {
                it.id !in knownSellerOrderIds && it.status == OrderStatus.REQUESTED
            }
            if (newlyArrivedRequested.size == 1) {
                val o = newlyArrivedRequested.first()
                emitToast("New order request (${o.displayReference}): ${o.productTitle}")
            } else if (newlyArrivedRequested.size > 1) {
                emitToast("${newlyArrivedRequested.size} new order requests received!")
            }
        }
        sellerOrders.forEach { knownSellerOrderIds.add(it.id) }
    }

    private suspend fun handleIncomingRealtimeOrder(
        userId: String,
        eventType: String,
        incomingOrder: OrderRequest?
    ) {
        if (incomingOrder != null && (incomingOrder.buyerId == userId || incomingOrder.sellerId == userId)) {
            val enriched = enrichOrder(incomingOrder)
            val updatedOrders = _orders.value.let { list ->
                val merged = if (list.any { it.id == enriched.id }) {
                    list.map { if (it.id == enriched.id) enriched else it }
                } else {
                    listOf(enriched) + list
                }
                _orders.value = merged
                withContext(Dispatchers.IO) { localStore.saveOrders(merged) }
                merged
            }
            fetchMissingProfileAvatars(listOf(enriched.buyerId, enriched.sellerId))
            val remoteNotifs = withContext(Dispatchers.IO) {
                dataLayer.notifications.getNotifications(userId).getOrNull()
            }
            applyReconciledNotifications(
                userId = userId,
                ordersList = updatedOrders,
                remoteNotifications = remoteNotifs
            )
            if (eventType.equals("INSERT", ignoreCase = true) && enriched.sellerId == userId) {
                knownSellerOrderIds.add(enriched.id)
                emitToast("New order request (${enriched.displayReference}): ${enriched.productTitle}")
            } else if (eventType.equals("UPDATE", ignoreCase = true) && enriched.buyerId == userId) {
                emitToast("Order ${enriched.displayReference} is now ${enriched.status.label}")
            }
        } else if (incomingOrder == null) {
            val remoteOrders = withContext(Dispatchers.IO) {
                dataLayer.orders.getOrdersForUser(userId).getOrNull()
            }
            if (remoteOrders != null) {
                val merged = mergeOrders(local = _orders.value, remote = remoteOrders).map(::enrichOrder)
                _orders.value = merged
                withContext(Dispatchers.IO) { localStore.saveOrders(merged) }
                fetchMissingProfileAvatars(merged.flatMap { listOf(it.buyerId, it.sellerId) })
                val remoteNotifs = withContext(Dispatchers.IO) {
                    dataLayer.notifications.getNotifications(userId).getOrNull()
                }
                applyReconciledNotifications(
                    userId = userId,
                    ordersList = merged,
                    remoteNotifications = remoteNotifs
                )
                trackSellerOrderArrivals(
                    userId = userId,
                    ordersList = merged,
                    seedOnly = seededSellerOrdersUserId != userId
                )
                seededSellerOrdersUserId = userId
            }
        }
    }

    private fun handleRealtimeEvent(event: RealtimeEvent) {
        if (event !is RealtimeEvent.RowChanged) return
        val profile = _uiState.value.profile ?: return
        val userId = profile.id
        viewModelScope.launch {
            when (event.table) {
                RealtimeTable.MESSAGES -> Unit
                RealtimeTable.CONVERSATIONS -> {
                    refreshOrdersAndNotifications(showFeedbackToast = false)
                }
                RealtimeTable.ENQUIRIES -> {
                    val incomingOrder = event.record?.toOrderRequestFromEnquiryOrNull()
                    if (incomingOrder != null) {
                        handleIncomingRealtimeOrder(
                            userId = userId,
                            eventType = event.eventType,
                            incomingOrder = incomingOrder
                        )
                    } else if (event.record == null) {
                        refreshOrdersAndNotifications(showFeedbackToast = false)
                    }
                }
                RealtimeTable.ORDERS -> {
                    val incomingOrder = event.record?.let { runCatching { it.toOrderRequest() }.getOrNull() }
                    handleIncomingRealtimeOrder(
                        userId = userId,
                        eventType = event.eventType,
                        incomingOrder = incomingOrder
                    )
                }
                RealtimeTable.NOTIFICATIONS -> {
                    val remoteNotifs = withContext(Dispatchers.IO) {
                        dataLayer.notifications.getNotifications(userId).getOrNull()
                    }
                    if (remoteNotifs != null) {
                        applyReconciledNotifications(
                            userId = userId,
                            ordersList = _orders.value,
                            remoteNotifications = remoteNotifs
                        )
                    }
                    if (event.eventType.equals("INSERT", ignoreCase = true)) {
                        val type = event.record?.optString("type").orEmpty()
                        val title = event.record?.optString("title").orEmpty()
                        if (!type.equals("PROFILE_META", ignoreCase = true) &&
                            title.isNotBlank() &&
                            event.record?.optString("user_id") == userId
                        ) {
                            emitToast(title)
                        }
                    }
                }
            }
        }
    }

    private fun startRealtimeIfEligible() {
        if (dataLayer.isRemoteBackendActive && !activeFirebaseIdToken.isNullOrBlank()) {
            realtimeClient.connect()
        }
    }

    private fun startForegroundOrderPolling() {
        if (!dataLayer.isRemoteBackendActive) return
        if (foregroundPollingJob?.isActive == true) return
        foregroundPollingJob = viewModelScope.launch {
            while (isActive) {
                kotlinx.coroutines.delay(15_000L)
                val activeProfile = _uiState.value.profile
                if (isAppForegrounded && activeProfile != null && activeProfile.id.isNotBlank() && !isRefreshingData) {
                    refreshOrdersAndNotifications(showFeedbackToast = false)
                }
            }
        }
    }

    suspend fun refreshAllData(userId: String?) {
        refreshAllDataWithStatus(userId)
    }

    /**
     * Lightweight refresh called on app resume, opening Orders & Dispatch, returning to Seller Home,
     * foreground polling, or tapping the manual Refresh button.
     */
    fun refreshOrdersAndNotifications(showFeedbackToast: Boolean = false) {
        val profile = _uiState.value.profile ?: return
        val userId = profile.id
        if (!dataLayer.isRemoteBackendActive || userId.isBlank()) {
            if (showFeedbackToast) emitToast("Offline mode — showing orders saved on this device.")
            return
        }
        if (_uiState.value.isOrdersRefreshing) return
        viewModelScope.launch {
            _uiState.update { it.copy(isOrdersRefreshing = true) }
            try {
                if (showFeedbackToast) {
                    dataLayer.resetAuthConfigHint()
                }
                startRealtimeIfEligible()

                val hasQueuedOrderOps = synchronized(pendingSyncQueue) {
                    pendingSyncQueue.any {
                        it is PendingSyncOperation.CreateOrder || it is PendingSyncOperation.UpdateOrderStatus
                    }
                }
                if (hasQueuedOrderOps) {
                    flushPendingSyncQueue()
                }

                val ordersRes = withContext(Dispatchers.IO) { dataLayer.orders.getOrdersForUser(userId) }
                val notifsRes = withContext(Dispatchers.IO) { dataLayer.notifications.getNotifications(userId) }

                val latestOrders = when (ordersRes) {
                    is DataResult.Success -> {
                        val merged = mergeOrders(local = _orders.value, remote = ordersRes.data)
                            .map(::enrichOrder)
                        _orders.value = merged
                        withContext(Dispatchers.IO) { localStore.saveOrders(merged) }
                        fetchMissingProfileAvatars(merged.flatMap { listOf(it.buyerId, it.sellerId) })
                        trackSellerOrderArrivals(
                            userId = userId,
                            ordersList = merged,
                            seedOnly = seededSellerOrdersUserId != userId
                        )
                        seededSellerOrdersUserId = userId
                        if (showFeedbackToast) {
                            val roleCount = if (profile.role == UserRole.SELLER) {
                                merged.count { it.sellerId == userId }
                            } else {
                                merged.count { it.buyerId == userId }
                            }
                            emitToast("Orders updated ($roleCount).")
                        }
                        merged
                    }
                    is DataResult.Error -> {
                        Log.w(TAG, "Orders refresh error [${ordersRes.error.formatCodeLabel()}]: ${ordersRes.error.userMessage}")
                        if (showFeedbackToast) {
                            emitToast("Couldn't sync orders (${ordersRes.error.formatCodeLabel().ifBlank { "offline" }}).")
                        }
                        _orders.value
                    }
                }

                val remoteNotifs = when (notifsRes) {
                    is DataResult.Success -> notifsRes.data
                    is DataResult.Error -> {
                        Log.w(TAG, "Notifications refresh error [${notifsRes.error.formatCodeLabel()}]: ${notifsRes.error.userMessage}")
                        null
                    }
                }
                applyReconciledNotifications(
                    userId = userId,
                    ordersList = latestOrders,
                    remoteNotifications = remoteNotifs
                )
            } finally {
                _uiState.update { it.copy(isOrdersRefreshing = false) }
            }
        }
    }

    fun onAppResumed() {
        isAppForegrounded = true
        val profile = _uiState.value.profile ?: return
        if (!dataLayer.isRemoteBackendActive || profile.id.isBlank()) return
        startForegroundOrderPolling()
        refreshOrdersAndNotifications(showFeedbackToast = false)
    }

    fun onAppPaused() {
        isAppForegrounded = false
        foregroundPollingJob?.cancel()
        foregroundPollingJob = null
    }

    private suspend fun refreshAllDataWithStatus(userId: String?): RefreshSyncReport {
        if (isRefreshingData) {
            return RefreshSyncReport(confirmed2xxCount = 0, firstError = null)
        }
        isRefreshingData = true
        try {
            var okCount = 0
            var firstErr: DataError? = null

            fun <T> record(res: DataResult<T>, onOk: (T) -> Unit) {
                when (res) {
                    is DataResult.Success -> {
                        okCount += 1
                        onOk(res.data)
                    }
                    is DataResult.Error -> {
                        if (firstErr == null) firstErr = res.error
                        Log.w(TAG, "Sync refresh error [${res.error.formatCodeLabel()}]: ${res.error.userMessage}")
                    }
                }
            }

            // 1. Fetch categories, products, and reviews concurrently when schema is available
            if (!dataLayer.hasKnownMissingSchema) {
                kotlinx.coroutines.coroutineScope {
                    val categoriesDeferred = async(Dispatchers.IO) { dataLayer.categories.getCategories() }
                    val productsDeferred = async(Dispatchers.IO) { dataLayer.products.getAllProducts() }
                    val reviewsDeferred = async(Dispatchers.IO) { dataLayer.reviews.getReviews() }

                    val categoriesRes = categoriesDeferred.await()
                    record(categoriesRes) { _categories.value = it }

                    when (val reviewsRes = reviewsDeferred.await()) {
                        is DataResult.Success -> {
                            okCount += 1
                            val mergedReviews = CatalogReviewCoordinator
                                .mergeReviews(local = _reviews.value, remote = reviewsRes.data)
                                .map(::enrichReview)
                            _reviews.value = mergedReviews
                            withContext(Dispatchers.IO) { localStore.saveReviews(mergedReviews) }
                        }
                        is DataResult.Error -> {
                            if (reviewsRes.error.serverErrorCode != "PGRST205") {
                                Log.w(TAG, "Reviews refresh error [${reviewsRes.error.formatCodeLabel()}]: ${reviewsRes.error.userMessage}")
                            }
                        }
                    }

                    val productsRes = productsDeferred.await()
                    record(productsRes) { _products.value = it.map(::enrichProduct) }
                }
            }

            if (_categories.value.isEmpty()) {
                _categories.value = CraftCategory.entries.mapIndexed { idx, cat ->
                    CategoryRecord(
                        category = cat,
                        displayName = cat.displayName,
                        regionHint = cat.regionHint,
                        description = cat.description,
                        sortOrder = idx + 1
                    )
                }
            }

            // 2. Fetch user-specific independent tables concurrently when signed in and schema/JWT keys are valid
            if (!userId.isNullOrBlank() && !dataLayer.hasKnownMissingSchema && !dataLayer.hasKnownJwtKeyMismatch) {
                var fetchedRemoteNotifs: List<AppNotification>? = null
                kotlinx.coroutines.coroutineScope {
                    val savedIdsDef = async(Dispatchers.IO) { dataLayer.products.getSavedProductIds(userId) }
                    val ordersDef = async(Dispatchers.IO) { dataLayer.orders.getOrdersForUser(userId) }
                    val notifsDef = async(Dispatchers.IO) { dataLayer.notifications.getNotifications(userId) }

                    record(savedIdsDef.await()) { _savedProductIds.value = it }
                    when (val ordersRes = ordersDef.await()) {
                        is DataResult.Success -> {
                            okCount += 1
                            val merged = mergeOrders(local = _orders.value, remote = ordersRes.data)
                                .map(::enrichOrder)
                            _orders.value = merged
                            withContext(Dispatchers.IO) { localStore.saveOrders(merged) }
                            trackSellerOrderArrivals(
                                userId = userId,
                                ordersList = merged,
                                seedOnly = seededSellerOrdersUserId != userId
                            )
                            seededSellerOrdersUserId = userId
                        }
                        is DataResult.Error -> {
                            if (ordersRes.error.serverErrorCode != "PGRST205") {
                                if (firstErr == null) firstErr = ordersRes.error
                                Log.w(TAG, "Orders refresh error [${ordersRes.error.formatCodeLabel()}]: ${ordersRes.error.userMessage}")
                            }
                        }
                    }
                    record(notifsDef.await()) { fetchedRemoteNotifs = it }
                }
                applyReconciledNotifications(
                    userId = userId,
                    ordersList = _orders.value,
                    remoteNotifications = fetchedRemoteNotifs
                )

                val currentProfile = _uiState.value.profile
                if (currentProfile != null && currentProfile.id == userId && currentProfile.role == UserRole.SELLER) {
                    viewModelScope.launch(Dispatchers.IO) {
                        loadKalakrutiAiHistory(currentProfile)
                    }
                }
            }

            // 3. Dependent step: Fetch missing profile avatars after products, orders & reviews are loaded
            if (!userId.isNullOrBlank() && !dataLayer.hasKnownMissingSchema && !dataLayer.hasKnownJwtKeyMismatch) {
                val participantIds = buildSet {
                    _products.value.forEach { add(it.sellerId) }
                    _orders.value.forEach {
                        add(it.buyerId)
                        add(it.sellerId)
                    }
                    _reviews.value.forEach { add(it.reviewerId) }
                }
                fetchMissingProfileAvatars(participantIds)
                refreshAvatarEnrichment()
            } else if (firstErr == null && (dataLayer.hasKnownMissingSchema || dataLayer.hasKnownJwtKeyMismatch)) {
                firstErr = if (dataLayer.hasKnownJwtKeyMismatch) {
                    DataError.Unauthorized(
                        message = "Enable Firebase Third-Party Auth (gen-lang-client-0784315203) in Supabase Dashboard and tap Retry.",
                        httpStatusCode = 401,
                        serverErrorCode = "PGRST301"
                    )
                } else {
                    DataError.Server(
                        message = "Supabase tables are missing (HTTP 404 PGRST205). Run supabase/schema.sql in your Supabase SQL Editor.",
                        httpStatusCode = 404,
                        serverErrorCode = "PGRST205"
                    )
                }
            }
            return RefreshSyncReport(confirmed2xxCount = okCount, firstError = firstErr)
        } finally {
            isRefreshingData = false
        }
    }

    fun markNotificationRead(notificationId: String) {
        if (notificationId.isBlank()) return
        val current = _notifications.value
        val target = current.firstOrNull { it.id == notificationId } ?: return
        if (target.isRead) return
        val uid = _uiState.value.profile?.id.orEmpty()
        readNotificationIds.add(notificationId)
        _notifications.value = current.map { item ->
            if (item.id == notificationId) item.copy(isRead = true) else item
        }
        viewModelScope.launch(Dispatchers.IO) {
            if (uid.isNotBlank()) {
                localStore.saveReadNotificationIds(uid, readNotificationIds.toSet())
            }
            val isSynthetic = notificationId.startsWith("order_notif_") ||
                notificationId.startsWith("order_status_")
            if (!isSynthetic && !dataLayer.hasKnownMissingSchema && !dataLayer.hasKnownJwtKeyMismatch) {
                dataLayer.notifications.markAsRead(notificationId)
            }
        }
    }

    fun markAllNotificationsRead() {
        val unreadIds = _notifications.value.filter { !it.isRead }.map { it.id }
        if (unreadIds.isEmpty()) return
        val uid = _uiState.value.profile?.id.orEmpty()
        readNotificationIds.addAll(unreadIds)
        _notifications.value = _notifications.value.map { it.copy(isRead = true) }
        viewModelScope.launch(Dispatchers.IO) {
            if (uid.isNotBlank()) {
                localStore.saveReadNotificationIds(uid, readNotificationIds.toSet())
            }
            if (!dataLayer.hasKnownMissingSchema && !dataLayer.hasKnownJwtKeyMismatch) {
                unreadIds
                    .filterNot { it.startsWith("order_notif_") || it.startsWith("order_status_") }
                    .forEach { id -> dataLayer.notifications.markAsRead(id) }
            }
        }
    }

    private fun buildProfileFromSession(session: StoredSession): UserProfile =
        ProfileAuthCoordinator.buildProfileFromSession(session)

    // region Navigation
    private fun isLockedInOnboarding(state: KalakrutiUiState): Boolean {
        val inOnboardingFlow = state.currentDestination is AppDestination.RoleSelection ||
            state.currentDestination is AppDestination.Onboarding
        return inOnboardingFlow && ProfileAuthCoordinator.isOnboardingIncomplete(state.profile)
    }

    fun navigateTo(destination: AppDestination, clearStack: Boolean = false) {
        _uiState.update { state ->
            val wantsProtectedShell = destination is AppDestination.SellerShell ||
                destination is AppDestination.BuyerShell
            if (wantsProtectedShell && state.profile?.hasCompleteOnboarding() == false) {
                return@update state.copy(
                    currentDestination = AppDestination.Onboarding(state.profile.role),
                    backStack = emptyList(),
                    authError = null
                )
            }
            val newStack = if (clearStack) emptyList() else state.backStack + state.currentDestination
            state.copy(
                currentDestination = destination,
                backStack = newStack,
                authError = null
            )
        }
        if (destination is AppDestination.OrdersList ||
            destination is AppDestination.OrderDetail ||
            destination is AppDestination.SellerShell
        ) {
            refreshOrdersAndNotifications(showFeedbackToast = false)
        }
    }

    fun navigateBack() {
        _uiState.update { state ->
            if (isLockedInOnboarding(state)) {
                return@update if (state.currentDestination is AppDestination.Onboarding) {
                    state.copy(currentDestination = AppDestination.RoleSelection, backStack = emptyList())
                } else {
                    state
                }
            }
            if (state.backStack.isEmpty()) {
                val root = when {
                    state.profile == null -> AppDestination.Welcome
                    !state.profile.hasCompleteOnboarding() -> AppDestination.Onboarding(state.profile.role)
                    state.profile.role == UserRole.SELLER -> AppDestination.SellerShell
                    else -> AppDestination.BuyerShell
                }
                state.copy(currentDestination = root, backStack = emptyList())
            } else {
                val previous = state.backStack.last()
                state.copy(
                    currentDestination = previous,
                    backStack = state.backStack.dropLast(1),
                    authError = null
                )
            }
        }
    }

    fun selectSellerTab(tab: SellerTab) {
        if (_uiState.value.profile?.hasCompleteOnboarding() == false) {
            emitToast("Please complete your profile to continue.")
            return
        }
        _uiState.update {
            it.copy(
                sellerTab = tab,
                currentDestination = AppDestination.SellerShell,
                backStack = emptyList()
            )
        }
        if (tab == SellerTab.HOME) {
            refreshOrdersAndNotifications(showFeedbackToast = false)
        }
        if (tab == SellerTab.AI_ASSISTANT) {
            val profile = _uiState.value.profile
            if (profile != null && profile.role == UserRole.SELLER) {
                viewModelScope.launch(Dispatchers.IO) {
                    loadKalakrutiAiHistory(profile)
                }
            }
        }
    }

    fun selectBuyerTab(tab: BuyerTab) {
        if (_uiState.value.profile?.hasCompleteOnboarding() == false) {
            emitToast("Please complete your profile to continue.")
            return
        }
        _uiState.update {
            it.copy(
                buyerTab = tab,
                currentDestination = AppDestination.BuyerShell,
                backStack = emptyList()
            )
        }
    }
    // endregion

    // region Authentication (Firebase Auth + Credential Manager Google Sign-In)
    fun clearAuthError() {
        _uiState.update { it.copy(authError = null) }
    }

    fun signInWithGoogle(context: Context) {
        if (_uiState.value.isAuthBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(isAuthBusy = true, authError = null) }
            when (val result = authRepository.signInWithGoogle(context)) {
                is FirebaseGoogleSignInResult.Success -> {
                    activeFirebaseIdToken = authRepository.getIdToken(forceRefresh = false)
                    handleAuthenticatedIdentity(result.identity, isSilentRestore = false)
                }
                is FirebaseGoogleSignInResult.Cancelled -> {
                    _uiState.update { it.copy(isAuthBusy = false) }
                }
                is FirebaseGoogleSignInResult.Unavailable -> {
                    _uiState.update {
                        it.copy(
                            isAuthBusy = false,
                            authError = "No Google account found on this device. Please add a Google account and try again."
                        )
                    }
                }
                is FirebaseGoogleSignInResult.Error -> {
                    _uiState.update {
                        it.copy(isAuthBusy = false, authError = result.message)
                    }
                }
            }
        }
    }

    private suspend fun handleAuthenticatedIdentity(
        identity: AuthenticatedIdentity,
        isSilentRestore: Boolean
    ) {
        readNotificationIds.clear()
        readNotificationIds.addAll(withContext(Dispatchers.IO) { localStore.loadReadNotificationIds(identity.uid) })
        if (seededSellerOrdersUserId != identity.uid) {
            knownSellerOrderIds.clear()
            seededSellerOrdersUserId = null
        }
        var remoteProfileError: DataError? = null
        val remoteProfile = if (dataLayer.isRemoteBackendActive) {
            when (val remoteRes = dataLayer.profiles.getProfile(identity.uid)) {
                is DataResult.Success -> remoteRes.data
                is DataResult.Error -> {
                    remoteProfileError = remoteRes.error
                    if (isSupabaseSetupPendingError(remoteRes.error)) {
                        markSupabaseSetupPending(remoteRes.error.userMessage, error = remoteRes.error, notify = false)
                    } else {
                        Log.e(
                            TAG,
                            "Remote profile lookup failed [${remoteRes.error.formatCodeLabel()}]: ${remoteRes.error.userMessage}"
                        )
                    }
                    null
                }
            }
        } else {
            null
        }

        val queuedProfile = synchronized(pendingSyncQueue) {
            pendingSyncQueue
                .filterIsInstance<PendingSyncOperation.UpsertProfile>()
                .lastOrNull { it.userId == identity.uid }
                ?.profile
        }
        val mergedProfile = mergeProfilesPreservingData(
            remote = remoteProfile,
            local = cachedSession,
            identity = identity,
            queuedProfile = queuedProfile
        )
        val pendingAvatarFile = pendingAvatarPaths[identity.uid]?.takeIf { java.io.File(it).exists() }
        val pendingAvatarUriStr = pendingAvatarFile?.let { Uri.fromFile(java.io.File(it)).toString() }

        _uiState.update { it.copy(isAuthBusy = false, pendingAvatarUri = pendingAvatarUriStr) }

        if (mergedProfile != null && mergedProfile.hasCompleteOnboarding()) {
            val shouldSyncEnriched = dataLayer.isRemoteBackendActive &&
                remoteProfile != null &&
                mergedProfile != remoteProfile
            val persisted = if (shouldSyncEnriched) {
                when (val upRes = dataLayer.profiles.upsertProfile(mergedProfile)) {
                    is DataResult.Success -> mergeProfilesPreservingData(
                        remote = upRes.data,
                        local = cachedSession,
                        identity = identity,
                        queuedProfile = mergedProfile
                    ) ?: upRes.data
                    is DataResult.Error -> {
                        enqueueSyncOperation(
                            PendingSyncOperation.UpsertProfile(
                                id = "profile_${mergedProfile.id}",
                                userId = mergedProfile.id,
                                profile = mergedProfile,
                                lastError = upRes.error.formatCodeLabel().ifBlank { upRes.error.userMessage }
                            )
                        )
                        markSupabaseSetupPending(upRes.error.userMessage, error = upRes.error, notify = false)
                        mergedProfile
                    }
                }
            } else {
                if (!dataLayer.isRemoteBackendActive) dataLayer.profiles.upsertProfile(mergedProfile)
                mergedProfile
            }
            sessionPreferences.saveProfile(persisted)
            cachedSession = sessionPreferences.sessionFlow.first()

            val refreshReport = refreshAllDataWithStatus(persisted.id)
            val queueReport = if (dataLayer.isRemoteBackendActive && synchronized(pendingSyncQueue) { pendingSyncQueue.isNotEmpty() }) {
                flushPendingSyncQueue()
            } else {
                QueueFlushReport(remainingCount = synchronized(pendingSyncQueue) { pendingSyncQueue.size })
            }
            if (remoteProfileError == null && refreshReport.allSucceeded && queueReport.remainingCount == 0 && queueReport.firstError == null) {
                _uiState.update {
                    it.copy(
                        isSupabaseSetupPending = false,
                        retryBanner = null,
                        lastSyncErrorCode = null
                    )
                }
                startRealtimeIfEligible()
            } else {
                val firstErr = queueReport.firstError ?: refreshReport.firstError ?: remoteProfileError
                if (firstErr != null || queueReport.remainingCount > 0) {
                    markSupabaseSetupPending(
                        reason = firstErr?.userMessage ?: "Pending local changes waiting for sync.",
                        error = firstErr,
                        notify = false
                    )
                }
            }

            val finalProfile = _uiState.value.profile ?: persisted
            val resolvedProfile = if (finalProfile.id == persisted.id && CloudUrlPolicy.isPermanentCloudUrl(finalProfile.avatarUrl)) {
                finalProfile
            } else persisted
            cacheProfileAvatar(resolvedProfile.id, resolvedProfile.avatarUrl)
            _uiState.update {
                it.copy(
                    profile = resolvedProfile,
                    storedRole = persisted.role,
                    sellerTab = SellerTab.HOME,
                    buyerTab = BuyerTab.EXPLORE
                )
            }
            refreshAvatarEnrichment()
            syncKalakrutiAiForProfile(resolvedProfile)
            startForegroundOrderPolling()
            val targetShell = if (persisted.role == UserRole.SELLER) AppDestination.SellerShell
                else AppDestination.BuyerShell
            val alreadyInShell = isSilentRestore && _uiState.value.currentDestination == targetShell
            if (!alreadyInShell) {
                navigateTo(targetShell, clearStack = true)
            }
            if (!isSilentRestore) {
                emitToast("Welcome back, ${persisted.fullName.ifBlank { persisted.email }}!")
            }
        } else {
            val draftProfile = mergedProfile ?: UserProfile(
                id = identity.uid,
                fullName = identity.fullName,
                phoneNumber = "",
                email = identity.email,
                role = cachedSession.role ?: UserRole.SELLER,
                studioOrCity = "",
                bio = "",
                avatarUrl = CloudUrlPolicy.sanitizeForCloud(identity.avatarUrl),
                isOnboarded = false,
                authMethod = AuthMethod.GOOGLE
            )
            _uiState.update { it.copy(profile = draftProfile.copy(isOnboarded = false)) }
            navigateTo(AppDestination.RoleSelection, clearStack = true)
        }
    }

    fun selectRole(role: UserRole) {
        val current = _uiState.value.profile
        val resolvedId = current?.id?.takeIf { it.isNotBlank() }
            ?: authRepository.currentIdentity()?.uid
            .orEmpty()
        val updated = (current ?: UserProfile(
            id = resolvedId,
            fullName = authRepository.currentIdentity()?.fullName.orEmpty(),
            phoneNumber = "",
            email = authRepository.currentIdentity()?.email.orEmpty(),
            role = role,
            studioOrCity = "",
            bio = "",
            authMethod = AuthMethod.GOOGLE
        )).copy(id = resolvedId, role = role)
        _uiState.update { it.copy(profile = updated, storedRole = role) }
        navigateTo(AppDestination.Onboarding(role))
    }

    fun completeOnboarding(
        role: UserRole,
        fullName: String,
        whatsappNumber: String,
        shippingAddress: String,
        city: String,
        state: String,
        pinCode: String,
        specialty: String = "",
        bio: String = ""
    ) {
        val validationError = listOfNotNull(
            OnboardingValidation.validateFullName(fullName),
            OnboardingValidation.validateWhatsAppNumber(whatsappNumber),
            OnboardingValidation.validateShippingAddress(shippingAddress),
            OnboardingValidation.validateCity(city),
            OnboardingValidation.validateState(state),
            OnboardingValidation.validatePinCode(pinCode)
        ).firstOrNull()
        if (validationError != null) {
            emitToast(validationError)
            return
        }

        val base = _uiState.value.profile
        val resolvedId = base?.id?.takeIf { it.isNotBlank() }
            ?: authRepository.currentIdentity()?.uid
            .orEmpty()
        if (resolvedId.isBlank()) {
            emitToast("Please sign in with Google to complete your profile.")
            return
        }
        val cleanCity = city.trim()
        val cleanState = state.trim()
        val completed = UserProfile(
            id = resolvedId,
            fullName = fullName.trim(),
            phoneNumber = whatsappNumber.trim(),
            email = base?.email.orEmpty().ifBlank { authRepository.currentIdentity()?.email.orEmpty() },
            role = role,
            studioOrCity = "$cleanCity, $cleanState",
            craftSpecialty = specialty.trim(),
            bio = bio.trim(),
            avatarUrl = base?.avatarUrl?.takeIf { it.isNotBlank() }
                ?: CloudUrlPolicy.sanitizeForCloud(authRepository.currentIdentity()?.avatarUrl),
            isOnboarded = true,
            authMethod = AuthMethod.GOOGLE,
            shippingAddress = shippingAddress.trim(),
            city = cleanCity,
            state = cleanState,
            pinCode = pinCode.trim()
        )
        viewModelScope.launch {
            _uiState.update { it.copy(isAuthBusy = true) }
            val saved = try {
                dataLayer.profiles.upsertProfile(completed)
            } finally {
                _uiState.update { it.copy(isAuthBusy = false) }
            }
            val savedLocallyDueToSetup: Boolean
            val persisted = when (saved) {
                is DataResult.Success -> {
                    savedLocallyDueToSetup = false
                    removeSyncOperation("profile_${completed.id}")
                    mergeProfilesPreservingData(
                        remote = saved.data,
                        local = cachedSession,
                        identity = authRepository.currentIdentity(),
                        queuedProfile = completed
                    ) ?: saved.data
                }
                is DataResult.Error -> {
                    if (isSupabaseSetupPendingError(saved.error)) {
                        savedLocallyDueToSetup = true
                        enqueueSyncOperation(
                            PendingSyncOperation.UpsertProfile(
                                id = "profile_${completed.id}",
                                userId = completed.id,
                                profile = completed,
                                lastError = saved.error.formatCodeLabel().ifBlank { saved.error.userMessage }
                            )
                        )
                        markSupabaseSetupPending(saved.error.userMessage, error = saved.error, notify = false)
                        completed
                    } else {
                        Log.e(TAG, "Onboarding upsert failed [${saved.error.formatCodeLabel()}]: ${saved.error.userMessage}")
                        emitToast(saved.error.userMessage)
                        return@launch
                    }
                }
            }
            cacheProfileAvatar(persisted.id, persisted.avatarUrl)
            sessionPreferences.saveProfile(persisted)
            cachedSession = sessionPreferences.sessionFlow.first()
            val refreshReport = refreshAllDataWithStatus(persisted.id)
            if (!savedLocallyDueToSetup && refreshReport.allSucceeded) {
                startRealtimeIfEligible()
            } else if (refreshReport.firstError != null) {
                markSupabaseSetupPending(refreshReport.firstError.userMessage, error = refreshReport.firstError, notify = false)
            }
            _uiState.update {
                it.copy(
                    profile = persisted,
                    storedRole = role,
                    sellerTab = SellerTab.HOME,
                    buyerTab = BuyerTab.EXPLORE
                )
            }
            syncKalakrutiAiForProfile(persisted)
            startForegroundOrderPolling()
            navigateTo(
                if (role == UserRole.SELLER) AppDestination.SellerShell
                else AppDestination.BuyerShell,
                clearStack = true
            )
            if (savedLocallyDueToSetup) {
                emitToast("Saved locally (${saved.errorOrNull()?.formatCodeLabel().orEmpty()}). Tap Retry when cloud sync is ready.")
            } else {
                emitToast("Welcome to Kalakriti, ${persisted.fullName}!")
            }
        }
    }

    fun switchRolePreview() {
        val current = _uiState.value.profile ?: return
        val nextRole = if (current.role == UserRole.SELLER) UserRole.BUYER else UserRole.SELLER
        val switched = current.copy(role = nextRole)
        viewModelScope.launch {
            val persisted = when (val res = dataLayer.profiles.upsertProfile(switched)) {
                is DataResult.Success -> {
                    removeSyncOperation("profile_${switched.id}")
                    mergeProfilesPreservingData(
                        remote = res.data,
                        local = cachedSession,
                        identity = authRepository.currentIdentity(),
                        queuedProfile = switched
                    ) ?: res.data
                }
                is DataResult.Error -> {
                    if (isSupabaseSetupPendingError(res.error)) {
                        enqueueSyncOperation(
                            PendingSyncOperation.UpsertProfile(
                                id = "profile_${switched.id}",
                                userId = switched.id,
                                profile = switched,
                                lastError = res.error.formatCodeLabel().ifBlank { res.error.userMessage }
                            )
                        )
                        markSupabaseSetupPending(res.error.userMessage, error = res.error, notify = false)
                    } else {
                        Log.e(TAG, "Role switch upsert failed [${res.error.formatCodeLabel()}]: ${res.error.userMessage}")
                    }
                    switched
                }
            }
            sessionPreferences.saveProfile(persisted)
            cachedSession = sessionPreferences.sessionFlow.first()
            _uiState.update {
                it.copy(
                    profile = persisted,
                    storedRole = nextRole,
                    sellerTab = SellerTab.HOME,
                    buyerTab = BuyerTab.EXPLORE
                )
            }
            syncKalakrutiAiForProfile(persisted)
            navigateTo(
                if (nextRole == UserRole.SELLER) AppDestination.SellerShell
                else AppDestination.BuyerShell,
                clearStack = true
            )
            emitToast("Switched to ${nextRole.label} view.")
        }
    }

    fun updateProfile(
        fullName: String,
        studioOrCity: String,
        phone: String,
        specialty: String,
        bio: String,
        shippingAddress: String? = null,
        city: String? = null,
        state: String? = null,
        pinCode: String? = null
    ) {
        if (fullName.isBlank()) {
            emitToast("Name cannot be empty.")
            return
        }
        val current = _uiState.value.profile ?: return
        val nextPhone = phone.trim()
        if (nextPhone.isNotBlank()) {
            val waErr = OnboardingValidation.validateWhatsAppNumber(nextPhone)
            if (waErr != null) {
                emitToast(waErr)
                return
            }
        }
        val nextPin = (pinCode ?: current.pinCode).trim()
        if (nextPin.isNotBlank()) {
            val pinErr = OnboardingValidation.validatePinCode(nextPin)
            if (pinErr != null) {
                emitToast(pinErr)
                return
            }
        }
        val updated = current.copy(
            fullName = fullName.trim(),
            studioOrCity = studioOrCity.trim(),
            phoneNumber = nextPhone,
            craftSpecialty = specialty.trim(),
            bio = bio.trim(),
            shippingAddress = (shippingAddress ?: current.shippingAddress).trim(),
            city = (city ?: current.city).trim(),
            state = (state ?: current.state).trim(),
            pinCode = nextPin,
            avatarUrl = CloudUrlPolicy.sanitizeForCloud(current.avatarUrl) ?: current.avatarUrl
        )
        viewModelScope.launch {
            val saved = when (val res = dataLayer.profiles.upsertProfile(updated)) {
                is DataResult.Success -> {
                    removeSyncOperation("profile_${updated.id}")
                    mergeProfilesPreservingData(
                        remote = res.data,
                        local = cachedSession,
                        identity = authRepository.currentIdentity(),
                        queuedProfile = updated
                    ) ?: res.data
                }
                is DataResult.Error -> {
                    if (isSupabaseSetupPendingError(res.error)) {
                        enqueueSyncOperation(
                            PendingSyncOperation.UpsertProfile(
                                id = "profile_${updated.id}",
                                userId = updated.id,
                                profile = updated,
                                lastError = res.error.formatCodeLabel().ifBlank { res.error.userMessage }
                            )
                        )
                        markSupabaseSetupPending(res.error.userMessage, error = res.error)
                        updated
                    } else {
                        Log.e(TAG, "Profile update failed [${res.error.formatCodeLabel()}]: ${res.error.userMessage}")
                        emitToast(res.error.userMessage)
                        return@launch
                    }
                }
            }
            sessionPreferences.saveProfile(saved)
            cachedSession = sessionPreferences.sessionFlow.first()
            cacheProfileAvatar(saved.id, saved.avatarUrl)
            _uiState.update { it.copy(profile = saved) }
            refreshAvatarEnrichment()
            emitToast(
                if (synchronized(pendingSyncQueue) { pendingSyncQueue.any { it.id == "profile_${updated.id}" } }) {
                    "Profile saved locally and queued for cloud sync."
                } else {
                    "Profile updated successfully."
                }
            )
            navigateBack()
        }
    }

    /** Uploads a newly picked profile image into Supabase Storage's `profile-images` bucket. */
    fun updateProfileAvatar(uri: Uri) {
        val current = _uiState.value.profile ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isUpdatingAvatar = true) }
            val durableFile = withContext(Dispatchers.IO) {
                ChatImageHelper.saveDurableAvatar(getApplication(), current.id, uri)
            }
            val bitmap = withContext(Dispatchers.IO) {
                runCatching {
                    val stream = if (durableFile != null && durableFile.exists()) {
                        durableFile.inputStream()
                    } else {
                        getApplication<Application>().contentResolver.openInputStream(uri)
                    }
                    stream?.use { BitmapFactory.decodeStream(it) }
                }.getOrNull()
            }
            if (bitmap == null || durableFile == null) {
                _uiState.update { it.copy(isUpdatingAvatar = false) }
                emitToast("Could not read the selected profile photo.")
                return@launch
            }

            // Show durable local preview immediately without overwriting existing permanent cloud avatarUrl
            savePendingAvatarPointer(current.id, durableFile.absolutePath)

            if (!dataLayer.isRemoteBackendActive) {
                val localUri = Uri.fromFile(durableFile).toString()
                val updatedLocal = current.copy(avatarUrl = current.avatarUrl ?: localUri)
                sessionPreferences.saveProfile(updatedLocal)
                _uiState.update { it.copy(profile = updatedLocal, isUpdatingAvatar = false) }
                emitToast("Profile photo saved locally in preview mode.")
                return@launch
            }

            val token = activeFirebaseIdToken ?: authRepository.getIdToken(forceRefresh = true)
            if (token.isNullOrBlank()) {
                val err = DataError.Unauthorized("Sign in required before uploading profile photo.")
                enqueueSyncOperation(
                    PendingSyncOperation.UploadAvatar(
                        id = "avatar_${current.id}",
                        userId = current.id,
                        localFilePath = durableFile.absolutePath,
                        lastError = err.formatCodeLabel()
                    )
                )
                markSupabaseSetupPending(err.userMessage, error = err, notify = false)
                _uiState.update { it.copy(isUpdatingAvatar = false) }
                emitToast("Photo saved locally — sign in and tap Retry to upload.")
                return@launch
            }

            activeFirebaseIdToken = token
            when (val uploadRes = dataLayer.storage.uploadProfileImage(token, current.id, bitmap)) {
                is DataResult.Error -> {
                    Log.e(TAG, "Avatar upload failed [${uploadRes.error.formatCodeLabel()}]: ${uploadRes.error.userMessage}")
                    enqueueSyncOperation(
                        PendingSyncOperation.UploadAvatar(
                            id = "avatar_${current.id}",
                            userId = current.id,
                            localFilePath = durableFile.absolutePath,
                            lastError = uploadRes.error.formatCodeLabel().ifBlank { uploadRes.error.userMessage }
                        )
                    )
                    markSupabaseSetupPending(uploadRes.error.userMessage, error = uploadRes.error)
                    _uiState.update { it.copy(isUpdatingAvatar = false) }
                    emitToast("Photo saved locally (${uploadRes.error.formatCodeLabel().ifBlank { "error" }}). Tap Retry when ready.")
                }
                is DataResult.Success -> {
                    val permanentUrl = uploadRes.data.trim()
                    if (!CloudUrlPolicy.isPermanentCloudUrl(permanentUrl)) {
                        val err = DataError.Server("Storage returned an invalid non-permanent URL.")
                        enqueueSyncOperation(
                            PendingSyncOperation.UploadAvatar(
                                id = "avatar_${current.id}",
                                userId = current.id,
                                localFilePath = durableFile.absolutePath,
                                lastError = err.userMessage
                            )
                        )
                        markSupabaseSetupPending(err.userMessage, error = err)
                        _uiState.update { it.copy(isUpdatingAvatar = false) }
                        return@launch
                    }

                    val bustedUrl = "$permanentUrl?t=${System.currentTimeMillis()}"
                    val updated = current.copy(avatarUrl = bustedUrl)
                    val saved = when (val res = dataLayer.profiles.upsertProfile(updated)) {
                        is DataResult.Success -> {
                            removeSyncOperation("avatar_${current.id}")
                            removeSyncOperation("profile_${current.id}")
                            savePendingAvatarPointer(current.id, null)
                            ChatImageHelper.deleteLocalPendingFile(durableFile.absolutePath)
                            res.data.copy(avatarUrl = CloudUrlPolicy.sanitizeForCloud(res.data.avatarUrl) ?: bustedUrl)
                        }
                        is DataResult.Error -> {
                            Log.e(TAG, "Profile avatar URL upsert failed [${res.error.formatCodeLabel()}]: ${res.error.userMessage}")
                            enqueueSyncOperation(
                                PendingSyncOperation.UpsertProfile(
                                    id = "profile_${current.id}",
                                    userId = current.id,
                                    profile = updated,
                                    lastError = res.error.formatCodeLabel().ifBlank { res.error.userMessage }
                                )
                            )
                            markSupabaseSetupPending(res.error.userMessage, error = res.error)
                            updated
                        }
                    }
                    sessionPreferences.saveProfile(saved)
                    cachedSession = sessionPreferences.sessionFlow.first()
                    cacheProfileAvatar(saved.id, saved.avatarUrl)
                    _uiState.update { it.copy(profile = saved, isUpdatingAvatar = false) }
                    refreshAvatarEnrichment()
                    emitToast(
                        if (synchronized(pendingSyncQueue) { pendingSyncQueue.any { it.id == "profile_${current.id}" } }) {
                            "Photo uploaded — profile sync queued for retry."
                        } else {
                            "Profile photo updated!"
                        }
                    )
                }
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            foregroundPollingJob?.cancel()
            foregroundPollingJob = null
            realtimeClient.disconnect()
            authRepository.signOut()
            activeFirebaseIdToken = null
            cachedSession = sessionPreferences.sessionFlow.first()
            readNotificationIds.clear()
            knownSellerOrderIds.clear()
            seededSellerOrdersUserId = null
            _notifications.value = emptyList()
            clearInMemoryAiState()
            _uiState.update {
                it.copy(
                    profile = null,
                    authError = null,
                    isAuthBusy = false,
                    isRealtimeConnected = false,
                    pendingAvatarUri = null
                )
            }
            navigateTo(AppDestination.Auth, clearStack = true)
            emitToast("Signed out of your Google account.")
        }
    }

    fun deleteAccount() {
        viewModelScope.launch {
            foregroundPollingJob?.cancel()
            foregroundPollingJob = null
            realtimeClient.disconnect()
            val current = _uiState.value.profile
            if (current != null) {
                val token = activeFirebaseIdToken
                if (dataLayer.isRemoteBackendActive && !token.isNullOrBlank()) {
                    dataLayer.storage.deleteProfileImage(token, current.id)
                }
                dataLayer.profiles.deleteProfile(current.id)
                synchronized(pendingSyncQueue) {
                    pendingSyncQueue.removeAll { op ->
                        when (op) {
                            is PendingSyncOperation.UpsertProfile -> op.userId == current.id
                            is PendingSyncOperation.UploadAvatar -> op.userId == current.id
                            is PendingSyncOperation.UpsertProduct -> op.product.sellerId == current.id
                            is PendingSyncOperation.CreateOrder -> op.order.buyerId == current.id
                            is PendingSyncOperation.UpdateOrderStatus -> op.actorUserId == current.id
                        }
                    }
                    localStore.savePendingSyncQueue(pendingSyncQueue.toList())
                    updatePendingSyncOrderIdsLocked()
                }
                pendingAvatarPaths.remove(current.id)?.let { ChatImageHelper.deleteLocalPendingFile(it) }
                localStore.savePendingAvatarPath(current.id, null)
                localStore.clearAiChat(current.id, removeConversationEntry = true)
            }
            if (!dataLayer.isRemoteBackendActive) {
                dataLayer.resetLocalPreviewIfApplicable()
            }
            authRepository.clearAllSession()
            activeFirebaseIdToken = null
            cachedSession = StoredSession()
            readNotificationIds.clear()
            knownSellerOrderIds.clear()
            seededSellerOrdersUserId = null
            _notifications.value = emptyList()
            clearInMemoryAiState()
            _uiState.update {
                KalakrutiUiState(
                    currentDestination = AppDestination.Welcome,
                    isSupabaseConfigured = dataLayer.isRemoteBackendActive,
                    isDemoDataSource = !dataLayer.isRemoteBackendActive
                )
            }
            if (!dataLayer.isRemoteBackendActive) refreshAllData(null)
            emitToast("Account data removed.")
        }
    }
    // endregion

    // region Buyer Search & Saved
    fun updateExploreQuery(query: String) {
        _uiState.update { it.copy(exploreQuery = query) }
    }

    fun selectFilterCategory(category: CraftCategory?) {
        _uiState.update { it.copy(selectedFilterCategory = category) }
    }

    fun toggleSavedProduct(productId: String) {
        val buyerId = _uiState.value.profile?.id ?: return
        val wasSaved = productId in _savedProductIds.value
        // Immediate optimistic UI update so bookmark/save taps feel instantaneous
        _savedProductIds.update { ids ->
            if (wasSaved) ids - productId else ids + productId
        }
        viewModelScope.launch {
            when (val res = dataLayer.products.setProductSaved(buyerId, productId, save = !wasSaved)) {
                is DataResult.Success -> {
                    emitToast(if (wasSaved) "Removed from saved items" else "Saved to your wishlist")
                }
                is DataResult.Error -> {
                    if (isSupabaseSetupPendingError(res.error)) {
                        markSupabaseSetupPending(res.error.userMessage)
                        emitToast(if (wasSaved) "Removed from saved items" else "Saved locally to your wishlist")
                    } else {
                        // Revert optimistic state on hard failure
                        _savedProductIds.update { ids ->
                            if (wasSaved) ids + productId else ids - productId
                        }
                        emitToast(res.error.userMessage)
                    }
                }
            }
        }
    }
    // endregion

    // region Seller Product Creation & AI Cataloguing
    fun startManualProductCreation() {
        aiListingJob?.cancel()
        _uiState.update {
            it.copy(
                productDraft = ProductDraft(createdWithAi = false),
                imageEditorSession = null,
                aiCatalogState = AiCatalogUiState.Idle,
                aiStep = 1
            )
        }
        navigateTo(AppDestination.ManualProductForm)
    }

    fun startAiProductWorkflow() {
        aiListingJob?.cancel()
        _uiState.update {
            it.copy(
                productDraft = ProductDraft(createdWithAi = true),
                imageEditorSession = null,
                aiCatalogState = AiCatalogUiState.Idle,
                aiStep = 1
            )
        }
        navigateTo(AppDestination.AiProductWorkflow)
    }

    fun startEditProduct(product: Product) {
        _uiState.update {
            it.copy(
                productDraft = ProductDraft(
                    editingProductId = product.id,
                    title = product.title,
                    category = product.category,
                    description = product.description,
                    tags = product.tags,
                    priceText = product.priceInr.toLong().toString(),
                    quantityText = product.availableQuantity.toString(),
                    materialsNote = product.materialsNote,
                    localImageUri = product.localImageUri,
                    fallbackImageResId = product.imageResId,
                    enhancementPreset = product.enhancementApplied,
                    createdWithAi = product.createdWithAi,
                    status = product.status,
                    additionalImageUris = product.additionalImageUris,
                    primaryImageRotationDeg = 0,
                    additionalImageRotations = emptyMap()
                ),
                imageEditorSession = null,
                aiCatalogState = AiCatalogUiState.Idle
            )
        }
        navigateTo(AppDestination.EditProduct(product.id))
    }

    fun addDraftAdditionalImage(uri: Uri) {
        val currentSize = _uiState.value.productDraft.additionalImageUris.size
        if (currentSize >= 4) return
        viewModelScope.launch {
            val validationError = withContext(Dispatchers.IO) {
                ProductImageCropEngine.validateImageUri(getApplication(), uri)
            }
            if (validationError != null) {
                emitToast(validationError)
                return@launch
            }
            val decodedResult = withContext(Dispatchers.IO) {
                val oriented = ImageRotationHelper.decodeAutoOrientedBitmap(getApplication(), uri) ?: return@withContext null
                val saved = ImageRotationHelper.saveDurableProductImage(
                    context = getApplication(),
                    source = oriented,
                    fileNamePrefix = "orig_extra"
                )
                oriented to saved
            }
            if (decodedResult == null) {
                emitToast("Could not load this image. Please try a JPG, PNG, or WebP photo.")
                return@launch
            }
            val (orientedBitmap, savedFile) = decodedResult
            val storedUri = savedFile?.let { Uri.fromFile(it).toString() } ?: uri.toString()
            val cropState = ImageCropState(sourceUri = storedUri)
            var addedUri: String? = null
            _uiState.update { state ->
                val current = state.productDraft.additionalImageUris
                if (current.size >= 4 || storedUri in current) return@update state
                val updated = state.productDraft.copy(
                    additionalImageUris = current + storedUri,
                    additionalImageRotations = state.productDraft.additionalImageRotations + (storedUri to 0),
                    additionalCropStates = state.productDraft.additionalCropStates + (storedUri to cropState)
                )
                localStore.saveDraftBackup(updated)
                addedUri = storedUri
                state.copy(productDraft = updated, pendingDraftBackupTitle = updated.title)
            }
            val targetUri = addedUri ?: return@launch
            launchEditorSession(
                target = ImageEditTarget.Additional(targetUri),
                initialCropState = cropState,
                baseBitmap = orientedBitmap
            )
        }
    }

    fun rotateDraftAdditionalImage(rawUri: String, deltaDegrees: Int) {
        val step = ImageRotationHelper.normalizeRotationDegrees(deltaDegrees)
        if (step == 0) return
        val currentDeg = _uiState.value.productDraft.additionalImageRotations[rawUri] ?: 0
        val newDeg = ImageRotationHelper.normalizeRotationDegrees(currentDeg + step)
        val currentCrop = _uiState.value.productDraft.additionalCropStates[rawUri]

        // Immediately persist rotated degree so UI and draft backup never revert while baking pixels.
        _uiState.update { state ->
            val updatedCrop = (currentCrop ?: ImageCropState(sourceUri = rawUri)).let { crop ->
                val (fx, fy) = ProductImageCropEngine.transformFocusOnRotate(crop.focusX, crop.focusY, step)
                crop.copy(rotationDegrees = newDeg, focusX = fx, focusY = fy)
            }
            val updated = state.productDraft.copy(
                additionalImageRotations = state.productDraft.additionalImageRotations + (rawUri to newDeg),
                additionalCropStates = state.productDraft.additionalCropStates + (rawUri to updatedCrop)
            )
            localStore.saveDraftBackup(updated)
            state.copy(productDraft = updated)
        }

        // Bake the rotation into a fresh durable local JPEG file so aspect ratio, Coil cache & upload stay true.
        if (!CloudUrlPolicy.isPermanentCloudUrl(rawUri)) {
            viewModelScope.launch {
                val bakedFile = withContext(Dispatchers.IO) {
                    ImageRotationHelper.bakeRotationIntoDurableFile(
                        context = getApplication(),
                        uriOrPath = rawUri,
                        rotationDegrees = step,
                        fileNamePrefix = "extra_rot"
                    )
                } ?: return@launch
                val newUri = Uri.fromFile(bakedFile).toString()
                val preservedSourceUri = _uiState.value.productDraft.additionalCropStates[rawUri]?.sourceUri
                _uiState.update { state ->
                    val currentList = state.productDraft.additionalImageUris
                    val idx = currentList.indexOf(rawUri)
                    if (idx < 0) return@update state
                    val updatedList = currentList.toMutableList().apply { set(idx, newUri) }
                    val updatedRotations = (state.productDraft.additionalImageRotations - rawUri) + (newUri to newDeg)
                    val prevCrop = state.productDraft.additionalCropStates[rawUri] ?: ImageCropState(sourceUri = rawUri)
                    val updatedCropStates = (state.productDraft.additionalCropStates - rawUri) +
                        (newUri to prevCrop.copy(rotationDegrees = newDeg))
                    val updated = state.productDraft.copy(
                        additionalImageUris = updatedList,
                        additionalImageRotations = updatedRotations,
                        additionalCropStates = updatedCropStates
                    )
                    localStore.saveDraftBackup(updated)
                    state.copy(productDraft = updated)
                }
                if (rawUri != newUri && rawUri != preservedSourceUri) {
                    ChatImageHelper.deleteLocalPendingFile(rawUri)
                }
            }
        }
    }

    fun removeDraftAdditionalImage(rawUri: String) {
        val originalSource = _uiState.value.productDraft.additionalCropStates[rawUri]?.sourceUri
        _uiState.update { state ->
            val updated = state.productDraft.copy(
                additionalImageUris = state.productDraft.additionalImageUris.filterNot { it == rawUri },
                additionalImageRotations = state.productDraft.additionalImageRotations - rawUri,
                additionalCropStates = state.productDraft.additionalCropStates - rawUri
            )
            localStore.saveDraftBackup(updated)
            state.copy(productDraft = updated)
        }
        ChatImageHelper.deleteLocalPendingFile(rawUri)
        if (!originalSource.isNullOrBlank() && originalSource != rawUri) {
            ChatImageHelper.deleteLocalPendingFile(originalSource)
        }
    }

    fun restoreDraftBackup() {
        val backup = localStore.loadDraftBackup() ?: return
        _uiState.update {
            it.copy(
                productDraft = backup,
                imageEditorSession = null,
                pendingDraftBackupTitle = null
            )
        }
        navigateTo(
            if (backup.createdWithAi) AppDestination.AiProductWorkflow else AppDestination.ManualProductForm
        )
        // Rehydrate primary bitmap preview from the durable local file if available.
        val localUri = backup.localImageUri
        if (!localUri.isNullOrBlank() && !CloudUrlPolicy.isPermanentCloudUrl(localUri)) {
            viewModelScope.launch {
                val decoded = withContext(Dispatchers.IO) {
                    ImageRotationHelper.decodeLocalUriOrPath(getApplication(), localUri)
                } ?: return@launch
                val enhanced = withContext(Dispatchers.Default) {
                    ImageEnhancementProcessor.applyPreset(decoded, backup.enhancementPreset)
                }
                _uiState.update { state ->
                    if (state.productDraft.localImageUri == localUri) {
                        state.copy(
                            productDraft = state.productDraft.copy(
                                previewBitmap = decoded,
                                enhancedBitmap = enhanced
                            )
                        )
                    } else state
                }
            }
        }
        emitToast("Restored your saved local draft.")
    }

    fun discardDraftBackup() {
        localStore.clearDraftBackup()
        _uiState.update { it.copy(pendingDraftBackupTitle = null, imageEditorSession = null) }
    }

    fun dismissRetryBanner() {
        _uiState.update { it.copy(retryBanner = null) }
    }

    fun retryLastBannerAction() {
        val banner = _uiState.value.retryBanner ?: return
        when (banner.id) {
            "publish_retry" -> {
                _uiState.update { it.copy(retryBanner = banner.copy(isRetrying = true)) }
                publishDraft(asDraft = lastPublishAsDraft)
            }
            "supabase_sync" -> {
                if (banner.isRetrying) return
                viewModelScope.launch {
                    dataLayer.resetAuthConfigHint()
                    _uiState.update {
                        it.copy(retryBanner = buildSyncBanner(isRetrying = true))
                    }
                    val userId = _uiState.value.profile?.id
                    val queueReport = flushPendingSyncQueue()
                    val refreshReport = refreshAllDataWithStatus(userId)

                    val confirmedAllOk = dataLayer.isRemoteBackendActive &&
                        queueReport.remainingCount == 0 &&
                        queueReport.firstError == null &&
                        refreshReport.allSucceeded

                    if (confirmedAllOk) {
                        hasNotifiedSetupPending = false
                        _uiState.update {
                            it.copy(
                                isSupabaseSetupPending = false,
                                retryBanner = null,
                                lastSyncErrorCode = null,
                                pendingSyncCount = 0
                            )
                        }
                        startRealtimeIfEligible()
                        emitToast("Cloud sync complete — all changes saved!")
                    } else {
                        val firstErr = queueReport.firstError ?: refreshReport.firstError
                        val codeInfo = firstErr?.formatCodeLabel()?.takeIf { it.isNotBlank() }
                        Log.e(
                            TAG,
                            "Retry sync incomplete: remaining=${queueReport.remainingCount}, ok=${queueReport.confirmed2xxCount + refreshReport.confirmed2xxCount}, code=${codeInfo ?: "none"}, err=${firstErr?.userMessage}"
                        )
                        _uiState.update {
                            it.copy(
                                isSupabaseSetupPending = true,
                                lastSyncErrorCode = codeInfo ?: it.lastSyncErrorCode,
                                pendingSyncCount = queueReport.remainingCount,
                                retryBanner = buildSyncBanner(error = firstErr, isRetrying = false)
                            )
                        }
                        emitToast(
                            if (codeInfo != null) "Sync still failing ($codeInfo). Changes stay saved locally."
                            else "Cloud sync still unavailable. Changes stay saved locally."
                        )
                    }
                }
            }
        }
    }

    private suspend fun flushPendingSyncQueue(): QueueFlushReport {
        if (!dataLayer.isRemoteBackendActive) {
            return QueueFlushReport(remainingCount = synchronized(pendingSyncQueue) { pendingSyncQueue.size })
        }
        val snapshot = synchronized(pendingSyncQueue) { pendingSyncQueue.toList() }
        if (snapshot.isEmpty()) return QueueFlushReport()

        var okCount = 0
        var firstErr: DataError? = null

        for (op in snapshot) {
            when (op) {
                is PendingSyncOperation.UploadAvatar -> {
                    val file = java.io.File(op.localFilePath)
                    if (!file.exists()) {
                        removeSyncOperation(op.id)
                        savePendingAvatarPointer(op.userId, null)
                        continue
                    }
                    val token = activeFirebaseIdToken ?: authRepository.getIdToken(forceRefresh = true)
                    if (token.isNullOrBlank()) {
                        val err = DataError.Unauthorized("Sign in token missing for avatar upload.")
                        if (firstErr == null) firstErr = err
                        updateSyncOperation(op.copy(lastError = err.formatCodeLabel()))
                        continue
                    }
                    activeFirebaseIdToken = token
                    val bitmap = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(file.absolutePath) }
                    if (bitmap == null) {
                        val err = DataError.Validation("Saved avatar file could not be decoded.")
                        if (firstErr == null) firstErr = err
                        continue
                    }
                    when (val upRes = dataLayer.storage.uploadProfileImage(token, op.userId, bitmap)) {
                        is DataResult.Error -> {
                            Log.e(TAG, "Queued avatar upload failed [${upRes.error.formatCodeLabel()}]: ${upRes.error.userMessage}")
                            if (firstErr == null) firstErr = upRes.error
                            updateSyncOperation(op.copy(lastError = upRes.error.formatCodeLabel()))
                        }
                        is DataResult.Success -> {
                            val permanentUrl = "${upRes.data.trim()}?t=${System.currentTimeMillis()}"
                            if (!CloudUrlPolicy.isPermanentCloudUrl(permanentUrl)) continue
                            val baseProfile = _uiState.value.profile?.takeIf { it.id == op.userId }
                                ?: buildProfileFromSession(cachedSession)
                            val updated = baseProfile.copy(avatarUrl = permanentUrl)
                            when (val profRes = dataLayer.profiles.upsertProfile(updated)) {
                                is DataResult.Success -> {
                                    okCount += 1
                                    removeSyncOperation(op.id)
                                    savePendingAvatarPointer(op.userId, null)
                                    ChatImageHelper.deleteLocalPendingFile(op.localFilePath)
                                    val merged = profRes.data.copy(avatarUrl = permanentUrl)
                                    sessionPreferences.saveProfile(merged)
                                    _uiState.update { state ->
                                        if (state.profile?.id == op.userId) state.copy(profile = merged) else state
                                    }
                                }
                                is DataResult.Error -> {
                                    if (firstErr == null) firstErr = profRes.error
                                    updateSyncOperation(op.copy(lastError = profRes.error.formatCodeLabel()))
                                }
                            }
                        }
                    }
                }

                is PendingSyncOperation.UpsertProfile -> {
                    when (val res = dataLayer.profiles.upsertProfile(op.profile)) {
                        is DataResult.Success -> {
                            okCount += 1
                            removeSyncOperation(op.id)
                            val merged = mergeProfilesPreservingData(
                                remote = res.data,
                                local = cachedSession,
                                identity = authRepository.currentIdentity(),
                                queuedProfile = op.profile
                            ) ?: res.data
                            sessionPreferences.saveProfile(merged)
                            _uiState.update { state ->
                                if (state.profile?.id == op.userId) state.copy(profile = merged) else state
                            }
                        }
                        is DataResult.Error -> {
                            Log.e(TAG, "Queued profile upsert failed [${res.error.formatCodeLabel()}]: ${res.error.userMessage}")
                            if (firstErr == null) firstErr = res.error
                            updateSyncOperation(op.copy(lastError = res.error.formatCodeLabel()))
                        }
                    }
                }

                is PendingSyncOperation.UpsertProduct -> {
                    var primaryUrl = op.uploadedPrimaryImageUrl
                        ?: CloudUrlPolicy.sanitizeForCloud(op.product.localImageUri)
                    var enhancedUrl = op.uploadedEnhancedImageUrl
                        ?: CloudUrlPolicy.sanitizeForCloud(op.product.enhancedImageUrl)
                    var uploadFailedErr: DataError? = null

                    if (primaryUrl == null && !op.localPrimaryImagePath.isNullOrBlank()) {
                        val token = activeFirebaseIdToken ?: authRepository.getIdToken(forceRefresh = true)
                        if (token.isNullOrBlank()) {
                            uploadFailedErr = DataError.Unauthorized("Sign in token missing for product image upload.")
                        } else {
                            activeFirebaseIdToken = token
                            val primaryFile = java.io.File(op.localPrimaryImagePath)
                            val bitmap = withContext(Dispatchers.IO) {
                                if (primaryFile.exists()) {
                                    ImageRotationHelper.decodeAutoOrientedBitmap(
                                        getApplication(),
                                        Uri.fromFile(primaryFile)
                                    )
                                } else null
                            }
                            if (bitmap != null) {
                                when (val upRes = dataLayer.storage.uploadProductImage(token, op.product.sellerId, op.productId, bitmap)) {
                                    is DataResult.Success -> {
                                        primaryUrl = ImageRotationHelper.withCacheBustQuery(upRes.data)
                                        updateSyncOperation(op.copy(uploadedPrimaryImageUrl = primaryUrl, lastError = null))
                                    }
                                    is DataResult.Error -> {
                                        Log.e(TAG, "Queued product image upload failed [${upRes.error.formatCodeLabel()}]: ${upRes.error.userMessage}")
                                        uploadFailedErr = upRes.error
                                    }
                                }
                                if (!bitmap.isRecycled) bitmap.recycle()
                            }
                        }
                    }

                    if (uploadFailedErr != null) {
                        if (firstErr == null) firstErr = uploadFailedErr
                        updateSyncOperation(op.copy(uploadedPrimaryImageUrl = primaryUrl, lastError = uploadFailedErr.formatCodeLabel()))
                        continue
                    }

                    if (enhancedUrl == null && !op.localEnhancedImagePath.isNullOrBlank()) {
                        val token = activeFirebaseIdToken ?: authRepository.getIdToken(forceRefresh = false)
                        if (!token.isNullOrBlank()) {
                            val enhFile = java.io.File(op.localEnhancedImagePath)
                            val enhBitmap = withContext(Dispatchers.IO) {
                                if (enhFile.exists()) {
                                    ImageRotationHelper.decodeAutoOrientedBitmap(
                                        getApplication(),
                                        Uri.fromFile(enhFile)
                                    )
                                } else null
                            }
                            if (enhBitmap != null) {
                                when (val enhRes = dataLayer.storage.uploadEnhancedImage(token, op.product.sellerId, op.productId, enhBitmap)) {
                                    is DataResult.Success -> {
                                        enhancedUrl = ImageRotationHelper.withCacheBustQuery(enhRes.data)
                                        primaryUrl = enhancedUrl
                                    }
                                    is DataResult.Error -> {
                                        Log.w(TAG, "Queued enhanced image upload skipped: ${enhRes.error.userMessage}")
                                    }
                                }
                                if (!enhBitmap.isRecycled) enhBitmap.recycle()
                            }
                        }
                    }

                    val productToSave = op.product.copy(
                        localImageUri = enhancedUrl ?: primaryUrl ?: op.product.localImageUri,
                        enhancedImageUrl = enhancedUrl
                    )
                    when (val saveRes = dataLayer.products.upsertProduct(productToSave)) {
                        is DataResult.Success -> {
                            okCount += 1
                            removeSyncOperation(op.id)
                            ChatImageHelper.deleteLocalPendingFile(op.localPrimaryImagePath)
                            ChatImageHelper.deleteLocalPendingFile(op.localEnhancedImagePath)
                            val synced = enrichProduct(
                                saveRes.data.copy(
                                    localImageUri = enhancedUrl ?: primaryUrl ?: saveRes.data.localImageUri,
                                    enhancedImageUrl = enhancedUrl ?: saveRes.data.enhancedImageUrl
                                )
                            )
                            _products.update { list ->
                                if (list.any { it.id == synced.id }) list.map { if (it.id == synced.id) synced else it }
                                else listOf(synced) + list
                            }
                        }
                        is DataResult.Error -> {
                            Log.e(TAG, "Queued product upsert failed [${saveRes.error.formatCodeLabel()}]: ${saveRes.error.userMessage}")
                            if (firstErr == null) firstErr = saveRes.error
                            updateSyncOperation(
                                op.copy(
                                    uploadedPrimaryImageUrl = primaryUrl,
                                    uploadedEnhancedImageUrl = enhancedUrl,
                                    lastError = saveRes.error.formatCodeLabel()
                                )
                            )
                        }
                    }
                }

                is PendingSyncOperation.CreateOrder -> {
                    val activeUid = _uiState.value.profile?.id
                    if (!activeUid.isNullOrBlank() && op.order.buyerId != activeUid) {
                        continue
                    }
                    when (val res = dataLayer.orders.createOrder(op.order)) {
                        is DataResult.Success -> {
                            okCount += 1
                            removeSyncOperation(op.id)
                            val synced = enrichOrder(res.data).copy(
                                orderReference = res.data.orderReference.ifBlank { op.order.orderReference },
                                productImageResId = op.order.productImageResId,
                                productImageUri = res.data.productImageUri ?: op.order.productImageUri
                            )
                            _orders.update { list ->
                                val updated = if (list.any { it.id == synced.id }) {
                                    list.map { if (it.id == synced.id) synced else it }
                                } else {
                                    listOf(synced) + list
                                }
                                localStore.saveOrders(updated)
                                updated
                            }
                        }
                        is DataResult.Error -> {
                            Log.w(TAG, "Queued order create failed [${res.error.formatCodeLabel()}]: ${res.error.userMessage}")
                            if (firstErr == null) firstErr = res.error
                            updateSyncOperation(op.copy(lastError = res.error.formatCodeLabel()))
                        }
                    }
                }

                is PendingSyncOperation.UpdateOrderStatus -> {
                    val activeUid = _uiState.value.profile?.id
                    if (!activeUid.isNullOrBlank() && op.actorUserId.isNotBlank() && op.actorUserId != activeUid) {
                        continue
                    }
                    when (val res = dataLayer.orders.updateOrderStatus(op.orderId, op.status, op.trackingNote)) {
                        is DataResult.Success -> {
                            okCount += 1
                            removeSyncOperation(op.id)
                            res.data?.let { serverOrder ->
                                val enriched = enrichOrder(serverOrder)
                                _orders.update { list ->
                                    val updated = list.map { if (it.id == op.orderId) enriched else it }
                                    localStore.saveOrders(updated)
                                    updated
                                }
                            }
                        }
                        is DataResult.Error -> {
                            Log.w(TAG, "Queued order status update failed [${res.error.formatCodeLabel()}]: ${res.error.userMessage}")
                            if (firstErr == null) firstErr = res.error
                            updateSyncOperation(op.copy(lastError = res.error.formatCodeLabel()))
                        }
                    }
                }
            }
        }

        val remaining = synchronized(pendingSyncQueue) { pendingSyncQueue.size }
        return QueueFlushReport(confirmed2xxCount = okCount, remainingCount = remaining, firstError = firstErr)
    }

    fun setDraftImageFromUri(uri: Uri) {
        viewModelScope.launch {
            val validationError = withContext(Dispatchers.IO) {
                ProductImageCropEngine.validateImageUri(getApplication(), uri)
            }
            if (validationError != null) {
                emitToast(validationError)
                return@launch
            }
            val result = withContext(Dispatchers.IO) {
                val oriented = ImageRotationHelper.decodeAutoOrientedBitmap(getApplication(), uri) ?: return@withContext null
                val savedFile = ImageRotationHelper.saveDurableProductImage(
                    context = getApplication(),
                    source = oriented,
                    fileNamePrefix = "orig_primary"
                )
                oriented to savedFile
            }
            if (result == null) {
                emitToast("Could not load the selected image. Please try a JPG, PNG, or WebP photo.")
                return@launch
            }
            val (bitmap, savedFile) = result
            val preset = _uiState.value.productDraft.enhancementPreset
            val enhanced = withContext(Dispatchers.Default) {
                ImageEnhancementProcessor.applyPreset(bitmap, preset)
            }
            val durableUri = savedFile?.let { Uri.fromFile(it).toString() } ?: uri.toString()
            val cropState = ImageCropState(sourceUri = durableUri)
            _uiState.update {
                val updated = it.productDraft.copy(
                    localImageUri = durableUri,
                    previewBitmap = bitmap,
                    enhancedBitmap = enhanced,
                    primaryImageRotationDeg = 0,
                    primaryCropState = cropState
                )
                localStore.saveDraftBackup(updated)
                it.copy(productDraft = updated)
            }
            launchEditorSession(
                target = ImageEditTarget.Primary,
                initialCropState = cropState,
                baseBitmap = bitmap
            )
        }
    }

    fun rotateDraftPrimaryImage(deltaDegrees: Int) {
        val step = ImageRotationHelper.normalizeRotationDegrees(deltaDegrees)
        if (step == 0) return
        val draftSnapshot = _uiState.value.productDraft
        val newDeg = ImageRotationHelper.normalizeRotationDegrees(draftSnapshot.primaryImageRotationDeg + step)

        viewModelScope.launch {
            val base = loadDraftBaseBitmap(draftSnapshot)

            if (base == null) {
                _uiState.update { state ->
                    val updatedCrop = state.productDraft.primaryCropState?.let { crop ->
                        val (fx, fy) = ProductImageCropEngine.transformFocusOnRotate(crop.focusX, crop.focusY, step)
                        crop.copy(rotationDegrees = newDeg, focusX = fx, focusY = fy)
                    }
                    val updated = state.productDraft.copy(
                        primaryImageRotationDeg = newDeg,
                        primaryCropState = updatedCrop
                    )
                    localStore.saveDraftBackup(updated)
                    state.copy(productDraft = updated)
                }
                return@launch
            }

            val rotated = withContext(Dispatchers.Default) {
                ImageRotationHelper.rotateBitmap(base, step)
            }
            val savedFile = withContext(Dispatchers.IO) {
                ImageRotationHelper.saveDurableProductImage(
                    context = getApplication(),
                    source = rotated,
                    fileNamePrefix = "primary_rot"
                )
            }
            val preset = _uiState.value.productDraft.enhancementPreset
            val enhanced = withContext(Dispatchers.Default) {
                ImageEnhancementProcessor.applyPreset(rotated, preset)
            }
            val newLocalUri = savedFile?.let { Uri.fromFile(it).toString() }
            val previousLocalUri = _uiState.value.productDraft.localImageUri
            val preservedSourceUri = _uiState.value.productDraft.primaryCropState?.sourceUri ?: previousLocalUri
            _uiState.update { state ->
                val updatedCrop = (state.productDraft.primaryCropState ?: ImageCropState(
                    sourceUri = preservedSourceUri.orEmpty(),
                    fallbackResId = state.productDraft.fallbackImageResId
                )).let { crop ->
                    val (fx, fy) = ProductImageCropEngine.transformFocusOnRotate(crop.focusX, crop.focusY, step)
                    crop.copy(rotationDegrees = newDeg, focusX = fx, focusY = fy)
                }
                val updated = state.productDraft.copy(
                    localImageUri = newLocalUri ?: state.productDraft.localImageUri,
                    previewBitmap = rotated,
                    enhancedBitmap = enhanced,
                    primaryImageRotationDeg = newDeg,
                    primaryCropState = updatedCrop
                )
                localStore.saveDraftBackup(updated)
                state.copy(productDraft = updated)
            }
            if (newLocalUri != null && previousLocalUri != newLocalUri && previousLocalUri != preservedSourceUri) {
                ChatImageHelper.deleteLocalPendingFile(previousLocalUri)
            }
        }
    }

    fun setDraftImageFromBitmap(bitmap: Bitmap) {
        viewModelScope.launch {
            val savedFile = withContext(Dispatchers.IO) {
                ImageRotationHelper.saveDurableProductImage(
                    context = getApplication(),
                    source = bitmap,
                    fileNamePrefix = "orig_camera"
                )
            }
            if (savedFile == null) {
                emitToast("Could not save the captured photo. Check available device storage.")
                return@launch
            }
            val durableUri = Uri.fromFile(savedFile).toString()
            val cropState = ImageCropState(sourceUri = durableUri)
            val preset = _uiState.value.productDraft.enhancementPreset
            val enhanced = withContext(Dispatchers.Default) {
                ImageEnhancementProcessor.applyPreset(bitmap, preset)
            }
            _uiState.update {
                val updated = it.productDraft.copy(
                    localImageUri = durableUri,
                    previewBitmap = bitmap,
                    enhancedBitmap = enhanced,
                    primaryImageRotationDeg = 0,
                    primaryCropState = cropState
                )
                localStore.saveDraftBackup(updated)
                it.copy(productDraft = updated)
            }
            launchEditorSession(
                target = ImageEditTarget.Primary,
                initialCropState = cropState,
                baseBitmap = bitmap
            )
        }
    }

    fun setDraftSampleDrawable(resId: Int) {
        viewModelScope.launch {
            val bitmap = withContext(Dispatchers.IO) {
                BitmapFactory.decodeResource(getApplication<Application>().resources, resId)
            }
            val preset = _uiState.value.productDraft.enhancementPreset
            val enhanced = if (bitmap != null) {
                withContext(Dispatchers.Default) {
                    ImageEnhancementProcessor.applyPreset(bitmap, preset)
                }
            } else null
            _uiState.update {
                val updated = it.productDraft.copy(
                    localImageUri = null,
                    fallbackImageResId = resId,
                    previewBitmap = bitmap,
                    enhancedBitmap = enhanced,
                    primaryImageRotationDeg = 0,
                    primaryCropState = ImageCropState(fallbackResId = resId)
                )
                localStore.saveDraftBackup(updated)
                it.copy(productDraft = updated)
            }
        }
    }

    fun openPrimaryImageEditor() {
        val draft = _uiState.value.productDraft
        val existingCrop = draft.primaryCropState
        val sourceUri = existingCrop?.sourceUri?.takeIf { it.isNotBlank() } ?: draft.localImageUri.orEmpty()
        val fallbackResId = existingCrop?.fallbackResId ?: draft.fallbackImageResId
        if (sourceUri.isBlank() && fallbackResId == null) {
            emitToast("Select or upload a product photo first.")
            return
        }
        val initialCrop = (existingCrop ?: ImageCropState(
            sourceUri = sourceUri,
            fallbackResId = fallbackResId,
            rotationDegrees = draft.primaryImageRotationDeg
        )).copy(
            sourceUri = sourceUri,
            fallbackResId = fallbackResId
        )

        val currentDestination = _uiState.value.currentDestination
        if (currentDestination is AppDestination.ProductImageEditor) return

        viewModelScope.launch {
            _uiState.update { state ->
                state.copy(
                    imageEditorSession = ImageEditorSession(
                        target = ImageEditTarget.Primary,
                        initialCropState = initialCrop,
                        baseBitmap = null,
                        isLoading = true
                    )
                )
            }
            navigateTo(AppDestination.ProductImageEditor)

            val resolvedSourceAndBitmap = withContext(Dispatchers.IO) {
                resolveEditorSourceAndBitmap(initialCrop)
            }
            if (resolvedSourceAndBitmap == null) {
                _uiState.update { state ->
                    val s = state.imageEditorSession ?: return@update state
                    state.copy(
                        imageEditorSession = s.copy(
                            isLoading = false,
                            errorMessage = "Could not load this image for editing. Your original photo is preserved."
                        )
                    )
                }
                return@launch
            }
            val (localSourceUri, loadedBitmap) = resolvedSourceAndBitmap
            val resolvedCrop = initialCrop.copy(sourceUri = localSourceUri)
            _uiState.update { state ->
                val s = state.imageEditorSession ?: return@update state
                val updatedDraft = if (localSourceUri.isNotBlank() && state.productDraft.primaryCropState?.sourceUri.isNullOrBlank()) {
                    state.productDraft.copy(primaryCropState = resolvedCrop)
                } else {
                    state.productDraft
                }
                state.copy(
                    productDraft = updatedDraft,
                    imageEditorSession = s.copy(
                        initialCropState = resolvedCrop,
                        baseBitmap = loadedBitmap,
                        isLoading = false,
                        errorMessage = null
                    )
                )
            }
        }
    }

    fun openAdditionalImageEditor(rawUri: String) {
        val draft = _uiState.value.productDraft
        if (rawUri !in draft.additionalImageUris) return
        val existingCrop = draft.additionalCropStates[rawUri]
        val initialCrop = (existingCrop ?: ImageCropState(
            sourceUri = rawUri,
            rotationDegrees = draft.additionalImageRotations[rawUri] ?: 0
        )).copy(sourceUri = existingCrop?.sourceUri?.takeIf { it.isNotBlank() } ?: rawUri)

        if (_uiState.value.currentDestination is AppDestination.ProductImageEditor) return

        viewModelScope.launch {
            _uiState.update { state ->
                state.copy(
                    imageEditorSession = ImageEditorSession(
                        target = ImageEditTarget.Additional(rawUri),
                        initialCropState = initialCrop,
                        baseBitmap = null,
                        isLoading = true
                    )
                )
            }
            navigateTo(AppDestination.ProductImageEditor)

            val resolvedSourceAndBitmap = withContext(Dispatchers.IO) {
                resolveEditorSourceAndBitmap(initialCrop)
            }
            if (resolvedSourceAndBitmap == null) {
                _uiState.update { state ->
                    val s = state.imageEditorSession ?: return@update state
                    state.copy(
                        imageEditorSession = s.copy(
                            isLoading = false,
                            errorMessage = "Could not load this image for editing. Your original photo is preserved."
                        )
                    )
                }
                return@launch
            }
            val (localSourceUri, loadedBitmap) = resolvedSourceAndBitmap
            val resolvedCrop = initialCrop.copy(sourceUri = localSourceUri)
            _uiState.update { state ->
                val s = state.imageEditorSession ?: return@update state
                val updatedMap = state.productDraft.additionalCropStates + (rawUri to resolvedCrop)
                state.copy(
                    productDraft = state.productDraft.copy(additionalCropStates = updatedMap),
                    imageEditorSession = s.copy(
                        initialCropState = resolvedCrop,
                        baseBitmap = loadedBitmap,
                        isLoading = false,
                        errorMessage = null
                    )
                )
            }
        }
    }

    private fun launchEditorSession(
        target: ImageEditTarget,
        initialCropState: ImageCropState,
        baseBitmap: Bitmap
    ) {
        _uiState.update { state ->
            state.copy(
                imageEditorSession = ImageEditorSession(
                    target = target,
                    initialCropState = initialCropState,
                    baseBitmap = baseBitmap,
                    isLoading = false,
                    isApplying = false,
                    errorMessage = null
                )
            )
        }
        if (_uiState.value.currentDestination !is AppDestination.ProductImageEditor) {
            navigateTo(AppDestination.ProductImageEditor)
        }
    }

    private fun resolveEditorSourceAndBitmap(cropState: ImageCropState): Pair<String, Bitmap>? {
        val src = cropState.sourceUri
        if (src.isNotBlank() && CloudUrlPolicy.isPermanentCloudUrl(src)) {
            val candidateUrls = buildList {
                val enhancedSegment = "/${SupabaseConfig.ENHANCED_IMAGES_BUCKET}/"
                if (src.contains(enhancedSegment)) {
                    add(src.replace(enhancedSegment, "/${SupabaseConfig.PRODUCT_IMAGES_BUCKET}/"))
                }
                add(src)
            }
            val downloaded = candidateUrls.firstNotNullOfOrNull { url ->
                runCatching {
                    val req = okhttp3.Request.Builder().url(url).get().build()
                    SupabaseConfig.httpClient.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) return@use null
                        val bytes = resp.body?.bytes() ?: return@use null
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    }
                }.getOrNull()
            } ?: return null
            val cachedOriginal = ImageRotationHelper.saveDurableProductImage(
                context = getApplication(),
                source = downloaded,
                fileNamePrefix = "orig_cloud",
                quality = 95
            )
            val resolvedUri = cachedOriginal?.let { Uri.fromFile(it).toString() } ?: src
            return resolvedUri to downloaded
        }
        val bmp = ProductImageCropEngine.loadEditorPreviewBitmap(getApplication(), cropState) ?: return null
        return src to bmp
    }

    fun clearImageEditorError() {
        _uiState.update { state ->
            val session = state.imageEditorSession ?: return@update state
            state.copy(imageEditorSession = session.copy(errorMessage = null))
        }
    }

    private fun popImageEditor(state: KalakrutiUiState): KalakrutiUiState {
        if (state.currentDestination !is AppDestination.ProductImageEditor) {
            return state.copy(imageEditorSession = null)
        }
        val cleanStack = state.backStack.dropLastWhile { it is AppDestination.ProductImageEditor }
        return if (cleanStack.isEmpty()) {
            val root = when (state.profile?.role) {
                UserRole.SELLER -> AppDestination.SellerShell
                UserRole.BUYER -> AppDestination.BuyerShell
                null -> AppDestination.Welcome
            }
            state.copy(
                currentDestination = root,
                backStack = emptyList(),
                imageEditorSession = null
            )
        } else {
            state.copy(
                currentDestination = cleanStack.last(),
                backStack = cleanStack.dropLast(1),
                imageEditorSession = null,
                authError = null
            )
        }
    }

    fun cancelImageEditor() {
        _uiState.update { state -> popImageEditor(state) }
    }

    fun applyImageEditorChanges(editedState: ImageCropState) {
        val session = _uiState.value.imageEditorSession ?: return
        if (session.isApplying) return

        viewModelScope.launch {
            _uiState.update { state ->
                val s = state.imageEditorSession ?: return@update state
                state.copy(imageEditorSession = s.copy(isApplying = true, errorMessage = null))
            }

            val prefix = when (session.target) {
                is ImageEditTarget.Primary -> "primary_crop"
                is ImageEditTarget.Additional -> "extra_crop"
            }
            val cropResult = withContext(Dispatchers.IO) {
                ProductImageCropEngine.renderAndSaveCroppedImage(
                    context = getApplication(),
                    state = editedState,
                    fileNamePrefix = prefix
                )
            }

            when (cropResult) {
                is ProductImageCropEngine.CropExecutionResult.Failure -> {
                    _uiState.update { state ->
                        val s = state.imageEditorSession ?: return@update state
                        state.copy(
                            imageEditorSession = s.copy(
                                isApplying = false,
                                errorMessage = cropResult.message
                            )
                        )
                    }
                    emitToast(cropResult.message)
                }

                is ProductImageCropEngine.CropExecutionResult.Success -> {
                    val appliedUri = Uri.fromFile(cropResult.savedFile).toString()
                    val persistedCropState = editedState.copy(
                        sourceUri = editedState.sourceUri.ifBlank { appliedUri }
                    )

                    when (val target = session.target) {
                        is ImageEditTarget.Primary -> {
                            val preset = _uiState.value.productDraft.enhancementPreset
                            val enhanced = withContext(Dispatchers.Default) {
                                ImageEnhancementProcessor.applyPreset(cropResult.bitmap, preset)
                            }
                            val previousDisplayUri = _uiState.value.productDraft.localImageUri
                                _uiState.update { state ->
                                    val updated = state.productDraft.copy(
                                        localImageUri = appliedUri,
                                        previewBitmap = cropResult.bitmap,
                                        enhancedBitmap = enhanced,
                                        primaryImageRotationDeg = persistedCropState.rotationDegrees,
                                        primaryCropState = persistedCropState
                                    )
                                    localStore.saveDraftBackup(updated)
                                    popImageEditor(state.copy(productDraft = updated))
                                }
                            if (previousDisplayUri != null &&
                                previousDisplayUri != persistedCropState.sourceUri &&
                                previousDisplayUri != appliedUri
                            ) {
                                ChatImageHelper.deleteLocalPendingFile(previousDisplayUri)
                            }
                        }

                        is ImageEditTarget.Additional -> {
                            val oldDisplayUri = target.currentUri
                            _uiState.update { state ->
                                val list = state.productDraft.additionalImageUris
                                val idx = list.indexOf(oldDisplayUri)
                                val updatedList = if (idx >= 0) {
                                    list.toMutableList().apply { set(idx, appliedUri) }
                                } else {
                                    list + appliedUri
                                }
                                val updatedRotations = (state.productDraft.additionalImageRotations - oldDisplayUri) +
                                    (appliedUri to persistedCropState.rotationDegrees)
                                val updatedCropStates = (state.productDraft.additionalCropStates - oldDisplayUri) +
                                    (appliedUri to persistedCropState)
                                val updated = state.productDraft.copy(
                                    additionalImageUris = updatedList,
                                    additionalImageRotations = updatedRotations,
                                    additionalCropStates = updatedCropStates
                                )
                                localStore.saveDraftBackup(updated)
                                popImageEditor(state.copy(productDraft = updated))
                            }
                            if (oldDisplayUri != persistedCropState.sourceUri && oldDisplayUri != appliedUri) {
                                ChatImageHelper.deleteLocalPendingFile(oldDisplayUri)
                            }
                        }
                    }

                    emitToast("Photo adjusted and saved.")
                }
            }
        }
    }

    private suspend fun loadDraftBaseBitmap(draft: ProductDraft): Bitmap? {
        draft.previewBitmap?.let { if (!it.isRecycled) return it }
        return withContext(Dispatchers.IO) {
            val uriStr = draft.localImageUri
            when {
                !uriStr.isNullOrBlank() && CloudUrlPolicy.isPermanentCloudUrl(uriStr) -> {
                    // When editing an already-enhanced cloud listing, prefer its original photo from `product-images`
                    // so re-enhancing or switching back to Original never double-filters an already enhanced image.
                    val candidateUrls = buildList {
                        val enhancedSegment = "/${SupabaseConfig.ENHANCED_IMAGES_BUCKET}/"
                        if (uriStr.contains(enhancedSegment)) {
                            add(uriStr.replace(enhancedSegment, "/${SupabaseConfig.PRODUCT_IMAGES_BUCKET}/"))
                        }
                        add(uriStr)
                    }
                    candidateUrls.firstNotNullOfOrNull { targetUrl ->
                        runCatching {
                            val req = okhttp3.Request.Builder().url(targetUrl).get().build()
                            SupabaseConfig.httpClient.newCall(req).execute().use { resp ->
                                if (!resp.isSuccessful) return@use null
                                val bytes = resp.body?.bytes() ?: return@use null
                                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                            }
                        }.getOrNull()
                    }
                }
                !uriStr.isNullOrBlank() -> ImageRotationHelper.decodeLocalUriOrPath(getApplication(), uriStr)
                draft.fallbackImageResId != null ->
                    BitmapFactory.decodeResource(getApplication<Application>().resources, draft.fallbackImageResId)
                else -> null
            }
        }
    }

    fun applyEnhancementPreset(preset: ImageEnhancementPreset) {
        enhancementJob?.cancel()
        val draftSnapshot = _uiState.value.productDraft
        val needsProcessing = preset != ImageEnhancementPreset.ORIGINAL
        val hasAnyImageSource = draftSnapshot.previewBitmap != null ||
            !draftSnapshot.localImageUri.isNullOrBlank() ||
            draftSnapshot.fallbackImageResId != null

        _uiState.update { state ->
            val updated = state.productDraft.copy(
                enhancementPreset = preset,
                enhancedBitmap = if (!needsProcessing) null else state.productDraft.enhancedBitmap,
                isEnhancingImage = needsProcessing && hasAnyImageSource
            )
            localStore.saveDraftBackup(updated)
            state.copy(productDraft = updated)
        }

        if (!needsProcessing) {
            if (draftSnapshot.previewBitmap == null &&
                draftSnapshot.localImageUri?.contains("/${SupabaseConfig.ENHANCED_IMAGES_BUCKET}/") == true
            ) {
                enhancementJob = viewModelScope.launch {
                    val base = loadDraftBaseBitmap(_uiState.value.productDraft)
                    if (base != null && _uiState.value.productDraft.enhancementPreset == ImageEnhancementPreset.ORIGINAL) {
                        _uiState.update { state ->
                            state.copy(productDraft = state.productDraft.copy(previewBitmap = base))
                        }
                    }
                }
            }
            return
        }
        if (!hasAnyImageSource) return

        enhancementJob = viewModelScope.launch {
            val base = loadDraftBaseBitmap(_uiState.value.productDraft)
            if (base == null) {
                _uiState.update { state ->
                    state.copy(productDraft = state.productDraft.copy(isEnhancingImage = false))
                }
                emitToast("Add or reload a photo first to apply lighting enhancement.")
                return@launch
            }
            val processed = withContext(Dispatchers.Default) {
                runCatching {
                    ImageEnhancementProcessor.applyPreset(base, preset)
                }.onFailure {
                    Log.e(TAG, "Image enhancement failed for preset=${preset.name}", it)
                }.getOrNull()
            }
            _uiState.update { state ->
                // Ignore stale result if the user tapped another preset while processing.
                if (state.productDraft.enhancementPreset != preset) {
                    state
                } else {
                    state.copy(
                        productDraft = state.productDraft.copy(
                            previewBitmap = base,
                            enhancedBitmap = processed ?: state.productDraft.enhancedBitmap,
                            isEnhancingImage = false
                        )
                    )
                }
            }
            if (processed == null) {
                emitToast("Could not enhance this photo. Try another preset or photo.")
            }
        }
    }

    fun updateDraftFields(
        title: String = _uiState.value.productDraft.title,
        category: CraftCategory = _uiState.value.productDraft.category,
        description: String = _uiState.value.productDraft.description,
        tagsText: String? = null,
        tags: List<String> = _uiState.value.productDraft.tags,
        priceText: String = _uiState.value.productDraft.priceText,
        quantityText: String = _uiState.value.productDraft.quantityText,
        materialsNote: String = _uiState.value.productDraft.materialsNote,
        status: ProductStatus = _uiState.value.productDraft.status
    ) {
        val resolvedTags = tagsText?.split(",")
            ?.map { it.trim().lowercase() }
            ?.filter { it.isNotBlank() }
            ?.distinct()
            ?: tags
        _uiState.update {
            val updatedDraft = it.productDraft.copy(
                title = title,
                category = category,
                description = description,
                tags = resolvedTags,
                priceText = priceText,
                quantityText = quantityText,
                materialsNote = materialsNote,
                status = status
            )
            localStore.saveDraftBackup(updatedDraft)
            it.copy(productDraft = updatedDraft)
        }
    }

    fun setAiStep(step: Int) {
        _uiState.update { it.copy(aiStep = step.coerceIn(1, 3)) }
    }

    fun generateListingWithAi(artisanNotes: String) {
        val draft = _uiState.value.productDraft
        val image = draft.enhancedBitmap ?: draft.previewBitmap
        if (image == null && artisanNotes.isBlank()) {
            _uiState.update {
                it.copy(
                    aiCatalogState = AiCatalogUiState.Error(
                        "Please upload a product photograph or add a short note about your craft first."
                    )
                )
            }
            return
        }

        if (aiListingJob?.isActive == true) {
            return
        }
        aiListingJob = viewModelScope.launch {
            _uiState.update {
                it.copy(aiCatalogState = AiCatalogUiState.Loading, aiStep = 2)
            }
            try {
                val generated = aiService.generateProductListing(
                    bitmap = image,
                    artisanNotes = artisanNotes,
                    preferredCategory = null,
                    outputLanguage = _uiState.value.appLanguage
                )
                val suggestedPriceText = generated.suggestedPriceInr
                    ?.takeIf { it > 0.0 }
                    ?.let { kotlin.math.round(it).toLong().toString() }
                _uiState.update {
                    it.copy(
                        aiCatalogState = AiCatalogUiState.Success(generated),
                        productDraft = it.productDraft.copy(
                            title = generated.productName,
                            category = generated.category,
                            description = generated.description,
                            tags = generated.searchTags,
                            priceText = suggestedPriceText ?: it.productDraft.priceText,
                            aiSuggestedPriceInr = generated.suggestedPriceInr,
                            aiPriceRangeMinInr = generated.priceRangeMinInr,
                            aiPriceRangeMaxInr = generated.priceRangeMaxInr,
                            aiPricingExplanation = generated.pricingExplanation,
                            createdWithAi = true
                        )
                    )
                }
                emitToast(
                    if (suggestedPriceText != null) {
                        "AI details & suggested price ready. Confirm your price and enter available quantity."
                    } else {
                        "AI listing generated. Please review and set your own price & quantity."
                    }
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI listing generation timed out", e)
                _uiState.update {
                    it.copy(
                        aiCatalogState = AiCatalogUiState.Error(
                            "AI request timed out. Please check your connection and try again."
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI listing generation failed", e)
                val userMsg = when {
                    e is com.google.firebase.ai.type.QuotaExceededException || e.message?.contains("quota", ignoreCase = true) == true ->
                        "AI request limit reached. Please wait a moment and tap Retry Analysis."
                    e.message?.contains("app check", ignoreCase = true) == true ->
                        "Security verification is pending. Please verify your connection and tap Retry Analysis."
                    e is com.google.firebase.ai.type.UnknownException || e.message?.contains("unexpected", ignoreCase = true) == true ->
                        "AI cataloguing service is temporarily busy. Tap Retry Analysis or enter details manually."
                    else ->
                        e.localizedMessage ?: "Failed to generate listing details. Please retry or enter details manually."
                }
                _uiState.update {
                    it.copy(aiCatalogState = AiCatalogUiState.Error(userMsg))
                }
            }
        }
    }

    fun proceedToPreview(): Boolean {
        val draft = _uiState.value.productDraft
        val price = draft.priceText.toDoubleOrNull()
        val qty = draft.quantityText.toIntOrNull()
        when {
            draft.title.isBlank() -> {
                emitToast("Please enter a product name.")
                return false
            }
            draft.description.isBlank() -> {
                emitToast("Please add a short product description.")
                return false
            }
            price == null || price <= 0.0 -> {
                emitToast("Please enter a valid selling price (₹).")
                return false
            }
            qty == null || qty < 0 -> {
                emitToast("Please enter a valid available quantity.")
                return false
            }
        }
        navigateTo(AppDestination.ProductPreview)
        return true
    }

    fun publishDraft(asDraft: Boolean = false) {
        val draft = _uiState.value.productDraft
        val price = draft.priceText.toDoubleOrNull()
        val qty = draft.quantityText.toIntOrNull()
        if (draft.title.isBlank() || price == null || price <= 0 || qty == null || qty < 0) {
            emitToast("Complete all required product fields before publishing.")
            return
        }
        val seller = _uiState.value.profile ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isPublishing = true) }
            val id = draft.editingProductId ?: UUID.randomUUID().toString()
            val finalStatus = when {
                asDraft -> ProductStatus.DRAFT
                qty == 0 -> ProductStatus.OUT_OF_STOCK
                else -> ProductStatus.PUBLISHED
            }
            var finalImageUri: String? = draft.localImageUri
            var uploadedEnhancedUrl: String? = null
            var savedLocallyDueToSetup = false
            val baseBitmap = draft.previewBitmap ?: draft.enhancedBitmap
            val enhancedBitmap = if (draft.enhancementPreset != ImageEnhancementPreset.ORIGINAL) {
                if (draft.previewBitmap != null) {
                    withContext(Dispatchers.Default) {
                        ImageEnhancementProcessor.applyPreset(
                            source = draft.previewBitmap,
                            preset = draft.enhancementPreset,
                            maxDimension = ImageEnhancementProcessor.FULL_RES_DIMENSION
                        )
                    }
                } else {
                    draft.enhancedBitmap
                }
            } else null

            if (dataLayer.isRemoteBackendActive && baseBitmap != null) {
                val token = activeFirebaseIdToken ?: authRepository.getIdToken(forceRefresh = true)
                if (!token.isNullOrBlank()) {
                    activeFirebaseIdToken = token
                    // Upload baked upright/rotated base photo and enhanced photo concurrently.
                    val (uploadRes, enhRes) = coroutineScope {
                        val primaryDeferred = async(Dispatchers.IO) {
                            dataLayer.storage.uploadProductImage(token, seller.id, id, baseBitmap)
                        }
                        val enhancedDeferred = enhancedBitmap?.let { enhBmp ->
                            async(Dispatchers.IO) {
                                dataLayer.storage.uploadEnhancedImage(token, seller.id, id, enhBmp)
                            }
                        }
                        primaryDeferred.await() to enhancedDeferred?.await()
                    }

                    when (uploadRes) {
                        is DataResult.Error -> {
                            if (isSupabaseSetupPendingError(uploadRes.error)) {
                                savedLocallyDueToSetup = true
                                markSupabaseSetupPending(uploadRes.error.userMessage, uploadRes.error, notify = false)
                            } else {
                                _uiState.update { it.copy(isPublishing = false) }
                                emitToast(uploadRes.error.userMessage)
                                return@launch
                            }
                        }
                        is DataResult.Success -> {
                            if (uploadRes.data.isNotBlank()) {
                                finalImageUri = ImageRotationHelper.withCacheBustQuery(uploadRes.data)
                            }
                        }
                    }

                    if (!savedLocallyDueToSetup && enhRes != null) {
                        when (enhRes) {
                            is DataResult.Success -> {
                                if (enhRes.data.isNotBlank()) {
                                    uploadedEnhancedUrl = ImageRotationHelper.withCacheBustQuery(enhRes.data)
                                    finalImageUri = uploadedEnhancedUrl
                                }
                            }
                            is DataResult.Error -> {
                                Log.e(TAG, "Enhanced image upload failed: ${enhRes.error.userMessage}")
                                emitToast("Enhanced photo couldn't upload — saved original photo instead.")
                            }
                        }
                    }
                }
            }

            val resolvedGalleryUris = if (dataLayer.isRemoteBackendActive && !savedLocallyDueToSetup && draft.additionalImageUris.isNotEmpty()) {
                val galleryToken = activeFirebaseIdToken ?: authRepository.getIdToken(forceRefresh = true)
                if (!galleryToken.isNullOrBlank()) {
                    draft.additionalImageUris.mapIndexed { idx, rawUri ->
                        if (CloudUrlPolicy.isPermanentCloudUrl(rawUri)) {
                            rawUri
                        } else {
                            val bmp = withContext(Dispatchers.IO) {
                                runCatching {
                                    ImageRotationHelper.decodeAutoOrientedBitmap(getApplication(), Uri.parse(rawUri))
                                }.getOrNull()
                            }
                            if (bmp == null) {
                                rawUri
                            } else {
                                val rot = draft.additionalImageRotations[rawUri] ?: 0
                                val uprightBmp = if (rot != 0) ImageRotationHelper.rotateBitmap(bmp, rot) else bmp
                                val key = "${idx}_${rawUri.hashCode().toUInt()}"
                                when (val gRes = dataLayer.storage.uploadProductGalleryImage(galleryToken, seller.id, id, key, uprightBmp)) {
                                    is DataResult.Success -> gRes.data.takeIf { it.isNotBlank() }
                                        ?.let { ImageRotationHelper.withCacheBustQuery(it) } ?: rawUri
                                    is DataResult.Error -> {
                                        Log.w(TAG, "Gallery image $idx upload failed: ${gRes.error.userMessage}")
                                        rawUri
                                    }
                                }
                            }
                        }
                    }
                } else {
                    draft.additionalImageUris
                }
            } else {
                draft.additionalImageUris
            }

            val product = Product(
                id = id,
                sellerId = seller.id,
                sellerName = seller.fullName,
                sellerLocation = seller.studioOrCity,
                title = draft.title.trim(),
                category = draft.category,
                description = draft.description.trim(),
                priceInr = price,
                availableQuantity = qty,
                tags = draft.tags,
                status = finalStatus,
                imageResId = if (finalImageUri == null) draft.fallbackImageResId else null,
                localImageUri = finalImageUri,
                enhancedImageUrl = uploadedEnhancedUrl,
                createdAtLabel = "Just now",
                isFeatured = draft.editingProductId == null && finalStatus == ProductStatus.PUBLISHED,
                isRecommended = finalStatus == ProductStatus.PUBLISHED,
                createdWithAi = draft.createdWithAi,
                enhancementApplied = draft.enhancementPreset,
                materialsNote = draft.materialsNote.trim(),
                additionalImageUris = resolvedGalleryUris
            )

            lastPublishAsDraft = asDraft
            val persisted: Product = if (savedLocallyDueToSetup) {
                product
            } else {
                when (val saveRes = dataLayer.products.upsertProduct(product)) {
                    is DataResult.Success -> saveRes.data
                    is DataResult.Error -> {
                        if (isSupabaseSetupPendingError(saveRes.error)) {
                            savedLocallyDueToSetup = true
                            markSupabaseSetupPending(saveRes.error.userMessage, saveRes.error, notify = false)
                            product
                        } else {
                            localStore.saveDraftBackup(draft)
                            _uiState.update {
                                it.copy(
                                    isPublishing = false,
                                    pendingDraftBackupTitle = draft.title,
                                    retryBanner = RetryBannerState(
                                        id = "publish_retry",
                                        message = "Upload failed — draft backed up locally. ${saveRes.error.userMessage}",
                                        actionLabel = "Retry",
                                        errorCodeLabel = saveRes.error.formatCodeLabel().takeIf { c -> c.isNotBlank() }
                                    )
                                )
                            }
                            emitToast(saveRes.error.userMessage)
                            return@launch
                        }
                    }
                }
            }

            var displayProduct = persisted
            if (savedLocallyDueToSetup && dataLayer.isRemoteBackendActive) {
                // Bake rotated primary/enhanced bitmaps to durable files and queue for Retry sync.
                val durablePrimaryPath = withContext(Dispatchers.IO) {
                    if (baseBitmap != null) {
                        ImageRotationHelper.saveDurableProductImage(
                            context = getApplication(),
                            source = baseBitmap,
                            fileNamePrefix = "queue_prod_${id.take(8)}"
                        )?.absolutePath
                    } else null
                }
                val durableEnhancedPath = withContext(Dispatchers.IO) {
                    if (enhancedBitmap != null) {
                        ImageRotationHelper.saveDurableProductImage(
                            context = getApplication(),
                            source = enhancedBitmap,
                            fileNamePrefix = "queue_enh_${id.take(8)}"
                        )?.absolutePath
                    } else null
                }
                val preferredLocalPath = durableEnhancedPath ?: durablePrimaryPath
                displayProduct = if (preferredLocalPath != null && !CloudUrlPolicy.isPermanentCloudUrl(persisted.localImageUri)) {
                    persisted.copy(
                        localImageUri = Uri.fromFile(java.io.File(preferredLocalPath)).toString(),
                        enhancedImageUrl = durableEnhancedPath?.let { Uri.fromFile(java.io.File(it)).toString() }
                            ?: persisted.enhancedImageUrl
                    )
                } else persisted
                enqueueSyncOperation(
                    PendingSyncOperation.UpsertProduct(
                        id = "product_$id",
                        productId = id,
                        product = displayProduct,
                        localPrimaryImagePath = durablePrimaryPath,
                        localEnhancedImagePath = durableEnhancedPath,
                        primaryRotationDeg = draft.primaryImageRotationDeg,
                        uploadedPrimaryImageUrl = CloudUrlPolicy.sanitizeForCloud(finalImageUri),
                        uploadedEnhancedImageUrl = CloudUrlPolicy.sanitizeForCloud(uploadedEnhancedUrl)
                    )
                )
            }

            if (resolvedGalleryUris.isNotEmpty()) {
                galleryByProductId[displayProduct.id] = resolvedGalleryUris
            } else {
                galleryByProductId.remove(displayProduct.id)
            }
            localStore.saveProductGallery(galleryByProductId)
            localStore.clearDraftBackup()

            val enriched = enrichProduct(displayProduct)
            val queueEmpty = synchronized(pendingSyncQueue) { pendingSyncQueue.isEmpty() }
            _uiState.update {
                it.copy(
                    isPublishing = false,
                    pendingDraftBackupTitle = null,
                    retryBanner = when {
                        savedLocallyDueToSetup -> buildSyncBanner(isRetrying = false)
                        it.retryBanner?.id == "publish_retry" || queueEmpty -> null
                        else -> it.retryBanner
                    }
                )
            }
            _products.update { list ->
                if (list.any { it.id == enriched.id }) {
                    list.map { if (it.id == enriched.id) enriched else it }
                } else {
                    listOf(enriched) + list
                }
            }
            appendActivity(
                if (finalStatus == ProductStatus.PUBLISHED) "Listed \"${persisted.title}\"" else "Saved draft \"${persisted.title}\"",
                "${persisted.category.displayName} • Qty ${persisted.availableQuantity}"
            )
            navigateTo(AppDestination.PublishSuccess(persisted.id, persisted.title))
            emitToast(
                when {
                    savedLocallyDueToSetup ->
                        "Saved on device. Will sync online automatically once connected."
                    dataLayer.isRemoteBackendActive -> "Product published!"
                    else -> "Product published in preview mode!"
                }
            )
        }
    }

    fun deleteProduct(productId: String) {
        val seller = _uiState.value.profile ?: return
        viewModelScope.launch {
            val proceedLocalDelete = when (val res = dataLayer.products.deleteProduct(productId)) {
                is DataResult.Success -> {
                    val token = activeFirebaseIdToken
                    if (dataLayer.isRemoteBackendActive && !token.isNullOrBlank()) {
                        dataLayer.storage.deleteProductImage(token, seller.id, productId)
                        dataLayer.storage.deleteEnhancedImage(token, seller.id, productId)
                    }
                    true
                }
                is DataResult.Error -> {
                    if (isSupabaseSetupPendingError(res.error)) {
                        markSupabaseSetupPending(res.error.userMessage)
                        true
                    } else {
                        emitToast(res.error.userMessage)
                        false
                    }
                }
            }
            if (proceedLocalDelete) {
                _products.update { list -> list.filterNot { it.id == productId } }
                _savedProductIds.update { it - productId }
                appendActivity("Removed craft listing", "Deleted from studio inventory")
                emitToast("Product removed from inventory.")
            }
        }
    }
    // endregion

    // Internal in-app messaging & legacy enquiries removed in Phase 2 in favor of WhatsApp order handoff.

    // region Kalakruti AI Personal Artist Assistant (Seller / Artist Only)
    private fun clearInMemoryAiState() {
        aiGenerationJob?.cancel()
        aiGenerationJob = null
        lastAiPromptText = ""
        lastAiPromptImageUri = null
        _aiConversation.value = null
        _aiMessages.value = emptyList()
        _uiState.update { state ->
            val sanitizedDest = if (state.currentDestination is AppDestination.KalakrutiAiChat) {
                when (state.profile?.role) {
                    UserRole.SELLER -> AppDestination.SellerShell
                    UserRole.BUYER -> AppDestination.BuyerShell
                    null -> state.currentDestination
                }
            } else {
                state.currentDestination
            }
            state.copy(
                currentDestination = sanitizedDest,
                backStack = state.backStack.filterNot { it is AppDestination.KalakrutiAiChat },
                isAiConversationLoading = false,
                isAiAssistantGenerating = false,
                aiAssistantStreamingText = "",
                aiAssistantError = null
            )
        }
    }

    private suspend fun syncKalakrutiAiForProfile(profile: UserProfile?) {
        if (profile == null || profile.role != UserRole.SELLER) {
            clearInMemoryAiState()
            return
        }
        loadKalakrutiAiHistory(profile)
    }

    private suspend fun loadKalakrutiAiHistory(profile: UserProfile) {
        if (profile.role != UserRole.SELLER) {
            clearInMemoryAiState()
            return
        }
        val cachedConv = localStore.loadAiConversation(profile.id)
        val cachedMsgs = localStore.loadAiMessages(profile.id)
        if (_aiConversation.value?.userId != profile.id) {
            _aiConversation.value = cachedConv ?: AiConversation(
                id = "local_ai_${profile.id}",
                userId = profile.id,
                title = "Kalakriti AI",
                lastMessage = cachedMsgs.lastOrNull()?.content.orEmpty(),
                lastTimestamp = cachedMsgs.lastOrNull()?.timestamp ?: "Ready"
            )
            _aiMessages.value = cachedMsgs
        }
        _uiState.update { it.copy(isAiConversationLoading = true) }

        when (val convRes = dataLayer.aiAssistant.getOrCreateConversation(profile.id)) {
            is DataResult.Success -> {
                val remoteConv = convRes.data
                when (val msgRes = dataLayer.aiAssistant.getMessages(remoteConv.id)) {
                    is DataResult.Success -> {
                        val merged = mergeAiMessages(
                            local = _aiMessages.value,
                            remote = msgRes.data,
                            conversationId = remoteConv.id
                        )
                        val resolvedLastMsg = remoteConv.lastMessage.ifBlank {
                            merged.lastOrNull()?.content?.take(160).orEmpty()
                        }
                        val finalConv = remoteConv.copy(lastMessage = resolvedLastMsg)
                        _aiConversation.value = finalConv
                        _aiMessages.value = merged
                        localStore.saveAiConversation(profile.id, finalConv)
                        localStore.saveAiMessages(profile.id, merged)
                    }
                    is DataResult.Error -> {
                        Log.w(TAG, "AI messages fetch failed [${msgRes.error.formatCodeLabel()}]: ${msgRes.error.userMessage}")
                        _aiConversation.value = remoteConv.copy(
                            lastMessage = remoteConv.lastMessage.ifBlank { cachedConv?.lastMessage.orEmpty() }
                        )
                        localStore.saveAiConversation(profile.id, _aiConversation.value!!)
                    }
                }
            }
            is DataResult.Error -> {
                Log.w(TAG, "AI conversation load skipped [${convRes.error.formatCodeLabel()}]: ${convRes.error.userMessage}")
                if (convRes.error is DataError.Forbidden) {
                    clearInMemoryAiState()
                    return
                }
            }
        }
        _uiState.update { it.copy(isAiConversationLoading = false) }
    }

    private fun mergeAiMessages(
        local: List<AiChatMessage>,
        remote: List<AiChatMessage>,
        conversationId: String
    ): List<AiChatMessage> {
        if (remote.isEmpty()) {
            return local.map { it.copy(conversationId = conversationId) }
        }
        val remoteIds = remote.mapTo(mutableSetOf()) { it.id }
        val localExtras = local
            .filter { it.id !in remoteIds && (it.sendFailed || it.isPending) }
            .map { it.copy(conversationId = conversationId) }
        return (remote + localExtras).distinctBy { it.id }
    }

    fun openKalakrutiAiChat() {
        val profile = _uiState.value.profile ?: return
        if (profile.role != UserRole.SELLER) return
        navigateTo(AppDestination.KalakrutiAiChat)
        val alreadyLoadedForUser = _aiConversation.value?.userId == profile.id &&
            _aiConversation.value?.id?.startsWith("local_ai_") == false
        if (!alreadyLoadedForUser && !_uiState.value.isAiConversationLoading) {
            viewModelScope.launch(Dispatchers.IO) {
                loadKalakrutiAiHistory(profile)
            }
        }
    }

    fun sendKalakrutiAiMessage(
        text: String,
        imageUri: String? = null,
        imageMimeType: String? = null
    ) {
        val profile = _uiState.value.profile ?: return
        if (profile.role != UserRole.SELLER) return
        if (_uiState.value.isAiAssistantGenerating) return

        val cleanText = text.trim()
        val cleanImageUri = imageUri?.takeIf { it.isNotBlank() }
        if (cleanText.isBlank() && cleanImageUri == null) {
            emitToast("Write a question or attach a craft photo for Kalakriti AI.")
            return
        }

        lastAiPromptText = cleanText
        lastAiPromptImageUri = cleanImageUri

        aiGenerationJob?.cancel()
        aiGenerationJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isAiAssistantGenerating = true,
                    aiAssistantStreamingText = "",
                    aiAssistantError = null
                )
            }

            // Enforce backend role-based access check before proceeding with AI conversation persistence or inference.
            val conv = when (val convRes = dataLayer.aiAssistant.getOrCreateConversation(profile.id)) {
                is DataResult.Success -> convRes.data
                is DataResult.Error -> {
                    if (convRes.error is DataError.Forbidden || convRes.error is DataError.Unauthorized) {
                        _uiState.update {
                            it.copy(
                                isAiAssistantGenerating = false,
                                aiAssistantStreamingText = "",
                                aiAssistantError = convRes.error.userMessage
                            )
                        }
                        emitToast(convRes.error.userMessage)
                        return@launch
                    }
                    _aiConversation.value ?: AiConversation(
                        id = "local_ai_${profile.id}",
                        userId = profile.id,
                        title = "Kalakriti AI"
                    )
                }
            }
            _aiConversation.value = conv
            localStore.saveAiConversation(profile.id, conv)

            val userMsgId = UUID.randomUUID().toString()
            var persistedImageUri = cleanImageUri
            if (cleanImageUri != null && CloudUrlPolicy.sanitizeForCloud(cleanImageUri) == null && dataLayer.isRemoteBackendActive) {
                val token = activeFirebaseIdToken ?: authRepository.getIdToken(forceRefresh = false)
                val bytes = withContext(Dispatchers.IO) {
                    ChatImageHelper.readBytes(getApplication(), cleanImageUri)
                }
                if (!token.isNullOrBlank() && bytes != null && bytes.isNotEmpty()) {
                    when (
                        val upRes = dataLayer.storage.uploadChatImage(
                            accessToken = token,
                            userId = profile.id,
                            messageId = "ai_$userMsgId",
                            bytes = bytes,
                            mimeType = imageMimeType ?: "image/jpeg"
                        )
                    ) {
                        is DataResult.Success -> {
                            CloudUrlPolicy.sanitizeForCloud(upRes.data)?.let { persistedImageUri = it }
                        }
                        is DataResult.Error -> {
                            Log.w(TAG, "AI attachment upload skipped [${upRes.error.formatCodeLabel()}]: ${upRes.error.userMessage}")
                        }
                    }
                }
            }

            val userMsg = AiChatMessage(
                id = userMsgId,
                conversationId = conv.id,
                userId = profile.id,
                role = AiMessageRole.USER,
                content = cleanText,
                timestamp = "Just now",
                imageUri = cleanImageUri,
                imageMimeType = imageMimeType
            )
            val historyBeforeCurrent = _aiMessages.value
            val updatedWithUser = historyBeforeCurrent + userMsg
            _aiMessages.value = updatedWithUser
            localStore.saveAiMessages(profile.id, updatedWithUser)

            val previewSnippet = cleanText.ifBlank { "Shared a craft photo" }.take(160)
            _aiConversation.value = conv.copy(lastMessage = previewSnippet, lastTimestamp = "Just now")
            localStore.saveAiConversation(profile.id, _aiConversation.value!!)

            // Persist user turn to Supabase / backend; abort AI call if backend rejects access.
            val remoteUserMsg = userMsg.copy(imageUri = persistedImageUri)
            when (val saveRes = dataLayer.aiAssistant.saveMessage(remoteUserMsg)) {
                is DataResult.Error -> {
                    if (saveRes.error is DataError.Forbidden || saveRes.error is DataError.Unauthorized) {
                        _aiMessages.value = historyBeforeCurrent
                        localStore.saveAiMessages(profile.id, historyBeforeCurrent)
                        _uiState.update {
                            it.copy(
                                isAiAssistantGenerating = false,
                                aiAssistantStreamingText = "",
                                aiAssistantError = saveRes.error.userMessage
                            )
                        }
                        emitToast(saveRes.error.userMessage)
                        return@launch
                    }
                    Log.w(TAG, "AI user message remote save deferred [${saveRes.error.formatCodeLabel()}]: ${saveRes.error.userMessage}")
                }
                is DataResult.Success -> {
                    dataLayer.aiAssistant.updateConversationPreview(conv.id, previewSnippet)
                }
            }

            generateAssistantReplyForPrompt(
                profile = profile,
                conv = conv,
                historyBeforeCurrent = historyBeforeCurrent,
                promptText = cleanText,
                imageUri = cleanImageUri
            )
        }
    }

    fun retryLastKalakrutiAiPrompt() {
        val profile = _uiState.value.profile ?: return
        if (profile.role != UserRole.SELLER) return
        if (_uiState.value.isAiAssistantGenerating) return
        val conv = _aiConversation.value ?: return
        if (lastAiPromptText.isBlank() && lastAiPromptImageUri == null) return

        val allMsgs = _aiMessages.value
        val historyBeforeLast = if (allMsgs.lastOrNull()?.role == AiMessageRole.USER) {
            allMsgs.dropLast(1)
        } else {
            allMsgs
        }

        aiGenerationJob?.cancel()
        aiGenerationJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isAiAssistantGenerating = true,
                    aiAssistantStreamingText = "",
                    aiAssistantError = null
                )
            }
            generateAssistantReplyForPrompt(
                profile = profile,
                conv = conv,
                historyBeforeCurrent = historyBeforeLast,
                promptText = lastAiPromptText,
                imageUri = lastAiPromptImageUri
            )
        }
    }

    private suspend fun generateAssistantReplyForPrompt(
        profile: UserProfile,
        conv: AiConversation,
        historyBeforeCurrent: List<AiChatMessage>,
        promptText: String,
        imageUri: String?
    ) {
        var attachedBitmap: Bitmap? = null
        try {
            if (!imageUri.isNullOrBlank()) {
                attachedBitmap = withContext(Dispatchers.IO) {
                    ImageRotationHelper.decodeLocalUriOrPath(getApplication(), imageUri)
                }
            }
            val replyText = aiService.streamAssistantReply(
                historyMessages = historyBeforeCurrent,
                userPrompt = promptText,
                attachedBitmap = attachedBitmap,
                artistProfile = profile,
                outputLanguage = _uiState.value.appLanguage,
                onPartialText = { partial ->
                    _uiState.update { it.copy(aiAssistantStreamingText = partial) }
                }
            )
            val assistantMsg = AiChatMessage(
                id = UUID.randomUUID().toString(),
                conversationId = conv.id,
                userId = profile.id,
                role = AiMessageRole.ASSISTANT,
                content = replyText.trim(),
                timestamp = "Just now"
            )
            val updatedList = (_aiMessages.value + assistantMsg).distinctBy { it.id }
            val updatedConv = (_aiConversation.value ?: conv).copy(
                lastMessage = assistantMsg.content.take(160),
                lastTimestamp = "Just now"
            )
            _aiMessages.value = updatedList
            _aiConversation.value = updatedConv
            localStore.saveAiMessages(profile.id, updatedList)
            localStore.saveAiConversation(profile.id, updatedConv)
            _uiState.update {
                it.copy(
                    isAiAssistantGenerating = false,
                    aiAssistantStreamingText = "",
                    aiAssistantError = null
                )
            }

            when (val saveReplyRes = dataLayer.aiAssistant.saveMessage(assistantMsg)) {
                is DataResult.Success -> {
                    dataLayer.aiAssistant.updateConversationPreview(conv.id, assistantMsg.content.take(160))
                }
                is DataResult.Error -> {
                    Log.w(TAG, "AI reply remote save deferred [${saveReplyRes.error.formatCodeLabel()}]: ${saveReplyRes.error.userMessage}")
                }
            }
        } catch (ce: CancellationException) {
            _uiState.update {
                it.copy(isAiAssistantGenerating = false, aiAssistantStreamingText = "")
            }
            throw ce
        } catch (e: Exception) {
            Log.e(TAG, "Kalakriti AI reply failed", e)
            val friendlyMsg = when {
                e is TimeoutCancellationException -> "Kalakriti AI took too long to respond. Please tap Retry."
                e.message?.contains("app check", ignoreCase = true) == true ||
                    e.message?.contains("placeholder", ignoreCase = true) == true ->
                    "AI service verification is still initializing. Please try again in a moment."
                e.message?.contains("network", ignoreCase = true) == true ||
                    e.message?.contains("timeout", ignoreCase = true) == true ->
                    "Connection issue while reaching Kalakriti AI. Check your internet and retry."
                else -> e.message?.takeIf { it.isNotBlank() }
                    ?: "Kalakriti AI could not respond right now. Please try again."
            }
            _uiState.update {
                it.copy(
                    isAiAssistantGenerating = false,
                    aiAssistantStreamingText = "",
                    aiAssistantError = friendlyMsg
                )
            }
        } finally {
            if (attachedBitmap != null && !attachedBitmap.isRecycled) {
                attachedBitmap.recycle()
            }
        }
    }

    fun clearKalakrutiAiConversation() {
        val profile = _uiState.value.profile ?: return
        if (profile.role != UserRole.SELLER) return
        aiGenerationJob?.cancel()
        aiGenerationJob = null
        lastAiPromptText = ""
        lastAiPromptImageUri = null
        val convId = _aiConversation.value?.id
        _aiMessages.value = emptyList()
        _aiConversation.value = (_aiConversation.value ?: AiConversation(
            id = "local_ai_${profile.id}",
            userId = profile.id
        )).copy(lastMessage = "", lastTimestamp = "Ready")
        localStore.clearAiChat(profile.id, removeConversationEntry = false)
        _uiState.update {
            it.copy(
                isAiAssistantGenerating = false,
                aiAssistantStreamingText = "",
                aiAssistantError = null
            )
        }
        viewModelScope.launch {
            if (!convId.isNullOrBlank() && !convId.startsWith("local_ai_")) {
                when (val res = dataLayer.aiAssistant.clearConversation(convId, profile.id)) {
                    is DataResult.Error -> {
                        Log.w(TAG, "Remote AI conversation clear deferred: ${res.error.userMessage}")
                    }
                    is DataResult.Success -> Unit
                }
            }
            emitToast("Kalakriti AI conversation cleared.")
        }
    }

    suspend fun transcribeVoiceAudioForMessage(
        audioBytes: ByteArray,
        mimeType: String
    ): Result<String> = try {
        val transcript = aiService.transcribeVoiceAudio(
            audioBytes = audioBytes,
            mimeType = mimeType,
            outputLanguage = _uiState.value.appLanguage
        )
        Result.success(transcript)
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        Log.w(TAG, "Voice audio fallback transcription failed", e)
        Result.failure(e)
    }
    // endregion

    // region Order Requests, Tracking & Verified Reviews
    private fun cacheProfileAvatar(userId: String?, avatarUrl: String?) {
        val cleanId = userId?.trim().orEmpty()
        val cleanUrl = avatarUrl?.trim().orEmpty()
        if (cleanId.isBlank() || cleanUrl.isBlank()) return
        cachedProfileAvatars[cleanId] = cleanUrl
        viewModelScope.launch(Dispatchers.IO) {
            localStore.saveProfileAvatar(cleanId, cleanUrl)
        }
    }

    private fun resolveAvatarUrl(userId: String?, existingUrl: String? = null): String? {
        val state = _uiState.value
        val activeProfile = state.profile
        if (!userId.isNullOrBlank() && activeProfile?.id == userId) {
            val ownAvatar = state.pendingAvatarUri?.takeIf { it.isNotBlank() }
                ?: activeProfile.avatarUrl?.takeIf { it.isNotBlank() }
            if (!ownAvatar.isNullOrBlank()) return ownAvatar
        }
        if (!userId.isNullOrBlank()) {
            val cached = cachedProfileAvatars[userId]?.takeIf { it.isNotBlank() }
            if (cached != null) return cached
        }
        val guessedUnverifiedUrl = userId?.let { SupabaseConfig.publicAvatarUrl(it) }
        val cleanExisting = existingUrl?.trim()?.takeIf { it.isNotBlank() }
        if (cleanExisting != null && cleanExisting != guessedUnverifiedUrl) {
            return cleanExisting
        }
        return null
    }

    private suspend fun fetchMissingProfileAvatars(userIds: Collection<String>) {
        if (!dataLayer.isRemoteBackendActive || dataLayer.hasKnownJwtKeyMismatch) return
        val ids = userIds
            .map { it.trim() }
            .filter { it.isNotBlank() && !it.startsWith("seller_demo_") && !it.startsWith("buyer_demo_") }
            .distinct()
        if (ids.isEmpty()) return
        when (val res = dataLayer.profiles.getProfilesByIds(ids)) {
            is DataResult.Success -> {
                var changed = false
                res.data.forEach { prof ->
                    val url = prof.avatarUrl?.trim()
                    if (!url.isNullOrBlank() && cachedProfileAvatars[prof.id] != url) {
                        cacheProfileAvatar(prof.id, url)
                        changed = true
                    }
                }
                if (changed) {
                    refreshAvatarEnrichment()
                }
            }
            is DataResult.Error -> {
                Log.w(TAG, "Profile avatar lookup skipped: ${res.error.userMessage}")
            }
        }
    }

    private fun enrichConversation(conv: Conversation): Conversation {
        return conv.copy(
            buyerAvatarUrl = resolveAvatarUrl(conv.buyerId, conv.buyerAvatarUrl),
            sellerAvatarUrl = resolveAvatarUrl(conv.sellerId, conv.sellerAvatarUrl)
        )
    }

    private fun enrichOrder(order: OrderRequest): OrderRequest {
        val matchedProduct = _products.value.firstOrNull { it.id == order.productId }
        val currentProfile = _uiState.value.profile
        val resolvedBuyerPhone = when {
            order.buyerPhone.isNotBlank() -> order.buyerPhone
            currentProfile != null && currentProfile.id == order.buyerId -> currentProfile.phoneNumber
            else -> findPhoneInText(order.shippingAddress) ?: findPhoneInText(order.buyerNote).orEmpty()
        }
        val resolvedSellerPhone = when {
            order.sellerPhone.isNotBlank() -> order.sellerPhone
            currentProfile != null && currentProfile.id == order.sellerId -> currentProfile.phoneNumber
            else -> ""
        }
        return order.copy(
            productImageResId = order.productImageResId ?: matchedProduct?.imageResId,
            productImageUri = order.productImageUri ?: matchedProduct?.localImageUri,
            buyerAvatarUrl = resolveAvatarUrl(order.buyerId, order.buyerAvatarUrl),
            sellerAvatarUrl = resolveAvatarUrl(order.sellerId, order.sellerAvatarUrl),
            buyerPhone = resolvedBuyerPhone,
            sellerPhone = resolvedSellerPhone
        )
    }

    private fun findPhoneInText(text: String): String? {
        val match = Regex("""(?:(?:\+|0{0,2})91[\s-]?)?[6-9]\d{9}""").find(text)
        return match?.value?.replace(Regex("[^0-9]"), "")
    }

    private fun enrichReview(review: ProductReview): ProductReview {
        return review.copy(
            reviewerAvatarUrl = resolveAvatarUrl(review.reviewerId, review.reviewerAvatarUrl)
        )
    }

    private fun mergeOrders(
        local: List<OrderRequest>,
        remote: List<OrderRequest>
    ): List<OrderRequest> = OrderWhatsAppCoordinator.mergeOrders(local = local, remote = remote)

    private fun refreshAvatarEnrichment() {
        _products.update { list -> list.map(::enrichProduct) }
        _conversations.update { list -> list.map(::enrichConversation) }
        val updatedOrders = _orders.value.map(::enrichOrder)
        _orders.value = updatedOrders
        val updatedReviews = _reviews.value.map(::enrichReview)
        _reviews.value = updatedReviews
        viewModelScope.launch(Dispatchers.IO) {
            localStore.saveOrders(updatedOrders)
            localStore.saveReviews(updatedReviews)
        }
    }

    private fun enrichProduct(product: Product): Product = CatalogReviewCoordinator.enrichProduct(
        product = product,
        localGalleryMap = galleryByProductId,
        allReviews = _reviews.value,
        resolvedSellerAvatarUrl = resolveAvatarUrl(product.sellerId, product.sellerAvatarUrl)
    )

    private fun refreshProductRatings() {
        _products.update { list -> list.map(::enrichProduct) }
    }

    fun createOrderRequest(
        product: Product,
        quantity: Int,
        shippingAddress: String,
        buyerNote: String
    ) {
        val buyer = _uiState.value.profile ?: return
        if (buyer.id == product.sellerId) {
            emitToast("You cannot place an order for your own craft listing.")
            return
        }
        val qtyError = OrderPricing.validateQuantity(quantity, product.availableQuantity)
        if (qtyError != null || product.status == ProductStatus.OUT_OF_STOCK) {
            emitToast(qtyError ?: "This craft is currently out of stock.")
            return
        }
        val cleanAddress = shippingAddress.trim()
        val addrError = OnboardingValidation.validateShippingAddress(cleanAddress)
        if (addrError != null) {
            emitToast(addrError)
            return
        }
        val safeQty = quantity.coerceIn(1, product.availableQuantity.coerceAtLeast(1))
        val breakdown = OrderPricing.compute(product.priceInr, safeQty)
        val orderReference = OrderPricing.generateOrderReference()
        viewModelScope.launch {
            fetchMissingProfileAvatars(listOf(product.sellerId, buyer.id))
            val newOrder = enrichOrder(
                OrderRequest(
                    id = UUID.randomUUID().toString(),
                    orderReference = orderReference,
                    productId = product.id,
                    productTitle = product.title,
                    productImageResId = product.imageResId,
                    productImageUri = product.localImageUri,
                    buyerId = buyer.id,
                    buyerName = buyer.fullName,
                    sellerId = product.sellerId,
                    sellerName = product.sellerName,
                    quantity = safeQty,
                    unitPriceInr = breakdown.unitPriceInr,
                    subtotalInr = breakdown.subtotalInr,
                    shippingInr = breakdown.shippingInr,
                    grandTotalInr = breakdown.grandTotalInr,
                    totalPriceInr = breakdown.grandTotalInr,
                    shippingAddress = cleanAddress,
                    buyerNote = buyerNote.trim(),
                    status = OrderStatus.REQUESTED,
                    createdAtLabel = "Just now",
                    updatedAtLabel = "Just now",
                    conversationId = null,
                    buyerAvatarUrl = resolveAvatarUrl(buyer.id, buyer.avatarUrl),
                    sellerAvatarUrl = resolveAvatarUrl(product.sellerId, product.sellerAvatarUrl),
                    buyerPhone = buyer.phoneNumber
                )
            )
            _orders.update { list ->
                val updated = listOf(newOrder) + list
                localStore.saveOrders(updated)
                updated
            }

            var savedOrder = newOrder
            if (dataLayer.isRemoteBackendActive) {
                when (val remoteRes = dataLayer.orders.createOrder(newOrder)) {
                    is DataResult.Success -> {
                        removeSyncOperation("order_create_${newOrder.id}")
                        savedOrder = enrichOrder(remoteRes.data).copy(
                            orderReference = remoteRes.data.orderReference.ifBlank { newOrder.orderReference },
                            productImageResId = newOrder.productImageResId,
                            productImageUri = remoteRes.data.productImageUri ?: newOrder.productImageUri
                        )
                        _orders.update { list ->
                            val updated = list.map { if (it.id == newOrder.id) savedOrder else it }
                            localStore.saveOrders(updated)
                            updated
                        }
                    }
                    is DataResult.Error -> {
                        Log.w(TAG, "Order sync warning [${remoteRes.error.formatCodeLabel()}]: ${remoteRes.error.userMessage}")
                        enqueueSyncOperation(
                            PendingSyncOperation.CreateOrder(
                                id = "order_create_${newOrder.id}",
                                orderId = newOrder.id,
                                order = newOrder,
                                lastError = remoteRes.error.formatCodeLabel().ifBlank { "offline" }
                            )
                        )
                        emitToast("Order saved on device — cloud sync pending (${remoteRes.error.formatCodeLabel().ifBlank { "offline" }}). We'll retry automatically.")
                    }
                }
            } else {
                val localNotif = com.example.domain.model.AppNotification(
                    id = java.util.UUID.randomUUID().toString(),
                    userId = product.sellerId,
                    title = "New Order Request",
                    body = "Buyer ${buyer.fullName} placed order ${savedOrder.displayReference} for \"${product.title}\" (Qty: $safeQty).",
                    type = "ORDER",
                    referenceId = savedOrder.id,
                    isRead = false,
                    createdAtLabel = "Just now"
                )
                _notifications.update { listOf(localNotif) + it }
            }

            appendActivity("New order request", "${savedOrder.displayReference} • ${product.title} • Qty $safeQty")
            navigateTo(AppDestination.OrderDetail(savedOrder.id))
            prepareWhatsAppHandoffForOrder(savedOrder, buyerWhatsApp = buyer.phoneNumber)
        }
    }

    fun buildOrderShareMessage(order: OrderRequest): String =
        WhatsAppOrderFormatter.buildOrderMessage(
            order = order,
            buyerWhatsApp = _uiState.value.profile?.phoneNumber.orEmpty()
        )

    fun openOrderOnWhatsApp(order: OrderRequest) {
        viewModelScope.launch {
            prepareWhatsAppHandoffForOrder(
                order = order,
                buyerWhatsApp = _uiState.value.profile?.phoneNumber.orEmpty()
            )
        }
    }

    private suspend fun prepareWhatsAppHandoffForOrder(
        order: OrderRequest,
        buyerWhatsApp: String
    ) {
        val message = WhatsAppOrderFormatter.buildOrderMessage(order, buyerWhatsApp)
        val phoneLookupRes = withContext(Dispatchers.IO) {
            dataLayer.profiles.getSellerWhatsAppNumber(order.sellerId)
        }
        val sellerPhone = when (phoneLookupRes) {
            is DataResult.Success -> phoneLookupRes.data.orEmpty().trim()
            is DataResult.Error -> {
                Log.w(TAG, "Seller WhatsApp lookup failed [${phoneLookupRes.error.formatCodeLabel()}]: ${phoneLookupRes.error.userMessage}")
                ""
            }
        }
        val resolvedOrder = order.copy(
            buyerPhone = buyerWhatsApp.ifBlank { order.buyerPhone },
            sellerPhone = sellerPhone.ifBlank { order.sellerPhone }
        )
        _orders.update { list ->
            val updated = list.map { if (it.id == order.id) resolvedOrder else it }
            localStore.saveOrders(updated)
            updated
        }
        val handoff = if (OnboardingValidation.isValidWhatsAppNumber(sellerPhone)) {
            WhatsAppHandoffState.ReadyToLaunch(
                order = resolvedOrder,
                sellerPhone = sellerPhone,
                message = message
            )
        } else {
            val reason = when {
                phoneLookupRes is DataResult.Error ->
                    "Your order request ${order.displayReference} is saved with status Requested, but we couldn't retrieve the seller's WhatsApp number right now."
                sellerPhone.isBlank() ->
                    "Your order request ${order.displayReference} is saved with status Requested, but the seller hasn't registered a WhatsApp number yet."
                else ->
                    "Your order request ${order.displayReference} is saved, but the seller's WhatsApp number appears invalid."
            }
            WhatsAppHandoffState.FallbackDialog(
                order = resolvedOrder,
                title = "Seller WhatsApp Unavailable",
                reason = reason,
                message = message,
                webUrl = null
            )
        }
        _uiState.update { it.copy(whatsAppHandoff = handoff) }
    }

    fun reportWhatsAppLaunchResult(
        handoff: WhatsAppHandoffState.ReadyToLaunch,
        result: WhatsAppLaunchResult
    ) {
        when (result) {
            is WhatsAppLaunchResult.Launched -> {
                _uiState.update { state ->
                    state.copy(
                        whatsAppHandoff = WhatsAppHandoffState.ConfirmationDialog(
                            order = handoff.order,
                            sellerPhone = handoff.sellerPhone,
                            message = handoff.message,
                            isPendingCloudSync = handoff.order.id in _pendingSyncOrderIds.value
                        )
                    )
                }
                emitToast("WhatsApp opened for ${handoff.order.displayReference}. Please press Send to complete your request.")
            }
            is WhatsAppLaunchResult.Unavailable -> {
                _uiState.update {
                    it.copy(
                        whatsAppHandoff = WhatsAppHandoffState.FallbackDialog(
                            order = handoff.order,
                            title = "WhatsApp Not Installed",
                            reason = "Your order ${handoff.order.displayReference} is saved as Requested. Copy the prepared message or open WhatsApp Web to send it manually.",
                            message = result.message,
                            webUrl = result.webUrl
                        )
                    )
                }
            }
            is WhatsAppLaunchResult.InvalidPhone -> {
                _uiState.update {
                    it.copy(
                        whatsAppHandoff = WhatsAppHandoffState.FallbackDialog(
                            order = handoff.order,
                            title = "Invalid Seller Number",
                            reason = "Your order ${handoff.order.displayReference} is saved as Requested. Copy the order message below and share it with the seller.",
                            message = handoff.message,
                            webUrl = null
                        )
                    )
                }
            }
            is WhatsAppLaunchResult.Failed -> {
                val webUrl = WhatsAppOrderFormatter.buildWhatsAppUrl(handoff.sellerPhone, handoff.message)
                _uiState.update {
                    it.copy(
                        whatsAppHandoff = WhatsAppHandoffState.FallbackDialog(
                            order = handoff.order,
                            title = "Couldn't Open WhatsApp",
                            reason = "Your order ${handoff.order.displayReference} is saved as Requested (${result.reason}). Copy the message or open it in your browser.",
                            message = result.message,
                            webUrl = webUrl
                        )
                    )
                }
            }
        }
    }

    fun dismissWhatsAppHandoff() {
        _uiState.update { it.copy(whatsAppHandoff = null) }
    }

    fun sendOrderSms(context: Context, order: OrderRequest) {
        val viewerRole = _uiState.value.profile?.role ?: UserRole.BUYER
        val targetPhone = if (viewerRole == UserRole.SELLER) {
            order.buyerPhone.ifBlank {
                findPhoneInText(order.shippingAddress) ?: findPhoneInText(order.buyerNote).orEmpty()
            }
        } else {
            order.sellerPhone
        }
        val message = if (viewerRole == UserRole.SELLER) {
            val sellerName = _uiState.value.profile?.fullName.orEmpty().ifBlank { order.sellerName }
            com.example.domain.model.OrderSmsFormatter.buildSmsMessage(order, sellerName)
        } else {
            com.example.domain.model.OrderSmsFormatter.buildBuyerSmsMessage(order)
        }
        val opened = com.example.ui.utils.WhatsAppLauncher.launchSms(context, targetPhone, message)
        if (opened) {
            val targetName = if (viewerRole == UserRole.SELLER) order.buyerName else order.sellerName
            emitToast("Opening Messages to send SMS to $targetName.")
        } else {
            emitToast("Couldn't open SMS app on this device.")
        }
    }

    fun openOrderWhatsAppChat(context: Context, order: OrderRequest) {
        val viewerRole = _uiState.value.profile?.role ?: UserRole.BUYER
        val targetPhone = if (viewerRole == UserRole.SELLER) {
            order.buyerPhone.ifBlank {
                findPhoneInText(order.shippingAddress) ?: findPhoneInText(order.buyerNote).orEmpty()
            }
        } else {
            order.sellerPhone
        }
        val message = if (viewerRole == UserRole.SELLER) {
            val sellerName = _uiState.value.profile?.fullName.orEmpty().ifBlank { order.sellerName }
            com.example.domain.model.OrderSmsFormatter.buildSmsMessage(order, sellerName)
        } else {
            buildOrderShareMessage(order)
        }
        if (targetPhone.isNotBlank()) {
            val res = com.example.ui.utils.WhatsAppLauncher.launchOrderMessage(context, targetPhone, message)
            if (res is com.example.ui.utils.WhatsAppLaunchResult.Launched) {
                emitToast("Opening WhatsApp to message ${if (viewerRole == UserRole.SELLER) order.buyerName else order.sellerName}.")
            } else {
                emitToast("WhatsApp not available. Opening SMS instead.")
                com.example.ui.utils.WhatsAppLauncher.launchSms(context, targetPhone, message)
            }
        } else {
            emitToast("Contact phone not available. Order summary copied.")
            com.example.ui.utils.WhatsAppLauncher.copyToClipboard(context, "Order ${order.displayReference}", message)
        }
    }

    fun callOrderCounterparty(context: Context, order: OrderRequest) {
        val viewerRole = _uiState.value.profile?.role ?: UserRole.BUYER
        val targetPhone = if (viewerRole == UserRole.SELLER) {
            order.buyerPhone.ifBlank {
                findPhoneInText(order.shippingAddress) ?: findPhoneInText(order.buyerNote).orEmpty()
            }
        } else {
            order.sellerPhone
        }
        val ok = com.example.ui.utils.WhatsAppLauncher.launchDialer(context, targetPhone)
        if (!ok) {
            emitToast("No phone number available to dial.")
        }
    }

    fun advanceOrderStatus(orderId: String, nextStatus: OrderStatus, trackingNote: String) {
        val actor = _uiState.value.profile
        val existingOrder = _orders.value.firstOrNull { it.id == orderId } ?: return
        if (existingOrder.status == nextStatus) return

        val cleanNote = trackingNote.trim()
        _orders.update { list ->
            val updated = list.map { order ->
                if (order.id == orderId) {
                    order.copy(
                        status = nextStatus,
                        trackingNote = cleanNote.ifBlank { order.trackingNote },
                        updatedAtLabel = "Just now"
                    )
                } else {
                    order
                }
            }
            localStore.saveOrders(updated)
            updated
        }
        if (actor != null && actor.id.isNotBlank()) {
            applyReconciledNotifications(userId = actor.id, ordersList = _orders.value)
        }

        viewModelScope.launch {
            if (dataLayer.isRemoteBackendActive) {
                when (val res = dataLayer.orders.updateOrderStatus(orderId, nextStatus, cleanNote)) {
                    is DataResult.Success -> {
                        removeSyncOperation("order_status_$orderId")
                        res.data?.let { serverOrder ->
                            val enriched = enrichOrder(serverOrder)
                            _orders.update { list ->
                                val updated = list.map { if (it.id == orderId) enriched else it }
                                localStore.saveOrders(updated)
                                updated
                            }
                        }
                    }
                    is DataResult.Error -> {
                        Log.w(TAG, "Order status sync warning [${res.error.formatCodeLabel()}]: ${res.error.userMessage}")
                        enqueueSyncOperation(
                            PendingSyncOperation.UpdateOrderStatus(
                                id = "order_status_$orderId",
                                orderId = orderId,
                                actorUserId = actor?.id.orEmpty(),
                                status = nextStatus,
                                trackingNote = cleanNote,
                                lastError = res.error.formatCodeLabel().ifBlank { "offline" }
                            )
                        )
                    }
                }
            }

            // Keep seller stock accurate when confirming or cancelling a confirmed order
            if (actor?.id == existingOrder.sellerId) {
                val product = _products.value.firstOrNull { it.id == existingOrder.productId }
                if (product != null) {
                    val shouldDeduct = existingOrder.status == OrderStatus.REQUESTED &&
                        nextStatus == OrderStatus.CONFIRMED
                    val shouldRestore = nextStatus == OrderStatus.CANCELLED &&
                        existingOrder.status in setOf(
                            OrderStatus.CONFIRMED,
                            OrderStatus.PACKED,
                            OrderStatus.SHIPPED
                        )
                    val adjustedProduct = when {
                        shouldDeduct -> {
                            val remaining = (product.availableQuantity - existingOrder.quantity).coerceAtLeast(0)
                            product.copy(
                                availableQuantity = remaining,
                                status = if (remaining == 0) ProductStatus.OUT_OF_STOCK else product.status
                            )
                        }
                        shouldRestore -> {
                            val restored = product.availableQuantity + existingOrder.quantity
                            product.copy(
                                availableQuantity = restored,
                                status = if (product.status == ProductStatus.OUT_OF_STOCK && restored > 0) {
                                    ProductStatus.PUBLISHED
                                } else {
                                    product.status
                                }
                            )
                        }
                        else -> null
                    }
                    if (adjustedProduct != null) {
                        _products.update { list ->
                            list.map { if (it.id == adjustedProduct.id) enrichProduct(adjustedProduct) else it }
                        }
                        dataLayer.products.upsertProduct(adjustedProduct)
                    }
                }
            }

            // Order status updates propagate via orders table & notifications realtime (no internal chat).
        }

        appendActivity("Order marked ${nextStatus.label}", cleanNote.ifBlank { existingOrder.productTitle })
        emitToast("Order updated to ${nextStatus.label}.")
    }

    fun cancelOrder(orderId: String) {
        val existingOrder = _orders.value.firstOrNull { it.id == orderId } ?: return
        advanceOrderStatus(
            orderId = orderId,
            nextStatus = OrderStatus.CANCELLED,
            trackingNote = existingOrder.trackingNote.ifBlank { "Order request cancelled" }
        )
    }

    fun submitProductReview(productId: String, rating: Int, comment: String) {
        val reviewer = _uiState.value.profile ?: return
        val validationError = CatalogReviewCoordinator.validateReviewComment(comment)
        if (validationError != null) {
            emitToast(validationError)
            return
        }
        val hasDeliveredOrder = _orders.value.any {
            it.productId == productId &&
                it.buyerId == reviewer.id &&
                it.status == OrderStatus.DELIVERED
        }
        val existingId = _reviews.value
            .firstOrNull { it.productId == productId && it.reviewerId == reviewer.id }
            ?.id
        val review = ProductReview(
            id = existingId ?: UUID.randomUUID().toString(),
            productId = productId,
            reviewerId = reviewer.id,
            reviewerName = reviewer.fullName,
            rating = rating.coerceIn(1, 5),
            comment = comment.trim(),
            isVerifiedBuyer = hasDeliveredOrder,
            createdAtLabel = "Just now",
            reviewerAvatarUrl = resolveAvatarUrl(reviewer.id, reviewer.avatarUrl)
        )
        _reviews.update { list ->
            val updated = CatalogReviewCoordinator.mergeReviews(
                local = list.filterNot { it.productId == productId && it.reviewerId == reviewer.id },
                remote = listOf(review)
            )
            localStore.saveReviews(updated)
            updated
        }
        if (dataLayer.isRemoteBackendActive) {
            viewModelScope.launch(Dispatchers.IO) {
                when (val saveRes = dataLayer.reviews.upsertReview(review)) {
                    is DataResult.Success -> {
                        val synced = enrichReview(saveRes.data).copy(isVerifiedBuyer = hasDeliveredOrder)
                        _reviews.update { list ->
                            val updated = CatalogReviewCoordinator.mergeReviews(local = list, remote = listOf(synced))
                            localStore.saveReviews(updated)
                            updated
                        }
                        refreshProductRatings()
                    }
                    is DataResult.Error -> {
                        if (saveRes.error.serverErrorCode != "PGRST205") {
                            Log.w(TAG, "Cloud review save failed [${saveRes.error.formatCodeLabel()}]: ${saveRes.error.userMessage}")
                        }
                    }
                }
            }
        }
        if (hasDeliveredOrder) {
            val reviewedOrderIds = _orders.value
                .filter { it.productId == productId && it.buyerId == reviewer.id && it.status == OrderStatus.DELIVERED }
                .map { it.id }
            _orders.update { list ->
                val updated = list.map {
                    if (it.id in reviewedOrderIds) it.copy(hasReview = true) else it
                }
                localStore.saveOrders(updated)
                updated
            }
            if (dataLayer.isRemoteBackendActive && reviewedOrderIds.isNotEmpty()) {
                viewModelScope.launch {
                    reviewedOrderIds.forEach { oid -> dataLayer.orders.markOrderReviewed(oid) }
                }
            }
        }
        refreshProductRatings()
        emitToast("Thank you for reviewing this craft!")
    }
    // endregion

    private fun appendActivity(title: String, subtitle: String) {
        _sellerActivity.update { list ->
            listOf(
                ActivityItem(
                    id = UUID.randomUUID().toString(),
                    title = title,
                    subtitle = subtitle,
                    timestamp = "Just now"
                )
            ) + list.take(11)
        }
    }

    fun emitToast(message: String) {
        _toastEvents.tryEmit(message)
    }
}

private data class InitialLocalLoad(
    val session: StoredSession,
    val orders: List<OrderRequest>,
    val reviews: List<ProductReview>,
    val messages: Map<String, List<ChatMessage>>,
    val queue: List<PendingSyncOperation>,
    val pendingAvatars: Map<String, String>,
    val profileAvatars: Map<String, String>,
    val gallery: Map<String, List<String>>,
    val backupDraft: ProductDraft?
)
