package com.arkfile.suite.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.arkfile.suite.audio.AmbientEngine
import com.arkfile.suite.audio.DJSampler
import com.arkfile.suite.audio.EqPreset16
import com.arkfile.suite.audio.SoundEngine
import com.arkfile.suite.data.ArkFileOps
import com.arkfile.suite.data.RadioApi
import com.arkfile.suite.model.AlarmConfig
import com.arkfile.suite.model.AppThemeId
import com.arkfile.suite.model.ArkScreen
import com.arkfile.suite.model.FileItem
import com.arkfile.suite.model.LyricsLine
import com.arkfile.suite.model.MediaFile
import com.arkfile.suite.model.RadioCategory
import com.arkfile.suite.model.RadioStation
import com.arkfile.suite.model.StorageVolumeInfo
import com.arkfile.suite.model.ThemePalette
import com.arkfile.suite.model.TimedBookmark
import com.arkfile.suite.model.fmtSize
import com.arkfile.suite.model.fmtTime
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun AppNavigationDrawerContent(
    volumes: List<StorageVolumeInfo>,
    palette: ThemePalette,
    onGoHome: () -> Unit,
    onOpenVolume: (String) -> Unit,
    onGoScreen: (ArkScreen) -> Unit,
    onCloseDrawer: () -> Unit
) {
    ModalDrawerSheet(drawerContainerColor = palette.surface) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("ArkFile", color = palette.primary, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
            Text("Smart File & Media Suite", color = palette.textSecondary, fontSize = 12.sp)
            Spacer(Modifier.height(10.dp))
            NavigationDrawerItem(label = { Text("Home Dashboard", color = palette.textPrimary) }, selected = false, onClick = { onGoHome(); onCloseDrawer() })
            volumes.forEach { vol ->
                NavigationDrawerItem(label = { Text(vol.label, color = palette.textPrimary) }, selected = false, onClick = { onOpenVolume(vol.rootPath); onCloseDrawer() })
            }
            NavigationDrawerItem(label = { Text("Audio Player & 16-Band EQ", color = palette.primary, fontWeight = FontWeight.Bold) }, selected = false, onClick = { onGoScreen(ArkScreen.AUDIO_PLAYER); onCloseDrawer() })
            NavigationDrawerItem(label = { Text("Video Player", color = palette.primary, fontWeight = FontWeight.Bold) }, selected = false, onClick = { onGoScreen(ArkScreen.VIDEO_PLAYER); onCloseDrawer() })
            NavigationDrawerItem(label = { Text("Online Radio", color = palette.accent, fontWeight = FontWeight.Bold) }, selected = false, onClick = { onGoScreen(ArkScreen.RADIO); onCloseDrawer() })
            NavigationDrawerItem(label = { Text("Storage Cleaner", color = palette.textPrimary) }, selected = false, onClick = { onGoScreen(ArkScreen.CLEANER); onCloseDrawer() })
            NavigationDrawerItem(label = { Text("Recycle Bin", color = palette.textPrimary) }, selected = false, onClick = { onGoScreen(ArkScreen.TRASH); onCloseDrawer() })
            NavigationDrawerItem(label = { Text("Settings", color = palette.textPrimary) }, selected = false, onClick = { onGoScreen(ArkScreen.SETTINGS); onCloseDrawer() })
        }
    }
}

