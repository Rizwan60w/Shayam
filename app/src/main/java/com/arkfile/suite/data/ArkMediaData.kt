package com.arkfile.suite.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import com.arkfile.suite.model.LyricsLine
import com.arkfile.suite.model.MediaFile
import com.arkfile.suite.model.RadioCategory
import com.arkfile.suite.model.RadioStation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

object ThumbCache {
    private val cache = object : LruCache<String, Bitmap>(64) {}

    suspend fun load(context: Context, uri: Uri, isVideo: Boolean): Bitmap? = withContext(Dispatchers.IO) {
        val key = uri.toString()
        val cached = cache.get(key)
        if (cached != null) cached
        else {
            var mmr: MediaMetadataRetriever? = null
            try {
                mmr = MediaMetadataRetriever()
                mmr.setDataSource(context, uri)
                val bmp = if (isVideo) mmr.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                else mmr.embeddedPicture?.let { bytes ->
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = 2 })
                }
                if (bmp != null) {
                    val scaled = Bitmap.createScaledBitmap(bmp, 192, 192, true)
                    cache.put(key, scaled)
                    scaled
                } else null
            } catch (_: Throwable) { null } finally { try { mmr?.release() } catch (_: Throwable) {} }
        }
    }
}

object LyricsEngine {
    private val timeRegex = Regex("""\[(\d{1,2}):(\d{2})(?:\.(\d{1,3}))?]""")

    fun parseLrcText(raw: String): List<LyricsLine> {
        val out = mutableListOf<LyricsLine>()
        for (line in raw.lines()) {
            val matches = timeRegex.findAll(line).toList()
            val clean = line.replace(timeRegex, "").trim()
            if (matches.isEmpty()) {
                if (clean.isNotBlank() && !clean.startsWith("[")) out.add(LyricsLine(0L, clean))
            } else if (clean.isNotBlank()) {
                for (m in matches) {
                    val min = m.groupValues[1].toLongOrNull() ?: 0L
                    val sec = m.groupValues[2].toLongOrNull() ?: 0L
                    val f = m.groupValues[3]
                    val ms = when (f.length) {
                        1 -> (f.toLongOrNull() ?: 0L) * 100L
                        2 -> (f.toLongOrNull() ?: 0L) * 10L
                        3 -> f.toLongOrNull() ?: 0L
                        else -> 0L
                    }
                    out.add(LyricsLine(min * 60_000L + sec * 1_000L + ms, clean))
                }
            }
        }
        return out.sortedBy { it.timeMs }
    }

    private fun cacheFileFor(context: Context, file: MediaFile): File {
        val dir = File(context.filesDir, "lyrics_cache").apply { mkdirs() }
        val key = kotlin.math.abs("${file.id}_${file.title}".hashCode()).toString(16)
        return File(dir, "$key.lrc")
    }

    suspend fun findLocalOrCached(context: Context, file: MediaFile): List<LyricsLine> = withContext(Dispatchers.IO) {
        var found: List<LyricsLine> = emptyList()
        if (file.filePath.isNotBlank()) {
            try {
                val af = File(file.filePath)
                val base = af.nameWithoutExtension
                val parent = af.parentFile
                if (parent != null) {
                    for (cand in listOf(File(parent, "$base.lrc"), File(parent, "$base.LRC"), File(parent, "$base.txt"))) {
                        if (cand.exists() && cand.canRead() && cand.length() < 512_000L) {
                            found = parseLrcText(cand.readText(Charsets.UTF_8))
                            break
                        }
                    }
                }
            } catch (_: Throwable) {}
        }
        if (found.isEmpty()) {
            try {
                val cached = cacheFileFor(context, file)
                if (cached.exists() && cached.length() in 10L..512_000L) found = parseLrcText(cached.readText(Charsets.UTF_8))
            } catch (_: Throwable) {}
        }
        found
    }

