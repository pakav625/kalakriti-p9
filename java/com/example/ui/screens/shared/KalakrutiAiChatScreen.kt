package com.example.ui.screens.shared

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.border
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedContent
import coil.compose.AsyncImage
import com.example.domain.model.AiChatMessage
import com.example.domain.model.AiMessageRole
import com.example.domain.model.AppLanguage
import com.example.ui.components.GlassIconBadge
import com.example.ui.components.VoiceCaptureUiState
import com.example.ui.components.VoiceListeningComposerBar
import com.example.ui.components.VoiceMicTrailingIcon
import com.example.ui.components.rememberVoiceMessageController
import com.example.ui.components.tactileClickable
import com.example.ui.screens.auth.heritageTextFieldColors
import com.example.ui.theme.AiBlushTint
import com.example.ui.theme.AiGoldTint
import com.example.ui.theme.AiSageTint
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.AntiqueGoldDark
import com.example.ui.theme.AntiqueGoldLight
import com.example.ui.theme.CardSurface
import com.example.ui.theme.ChatComposerSurface
import com.example.ui.theme.ChatOutgoingBorder
import com.example.ui.theme.ChatOutgoingSurface
import com.example.ui.theme.DarkBrown
import com.example.ui.theme.DeepMaroon
import com.example.ui.theme.DeepMaroonDark
import com.example.ui.theme.DeepMaroonSoft
import com.example.ui.theme.FloatingNavBorder
import com.example.ui.theme.FloatingNavSurface
import com.example.ui.theme.FrostedCardSurface
import com.example.ui.theme.FrostedHairline
import com.example.ui.theme.FrostedIvory
import com.example.ui.theme.GlassCardBackground
import com.example.ui.theme.GlassIvory
import com.example.ui.theme.GlassMaroonPill
import com.example.ui.theme.GlassWhiteSpecular
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.HeritageError
import com.example.ui.theme.HeritageErrorBg
import com.example.ui.theme.HeritageGreen
import com.example.ui.theme.MutedBrown
import com.example.ui.theme.SandBeige
import com.example.ui.theme.StudioMistBottom
import com.example.ui.theme.StudioMistTop
import com.example.ui.theme.SubtleCardBorder
import com.example.ui.theme.WarmIvory
import com.example.ui.util.ChatImageHelper
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Sell

