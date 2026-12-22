package com.example.ui.screens.auth

import androidx.activity.compose.BackHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Scale
import com.example.R
import com.example.data.supabase.SupabaseConfig
import com.example.domain.model.AppLanguage
import com.example.domain.model.UserRole
import com.example.ui.components.DemoDataBanner
import com.example.ui.components.HeritageDivider
import com.example.ui.components.KalakritiBrandLockup
import com.example.ui.components.KalakrutiLogoBadge
import com.example.ui.components.KalakrutiTopBar
import com.example.ui.components.PrimaryHeritageButton
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.AntiqueGoldDark
import com.example.ui.theme.AntiqueGoldLight
import com.example.ui.theme.CardSurface
import com.example.ui.theme.DarkBrown
import com.example.ui.theme.DeepMaroon
import com.example.ui.theme.DeepMaroonDark
import com.example.ui.theme.DeepMaroonSoft
import com.example.ui.theme.FrostedCardSurface
import com.example.ui.theme.FrostedHairline
import com.example.ui.theme.FrostedIvory
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.HeritageError
import com.example.ui.theme.HeritageErrorBg
import com.example.ui.theme.MutedBrown
import com.example.ui.theme.SandBeige
import com.example.ui.theme.SubtleCardBorder
import com.example.ui.theme.WarmIvory

@Composable
fun SplashScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(DeepMaroon, DeepMaroonDark)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        val s = LocalAppStrings.current
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.padding(horizontal = 32.dp)
        ) {
            KalakritiBrandLockup(
                size = 152.dp,
                useWordmark = true,
                darkSurface = true
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = s.tagline,
                style = MaterialTheme.typography.bodyMedium.copy(
                    letterSpacing = 0.45.sp,
                    lineHeight = 20.sp
                ),
                color = AntiqueGoldLight,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(12.dp))
            CircularProgressIndicator(
                color = AntiqueGold,
                strokeWidth = 2.dp,
                modifier = Modifier.size(26.dp)
            )
        }
    }
}

@Composable
fun WelcomeScreen(
    onGetStarted: () -> Unit,
    onOpenLanguage: (() -> Unit)? = null,
    selectedLanguage: AppLanguage = AppLanguage.ENGLISH
) {
    val s = LocalAppStrings.current
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmIvory)
    ) {
        val context = LocalContext.current
        val targetW = if (constraints.hasBoundedWidth) constraints.maxWidth.coerceIn(480, 1080) else 896
        val targetH = if (constraints.hasBoundedHeight) constraints.maxHeight.coerceIn(640, 1440) else 1200
        val heroRequest = remember(targetW, targetH, context) {
            ImageRequest.Builder(context)
                .data(R.drawable.img_welcome_hero)
                .size(targetW, targetH)
                .scale(Scale.FILL)
                .crossfade(120)
                .build()
        }
        AsyncImage(
            model = heroRequest,
            contentDescription = s.welcomeTitle,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.34f),
                            Color.Transparent,
                            DeepMaroonDark.copy(alpha = 0.22f),
                            WarmIvory.copy(alpha = 0.86f)
                        )
                    )
                )
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp)
                .align(Alignment.TopCenter),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                KalakrutiLogoBadge(size = 40.dp)
                Text(
                    text = s.appName,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        letterSpacing = 0.6.sp
                    ),
                    color = WarmIvory
                )
            }
            if (onOpenLanguage != null) {
                Surface(
                    shape = CircleShape,
                    color = WarmIvory.copy(alpha = 0.22f),
                    border = BorderStroke(1.dp, WarmIvory.copy(alpha = 0.40f))
                ) {
                    IconButton(
                        onClick = onOpenLanguage,
                        modifier = Modifier.testTag("welcome_language_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Translate,
                            contentDescription = s.language,
                            tint = WarmIvory
                        )
                    }
                }
            }
        }

        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            shape = RoundedCornerShape(26.dp),
            color = FrostedIvory,
            border = BorderStroke(1.dp, FrostedHairline),
            shadowElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = SandBeige.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, FrostedHairline)
                ) {
                    Text(
                        text = s.welcomeBadge,
                        style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.5.sp),
                        color = AntiqueGoldDark,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
                Text(
                    text = s.welcomeTitle,
                    style = MaterialTheme.typography.displaySmall.copy(
                        lineHeight = 32.sp,
                        letterSpacing = (-0.25).sp
                    ),
                    color = DarkBrown
                )
                Text(
                    text = s.welcomeSubtitle,
                    style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 22.sp),
                    color = MutedBrown
                )
                Spacer(Modifier.height(4.dp))
                PrimaryHeritageButton(
                    text = s.welcomeContinue,
                    onClick = onGetStarted,
                    icon = Icons.AutoMirrored.Filled.ArrowForward,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "welcome_continue_button"
                )
                if (onOpenLanguage != null) {
                    LanguageHintPill(
                        hintText = s.languageHintMiniSentence,
                        languageName = selectedLanguage.nativeName,
                        onClick = onOpenLanguage,
                        testTag = "welcome_language_hint"
                    )
                }
            }
        }
    }
}

