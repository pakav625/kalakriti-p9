package com.example

import android.content.Context
import android.graphics.Bitmap
import android.media.ExifInterface
import androidx.test.core.app.ApplicationProvider
import com.example.data.repository.LocalMarketplaceStore
import com.example.data.repository.PendingSyncOperation
import com.example.domain.model.CraftCategory
import com.example.domain.model.ImageEnhancementPreset
import com.example.domain.model.Product
import com.example.domain.model.ProductDraft
import com.example.domain.model.ProductStatus
import com.example.ui.util.ImageRotationHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ImageRotationAndSyncTest {

    @Test
    fun normalizeRotationDegrees_handlesNegativeAndOverflowAngles() {
        assertEquals(0, ImageRotationHelper.normalizeRotationDegrees(0))
        assertEquals(90, ImageRotationHelper.normalizeRotationDegrees(90))
        assertEquals(180, ImageRotationHelper.normalizeRotationDegrees(180))
        assertEquals(270, ImageRotationHelper.normalizeRotationDegrees(270))
        assertEquals(270, ImageRotationHelper.normalizeRotationDegrees(-90))
        assertEquals(180, ImageRotationHelper.normalizeRotationDegrees(-180))
        assertEquals(90, ImageRotationHelper.normalizeRotationDegrees(450))
        assertEquals(0, ImageRotationHelper.normalizeRotationDegrees(360))
    }

    @Test
    fun withCacheBustQuery_addsAndReplacesVersionTokenForCloudUrlsOnly() {
        val base = "https://example.supabase.co/storage/v1/object/public/product-images/u1/p1.jpg"
        assertEquals("$base?t=1234", ImageRotationHelper.withCacheBustQuery(base, 1234L))
        assertEquals(
            "$base?width=800&t=5678",
            ImageRotationHelper.withCacheBustQuery("$base?width=800&t=1111", 5678L)
        )
        val localFile = "file:///data/user/0/com.example/files/pending_media/img.jpg"
        assertEquals(localFile, ImageRotationHelper.withCacheBustQuery(localFile, 9999L))
    }

    @Test
    fun rotateBitmap_andExifMatrix_orientDimensionsProperly() {
        val landscape = Bitmap.createBitmap(120, 60, Bitmap.Config.ARGB_8888)
        val rotatedCw = ImageRotationHelper.rotateBitmap(landscape, 90)
        assertEquals(60, rotatedCw.width)
        assertEquals(120, rotatedCw.height)

        val rotatedCcw = ImageRotationHelper.rotateBitmap(landscape, -90)
        assertEquals(60, rotatedCcw.width)
        assertEquals(120, rotatedCcw.height)

        val exif90 = ImageRotationHelper.applyExifMatrix(landscape, ExifInterface.ORIENTATION_ROTATE_90)
        assertEquals(60, exif90.width)
        assertEquals(120, exif90.height)

        val exifNormal = ImageRotationHelper.applyExifMatrix(landscape, ExifInterface.ORIENTATION_NORMAL)
        assertEquals(120, exifNormal.width)
        assertEquals(60, exifNormal.height)
    }

    @Test
    fun localStore_persistsDraftRotationsAndPendingProductQueueAcrossReloads() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = LocalMarketplaceStore(context)
        val primaryUri = "file:///tmp/primary_rot.jpg"
        val extraUri = "file:///tmp/extra_rot.jpg"

        val draft = ProductDraft(
            title = "Blue Pottery Vase",
            category = CraftCategory.POTTERY,
            description = "Hand-painted ceramic vase",
            priceText = "1200",
            quantityText = "5",
            localImageUri = primaryUri,
            additionalImageUris = listOf(extraUri),
            primaryImageRotationDeg = 90,
            additionalImageRotations = mapOf(extraUri to 270)
        )
        store.saveDraftBackup(draft)

        val restored = store.loadDraftBackup()
        assertNotNull(restored)
        assertEquals(90, restored!!.primaryImageRotationDeg)
        assertEquals(mapOf(extraUri to 270), restored.additionalImageRotations)

        val pendingProduct = PendingSyncOperation.UpsertProduct(
            id = "product_p1",
            productId = "p1",
            product = Product(
                id = "p1",
                sellerId = "firebase_uid_1",
                sellerName = "Pranav",
                sellerLocation = "Jaipur",
                title = "Blue Pottery Vase",
                category = CraftCategory.POTTERY,
                description = "Hand-painted ceramic vase",
                priceInr = 1200.0,
                availableQuantity = 5,
                status = ProductStatus.PUBLISHED,
                localImageUri = primaryUri,
                enhancementApplied = ImageEnhancementPreset.ORIGINAL,
                additionalImageUris = listOf(extraUri)
            ),
            localPrimaryImagePath = "/tmp/primary_rot.jpg",
            primaryRotationDeg = 90
        )
        store.savePendingSyncQueue(listOf(pendingProduct))

        val loadedQueue = store.loadPendingSyncQueue()
        assertEquals(1, loadedQueue.size)
        val item = loadedQueue.first()
        assertTrue(item is PendingSyncOperation.UpsertProduct)
        item as PendingSyncOperation.UpsertProduct
        assertEquals("p1", item.productId)
        assertEquals(90, item.primaryRotationDeg)
        assertEquals("/tmp/primary_rot.jpg", item.localPrimaryImagePath)
    }
}
