package com.example.litemanga

import android.content.Context
import android.content.res.Resources
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

val BG = 0xFF15141B.toInt()
val Int.dp get() = (this * Resources.getSystem().displayMetrics.density).toInt()

object Api {
    data class Manga(val id: String, val title: String, val cover: String)
    data class Chapter(val id: String, val label: String)

    private val http = OkHttpClient()
    private const val B = "https://api.mangadex.org"

    private fun get(url: String): JSONObject =
        http.newCall(Request.Builder().url(url).header("User-Agent", "LiteManga/1.0").build())
            .execute().use { JSONObject(it.body!!.string()) }

    suspend fun manga(q: String): List<Manga> = withContext(Dispatchers.IO) {
        val u = "$B/manga?limit=30&includes[]=cover_art&contentRating[]=safe&contentRating[]=suggestive" +
            "&order[followedCount]=desc&hasAvailableChapters=true&availableTranslatedLanguage[]=en" +
            if (q.isBlank()) "" else "&title=" + URLEncoder.encode(q, "UTF-8")
        val a = get(u).getJSONArray("data")
        (0 until a.length()).map { i ->
            val m = a.getJSONObject(i)
            val t = m.getJSONObject("attributes").getJSONObject("title")
            val title = t.optString("en").ifEmpty { t.keys().asSequence().firstOrNull()?.let { t.getString(it) } ?: "?" }
            var file = ""
            val rel = m.getJSONArray("relationships")
            for (j in 0 until rel.length()) {
                val r = rel.getJSONObject(j)
                if (r.getString("type") == "cover_art") file = r.optJSONObject("attributes")?.optString("fileName") ?: ""
            }
            val id = m.getString("id")
            Manga(id, title, "https://uploads.mangadex.org/covers/$id/$file.256.jpg")
        }
    }

    suspend fun chapters(mangaId: String): List<Chapter> = withContext(Dispatchers.IO) {
        val a = get("$B/manga/$mangaId/feed?limit=500&translatedLanguage[]=en&order[chapter]=asc").getJSONArray("data")
        (0 until a.length()).map { a.getJSONObject(it) }
            .filter { it.getJSONObject("attributes").optInt("pages") > 0 }
            .map {
                val at = it.getJSONObject("attributes")
                Chapter(it.getString("id"), "Ch. ${at.optString("chapter", "?")} ${at.optString("title", "").takeIf { s -> s != "null" } ?: ""}".trim())
            }.distinctBy { it.label }
    }

    // data-saver images: smaller downloads and easier on a 1 GB phone
    suspend fun pages(chapterId: String): List<String> = withContext(Dispatchers.IO) {
        val j = get("$B/at-home/server/$chapterId")
        val ch = j.getJSONObject("chapter")
        val files: JSONArray = ch.getJSONArray("dataSaver")
        (0 until files.length()).map { "${j.getString("baseUrl")}/data-saver/${ch.getString("hash")}/${files.getString(it)}" }
    }
}

object Lib {
    private fun p(c: Context) = c.getSharedPreferences("lib", 0)
    fun all(c: Context): List<Api.Manga> {
        val a = JSONArray(p(c).getString("l", "[]"))
        return (0 until a.length()).map { a.getJSONObject(it).let { o -> Api.Manga(o.getString("id"), o.getString("title"), o.getString("cover")) } }
    }
    fun has(c: Context, id: String) = all(c).any { it.id == id }
    fun toggle(c: Context, m: Api.Manga) {
        val l = all(c).toMutableList()
        if (!l.removeAll { it.id == m.id }) l.add(m)
        val a = JSONArray()
        l.forEach { a.put(JSONObject().put("id", it.id).put("title", it.title).put("cover", it.cover)) }
        p(c).edit().putString("l", a.toString()).apply()
    }
}