@Composable
fun AuthScreen(
    isBusy: Boolean,
    errorMessage: String?,
    onBack: () -> Unit,
    onGoogleSignIn: () -> Unit,
    onClearError: () -> Unit,
    selectedLanguage: AppLanguage = AppLanguage.ENGLISH,
    onOpenLanguage: (() -> Unit)? = null
) {
    BackHandler(onBack = onBack)
    val s = LocalAppStrings.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmIvory)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
    ) {
        KalakrutiTopBar(
            title = s.authTitle,
            subtitle = s.authSubtitle,
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 480.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = FrostedCardSurface,
                    border = BorderStroke(1.dp, FrostedHairline),
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        KalakritiBrandLockup(size = 84.dp)
                        Text(
                            text = s.authCardTitle,
                            style = MaterialTheme.typography.headlineMedium.copy(
                                lineHeight = 27.sp,
                                letterSpacing = (-0.2).sp
                            ),
                            color = DarkBrown,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = s.authCardBody,
                            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                            color = MutedBrown,
                            textAlign = TextAlign.Center
                        )

                        HeritageDivider(modifier = Modifier.padding(vertical = 4.dp))

                        if (!errorMessage.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = HeritageErrorBg,
                                border = BorderStroke(1.dp, HeritageError.copy(alpha = 0.4f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onClearError() }
                            ) {
                                Text(
                                    text = errorMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = HeritageError,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp)
                                )
                            }
                        }

                        GoogleSignInButton(
                            isBusy = isBusy,
                            onClick = {
                                onClearError()
                                onGoogleSignIn()
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (onOpenLanguage != null) {
                            LanguageHintPill(
                                hintText = s.languageHintMiniSentence,
                                languageName = selectedLanguage.nativeName,
                                onClick = onOpenLanguage,
                                testTag = "auth_language_hint"
                            )
                        }
                    }
                }

                DemoDataBanner(
                    text = if (SupabaseConfig.isConfigured) {
                        s.authBannerConfigured
                    } else {
                        s.authBannerLocal
                    }
                )

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = FrostedIvory,
                    border = BorderStroke(1.dp, SubtleCardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AuthBenefitRow(
                            icon = Icons.Outlined.VerifiedUser,
                            title = s.authBenefit1Title,
                            subtitle = s.authBenefit1Sub
                        )
                        AuthBenefitRow(
                            icon = Icons.Outlined.Sync,
                            title = s.authBenefit2Title,
                            subtitle = s.authBenefit2Sub
                        )
                        AuthBenefitRow(
                            icon = Icons.Outlined.Shield,
                            title = s.authBenefit3Title,
                            subtitle = s.authBenefit3Sub
                        )
                    }
                }

                Text(
                    text = s.authTermsNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedBrown,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun LanguageHintPill(
    hintText: String,
    languageName: String,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = SandBeige.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, FrostedHairline),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Translate,
                contentDescription = null,
                tint = DeepMaroon,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = hintText,
                style = MaterialTheme.typography.bodySmall,
                color = DarkBrown,
                modifier = Modifier.weight(1f)
            )
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = DeepMaroonSoft.copy(alpha = 0.85f)
            ) {
                Text(
                    text = languageName,
                    style = MaterialTheme.typography.labelSmall,
                    color = DeepMaroon,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MutedBrown,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun GoogleSignInButton(
    isBusy: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalAppStrings.current
    Surface(
        onClick = onClick,
        enabled = !isBusy,
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = BorderStroke(1.5.dp, if (isBusy) HairlineBorder else DeepMaroon.copy(alpha = 0.35f)),
        shadowElevation = 2.dp,
        modifier = modifier
            .height(56.dp)
            .testTag("auth_google_button")
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (isBusy) {
                CircularProgressIndicator(
                    color = DeepMaroon,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = s.authConnectingGoogle,
                    style = MaterialTheme.typography.titleSmall,
                    color = DarkBrown,
                    fontWeight = FontWeight.SemiBold
                )
            } else {
                Image(
                    painter = painterResource(id = R.drawable.ic_google_logo),
                    contentDescription = "Google logo",
                    modifier = Modifier.size(24.dp)
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = s.authContinueGoogle,
                    style = MaterialTheme.typography.titleSmall,
                    color = DarkBrown,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun AuthBenefitRow(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(WarmIvory),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = DeepMaroon,
                modifier = Modifier.size(18.dp)
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = DarkBrown,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MutedBrown
            )
        }
    }
}

@Composable
fun RoleSelectionScreen(
    onSelectRole: (UserRole) -> Unit,
    onBack: () -> Unit,
    isMandatory: Boolean = false
) {
    BackHandler(enabled = true) {
        if (!isMandatory) onBack()
    }
    val s = LocalAppStrings.current
    var selected by remember { mutableStateOf(UserRole.SELLER) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmIvory)
            .navigationBarsPadding()
    ) {
        KalakrutiTopBar(
            title = s.roleSelectTitle,
            subtitle = if (isMandatory) "Step 1 of 2 • Account type" else s.roleSelectSubtitle,
            onBack = if (isMandatory) null else onBack
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = s.roleSelectHeading,
                style = MaterialTheme.typography.displaySmall,
                color = DarkBrown
            )
            Text(
                text = s.roleSelectBody,
                style = MaterialTheme.typography.bodyMedium,
                color = MutedBrown
            )

            Spacer(Modifier.height(4.dp))

            RoleChoiceCard(
                role = UserRole.SELLER,
                icon = Icons.Outlined.Palette,
                selected = selected == UserRole.SELLER,
                bullets = listOf(s.sellerBullet1, s.sellerBullet2, s.sellerBullet3),
                onClick = { selected = UserRole.SELLER },
                testTag = "role_card_seller"
            )

            RoleChoiceCard(
                role = UserRole.BUYER,
                icon = Icons.Outlined.ShoppingBag,
                selected = selected == UserRole.BUYER,
                bullets = listOf(s.buyerBullet1, s.buyerBullet2, s.buyerBullet3),
                onClick = { selected = UserRole.BUYER },
                testTag = "role_card_buyer"
            )

            Spacer(Modifier.weight(1f))
            PrimaryHeritageButton(
                text = "${s.roleContinueAsPrefix} ${s.roleLabel(selected)}",
                onClick = { onSelectRole(selected) },
                modifier = Modifier.fillMaxWidth(),
                testTag = "role_continue_button"
            )
            if (isMandatory) {
                androidx.compose.material3.TextButton(
                    onClick = onBack,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .testTag("onboarding_sign_out_button")
                ) {
                    Text("Sign out & switch Google account", color = MutedBrown)
                }
            }
        }
    }
}

@Composable
private fun RoleChoiceCard(
    role: UserRole,
    icon: ImageVector,
    selected: Boolean,
    bullets: List<String>,
    onClick: () -> Unit,
    testTag: String
) {
    val s = LocalAppStrings.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(18.dp),
        color = if (selected) DeepMaroonSoft.copy(alpha = 0.65f) else FrostedCardSurface,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) DeepMaroon else SubtleCardBorder
        )
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) DeepMaroon else SandBeige),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (selected) Color.White else DeepMaroon,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = s.roleLabel(role),
                        style = MaterialTheme.typography.headlineSmall,
                        color = DarkBrown
                    )
                    Text(
                        text = s.roleSubtitle(role),
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedBrown
                    )
                }
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = s.selected,
                        tint = DeepMaroon,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            bullets.forEach { line ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .background(AntiqueGold, CircleShape)
                    )
                    Text(
                        text = line,
                        style = MaterialTheme.typography.bodySmall,
                        color = DarkBrown
                    )
                }
            }
        }
    }
}

