package com.example.data.repository

import com.example.domain.model.ActivityItem
import com.example.domain.model.ChatMessage
import com.example.domain.model.Conversation
import com.example.domain.model.Enquiry
import com.example.domain.model.Product
import com.example.domain.model.UserProfile
import com.example.domain.model.UserRole
import kotlinx.coroutines.flow.StateFlow

/**
 * Central data-access contract for Kalakruti.
 * Swap [DemoKalakrutiRepository] with a Supabase-backed implementation
 * (`SupabaseKalakrutiRepository`) without modifying any UI or ViewModel logic.
 */
interface KalakrutiRepository {
    val isDemoDataSource: Boolean

    val products: StateFlow<List<Product>>
    val enquiries: StateFlow<List<Enquiry>>
    val conversations: StateFlow<List<Conversation>>
    val messagesByConversation: StateFlow<Map<String, List<ChatMessage>>>
    val savedProductIds: StateFlow<Set<String>>
    val sellerActivity: StateFlow<List<ActivityItem>>

    fun upsertProduct(product: Product)
    fun deleteProduct(productId: String)
    fun toggleSavedProduct(productId: String)

    fun createEnquiry(
        product: Product,
        buyerProfile: UserProfile,
        message: String,
        requestedQuantity: Int
    ): Enquiry

    fun openOrCreateConversation(
        product: Product,
        buyerProfile: UserProfile
    ): Conversation

    fun sendMessage(
        conversationId: String,
        senderProfile: UserProfile,
        body: String
    ): ChatMessage

    fun markConversationRead(conversationId: String, role: UserRole)
    fun resetDemoData()
}