private val STARTER_PROMPTS = listOf(
    "Suggest new craft concepts & traditional Indian colour palettes",
    "Help me write a buyer-ready product description, category & tags",
    "What pricing factors should I weigh for a handmade piece in INR?",
    "Recommend finishing, materials, or presentation improvements"
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun KalakrutiAiChatScreen(
    messages: List<AiChatMessage>,
    isGenerating: Boolean,
    streamingText: String,
    errorMessage: String?,
    appLanguage: AppLanguage = AppLanguage.ENGLISH,
    onTranscribeVoiceAudio: (suspend (ByteArray, String) -> Result<String>)? = null,
    onBack: () -> Unit,
    onSendMessage: (text: String, imageUri: String?, imageMimeType: String?) -> Unit,
    onRetryLast: () -> Unit,
    onClearConversation: () -> Unit,
    onShowToast: (String) -> Unit,
    showBackButton: Boolean = true,
    bottomBarClearance: androidx.compose.ui.unit.Dp = 0.dp
) {
    if (showBackButton) {
        BackHandler(onBack = onBack)
    }

    val context = LocalContext.current
    var draftMessage by remember { mutableStateOf("") }
    var pendingImage by remember {
        mutableStateOf<ChatImageHelper.ValidationResult.Valid?>(null)
    }
    var showAttachSheet by remember { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var lightboxMessage by remember { mutableStateOf<AiChatMessage?>(null) }
    val listState = rememberLazyListState()

    val galleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            when (val res = ChatImageHelper.validateAndCacheImage(context, uri)) {
                is ChatImageHelper.ValidationResult.Valid -> pendingImage = res
                is ChatImageHelper.ValidationResult.Invalid -> onShowToast(res.errorMessage)
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { captured ->
        val uri = pendingCameraUri
        if (captured && uri != null) {
            when (val res = ChatImageHelper.validateAndCacheImage(context, uri)) {
                is ChatImageHelper.ValidationResult.Valid -> pendingImage = res
                is ChatImageHelper.ValidationResult.Invalid -> onShowToast(res.errorMessage)
            }
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val uri = ChatImageHelper.createCameraCaptureUri(context)
            pendingCameraUri = uri
            runCatching { cameraLauncher.launch(uri) }.onFailure {
                onShowToast("Unable to open camera on this device. You can still pick from gallery.")
            }
        } else {
            onShowToast("Camera permission is needed to take a photo. You can still pick from gallery.")
        }
    }

    val isImeOpen = WindowInsets.isImeVisible
    val totalItems = messages.size + (if (isGenerating) 1 else 0) + (if (!errorMessage.isNullOrBlank()) 1 else 0)

    LaunchedEffect(isImeOpen, totalItems, streamingText.length) {
        if (totalItems > 0) {
            listState.animateScrollToItem(totalItems - 1)
        }
    }

    val canSend = !isGenerating && (draftMessage.isNotBlank() || pendingImage != null)

    val voiceController = rememberVoiceMessageController(
        appLanguage = appLanguage,
        onTranscribeFallbackAudio = onTranscribeVoiceAudio,
        onAutoSendText = { spokenText ->
            if (!isGenerating) {
                val combined = listOf(draftMessage.trim(), spokenText.trim())
                    .filter { it.isNotBlank() }
                    .joinToString(" ")
                if (combined.isNotBlank()) {
                    onSendMessage(
                        combined,
                        pendingImage?.localUri,
                        pendingImage?.mimeType
                    )
                    draftMessage = ""
                    pendingImage = null
                }
            }
        },
        onToast = onShowToast
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(StudioMistTop, WarmIvory, StudioMistBottom)
                )
            )
    ) {
        KalakrutiAiHeader(
            isGenerating = isGenerating,
            hasHistory = messages.isNotEmpty(),
            showBackButton = showBackButton,
            onBack = onBack,
            onRequestClear = { showClearDialog = true }
        )

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            if (messages.isEmpty() && !isGenerating) {
                item(key = "ai_welcome_panel") {
                    KalakrutiAiWelcomePanel(
                        onSelectPrompt = { starter ->
                            if (!isGenerating) {
                                onSendMessage(starter, null, null)
                            }
                        }
                    )
                }
            }

            itemsIndexed(messages, key = { _, it -> it.id }) { index, msg ->
                val prevRole = messages.getOrNull(index - 1)?.role
                val nextRole = messages.getOrNull(index + 1)?.role
                val sameRoleAsPrev = prevRole == msg.role
                val sameRoleAsNext = nextRole == msg.role
                val topGap = when {
                    index == 0 -> 0.dp
                    sameRoleAsPrev -> 4.dp
                    else -> 14.dp
                }
                Box(modifier = Modifier.padding(top = topGap)) {
                    AiChatMessageBubble(
                        message = msg,
                        sameRoleAsPrev = sameRoleAsPrev,
                        sameRoleAsNext = sameRoleAsNext,
                        onImageClick = { lightboxMessage = msg }
                    )
                }
            }

            if (isGenerating) {
                item(key = "ai_generating_bubble") {
                    Box(modifier = Modifier.padding(top = if (messages.isNotEmpty()) 14.dp else 0.dp)) {
                        AiStreamingBubble(streamingText = streamingText)
                    }
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                item(key = "ai_error_banner") {
                    Box(modifier = Modifier.padding(top = 12.dp)) {
                        AiErrorRetryCard(
                            message = errorMessage,
                            onRetry = onRetryLast
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(
                    start = 14.dp,
                    end = 14.dp,
                    top = 10.dp,
                    bottom = 10.dp + if (isImeOpen) 0.dp else bottomBarClearance
                )
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = CardSurface,
                border = BorderStroke(1.dp, HairlineBorder),
                shadowElevation = 6.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    pendingImage?.let { staged ->
                        ChatPendingImagePreview(
                            staged = staged,
                            onRemove = { pendingImage = null }
                        )
                    }

                    AnimatedContent(
                        targetState = !isGenerating && voiceController.uiState !is VoiceCaptureUiState.Idle,
                        label = "ai_voice_composer"
                    ) { isVoiceActive ->
                        if (isVoiceActive) {
                            VoiceListeningComposerBar(
                                state = voiceController.uiState,
                                testTagPrefix = "ai",
                                onCancel = voiceController::cancel,
                                onStopAndSend = voiceController::stopAndSend
                            )
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 10.dp, top = 12.dp, bottom = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = AntiqueGold,
                                        modifier = Modifier
                                            .padding(top = 3.dp)
                                            .size(18.dp)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 28.dp)
                                    ) {
                                        if (draftMessage.isEmpty()) {
                                            Text(
                                                text = if (pendingImage != null) {
                                                    "Ask about this craft photo…"
                                                } else {
                                                    "Ask me anything…"
                                                },
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = MutedBrown,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        BasicTextField(
                                            value = draftMessage,
                                            onValueChange = { draftMessage = it },
                                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                                color = DarkBrown
                                            ),
                                            cursorBrush = SolidColor(DeepMaroon),
                                            maxLines = 4,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("ai_message_input")
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        IconButton(
                                            onClick = { showAttachSheet = true },
                                            enabled = !isGenerating,
                                            modifier = Modifier.testTag("ai_attach_image_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.PhotoLibrary,
                                                contentDescription = "Attach craft photo from gallery",
                                                tint = if (isGenerating) MutedBrown else DarkBrown,
                                                modifier = Modifier.size(21.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                val hasPerm = ContextCompat.checkSelfPermission(
                                                    context,
                                                    Manifest.permission.CAMERA
                                                ) == PackageManager.PERMISSION_GRANTED
                                                if (hasPerm) {
                                                    val uri = ChatImageHelper.createCameraCaptureUri(context)
                                                    pendingCameraUri = uri
                                                    runCatching { cameraLauncher.launch(uri) }.onFailure {
                                                        onShowToast("Unable to open camera on this device.")
                                                    }
                                                } else {
                                                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                                }
                                            },
                                            enabled = !isGenerating,
                                            modifier = Modifier.testTag("ai_camera_quick_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.CameraAlt,
                                                contentDescription = "Capture craft photo",
                                                tint = if (isGenerating) MutedBrown else DarkBrown,
                                                modifier = Modifier.size(21.dp)
                                            )
                                        }
                                        VoiceMicTrailingIcon(
                                            enabled = !isGenerating,
                                            testTag = "ai_voice_button",
                                            onClick = voiceController::onMicButtonTapped
                                        )
                                    }

                                    IconButton(
                                        onClick = {
                                            if (canSend) {
                                                onSendMessage(
                                                    draftMessage,
                                                    pendingImage?.localUri,
                                                    pendingImage?.mimeType
                                                )
                                                draftMessage = ""
                                                pendingImage = null
                                            }
                                        },
                                        enabled = canSend,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .background(if (canSend) DeepMaroon else SandBeige)
                                            .testTag("ai_send_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.Send,
                                            contentDescription = "Send message to Kalakriti AI",
                                            tint = if (canSend) Color.White else MutedBrown,
                                            modifier = Modifier.size(20.dp)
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

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = CardSurface,
            title = {
                Text(
                    text = "Clear Kalakriti AI chat?",
                    style = MaterialTheme.typography.headlineSmall,
                    color = DarkBrown
                )
            },
            text = {
                Text(
                    text = "This removes your saved conversation history with Kalakriti AI. You can always start a fresh chat afterwards.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedBrown
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearDialog = false
                        onClearConversation()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = DeepMaroon,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("ai_clear_confirm_button")
                ) {
                    Text("Clear")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showClearDialog = false },
                    modifier = Modifier.testTag("ai_clear_cancel_button")
                ) {
                    Text("Cancel", color = MutedBrown)
                }
            }
        )
    }

    if (showAttachSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAttachSheet = false },
            containerColor = WarmIvory
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Attach Craft Photo",
                    style = MaterialTheme.typography.headlineSmall,
                    color = DarkBrown
                )
                Text(
                    text = "Share a photo of your piece or work-in-progress for creative feedback, descriptions, or styling ideas.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedBrown
                )
                Spacer(Modifier.height(4.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = FrostedCardSurface,
                    border = BorderStroke(1.dp, SubtleCardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            showAttachSheet = false
                            galleryPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                        .testTag("ai_pick_gallery_option")
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PhotoLibrary,
                            contentDescription = null,
                            tint = DeepMaroon
                        )
                        Column {
                            Text("Choose from Gallery", style = MaterialTheme.typography.titleSmall, color = DarkBrown)
                            Text("Pick JPG, PNG, WEBP, or GIF", style = MaterialTheme.typography.bodySmall, color = MutedBrown)
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = FrostedCardSurface,
                    border = BorderStroke(1.dp, SubtleCardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            showAttachSheet = false
                            val hasPerm = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.CAMERA
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasPerm) {
                                val uri = ChatImageHelper.createCameraCaptureUri(context)
                                pendingCameraUri = uri
                                runCatching { cameraLauncher.launch(uri) }.onFailure {
                                    onShowToast("Unable to open camera on this device. You can still pick from gallery.")
                                }
                            } else {
                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            }
                        }
                        .testTag("ai_take_photo_option")
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CameraAlt,
                            contentDescription = null,
                            tint = DeepMaroon
                        )
                        Column {
                            Text("Take a Photo", style = MaterialTheme.typography.titleSmall, color = DarkBrown)
                            Text("Capture directly with your camera", style = MaterialTheme.typography.bodySmall, color = MutedBrown)
                        }
                    }
                }
            }
        }
    }

    lightboxMessage?.let { msg ->
        if (!msg.imageUri.isNullOrBlank()) {
            ChatImageLightboxDialog(
                imageUri = msg.imageUri,
                caption = msg.content,
                senderName = "You",
                onDismiss = { lightboxMessage = null }
            )
        }
    }
}

@Composable
private fun KalakrutiAiHeader(
    isGenerating: Boolean,
    hasHistory: Boolean,
    showBackButton: Boolean = true,
    onBack: () -> Unit,
    onRequestClear: () -> Unit
) {
    Surface(
        color = FloatingNavSurface,
        border = BorderStroke(1.dp, FrostedHairline),
        shadowElevation = 3.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.45f),
                            Color.Transparent
                        )
                    )
                )
                .statusBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (showBackButton) 8.dp else 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (showBackButton) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .testTag("ai_chat_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = DarkBrown
                        )
                    }
                }

                GlassIconBadge(
                    icon = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    size = 40.dp,
                    iconSize = 20.dp,
                    tint = AntiqueGoldDark,
                    containerColor = WarmIvory.copy(alpha = 0.92f),
                    borderColor = AntiqueGold.copy(alpha = 0.40f)
                )

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Kalakriti AI",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.1.sp
                        ),
                        color = DarkBrown,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isGenerating) "Thinking…" else "AI Assistant",
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = 0.2.sp
                        ),
                        color = if (isGenerating) DeepMaroon else MutedBrown,
                        maxLines = 1
                    )
                }

                if (hasHistory) {
                    IconButton(
                        onClick = onRequestClear,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .testTag("ai_clear_chat_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteSweep,
                            contentDescription = "Clear Kalakriti AI conversation",
                            tint = DeepMaroon
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KalakrutiAiWelcomePanel(
    onSelectPrompt: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 18.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Luminous sparkle greeting (Reference 2 aesthetic)
        Column(
            modifier = Modifier.padding(horizontal = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(DeepMaroon, AntiqueGold)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = "Kalakriti AI",
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Hi, there",
                    style = MaterialTheme.typography.displaySmall,
                    color = DarkBrown
                )
                Text(
                    text = "Tell us what your studio needs, and Kalakriti AI will handle the rest.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MutedBrown
                )
            }
        }

        // 3 Tinted Visual Quick-Action Cards (Reference 2)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val cards = listOf(
                Triple("Craft\nConcepts", Icons.Outlined.Palette, AiBlushTint to DeepMaroon),
                Triple("Write\nListing", Icons.Outlined.Description, AiGoldTint to AntiqueGoldDark),
                Triple("INR\nPricing", Icons.Outlined.Sell, AiSageTint to HeritageGreen)
            )
            cards.forEachIndexed { idx, (label, icon, colors) ->
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = CardSurface,
                    border = BorderStroke(1.dp, HairlineBorder),
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .weight(1f)
                        .height(142.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .tactileClickable(pressedScale = 0.96f) {
                            onSelectPrompt(STARTER_PROMPTS[idx])
                        }
                        .testTag("ai_starter_chip_$idx")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(colors.first, Color.White)
                                )
                            )
                            .padding(14.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                lineHeight = 20.sp
                            ),
                            color = DarkBrown
                        )
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.White.copy(alpha = 0.90f),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = label,
                                    tint = colors.second,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Photo feedback quick prompt pill
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = CardSurface,
            border = BorderStroke(1.dp, HairlineBorder),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .tactileClickable(pressedScale = 0.98f) {
                    onSelectPrompt(STARTER_PROMPTS[3])
                }
                .testTag("ai_starter_chip_3")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = AntiqueGold,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = STARTER_PROMPTS[3],
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = DarkBrown,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = DeepMaroon,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}


