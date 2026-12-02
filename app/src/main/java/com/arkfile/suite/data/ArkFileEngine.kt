package com.arkfile.suite.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.os.StatFs
import androidx.documentfile.provider.DocumentFile
import com.arkfile.suite.model.AlarmConfig
import com.arkfile.suite.model.AppThemeId
import com.arkfile.suite.model.BookmarkItem
import com.arkfile.suite.model.FileCategory
import com.arkfile.suite.model.FileItem
import com.arkfile.suite.model.MediaFile
import com.arkfile.suite.model.MimeKind
import com.arkfile.suite.model.RadioStation
import com.arkfile.suite.model.SafRoot
import com.arkfile.suite.model.StorageVolumeInfo
import com.arkfile.suite.model.TrackTagOverride
import com.arkfile.suite.model.TrashEntry
import com.arkfile.suite.model.decodeRadioList
import com.arkfile.suite.model.encodeRadioList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class CleanerReport(val emptyFolders: List<FileItem>, val largeFiles: List<FileItem>, val duplicates: List<FileItem>)

object StorageInspector {
    fun getVolumes(context: Context): List<StorageVolumeInfo> {
        val out = mutableListOf<StorageVolumeInfo>()
        val internal = Environment.getExternalStorageDirectory()
        if (internal != null && internal.exists()) {
            val st = StatFs(internal.absolutePath)
            out.add(StorageVolumeInfo("Internal Storage", internal.absolutePath, st.totalBytes, st.availableBytes, false))
        }
        try {
            for (d in context.getExternalFilesDirs(null)) {
                if (d == null) continue
                val p = d.absolutePath
                val idx = p.indexOf("/Android/data/")
                if (idx <= 0) continue
                val root = p.substring(0, idx)
                if (out.any { it.rootPath == root }) continue
                val f = File(root)
                if (f.exists()) {
                    val st = StatFs(root)
                    out.add(StorageVolumeInfo("SD Card (${f.name})", root, st.totalBytes, st.availableBytes, true))
                }
            }
        } catch (_: Throwable) {}
        return out
    }
}

