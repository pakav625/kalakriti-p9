package com.example.ui.i18n

import androidx.compose.runtime.staticCompositionLocalOf
import com.example.domain.model.AppLanguage
import com.example.domain.model.CraftCategory
import com.example.domain.model.EnquiryStatus
import com.example.domain.model.ImageEnhancementPreset
import com.example.domain.model.ProductStatus
import com.example.domain.model.UserRole

interface KalakrutiStrings {
    // Brand & common
    val appName: String
    val tagline: String
    val cancel: String
    val delete: String
    val edit: String
    val view: String
    val add: String
    val all: String
    val allCrafts: String
    val saveChanges: String
    val selected: String
    val notSelected: String
    val backContentDesc: String
    val justNow: String
    val namaste: String
    val previewBannerDefault: String
    val aiBadgeDefault: String
    val aiBadgeShort: String
    val aiBadgeCatalogued: String
    val aiBadgeAssisted: String
    val verifiedArtisan: String
    val demoCatalogBanner: String

    // Roles
    val roleSellerLabel: String
    val roleSellerSubtitle: String
    val roleBuyerLabel: String
    val roleBuyerSubtitle: String

    // Product & enquiry statuses
    val statusPublished: String
    val statusDraft: String
    val statusOutOfStock: String
    val enquiryPending: String
    val enquiryReplied: String
    val enquiryClosed: String

    // Categories
    val catPottery: String
    val catPotteryShort: String
    val catPotteryRegion: String
    val catHandloom: String
    val catHandloomShort: String
    val catHandloomRegion: String
    val catMetalcraft: String
    val catMetalcraftShort: String
    val catMetalcraftRegion: String
    val catWoodcraft: String
    val catWoodcraftShort: String
    val catWoodcraftRegion: String
    val catPainting: String
    val catPaintingShort: String
    val catPaintingRegion: String
    val catJewellery: String
    val catJewelleryShort: String
    val catJewelleryRegion: String

    // Enhancement presets
    val presetOriginal: String
    val presetStudioLight: String
    val presetWarmHeritage: String
    val presetCrispClarity: String
    val presetIvoryLift: String
    val presetGalleryMatte: String
    val presetSoftDiffused: String

    // Navigation
    val navHome: String
    val navProducts: String
    val navAdd: String
    val navMessages: String
    val navProfile: String
    val navExplore: String
    val navCategories: String
    val navEnquiries: String

    // Welcome & Auth
    val welcomeBadge: String
    val welcomeTitle: String
    val welcomeSubtitle: String
    val welcomeContinue: String
    val authTitle: String
    val authSubtitle: String
    val authCardTitle: String
    val authCardBody: String
    val authContinueGoogle: String
    val authConnectingGoogle: String
    val authBannerConfigured: String
    val authBannerLocal: String
    val authBenefit1Title: String
    val authBenefit1Sub: String
    val authBenefit2Title: String
    val authBenefit2Sub: String
    val authBenefit3Title: String
    val authBenefit3Sub: String
    val authTermsNote: String

    // Role Selection
    val roleSelectTitle: String
    val roleSelectSubtitle: String
    val roleSelectHeading: String
    val roleSelectBody: String
    val sellerBullet1: String
    val sellerBullet2: String
    val sellerBullet3: String
    val buyerBullet1: String
    val buyerBullet2: String
    val buyerBullet3: String
    val roleContinueAsPrefix: String

    // Onboarding
    val onboardingSellerTitle: String
    val onboardingBuyerTitle: String
    val onboardingSubtitle: String
    val onboardingSellerHeading: String
    val onboardingBuyerHeading: String
    val onboardingSellerNameLabel: String
    val onboardingBuyerNameLabel: String
    val onboardingCityLabel: String
    val onboardingSellerSpecialtyLabel: String
    val onboardingBuyerSpecialtyLabel: String
    val onboardingSellerBioLabel: String
    val onboardingBuyerBioLabel: String
    val onboardingSellerCta: String
    val onboardingBuyerCta: String

    // Seller Home & Inventory
    val statTotalCrafts: String
    val statActive: String
    val statPending: String
    val quickAddTitle: String
    val quickAddBody: String
    val createWithAi: String
    val manualLabel: String
    val recentBuyerEnquiries: String
    val noSellerEnquiriesYet: String
    val recentActivity: String
    val myProductsTitle: String
    val inventorySubtitleSuffix: String
    val emptyInventoryTitle: String
    val emptyInventoryBody: String
    val addFirstProduct: String
    val deleteProductTitle: String
    val deleteProductMessageTemplate: String
    val qtyPrefix: String