    suspend fun fetchOnline(context: Context, file: MediaFile): List<LyricsLine> = withContext(Dispatchers.IO) {
        val cleanTitle = file.title.replace(Regex("""\([^)]*\)|\[[^]]*]"""), "").replace(Regex("""\.(mp3|m4a|flac|ogg|wav)$""", RegexOption.IGNORE_CASE), "").trim()
        if (cleanTitle.isBlank()) emptyList()
        else {
            val cleanArtist = if (file.artist == "Unknown Artist") "" else file.artist.trim()
            val durSec = (file.durationMs / 1000L).toInt().coerceAtLeast(0)
            fun httpGet(urlStr: String): String? {
                var conn: HttpURLConnection? = null
                return try {
                    conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 8000; readTimeout = 8000; setRequestProperty("User-Agent", "ArkFile/1.0")
                    }
                    if (conn.responseCode == 200) conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() } else null
                } catch (_: Throwable) { null } finally { try { conn?.disconnect() } catch (_: Throwable) {} }
            }
            var result: List<LyricsLine> = emptyList()
            try {
                val eTitle = URLEncoder.encode(cleanTitle, "UTF-8")
                val eArtist = URLEncoder.encode(cleanArtist, "UTF-8")
                if (cleanArtist.isNotBlank() && durSec > 10) {
                    val exact = httpGet("https://lrclib.net/api/get?track_name=$eTitle&artist_name=$eArtist&duration=$durSec")
                    if (!exact.isNullOrBlank()) {
                        val o = JSONObject(exact)
                        val lrc = o.optString("syncedLyrics", "").ifBlank { o.optString("plainLyrics", "") }
                        if (lrc.isNotBlank()) {
                            try { cacheFileFor(context, file).writeText(lrc, Charsets.UTF_8) } catch (_: Throwable) {}
                            result = parseLrcText(lrc)
                        }
                    }
                }
                if (result.isEmpty()) {
                    val q = URLEncoder.encode(if (cleanArtist.isNotBlank()) "$cleanTitle $cleanArtist" else cleanTitle, "UTF-8")
                    val sr = httpGet("https://lrclib.net/api/search?q=$q")
                    if (!sr.isNullOrBlank()) {
                        val arr = JSONArray(sr)
                        if (arr.length() > 0) {
                            val o = arr.getJSONObject(0)
                            val lrc = o.optString("syncedLyrics", "").ifBlank { o.optString("plainLyrics", "") }
                            if (lrc.isNotBlank()) {
                                try { cacheFileFor(context, file).writeText(lrc, Charsets.UTF_8) } catch (_: Throwable) {}
                                result = parseLrcText(lrc)
                            }
                        }
                    }
                }
            } catch (_: Throwable) {}
            result
        }
    }

    suspend fun loadFromUri(context: Context, uri: Uri): List<LyricsLine> = withContext(Dispatchers.IO) {
        try {
            context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { parseLrcText(it.readText()) } ?: emptyList()
        } catch (_: Throwable) { emptyList() }
    }
}

class RadioApi {
    private val hosts = listOf("https://de1.api.radio-browser.info", "https://nl1.api.radio-browser.info", "https://at1.api.radio-browser.info")

    private fun getJson(path: String): String {
        for (h in hosts) {
            var conn: HttpURLConnection? = null
            try {
                conn = (URL("$h$path").openConnection() as HttpURLConnection).apply {
                    connectTimeout = 12000; readTimeout = 25000; setRequestProperty("User-Agent", "ArkFile/1.0")
                }
                if (conn.responseCode == 200) return conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            } catch (_: Throwable) {} finally { try { conn?.disconnect() } catch (_: Throwable) {} }
        }
        return "[]"
    }

    suspend fun getCountries(): List<RadioCategory> = withContext(Dispatchers.IO) {
        val out = mutableListOf<RadioCategory>()
        try {
            val arr = JSONArray(getJson("/json/countries?order=stationcount&reverse=true"))
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val n = o.optString("name", "")
                val cnt = o.optInt("stationcount", 0)
                if (n.isNotBlank() && cnt > 0) out.add(RadioCategory(n, cnt))
            }
        } catch (_: Throwable) {}
        out
    }

    suspend fun getStationsByCountry(country: String): List<RadioStation> = withContext(Dispatchers.IO) {
        parseStations(getJson("/json/stations/bycountryexact/${URLEncoder.encode(country, "UTF-8")}?hidebroken=true&order=votes&reverse=true"))
    }

    suspend fun searchStations(query: String): List<RadioStation> = withContext(Dispatchers.IO) {
        parseStations(getJson("/json/stations/byname/${URLEncoder.encode(query, "UTF-8")}?hidebroken=true&order=votes&reverse=true&limit=500"))
    }

    suspend fun resolveStreamUrl(rawUrl: String): String = withContext(Dispatchers.IO) {
        var resolved = rawUrl
        if (rawUrl.endsWith(".pls", true) || rawUrl.endsWith(".m3u", true)) {
            try {
                val txt = URL(rawUrl).readText()
                val hit = txt.lines().firstOrNull { it.trim().startsWith("http", true) }?.trim()
                val pls = txt.lines().firstOrNull { it.trim().startsWith("File1=", true) }?.substringAfter("=")?.trim()
                resolved = hit?.takeIf { it.isNotBlank() } ?: pls?.takeIf { it.isNotBlank() } ?: rawUrl
            } catch (_: Throwable) {}
        }
        resolved
    }

    private fun parseStations(raw: String): List<RadioStation> {
        val out = mutableListOf<RadioStation>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val url = o.optString("url_resolved", "").ifBlank { o.optString("url", "") }
                val name = o.optString("name", "").trim()
                if (name.isNotBlank() && url.startsWith("http", true)) {
                    out.add(RadioStation(o.optString("stationuuid", "$i"), name, url, o.optString("country", ""), o.optString("language", ""), o.optString("codec", "MP3"), o.optInt("bitrate", 0)))
                }
            }
        } catch (_: Throwable) {}
        return out
    }
}