object ArkFileOps {
    private val audioExts = setOf("mp3", "m4a", "aac", "flac", "wav", "ogg", "opus", "wma", "amr")
    private val videoExts = setOf("mp4", "mkv", "webm", "avi", "mov", "3gp", "flv", "ts")
    private val imageExts = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic")
    private val textExts = setOf("txt", "json", "xml", "md", "lrc", "csv", "log", "kt", "java", "py", "html", "css", "js")
    private val archiveExts = setOf("zip", "rar", "7z", "tar", "gz")
    private val docExts = setOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "md", "csv", "rtf")

    fun mimeKindFor(name: String, isDir: Boolean): MimeKind {
        if (isDir) return MimeKind.FOLDER
        val ext = name.substringAfterLast('.', "").lowercase()
        return when {
            ext in audioExts -> MimeKind.AUDIO
            ext in videoExts -> MimeKind.VIDEO
            ext in imageExts -> MimeKind.IMAGE
            ext == "pdf" -> MimeKind.PDF
            ext in textExts -> MimeKind.TEXT
            ext in archiveExts -> MimeKind.ARCHIVE
            ext == "apk" -> MimeKind.APK
            else -> MimeKind.OTHER
        }
    }

    fun toFileItem(f: File): FileItem {
        val name = f.name
        val isDir = f.isDirectory
        val ext = if (isDir) "" else name.substringAfterLast('.', "").lowercase()
        return FileItem(name, f.absolutePath, isDir, if (isDir) 0L else f.length(), f.lastModified(), mimeKindFor(name, isDir), ext, name.startsWith("."))
    }

    fun toMediaFile(item: FileItem, overrides: Map<String, TrackTagOverride> = emptyMap()): MediaFile {
        val f = File(item.path)
        val uri = Uri.fromFile(f)
        val ov = overrides[uri.toString()]
        return MediaFile(
            id = kotlin.math.abs(item.path.hashCode().toLong()),
            title = ov?.title?.takeIf { it.isNotBlank() } ?: f.nameWithoutExtension,
            artist = ov?.artist?.takeIf { it.isNotBlank() } ?: (f.parentFile?.name ?: "Local Folder"),
            album = ov?.album?.takeIf { it.isNotBlank() } ?: (f.parentFile?.name ?: "Storage"),
            folderName = f.parentFile?.name ?: "Folder",
            durationMs = 0L,
            isVideo = item.mimeKind == MimeKind.VIDEO,
            contentUri = uri,
            filePath = item.path
        )
    }

    fun listDirectory(dirPath: String, showHidden: Boolean, sortBy: String, searchQ: String, alphaFilter: String): List<FileItem> {
        val raw = File(dirPath).listFiles()?.toList().orEmpty()
            .filter { showHidden || !it.name.startsWith(".") }
            .map { toFileItem(it) }
            .filter { item ->
                val okQ = searchQ.isBlank() || item.name.contains(searchQ, ignoreCase = true)
                val okA = when {
                    alphaFilter == "All" -> true
                    alphaFilter == "0-9" -> item.name.firstOrNull()?.isDigit() == true
                    alphaFilter.length == 1 -> item.name.startsWith(alphaFilter, ignoreCase = true)
                    else -> true
                }
                okQ && okA
            }
        return when (sortBy) {
            "date" -> raw.sortedWith(compareByDescending<FileItem> { it.isDirectory }.thenByDescending { it.lastModifiedMs })
            "size" -> raw.sortedWith(compareByDescending<FileItem> { it.isDirectory }.thenByDescending { it.sizeBytes })
            "type" -> raw.sortedWith(compareByDescending<FileItem> { it.isDirectory }.thenBy { it.extension }.thenBy { it.name.lowercase() })
            else -> raw.sortedWith(compareByDescending<FileItem> { it.isDirectory }.thenBy { it.name.lowercase() })
        }
    }

    fun createFolder(parent: String, name: String): Boolean =
        name.trim().takeIf { it.isNotBlank() }?.let { try { File(parent, it).mkdirs() } catch (_: Throwable) { false } } ?: false

    fun createFile(parent: String, name: String): Boolean =
        name.trim().takeIf { it.isNotBlank() }?.let { try { File(parent, it).createNewFile() } catch (_: Throwable) { false } } ?: false

    fun renameItem(item: FileItem, newName: String): Boolean {
        val clean = newName.trim()
        if (clean.isBlank()) return false
        return try {
            val src = File(item.path)
            src.renameTo(File(src.parentFile ?: return false, clean))
        } catch (_: Throwable) { false }
    }

    fun batchRename(items: List<FileItem>, prefix: String): Int {
        var ok = 0
        items.forEachIndexed { idx, item ->
            val src = File(item.path)
            val parent = src.parentFile
            if (parent != null) {
                val ext = if (!item.isDirectory && item.extension.isNotBlank()) ".${item.extension}" else ""
                if (src.renameTo(File(parent, "${prefix.trim()}_${idx + 1}$ext"))) ok++
            }
        }
        return ok
    }

    fun copyOrMove(items: List<FileItem>, destDirPath: String, move: Boolean): Int {
        val destDir = File(destDirPath)
        if (!destDir.exists() && !destDir.mkdirs()) return 0
        var count = 0
        for (item in items) {
            val src = File(item.path)
            var dst = File(destDir, src.name)
            if (dst.absolutePath == src.absolutePath) continue
            if (dst.exists()) {
                val ext = if (src.isDirectory || src.extension.isBlank()) "" else ".${src.extension}"
                dst = File(destDir, "${src.nameWithoutExtension}_${System.currentTimeMillis() % 10000}$ext")
            }
            try {
                if (move && src.renameTo(dst)) count++
                else {
                    if (src.isDirectory) src.copyRecursively(dst, overwrite = true) else src.copyTo(dst, overwrite = true)
                    if (move) src.deleteRecursively()
                    count++
                }
            } catch (_: Throwable) {}
        }
        return count
    }

    fun deleteForever(items: List<FileItem>): Int = items.count { try { File(it.path).deleteRecursively() } catch (_: Throwable) { false } }

    fun moveToTrash(context: Context, items: List<FileItem>, prefs: ArkPrefs): Int {
        val trashDir = File(context.filesDir, "ark_trash").apply { mkdirs() }
        val entries = prefs.loadTrash().toMutableList()
        var count = 0
        for (item in items) {
            val src = File(item.path)
            val id = "${System.currentTimeMillis()}_${kotlin.math.abs(item.path.hashCode())}"
            val dst = File(trashDir, "${id}_${src.name}")
            try {
                if (src.isDirectory) src.copyRecursively(dst, overwrite = true) else src.copyTo(dst, overwrite = true)
                if (src.deleteRecursively()) {
                    entries.add(0, TrashEntry(id, item.path, dst.absolutePath, item.name, item.isDirectory, item.sizeBytes, System.currentTimeMillis()))
                    count++
                }
            } catch (_: Throwable) {}
        }
        prefs.saveTrash(entries)
        return count
    }

    fun restoreFromTrash(entry: TrashEntry, prefs: ArkPrefs): Boolean = try {
        val src = File(entry.trashPath)
        val dst = File(entry.originalPath)
        dst.parentFile?.mkdirs()
        if (src.isDirectory) src.copyRecursively(dst, overwrite = true) else src.copyTo(dst, overwrite = true)
        src.deleteRecursively()
        prefs.saveTrash(prefs.loadTrash().filterNot { it.id == entry.id })
        true
    } catch (_: Throwable) { false }

    fun zipItems(items: List<FileItem>, destZipPath: String): Boolean = try {
        ZipOutputStream(BufferedOutputStream(FileOutputStream(destZipPath))).use { zos ->
            fun add(f: File, rel: String) {
                if (f.isDirectory) f.listFiles()?.forEach { add(it, "$rel/${it.name}") }
                else {
                    zos.putNextEntry(ZipEntry(rel))
                    BufferedInputStream(FileInputStream(f)).use { it.copyTo(zos) }
                    zos.closeEntry()
                }
            }
            items.forEach { val f = File(it.path); add(f, f.name) }
        }
        true
    } catch (_: Throwable) { false }

    fun unzipFile(zipPath: String, destDirPath: String): Boolean = try {
        val destRoot = File(destDirPath).apply { mkdirs() }
        val canon = destRoot.canonicalPath
        ZipInputStream(BufferedInputStream(FileInputStream(zipPath))).use { zis ->
            var e = zis.nextEntry
            while (e != null) {
                val out = File(destRoot, e.name)
                if (out.canonicalPath.startsWith(canon)) {
                    if (e.isDirectory) out.mkdirs()
                    else {
                        out.parentFile?.mkdirs()
                        BufferedOutputStream(FileOutputStream(out)).use { zis.copyTo(it) }
                    }
                }
                zis.closeEntry()
                e = zis.nextEntry
            }
        }
        true
    } catch (_: Throwable) { false }

    suspend fun sha256(path: String): String = withContext(Dispatchers.IO) {
        try {
            val md = MessageDigest.getInstance("SHA-256")
            FileInputStream(path).use { fis ->
                val buf = ByteArray(8192)
                while (true) {
                    val r = fis.read(buf)
                    if (r <= 0) break
                    md.update(buf, 0, r)
                }
            }
            md.digest().joinToString("") { "%02x".format(it) }
        } catch (_: Throwable) { "Unavailable" }
    }

    suspend fun scanCategory(cat: FileCategory): List<FileItem> = withContext(Dispatchers.IO) {
        val root = Environment.getExternalStorageDirectory()
        if (root == null) emptyList()
        else if (cat == FileCategory.DOWNLOADS) {
            val dl = File(root, "Download")
            if (dl.exists()) listDirectory(dl.absolutePath, false, "date", "", "All") else emptyList()
        } else {
            val out = mutableListOf<FileItem>()
            fun walk(dir: File, depth: Int) {
                if (depth > 5 || out.size > 600) return
                for (f in dir.listFiles() ?: return) {
                    if (f.name.startsWith(".")) continue
                    if (f.isDirectory) {
                        if (f.name != "Android") walk(f, depth + 1)
                    } else {
                        val ext = f.extension.lowercase()
                        val match = when (cat) {
                            FileCategory.AUDIO -> ext in audioExts
                            FileCategory.VIDEO -> ext in videoExts
                            FileCategory.IMAGES -> ext in imageExts
                            FileCategory.DOCUMENTS -> ext in docExts
                            FileCategory.APKS -> ext == "apk"
                            FileCategory.RECENT -> true
                            FileCategory.DOWNLOADS -> false
                        }
                        if (match) out.add(toFileItem(f))
                    }
                }
            }
            walk(root, 0)
            out.sortedByDescending { it.lastModifiedMs }.take(if (cat == FileCategory.RECENT) 120 else 500)
        }
    }

    suspend fun scanCleaner(): CleanerReport = withContext(Dispatchers.IO) {
        val root = Environment.getExternalStorageDirectory()
        if (root == null) CleanerReport(emptyList(), emptyList(), emptyList())
        else {
            val emptyDirs = mutableListOf<FileItem>()
            val large = mutableListOf<FileItem>()
            val seen = mutableMapOf<String, MutableList<FileItem>>()
            fun walk(dir: File, depth: Int) {
                if (depth > 5) return
                val kids = dir.listFiles() ?: return
                if (kids.isEmpty() && dir.absolutePath != root.absolutePath) {
                    emptyDirs.add(toFileItem(dir))
                    return
                }
                for (f in kids) {
                    if (f.name.startsWith(".")) continue
                    if (f.isDirectory) {
                        if (f.name != "Android") walk(f, depth + 1)
                    } else {
                        val item = toFileItem(f)
                        if (item.sizeBytes >= 50L * 1024L * 1024L) large.add(item)
                        if (item.sizeBytes > 1024L) seen.getOrPut("${item.name.lowercase()}_${item.sizeBytes}") { mutableListOf() }.add(item)
                    }
                }
            }
            walk(root, 0)
            CleanerReport(emptyDirs.take(100), large.sortedByDescending { it.sizeBytes }.take(100), seen.values.filter { it.size > 1 }.flatten().take(100))
        }
    }
}

