package com.example.data.repository

import com.example.R
import com.example.domain.model.ActivityItem
import com.example.domain.model.ChatMessage
import com.example.domain.model.Conversation
import com.example.domain.model.CraftCategory
import com.example.domain.model.Enquiry
import com.example.domain.model.EnquiryStatus
import com.example.domain.model.Product
import com.example.domain.model.ProductStatus
import com.example.domain.model.UserProfile
import com.example.domain.model.UserRole
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID

/**
 * Temporary in-memory repository containing clearly identifiable demo records
 * while Supabase backend integration is pending.
 */
class DemoKalakrutiRepository : KalakrutiRepository {
    override val isDemoDataSource: Boolean = true

    private val _products = MutableStateFlow(seedProducts())
    override val products: StateFlow<List<Product>> = _products.asStateFlow()

    private val _enquiries = MutableStateFlow(seedEnquiries())
    override val enquiries: StateFlow<List<Enquiry>> = _enquiries.asStateFlow()

    private val _conversations = MutableStateFlow(seedConversations())
    override val conversations: StateFlow<List<Conversation>> = _conversations.asStateFlow()

    private val _messagesByConversation = MutableStateFlow(seedMessages())
    override val messagesByConversation: StateFlow<Map<String, List<ChatMessage>>> =
        _messagesByConversation.asStateFlow()

    private val _savedProductIds = MutableStateFlow(setOf("prod_blue_pottery"))
    override val savedProductIds: StateFlow<Set<String>> = _savedProductIds.asStateFlow()

    private val _sellerActivity = MutableStateFlow(seedActivity())
    override val sellerActivity: StateFlow<List<ActivityItem>> = _sellerActivity.asStateFlow()

    override fun upsertProduct(product: Product) {
        _products.update { current ->
            val exists = current.any { it.id == product.id }
            if (exists) {
                current.map { if (it.id == product.id) product else it }
            } else {
                listOf(product) + current
            }
        }
        val actionTitle = if (product.status == ProductStatus.PUBLISHED) {
            "Listed \"${product.title}\""
        } else {
            "Saved draft \"${product.title}\""
        }
        _sellerActivity.update { list ->
            listOf(
                ActivityItem(
                    id = "act_${UUID.randomUUID().toString().take(8)}",
                    title = actionTitle,
                    subtitle = "${product.category.displayName} • Qty ${product.availableQuantity}",
                    timestamp = "Just now"
                )
            ) + list.take(11)
        }
    }

    override fun deleteProduct(productId: String) {
        val removed = _products.value.firstOrNull { it.id == productId }
        _products.update { current -> current.filterNot { it.id == productId } }
        _savedProductIds.update { ids -> ids - productId }
        if (removed != null) {
            _sellerActivity.update { list ->
                listOf(
                    ActivityItem(
                        id = "act_${UUID.randomUUID().toString().take(8)}",
                        title = "Removed \"${removed.title}\"",
                        subtitle = "Deleted from studio inventory",
                        timestamp = "Just now"
                    )
                ) + list.take(11)
            }
        }
    }

    override fun toggleSavedProduct(productId: String) {
        _savedProductIds.update { ids ->
            if (productId in ids) ids - productId else ids + productId
        }
    }

    override fun createEnquiry(
        product: Product,
        buyerProfile: UserProfile,
        message: String,
        requestedQuantity: Int
    ): Enquiry {
        val conversation = openOrCreateConversation(product, buyerProfile)
        sendMessage(conversation.id, buyerProfile, message)
        val enquiry = Enquiry(
            id = "enq_${UUID.randomUUID().toString().take(8)}",
            productId = product.id,
            productTitle = product.title,
            productImageResId = product.imageResId,
            productImageUri = product.localImageUri,
            buyerId = buyerProfile.id,
            buyerName = buyerProfile.fullName,
            sellerId = product.sellerId,
            sellerName = product.sellerName,
            message = message,
            requestedQuantity = requestedQuantity.coerceAtLeast(1),
            status = EnquiryStatus.PENDING,
            createdAtLabel = "Just now",
            conversationId = conversation.id
        )
        _enquiries.update { current -> listOf(enquiry) + current }
        _sellerActivity.update { list ->
            listOf(
                ActivityItem(
                    id = "act_${UUID.randomUUID().toString().take(8)}",
                    title = "New enquiry from ${buyerProfile.fullName}",
                    subtitle = "${product.title} • Qty $requestedQuantity",
                    timestamp = "Just now"
                )
            ) + list.take(11)
        }
        return enquiry
    }

