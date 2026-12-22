package com.example.ui.screens.seller

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.ui.res.stringResource
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Rotate90DegreesCcw
import androidx.compose.material.icons.outlined.Rotate90DegreesCw
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.CraftCategory
import com.example.domain.model.ImageEnhancementPreset
import com.example.domain.model.ProductDraft
import com.example.domain.model.ProductStatus
import com.example.domain.model.WhatsAppOrderFormatter
import com.example.ui.components.AiBadge
import com.example.ui.components.GlassIconBadge
import com.example.ui.components.KalakrutiTopBar
import com.example.ui.components.PrimaryHeritageButton
import com.example.ui.components.ProductImageView
import com.example.ui.components.ProductStatusBadge
import com.example.ui.components.SecondaryHeritageButton
import com.example.ui.components.formatInr
import com.example.ui.components.tactileClickable
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.screens.auth.heritageTextFieldColors
import com.example.ui.theme.AiBlushTint
import com.example.ui.theme.AiGoldTint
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
import com.example.ui.theme.HeritageErrorBg
import com.example.ui.theme.HeritageGreen
import com.example.ui.theme.HeritageGreenBg
import com.example.ui.theme.MutedBrown
import com.example.ui.theme.SandBeige
import com.example.ui.theme.StudioMistBottom
import com.example.ui.theme.StudioMistTop
import com.example.ui.theme.SubtleCardBorder
import com.example.ui.theme.WarmIvory
import com.example.ui.viewmodel.AiCatalogUiState