object SafBridge {
    fun listSafChildren(context: Context, treeUriStr: String): List<FileItem> {
        val doc = DocumentFile.fromTreeUri(context, Uri.parse(treeUriStr)) ?: return emptyList()
        return doc.listFiles().mapNotNull { d ->
            val name = d.name
            if (name == null) null
            else FileItem(name, d.uri.toString(), d.isDirectory, d.length(), d.lastModified(), ArkFileOps.mimeKindFor(name, d.isDirectory), name.substringAfterLast('.', "").lowercase())
        }.sortedWith(compareByDescending<FileItem> { it.isDirectory }.thenBy { it.name.lowercase() })
    }

    fun persistSafUri(context: Context, uri: Uri, prefs: ArkPrefs): SafRoot? = try {
        context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        val label = DocumentFile.fromTreeUri(context, uri)?.name ?: "SAF Folder"
        val root = SafRoot(uri.toString(), label)
        prefs.saveSafRoots(prefs.loadSafRoots().filterNot { it.uriString == root.uriString } + root)
        root
    } catch (_: Throwable) { null }
}

class ArkPrefs(context: Context) {
    private val sp = context.getSharedPreferences("arkfile_prefs", Context.MODE_PRIVATE)

    fun loadTheme(): AppThemeId = AppThemeId.entries.firstOrNull { it.id == sp.getString("theme", AppThemeId.MIDNIGHT_SLATE.id) } ?: AppThemeId.MIDNIGHT_SLATE
    fun saveTheme(id: AppThemeId) = sp.edit().putString("theme", id.id).apply()

