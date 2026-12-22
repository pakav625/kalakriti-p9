package com.example.data.supabase.repositories

import com.example.data.repository.CategoryRecord
import com.example.data.repository.CategoryRepository
import com.example.data.repository.DataResult
import com.example.data.supabase.SupabaseRestClient
import com.example.data.supabase.repositories.SupabaseMappers.toCategoryRecord

private const val TABLE_CATEGORIES = "categories"

/** Supabase PostgreSQL repository for `public.categories`. */
class SupabaseCategoryRepository(
    private val client: SupabaseRestClient
) : CategoryRepository {

    override suspend fun getCategories(): DataResult<List<CategoryRecord>> =
        client.getArray(
            table = TABLE_CATEGORIES,
            queryParams = listOf(
                "select" to "*",
                "order" to "sort_order.asc"
            ),
            requireAuth = false
        ).map { arr ->
            (0 until arr.length()).map { idx -> arr.getJSONObject(idx).toCategoryRecord() }
        }
}
