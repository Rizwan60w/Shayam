package com.arkfile.suite.model

import android.net.Uri
import androidx.compose.ui.graphics.Color
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

enum class ArkScreen {
    HOME, FOLDER, CATEGORY, CLEANER, TRASH,
    AUDIO_PLAYER, VIDEO_PLAYER, RADIO,
    TEXT_EDITOR, IMAGE_VIEWER, PDF_VIEWER, SETTINGS
}

enum class FileCategory { AUDIO, VIDEO, IMAGES, DOCUMENTS, DOWNLOADS, APKS, RECENT }

enum class MimeKind { FOLDER, AUDIO, VIDEO, IMAGE, PDF, TEXT, ARCHIVE, APK, OTHER }

enum class AppThemeId(val id: String, val label: String) {
    MIDNIGHT_SLATE("midnight_slate", "Midnight Slate"),
    AMOLED_BLACK("amoled_black", "Pure AMOLED Black"),
    CLEAN_LIGHT("clean_light", "Clean Light"),
    DEEP_OCEAN("deep_ocean", "Deep Ocean"),
    FOREST_MINT("forest_mint", "Forest Mint"),
    AMBER_GOLD("amber_gold", "Amber Gold"),
    RUBY_NIGHT("ruby_night", "Ruby Night")
}

data class ThemePalette(
    val id: AppThemeId,
    val bg: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val primary: Color,
    val accent: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val danger: Color,
    val isLight: Boolean
)

fun paletteFor(id: AppThemeId): ThemePalette = when (id) {
    AppThemeId.MIDNIGHT_SLATE -> ThemePalette(id, Color(0xFF030712), Color(0xFF111827), Color(0xFF1F2937), Color(0xFF38BDF8), Color(0xFF34D399), Color(0xFFF9FAFB), Color(0xFF9CA3AF), Color(0xFFF43F5E), false)
    AppThemeId.AMOLED_BLACK -> ThemePalette(id, Color(0xFF000000), Color(0xFF0A0A0A), Color(0xFF171717), Color(0xFF38BDF8), Color(0xFF22C55E), Color(0xFFFFFFFF), Color(0xFFA1A1AA), Color(0xFFFB7185), false)
    AppThemeId.CLEAN_LIGHT -> ThemePalette(id, Color(0xFFF8FAFC), Color(0xFFFFFFFF), Color(0xFFE2E8F0), Color(0xFF0284C7), Color(0xFF059669), Color(0xFF0F172A), Color(0xFF475569), Color(0xFFE11D48), true)
    AppThemeId.DEEP_OCEAN -> ThemePalette(id, Color(0xFF041524), Color(0xFF0A243A), Color(0xFF123654), Color(0xFF06B6D4), Color(0xFF34D399), Color(0xFFF0F9FF), Color(0xFF7DD3FC), Color(0xFFF43F5E), false)
    AppThemeId.FOREST_MINT -> ThemePalette(id, Color(0xFF021610), Color(0xFF07281E), Color(0xFF0D3B2E), Color(0xFF10B981), Color(0xFF38BDF8), Color(0xFFECFDF5), Color(0xFF6EE7B7), Color(0xFFFB7185), false)
    AppThemeId.AMBER_GOLD -> ThemePalette(id, Color(0xFF110E07), Color(0xFF1F1A0E), Color(0xFF2E2614), Color(0xFFF59E0B), Color(0xFF38BDF8), Color(0xFFFFFBEB), Color(0xFFFCD34D), Color(0xFFF43F5E), false)
    AppThemeId.RUBY_NIGHT -> ThemePalette(id, Color(0xFF16060D), Color(0xFF260C18), Color(0xFF3A1324), Color(0xFFF43F5E), Color(0xFF22D3EE), Color(0xFFFFF1F2), Color(0xFFFDA4AF), Color(0xFFEF4444), false)
}

data class FileItem(
    val name: String,
    val path: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
    val mimeKind: MimeKind,
    val extension: String,
    val isHidden: Boolean = false
)

data class StorageVolumeInfo(val label: String, val rootPath: String, val totalBytes: Long, val freeBytes: Long, val isRemovable: Boolean)
data class SafRoot(val uriString: String, val label: String)
data class TrashEntry(val id: String, val originalPath: String, val trashPath: String, val name: String, val isDirectory: Boolean, val sizeBytes: Long, val deletedAtMs: Long)
data class BookmarkItem(val label: String, val path: String)

data class MediaFile(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val folderName: String,
    val durationMs: Long,
    val isVideo: Boolean,
    val contentUri: Uri,
    val filePath: String = ""
)

data class TrackTagOverride(val title: String, val artist: String, val album: String)
data class LyricsLine(val timeMs: Long, val text: String)
data class RadioStation(val uuid: String, val name: String, val streamUrl: String, val country: String = "", val language: String = "", val codec: String = "MP3", val bitrate: Int = 0)
data class RadioCategory(val name: String, val stationCount: Int)
data class AlarmConfig(val enabled: Boolean = false, val hour: Int = 6, val minute: Int = 30, val targetLabel: String = "Last Played")
data class TimedBookmark(val id: String, val uriStr: String, val label: String, val posMs: Long)

fun fmtTime(ms: Long): String {
    if (ms <= 0L) return "00:00"
    val totalSec = ms / 1000L
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0L) String.format(Locale.US, "%d:%02d:%02d", h, m, s) else String.format(Locale.US, "%02d:%02d", m, s)
}

fun fmtSize(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024.0) return String.format(Locale.US, "%.1f MB", mb)
    return String.format(Locale.US, "%.2f GB", mb / 1024.0)
}

fun encodeRadioList(list: List<RadioStation>): String {
    val arr = JSONArray()
    for (s in list) {
        arr.put(JSONObject().apply {
            put("u", s.uuid); put("n", s.name); put("s", s.streamUrl)
            put("c", s.country); put("l", s.language); put("co", s.codec); put("b", s.bitrate)
        })
    }
    return arr.toString()
}

fun decodeRadioList(raw: String): List<RadioStation> {
    val out = mutableListOf<RadioStation>()
    try {
        val arr = JSONArray(raw)
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val url = o.optString("s", "")
            val name = o.optString("n", "")
            if (url.isNotBlank() && name.isNotBlank()) {
                out.add(RadioStation(o.optString("u", "$i"), name, url, o.optString("c", ""), o.optString("l", ""), o.optString("co", "MP3"), o.optInt("b", 0)))
            }
        }
    } catch (_: Throwable) {}
    return out
}