    override fun openOrCreateConversation(
        product: Product,
        buyerProfile: UserProfile
    ): Conversation {
        val existing = _conversations.value.firstOrNull {
            it.productId == product.id && it.sellerId == product.sellerId
        }
        if (existing != null) return existing

        val newConversation = Conversation(
            id = "conv_${UUID.randomUUID().toString().take(8)}",
            buyerId = buyerProfile.id,
            buyerName = buyerProfile.fullName,
            sellerId = product.sellerId,
            sellerName = product.sellerName,
            sellerLocation = product.sellerLocation,
            productId = product.id,
            productTitle = product.title,
            productImageResId = product.imageResId,
            productImageUri = product.localImageUri,
            lastMessage = "Started conversation about ${product.title}",
            lastTimestamp = "Just now",
            unreadForBuyer = false,
            unreadForSeller = true
        )
        _conversations.update { listOf(newConversation) + it }
        return newConversation
    }

    override fun sendMessage(
        conversationId: String,
        senderProfile: UserProfile,
        body: String
    ): ChatMessage {
        val trimmed = body.trim()
        val msg = ChatMessage(
            id = "msg_${UUID.randomUUID().toString().take(8)}",
            conversationId = conversationId,
            senderId = senderProfile.id,
            senderName = senderProfile.fullName,
            body = trimmed,
            timestamp = "Just now",
            isFromCurrentRole = true
        )
        _messagesByConversation.update { map ->
            val current = map[conversationId].orEmpty()
            map + (conversationId to (current + msg))
        }
        _conversations.update { list ->
            list.map { conv ->
                if (conv.id == conversationId) {
                    conv.copy(
                        lastMessage = trimmed,
                        lastTimestamp = "Just now",
                        unreadForBuyer = senderProfile.role == UserRole.SELLER,
                        unreadForSeller = senderProfile.role == UserRole.BUYER
                    )
                } else {
                    conv
                }
            }
        }
        if (senderProfile.role == UserRole.SELLER) {
            _enquiries.update { list ->
                list.map { enq ->
                    if (enq.conversationId == conversationId && enq.status == EnquiryStatus.PENDING) {
                        enq.copy(status = EnquiryStatus.REPLIED)
                    } else enq
                }
            }
        }
        return msg
    }

    override fun markConversationRead(conversationId: String, role: UserRole) {
        _conversations.update { list ->
            list.map { conv ->
                if (conv.id == conversationId) {
                    if (role == UserRole.BUYER) conv.copy(unreadForBuyer = false)
                    else conv.copy(unreadForSeller = false)
                } else {
                    conv
                }
            }
        }
    }

    override fun resetDemoData() {
        _products.value = seedProducts()
        _enquiries.value = seedEnquiries()
        _conversations.value = seedConversations()
        _messagesByConversation.value = seedMessages()
        _savedProductIds.value = setOf("prod_blue_pottery")
        _sellerActivity.value = seedActivity()
    }