@Composable
fun OnboardingScreen(
    role: UserRole,
    initialName: String = "",
    initialWhatsApp: String = "",
    initialShippingAddress: String = "",
    initialCity: String = "",
    initialState: String = "",
    initialPinCode: String = "",
    isBusy: Boolean = false,
    onBack: () -> Unit,
    onSignOut: () -> Unit = onBack,
    onFinish: (
        role: UserRole,
        name: String,
        whatsappNumber: String,
        shippingAddress: String,
        city: String,
        state: String,
        pinCode: String,
        specialty: String,
        bio: String
    ) -> Unit
) {
    // Prevent accidental dismissal / bypass of mandatory onboarding.
    BackHandler(enabled = true) { onBack() }

    var selectedRole by remember(role) { mutableStateOf(role) }
    var name by remember(initialName) { mutableStateOf(initialName) }
    var whatsapp by remember(initialWhatsApp) { mutableStateOf(initialWhatsApp) }
    var shippingAddress by remember(initialShippingAddress) { mutableStateOf(initialShippingAddress) }
    var city by remember(initialCity) { mutableStateOf(initialCity) }
    var stateName by remember(initialState) { mutableStateOf(initialState) }
    var pinCode by remember(initialPinCode) { mutableStateOf(initialPinCode) }
    var specialty by remember { mutableStateOf("") }
    var bio by remember { mutableStateOf("") }
    var showErrors by remember { mutableStateOf(false) }

    val nameError = com.example.domain.model.OnboardingValidation.validateFullName(name)
    val whatsappError = com.example.domain.model.OnboardingValidation.validateWhatsAppNumber(whatsapp)
    val addressError = com.example.domain.model.OnboardingValidation.validateShippingAddress(shippingAddress)
    val cityError = com.example.domain.model.OnboardingValidation.validateCity(city)
    val stateError = com.example.domain.model.OnboardingValidation.validateState(stateName)
    val pinError = com.example.domain.model.OnboardingValidation.validatePinCode(pinCode)
    val isFormValid = nameError == null && whatsappError == null && addressError == null &&
        cityError == null && stateError == null && pinError == null

    val s = LocalAppStrings.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmIvory)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
    ) {
        KalakrutiTopBar(
            title = if (selectedRole == UserRole.SELLER) s.onboardingSellerTitle else s.onboardingBuyerTitle,
            subtitle = "Required to continue • Step 2 of 2",
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Complete your Kalakriti profile",
                style = MaterialTheme.typography.headlineMedium,
                color = DarkBrown
            )
            Text(
                text = "Your WhatsApp number and full shipping address are required to place or fulfill direct orders.",
                style = MaterialTheme.typography.bodySmall,
                color = MutedBrown
            )

            // Account type toggle inside onboarding so users can confirm/adjust role before saving.
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                UserRole.entries.forEach { option ->
                    val isSelected = selectedRole == option
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) DeepMaroon else CardSurface,
                        border = BorderStroke(1.dp, if (isSelected) DeepMaroon else HairlineBorder),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { selectedRole = option }
                            .testTag("onboarding_role_${option.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(
                                    if (option == UserRole.SELLER) R.string.onboarding_role_seller
                                    else R.string.onboarding_role_buyer
                                ),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isSelected) Color.White else DarkBrown,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.onboarding_full_name_label)) },
                isError = showErrors && nameError != null,
                supportingText = if (showErrors && nameError != null) {
                    { Text(nameError, color = HeritageError) }
                } else null,
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_name_input"),
                shape = RoundedCornerShape(12.dp),
                colors = heritageTextFieldColors()
            )
            OutlinedTextField(
                value = whatsapp,
                onValueChange = { whatsapp = it.filter { ch -> ch.isDigit() || ch == '+' || ch == ' ' || ch == '-' } },
                label = { Text(stringResource(R.string.onboarding_whatsapp_label)) },
                placeholder = { Text(stringResource(R.string.onboarding_whatsapp_placeholder)) },
                isError = showErrors && whatsappError != null,
                supportingText = {
                    if (showErrors && whatsappError != null) {
                        Text(whatsappError, color = HeritageError)
                    } else {
                        Text(
                            stringResource(
                                if (selectedRole == UserRole.SELLER) R.string.onboarding_whatsapp_helper_seller
                                else R.string.onboarding_whatsapp_helper_buyer
                            ),
                            color = MutedBrown
                        )
                    }
                },
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Phone
                ),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_whatsapp_input"),
                shape = RoundedCornerShape(12.dp),
                colors = heritageTextFieldColors()
            )
            OutlinedTextField(
                value = shippingAddress,
                onValueChange = { shippingAddress = it },
                label = { Text(stringResource(R.string.onboarding_shipping_address_label)) },
                placeholder = { Text(stringResource(R.string.onboarding_shipping_address_placeholder)) },
                isError = showErrors && addressError != null,
                supportingText = if (showErrors && addressError != null) {
                    { Text(addressError, color = HeritageError) }
                } else null,
                minLines = 2,
                maxLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_address_input"),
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
                    label = { Text(stringResource(R.string.onboarding_city_label)) },
                    isError = showErrors && cityError != null,
                    supportingText = if (showErrors && cityError != null) {
                        { Text(cityError, color = HeritageError) }
                    } else null,
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("onboarding_city_input"),
                    shape = RoundedCornerShape(12.dp),
                    colors = heritageTextFieldColors()
                )
                OutlinedTextField(
                    value = stateName,
                    onValueChange = { stateName = it },
                    label = { Text(stringResource(R.string.onboarding_state_label)) },
                    isError = showErrors && stateError != null,
                    supportingText = if (showErrors && stateError != null) {
                        { Text(stateError, color = HeritageError) }
                    } else null,
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("onboarding_state_input"),
                    shape = RoundedCornerShape(12.dp),
                    colors = heritageTextFieldColors()
                )
            }
            OutlinedTextField(
                value = pinCode,
                onValueChange = { pinCode = it.filter(Char::isDigit).take(6) },
                label = { Text("PIN code *") },
                placeholder = { Text("e.g. 302001") },
                isError = showErrors && pinError != null,
                supportingText = if (showErrors && pinError != null) {
                    { Text(pinError, color = HeritageError) }
                } else null,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                ),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_pin_input"),
                shape = RoundedCornerShape(12.dp),
                colors = heritageTextFieldColors()
            )
            if (selectedRole == UserRole.SELLER) {
                OutlinedTextField(
                    value = specialty,
                    onValueChange = { specialty = it },
                    label = { Text("Craft specialty (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = heritageTextFieldColors()
                )
                OutlinedTextField(
                    value = bio,
                    onValueChange = { bio = it },
                    label = { Text("Studio story (optional)") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = heritageTextFieldColors()
                )
            }

            Spacer(Modifier.height(6.dp))
            PrimaryHeritageButton(
                text = if (isBusy) "Saving profile..." else {
                    if (selectedRole == UserRole.SELLER) s.onboardingSellerCta else s.onboardingBuyerCta
                },
                enabled = !isBusy,
                onClick = {
                    showErrors = true
                    if (isFormValid) {
                        onFinish(
                            selectedRole,
                            name.trim(),
                            whatsapp.trim(),
                            shippingAddress.trim(),
                            city.trim(),
                            stateName.trim(),
                            pinCode.trim(),
                            specialty.trim(),
                            bio.trim()
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                testTag = "onboarding_finish_button"
            )
            androidx.compose.material3.TextButton(
                onClick = onSignOut,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .testTag("onboarding_switch_account_button")
            ) {
                Text("Sign out & switch Google account", color = MutedBrown)
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
fun heritageTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = DeepMaroon,
    unfocusedBorderColor = SubtleCardBorder,
    focusedLabelColor = DeepMaroon,
    unfocusedLabelColor = MutedBrown,
    focusedContainerColor = FrostedCardSurface,
    unfocusedContainerColor = FrostedCardSurface,
    cursorColor = DeepMaroon
)