@Composable
fun SettingsScreen(
    currentTheme: AppThemeId, showHidden: Boolean, useTrash: Boolean, isGridView: Boolean,
    langCode: String, dolbyOn: Boolean, hdClarityOn: Boolean, ultraBatteryOn: Boolean, silenceSkipOn: Boolean,
    palette: ThemePalette,
    onSelectTheme: (AppThemeId) -> Unit, onToggleHidden: (Boolean) -> Unit, onToggleTrash: (Boolean) -> Unit,
    onToggleGrid: (Boolean) -> Unit, onSelectLang: (String) -> Unit, onToggleDolby: (Boolean) -> Unit,
    onToggleHdClarity: (Boolean) -> Unit, onToggleUltraBattery: (Boolean) -> Unit, onToggleSilenceSkip: (Boolean) -> Unit,
    onRequestAllFilesPermission: () -> Unit, onOpenPrivacy: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    fun matches(vararg keys: String): Boolean = query.isBlank() || keys.any { it.contains(query.trim(), ignoreCase = true) }
    val langs = remember { listOf("en" to "English", "hi" to "Hindi", "ur" to "Urdu", "bn" to "Bengali", "mr" to "Marathi", "ta" to "Tamil", "te" to "Telugu", "gu" to "Gujarati", "kn" to "Kannada", "ml" to "Malayalam", "pa" to "Punjabi", "or" to "Odia", "as" to "Assamese") }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(value = query, onValueChange = { query = it }, label = { Text("Search Settings") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (matches("general", "file", "hidden", "trash", "recycle", "grid", "permission", "storage", "language")) {
                item { SectionHeading("General & File Settings", palette) }
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = palette.surface), shape = RoundedCornerShape(14.dp)) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SettingToggleRow("Show Hidden Files", showHidden, palette, onToggleHidden)
                            SettingToggleRow("Safe Recycle Bin (Trash)", useTrash, palette, onToggleTrash)
                            SettingToggleRow("Grid View in Folders", isGridView, palette, onToggleGrid)
                            OutlinedButton(onClick = onRequestAllFilesPermission, modifier = Modifier.fillMaxWidth()) { Text("Manage All Files Access", color = palette.primary) }
                        }
                    }
                }
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = palette.surface), shape = RoundedCornerShape(14.dp)) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("EQ & App Language (13 Languages)", color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            langs.chunked(3).forEach { row ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    row.forEach { (code, name) ->
                                        FilterChip(selected = langCode == code, onClick = { onSelectLang(code) }, label = { Text(name, fontSize = 11.sp) }, modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (matches("theme", "appearance", "dark", "amoled", "light", "color")) {
                item { SectionHeading("Themes & Appearance", palette) }
                items(AppThemeId.entries, key = { it.id }) { th ->
                    Card(colors = CardDefaults.cardColors(containerColor = if (currentTheme == th) palette.surfaceElevated else palette.surface), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().clickable { onSelectTheme(th) }) {
                        Row(Modifier.padding(12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(th.label, color = palette.textPrimary, fontWeight = FontWeight.SemiBold)
                            if (currentTheme == th) Text("Active", color = palette.primary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }
            if (matches("audio", "equalizer", "dolby", "clarity", "battery", "silence", "sound")) {
                item { SectionHeading("Audio & Equalizer", palette) }
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = palette.surface), shape = RoundedCornerShape(14.dp)) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SettingToggleRow("Dolby Atmos (OFF by default)", dolbyOn, palette, onToggleDolby)
                            SettingToggleRow("HD Studio Clarity (OFF by default)", hdClarityOn, palette, onToggleHdClarity)
                            SettingToggleRow("Ultra-Battery Audio Offload", ultraBatteryOn, palette, onToggleUltraBattery)
                            SettingToggleRow("Silence Skipper", silenceSkipOn, palette, onToggleSilenceSkip)
                        }
                    }
                }
            }
            if (matches("video", "radio", "privacy", "terms", "about")) {
                item { SectionHeading("Video, Radio & Legal", palette) }
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = palette.surface), shape = RoundedCornerShape(14.dp)) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Video Player saves playback position automatically. Online Radio loads all country stations.", color = palette.textSecondary, fontSize = 12.sp)
                            OutlinedButton(onClick = onOpenPrivacy, modifier = Modifier.fillMaxWidth()) { Text("Privacy Policy & Terms", color = palette.primary) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingToggleRow(label: String, checked: Boolean, palette: ThemePalette, onCheckedChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = palette.textPrimary, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun TextEditorScreen(filePath: String, palette: ThemePalette, onBack: () -> Unit, onShare: () -> Unit, onSaved: (String) -> Unit) {
    val file = remember(filePath) { File(filePath) }
    var text by remember(filePath) {
        mutableStateOf(try { if (file.length() < 1_000_000L) file.readText(Charsets.UTF_8) else "File >1 MB." } catch (t: Throwable) { "Read error: ${t.message}" })
    }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Rounded.ArrowBack, contentDescription = "Back", tint = palette.primary) }
            Text(file.name, color = palette.textPrimary, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            IconButton(onClick = onShare) { Icon(Icons.Rounded.Share, contentDescription = "Share file", tint = palette.primary) }
            Button(
                onClick = { try { file.writeText(text, Charsets.UTF_8); onSaved("Saved ${file.name}") } catch (t: Throwable) { onSaved("Save failed: ${t.message}") } },
                colors = ButtonDefaults.buttonColors(containerColor = palette.primary)
            ) {
                Icon(Icons.Rounded.Done, contentDescription = "Save", tint = if (palette.isLight) Color.White else Color.Black)
                Text(" Save", color = if (palette.isLight) Color.White else Color.Black, fontWeight = FontWeight.Bold)
            }
        }
        OutlinedTextField(value = text, onValueChange = { text = it }, modifier = Modifier.fillMaxWidth().weight(1f), label = { Text("Text Content (${text.length} chars)") })
    }
}

@Composable
fun ImageViewerScreen(filePath: String, palette: ThemePalette, onBack: () -> Unit, onShare: () -> Unit) {
    val file = remember(filePath) { File(filePath) }
    val bmp = remember(filePath) { try { BitmapFactory.decodeFile(filePath, BitmapFactory.Options().apply { inSampleSize = 2 }) } catch (_: Throwable) { null } }
    var scale by remember { mutableFloatStateOf(1f) }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Rounded.ArrowBack, contentDescription = "Back", tint = palette.primary) }
            Text(file.name, color = palette.textPrimary, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            IconButton(onClick = onShare) { Icon(Icons.Rounded.Share, contentDescription = "Share image", tint = palette.primary) }
        }
        Box(Modifier.fillMaxWidth().weight(1f).pointerInput(Unit) { detectTransformGestures { _, _, zoom, _ -> scale = (scale * zoom).coerceIn(1f, 4f) } }, contentAlignment = Alignment.Center) {
            if (bmp != null) Image(bitmap = bmp.asImageBitmap(), contentDescription = "Image ${file.name}", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().graphicsLayer(scaleX = scale, scaleY = scale))
            else Text("Unable to decode image.", color = palette.danger)
        }
    }
}