    private fun seedProducts(): List<Product> = listOf(
        Product(
            id = "prod_blue_pottery",
            sellerId = "seller_demo_01",
            sellerName = "Meera Kumari",
            sellerLocation = "Jaipur, Rajasthan",
            title = "Hand-Painted Jaipur Blue Pottery Vase",
            category = CraftCategory.POTTERY,
            description = "Wheel-free quartz ceramic vase crafted in the traditional Jaipur style, finished with cobalt mineral florals and a delicate antique brass-toned rim. Fired at low temperature for luminous ivory depth.",
            priceInr = 2850.0,
            availableQuantity = 9,
            tags = listOf("jaipur pottery", "ceramic vase", "blue floral", "home decor", "handmade"),
            status = ProductStatus.PUBLISHED,
            imageResId = R.drawable.img_jaipur_pottery,
            createdAtLabel = "2 days ago",
            isFeatured = true,
            isRecommended = true,
            materialsNote = "Quartz stone powder, natural cobalt pigment, lead-free glaze"
        ),
        Product(
            id = "prod_banarasi_silk",
            sellerId = "seller_demo_01",
            sellerName = "Meera Kumari",
            sellerLocation = "Varanasi, Uttar Pradesh",
            title = "Maroon Katan Banarasi Silk Saree",
            category = CraftCategory.HANDLOOM,
            description = "Heirloom handloom saree woven over fourteen days in deep sindoor maroon with antique gold paisley zari borders. Soft lustrous drape suited for festive gatherings and bridal trousseaus.",
            priceInr = 14500.0,
            availableQuantity = 4,
            tags = listOf("banarasi silk", "zari border", "handloom", "maroon saree", "heirloom"),
            status = ProductStatus.PUBLISHED,
            imageResId = R.drawable.img_banarasi_silk,
            createdAtLabel = "4 days ago",
            isFeatured = true,
            isRecommended = true,
            materialsNote = "Pure mulberry Katan silk, tested antique gold zari"
        ),
        Product(
            id = "prod_peacock_diya",
            sellerId = "seller_demo_01",
            sellerName = "Meera Kumari",
            sellerLocation = "Moradabad, Uttar Pradesh",
            title = "Carved Brass Peacock Oil Lamp (Diya)",
            category = CraftCategory.METALCRAFT,
            description = "Solid sand-cast brass diya featuring a finely chased peacock crest and lotus petal bowl. Hand-rubbed antique patina warms gently with every lighting.",
            priceInr = 1650.0,
            availableQuantity = 15,
            tags = listOf("brass diya", "peacock lamp", "pooja decor", "moradabad", "gifting"),
            status = ProductStatus.PUBLISHED,
            imageResId = R.drawable.img_brass_dhokra,
            createdAtLabel = "1 week ago",
            isFeatured = true,
            isRecommended = false,
            materialsNote = "Solid virgin brass, hand-chiseled antique finish"
        ),
        Product(
            id = "prod_terracotta_combo",
            sellerId = "seller_kutch_02",
            sellerName = "Raghav Prajapati",
            sellerLocation = "Bhuj, Gujarat",
            title = "Heritage Terracotta & Loom Gift Set",
            category = CraftCategory.POTTERY,
            description = "Curated studio collection pairing a pit-fired terracotta kalash vessel with a miniature brass lamp and maroon zari accent cloth for housewarmings.",
            priceInr = 3900.0,
            availableQuantity = 6,
            tags = listOf("terracotta", "gift set", "indian craft", "festive", "kutch"),
            status = ProductStatus.PUBLISHED,
            imageResId = R.drawable.img_welcome_hero,
            createdAtLabel = "5 days ago",
            isFeatured = false,
            isRecommended = true,
            materialsNote = "Natural alluvial clay, brass, handwoven cotton-silk"
        ),
        Product(
            id = "prod_zari_stole_draft",
            sellerId = "seller_demo_01",
            sellerName = "Meera Kumari",
            sellerLocation = "Varanasi, Uttar Pradesh",
            title = "Zari Border Festive Dupatta (Draft)",
            category = CraftCategory.HANDLOOM,
            description = "Handwoven maroon silk-blend dupatta with minimal gold buttis and delicate tasseled edges.",
            priceInr = 4200.0,
            availableQuantity = 3,
            tags = listOf("dupatta", "festive weave", "maroon", "zari"),
            status = ProductStatus.DRAFT,
            imageResId = R.drawable.img_banarasi_silk,
            createdAtLabel = "Yesterday",
            isFeatured = false,
            isRecommended = false,
            materialsNote = "Silk-cotton blend, hand-knotted fringe"
        )
    )