@Composable
private fun AiChatMessageBubble(
    message: AiChatMessage,
    sameRoleAsPrev: Boolean = false,
    sameRoleAsNext: Boolean = false,
    onImageClick: () -> Unit
) {
    val isUser = message.role == AiMessageRole.USER
    val hasImage = !message.imageUri.isNullOrBlank()
    val bubbleShape = RoundedCornerShape(
        topStart = if (!isUser && sameRoleAsPrev) 6.dp else 18.dp,
        topEnd = if (isUser && sameRoleAsPrev) 6.dp else 18.dp,
        bottomStart = when {
            isUser -> 18.dp
            sameRoleAsNext -> 6.dp
            else -> 4.dp
        },
        bottomEnd = when {
            !isUser -> 18.dp
            sameRoleAsNext -> 6.dp
            else -> 4.dp
        }
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            shape = bubbleShape,
            color = if (isUser) ChatOutgoingSurface else FrostedCardSurface,
            border = BorderStroke(
                width = 1.dp,
                color = if (isUser) ChatOutgoingBorder else FrostedHairline
            ),
            modifier = Modifier.widthIn(max = 304.dp)
        ) {
            Row(modifier = Modifier.height(IntrinsicSize.Min)) {
                if (!isUser) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .fillMaxHeight()
                            .background(
                                Brush.verticalGradient(
                                    listOf(DeepMaroon, AntiqueGold)
                                )
                            )
                    )
                }
                Column(
                    modifier = Modifier.padding(
                        start = if (hasImage) 6.dp else 13.dp,
                        end = if (hasImage) 6.dp else 14.dp,
                        top = if (hasImage) 6.dp else 10.dp,
                        bottom = 8.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (!isUser) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = DeepMaroonSoft.copy(alpha = 0.85f),
                            border = BorderStroke(0.5.dp, FrostedHairline),
                            modifier = Modifier.padding(horizontal = if (hasImage) 6.dp else 0.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = AntiqueGold,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "Kalakriti AI",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = DeepMaroonDark,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    if (hasImage) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(190.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(SandBeige)
                                .clickable(onClick = onImageClick)
                                .testTag("ai_image_bubble_${message.id}")
                        ) {
                            AsyncImage(
                                model = message.imageUri,
                                contentDescription = "Craft photo shared with Kalakriti AI",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }

                    if (message.content.isNotBlank()) {
                        SelectionContainer {
                            Text(
                                text = message.content,
                                style = MaterialTheme.typography.bodyMedium,
                                color = DarkBrown,
                                modifier = Modifier.padding(horizontal = if (hasImage) 8.dp else 0.dp)
                            )
                        }
                    }

                    Text(
                        text = message.timestamp,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isUser) DeepMaroonDark.copy(alpha = 0.68f) else MutedBrown,
                        modifier = Modifier
                            .align(Alignment.End)
                            .padding(horizontal = if (hasImage) 8.dp else 0.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AiStreamingBubble(streamingText: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_loading_indicator"),
        horizontalArrangement = Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = 4.dp,
                bottomEnd = 18.dp
            ),
            color = FrostedCardSurface,
            border = BorderStroke(1.dp, FrostedHairline),
            modifier = Modifier.widthIn(max = 304.dp)
        ) {
            Row(modifier = Modifier.height(IntrinsicSize.Min)) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .fillMaxHeight()
                        .background(
                            Brush.verticalGradient(listOf(DeepMaroon, AntiqueGold))
                        )
                )
                Column(
                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(
                            color = DeepMaroon,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (streamingText.isBlank()) "Kalakriti AI is thinking…" else "Kalakriti AI",
                            style = MaterialTheme.typography.labelMedium,
                            color = DeepMaroonDark,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (streamingText.isNotBlank()) {
                        Text(
                            text = streamingText,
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
private fun AiErrorRetryCard(
    message: String,
    onRetry: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = HeritageErrorBg,
        border = BorderStroke(1.dp, HeritageError.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = HeritageError,
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(
                onClick = onRetry,
                border = BorderStroke(1.dp, HeritageError.copy(alpha = 0.5f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = HeritageError),
                modifier = Modifier.testTag("ai_retry_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.size(4.dp))
                Text("Retry")
            }
        }
    }
}

@Composable
private fun ChatPendingImagePreview(
    staged: ChatImageHelper.ValidationResult.Valid,
    onRemove: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 14.dp, end = 8.dp, top = 12.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        AsyncImage(
            model = staged.localUri,
            contentDescription = "Selected craft photo",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(12.dp))
                .border(1.dp, SubtleCardBorder, RoundedCornerShape(12.dp))
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Photo attached",
                style = MaterialTheme.typography.labelLarge,
                color = DarkBrown
            )
            Text(
                text = "Ready to analyze with your prompt",
                style = MaterialTheme.typography.bodySmall,
                color = MutedBrown,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(
            onClick = onRemove,
            modifier = Modifier
                .size(48.dp)
                .testTag("ai_remove_staged_image_button")
        ) {
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = "Remove attached photo",
                tint = MutedBrown
            )
        }
    }
}

@Composable
private fun ChatImageLightboxDialog(
    imageUri: String,
    caption: String,
    senderName: String,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.92f))
                .clickable(onClick = onDismiss)
        ) {
            AsyncImage(
                model = imageUri,
                contentDescription = caption.ifBlank { "Photo from $senderName" },
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.Center)
                    .padding(16.dp)
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(12.dp)
                    .size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Close photo preview",
                    tint = Color.White
                )
            }
            if (caption.isNotBlank()) {
                Text(
                    text = caption,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(20.dp)
                )
            }
        }
    }
}

