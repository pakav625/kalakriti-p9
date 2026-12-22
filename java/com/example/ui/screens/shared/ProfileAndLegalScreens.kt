package com.example.ui.screens.shared

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.AppLanguage
import com.example.domain.model.Product
import com.example.domain.model.UserProfile
import com.example.domain.model.UserRole
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.components.AvatarInitials
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.DemoDataBanner
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.KalakrutiTopBar
import com.example.ui.components.PrimaryHeritageButton
import com.example.ui.components.SettingsRowItem
import com.example.ui.screens.auth.heritageTextFieldColors
import com.example.ui.screens.buyer.MarketplaceListCard
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.CardSurface
import com.example.ui.theme.DarkBrown
import com.example.ui.theme.DeepMaroon
import com.example.ui.theme.DeepMaroonSoft
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.HeritageError
import com.example.ui.theme.MutedBrown
import com.example.ui.theme.SandBeige
import com.example.ui.theme.SubtleCardBorder
import com.example.ui.theme.WarmIvory

@Composable
fun ProfileScreen(
    profile: UserProfile,
    savedCount: Int,
    orderCount: Int = 0,
    selectedLanguage: AppLanguage = AppLanguage.ENGLISH,
    isSyncPending: Boolean = false,
    onEditProfile: () -> Unit,
    onOpenOrders: () -> Unit = {},
    onOpenSaved: () -> Unit,
    onOpenLanguage: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenTerms: () -> Unit,
    onOpenSupport: () -> Unit,
    onSwitchRolePreview: () -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit
) {
    var showDeleteDialog by remember { mutableStateOf(false) }
    val strings = LocalAppStrings.current

    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmIvory)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(
                start = 20.dp,
                end = 20.dp,
                top = 16.dp,
                bottom = 104.dp + navBarBottom
            ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = strings.profileTitle,
            style = MaterialTheme.typography.headlineLarge,
            color = DarkBrown
        )

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = CardSurface,
            border = BorderStroke(1.dp, SubtleCardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    AvatarInitials(
                        name = profile.fullName,
                        size = 58.dp,
                        avatarUrl = profile.avatarUrl
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = DeepMaroonSoft
                        ) {
                            Text(
                                text = strings.roleLabel(profile.role),
                                style = MaterialTheme.typography.labelSmall,
                                color = DeepMaroon,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = profile.fullName,
                            style = MaterialTheme.typography.headlineSmall,
                            color = DarkBrown
                        )
                        if (profile.email.isNotBlank()) {
                            Text(
                                text = profile.email,
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedBrown
                            )
                        }
                        Text(
                            text = profile.studioOrCity,
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedBrown
                        )
                    }
                }
                if (profile.bio.isNotBlank()) {
                    Text(
                        text = profile.bio,
                        style = MaterialTheme.typography.bodyMedium,
                        color = DarkBrown
                    )
                }
            }
        }

        val profileBanner = when {
            isSyncPending -> "Sync pending — changes saved locally"
            !com.example.data.supabase.SupabaseConfig.isConfigured -> strings.profileBannerLocal
            else -> null
        }
        if (profileBanner != null) {
            DemoDataBanner(text = profileBanner)
        }

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = CardSurface,
            border = BorderStroke(1.dp, SubtleCardBorder)
        ) {
            Column {
                SettingsRowItem(
                    icon = Icons.Outlined.Edit,
                    title = strings.editProfile,
                    subtitle = strings.editProfileSubtitle,
                    onClick = onEditProfile,
                    testTag = "profile_edit_button"
                )
                HorizontalDivider(color = HairlineBorder.copy(alpha = 0.6f))
                SettingsRowItem(
                    icon = Icons.Outlined.ShoppingBag,
                    title = if (profile.role == UserRole.SELLER) "Orders & Dispatch" else "My Orders",
                    subtitle = "$orderCount tracked ${if (orderCount == 1) "order" else "orders"}",
                    onClick = onOpenOrders,
                    testTag = "profile_orders_button"
                )
                HorizontalDivider(color = HairlineBorder.copy(alpha = 0.6f))
                if (profile.role == UserRole.BUYER) {
                    SettingsRowItem(
                        icon = Icons.Outlined.BookmarkBorder,
                        title = strings.savedProducts,
                        subtitle = "$savedCount ${strings.bookmarkedCraftsSuffix}",
                        onClick = onOpenSaved,
                        testTag = "profile_saved_button"
                    )
                    HorizontalDivider(color = HairlineBorder.copy(alpha = 0.6f))
                }
                SettingsRowItem(
                    icon = Icons.Outlined.Translate,
                    title = strings.language,
                    subtitle = selectedLanguage.displayLabel,
                    onClick = onOpenLanguage,
                    tint = AntiqueGold,
                    testTag = "profile_language_button"
                )
                HorizontalDivider(color = HairlineBorder.copy(alpha = 0.6f))
                SettingsRowItem(
                    icon = Icons.Outlined.SwapHoriz,
                    title = if (profile.role == UserRole.SELLER) strings.switchToBuyer else strings.switchToSeller,
                    subtitle = strings.switchRoleSubtitle,
                    onClick = onSwitchRolePreview,
                    tint = AntiqueGold,
                    testTag = "profile_switch_role_button"
                )
                HorizontalDivider(color = HairlineBorder.copy(alpha = 0.6f))
                SettingsRowItem(
                    icon = Icons.Outlined.Settings,
                    title = strings.accountSettings,
                    subtitle = strings.accountSettingsSubtitle,
                    onClick = onOpenSettings
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = CardSurface,
            border = BorderStroke(1.dp, SubtleCardBorder)
        ) {
            Column {
                SettingsRowItem(
                    icon = Icons.Outlined.PrivacyTip,
                    title = strings.privacyPolicy,
                    subtitle = strings.privacyPolicySubtitle,
                    onClick = onOpenPrivacy
                )
                HorizontalDivider(color = HairlineBorder.copy(alpha = 0.6f))
                SettingsRowItem(
                    icon = Icons.Outlined.Description,
                    title = strings.termsConditions,
                    onClick = onOpenTerms
                )
                HorizontalDivider(color = HairlineBorder.copy(alpha = 0.6f))
                SettingsRowItem(
                    icon = Icons.Outlined.SupportAgent,
                    title = strings.contactSupport,
                    subtitle = strings.contactSupportSubtitle,
                    onClick = onOpenSupport
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = CardSurface,
            border = BorderStroke(1.dp, SubtleCardBorder)
        ) {
            Column {
                SettingsRowItem(
                    icon = Icons.AutoMirrored.Outlined.Logout,
                    title = strings.signOut,
                    onClick = onSignOut,
                    testTag = "profile_sign_out_button"
                )
                HorizontalDivider(color = HairlineBorder.copy(alpha = 0.6f))
                SettingsRowItem(
                    icon = Icons.Outlined.DeleteOutline,
                    title = strings.deleteAccount,
                    subtitle = strings.deleteAccountSubtitle,
                    tint = HeritageError,
                    onClick = { showDeleteDialog = true },
                    testTag = "profile_delete_account_button"
                )
            }
        }

        Spacer(Modifier.height(10.dp))
    }

    if (showDeleteDialog) {
        ConfirmActionDialog(
            title = strings.deleteAccountDialogTitle,
            message = strings.deleteAccountDialogBody,
            confirmLabel = strings.deleteAccount,
            onConfirm = {
                showDeleteDialog = false
                onDeleteAccount()
            },
            onDismiss = { showDeleteDialog = false }
        )
    }
}

@Composable
fun EditProfileScreen(
    profile: UserProfile,
    isUploadingAvatar: Boolean = false,
    onBack: () -> Unit,
    onPickAvatar: (Uri) -> Unit = {},
    onSave: (
        name: String,
        city: String,
        phone: String,
        specialty: String,
        bio: String,
        shippingAddress: String,
        cityField: String,
        state: String,
        pinCode: String
    ) -> Unit
) {
    val s = LocalAppStrings.current
    BackHandler(onBack = onBack)
    var name by remember { mutableStateOf(profile.fullName) }
    var studioLocation by remember { mutableStateOf(profile.studioOrCity) }
    var phone by remember { mutableStateOf(profile.phoneNumber) }
    var shippingAddress by remember { mutableStateOf(profile.shippingAddress) }
    var city by remember { mutableStateOf(profile.city) }
    var state by remember { mutableStateOf(profile.state) }
    var pinCode by remember { mutableStateOf(profile.pinCode) }
    var specialty by remember { mutableStateOf(profile.craftSpecialty) }
    var bio by remember { mutableStateOf(profile.bio) }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onPickAvatar(uri)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmIvory)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
    ) {
        KalakrutiTopBar(title = s.editProfile, onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                AvatarInitials(
                    name = profile.fullName,
                    size = 64.dp,
                    avatarUrl = profile.avatarUrl
                )
                OutlinedButton(
                    onClick = {
                        avatarPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    enabled = !isUploadingAvatar,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, DeepMaroon.copy(alpha = 0.5f))
                ) {
                    if (isUploadingAvatar) {
                        CircularProgressIndicator(
                            color = DeepMaroon,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(s.uploading, color = DeepMaroon)
                    } else {
                        Text(s.changeProfilePhoto, color = DeepMaroon)
                    }
                }
            }
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(s.fullNameLabel) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = heritageTextFieldColors()
            )
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text("WhatsApp Number") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = heritageTextFieldColors()
            )
            OutlinedTextField(
                value = shippingAddress,
                onValueChange = { shippingAddress = it },
                label = { Text("Shipping Address") },
                minLines = 2,
                maxLines = 3,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = heritageTextFieldColors()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = city,
                    onValueChange = { city = it },
                    label = { Text("City") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = heritageTextFieldColors()
                )
                OutlinedTextField(
                    value = state,
                    onValueChange = { state = it },
                    label = { Text("State") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = heritageTextFieldColors()
                )
            }
            OutlinedTextField(
                value = pinCode,
                onValueChange = { input -> if (input.all(Char::isDigit) && input.length <= 6) pinCode = input },
                label = { Text("PIN Code (6 digits)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = heritageTextFieldColors()
            )
            OutlinedTextField(
                value = studioLocation,
                onValueChange = { studioLocation = it },
                label = { Text(s.studioLocationLabel) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = heritageTextFieldColors()
            )
            OutlinedTextField(
                value = specialty,
                onValueChange = { specialty = it },
                label = { Text(s.specialtyInterestsLabel) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = heritageTextFieldColors()
            )
            OutlinedTextField(
                value = bio,
                onValueChange = { bio = it },
                label = { Text(s.bioLabel) },
                minLines = 3,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = heritageTextFieldColors()
            )
            PrimaryHeritageButton(
                text = s.saveChanges,
                onClick = {
                    val effectiveStudio = studioLocation.trim().ifBlank {
                        listOf(city.trim(), state.trim()).filter { it.isNotBlank() }.joinToString(", ")
                    }
                    onSave(
                        name,
                        effectiveStudio,
                        phone,
                        specialty,
                        bio,
                        shippingAddress,
                        city,
                        state,
                        pinCode
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                testTag = "edit_profile_save_button"
            )
        }
    }
}

@Composable
fun SavedProductsScreen(
    products: List<Product>,
    savedIds: Set<String>,
    onBack: () -> Unit,
    onOpenProduct: (String) -> Unit,
    onToggleSave: (String) -> Unit,
    onExploreCrafts: (() -> Unit)? = null,
    showBackButton: Boolean = true
) {
    val s = LocalAppStrings.current
    if (showBackButton) {
        BackHandler(onBack = onBack)
    }
    val savedList = products.filter { it.id in savedIds }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmIvory)
            .navigationBarsPadding()
    ) {
        KalakrutiTopBar(
            title = s.savedCraftsTitle,
            subtitle = "${savedList.size} ${s.bookmarkedCraftsSuffix}",
            onBack = if (showBackButton) onBack else null
        )
        if (savedList.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.Outlined.BookmarkBorder,
                title = s.noSavedProductsTitle,
                message = s.noSavedProductsBody,
                actionLabel = if (onExploreCrafts != null) s.exploreCrafts else null,
                onAction = onExploreCrafts
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(savedList, key = { it.id }) { product ->
                    MarketplaceListCard(
                        product = product,
                        isSaved = true,
                        onOpen = { onOpenProduct(product.id) },
                        onToggleSave = { onToggleSave(product.id) }
                    )
                }
            }
        }
    }
}

@Composable
fun InfoDocumentScreen(
    title: String,
    subtitle: String,
    sections: List<Pair<String, String>>,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmIvory)
            .navigationBarsPadding()
    ) {
        KalakrutiTopBar(title = title, subtitle = subtitle, onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            sections.forEach { (heading, body) ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = CardSurface,
                    border = BorderStroke(1.dp, SubtleCardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = heading,
                            style = MaterialTheme.typography.titleMedium,
                            color = DeepMaroon
                        )
                        Text(
                            text = body,
                            style = MaterialTheme.typography.bodyMedium,
                            color = DarkBrown
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ContactSupportScreen(
    onBack: () -> Unit,
    onSendTicket: (String) -> Unit
) {
    val s = LocalAppStrings.current
    BackHandler(onBack = onBack)
    var message by remember { mutableStateOf("") }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmIvory)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
    ) {
        KalakrutiTopBar(
            title = s.contactSupport,
            subtitle = s.supportHelpdeskSubtitle,
            onBack = onBack
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = SandBeige.copy(alpha = 0.7f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = s.supportHelpHeading,
                        style = MaterialTheme.typography.titleMedium,
                        color = DarkBrown
                    )
                    Text(
                        text = s.supportHelpBody,
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedBrown
                    )
                }
            }
            OutlinedTextField(
                value = message,
                onValueChange = { message = it },
                label = { Text(s.howCanWeHelp) },
                minLines = 4,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = heritageTextFieldColors()
            )
            PrimaryHeritageButton(
                text = s.submitSupportNote,
                onClick = {
                    if (message.isNotBlank()) {
                        onSendTicket(message)
                        message = ""
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