@Composable
fun PdfViewerScreen(filePath: String, palette: ThemePalette, onBack: () -> Unit, onShare: () -> Unit) {
    val file = remember(filePath) { File(filePath) }
    var pageIdx by remember(filePath) { mutableIntStateOf(0) }
    var pageCount by remember(filePath) { mutableIntStateOf(0) }
    var pageBmp by remember(filePath, pageIdx) { mutableStateOf<Bitmap?>(null) }
    val renderer = remember(filePath) {
        try { PdfRenderer(ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)).also { pageCount = it.pageCount } } catch (_: Throwable) { null }
    }
    DisposableEffect(renderer) { onDispose { try { renderer?.close() } catch (_: Throwable) {} } }
    LaunchedEffect(renderer, pageIdx) {
        val r = renderer ?: return@LaunchedEffect
        if (pageIdx in 0 until r.pageCount) {
            val page = r.openPage(pageIdx)
            val bmp = Bitmap.createBitmap(page.width * 2, page.height * 2, Bitmap.Config.ARGB_8888)
            bmp.eraseColor(android.graphics.Color.WHITE)
            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            page.close(); pageBmp = bmp
        }
    }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Rounded.ArrowBack, contentDescription = "Back", tint = palette.primary) }
            Column(Modifier.weight(1f)) {
                Text(file.name, color = palette.textPrimary, fontWeight = FontWeight.Bold)
                Text(if (pageCount > 0) "Page ${pageIdx + 1} of $pageCount" else "PDF Error", color = palette.textSecondary, fontSize = 12.sp)
            }
            IconButton(onClick = onShare) { Icon(Icons.Rounded.Share, contentDescription = "Share PDF", tint = palette.primary) }
        }
        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            val b = pageBmp
            if (b != null) Image(bitmap = b.asImageBitmap(), contentDescription = "PDF page ${pageIdx + 1} of $pageCount", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
            else Text("Could not open PDF.", color = palette.danger)
        }
        if (pageCount > 1) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { if (pageIdx > 0) pageIdx-- }, enabled = pageIdx > 0, modifier = Modifier.weight(1f)) { Text("Prev Page") }
                Button(onClick = { if (pageIdx < pageCount - 1) pageIdx++ }, enabled = pageIdx < pageCount - 1, colors = ButtonDefaults.buttonColors(containerColor = palette.primary), modifier = Modifier.weight(1f)) {
                    Text("Next Page", color = if (palette.isLight) Color.White else Color.Black, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun FilePropertiesDialog(item: FileItem, palette: ThemePalette, onShare: (() -> Unit)?, onExtractZip: (() -> Unit)?, onDismiss: () -> Unit) {
    var sha by remember(item.path) { mutableStateOf("Calculating...") }
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.US) }
    LaunchedEffect(item.path) { sha = if (item.isDirectory) "N/A (Folder)" else ArkFileOps.sha256(item.path) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("File Properties", color = palette.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Name: ${item.name}", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text("Path: ${item.path}", fontSize = 12.sp)
                if (!item.isDirectory) Text("Size: ${fmtSize(item.sizeBytes)} (${item.sizeBytes} bytes)", fontSize = 12.sp)
                Text("Modified: ${dateFmt.format(Date(item.lastModifiedMs))}", fontSize = 12.sp)
                Text("SHA-256: $sha", fontSize = 11.sp)
                if (onShare != null) Button(onClick = onShare, modifier = Modifier.fillMaxWidth()) { Text("Share File") }
                if (onExtractZip != null) Button(onClick = onExtractZip, modifier = Modifier.fillMaxWidth()) { Text("Extract ZIP Here") }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
fun ArkAudioPlayerScreen(
    currentTrack: MediaFile?, activeRadio: RadioStation?, isPlaying: Boolean, posMs: Long, durMs: Long,
    shuffleOn: Boolean, repeatMode: Int, speed: Float, pitch432: Boolean, eqEnabled: Boolean, activePresetId: String,
    bands16: List<Float>, bassStrength: Int, virtStrength: Int, loudnessMb: Int, dolbyOn: Boolean, dolbyStrength: Int,
    hdClarityOn: Boolean, langCode: String, lyrics: List<LyricsLine>, lyricsLoading: Boolean,
    abStartMs: Long?, abEndMs: Long?, sleepMinutes: Int, bookmarks: List<TimedBookmark>, alarm: AlarmConfig,
    isFav: Boolean, palette: ThemePalette,
    onTogglePlay: () -> Unit, onPrev: () -> Unit, onNext: () -> Unit, onSeek: (Long) -> Unit,
    onToggleShuffle: () -> Unit, onCycleRepeat: () -> Unit, onSpeedChange: (Float) -> Unit, onToggle432: (Boolean) -> Unit,
    onToggleFav: () -> Unit, onEditTags: () -> Unit, onShareTrack: () -> Unit,
    onFetchLyrics: () -> Unit, onPickLrcFile: () -> Unit, onToggleEq: (Boolean) -> Unit,
    onSelectPreset: (EqPreset16) -> Unit, onBandChange: (Int, Float) -> Unit, onBassChange: (Int) -> Unit,
    onVirtChange: (Int) -> Unit, onLoudnessChange: (Int) -> Unit, onToggleDolby: (Boolean) -> Unit,
    onDolbyStrength: (Int) -> Unit, onToggleHdClarity: (Boolean) -> Unit, onSetAbA: () -> Unit,
    onSetAbB: () -> Unit, onClearAb: () -> Unit, onAddBookmark: () -> Unit, onJumpBookmark: (Long) -> Unit,
    onSetSleep: (Int) -> Unit, onToggleAlarm: (Boolean) -> Unit
) {
    var tab by remember { mutableIntStateOf(0) }
    var ambientKind by remember { mutableStateOf("Off") }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(0 to "Player", 1 to "EQ & FX", 2 to "Lyrics", 3 to "Tools").forEach { (idx, lbl) ->
                FilterChip(selected = tab == idx, onClick = { tab = idx }, label = { Text(lbl, fontSize = 11.sp) }, modifier = Modifier.weight(1f))
            }
        }
        if (tab == 0) {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = palette.surface), shape = RoundedCornerShape(16.dp)) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AlbumArtThumb(currentTrack?.contentUri, false, palette, size = 56.dp)
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(activeRadio?.name ?: currentTrack?.title ?: "No Track Playing", color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(activeRadio?.country ?: currentTrack?.artist ?: "Pick audio from Storage", color = palette.textSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                if (currentTrack != null) {
                                    IconButton(onClick = onShareTrack) { Icon(Icons.Rounded.Share, contentDescription = "Share Track", tint = palette.accent) }
                                    IconButton(onClick = onToggleFav) { Icon(if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, contentDescription = "Favorite", tint = if (isFav) palette.danger else palette.textSecondary) }
                                    IconButton(onClick = onEditTags) { Icon(Icons.Rounded.Edit, contentDescription = "Edit Track Info", tint = palette.primary) }
                                }
                            }
                            if (activeRadio == null && durMs > 0L) {
                                Slider(value = posMs.toFloat().coerceIn(0f, durMs.toFloat()), onValueChange = { onSeek(it.toLong()) }, valueRange = 0f..durMs.toFloat())
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(fmtTime(posMs), color = palette.textSecondary, fontSize = 12.sp)
                                    Text(fmtTime(durMs), color = palette.textSecondary, fontSize = 12.sp)
                                }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = onPrev, modifier = Modifier.weight(1f)) { Text("Prev") }
                                Button(onClick = onTogglePlay, colors = ButtonDefaults.buttonColors(containerColor = palette.primary), modifier = Modifier.weight(1.3f)) {
                                    Text(if (isPlaying) "Pause" else "Play", color = if (palette.isLight) Color.White else Color.Black, fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(onClick = onNext, modifier = Modifier.weight(1f)) { Text("Next") }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(selected = shuffleOn, onClick = onToggleShuffle, label = { Text(if (shuffleOn) "Shuffle ON" else "Shuffle OFF", fontSize = 11.sp) }, modifier = Modifier.weight(1f))
                                FilterChip(selected = repeatMode != Player.REPEAT_MODE_OFF, onClick = onCycleRepeat, label = {
                                    Text(when (repeatMode) { Player.REPEAT_MODE_ONE -> "Repeat One"; Player.REPEAT_MODE_ALL -> "Repeat All"; else -> "Repeat OFF" }, fontSize = 11.sp)
                                }, modifier = Modifier.weight(1f))
                                FilterChip(selected = pitch432, onClick = { onToggle432(!pitch432) }, label = { Text("432 Hz", fontSize = 11.sp) }, modifier = Modifier.weight(0.8f))
                            }
                            Text("Speed: ${String.format(Locale.US, "%.2fx", speed)}", color = palette.textSecondary, fontSize = 12.sp)
                            Slider(value = speed, onValueChange = onSpeedChange, valueRange = 0.5f..2.0f)
                        }
                    }
                }
            }
        } else if (tab == 1) {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = palette.surface), shape = RoundedCornerShape(14.dp)) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("16-Band Pro Equalizer", color = palette.textPrimary, fontWeight = FontWeight.Bold)
                                Switch(checked = eqEnabled, onCheckedChange = onToggleEq)
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Dolby Atmos (OFF default)", color = palette.textPrimary)
                                Switch(checked = dolbyOn, onCheckedChange = onToggleDolby)
                            }
                            if (dolbyOn) {
                                Text("Dolby Strength: ${dolbyStrength / 10}%", color = palette.textSecondary, fontSize = 12.sp)
                                Slider(value = dolbyStrength.toFloat(), onValueChange = { onDolbyStrength(it.toInt()) }, valueRange = 0f..1000f)
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("HD Studio Clarity (OFF default)", color = palette.textPrimary)
                                Switch(checked = hdClarityOn, onCheckedChange = onToggleHdClarity)
                            }
                            Text("Bass Boost: ${bassStrength / 10}%", color = palette.textSecondary, fontSize = 12.sp)
                            Slider(value = bassStrength.toFloat(), onValueChange = { onBassChange(it.toInt()) }, valueRange = 0f..1000f)
                            Text("3D Virtualizer: ${virtStrength / 10}%", color = palette.textSecondary, fontSize = 12.sp)
                            Slider(value = virtStrength.toFloat(), onValueChange = { onVirtChange(it.toInt()) }, valueRange = 0f..1000f)
                            Text("Loudness Gain: +${loudnessMb / 100} dB", color = palette.textSecondary, fontSize = 12.sp)
                            Slider(value = loudnessMb.toFloat(), onValueChange = { onLoudnessChange(it.toInt()) }, valueRange = 0f..1500f)
                        }
                    }
                }
                item { SectionHeading("24 Sound Presets", palette) }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        SoundEngine.presets.chunked(2).forEach { pair ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                pair.forEach { p -> FilterChip(selected = activePresetId == p.id, onClick = { onSelectPreset(p) }, label = { Text(p.name, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }, modifier = Modifier.weight(1f)) }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
                item { SectionHeading("16 Frequency Bands", palette) }
                items(16) { idx ->
                    val valDb = bands16.getOrElse(idx) { 0f }
                    val desc = SoundEngine.bandDescription(idx, langCode)
                    Card(colors = CardDefaults.cardColors(containerColor = palette.surface), shape = RoundedCornerShape(12.dp)) {
                        Column(Modifier.padding(10.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(SoundEngine.freqLabels[idx], color = palette.primary, fontWeight = FontWeight.Bold)
                                Text("${(valDb * 10f).roundToInt() / 10f} dB", color = palette.textPrimary, fontSize = 12.sp)
                            }
                            Text(desc, color = palette.textSecondary, fontSize = 11.sp)
                            Slider(value = valDb, onValueChange = { onBandChange(idx, it) }, valueRange = -12f..12f, modifier = Modifier.semantics { contentDescription = "${SoundEngine.freqLabels[idx]}, $desc, ${(valDb * 10f).roundToInt() / 10f} dB" })
                        }
                    }
                }
            }
        } else if (tab == 2) {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onFetchLyrics, colors = ButtonDefaults.buttonColors(containerColor = palette.primary), modifier = Modifier.weight(1f)) {
                        Text("Fetch Online", color = if (palette.isLight) Color.White else Color.Black, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(onClick = onPickLrcFile, modifier = Modifier.weight(1f)) { Text("Load .LRC File", color = palette.primary) }
                }
                if (lyricsLoading) CircularProgressIndicator(color = palette.primary)
                else if (lyrics.isEmpty()) Text("No lyrics loaded yet.", color = palette.textSecondary)
                else LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    itemsIndexed(lyrics) { idx, line ->
                        val nextTime = lyrics.getOrNull(idx + 1)?.timeMs ?: Long.MAX_VALUE
                        val active = line.timeMs in 1..posMs && posMs < nextTime
                        Text(line.text, color = if (active) palette.primary else palette.textPrimary, fontWeight = if (active) FontWeight.ExtraBold else FontWeight.Normal, fontSize = if (active) 16.sp else 14.sp, modifier = Modifier.fillMaxWidth().clickable { if (line.timeMs > 0) onSeek(line.timeMs) }.padding(4.dp))
                    }
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item { SectionHeading("A-B Loop & Bookmarks", palette) }
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = onSetAbA, modifier = Modifier.weight(1f)) { Text("Set A ${abStartMs?.let { fmtTime(it) } ?: ""}", fontSize = 11.sp) }
                        OutlinedButton(onClick = onSetAbB, modifier = Modifier.weight(1f)) { Text("Set B ${abEndMs?.let { fmtTime(it) } ?: ""}", fontSize = 11.sp) }
                        OutlinedButton(onClick = onClearAb, modifier = Modifier.weight(1f)) { Text("Clear", fontSize = 11.sp) }
                    }
                }
                item { Button(onClick = onAddBookmark, colors = ButtonDefaults.buttonColors(containerColor = palette.accent), modifier = Modifier.fillMaxWidth()) { Text("Bookmark (${fmtTime(posMs)})", color = Color.Black, fontWeight = FontWeight.Bold) } }
                items(bookmarks, key = { it.id }) { bm ->
                    Card(colors = CardDefaults.cardColors(containerColor = palette.surface), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth().clickable { onJumpBookmark(bm.posMs) }) {
                        Text("${bm.label} • ${fmtTime(bm.posMs)}", color = palette.textPrimary, modifier = Modifier.padding(10.dp))
                    }
                }
                item { SectionHeading("DJ Pad Studio", palette) }
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Kick", "Snare", "Horn", "Ping").forEach { pad ->
                            Button(onClick = { DJSampler.playPad(pad) }, colors = ButtonDefaults.buttonColors(containerColor = palette.primary), modifier = Modifier.weight(1f)) {
                                Text(pad, color = if (palette.isLight) Color.White else Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                item { SectionHeading("Offline Ambient Mixer", palette) }
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Off", "Rain", "Ocean", "Campfire").forEach { k ->
                            FilterChip(selected = ambientKind == k, onClick = { ambientKind = k; if (k == "Off") AmbientEngine.stop() else AmbientEngine.start(k, 0.55f) }, label = { Text(k, fontSize = 11.sp) }, modifier = Modifier.weight(1f))
                        }
                    }
                }
                item { SectionHeading("Sleep Timer & Wake-Up Alarm", palette) }
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0 to "Off", 15 to "15m", 30 to "30m", 60 to "60m").forEach { (m, l) -> FilterChip(selected = sleepMinutes == m, onClick = { onSetSleep(m) }, label = { Text(l, fontSize = 11.sp) }, modifier = Modifier.weight(1f)) }
                    }
                }
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = palette.surface), shape = RoundedCornerShape(12.dp)) {
                        Row(Modifier.padding(12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Music Alarm (${String.format(Locale.US, "%02d:%02d", alarm.hour, alarm.minute)})", color = palette.textPrimary)
                            Switch(checked = alarm.enabled, onCheckedChange = onToggleAlarm)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
fun ArkVideoPlayerScreen(
    player: Player?, title: String, isPlaying: Boolean, speed: Float, resizeMode: Int, locked: Boolean, audioOnlyBg: Boolean, palette: ThemePalette,
    onTogglePlay: () -> Unit, onSeekDelta: (Long) -> Unit, onSpeedChange: (Float) -> Unit, onCycleResize: () -> Unit,
    onToggleLock: () -> Unit, onToggleAudioOnly: () -> Unit, onPickSubtitle: () -> Unit
) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.fillMaxWidth().weight(1f).background(Color.Black).pointerInput(locked) {
            if (!locked) detectHorizontalDragGestures { _, d -> if (d > 25f) onSeekDelta(5000L) else if (d < -25f) onSeekDelta(-5000L) }
        }) {
            if (!audioOnlyBg && player != null) {
                AndroidView(
                    factory = { ctx -> PlayerView(ctx).apply { layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT); useController = !locked } },
                    update = { pv -> pv.player = player; pv.resizeMode = resizeMode; pv.useController = !locked },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(if (audioOnlyBg) "Background Audio-Only Mode" else "No Video Loaded", color = Color.White, fontWeight = FontWeight.Bold)
                    Text(title, color = palette.primary, fontSize = 13.sp)
                }
            }
        }
        if (!locked) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(onClick = onTogglePlay, colors = ButtonDefaults.buttonColors(containerColor = palette.primary), modifier = Modifier.weight(1f)) {
                    Text(if (isPlaying) "Pause" else "Play", color = if (palette.isLight) Color.White else Color.Black, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(onClick = onCycleResize, modifier = Modifier.weight(1f)) {
                    Text(when (resizeMode) { AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> "Zoom"; AspectRatioFrameLayout.RESIZE_MODE_FILL -> "Fill"; else -> "Fit" }, fontSize = 12.sp)
                }
                OutlinedButton(onClick = onToggleAudioOnly, modifier = Modifier.weight(1f)) { Text(if (audioOnlyBg) "Show Video" else "Audio Only", fontSize = 11.sp) }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick = onPickSubtitle, modifier = Modifier.weight(1f)) { Text("Subtitles", fontSize = 11.sp) }
                OutlinedButton(onClick = { onSpeedChange(if (speed >= 2f) 0.75f else speed + 0.25f) }, modifier = Modifier.weight(1f)) { Text("${speed}x", fontSize = 11.sp) }
                OutlinedButton(onClick = onToggleLock, modifier = Modifier.weight(1f)) { Icon(Icons.Rounded.Lock, contentDescription = "Lock Screen") }
            }
        } else Button(onClick = onToggleLock, modifier = Modifier.fillMaxWidth()) { Text("Unlock Video Controls") }
    }
}

