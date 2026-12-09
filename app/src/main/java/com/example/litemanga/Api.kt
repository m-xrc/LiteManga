package com.example.litemanga

import android.content.Context
import android.content.res.Resources
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder

val BG = 0xFF15141B.toInt()
val Int.dp get() = (this * Resources.getSystem().displayMetrics.density).toInt()

object Api {
    data class Manga(val id: String, val title: String, val cover: String)
    data class Chapter(val id: String, val label: String)
    data class Info(val desc: String, val status: String)

    val http = OkHttpClient()
    private const val B = "https://api.mangadex.org"

    private fun get(url: String): JSONObject =
        http.newCall(Request.Builder().url(url).header("User-Agent", "LiteManga/1.0").build())
            .execute().use { JSONObject(it.body!!.string()) }

    private fun str(o: JSONObject, k: String) = o.optString(k, "").let { if (it == "null") "" else it }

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

    suspend fun info(id: String): Info = withContext(Dispatchers.IO) {
        val a = get("$B/manga/$id").getJSONObject("data").getJSONObject("attributes")
        Info(a.optJSONObject("description")?.optString("en") ?: "", str(a, "status"))
    }

    suspend fun chapters(id: String): List<Chapter> = withContext(Dispatchers.IO) {
        val out = mutableListOf<JSONObject>()
        var offset = 0
        while (true) {
            val j = get("$B/manga/$id/feed?limit=500&offset=$offset&translatedLanguage[]=en&order[chapter]=asc")
            val a = j.getJSONArray("data")
            for (i in 0 until a.length()) out.add(a.getJSONObject(i))
            offset += 500
            if (a.length() == 0 || offset >= j.optInt("total")) break
        }
        out.filter { it.getJSONObject("attributes").optInt("pages") > 0 }.map {
            val at = it.getJSONObject("attributes")
            val num = str(at, "chapter").ifEmpty { "?" }
            Chapter(it.getString("id"), "Ch. $num ${str(at, "title")}".trim())
        }.distinctBy { it.label }
    }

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

object Dl {
    private fun root(c: Context) = File(c.filesDir, "dl").also { it.mkdirs() }
    fun has(c: Context, ch: String) = File(root(c), ch).isDirectory
    fun files(c: Context, ch: String): List<File> = File(root(c), ch).listFiles()?.sortedBy { it.name } ?: emptyList()
    fun delete(c: Context, ch: String) { File(root(c), ch).deleteRecursively() }

    fun saveChapters(c: Context, id: String, l: List<Api.Chapter>) {
        val a = JSONArray()
        l.forEach { a.put(JSONObject().put("id", it.id).put("l", it.label)) }
        File(c.filesDir, "ch_$id.json").writeText(a.toString())
    }
    fun loadChapters(c: Context, id: String): List<Api.Chapter> {
        val f = File(c.filesDir, "ch_$id.json")
        if (!f.exists()) return emptyList()
        val a = JSONArray(f.readText())
        return (0 until a.length()).map { a.getJSONObject(it).let { o -> Api.Chapter(o.getString("id"), o.getString("l")) } }
    }

    suspend fun download(c: Context, ch: String): Boolean = withContext(Dispatchers.IO) {
        val tmp = File(root(c), "$ch.tmp")
        tmp.deleteRecursively(); tmp.mkdirs()
        try {
            val urls = Api.pages(ch)
            urls.forEachIndexed { i, u ->
                Api.http.newCall(Request.Builder().url(u).build()).execute().use { r ->
                    if (!r.isSuccessful) throw Exception("HTTP ${r.code}")
                    File(tmp, "%04d".format(i)).writeBytes(r.body!!.bytes())
                }
            }
            tmp.renameTo(File(root(c), ch))
        } catch (e: Exception) { tmp.deleteRecursively(); false }
    }
}
