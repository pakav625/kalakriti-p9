package com.example

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.repository.LocalMarketplaceStore
import com.example.domain.model.CropAspectRatio
import com.example.domain.model.ImageCropState
import com.example.domain.model.ProductDraft
import com.example.ui.i18n.EnglishStrings
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.screens.seller.AiProductWorkflowScreen
import com.example.ui.screens.seller.ProductImageEditorScreen
import com.example.ui.theme.KalakrutiTheme
import com.example.ui.util.ProductImageCropEngine
import com.example.ui.viewmodel.AiCatalogUiState
import com.example.ui.viewmodel.AppDestination
import com.example.ui.viewmodel.ImageEditTarget
import com.example.ui.viewmodel.ImageEditorSession
import com.example.ui.viewmodel.KalakrutiViewModel
import org.robolectric.shadows.ShadowLooper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ProductImageCropEngineTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun aspectRatioEntries_containAllEightRequiredPresets() {
        val labels = CropAspectRatio.entries.map { it.label }
        assertEquals(
            listOf("Original", "1:1", "4:3", "3:2", "16:9", "3:4", "2:3", "9:16"),
            labels
        )
    }

    @Test
    fun computeCropRectPx_staysWithinImageBoundsAndMatchesTargetAspect() {
        val widths = listOf(1200, 800)
        val heights = listOf(800, 1200)
        for ((w, h) in widths.zip(heights)) {
            for (ratio in CropAspectRatio.entries) {
                for (zoom in listOf(1f, 1.8f, 3.5f)) {
                    val state = ImageCropState(
                        aspectRatio = ratio,
                        zoom = zoom,
                        focusX = 0.0f, // Extreme edge test — must be clamped cleanly
                        focusY = 1.0f
                    )
                    val rect = ProductImageCropEngine.computeCropRectPx(w, h, state)
                    assertTrue("left >= 0", rect.left >= 0)
                    assertTrue("top >= 0", rect.top >= 0)
                    assertTrue("right <= w", rect.right <= w)
                    assertTrue("bottom <= h", rect.bottom <= h)
                    assertTrue("width > 0", rect.width() > 0)
                    assertTrue("height > 0", rect.height() > 0)

                    val expectedAspect = ratio.ratio ?: (w.toFloat() / h.toFloat())
                    val actualAspect = rect.width().toFloat() / rect.height().toFloat()
                    assertTrue(
                        "Aspect mismatch for ${ratio.label} (${w}x$h @ ${zoom}x): expected $expectedAspect got $actualAspect",
                        abs(actualAspect - expectedAspect) < 0.05f
                    )
                }
            }
        }
    }

    @Test
    fun cropRotatedBitmap_rotatesAndCropsAccurately() {
        val src = Bitmap.createBitmap(200, 100, Bitmap.Config.ARGB_8888)
        src.eraseColor(Color.rgb(112, 45, 54))

        val squareRotated = ProductImageCropEngine.cropRotatedBitmap(
            source = src,
            state = ImageCropState(
                aspectRatio = CropAspectRatio.SQUARE_1_1,
                rotationDegrees = 90,
                zoom = 1f
            )
        )
        assertEquals(100, squareRotated.width)
        assertEquals(100, squareRotated.height)

        val landscape16by9 = ProductImageCropEngine.cropRotatedBitmap(
            source = src,
            state = ImageCropState(
                aspectRatio = CropAspectRatio.LANDSCAPE_16_9,
                rotationDegrees = 0,
                zoom = 1f
            )
        )
        assertEquals(100, landscape16by9.height)
        assertTrue(abs(landscape16by9.width.toFloat() / landscape16by9.height.toFloat() - 16f / 9f) < 0.05f)
    }

    @Test
    fun applyDragDelta_neverAllowsBlankAreasWhenZoomedOrUnzoomed() {
        val stateAt1x = ImageCropState(aspectRatio = CropAspectRatio.SQUARE_1_1, zoom = 1f, focusX = 0.5f, focusY = 0.5f)
        val geom1x = ProductImageCropEngine.computePreviewGeometry(
            viewportWidthPx = 800f,
            viewportHeightPx = 800f,
            rotWidth = 1000f,
            rotHeight = 1000f,
            state = stateAt1x,
            framePaddingPx = 20f
        )
        val (fx1, fy1) = ProductImageCropEngine.applyDragDelta(
            state = stateAt1x,
            dragDxPx = 5000f,
            dragDyPx = -5000f,
            geometry = geom1x,
            rotWidth = 1000f,
            rotHeight = 1000f
        )
        assertEquals(0.5f, fx1, 0.001f)
        assertEquals(0.5f, fy1, 0.001f)

        val stateZoomed = ImageCropState(aspectRatio = CropAspectRatio.SQUARE_1_1, zoom = 2f, focusX = 0.5f, focusY = 0.5f)
        val geomZoomed = ProductImageCropEngine.computePreviewGeometry(
            viewportWidthPx = 800f,
            viewportHeightPx = 800f,
            rotWidth = 1000f,
            rotHeight = 1000f,
            state = stateZoomed,
            framePaddingPx = 20f
        )
        val (fxZ, fyZ) = ProductImageCropEngine.applyDragDelta(
            state = stateZoomed,
            dragDxPx = 10_000f,
            dragDyPx = -10_000f,
            geometry = geomZoomed,
            rotWidth = 1000f,
            rotHeight = 1000f
        )
        // At 2x zoom on a 1:1 image with 1:1 frame, halfW=0.25 -> focus stays within [0.25, 0.75]
        assertEquals(0.25f, fxZ, 0.001f)
        assertEquals(0.75f, fyZ, 0.001f)
    }

    @Test
    fun transformFocusOnRotate_preservesSubjectCoordinatesAcrossRotations() {
        val (fx90, fy90) = ProductImageCropEngine.transformFocusOnRotate(0.2f, 0.8f, 90)
        assertEquals(0.2f, fx90, 0.001f)
        assertEquals(0.2f, fy90, 0.001f)

        val (fxBack, fyBack) = ProductImageCropEngine.transformFocusOnRotate(fx90, fy90, -90)
        assertEquals(0.2f, fxBack, 0.001f)
        assertEquals(0.8f, fyBack, 0.001f)
    }

    @Test
    fun validateImageUri_andRenderAndSaveCroppedImage_preserveOriginalAndHandleInvalidFiles() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val invalidFile = File(context.cacheDir, "vector_logo.svg").apply {
            writeText("<svg></svg>")
        }
        val invalidError = ProductImageCropEngine.validateImageUri(context, Uri.fromFile(invalidFile))
        assertNotNull(invalidError)

        val missingError = ProductImageCropEngine.validateImageUri(
            context,
            Uri.fromFile(File(context.cacheDir, "does_not_exist.jpg"))
        )
        assertNotNull(missingError)

        val validFile = File(context.cacheDir, "valid_craft.jpg")
        val bmp = Bitmap.createBitmap(320, 240, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.rgb(181, 138, 69))
        FileOutputStream(validFile).use { out ->
            bmp.compress(Bitmap.CompressFormat.JPEG, 95, out)
        }
        val validUri = Uri.fromFile(validFile).toString()
        assertNull(ProductImageCropEngine.validateImageUri(context, Uri.fromFile(validFile)))

        val cropResult = ProductImageCropEngine.renderAndSaveCroppedImage(
            context = context,
            state = ImageCropState(
                sourceUri = validUri,
                aspectRatio = CropAspectRatio.SQUARE_1_1,
                rotationDegrees = 90,
                zoom = 1.5f
            ),
            fileNamePrefix = "test_crop"
        )
        assertTrue(cropResult is ProductImageCropEngine.CropExecutionResult.Success)
        cropResult as ProductImageCropEngine.CropExecutionResult.Success
        assertTrue(cropResult.savedFile.exists() && cropResult.savedFile.length() > 0L)
        assertTrue(validFile.exists())
        assertEquals(cropResult.bitmap.width, cropResult.bitmap.height)
    }

    @Test
    fun localStore_persistsIndependentPrimaryAndAdditionalCropStates() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = LocalMarketplaceStore(context)
        val primaryCrop = ImageCropState(
            sourceUri = "file:///tmp/orig_primary.jpg",
            aspectRatio = CropAspectRatio.SQUARE_1_1,
            rotationDegrees = 90,
            zoom = 1.75f,
            focusX = 0.42f,
            focusY = 0.61f
        )
        val extraCrop = ImageCropState(
            sourceUri = "file:///tmp/orig_extra.jpg",
            aspectRatio = CropAspectRatio.PORTRAIT_3_4,
            rotationDegrees = 270,
            zoom = 1.25f,
            focusX = 0.55f,
            focusY = 0.38f
        )
        val extraDisplayUri = "file:///tmp/extra_crop.jpg"
        val draft = ProductDraft(
            title = "Kutch Mirror Work Tapestry",
            localImageUri = "file:///tmp/primary_crop.jpg",
            additionalImageUris = listOf(extraDisplayUri),
            primaryImageRotationDeg = 90,
            additionalImageRotations = mapOf(extraDisplayUri to 270),
            primaryCropState = primaryCrop,
            additionalCropStates = mapOf(extraDisplayUri to extraCrop)
        )
        store.saveDraftBackup(draft)

        val restored = store.loadDraftBackup()
        assertNotNull(restored)
        assertEquals(primaryCrop, restored!!.primaryCropState)
        assertEquals(extraCrop, restored.additionalCropStates[extraDisplayUri])
    }

    @Test
    fun productImageEditorScreen_rendersAllControlsAndAppliesAndConfirmsDiscard() {
        val sampleBmp = Bitmap.createBitmap(400, 300, Bitmap.Config.ARGB_8888)
        var appliedState: ImageCropState? = null
        var cancelCount = 0

        val session = ImageEditorSession(
            target = ImageEditTarget.Primary,
            initialCropState = ImageCropState(sourceUri = "file:///tmp/sample.jpg"),
            baseBitmap = sampleBmp
        )

        composeTestRule.setContent {
            KalakrutiTheme {
                CompositionLocalProvider(LocalAppStrings provides EnglishStrings) {
                    ProductImageEditorScreen(
                        session = session,
                        onApply = { appliedState = it },
                        onCancel = { cancelCount += 1 }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Adjust Photo").assertIsDisplayed()
        composeTestRule.onNodeWithText("Aspect Ratio").assertIsDisplayed()
        CropAspectRatio.entries.forEach { ratio ->
            composeTestRule.onNodeWithTag("crop_ratio_${ratio.name.lowercase()}")
                .performScrollTo()
                .assertIsDisplayed()
        }
        composeTestRule.onNodeWithTag("crop_rotate_left_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("crop_rotate_right_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("crop_reset_rotation_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("crop_zoom_out_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("crop_zoom_in_button").assertIsDisplayed()

        // Unmodified cancel exits directly without confirmation dialog
        composeTestRule.onNodeWithTag("crop_editor_cancel_button").performClick()
        assertEquals(1, cancelCount)

        // Select 4:3, rotate +90°, zoom in -> Cancel triggers non-destructive discard prompt
        composeTestRule.onNodeWithTag("crop_ratio_landscape_4_3").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("crop_rotate_right_button").performClick()
        composeTestRule.onNodeWithTag("crop_zoom_in_button").performClick()

        composeTestRule.onNodeWithTag("crop_editor_cancel_button").performClick()
        composeTestRule.onNodeWithText("Discard adjustments?").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("Cancel").onLast().performClick() // Dismiss dialog

        // Apply passes exact updated ImageCropState
        composeTestRule.onNodeWithTag("crop_editor_apply_button").performClick()
        val applied = appliedState
        assertNotNull(applied)
        assertEquals(CropAspectRatio.LANDSCAPE_4_3, applied!!.aspectRatio)
        assertEquals(90, applied.rotationDegrees)
        assertTrue(applied.zoom > 1f)
    }

    @Test
    fun aiProductWorkflow_showsAdjustPrimaryPhotoTriggerWhenPhotoSelected() {
        var openedEditor = false
        val draftWithSample = ProductDraft(
            fallbackImageResId = R.drawable.img_jaipur_pottery,
            createdWithAi = true
        )

        composeTestRule.setContent {
            KalakrutiTheme {
                CompositionLocalProvider(LocalAppStrings provides EnglishStrings) {
                    AiProductWorkflowScreen(
                        draft = draftWithSample,
                        step = 1,
                        aiState = AiCatalogUiState.Idle,
                        onBack = {},
                        onSetStep = {},
                        onImageUriPicked = {},
                        onBitmapCaptured = {},
                        onSampleSelected = {},
                        onPresetSelected = {},
                        onGenerateWithAi = {},
                        onUpdateDraft = { _, _, _, _, _, _, _, _ -> },
                        onPreview = {},
                        onEditPrimaryImage = { openedEditor = true }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("ai_adjust_primary_photo_button").assertIsDisplayed().performClick()
        assertTrue(openedEditor)
    }

    @Test
    fun viewModel_applyAndCancelCropFromAiProductStudio_returnsToAiProductWorkflow() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = KalakrutiViewModel(app)
        vm.navigateTo(AppDestination.SellerShell, clearStack = true)
        vm.startAiProductWorkflow()
        assertEquals(AppDestination.AiProductWorkflow, vm.uiState.value.currentDestination)

        val bmp = Bitmap.createBitmap(240, 180, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.rgb(112, 45, 54))
        vm.setDraftImageFromBitmap(bmp)

        val deadline = System.currentTimeMillis() + 5_000L
        while (vm.uiState.value.currentDestination !is AppDestination.ProductImageEditor &&
            System.currentTimeMillis() < deadline
        ) {
            ShadowLooper.idleMainLooper()
            Thread.sleep(25)
        }
        assertTrue(vm.uiState.value.currentDestination is AppDestination.ProductImageEditor)
        val initialCrop = vm.uiState.value.imageEditorSession!!.initialCropState

        vm.applyImageEditorChanges(
            initialCrop.copy(aspectRatio = CropAspectRatio.SQUARE_1_1, rotationDegrees = 90)
        )
        val applyDeadline = System.currentTimeMillis() + 5_000L
        while (vm.uiState.value.currentDestination is AppDestination.ProductImageEditor &&
            System.currentTimeMillis() < applyDeadline
        ) {
            ShadowLooper.idleMainLooper()
            Thread.sleep(25)
        }
        assertEquals(AppDestination.AiProductWorkflow, vm.uiState.value.currentDestination)
        assertNull(vm.uiState.value.imageEditorSession)
        assertEquals(90, vm.uiState.value.productDraft.primaryImageRotationDeg)

        // Re-open editor and cancel -> must still return to AiProductWorkflow, not Home
        vm.openPrimaryImageEditor()
        val reopenDeadline = System.currentTimeMillis() + 5_000L
        while (vm.uiState.value.currentDestination !is AppDestination.ProductImageEditor &&
            System.currentTimeMillis() < reopenDeadline
        ) {
            ShadowLooper.idleMainLooper()
            Thread.sleep(25)
        }
        assertTrue(vm.uiState.value.currentDestination is AppDestination.ProductImageEditor)
        vm.cancelImageEditor()
        assertEquals(AppDestination.AiProductWorkflow, vm.uiState.value.currentDestination)
        assertNull(vm.uiState.value.imageEditorSession)
    }
}