@Composable
fun OnlineRadioScreen(
    radioClient: RadioApi, favRadios: List<RadioStation>, customRadios: List<RadioStation>, lockedCountry: String?, activeRadio: RadioStation?, palette: ThemePalette,
    onLockCountry: (String?) -> Unit, onPlayRadio: (RadioStation) -> Unit, onToggleFavRadio: (RadioStation) -> Unit, onOpenAddCustomRadio: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var tab by remember { mutableIntStateOf(0) }
    var searchQ by remember { mutableStateOf("") }
    var selectedCountry by remember { mutableStateOf(lockedCountry ?: "India") }
    var countries by remember { mutableStateOf<List<RadioCategory>>(emptyList()) }
    var stations by remember { mutableStateOf<List<RadioStation>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }

    LaunchedEffect(tab, selectedCountry) {
        if (tab == 0) { loading = true; stations = radioClient.getStationsByCountry(selectedCountry); loading = false }
        else if (tab == 1 && countries.isEmpty()) { loading = true; countries = radioClient.getCountries(); loading = false }
    }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(selected = tab == 0, onClick = { tab = 0 }, label = { Text(selectedCountry, fontSize = 11.sp, maxLines = 1) }, modifier = Modifier.weight(1f))
            FilterChip(selected = tab == 1, onClick = { tab = 1 }, label = { Text("Countries", fontSize = 11.sp) }, modifier = Modifier.weight(1f))
            FilterChip(selected = tab == 2, onClick = { tab = 2 }, label = { Text("Favs (${favRadios.size + customRadios.size})", fontSize = 11.sp) }, modifier = Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(value = searchQ, onValueChange = { searchQ = it }, label = { Text("Search radio stations") }, singleLine = true, modifier = Modifier.weight(1f))
            Button(onClick = { if (searchQ.isNotBlank()) { tab = 0; scope.launch { loading = true; stations = radioClient.searchStations(searchQ.trim()); loading = false } } }, colors = ButtonDefaults.buttonColors(containerColor = palette.primary)) {
                Text("Go", color = if (palette.isLight) Color.White else Color.Black, fontWeight = FontWeight.Bold)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onOpenAddCustomRadio, modifier = Modifier.weight(1f)) { Icon(Icons.Rounded.Add, contentDescription = null); Spacer(Modifier.width(4.dp)); Text("Custom URL", fontSize = 11.sp) }
            OutlinedButton(onClick = { onLockCountry(if (lockedCountry == selectedCountry) null else selectedCountry) }, modifier = Modifier.weight(1f)) { Icon(Icons.Rounded.Lock, contentDescription = null); Spacer(Modifier.width(4.dp)); Text(if (lockedCountry == selectedCountry) "Unlock" else "Lock $selectedCountry", fontSize = 11.sp, maxLines = 1) }
        }
        if (loading) Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.Center) { CircularProgressIndicator(color = palette.primary) }
        else if (tab == 1) {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(countries, key = { it.name }) { c ->
                    Card(colors = CardDefaults.cardColors(containerColor = palette.surface), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().clickable { selectedCountry = c.name; tab = 0 }) {
                        Row(Modifier.padding(12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(c.name, color = palette.textPrimary, fontWeight = FontWeight.SemiBold)
                            Text("${c.stationCount} stations", color = palette.textSecondary, fontSize = 12.sp)
                        }
                    }
                }
            }
        } else {
            val list = if (tab == 2) (customRadios + favRadios).distinctBy { it.streamUrl } else stations
            if (list.isEmpty()) Text("No stations found.", color = palette.textSecondary, fontSize = 13.sp)
            else LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item { SectionHeading("${list.size} Stations", palette) }
                itemsIndexed(list, key = { idx, st -> "${idx}_${st.uuid}" }) { _, st ->
                    val isFav = favRadios.any { it.streamUrl == st.streamUrl }
                    val isNow = activeRadio?.streamUrl == st.streamUrl
                    Card(colors = CardDefaults.cardColors(containerColor = if (isNow) palette.surfaceElevated else palette.surface), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().clickable { onPlayRadio(st) }) {
                        Row(Modifier.padding(12.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(st.name, color = if (isNow) palette.primary else palette.textPrimary, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${st.country} • ${st.codec} ${if (st.bitrate > 0) "${st.bitrate}kbps" else ""}", color = palette.textSecondary, fontSize = 12.sp)
                            }
                            IconButton(onClick = { onToggleFavRadio(st) }) { Icon(if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, contentDescription = "Favorite ${st.name}", tint = if (isFav) palette.danger else palette.textSecondary) }
                        }
                    }
                }
            }
        }
    }
}
