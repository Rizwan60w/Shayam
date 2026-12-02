package com.arkfile.suite.ui

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arkfile.suite.data.ThumbCache
import com.arkfile.suite.model.MimeKind
import com.arkfile.suite.model.StorageVolumeInfo
import com.arkfile.suite.model.ThemePalette
import com.arkfile.suite.model.fmtSize
import java.io.File

@Composable
fun SectionHeading(text: String, palette: ThemePalette, modifier: Modifier = Modifier) {
    Text(text = text, color = palette.primary, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = modifier.semantics { heading() })
}

@Composable
fun FileTypeBadge(kind: MimeKind, palette: ThemePalette, size: Dp = 42.dp) {
    val (tag, tint) = when (kind) {
        MimeKind.FOLDER -> "DIR" to Color(0xFFF59E0B)
        MimeKind.AUDIO -> "MP3" to Color(0xFF38BDF8)
        MimeKind.VIDEO -> "VID" to Color(0xFFA855F7)
        MimeKind.IMAGE -> "IMG" to Color(0xFF10B981)
        MimeKind.PDF -> "PDF" to Color(0xFFF43F5E)
        MimeKind.TEXT -> "TXT" to Color(0xFF22D3EE)
        MimeKind.ARCHIVE -> "ZIP" to Color(0xFFFB923C)
        MimeKind.APK -> "APK" to Color(0xFF84CC16)
        MimeKind.OTHER -> "FILE" to palette.textSecondary
    }
    Box(
        modifier = Modifier.size(size).clip(RoundedCornerShape(10.dp)).background(tint.copy(alpha = 0.16f)).border(1.dp, tint.copy(alpha = 0.45f), RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center
    ) {
        Text(tag, color = tint, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
fun AlbumArtThumb(uri: Uri?, isVideo: Boolean, palette: ThemePalette, size: Dp = 46.dp) {
    val ctx = LocalContext.current
    var bmp by remember(uri) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(uri) { bmp = if (uri != null) ThumbCache.load(ctx, uri, isVideo) else null }
    Box(modifier = Modifier.size(size).clip(RoundedCornerShape(10.dp)).background(palette.surfaceElevated), contentAlignment = Alignment.Center) {
        val b = bmp
        if (b != null) Image(bitmap = b.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        else Text(if (isVideo) "VID" else "MUS", color = palette.primary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun StorageUsageCard(vol: StorageVolumeInfo, palette: ThemePalette, onOpen: () -> Unit) {
    val used = (vol.totalBytes - vol.freeBytes).coerceAtLeast(0L)
    val pct = if (vol.totalBytes > 0L) (used.toFloat() / vol.totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
    val pctInt = (pct * 100f).toInt()
    Card(
        colors = CardDefaults.cardColors(containerColor = palette.surface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
            .semantics(mergeDescendants = true) { contentDescription = "${vol.label}, ${fmtSize(vol.freeBytes)} free of ${fmtSize(vol.totalBytes)}, $pctInt percent used" }
            .clickable { onOpen() }
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(vol.label, color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text("$pctInt% used", color = palette.primary, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            }
            LinearProgressIndicator(progress = { pct }, color = if (pct > 0.9f) palette.danger else palette.primary, trackColor = palette.surfaceElevated, modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(6.dp)))
            Text("${fmtSize(vol.freeBytes)} free • ${fmtSize(vol.totalBytes)} total", color = palette.textSecondary, fontSize = 12.sp)
        }
    }
}

@Composable
fun BreadcrumbBar(currentPath: String, palette: ThemePalette, onNavigateUp: () -> Unit, onJumpToPath: (String) -> Unit) {
    val parts = remember(currentPath) {
        val list = mutableListOf<Pair<String, String>>()
        var f: File? = File(currentPath)
        while (f != null && f.absolutePath.length > 1) {
            list.add(0, (f.name.ifBlank { f.absolutePath }) to f.absolutePath)
            if (f.absolutePath == "/storage/emulated/0") break
            f = f.parentFile
        }
        list
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onNavigateUp) { Icon(Icons.Rounded.ArrowBack, contentDescription = "Navigate Up", tint = palette.primary) }
        Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            parts.forEachIndexed { idx, (label, path) ->
                TextButton(onClick = { onJumpToPath(path) }) {
                    Text(if (idx == parts.lastIndex) label else "$label /", color = if (idx == parts.lastIndex) palette.primary else palette.textSecondary, fontWeight = if (idx == parts.lastIndex) FontWeight.Bold else FontWeight.Normal, fontSize = 12.sp)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CollapsibleAlphaFilter(selectedLetter: String, palette: ThemePalette, onSelectLetter: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val letters = remember { listOf("All") + ('A'..'Z').map { it.toString() } + listOf("0-9") }
    Column(Modifier.fillMaxWidth()) {
        OutlinedButton(
            onClick = { expanded = !expanded },
            modifier = Modifier.fillMaxWidth().semantics {
                contentDescription = if (expanded) "Collapse A to Z Filter, selected $selectedLetter" else "Expand A to Z Filter, currently $selectedLetter"
            }
        ) {
            Text(if (selectedLetter == "All") "A-Z Filter (All)" else "A-Z Filter: Alphabet $selectedLetter", color = palette.primary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.weight(1f))
            Icon(if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = palette.primary)
        }
        AnimatedVisibility(visible = expanded) {
            FlowRow(modifier = Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                letters.forEach { ch ->
                    val talkLabel = when (ch) { "All" -> "Show all files"; "0-9" -> "Numbers 0 to 9"; else -> "Alphabet $ch" }
                    FilterChip(
                        selected = selectedLetter == ch,
                        onClick = { onSelectLetter(ch); expanded = false },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = palette.primary, selectedLabelColor = if (palette.isLight) Color.White else Color.Black),
                        label = { Text(ch, fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                        modifier = Modifier.semantics { contentDescription = talkLabel }
                    )
                }
            }
        }
    }
}

@Composable
fun MiniPlayerBar(title: String, subtitle: String, isPlaying: Boolean, palette: ThemePalette, onTogglePlay: () -> Unit, onNext: () -> Unit, onOpenFull: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = palette.surfaceElevated),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().clickable { onOpenFull() }.semantics { contentDescription = "Mini Player: $title, $subtitle. Tap to open full player" }
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = palette.primary)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, color = palette.textSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            TextButton(onClick = onTogglePlay) { Text(if (isPlaying) "Pause" else "Play", color = palette.primary, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
            TextButton(onClick = onNext) { Text("Next", color = palette.accent, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
        }
    }
}