    private fun seedConversations(): List<Conversation> = listOf(
        Conversation(
            id = "conv_pottery_01",
            buyerId = "buyer_demo_01",
            buyerName = "Ananya Verma",
            sellerId = "seller_demo_01",
            sellerName = "Meera Kumari",
            sellerLocation = "Jaipur, Rajasthan",
            productId = "prod_blue_pottery",
            productTitle = "Hand-Painted Jaipur Blue Pottery Vase",
            productImageResId = R.drawable.img_jaipur_pottery,
            productImageUri = null,
            lastMessage = "Namaste! Yes, it holds water safely for fresh blooms.",
            lastTimestamp = "10:42 AM",
            unreadForBuyer = true,
            unreadForSeller = false
        ),
        Conversation(
            id = "conv_diya_02",
            buyerId = "buyer_demo_02",
            buyerName = "Vikram Nair",
            sellerId = "seller_demo_01",
            sellerName = "Meera Kumari",
            sellerLocation = "Moradabad, Uttar Pradesh",
            productId = "prod_peacock_diya",
            productTitle = "Carved Brass Peacock Oil Lamp (Diya)",
            productImageResId = R.drawable.img_brass_dhokra,
            productImageUri = null,
            lastMessage = "Could you share pricing for a set of 12 diyas for Diwali gifting?",
            lastTimestamp = "Yesterday",
            unreadForBuyer = false,
            unreadForSeller = true
        )
    )

    private fun seedMessages(): Map<String, List<ChatMessage>> = mapOf(
        "conv_pottery_01" to listOf(
            ChatMessage(
                id = "m1",
                conversationId = "conv_pottery_01",
                senderId = "buyer_demo_01",
                senderName = "Ananya Verma",
                body = "Hello Meera ji! Is the Jaipur Blue Pottery vase glazed inside so I can use fresh flowers?",
                timestamp = "10:15 AM"
            ),
            ChatMessage(
                id = "m2",
                conversationId = "conv_pottery_01",
                senderId = "seller_demo_01",
                senderName = "Meera Kumari",
                body = "Namaste! Yes, it holds water safely for fresh blooms. Each piece is double-glazed and packed in cushioned kraft boxes.",
                timestamp = "10:42 AM"
            )
        ),
        "conv_diya_02" to listOf(
            ChatMessage(
                id = "m3",
                conversationId = "conv_diya_02",
                senderId = "buyer_demo_02",
                senderName = "Vikram Nair",
                body = "Could you share pricing for a set of 12 diyas for Diwali gifting?",
                timestamp = "Yesterday"
            )
        )
    )

    private fun seedEnquiries(): List<Enquiry> = listOf(
        Enquiry(
            id = "enq_01",
            productId = "prod_blue_pottery",
            productTitle = "Hand-Painted Jaipur Blue Pottery Vase",
            productImageResId = R.drawable.img_jaipur_pottery,
            productImageUri = null,
            buyerId = "buyer_demo_01",
            buyerName = "Ananya Verma",
            sellerId = "seller_demo_01",
            sellerName = "Meera Kumari",
            message = "Interested in 2 vases for our living room console. Do you ship to Bengaluru?",
            requestedQuantity = 2,
            status = EnquiryStatus.REPLIED,
            createdAtLabel = "2 hours ago",
            conversationId = "conv_pottery_01"
        ),
        Enquiry(
            id = "enq_02",
            productId = "prod_peacock_diya",
            productTitle = "Carved Brass Peacock Oil Lamp (Diya)",
            productImageResId = R.drawable.img_brass_dhokra,
            productImageUri = null,
            buyerId = "buyer_demo_02",
            buyerName = "Vikram Nair",
            sellerId = "seller_demo_01",
            sellerName = "Meera Kumari",
            message = "Could you share pricing for a set of 12 diyas for Diwali gifting?",
            requestedQuantity = 12,
            status = EnquiryStatus.PENDING,
            createdAtLabel = "Yesterday",
            conversationId = "conv_diya_02"
        )
    )

    private fun seedActivity(): List<ActivityItem> = listOf(
        ActivityItem(
            id = "a1",
            title = "New enquiry from Vikram Nair",
            subtitle = "Carved Brass Peacock Oil Lamp • Qty 12",
            timestamp = "Yesterday"
        ),
        ActivityItem(
            id = "a2",
            title = "Replied to Ananya Verma",
            subtitle = "Jaipur Blue Pottery Vase",
            timestamp = "2 hours ago"
        ),
        ActivityItem(
            id = "a3",
            title = "Saved draft Zari Border Dupatta",
            subtitle = "Handloom & Textiles • Qty 3",
            timestamp = "Yesterday"
        )
    )
}