    // Add Product Flow
    val addCraftTitle: String
    val addCraftSubtitle: String
    val aiCardTitle: String
    val aiCardBody: String
    val startAiCataloguing: String
    val manualCardTitle: String
    val manualCardBody: String
    val openManualForm: String
    val photoReminder: String
    val aiStudioTitle: String
    val aiStep1Subtitle: String
    val aiStep2Subtitle: String
    val aiStep3Subtitle: String
    val aiStep1Pill: String
    val aiStep2Pill: String
    val aiStep3Pill: String
    val uploadPhoto: String
    val camera: String
    val trySamplePhoto: String
    val samplePottery: String
    val sampleSilk: String
    val sampleBrass: String
    val imageEnhancementTitle: String
    val imageEnhancementBody: String
    val artisanNoteLabel: String
    val artisanNotePlaceholder: String
    val generateWithAiCta: String
    val skipAiCta: String
    val aiAnalyzingTitle: String
    val aiAnalyzingBody: String
    val aiErrorTitle: String
    val retryAiAnalysis: String
    val aiSuccessBanner: String
    val productNameLabel: String
    val categoryLabel: String
    val productDescLabel: String
    val descriptionLabel: String
    val searchTagsLabel: String
    val continueToPriceQty: String
    val priceControlNotice: String
    val sellingPriceLabel: String
    val availableQtyLabel: String
    val materialsCareLabel: String
    val previewCompleteListing: String
    val editProductTitle: String
    val newProductTitle: String
    val editProductSubtitle: String
    val newProductSubtitle: String
    val changePhoto: String
    val priceShortLabel: String
    val quantityLabel: String
    val previewListingTitle: String
    val previewListingSubtitle: String
    val untitledCraft: String
    val availableSuffix: String
    val craftedByPrefix: String
    val publishing: String
    val confirmPublish: String
    val saveAsDraft: String
    val listingPublishedTitle: String
    val listingPublishedBodyTemplate: String
    val viewProductListing: String
    val goToMyProducts: String

    // Buyer Explore & Categories & Detail
    val exploreSubtitle: String
    val searchPlaceholder: String
    val browseTraditions: String
    val craftsFoundSuffix: String
    val noMatchingCraftsTitle: String
    val noMatchingCraftsBody: String
    val featuredCreations: String
    val recommendedForYou: String
    val recentlyAddedByArtisans: String
    val craftCategoriesTitle: String
    val craftCategoriesSubtitle: String
    val listingSingular: String
    val listingPlural: String
    val noCategoryListingsTitle: String
    val noCategoryListingsBody: String
    val craftDetailsTitle: String
    val inStockSuffix: String
    val materialsFinishTitle: String
    val editThisListing: String
    val messageLabel: String
    val sendEnquiry: String
    val enquireWithPrefix: String
    val requestedQtyLabel: String
    val messageToArtisanLabel: String
    val defaultEnquiryMessageTemplate: String
    val myEnquiriesTitle: String
    val myEnquiriesSubtitle: String
    val noEnquiriesTitle: String
    val noEnquiriesBody: String
    val exploreCrafts: String
    val enquiryDetailsTitle: String
    val artisanPrefix: String
    val unitsSuffix: String
    val continueConversation: String
    val viewCraftListing: String
    val byPrefix: String

    // Profile & settings
    val profileTitle: String
    val profileBannerConfigured: String
    val profileBannerLocal: String
    val editProfile: String
    val editProfileSubtitle: String
    val savedProducts: String
    val bookmarkedCraftsSuffix: String
    val switchToBuyer: String
    val switchToSeller: String
    val switchRoleSubtitle: String
    val language: String
    val languageSubtitle: String
    val accountSettings: String
    val accountSettingsSubtitle: String
    val privacyPolicy: String
    val privacyPolicySubtitle: String
    val termsConditions: String
    val contactSupport: String
    val contactSupportSubtitle: String
    val signOut: String
    val deleteAccount: String
    val deleteAccountSubtitle: String
    val deleteAccountDialogTitle: String
    val deleteAccountDialogBody: String
    val changeProfilePhoto: String
    val uploading: String
    val fullNameLabel: String
    val studioLocationLabel: String
    val phoneOptionalLabel: String
    val specialtyInterestsLabel: String
    val bioLabel: String
    val savedCraftsTitle: String
    val noSavedProductsTitle: String
    val noSavedProductsBody: String
    val supportHelpdeskSubtitle: String
    val supportHelpHeading: String
    val supportHelpBody: String
    val howCanWeHelp: String
    val submitSupportNote: String
    val supportNoteToast: String

    // Language settings screen
    val chooseLanguageTitle: String
    val chooseLanguageHint: String
    val languageSavedNotice: String
    val languageHintMiniSentence: String

    // Messaging
    val messagesTitle: String
    val messagesSellerSubtitle: String
    val messagesBuyerSubtitle: String
    val statusSetupPending: String
    val statusRealtimeLive: String
    val statusRealtimeConnecting: String
    val statusLocalPreview: String
    val chatSubtitleLocal: String
    val chatSubtitleLive: String
    val chatSubtitleReconnecting: String
    val buyerEnquiryLabel: String
    val regardingThisCraft: String
    val writeMessagePlaceholder: String
    val sendMessageDesc: String
    val noMessagesTitle: String
    val noMessagesSellerBody: String
    val noMessagesBuyerBody: String


