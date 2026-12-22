package com.example

import com.example.data.auth.AuthenticatedIdentity
import com.example.data.repository.DataError
import com.example.data.repository.LocalMarketplaceStore
import com.example.data.repository.PendingSyncOperation
import com.example.data.repository.StoredSession
import com.example.data.supabase.repositories.SupabaseMappers
import com.example.data.supabase.repositories.SupabaseMappers.toProduct
import com.example.data.supabase.repositories.SupabaseMappers.toProductJson
import com.example.data.supabase.repositories.SupabaseMappers.toProductReview
import com.example.data.supabase.repositories.SupabaseMappers.toProductReviewJson
import com.example.domain.model.AuthMethod
import com.example.domain.model.CraftCategory
import com.example.domain.model.OrderRequest
import com.example.domain.model.OrderStatus
import com.example.domain.model.Product
import com.example.domain.model.ProductReview
import com.example.domain.model.ProductStatus
import com.example.domain.model.UserProfile
import com.example.domain.model.UserRole
import com.example.ui.viewmodel.coordinators.CatalogReviewCoordinator
import com.example.ui.viewmodel.coordinators.OrderWhatsAppCoordinator
import com.example.ui.viewmodel.coordinators.ProfileAuthCoordinator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase3StabilizationTest {

    @Test
    fun profileAuthCoordinator_mergesWithoutWipingCloudAvatarOrAddress() {
        val remote = UserProfile(
            id = "uid_1",
            fullName = "Asha Devi",
            phoneNumber = "+919876543210",
            email = "asha@example.com",
            role = UserRole.SELLER,
            studioOrCity = "Jaipur",
            bio = "Blue pottery artisan",
            avatarUrl = "https://cdn.example.com/uid_1/avatar.jpg",
            isOnboarded = true
        )
        val local = StoredSession(
            userId = "uid_1",
            role = UserRole.SELLER,
            isOnboarded = false,
            avatarUrl = "content://temp/avatar.jpg",
            shippingAddress = "12 Johari Bazar",
            city = "Jaipur",
            state = "Rajasthan",
            pinCode = "302003"
        )
        val identity = AuthenticatedIdentity(
            uid = "uid_1",
            email = "asha@example.com",
            fullName = "Asha Google",
            avatarUrl = "https://lh3.googleusercontent.com/photo.jpg"
        )

        val merged = ProfileAuthCoordinator.mergeProfilesPreservingData(
            remote = remote,
            local = local,
            identity = identity,
            queuedProfile = null
        )

        assertNotNull(merged)
        assertEquals("https://cdn.example.com/uid_1/avatar.jpg", merged!!.avatarUrl)
        assertEquals("12 Johari Bazar", merged.shippingAddress)
        assertEquals("Jaipur", merged.city)
        assertEquals("Rajasthan", merged.state)
        assertEquals("302003", merged.pinCode)
        assertTrue(merged.isOnboarded)
        assertFalse(ProfileAuthCoordinator.isOnboardingIncomplete(merged))
    }

    @Test
    fun orderWhatsAppCoordinator_preservesPhase2FieldsWhenRemoteRowIsLegacy() {
        val local = listOf(
            OrderRequest(
                id = "ord_1",
                productId = "prod_1",
                productTitle = "Blue Pottery Vase",
                productImageResId = null,
                buyerId = "buyer_1",
                buyerName = "Meera",
                sellerId = "seller_1",
                sellerName = "Asha",
                quantity = 2,
                unitPriceInr = 1200.0,
                totalPriceInr = 2499.0,
                shippingAddress = "12 MG Road, Pune",
                status = OrderStatus.REQUESTED,
                createdAtLabel = "2026-12-22",
                orderReference = "KK-20261222-AB12",
                subtotalInr = 2400.0,
                shippingInr = 99.0,
                grandTotalInr = 2499.0
            )
        )
        val remoteLegacy = listOf(
            OrderRequest(
                id = "ord_1",
                productId = "prod_1",
                productTitle = "Blue Pottery Vase",
                productImageResId = null,
                buyerId = "buyer_1",
                buyerName = "Meera",
                sellerId = "seller_1",
                sellerName = "Asha",
                quantity = 2,
                unitPriceInr = 1200.0,
                totalPriceInr = 2400.0,
                shippingAddress = "12 MG Road, Pune",
                status = OrderStatus.REQUESTED,
                createdAtLabel = "2026-12-22",
                orderReference = "",
                subtotalInr = 0.0,
                shippingInr = 99.0,
                grandTotalInr = 0.0
            )
        )

        val merged = OrderWhatsAppCoordinator.mergeOrders(local = local, remote = remoteLegacy)
        assertEquals(1, merged.size)
        assertEquals("KK-20261222-AB12", merged[0].orderReference)
        assertEquals(2400.0, merged[0].subtotalInr, 0.01)
        assertEquals(99.0, merged[0].shippingInr, 0.01)
        assertEquals(2499.0, merged[0].grandTotalInr, 0.01)
        assertEquals(OrderStatus.REQUESTED, merged[0].status)
    }

    @Test
    fun catalogReviewCoordinator_deduplicatesReviewsAndResolvesCloudGallery() {
        assertNotNull(CatalogReviewCoordinator.validateReviewComment("ok"))
        assertNull(CatalogReviewCoordinator.validateReviewComment("Beautiful glaze work"))

        val localReviews = listOf(
            ProductReview(
                id = "rev_local",
                productId = "p1",
                reviewerId = "b1",
                reviewerName = "Meera",
                rating = 4,
                comment = "Nice vase",
                isVerifiedBuyer = true,
                createdAtLabel = "2026-12-20"
            )
        )
        val remoteReviews = listOf(
            ProductReview(
                id = "rev_remote",
                productId = "p1",
                reviewerId = "b1",
                reviewerName = "Meera",
                rating = 5,
                comment = "Even better in person!",
                createdAtLabel = "2026-12-21"
            )
        )
        val mergedReviews = CatalogReviewCoordinator.mergeReviews(local = localReviews, remote = remoteReviews)
        assertEquals(1, mergedReviews.size)
        assertEquals(5, mergedReviews[0].rating)
        assertTrue(mergedReviews[0].isVerifiedBuyer)

        val product = Product(
            id = "p1",
            sellerId = "s1",
            sellerName = "Asha",
            sellerLocation = "Jaipur",
            title = "Vase",
            category = CraftCategory.POTTERY,
            description = "Hand painted",
            priceInr = 1200.0,
            availableQuantity = 3,
            tags = listOf("pottery"),
            status = ProductStatus.PUBLISHED,
            imageResId = null,
            additionalImageUris = listOf("https://cdn.example.com/g1.jpg")
        )
        val enriched = CatalogReviewCoordinator.enrichProduct(
            product = product,
            localGalleryMap = mapOf("p1" to listOf("https://cdn.example.com/stale.jpg", "file:///tmp/pending.jpg")),
            allReviews = mergedReviews,
            resolvedSellerAvatarUrl = "https://cdn.example.com/avatar.jpg"
        )
        assertEquals(listOf("https://cdn.example.com/g1.jpg", "file:///tmp/pending.jpg"), enriched.additionalImageUris)
        assertEquals(5.0, enriched.averageRating, 0.01)
        assertEquals(1, enriched.reviewCount)
    }

    @Test
    fun supabaseMappers_roundTripGalleryAndReviewsAndDetectMissingRpc() {
        val product = Product(
            id = "p_1",
            sellerId = "s_1",
            sellerName = "Asha",
            sellerLocation = "Jaipur",
            title = "Blue Bowl",
            category = CraftCategory.POTTERY,
            description = "Handcrafted bowl",
            priceInr = 950.0,
            availableQuantity = 4,
            tags = listOf("blue pottery"),
            status = ProductStatus.PUBLISHED,
            imageResId = null,
            localImageUri = "https://cdn.example.com/main.jpg",
            additionalImageUris = listOf("https://cdn.example.com/g1.jpg", "file:///tmp/local_only.jpg")
        )
        val jsonWithGallery = product.toProductJson(includeGalleryField = true)
        assertTrue(jsonWithGallery.has("additional_image_urls"))
        val parsed = jsonWithGallery.toProduct()
        assertEquals(listOf("https://cdn.example.com/g1.jpg"), parsed.additionalImageUris)

        val jsonLegacy = product.toProductJson(includeGalleryField = false)
        assertFalse(jsonLegacy.has("additional_image_urls"))

        val review = ProductReview(
            id = "r_1",
            productId = "p_1",
            reviewerId = "b_1",
            reviewerName = "Riya",
            rating = 5,
            comment = "Authentic handmade finish!",
            createdAtLabel = "2026-12-22"
        )
        val roundTripReview = review.toProductReviewJson().toProductReview()
        assertEquals(review.id, roundTripReview.id)
        assertEquals(review.productId, roundTripReview.productId)
        assertEquals(review.rating, roundTripReview.rating)
        assertEquals(review.comment, roundTripReview.comment)

        assertTrue(
            SupabaseMappers.isMissingFunctionError(
                DataError.NotFound(
                    message = "Could not find the function public.get_seller_whatsapp in the schema cache",
                    httpStatusCode = 404,
                    serverErrorCode = "PGRST202"
                )
            )
        )
    }

    @Test
    fun localMarketplaceStore_preservesAddressFieldsInQueuedUpsertProfile() {
        val context = RuntimeEnvironment.getApplication()
        val store = LocalMarketplaceStore(context)
        val op = PendingSyncOperation.UpsertProfile(
            id = "profile_u1",
            userId = "u1",
            profile = UserProfile(
                id = "u1",
                fullName = "Pranav Parmar",
                phoneNumber = "+918511047724",
                email = "pranav@example.com",
                role = UserRole.SELLER,
                studioOrCity = "Vadodara",
                bio = "Handcrafted studio",
                isOnboarded = true,
                shippingAddress = "Dabka Padra",
                city = "Vadodara",
                state = "Gujarat",
                pinCode = "391440"
            )
        )
        store.savePendingSyncQueue(listOf(op))
        val loaded = store.loadPendingSyncQueue()
        assertEquals(1, loaded.size)
        val restored = loaded[0] as PendingSyncOperation.UpsertProfile
        assertEquals("Dabka Padra", restored.profile.shippingAddress)
        assertEquals("Vadodara", restored.profile.city)
        assertEquals("Gujarat", restored.profile.state)
        assertEquals("391440", restored.profile.pinCode)
    }
}
