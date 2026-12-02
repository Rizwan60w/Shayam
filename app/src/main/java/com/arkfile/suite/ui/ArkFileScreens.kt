package com.arkfile.suite.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arkfile.suite.data.CleanerReport
import com.arkfile.suite.model.BookmarkItem
import com.arkfile.suite.model.FileCategory
import com.arkfile.suite.model.FileItem
import com.arkfile.suite.model.MimeKind
import com.arkfile.suite.model.SafRoot
import com.arkfile.suite.model.StorageVolumeInfo
import com.arkfile.suite.model.ThemePalette
import com.arkfile.suite.model.TrashEntry
import com.arkfile.suite.model.fmtSize
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeDashboardScreen(
    volumes: List<StorageVolumeInfo>,
    safRoots: List<SafRoot>,
    bookmarks: List<BookmarkItem>,
    palette: ThemePalette,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onRunGlobalSearch: () -> Unit,
    onOpenVolume: (String) -> Unit,
    onOpenCategory: (FileCategory) -> Unit,
    onOpenSafRoot: (SafRoot) -> Unit,
    onAddSafRoot: () -> Unit,
    onOpenBookmark: (BookmarkItem) -> Unit,
    onOpenCleaner: () -> Unit,
    onOpenTrash: () -> Unit
) {
    val categories = remember {
        listOf(
            FileCategory.AUDIO to "Audio", FileCategory.VIDEO to "Video",
            FileCategory.IMAGES to "Images", FileCategory.DOCUMENTS to "Documents",
            FileCategory.DOWNLOADS to "Downloads", FileCategory.APKS to "APKs",
            FileCategory.RECENT to "Recent Files"
        )
    }

    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(value = searchQuery, onValueChange = onSearchQueryChange, label = { Text("Search files across storage") }, singleLine = true, modifier = Modifier.weight(1f))
                Button(onClick = onRunGlobalSearch, colors = ButtonDefaults.buttonColors(containerColor = palette.primary)) {
                    Icon(Icons.Rounded.Search, contentDescription = "Search", tint = if (palette.isLight) Color.White else Color.Black)
                }
            }
        }
        item { SectionHeading("Storage", palette) }
        items(volumes, key = { it.rootPath }) { vol -> StorageUsageCard(vol, palette) { onOpenVolume(vol.rootPath) } }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                SectionHeading("Android 13+ SAF Folders", palette)
                TextButton(onClick = onAddSafRoot) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = palette.primary)
                    Spacer(Modifier.width(4.dp))
                    Text("Grant Folder", color = palette.primary)
                }
            }
        }
        if (safRoots.isNotEmpty()) {
            items(safRoots, key = { it.uriString }) { sr ->
                Card(colors = CardDefaults.cardColors(containerColor = palette.surface), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().clickable { onOpenSafRoot(sr) }) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        FileTypeBadge(MimeKind.FOLDER, palette, size = 36.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(sr.label, color = palette.textPrimary, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        item { SectionHeading("Categories", palette) }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                categories.chunked(2).forEach { pair ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { (cat, label) ->
                            val catKind = when (cat) {
                                FileCategory.AUDIO -> MimeKind.AUDIO
                                FileCategory.VIDEO -> MimeKind.VIDEO
                                FileCategory.IMAGES -> MimeKind.IMAGE
                                FileCategory.DOCUMENTS -> MimeKind.PDF
                                FileCategory.DOWNLOADS -> MimeKind.FOLDER
                                FileCategory.APKS -> MimeKind.APK
                                FileCategory.RECENT -> MimeKind.OTHER
                            }
                            Card(colors = CardDefaults.cardColors(containerColor = palette.surface), shape = RoundedCornerShape(16.dp), modifier = Modifier.weight(1f).clickable { onOpenCategory(cat) }) {
                                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    FileTypeBadge(catKind, palette, size = 34.dp)
                                    Text(label, color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                }
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onOpenCleaner, modifier = Modifier.weight(1f)) { Text("Storage Cleaner", color = palette.primary) }
                OutlinedButton(onClick = onOpenTrash, modifier = Modifier.weight(1f)) { Text("Recycle Bin", color = palette.accent) }
            }
        }
        if (bookmarks.isNotEmpty()) {
            item { SectionHeading("Bookmarks", palette) }
            items(bookmarks, key = { it.path }) { bm ->
                Card(colors = CardDefaults.cardColors(containerColor = palette.surface), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().clickable { onOpenBookmark(bm) }) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Star, contentDescription = null, tint = palette.primary)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(bm.label, color = palette.textPrimary, fontWeight = FontWeight.SemiBold)
                            Text(bm.path, color = palette.textSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FolderBrowserScreen(
    currentPath: String,
    items: List<FileItem>,
    selectedPaths: Set<String>,
    clipboardCount: Int,
    clipboardIsMove: Boolean,
    searchQuery: String,
    alphaFilter: String,
    sortOrder: String,
    isGridView: Boolean,
    showHidden: Boolean,
    palette: ThemePalette,
    onNavigateUp: () -> Unit,
    onJumpToPath: (String) -> Unit,
    onSearchChange: (String) -> Unit,
    onAlphaChange: (String) -> Unit,
    onSortChange: (String) -> Unit,
    onToggleGrid: () -> Unit,
    onToggleHidden: () -> Unit,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onToggleSelectItem: (FileItem) -> Unit,
    onOpenItem: (FileItem) -> Unit,
    onPlayAllFolder: (Boolean) -> Unit,
    onPasteHere: () -> Unit,
    onBookmarkFolder: () -> Unit,
    onNewFolder: () -> Unit,
    onNewFile: () -> Unit,
    onCopySelected: () -> Unit,
    onMoveSelected: () -> Unit,
    onShareSelected: () -> Unit,
    onRenameSelected: () -> Unit,
    onBatchRenameSelected: () -> Unit,
    onDeleteSelected: () -> Unit,
    onZipSelected: () -> Unit,
    onShareItem: (FileItem) -> Unit,
    onPropertiesItem: (FileItem) -> Unit,
    onOpenCleaner: () -> Unit
) {
    var showFolderMore by remember { mutableStateOf(false) }
    val hasMedia = remember(items) { items.any { it.mimeKind == MimeKind.AUDIO || it.mimeKind == MimeKind.VIDEO } }
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.US) }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { BreadcrumbBar(currentPath, palette, onNavigateUp, onJumpToPath) }
            IconButton(onClick = onBookmarkFolder) { Icon(Icons.Rounded.Star, contentDescription = "Bookmark this folder", tint = palette.primary) }
            IconButton(onClick = { showFolderMore = true }) { Icon(Icons.Rounded.MoreVert, contentDescription = "Folder More Options", tint = palette.textPrimary) }
            DropdownMenu(expanded = showFolderMore, onDismissRequest = { showFolderMore = false }) {
                DropdownMenuItem(text = { Text("New Folder") }, onClick = { showFolderMore = false; onNewFolder() })
                DropdownMenuItem(text = { Text("New Text File") }, onClick = { showFolderMore = false; onNewFile() })
                DropdownMenuItem(text = { Text("Select All") }, onClick = { showFolderMore = false; onSelectAll() })
                DropdownMenuItem(text = { Text(if (isGridView) "Switch to List View" else "Switch to Grid View") }, onClick = { showFolderMore = false; onToggleGrid() })
                DropdownMenuItem(text = { Text(if (showHidden) "Hide Hidden Files" else "Show Hidden Files") }, onClick = { showFolderMore = false; onToggleHidden() })
                DropdownMenuItem(text = { Text("Storage Cleaner") }, onClick = { showFolderMore = false; onOpenCleaner() })
            }
        }

        OutlinedTextField(value = searchQuery, onValueChange = onSearchChange, label = { Text("Search in this folder") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        CollapsibleAlphaFilter(alphaFilter, palette, onAlphaChange)

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("name" to "Name", "date" to "Date", "size" to "Size", "type" to "Type").forEach { (id, lbl) ->
                FilterChip(selected = sortOrder == id, onClick = { onSortChange(id) }, label = { Text(lbl, fontSize = 11.sp) }, modifier = Modifier.weight(1f))
            }
        }

        if (hasMedia) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { onPlayAllFolder(false) }, colors = ButtonDefaults.buttonColors(containerColor = palette.primary), modifier = Modifier.weight(1f)) {
                    Text("Play All", color = if (palette.isLight) Color.White else Color.Black, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(onClick = { onPlayAllFolder(true) }, modifier = Modifier.weight(1f)) {
                    Text("Shuffle Folder", color = palette.primary, fontWeight = FontWeight.Bold)
                }
            }
        }

        if (clipboardCount > 0) {
            Button(onClick = onPasteHere, colors = ButtonDefaults.buttonColors(containerColor = palette.accent), modifier = Modifier.fillMaxWidth()) {
                Text(if (clipboardIsMove) "Move $clipboardCount item(s) here" else "Paste $clipboardCount item(s) here", color = Color.Black, fontWeight = FontWeight.Bold)
            }
        }

        if (selectedPaths.isNotEmpty()) {
            Card(colors = CardDefaults.cardColors(containerColor = palette.surfaceElevated), shape = RoundedCornerShape(12.dp)) {
                Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("${selectedPaths.size} selected", color = palette.primary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Row {
                            TextButton(onClick = onShareSelected) { Text("Share", color = palette.accent, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                            TextButton(onClick = onClearSelection) { Text("Clear", color = palette.textSecondary, fontSize = 12.sp) }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = onCopySelected, modifier = Modifier.weight(1f)) { Text("Copy", fontSize = 11.sp) }
                        TextButton(onClick = onMoveSelected, modifier = Modifier.weight(1f)) { Text("Move", fontSize = 11.sp) }
                        TextButton(onClick = if (selectedPaths.size > 1) onBatchRenameSelected else onRenameSelected, modifier = Modifier.weight(1f)) { Text("Rename", fontSize = 11.sp) }
                        TextButton(onClick = onZipSelected, modifier = Modifier.weight(1f)) { Text("ZIP", fontSize = 11.sp) }
                        TextButton(onClick = onDeleteSelected, modifier = Modifier.weight(1f)) { Text("Delete", color = palette.danger, fontSize = 11.sp) }
                    }
                }
            }
        }

        if (items.isEmpty()) {
            Text("No files match here.", color = palette.textSecondary, fontSize = 13.sp, modifier = Modifier.padding(16.dp))
        } else if (isGridView) {
            LazyVerticalGrid(columns = GridCells.Fixed(2), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(items, key = { it.path }) { item ->
                    val isSel = item.path in selectedPaths
                    Card(
                        colors = CardDefaults.cardColors(containerColor = if (isSel) palette.surfaceElevated else palette.surface),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().combinedClickable(
                            onClick = { if (selectedPaths.isNotEmpty()) onToggleSelectItem(item) else onOpenItem(item) },
                            onLongClick = { onToggleSelectItem(item) }
                        )
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                FileTypeBadge(item.mimeKind, palette, size = 38.dp)
                                if (isSel) Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = palette.primary)
                            }
                            Text(item.name, color = palette.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(if (item.isDirectory) "Folder" else fmtSize(item.sizeBytes), color = palette.textSecondary, fontSize = 11.sp)
                        }
                    }
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(items, key = { it.path }) { item ->
                    val isSel = item.path in selectedPaths
                    val meta = if (item.isDirectory) "Folder • ${dateFmt.format(Date(item.lastModifiedMs))}" else "${fmtSize(item.sizeBytes)} • ${dateFmt.format(Date(item.lastModifiedMs))}"
                    Card(
                        colors = CardDefaults.cardColors(containerColor = if (isSel) palette.surfaceElevated else palette.surface),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().combinedClickable(
                            onClick = { if (selectedPaths.isNotEmpty()) onToggleSelectItem(item) else onOpenItem(item) },
                            onLongClick = { onToggleSelectItem(item) }
                        )
                    ) {
                        Row(Modifier.padding(10.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            if (selectedPaths.isNotEmpty()) Checkbox(checked = isSel, onCheckedChange = { onToggleSelectItem(item) })
                            FileTypeBadge(item.mimeKind, palette)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f).semantics(mergeDescendants = true) { contentDescription = "${item.name}, $meta" }) {
                                Text(item.name, color = palette.textPrimary, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(meta, color = palette.textSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (!item.isDirectory) {
                                IconButton(onClick = { onShareItem(item) }) { Icon(Icons.Rounded.Share, contentDescription = "Share ${item.name}", tint = palette.textSecondary) }
                            }
                            TextButton(onClick = { onPropertiesItem(item) }, modifier = Modifier.semantics { contentDescription = "Properties for ${item.name}" }) {
                                Text("Info", color = palette.primary, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CleanerAndTrashScreen(
    isTrash: Boolean,
    report: CleanerReport?,
    trashItems: List<TrashEntry>,
    palette: ThemePalette,
    onRefreshCleaner: () -> Unit,
    onDeleteFiles: (List<FileItem>) -> Unit,
    onRestoreTrash: (TrashEntry) -> Unit,
    onDeleteTrashForever: (TrashEntry) -> Unit,
    onEmptyTrash: () -> Unit
) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (isTrash) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                SectionHeading("Recycle Bin (${trashItems.size})", palette)
                if (trashItems.isNotEmpty()) TextButton(onClick = onEmptyTrash) { Text("Empty Trash", color = palette.danger) }
            }
            if (trashItems.isEmpty()) Text("Recycle Bin is empty.", color = palette.textSecondary)
            else LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(trashItems, key = { it.id }) { tr ->
                    Card(colors = CardDefaults.cardColors(containerColor = palette.surface), shape = RoundedCornerShape(14.dp)) {
                        Row(Modifier.padding(12.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(tr.name, color = palette.textPrimary, fontWeight = FontWeight.Bold)
                                Text("${fmtSize(tr.sizeBytes)} • ${tr.originalPath}", color = palette.textSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            TextButton(onClick = { onRestoreTrash(tr) }) { Text("Restore", color = palette.accent) }
                            IconButton(onClick = { onDeleteTrashForever(tr) }) { Icon(Icons.Rounded.Delete, contentDescription = "Delete ${tr.name} forever", tint = palette.danger) }
                        }
                    }
                }
            }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                SectionHeading("Smart Storage Cleaner", palette)
                IconButton(onClick = onRefreshCleaner) { Icon(Icons.Rounded.Refresh, contentDescription = "Rescan Storage", tint = palette.primary) }
            }
            if (report == null) Text("Scanning storage...", color = palette.textSecondary)
            else LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = palette.surface), shape = RoundedCornerShape(14.dp)) {
                        Row(Modifier.padding(12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text("Empty Folders: ${report.emptyFolders.size}", color = palette.textPrimary, fontWeight = FontWeight.Bold)
                                Text("Safe to clean up", color = palette.textSecondary, fontSize = 12.sp)
                            }
                            if (report.emptyFolders.isNotEmpty()) {
                                Button(onClick = { onDeleteFiles(report.emptyFolders) }, colors = ButtonDefaults.buttonColors(containerColor = palette.danger)) { Text("Clean", color = Color.White) }
                            }
                        }
                    }
                }
                item { SectionHeading("Large Files (> 50 MB): ${report.largeFiles.size}", palette) }
                items(report.largeFiles, key = { "lg_${it.path}" }) { f ->
                    Card(colors = CardDefaults.cardColors(containerColor = palette.surface), shape = RoundedCornerShape(12.dp)) {
                        Row(Modifier.padding(10.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(f.name, color = palette.textPrimary, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(fmtSize(f.sizeBytes), color = palette.textSecondary, fontSize = 12.sp)
                            }
                            IconButton(onClick = { onDeleteFiles(listOf(f)) }) { Icon(Icons.Rounded.Delete, contentDescription = "Delete ${f.name}", tint = palette.danger) }
                        }
                    }
                }
                item { SectionHeading("Possible Duplicates: ${report.duplicates.size}", palette) }
                items(report.duplicates, key = { "dp_${it.path}" }) { f ->
                    Card(colors = CardDefaults.cardColors(containerColor = palette.surface), shape = RoundedCornerShape(12.dp)) {
                        Row(Modifier.padding(10.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(f.name, color = palette.textPrimary, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${fmtSize(f.sizeBytes)} • ${f.path}", color = palette.textSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            IconButton(onClick = { onDeleteFiles(listOf(f)) }) { Icon(Icons.Rounded.Delete, contentDescription = "Delete duplicate ${f.name}", tint = palette.danger) }
                        }
                    }
                }
            }
        }
    }
}