    // Account settings / Privacy / Terms headings
    val settingsSubtitle: String
    val privacySubtitle: String
    val termsSubtitle: String
    val docLangHeading: String
    val docLangBodyTemplate: String
    val docAuthHeading: String
    val docAuthBody: String
    val docDbHeading: String
    val docDbPendingBody: String
    val docDbConnectedBody: String
    val docDbLocalBody: String
    val docStorageHeading: String
    val docStorageBody: String
    val docAiHeading: String
    val docAiBody: String
    val privacyPhotoHeading: String
    val privacyPhotoBody: String
    val privacyDbHeading: String
    val privacyDbBody: String
    val privacyAiHeading: String
    val privacyAiBody: String
    val privacyDeleteHeading: String
    val privacyDeleteBody: String
    val termsAuthenticHeading: String
    val termsAuthenticBody: String
    val termsPricingHeading: String
    val termsPricingBody: String
    val termsEnquiriesHeading: String
    val termsEnquiriesBody: String
    fun categoryName(category: CraftCategory): String = when (category) {
        CraftCategory.POTTERY -> catPottery
        CraftCategory.HANDLOOM -> catHandloom
        CraftCategory.METALCRAFT -> catMetalcraft
        CraftCategory.WOODCRAFT -> catWoodcraft
        CraftCategory.PAINTING -> catPainting
        CraftCategory.JEWELLERY -> catJewellery
    }

    fun categoryShortName(category: CraftCategory): String = when (category) {
        CraftCategory.POTTERY -> catPotteryShort
        CraftCategory.HANDLOOM -> catHandloomShort
        CraftCategory.METALCRAFT -> catMetalcraftShort
        CraftCategory.WOODCRAFT -> catWoodcraftShort
        CraftCategory.PAINTING -> catPaintingShort
        CraftCategory.JEWELLERY -> catJewelleryShort
    }

    fun categoryRegion(category: CraftCategory): String = when (category) {
        CraftCategory.POTTERY -> catPotteryRegion
        CraftCategory.HANDLOOM -> catHandloomRegion
        CraftCategory.METALCRAFT -> catMetalcraftRegion
        CraftCategory.WOODCRAFT -> catWoodcraftRegion
        CraftCategory.PAINTING -> catPaintingRegion
        CraftCategory.JEWELLERY -> catJewelleryRegion
    }

    fun productStatus(status: ProductStatus): String = when (status) {
        ProductStatus.PUBLISHED -> statusPublished
        ProductStatus.DRAFT -> statusDraft
        ProductStatus.OUT_OF_STOCK -> statusOutOfStock
    }

    fun enquiryStatus(status: EnquiryStatus): String = when (status) {
        EnquiryStatus.PENDING -> enquiryPending
        EnquiryStatus.REPLIED -> enquiryReplied
        EnquiryStatus.CLOSED -> enquiryClosed
    }

    fun roleLabel(role: UserRole): String = when (role) {
        UserRole.SELLER -> roleSellerLabel
        UserRole.BUYER -> roleBuyerLabel
    }

    fun roleSubtitle(role: UserRole): String = when (role) {
        UserRole.SELLER -> roleSellerSubtitle
        UserRole.BUYER -> roleBuyerSubtitle
    }

    fun enhancementLabel(preset: ImageEnhancementPreset): String = when (preset) {
        ImageEnhancementPreset.ORIGINAL -> presetOriginal
        ImageEnhancementPreset.STUDIO_LIGHT -> presetStudioLight
        ImageEnhancementPreset.WARM_HERITAGE -> presetWarmHeritage
        ImageEnhancementPreset.CRISP_CLARITY -> presetCrispClarity
        ImageEnhancementPreset.IVORY_LIFT -> presetIvoryLift
        ImageEnhancementPreset.GALLERY_MATTE -> presetGalleryMatte
        ImageEnhancementPreset.SOFT_DIFFUSED -> presetSoftDiffused
    }

    fun listingCountText(count: Int): String =
        if (count == 1) listingSingular else "$count $listingPlural"

    fun craftedBy(name: String): String = "$craftedByPrefix $name"
    fun qtyText(qty: Int): String = "$qtyPrefix $qty"
    fun deleteProductMessage(title: String): String = deleteProductMessageTemplate.replace("%s", title)
    fun listingPublishedBody(title: String): String = listingPublishedBodyTemplate.replace("%s", title)
    fun defaultEnquiryMessage(title: String): String = defaultEnquiryMessageTemplate.replace("%s", title)
    fun docLangBody(languageLabel: String): String = docLangBodyTemplate.replace("%s", languageLabel)
}

fun stringsFor(language: AppLanguage): KalakrutiStrings = when (language) {
    AppLanguage.ENGLISH -> EnglishStrings
    AppLanguage.HINDI -> HindiStrings
    AppLanguage.GUJARATI -> GujaratiStrings
    AppLanguage.MARATHI -> MarathiStrings
    AppLanguage.TAMIL -> TamilStrings
    AppLanguage.TELUGU -> TeluguStrings
    AppLanguage.BENGALI -> BengaliStrings
    AppLanguage.KANNADA -> KannadaStrings
    AppLanguage.MALAYALAM -> MalayalamStrings
    AppLanguage.PUNJABI -> PunjabiStrings
}

val LocalAppStrings = staticCompositionLocalOf<KalakrutiStrings> { EnglishStrings }
