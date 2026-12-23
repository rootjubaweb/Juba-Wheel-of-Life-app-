package com.example.data.remote

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class GoogleBookItem(
    val id: String,
    val title: String,
    val authors: String,
    val pageCount: Int,
    val thumbnailUrl: String?,
    val description: String
)

object GoogleBooksService {
    private const val TAG = "GoogleBooksService"

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    val foundationalBooks: List<GoogleBookItem> = listOf(
        GoogleBookItem(
            id = "juba_core_1",
            title = "إدارة الحياة",
            authors = "جهاد الطقاطقة",
            pageCount = 260,
            thumbnailUrl = null,
            description = "المرجع التأسيسي لنظام عجلة الحياة وبناء الأهداف المتوازنة في JUBA OS 2.1."
        ),
        GoogleBookItem(
            id = "juba_core_2",
            title = "فن إدارة الحياة",
            authors = "د. شافع النيادي",
            pageCount = 240,
            thumbnailUrl = null,
            description = "منهجية عملية لتطوير الذات، الذكاء العاطفي، وتوازن الأدوار الحياتية."
        )
    )

    suspend fun searchBooks(query: String): List<GoogleBookItem> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isEmpty()) return@withContext emptyList()
        try {
            val encoded = URLEncoder.encode(clean, "UTF-8")
            val url = "https://www.googleapis.com/books/v1/volumes?q=$encoded&maxResults=8"
            val req = Request.Builder().url(url).get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext emptyList()
                val body = resp.body?.string().orEmpty()
                val items = JSONObject(body).optJSONArray("items") ?: return@withContext emptyList()
                val list = mutableListOf<GoogleBookItem>()
                for (i in 0 until items.length()) {
                    val item = items.optJSONObject(i) ?: continue
                    val info = item.optJSONObject("volumeInfo") ?: continue
                    val title = info.optString("title", "").ifBlank { continue }
                    val authorsArr = info.optJSONArray("authors")
                    val authors = if (authorsArr != null && authorsArr.length() > 0) {
                        (0 until authorsArr.length()).mapNotNull { authorsArr.optString(it) }.joinToString("، ")
                    } else "مؤلف غير محدد"
                    val pages = info.optInt("pageCount", 0)
                    val rawThumb = info.optJSONObject("imageLinks")?.optString("thumbnail")
                    val secureThumb = rawThumb?.replace("http://", "https://")
                    val desc = info.optString("description", "").take(260)
                    list.add(
                        GoogleBookItem(
                            id = item.optString("id", "gb_$i"),
                            title = title,
                            authors = authors,
                            pageCount = pages,
                            thumbnailUrl = secureThumb,
                            description = desc
                        )
                    )
                }
                list
            }
        } catch (e: Exception) {
            Log.w(TAG, "Google Books search failed: ${e.message}")
            emptyList()
        }
    }
}