@Composable
fun AddProductChooserScreen(
    onStartAi: () -> Unit,
    onStartManual: () -> Unit
) {
    val s = LocalAppStrings.current
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(StudioMistTop, WarmIvory, StudioMistBottom)
                )
            )
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(
                start = 20.dp,
                end = 20.dp,
                top = 20.dp,
                bottom = 104.dp + navBarBottom
            ),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Luminous AI Studio header (Reference 2 aesthetic)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.linearGradient(listOf(DeepMaroon, AntiqueGold))
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = "AI Product Studio",
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }
            Text(
                text = s.addCraftTitle,
                style = MaterialTheme.typography.displaySmall,
                color = DarkBrown
            )
            Text(
                text = s.addCraftSubtitle,
                style = MaterialTheme.typography.bodyLarge,
                color = MutedBrown
            )
        }

        // Option A: AI Product Studio card (crisp white luminous tint)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .tactileClickable(pressedScale = 0.97f, onClick = onStartAi)
                .testTag("chooser_ai_card"),
            shape = RoundedCornerShape(26.dp),
            color = CardSurface,
            border = BorderStroke(1.2.dp, AntiqueGold.copy(alpha = 0.42f)),
            shadowElevation = 4.dp
        ) {
            Column(
                modifier = Modifier
                    .background(
                        Brush.verticalGradient(listOf(AiBlushTint, CardSurface))
                    )
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = CardSurface,
                        border = BorderStroke(1.dp, HairlineBorder),
                        modifier = Modifier.size(46.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = DeepMaroon,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = DeepMaroon
                    ) {
                        Text(
                            text = "AI STUDIO",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                        )
                    }
                }
                Text(
                    text = s.aiCardTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    color = DarkBrown
                )
                Text(
                    text = s.aiCardBody,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedBrown
                )
                PrimaryHeritageButton(
                    text = s.startAiCataloguing,
                    icon = Icons.Rounded.AutoAwesome,
                    onClick = onStartAi,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Option B: Manual Creation card
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .tactileClickable(pressedScale = 0.97f, onClick = onStartManual)
                .testTag("chooser_manual_card"),
            shape = RoundedCornerShape(24.dp),
            color = CardSurface,
            border = BorderStroke(1.dp, HairlineBorder),
            shadowElevation = 2.dp
        ) {
            Column(
                modifier = Modifier
                    .background(
                        Brush.verticalGradient(listOf(AiGoldTint.copy(alpha = 0.65f), CardSurface))
                    )
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = CardSurface,
                    border = BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier.size(46.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.EditNote,
                            contentDescription = null,
                            tint = DeepMaroon,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Text(
                    text = s.manualCardTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    color = DarkBrown
                )
                Text(
                    text = s.manualCardBody,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedBrown
                )
                SecondaryHeritageButton(
                    text = s.openManualForm,
                    onClick = onStartManual,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "chooser_manual_button"
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = SandBeige.copy(alpha = 0.65f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = s.photoReminder,
                style = MaterialTheme.typography.bodySmall,
                color = DarkBrown,
                modifier = Modifier.padding(14.dp)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiProductWorkflowScreen(
    draft: ProductDraft,
    step: Int,
    aiState: AiCatalogUiState,
    onBack: () -> Unit,
    onSetStep: (Int) -> Unit,
    onImageUriPicked: (Uri) -> Unit,
    onBitmapCaptured: (android.graphics.Bitmap) -> Unit,
    onSampleSelected: (Int) -> Unit,
    onPresetSelected: (ImageEnhancementPreset) -> Unit,
    onGenerateWithAi: (String) -> Unit,
    onUpdateDraft: (
        title: String,
        category: CraftCategory,
        description: String,
        tagsText: String?,
        priceText: String,
        quantityText: String,
        materialsNote: String,
        status: ProductStatus
    ) -> Unit,
    onPreview: () -> Unit,
    onRotatePrimaryImage: (Int) -> Unit = {},
    onEditPrimaryImage: () -> Unit = {},
    onShowMessage: (String) -> Unit = {}
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    BackHandler {
        if (step > 1) onSetStep(step - 1) else onBack()
    }

    var artisanNotes by remember { mutableStateOf("") }
    var tagsInput by remember(draft.tags) { mutableStateOf(draft.tags.joinToString(", ")) }
    var showOriginalPreview by remember(draft.enhancementPreset) { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onImageUriPicked(uri)
    }
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) onBitmapCaptured(bitmap)
    }
    val launchCameraSafely = {
        try {
            cameraLauncher.launch(null)
        } catch (e: SecurityException) {
            onShowMessage("Camera permission is required to take a photo. Please allow it or pick from your gallery.")
        } catch (e: ActivityNotFoundException) {
            onShowMessage("No camera app found on this device. Please choose a photo from your gallery.")
        }
    }
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCameraSafely()
        } else {
            onShowMessage("Camera permission denied. You can still upload a craft photo from your gallery.")
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmIvory)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
    ) {
        KalakrutiTopBar(
            title = s.aiStudioTitle,
            subtitle = when (step) {
                1 -> s.aiStep1Subtitle
                2 -> s.aiStep2Subtitle
                else -> s.aiStep3Subtitle
            },
            onBack = { if (step > 1) onSetStep(step - 1) else onBack() }
        )

        // Step Progress Pill Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(1 to s.aiStep1Pill, 2 to s.aiStep2Pill, 3 to s.aiStep3Pill).forEach { (idx, label) ->
                val active = step == idx
                val done = step > idx
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSetStep(idx) },
                    shape = RoundedCornerShape(10.dp),
                    color = when {
                        active -> DeepMaroon
                        done -> HeritageGreenBg
                        else -> SandBeige
                    }
                ) {
                    Text(
                        text = "$idx. $label",
                        style = MaterialTheme.typography.labelMedium,
                        color = when {
                            active -> Color.White
                            done -> HeritageGreen
                            else -> MutedBrown
                        },
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            when (step) {
                1 -> {
                    // Photo Canvas with compact frosted empty dropzone & 90° CW/CCW rotation controls
                    val hasAiPhoto = draft.localImageUri != null || draft.previewBitmap != null || draft.fallbackImageResId != null
                    if (!hasAiPhoto) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = FrostedCardSurface,
                            border = BorderStroke(1.dp, FrostedHairline),
                            shadowElevation = 2.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(148.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .tactileClickable(pressedScale = 0.985f) {
                                    photoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                                .testTag("ai_empty_photo_dropzone")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(
                                                Color.White.copy(alpha = 0.45f),
                                                SandBeige.copy(alpha = 0.28f)
                                            )
                                        )
                                    )
                                    .padding(horizontal = 20.dp, vertical = 16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)
                            ) {
                                GlassIconBadge(
                                    icon = Icons.Outlined.AddPhotoAlternate,
                                    contentDescription = "Select craft photograph",
                                    size = 50.dp,
                                    iconSize = 24.dp,
                                    tint = DeepMaroon,
                                    containerColor = WarmIvory.copy(alpha = 0.92f),
                                    borderColor = AntiqueGold.copy(alpha = 0.35f)
                                )
                                Text(
                                    text = "Tap to upload a craft photograph",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = DarkBrown,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "Gemini drafts the title, heritage story & buyer tags",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MutedBrown,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(236.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .clickable { onEditPrimaryImage() }
                            ) {
                                ProductImageView(
                                    imageResId = draft.fallbackImageResId,
                                    imageUri = draft.localImageUri,
                                    bitmap = if (showOriginalPreview) draft.previewBitmap else (draft.enhancedBitmap ?: draft.previewBitmap),
                                    contentDescription = "Selected product photograph",
                                    modifier = Modifier.fillMaxSize()
                                )
                                EnhancementPreviewOverlayBadge(
                                    draft = draft,
                                    showOriginalPreview = showOriginalPreview,
                                    onToggleShowOriginal = { showOriginalPreview = !showOriginalPreview },
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(8.dp)
                                )
                            }

                            // Clean toolbar beneath photo — zero button clutter over the craft!
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = CardSurface,
                                border = BorderStroke(1.dp, HairlineBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        onClick = onEditPrimaryImage,
                                        shape = RoundedCornerShape(12.dp),
                                        color = DeepMaroonSoft,
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("ai_adjust_primary_photo_button")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Crop,
                                                contentDescription = "Adjust photo crop and frame",
                                                tint = DeepMaroon,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = "Adjust & Crop",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = DeepMaroon
                                            )
                                        }
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        if (draft.primaryImageRotationDeg != 0) {
                                            Text(
                                                text = "${draft.primaryImageRotationDeg}°",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MutedBrown,
                                                modifier = Modifier.padding(end = 4.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { onRotatePrimaryImage(-90) },
                                            modifier = Modifier.testTag("ai_rotate_primary_ccw_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Rotate90DegreesCcw,
                                                contentDescription = "Rotate photo 90 degrees counter-clockwise",
                                                tint = DarkBrown,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { onRotatePrimaryImage(90) },
                                            modifier = Modifier.testTag("ai_rotate_primary_cw_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Rotate90DegreesCw,
                                                contentDescription = "Rotate photo 90 degrees clockwise",
                                                tint = DarkBrown,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PrimaryHeritageButton(
                            text = s.uploadPhoto,
                            icon = Icons.Outlined.PhotoLibrary,
                            onClick = {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.weight(1f),
                            testTag = "ai_upload_photo_button"
                        )
                        SecondaryHeritageButton(
                            text = s.camera,
                            icon = Icons.Outlined.CameraAlt,
                            onClick = {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.CAMERA
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    launchCameraSafely()
                                } else {
                                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                }
                            },
                            modifier = Modifier.weight(0.7f),
                            testTag = "ai_camera_button"
                        )
                    }

                    // Quick studio sample selector for effortless testing
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = s.trySamplePhoto,
                            style = MaterialTheme.typography.labelLarge,
                            color = MutedBrown
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            listOf(
                                Triple(R.drawable.img_jaipur_pottery, s.samplePottery, "Pottery"),
                                Triple(R.drawable.img_banarasi_silk, s.sampleSilk, "Silk"),
                                Triple(R.drawable.img_brass_dhokra, s.sampleBrass, "Brass Diya")
                            ).forEach { (resId, label, tagKey) ->
                                val selected = draft.fallbackImageResId == resId && draft.localImageUri == null
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onSampleSelected(resId) }
                                        .testTag("sample_photo_$tagKey"),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(
                                        if (selected) 2.dp else 1.dp,
                                        if (selected) DeepMaroon else HairlineBorder
                                    ),
                                    color = CardSurface
                                ) {
                                    Row(
                                        modifier = Modifier.padding(6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        ProductImageView(
                                            imageResId = resId,
                                            imageUri = null,
                                            contentDescription = label,
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                        )
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = DarkBrown,
                                            modifier = Modifier.padding(end = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    ImageEnhancementPanel(
                        draft = draft,
                        showOriginalPreview = showOriginalPreview,
                        onToggleShowOriginal = { showOriginalPreview = !showOriginalPreview },
                        onPresetSelected = { preset ->
                            showOriginalPreview = false
                            onPresetSelected(preset)
                        }
                    )

                    OutlinedTextField(
                        value = artisanNotes,
                        onValueChange = { artisanNotes = it },
                        label = { Text(s.artisanNoteLabel) },
                        placeholder = { Text(s.artisanNotePlaceholder) },
                        minLines = 2,
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_artisan_notes_input"),
                        shape = RoundedCornerShape(12.dp),
                        colors = heritageTextFieldColors()
                    )

                    PrimaryHeritageButton(
                        text = s.generateWithAiCta,
                        icon = Icons.Rounded.AutoAwesome,
                        onClick = { onGenerateWithAi(artisanNotes) },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "ai_generate_button"
                    )
                    SecondaryHeritageButton(
                        text = s.skipAiCta,
                        onClick = { onSetStep(2) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                2 -> {
                    when (aiState) {
                        is AiCatalogUiState.Loading -> {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = CardSurface,
                                border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    CircularProgressIndicator(color = DeepMaroon)
                                    Text(
                                        text = s.aiAnalyzingTitle,
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = DarkBrown,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = s.aiAnalyzingBody,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MutedBrown,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                        is AiCatalogUiState.Error -> {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = HeritageErrorBg,
                                border = BorderStroke(1.dp, HeritageError.copy(alpha = 0.4f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = s.aiErrorTitle,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = HeritageError
                                    )
                                    Text(
                                        text = aiState.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = DarkBrown
                                    )
                                    SecondaryHeritageButton(
                                        text = s.retryAiAnalysis,
                                        icon = Icons.Outlined.Refresh,
                                        onClick = { onGenerateWithAi(artisanNotes) },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                        is AiCatalogUiState.Success -> {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = HeritageGreenBg,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = HeritageGreen)
                                    Text(
                                        text = s.aiSuccessBanner,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = DarkBrown
                                    )
                                }
                            }
                        }
                        is AiCatalogUiState.Idle -> Unit
                    }

                    // Editable AI-generated fields
                    OutlinedTextField(
                        value = draft.title,
                        onValueChange = {
                            onUpdateDraft(it, draft.category, draft.description, null, draft.priceText, draft.quantityText, draft.materialsNote, draft.status)
                        },
                        label = { Text(s.productNameLabel) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_review_title_input"),
                        shape = RoundedCornerShape(12.dp),
                        colors = heritageTextFieldColors()
                    )

                    CategoryChipPicker(
                        selected = draft.category,
                        onSelect = {
                            onUpdateDraft(draft.title, it, draft.description, null, draft.priceText, draft.quantityText, draft.materialsNote, draft.status)
                        }
                    )

                    OutlinedTextField(
                        value = draft.description,
                        onValueChange = {
                            onUpdateDraft(draft.title, draft.category, it, null, draft.priceText, draft.quantityText, draft.materialsNote, draft.status)
                        },
                        label = { Text(s.productDescLabel) },
                        minLines = 4,
                        maxLines = 6,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_review_desc_input"),
                        shape = RoundedCornerShape(12.dp),
                        colors = heritageTextFieldColors()
                    )

                    OutlinedTextField(
                        value = tagsInput,
                        onValueChange = {
                            tagsInput = it
                            onUpdateDraft(draft.title, draft.category, draft.description, it, draft.priceText, draft.quantityText, draft.materialsNote, draft.status)
                        },
                        label = { Text(s.searchTagsLabel) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = heritageTextFieldColors()
                    )

                    PrimaryHeritageButton(
                        text = s.continueToPriceQty,
                        onClick = { onSetStep(3) },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "ai_to_step3_button"
                    )
                    Spacer(modifier = Modifier.height(28.dp))
                }

                else -> {
                    val hasAiPrice = draft.aiSuggestedPriceInr != null && draft.aiSuggestedPriceInr > 0.0
                    if (hasAiPrice) {
                        val suggested = draft.aiSuggestedPriceInr ?: 0.0
                        val rangeMin = draft.aiPriceRangeMinInr
                        val rangeMax = draft.aiPriceRangeMaxInr
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = CardSurface,
                            border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.65f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ai_pricing_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            tint = AntiqueGoldDark,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = stringResource(R.string.ai_pricing_card_title),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = DeepMaroon,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    if (rangeMin != null && rangeMax != null && rangeMax >= rangeMin) {
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = AntiqueGoldLight.copy(alpha = 0.85f),
                                            border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.45f))
                                        ) {
                                            Text(
                                                text = stringResource(
                                                    R.string.ai_pricing_range_format,
                                                    WhatsAppOrderFormatter.formatRupees(rangeMin),
                                                    WhatsAppOrderFormatter.formatRupees(rangeMax)
                                                ),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = DarkBrown,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = WhatsAppOrderFormatter.formatRupees(suggested),
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = DarkBrown,
                                        fontWeight = FontWeight.Bold
                                    )
                                    FilterChip(
                                        selected = draft.priceText == suggested.toLong().toString(),
                                        onClick = {
                                            onUpdateDraft(
                                                draft.title,
                                                draft.category,
                                                draft.description,
                                                null,
                                                suggested.toLong().toString(),
                                                draft.quantityText,
                                                draft.materialsNote,
                                                draft.status
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = if (draft.priceText == suggested.toLong().toString()) "Using AI Price" else "Use Suggested"
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = DeepMaroon,
                                            selectedLabelColor = Color.White
                                        ),
                                        modifier = Modifier.testTag("use_ai_price_chip")
                                    )
                                }

                                if (draft.aiPricingExplanation.isNotBlank()) {
                                    Text(
                                        text = draft.aiPricingExplanation,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MutedBrown
                                    )
                                }
                                Text(
                                    text = "Indicative estimate based only on visible photo traits and your notes — you control the final price.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = DeepMaroon
                                )
                            }
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = AntiqueGoldLight.copy(alpha = 0.7f),
                            border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = s.priceControlNotice,
                                style = MaterialTheme.typography.bodySmall,
                                color = DarkBrown,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = draft.quantityText,
                        onValueChange = {
                            if (it.all { ch -> ch.isDigit() }) {
                                onUpdateDraft(draft.title, draft.category, draft.description, null, draft.priceText, it, draft.materialsNote, draft.status)
                            }
                        },
                        label = { Text("${s.availableQtyLabel} (Required)") },
                        supportingText = {
                            Text(
                                text = "Enter how many handmade units are ready to sell.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedBrown
                            )
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_qty_input"),
                        shape = RoundedCornerShape(12.dp),
                        colors = heritageTextFieldColors()
                    )

                    OutlinedTextField(
                        value = draft.priceText,
                        onValueChange = {
                            if (it.all { ch -> ch.isDigit() || ch == '.' }) {
                                onUpdateDraft(draft.title, draft.category, draft.description, null, it, draft.quantityText, draft.materialsNote, draft.status)
                            }
                        },
                        label = { Text(if (hasAiPrice) "Confirm or Edit Selling Price (INR)" else s.sellingPriceLabel) },
                        prefix = { Text("₹ ", fontWeight = FontWeight.Bold, color = DeepMaroon) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_price_input"),
                        shape = RoundedCornerShape(12.dp),
                        colors = heritageTextFieldColors()
                    )

                    OutlinedTextField(
                        value = draft.materialsNote,
                        onValueChange = {
                            onUpdateDraft(draft.title, draft.category, draft.description, null, draft.priceText, draft.quantityText, it, draft.status)
                        },
                        label = { Text(s.materialsCareLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = heritageTextFieldColors()
                    )

                    PrimaryHeritageButton(
                        text = s.previewCompleteListing,
                        onClick = onPreview,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "ai_preview_button"
                    )
                    Spacer(modifier = Modifier.height(36.dp))
                }
            }
        }
    }
}

@Composable
fun ManualProductFormScreen(
    isEditing: Boolean,
    draft: ProductDraft,
    onBack: () -> Unit,
    onImageUriPicked: (Uri) -> Unit,
    onSampleSelected: (Int) -> Unit,
    onUpdateDraft: (
        title: String,
        category: CraftCategory,
        description: String,
        tagsText: String?,
        priceText: String,
        quantityText: String,
        materialsNote: String,
        status: ProductStatus
    ) -> Unit,
    onPreview: () -> Unit,
    onAddAdditionalImage: (Uri) -> Unit = {},
    onRemoveAdditionalImage: (String) -> Unit = {},
    onRotatePrimaryImage: (Int) -> Unit = {},
    onRotateAdditionalImage: (String, Int) -> Unit = { _, _ -> },
    onEditPrimaryImage: () -> Unit = {},
    onEditAdditionalImage: (String) -> Unit = {},
    onPresetSelected: (ImageEnhancementPreset) -> Unit = {}
) {
    val s = LocalAppStrings.current
    BackHandler(onBack = onBack)
    var tagsInput by remember(draft.tags) { mutableStateOf(draft.tags.joinToString(", ")) }
    var showOriginalPreview by remember(draft.enhancementPreset) { mutableStateOf(false) }
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) onImageUriPicked(uri) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmIvory)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
    ) {
        KalakrutiTopBar(
            title = if (isEditing) s.editProductTitle else s.newProductTitle,
            subtitle = if (isEditing) s.editProductSubtitle else s.newProductSubtitle,
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            val hasPrimaryPhoto = draft.localImageUri != null || draft.previewBitmap != null || draft.fallbackImageResId != null
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
            ) {
                ProductImageView(
                    imageResId = draft.fallbackImageResId,
                    imageUri = draft.localImageUri,
                    bitmap = if (showOriginalPreview) draft.previewBitmap else (draft.enhancedBitmap ?: draft.previewBitmap),
                    contentDescription = s.changePhoto,
                    modifier = Modifier.fillMaxSize()
                )
                if (hasPrimaryPhoto) {
                    EnhancementPreviewOverlayBadge(
                        draft = draft,
                        showOriginalPreview = showOriginalPreview,
                        onToggleShowOriginal = { showOriginalPreview = !showOriginalPreview },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                    )
                }
                if (draft.primaryImageRotationDeg != 0 && hasPrimaryPhoto) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = DarkBrown.copy(alpha = 0.78f),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp)
                    ) {
                        Text(
                            text = "${draft.primaryImageRotationDeg}°",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (hasPrimaryPhoto) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = DarkBrown.copy(alpha = 0.80f),
                                border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onEditPrimaryImage() }
                                    .testTag("manual_adjust_primary_photo_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Crop,
                                        contentDescription = "Adjust photo crop and frame",
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Adjust",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onRotatePrimaryImage(-90) },
                                modifier = Modifier.testTag("rotate_primary_ccw_button")
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = DarkBrown.copy(alpha = 0.78f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Rotate90DegreesCcw,
                                        contentDescription = "Rotate photo 90 degrees counter-clockwise",
                                        tint = Color.White,
                                        modifier = Modifier
                                            .padding(7.dp)
                                            .size(18.dp)
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onRotatePrimaryImage(90) },
                                modifier = Modifier.testTag("rotate_primary_cw_button")
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = DarkBrown.copy(alpha = 0.78f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Rotate90DegreesCw,
                                        contentDescription = "Rotate photo 90 degrees clockwise",
                                        tint = Color.White,
                                        modifier = Modifier
                                            .padding(7.dp)
                                            .size(18.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        Spacer(Modifier.width(1.dp))
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = DarkBrown.copy(alpha = 0.78f),
                        modifier = Modifier
                            .padding(end = 4.dp)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                            .testTag("change_primary_photo_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Outlined.AddPhotoAlternate,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(s.changePhoto, style = MaterialTheme.typography.labelSmall, color = Color.White)
                        }
                    }
                }
            }

            if (draft.localImageUri == null && draft.fallbackImageResId == null) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    listOf(
                        R.drawable.img_jaipur_pottery to s.samplePottery,
                        R.drawable.img_banarasi_silk to s.sampleSilk,
                        R.drawable.img_brass_dhokra to s.sampleBrass
                    ).forEach { (resId, label) ->
                        FilterChip(
                            selected = false,
                            onClick = { onSampleSelected(resId) },
                            label = { Text(label) }
                        )
                    }
                }
            }

            SellerGalleryEditor(
                additionalImageUris = draft.additionalImageUris,
                additionalImageRotations = draft.additionalImageRotations,
                onAddImage = onAddAdditionalImage,
                onRemoveImage = onRemoveAdditionalImage,
                onRotateImage = onRotateAdditionalImage,
                onEditImage = onEditAdditionalImage
            )

            if (hasPrimaryPhoto) {
                ImageEnhancementPanel(
                    draft = draft,
                    showOriginalPreview = showOriginalPreview,
                    onToggleShowOriginal = { showOriginalPreview = !showOriginalPreview },
                    onPresetSelected = { preset ->
                        showOriginalPreview = false
                        onPresetSelected(preset)
                    }
                )
            }

            OutlinedTextField(
                value = draft.title,
                onValueChange = {
                    onUpdateDraft(it, draft.category, draft.description, null, draft.priceText, draft.quantityText, draft.materialsNote, draft.status)
                },
                label = { Text(s.productNameLabel) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("manual_title_input"),
                shape = RoundedCornerShape(12.dp),
                colors = heritageTextFieldColors()
            )

            CategoryChipPicker(
                selected = draft.category,
                onSelect = {
                    onUpdateDraft(draft.title, it, draft.description, null, draft.priceText, draft.quantityText, draft.materialsNote, draft.status)
                }
            )

            OutlinedTextField(
                value = draft.description,
                onValueChange = {
                    onUpdateDraft(draft.title, draft.category, it, null, draft.priceText, draft.quantityText, draft.materialsNote, draft.status)
                },
                label = { Text(s.descriptionLabel) },
                minLines = 3,
                maxLines = 5,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("manual_desc_input"),
                shape = RoundedCornerShape(12.dp),
                colors = heritageTextFieldColors()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = draft.priceText,
                    onValueChange = {
                        if (it.all { ch -> ch.isDigit() || ch == '.' }) {
                            onUpdateDraft(draft.title, draft.category, draft.description, null, it, draft.quantityText, draft.materialsNote, draft.status)
                        }
                    },
                    label = { Text(s.priceShortLabel) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("manual_price_input"),
                    shape = RoundedCornerShape(12.dp),
                    colors = heritageTextFieldColors()
                )
                OutlinedTextField(
                    value = draft.quantityText,
                    onValueChange = {
                        if (it.all { ch -> ch.isDigit() }) {
                            onUpdateDraft(draft.title, draft.category, draft.description, null, draft.priceText, it, draft.materialsNote, draft.status)
                        }
                    },
                    label = { Text(s.quantityLabel) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("manual_qty_input"),
                    shape = RoundedCornerShape(12.dp),
                    colors = heritageTextFieldColors()
                )
            }

            OutlinedTextField(
                value = tagsInput,
                onValueChange = {
                    tagsInput = it
                    onUpdateDraft(draft.title, draft.category, draft.description, it, draft.priceText, draft.quantityText, draft.materialsNote, draft.status)
                },
                label = { Text(s.searchTagsLabel) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = heritageTextFieldColors()
            )

            PrimaryHeritageButton(
                text = s.previewListingTitle,
                onClick = onPreview,
                modifier = Modifier.fillMaxWidth(),
                testTag = "manual_preview_button"
            )
            Spacer(modifier = Modifier.height(36.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryChipPicker(
    selected: CraftCategory,
    onSelect: (CraftCategory) -> Unit
) {
    val s = LocalAppStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = s.categoryLabel,
            style = MaterialTheme.typography.labelLarge,
            color = DarkBrown
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CraftCategory.entries.forEach { cat ->
                FilterChip(
                    selected = selected == cat,
                    onClick = { onSelect(cat) },
                    label = { Text(s.categoryName(cat), style = MaterialTheme.typography.labelMedium) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = DeepMaroonSoft,
                        selectedLabelColor = DeepMaroon
                    )
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProductPreviewScreen(
    draft: ProductDraft,
    sellerName: String,
    sellerLocation: String,
    isPublishing: Boolean,
    onBack: () -> Unit,
    onPublish: () -> Unit,
    onSaveDraft: () -> Unit
) {
    val s = LocalAppStrings.current
    BackHandler(onBack = onBack)
    val price = draft.priceText.toDoubleOrNull() ?: 0.0
    val qty = draft.quantityText.toIntOrNull() ?: 0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmIvory)
            .navigationBarsPadding()
    ) {
        KalakrutiTopBar(
            title = s.previewListingTitle,
            subtitle = s.previewListingSubtitle,
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = CardSurface,
                border = BorderStroke(1.dp, HairlineBorder)
            ) {
                Column {
                    ProductImageView(
                        imageResId = draft.fallbackImageResId,
                        imageUri = draft.localImageUri,
                        bitmap = draft.enhancedBitmap ?: draft.previewBitmap,
                        contentDescription = draft.title,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(250.dp)
                            .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                    )
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ProductStatusBadge(ProductStatus.PUBLISHED)
                            if (draft.createdWithAi) AiBadge(s.aiBadgeAssisted)
                        }
                        Text(
                            text = draft.title.ifBlank { s.untitledCraft },
                            style = MaterialTheme.typography.headlineMedium,
                            color = DarkBrown
                        )
                        Text(
                            text = "${s.categoryName(draft.category)} • $sellerLocation",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedBrown
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = formatInr(price),
                                style = MaterialTheme.typography.headlineMedium,
                                color = DeepMaroon,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "$qty ${s.availableSuffix}",
                                style = MaterialTheme.typography.labelLarge,
                                color = HeritageGreen
                            )
                        }
                        Text(
                            text = draft.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = DarkBrown
                        )
                        if (draft.tags.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                draft.tags.forEach { tag ->
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = SandBeige
                                    ) {
                                        Text(
                                            text = "#$tag",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = DarkBrown,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                        Text(
                            text = s.craftedBy(sellerName),
                            style = MaterialTheme.typography.labelMedium,
                            color = MutedBrown
                        )
                    }
                }
            }

            PrimaryHeritageButton(
                text = if (isPublishing) s.publishing else s.confirmPublish,
                enabled = !isPublishing,
                onClick = onPublish,
                modifier = Modifier.fillMaxWidth(),
                testTag = "preview_publish_button"
            )
            SecondaryHeritageButton(
                text = s.saveAsDraft,
                enabled = !isPublishing,
                onClick = onSaveDraft,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun PublishSuccessScreen(
    productTitle: String,
    onBackToInventory: () -> Unit,
    onOpenProductDetail: () -> Unit
) {
    val s = LocalAppStrings.current
    BackHandler(onBack = onBackToInventory)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmIvory)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(88.dp)
                .clip(CircleShape)
                .background(HeritageGreenBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = s.statusPublished,
                tint = HeritageGreen,
                modifier = Modifier.size(48.dp)
            )
        }
        Spacer(Modifier.height(20.dp))
        Text(
            text = s.listingPublishedTitle,
            style = MaterialTheme.typography.displaySmall,
            color = DarkBrown,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = s.listingPublishedBody(productTitle),
            style = MaterialTheme.typography.bodyLarge,
            color = MutedBrown,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(28.dp))
        PrimaryHeritageButton(
            text = s.viewProductListing,
            onClick = onOpenProductDetail,
            modifier = Modifier.fillMaxWidth(),
            testTag = "publish_success_view_button"
        )
        Spacer(Modifier.height(10.dp))
        SecondaryHeritageButton(
            text = s.goToMyProducts,
            onClick = onBackToInventory,
            modifier = Modifier.fillMaxWidth(),
            testTag = "publish_success_inventory_button"
        )
    }
}