    fun isGridView(): Boolean = sp.getBoolean("grid_view", false)
    fun setGridView(v: Boolean) = sp.edit().putBoolean("grid_view", v).apply()
    fun showHidden(): Boolean = sp.getBoolean("show_hidden", false)
    fun setShowHidden(v: Boolean) = sp.edit().putBoolean("show_hidden", v).apply()
    fun useTrash(): Boolean = sp.getBoolean("use_trash", true)
    fun setUseTrash(v: Boolean) = sp.edit().putBoolean("use_trash", v).apply()
    fun getSortOrder(): String = sp.getString("sort", "name") ?: "name"
    fun setSortOrder(v: String) = sp.edit().putString("sort", v).apply()
    fun getLangCode(): String = sp.getString("lang", "en") ?: "en"
    fun setLangCode(v: String) = sp.edit().putString("lang", v).apply()

    fun loadBookmarks(): List<BookmarkItem> {
        val out = mutableListOf<BookmarkItem>()
        try {
            val arr = JSONArray(sp.getString("bookmarks", "[]") ?: "[]")
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                out.add(BookmarkItem(o.optString("l", "Folder"), o.optString("p", "")))
            }
        } catch (_: Throwable) {}
        return out
    }
    fun saveBookmarks(list: List<BookmarkItem>) {
        val arr = JSONArray().apply { list.forEach { put(JSONObject().apply { put("l", it.label); put("p", it.path) }) } }
        sp.edit().putString("bookmarks", arr.toString()).apply()
    }

    fun loadSafRoots(): List<SafRoot> {
        val out = mutableListOf<SafRoot>()
        try {
            val arr = JSONArray(sp.getString("saf_roots", "[]") ?: "[]")
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                out.add(SafRoot(o.optString("u", ""), o.optString("l", "SAF")))
            }
        } catch (_: Throwable) {}
        return out
    }
    fun saveSafRoots(list: List<SafRoot>) {
        val arr = JSONArray().apply { list.forEach { put(JSONObject().apply { put("u", it.uriString); put("l", it.label) }) } }
        sp.edit().putString("saf_roots", arr.toString()).apply()
    }

    fun loadTrash(): List<TrashEntry> {
        val out = mutableListOf<TrashEntry>()
        try {
            val arr = JSONArray(sp.getString("trash", "[]") ?: "[]")
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                out.add(TrashEntry(o.optString("id"), o.optString("op"), o.optString("tp"), o.optString("n"), o.optBoolean("d"), o.optLong("s"), o.optLong("t")))
            }
        } catch (_: Throwable) {}
        return out
    }
    fun saveTrash(list: List<TrashEntry>) {
        val arr = JSONArray().apply {
            list.forEach {
                put(JSONObject().apply {
                    put("id", it.id); put("op", it.originalPath); put("tp", it.trashPath)
                    put("n", it.name); put("d", it.isDirectory); put("s", it.sizeBytes); put("t", it.deletedAtMs)
                })
            }
        }
        sp.edit().putString("trash", arr.toString()).apply()
    }

    fun loadFavorites(): List<String> {
        val out = mutableListOf<String>()
        try {
            val arr = JSONArray(sp.getString("fav_media", "[]") ?: "[]")
            for (i in 0 until arr.length()) out.add(arr.optString(i))
        } catch (_: Throwable) {}
        return out.filter { it.isNotBlank() }
    }
    fun saveFavorites(list: List<String>) {
        val arr = JSONArray().apply { list.distinct().forEach { put(it) } }
        sp.edit().putString("fav_media", arr.toString()).apply()
    }

    fun loadTagOverrides(): Map<String, TrackTagOverride> {
        val out = mutableMapOf<String, TrackTagOverride>()
        try {
            val root = JSONObject(sp.getString("tags", "{}") ?: "{}")
            val keys = root.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val o = root.optJSONObject(k) ?: continue
                out[k] = TrackTagOverride(o.optString("t"), o.optString("ar"), o.optString("al"))
            }
        } catch (_: Throwable) {}
        return out
    }
    fun saveTagOverride(uriStr: String, tag: TrackTagOverride) {
        val map = loadTagOverrides().toMutableMap()
        map[uriStr] = tag
        val root = JSONObject()
        map.forEach { (k, v) -> root.put(k, JSONObject().apply { put("t", v.title); put("ar", v.artist); put("al", v.album) }) }
        sp.edit().putString("tags", root.toString()).apply()
    }

    fun loadCustomRadios(): List<RadioStation> = decodeRadioList(sp.getString("custom_radios", "[]") ?: "[]")
    fun saveCustomRadios(list: List<RadioStation>) = sp.edit().putString("custom_radios", encodeRadioList(list)).apply()
    fun loadFavRadios(): List<RadioStation> = decodeRadioList(sp.getString("fav_radios", "[]") ?: "[]")
    fun saveFavRadios(list: List<RadioStation>) = sp.edit().putString("fav_radios", encodeRadioList(list)).apply()

    fun loadAlarm(): AlarmConfig = AlarmConfig(sp.getBoolean("al_on", false), sp.getInt("al_hr", 6), sp.getInt("al_min", 30), sp.getString("al_lbl", "Last Played") ?: "Last Played")
    fun saveAlarm(c: AlarmConfig) = sp.edit().putBoolean("al_on", c.enabled).putInt("al_hr", c.hour).putInt("al_min", c.minute).putString("al_lbl", c.targetLabel).apply()

    fun savePlaybackResume(queuePaths: List<String>, index: Int, posMs: Long, isVideo: Boolean) {
        val arr = JSONArray().apply { queuePaths.forEach { put(it) } }
        sp.edit().putString("res_q", arr.toString()).putInt("res_idx", index).putLong("res_pos", posMs).putBoolean("res_vid", isVideo).apply()
    }
}
