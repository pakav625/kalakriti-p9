package com.example.ui.screens.seller

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Rotate90DegreesCcw
import androidx.compose.material.icons.outlined.Rotate90DegreesCw
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.domain.model.CropAspectRatio
import com.example.domain.model.ImageCropState
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.PrimaryHeritageButton
import com.example.ui.components.SecondaryHeritageButton
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.AntiqueGoldLight
import com.example.ui.theme.DarkBrown
import com.example.ui.theme.DeepMaroon
import com.example.ui.theme.DeepMaroonSoft
import com.example.ui.theme.FrostedCardSurface
import com.example.ui.theme.FrostedHairline
import com.example.ui.theme.FrostedIvory
import com.example.ui.theme.HeritageError
import com.example.ui.theme.HeritageErrorBg
import com.example.ui.theme.MutedBrown
import com.example.ui.theme.WarmIvory
import com.example.ui.util.ImageRotationHelper
import com.example.ui.util.ProductImageCropEngine
import com.example.ui.viewmodel.ImageEditorSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

@Composable
fun ProductImageEditorScreen(
    session: ImageEditorSession,
    onApply: (ImageCropState) -> Unit,
    onCancel: () -> Unit,
    onClearError: () -> Unit = {}
) {
    var cropState by remember(session.target, session.initialCropState.sourceUri, session.initialCropState.fallbackResId) {
        mutableStateOf(session.initialCropState)
    }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }

    val hasUnsavedChanges = cropState != session.initialCropState
    val canResetAll = cropState.aspectRatio != CropAspectRatio.ORIGINAL ||
        cropState.rotationDegrees != 0 ||
        cropState.zoom != ProductImageCropEngine.MIN_ZOOM ||
        cropState.focusX != 0.5f ||
        cropState.focusY != 0.5f

    val requestClose = {
        if (!session.isApplying) {
            if (hasUnsavedChanges) {
                showDiscardDialog = true
            } else {
                onCancel()
            }
        }
    }

    BackHandler(enabled = !session.isApplying, onBack = requestClose)

    val rotatedBitmap by produceState<Bitmap?>(
        initialValue = session.baseBitmap,
        key1 = session.baseBitmap,
        key2 = cropState.rotationDegrees
    ) {
        val base = session.baseBitmap
        value = when {
            base == null -> null
            ImageRotationHelper.normalizeRotationDegrees(cropState.rotationDegrees) == 0 -> base
            else -> withContext(Dispatchers.Default) {
                ImageRotationHelper.rotateBitmap(base, cropState.rotationDegrees)
            }
        }
    }

    val rotWidth = (rotatedBitmap?.width ?: session.baseBitmap?.width ?: 1).toFloat()
    val rotHeight = (rotatedBitmap?.height ?: session.baseBitmap?.height ?: 1).toFloat()

    val applyRotationDelta: (Int) -> Unit = { deltaDeg ->
        if (!session.isLoading && !session.isApplying && rotatedBitmap != null) {
            val step = ImageRotationHelper.normalizeRotationDegrees(deltaDeg)
            if (step != 0) {
                val nextDeg = ImageRotationHelper.normalizeRotationDegrees(cropState.rotationDegrees + step)
                val (rotFx, rotFy) = ProductImageCropEngine.transformFocusOnRotate(
                    focusX = cropState.focusX,
                    focusY = cropState.focusY,
                    deltaDegrees = step
                )
                val nextW = if (step == 90 || step == 270) rotHeight else rotWidth
                val nextH = if (step == 90 || step == 270) rotWidth else rotHeight
                val targetAspect = ProductImageCropEngine.resolveTargetAspect(
                    cropState.aspectRatio,
                    nextW,
                    nextH
                )
                val (clampedFx, clampedFy) = ProductImageCropEngine.clampFocus(
                    focusX = rotFx,
                    focusY = rotFy,
                    rotWidth = nextW,
                    rotHeight = nextH,
                    targetAspect = targetAspect,
                    zoom = cropState.zoom
                )
                cropState = cropState.copy(
                    rotationDegrees = nextDeg,
                    focusX = clampedFx,
                    focusY = clampedFy
                )
            }
        }
    }

    val applyZoomStep: (Float) -> Unit = { deltaZoom ->
        if (!session.isLoading && !session.isApplying && rotatedBitmap != null) {
            val nextZoom = (cropState.zoom + deltaZoom).coerceIn(
                ProductImageCropEngine.MIN_ZOOM,
                ProductImageCropEngine.MAX_ZOOM
            )
            val targetAspect = ProductImageCropEngine.resolveTargetAspect(
                cropState.aspectRatio,
                rotWidth,
                rotHeight
            )
            val (clampedFx, clampedFy) = ProductImageCropEngine.clampFocus(
                focusX = cropState.focusX,
                focusY = cropState.focusY,
                rotWidth = rotWidth,
                rotHeight = rotHeight,
                targetAspect = targetAspect,
                zoom = nextZoom
            )
            cropState = cropState.copy(
                zoom = nextZoom,
                focusX = clampedFx,
                focusY = clampedFy
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmIvory)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Editorial Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = requestClose,
                enabled = !session.isApplying,
                modifier = Modifier.testTag("crop_editor_close_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Close photo editor",
                    tint = DarkBrown
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Adjust Photo",
                    style = MaterialTheme.typography.headlineSmall,
                    color = DarkBrown
                )
                Text(
                    text = "${cropState.aspectRatio.label} • ${cropState.rotationDegrees}° • ${
                        String.format(Locale.US, "%.1fx", cropState.zoom)
                    }",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedBrown
                )
            }
            TextButton(
                onClick = {
                    cropState = cropState.copy(
                        aspectRatio = CropAspectRatio.ORIGINAL,
                        rotationDegrees = 0,
                        zoom = ProductImageCropEngine.MIN_ZOOM,
                        focusX = 0.5f,
                        focusY = 0.5f
                    )
                },
                enabled = canResetAll && !session.isApplying,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("crop_editor_reset_all_button")
            ) {
                Text(
                    text = "Reset",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (canResetAll && !session.isApplying) DeepMaroon else MutedBrown
                )
            }
        }

        // Inline Error Banner (keeps original photo preserved)
        if (!session.errorMessage.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = HeritageErrorBg,
                border = BorderStroke(1.dp, HeritageError.copy(alpha = 0.4f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .testTag("crop_editor_error_banner")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = session.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = HeritageError,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = onClearError,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Dismiss", color = DeepMaroon, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        // Main Interactive Crop Canvas
        val density = LocalDensity.current
        val framePaddingPx = with(density) { 18.dp.toPx() }
        val latestState by rememberUpdatedState(cropState)
        val latestRotW by rememberUpdatedState(rotWidth)
        val latestRotH by rememberUpdatedState(rotHeight)
        val latestViewport by rememberUpdatedState(viewportSize)
        val latestIsBusy by rememberUpdatedState(session.isLoading || session.isApplying)

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(DarkBrown.copy(alpha = 0.94f))
                .border(1.dp, AntiqueGold.copy(alpha = 0.35f), RoundedCornerShape(22.dp))
                .onSizeChanged { viewportSize = it }
                .clipToBounds()
                .pointerInput(rotatedBitmap != null) {
                    detectTransformGestures { _, pan, zoomChange, _ ->
                        if (latestIsBusy || rotatedBitmap == null) return@detectTransformGestures
                        if (latestViewport.width <= 0 || latestViewport.height <= 0) return@detectTransformGestures
                        val current = latestState
                        val nextZoom = (current.zoom * zoomChange).coerceIn(
                            ProductImageCropEngine.MIN_ZOOM,
                            ProductImageCropEngine.MAX_ZOOM
                        )
                        val updatedWithZoom = current.copy(zoom = nextZoom)
                        val geom = ProductImageCropEngine.computePreviewGeometry(
                            viewportWidthPx = latestViewport.width.toFloat(),
                            viewportHeightPx = latestViewport.height.toFloat(),
                            rotWidth = latestRotW,
                            rotHeight = latestRotH,
                            state = updatedWithZoom,
                            framePaddingPx = framePaddingPx
                        )
                        val (nextFx, nextFy) = ProductImageCropEngine.applyDragDelta(
                            state = updatedWithZoom,
                            dragDxPx = pan.x,
                            dragDyPx = pan.y,
                            geometry = geom,
                            rotWidth = latestRotW,
                            rotHeight = latestRotH
                        )
                        cropState = updatedWithZoom.copy(
                            focusX = nextFx,
                            focusY = nextFy
                        )
                    }
                }
                .pointerInput(rotatedBitmap != null) {
                    detectTapGestures(
                        onDoubleTap = {
                            if (latestIsBusy || rotatedBitmap == null) return@detectTapGestures
                            val current = latestState
                            val nextZoom = if (current.zoom > 1.35f) 1f else 2f
                            val targetAspect = ProductImageCropEngine.resolveTargetAspect(
                                current.aspectRatio,
                                latestRotW,
                                latestRotH
                            )
                            val (fx, fy) = ProductImageCropEngine.clampFocus(
                                focusX = current.focusX,
                                focusY = current.focusY,
                                rotWidth = latestRotW,
                                rotHeight = latestRotH,
                                targetAspect = targetAspect,
                                zoom = nextZoom
                            )
                            cropState = current.copy(zoom = nextZoom, focusX = fx, focusY = fy)
                        }
                    )
                }
                .testTag("crop_editor_canvas"),
            contentAlignment = Alignment.Center
        ) {
            val bmp = rotatedBitmap
            if (bmp != null && viewportSize.width > 0 && viewportSize.height > 0) {
                val geometry = remember(viewportSize, bmp.width, bmp.height, cropState) {
                    ProductImageCropEngine.computePreviewGeometry(
                        viewportWidthPx = viewportSize.width.toFloat(),
                        viewportHeightPx = viewportSize.height.toFloat(),
                        rotWidth = bmp.width.toFloat(),
                        rotHeight = bmp.height.toFloat(),
                        state = cropState,
                        framePaddingPx = framePaddingPx
                    )
                }
                val scaledWdp = with(density) { geometry.scaledImageWidthPx.toDp() }
                val scaledHdp = with(density) { geometry.scaledImageHeightPx.toDp() }

                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Interactive product crop preview",
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier
                        .requiredSize(scaledWdp, scaledHdp)
                        .graphicsLayer {
                            translationX = geometry.offsetXPx
                            translationY = geometry.offsetYPx
                        }
                )

                // Shaded exterior + crop frame + rule-of-thirds overlay
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cropW = geometry.cropWidthPx.coerceAtMost(size.width)
                    val cropH = geometry.cropHeightPx.coerceAtMost(size.height)
                    val left = (size.width - cropW) / 2f
                    val top = (size.height - cropH) / 2f
                    val right = left + cropW
                    val bottom = top + cropH
                    val scrimColor = Color.Black.copy(alpha = 0.62f)

                    if (top > 0f) {
                        drawRect(color = scrimColor, topLeft = Offset.Zero, size = Size(size.width, top))
                    }
                    if (bottom < size.height) {
                        drawRect(
                            color = scrimColor,
                            topLeft = Offset(0f, bottom),
                            size = Size(size.width, size.height - bottom)
                        )
                    }
                    if (left > 0f) {
                        drawRect(
                            color = scrimColor,
                            topLeft = Offset(0f, top),
                            size = Size(left, cropH)
                        )
                    }
                    if (right < size.width) {
                        drawRect(
                            color = scrimColor,
                            topLeft = Offset(right, top),
                            size = Size(size.width - right, cropH)
                        )
                    }

                    // Rule-of-thirds guide lines
                    val gridStroke = 0.9.dp.toPx()
                    val gridColor = WarmIvory.copy(alpha = 0.28f)
                    for (i in 1..2) {
                        val gx = left + (cropW * i / 3f)
                        drawLine(gridColor, Offset(gx, top), Offset(gx, bottom), strokeWidth = gridStroke)
                        val gy = top + (cropH * i / 3f)
                        drawLine(gridColor, Offset(left, gy), Offset(right, gy), strokeWidth = gridStroke)
                    }

                    // Crisp crop frame border
                    drawRect(
                        color = WarmIvory.copy(alpha = 0.92f),
                        topLeft = Offset(left, top),
                        size = Size(cropW, cropH),
                        style = Stroke(width = 1.5.dp.toPx())
                    )

                    // Antique gold corner brackets
                    val arm = 18.dp.toPx().coerceAtMost(cropW / 3f).coerceAtMost(cropH / 3f)
                    val bracketStroke = 3.dp.toPx()
                    val cornerColor = AntiqueGoldLight
                    // Top-left
                    drawLine(cornerColor, Offset(left, top), Offset(left + arm, top), bracketStroke)
                    drawLine(cornerColor, Offset(left, top), Offset(left, top + arm), bracketStroke)
                    // Top-right
                    drawLine(cornerColor, Offset(right - arm, top), Offset(right, top), bracketStroke)
                    drawLine(cornerColor, Offset(right, top), Offset(right, top + arm), bracketStroke)
                    // Bottom-left
                    drawLine(cornerColor, Offset(left, bottom - arm), Offset(left, bottom), bracketStroke)
                    drawLine(cornerColor, Offset(left, bottom), Offset(left + arm, bottom), bracketStroke)
                    // Bottom-right
                    drawLine(cornerColor, Offset(right - arm, bottom), Offset(right, bottom), bracketStroke)
                    drawLine(cornerColor, Offset(right, bottom - arm), Offset(right, bottom), bracketStroke)
                }

                // Subtle gesture hint pill at top of canvas
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = DarkBrown.copy(alpha = 0.72f),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 10.dp)
                ) {
                    Text(
                        text = "Drag to reposition • Pinch or tap buttons to zoom",
                        style = MaterialTheme.typography.labelSmall,
                        color = WarmIvory.copy(alpha = 0.92f),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            } else if (!session.isLoading && bmp == null) {
                Text(
                    text = "Unable to preview this photo.\nYour original image has not been changed.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = WarmIvory,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(24.dp)
                )
            }

            if (session.isLoading || session.isApplying) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = FrostedIvory,
                    border = BorderStroke(1.dp, FrostedHairline),
                    shadowElevation = 6.dp,
                    modifier = Modifier.testTag("crop_editor_loading")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(
                            color = DeepMaroon,
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.5.dp
                        )
                        Text(
                            text = if (session.isApplying) "Saving adjusted photo..." else "Loading photo...",
                            style = MaterialTheme.typography.labelLarge,
                            color = DarkBrown
                        )
                    }
                }
            }
        }

        // Aspect Ratio Selector Section
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Aspect Ratio",
                style = MaterialTheme.typography.labelLarge,
                color = DarkBrown,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CropAspectRatio.entries.forEach { ratio ->
                    val selected = cropState.aspectRatio == ratio
                    AspectRatioOptionChip(
                        ratio = ratio,
                        selected = selected,
                        enabled = !session.isLoading && !session.isApplying,
                        onClick = {
                            val targetAspect = ProductImageCropEngine.resolveTargetAspect(
                                ratio,
                                rotWidth,
                                rotHeight
                            )
                            val (fx, fy) = ProductImageCropEngine.clampFocus(
                                focusX = cropState.focusX,
                                focusY = cropState.focusY,
                                rotWidth = rotWidth,
                                rotHeight = rotHeight,
                                targetAspect = targetAspect,
                                zoom = cropState.zoom
                            )
                            cropState = cropState.copy(
                                aspectRatio = ratio,
                                focusX = fx,
                                focusY = fy
                            )
                        }
                    )
                }
            }
        }

        // Rotation & Zoom Editing Controls
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = FrostedCardSurface,
            border = BorderStroke(1.dp, FrostedHairline),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 4.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { applyRotationDelta(-90) },
                    enabled = !session.isLoading && !session.isApplying && rotatedBitmap != null,
                    modifier = Modifier.testTag("crop_rotate_left_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Rotate90DegreesCcw,
                        contentDescription = "Rotate Left",
                        tint = DeepMaroon,
                        modifier = Modifier.size(22.dp)
                    )
                }

                IconButton(
                    onClick = { applyRotationDelta(90) },
                    enabled = !session.isLoading && !session.isApplying && rotatedBitmap != null,
                    modifier = Modifier.testTag("crop_rotate_right_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Rotate90DegreesCw,
                        contentDescription = "Rotate Right",
                        tint = DeepMaroon,
                        modifier = Modifier.size(22.dp)
                    )
                }

                IconButton(
                    onClick = {
                        val deltaToZero = ImageRotationHelper.normalizeRotationDegrees(-cropState.rotationDegrees)
                        if (deltaToZero != 0) applyRotationDelta(deltaToZero)
                    },
                    enabled = cropState.rotationDegrees != 0 && !session.isLoading && !session.isApplying,
                    modifier = Modifier.testTag("crop_reset_rotation_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.RestartAlt,
                        contentDescription = "Reset rotation",
                        tint = if (cropState.rotationDegrees != 0) DeepMaroon else MutedBrown.copy(alpha = 0.55f),
                        modifier = Modifier.size(22.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(24.dp)
                        .background(FrostedHairline)
                )

                IconButton(
                    onClick = { applyZoomStep(-0.35f) },
                    enabled = cropState.zoom > ProductImageCropEngine.MIN_ZOOM && !session.isLoading && !session.isApplying,
                    modifier = Modifier.testTag("crop_zoom_out_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ZoomOut,
                        contentDescription = "Zoom Out",
                        tint = if (cropState.zoom > ProductImageCropEngine.MIN_ZOOM) DeepMaroon else MutedBrown.copy(alpha = 0.55f),
                        modifier = Modifier.size(22.dp)
                    )
                }

                IconButton(
                    onClick = { applyZoomStep(0.35f) },
                    enabled = cropState.zoom < ProductImageCropEngine.MAX_ZOOM && !session.isLoading && !session.isApplying,
                    modifier = Modifier.testTag("crop_zoom_in_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ZoomIn,
                        contentDescription = "Zoom In",
                        tint = if (cropState.zoom < ProductImageCropEngine.MAX_ZOOM) DeepMaroon else MutedBrown.copy(alpha = 0.55f),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        // Bottom Action Area
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SecondaryHeritageButton(
                text = "Cancel",
                onClick = requestClose,
                enabled = !session.isApplying,
                modifier = Modifier.weight(1f),
                testTag = "crop_editor_cancel_button"
            )
            PrimaryHeritageButton(
                text = if (session.isApplying) "Saving..." else "Apply",
                onClick = { onApply(cropState) },
                enabled = !session.isLoading && !session.isApplying && session.baseBitmap != null,
                modifier = Modifier.weight(1.3f),
                testTag = "crop_editor_apply_button"
            )
        }
    }

    if (showDiscardDialog) {
        ConfirmActionDialog(
            title = "Discard adjustments?",
            message = "Your crop, aspect ratio, and rotation adjustments have not been applied. Your original image will remain unchanged.",
            confirmLabel = "Discard",
            onConfirm = {
                showDiscardDialog = false
                onCancel()
            },
            onDismiss = { showDiscardDialog = false },
            isDestructive = true
        )
    }
}

@Composable
private fun AspectRatioOptionChip(
    ratio: CropAspectRatio,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) DeepMaroonSoft else FrostedCardSurface,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) DeepMaroon else FrostedHairline
        ),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .testTag("crop_ratio_${ratio.name.lowercase()}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val aspectVal = ratio.ratio ?: 1.25f
            val boxW = if (aspectVal >= 1f) 16.dp else (16f * aspectVal).coerceAtLeast(8f).dp
            val boxH = if (aspectVal >= 1f) (16f / aspectVal).coerceAtLeast(8f).dp else 16.dp
            Box(
                modifier = Modifier.size(18.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(width = boxW, height = boxH)
                        .border(
                            width = 1.5.dp,
                            color = if (selected) DeepMaroon else MutedBrown,
                            shape = RoundedCornerShape(2.dp)
                        )
                )
            }
            Column {
                Text(
                    text = ratio.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected) DeepMaroon else DarkBrown,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                )
                Text(
                    text = ratio.descriptor,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) DeepMaroon.copy(alpha = 0.85f) else MutedBrown
                )
            }
        }
    }
}
