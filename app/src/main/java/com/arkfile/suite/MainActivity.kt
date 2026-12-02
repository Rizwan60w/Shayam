package com.arkfile.suite

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.media3.ui.AspectRatioFrameLayout
import com.arkfile.suite.audio.AudioSessionBridge
import com.arkfile.suite.audio.SoundEngine
import com.arkfile.suite.data.ArkFileOps
import com.arkfile.suite.data.ArkPrefs
import com.arkfile.suite.data.CleanerReport
import com.arkfile.suite.data.LyricsEngine
import com.arkfile.suite.data.RadioApi
import com.arkfile.suite.data.SafBridge
import com.arkfile.suite.data.StorageInspector
import com.arkfile.suite.model.ArkScreen
import com.arkfile.suite.model.BookmarkItem
import com.arkfile.suite.model.FileCategory
import com.arkfile.suite.model.FileItem
import com.arkfile.suite.model.LyricsLine
import com.arkfile.suite.model.MediaFile
import com.arkfile.suite.model.MimeKind
import com.arkfile.suite.model.RadioStation
import com.arkfile.suite.model.TimedBookmark
import com.arkfile.suite.model.TrackTagOverride
import com.arkfile.suite.model.paletteFor
import com.arkfile.suite.service.ArkAlarmReceiver
import com.arkfile.suite.service.ArkMediaService
import com.arkfile.suite.ui.AppNavigationDrawerContent
import com.arkfile.suite.ui.ArkAudioPlayerScreen
import com.arkfile.suite.ui.ArkVideoPlayerScreen
import com.arkfile.suite.ui.CleanerAndTrashScreen
import com.arkfile.suite.ui.FilePropertiesDialog
import com.arkfile.suite.ui.FolderBrowserScreen
import com.arkfile.suite.ui.HomeDashboardScreen
import com.arkfile.suite.ui.ImageViewerScreen
import com.arkfile.suite.ui.MiniPlayerBar
import com.arkfile.suite.ui.OnlineRadioScreen
import com.arkfile.suite.ui.PdfViewerScreen
import com.arkfile.suite.ui.SettingsScreen
import com.arkfile.suite.ui.TextEditorScreen
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

class MainActivity : ComponentActivity() {

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            val ctx = LocalContext.current
            val scope = rememberCoroutineScope()
            val prefs = remember { ArkPrefs(ctx) }
            val radioApi = remember { RadioApi() }
            val snackbarHostState = remember { SnackbarHostState() }
            val drawerState = rememberDrawerState(DrawerValue.Closed)

            var themeId by remember { mutableStateOf(prefs.loadTheme()) }
            val palette = paletteFor(themeId)
            var screen by remember { mutableStateOf(ArkScreen.HOME) }
            var currentPath by remember { mutableStateOf(Environment.getExternalStorageDirectory()?.absolutePath ?: "/storage/emulated/0") }
            var currentCategory by remember { mutableStateOf(FileCategory.RECENT) }
            var folderItems by remember { mutableStateOf<List<FileItem>>(emptyList()) }
            var folderSearch by remember { mutableStateOf("") }
            var homeSearch by remember { mutableStateOf("") }
            var alphaFilter by remember { mutableStateOf("All") }
            var sortOrder by remember { mutableStateOf(prefs.getSortOrder()) }
            var isGridView by remember { mutableStateOf(prefs.isGridView()) }
            var showHidden by remember { mutableStateOf(prefs.showHidden()) }
            var useTrash by remember { mutableStateOf(prefs.useTrash()) }
            var langCode by remember { mutableStateOf(prefs.getLangCode()) }

            var selectedPaths by remember { mutableStateOf<Set<String>>(emptySet()) }
            var clipboardItems by remember { mutableStateOf<List<FileItem>>(emptyList()) }
            var clipboardIsMove by remember { mutableStateOf(false) }

            var volumes by remember { mutableStateOf(StorageInspector.getVolumes(ctx)) }
            var safRoots by remember { mutableStateOf(prefs.loadSafRoots()) }
            var bookmarks by remember { mutableStateOf(prefs.loadBookmarks()) }
            var trashItems by remember { mutableStateOf(prefs.loadTrash()) }
            var cleanerReport by remember { mutableStateOf<CleanerReport?>(null) }
            var reloadNonce by remember { mutableIntStateOf(0) }

            var viewingFilePath by remember { mutableStateOf("") }
            var propsItem by remember { mutableStateOf<FileItem?>(null) }
            var showHomeMore by remember { mutableStateOf(false) }
            var showNewFolderDlg by remember { mutableStateOf(false) }
            var showNewFileDlg by remember { mutableStateOf(false) }
            var showRenameDlg by remember { mutableStateOf(false) }
            var showBatchRenameDlg by remember { mutableStateOf(false) }
            var showTagEditorDlg by remember { mutableStateOf(false) }
            var showCustomRadioDlg by remember { mutableStateOf(false) }
            var showPrivacyDlg by remember { mutableStateOf(false) }
            var dlgInputA by remember { mutableStateOf("") }
            var dlgInputB by remember { mutableStateOf("") }
            var dlgInputC by remember { mutableStateOf("") }

            var controller by remember { mutableStateOf<MediaController?>(null) }
            var queue by remember { mutableStateOf<List<MediaFile>>(emptyList()) }
            var currentTrack by remember { mutableStateOf<MediaFile?>(null) }
            var activeRadio by remember { mutableStateOf<RadioStation?>(null) }
            var isPlaying by remember { mutableStateOf(false) }
            var posMs by remember { mutableLongStateOf(0L) }
            var durMs by remember { mutableLongStateOf(0L) }
            var shuffleOn by remember { mutableStateOf(false) }
            var repeatMode by remember { mutableIntStateOf(Player.REPEAT_MODE_OFF) }
            var speed by remember { mutableFloatStateOf(1f) }
            var pitch432 by remember { mutableStateOf(false) }
            var eqEnabled by remember { mutableStateOf(true) }
            var activePresetId by remember { mutableStateOf("flat") }
            var bands16 by remember { mutableStateOf(List(16) { 0f }) }
            var bassStrength by remember { mutableIntStateOf(0) }
            var virtStrength by remember { mutableIntStateOf(0) }
            var loudnessMb by remember { mutableIntStateOf(0) }
            var dolbyOn by remember { mutableStateOf(false) }
            var dolbyStrength by remember { mutableIntStateOf(500) }
            var hdClarityOn by remember { mutableStateOf(false) }
            var ultraBatteryOn by remember { mutableStateOf(true) }
            var silenceSkipOn by remember { mutableStateOf(false) }
            var resizeMode by remember { mutableIntStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT) }
            var videoLocked by remember { mutableStateOf(false) }
            var videoAudioOnly by remember { mutableStateOf(false) }

            var lyrics by remember { mutableStateOf<List<LyricsLine>>(emptyList()) }
            var lyricsLoading by remember { mutableStateOf(false) }
            var abStartMs by remember { mutableStateOf<Long?>(null) }
            var abEndMs by remember { mutableStateOf<Long?>(null) }
            var sleepMinutes by remember { mutableIntStateOf(0) }
            var timedBookmarks by remember { mutableStateOf<List<TimedBookmark>>(emptyList()) }
            var favMedia by remember { mutableStateOf(prefs.loadFavorites()) }
            var favRadios by remember { mutableStateOf(prefs.loadFavRadios()) }
            var customRadios by remember { mutableStateOf(prefs.loadCustomRadios()) }
            var lockedCountry by remember { mutableStateOf<String?>(null) }
            var alarm by remember { mutableStateOf(prefs.loadAlarm()) }

            fun toast(msg: String) { scope.launch { snackbarHostState.showSnackbar(msg) } }

            fun shareFiles(items: List<FileItem>) {
                val files = items.filter { !it.isDirectory && File(it.path).exists() }
                if (files.isEmpty()) { toast("Select at least one file to share"); return }
                try {
                    val uris = ArrayList<Uri>(files.map { FileProvider.getUriForFile(ctx, "${packageName}.fileprovider", File(it.path)) })
                    val intent = if (uris.size == 1) {
                        Intent(Intent.ACTION_SEND).apply {
                            type = "*/*"
                            putExtra(Intent.EXTRA_STREAM, uris[0])
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                    } else {
                        Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                            type = "*/*"
                            putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                    }
                    startActivity(Intent.createChooser(intent, "Share ${files.size} file(s)"))
                } catch (_: Throwable) { toast("Unable to share selected file(s)") }
            }

            fun sharePath(path: String) {
                val f = File(path)
                if (f.exists()) shareFiles(listOf(ArkFileOps.toFileItem(f)))
            }

            fun requestAllFilesAccess() {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !Environment.isExternalStorageManager()) {
                    try {
                        startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$packageName")))
                    } catch (_: Throwable) {
                        startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                    }
                }
            }

            val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
                volumes = StorageInspector.getVolumes(ctx)
                reloadNonce++
            }
            val safLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
                if (uri != null) {
                    val added = SafBridge.persistSafUri(ctx, uri, prefs)
                    if (added != null) { safRoots = prefs.loadSafRoots(); toast("Added SAF folder: ${added.label}") }
                }
            }
            val lrcPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                if (uri != null) scope.launch { lyrics = LyricsEngine.loadFromUri(ctx, uri) }
            }

            LaunchedEffect(Unit) {
                val needed = mutableListOf<String>()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    listOf(Manifest.permission.READ_MEDIA_AUDIO, Manifest.permission.READ_MEDIA_VIDEO, Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.POST_NOTIFICATIONS)
                        .forEach { if (ContextCompat.checkSelfPermission(ctx, it) != PackageManager.PERMISSION_GRANTED) needed.add(it) }
                } else if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                    needed.add(Manifest.permission.READ_EXTERNAL_STORAGE)
                }
                if (needed.isNotEmpty()) permLauncher.launch(needed.toTypedArray())
            }

            DisposableEffect(Unit) {
                val token = SessionToken(ctx, ComponentName(ctx, ArkMediaService::class.java))
                val future = MediaController.Builder(ctx, token).buildAsync()
                future.addListener({
                    try {
                        val mc = future.get()
                        controller = mc
                        mc.addListener(object : Player.Listener {
                            override fun onIsPlayingChanged(playing: Boolean) { isPlaying = playing }
                            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                                val idx = mc.currentMediaItemIndex
                                if (activeRadio == null && idx in queue.indices) {
                                    currentTrack = queue[idx]
                                    scope.launch { lyrics = currentTrack?.let { LyricsEngine.findLocalOrCached(ctx, it) } ?: emptyList() }
                                }
                            }
                        })
                    } catch (_: Throwable) {}
                }, MoreExecutors.directExecutor())
                onDispose { controller?.release() }
            }

            fun playMediaQueue(list: List<MediaFile>, startIndex: Int, startPosMs: Long = 0L, isVideo: Boolean) {
                val mc = controller ?: return
                activeRadio = null
                queue = list
                val idx = startIndex.coerceIn(0, (list.size - 1).coerceAtLeast(0))
                currentTrack = list.getOrNull(idx)
                val items = list.map {
                    MediaItem.Builder().setUri(it.contentUri).setMediaMetadata(MediaMetadata.Builder().setTitle(it.title).setArtist(it.artist).setAlbumTitle(it.album).build()).build()
                }
                mc.setMediaItems(items, idx, startPosMs)
                mc.prepare(); mc.play()
                screen = if (isVideo) ArkScreen.VIDEO_PLAYER else ArkScreen.AUDIO_PLAYER
                scope.launch { lyrics = currentTrack?.let { LyricsEngine.findLocalOrCached(ctx, it) } ?: emptyList() }
            }

            fun playRadioStation(st: RadioStation) {
                val mc = controller ?: return
                scope.launch {
                    val url = radioApi.resolveStreamUrl(st.streamUrl)
                    activeRadio = st; currentTrack = null; queue = emptyList()
                    mc.setMediaItem(MediaItem.Builder().setUri(url).setMediaMetadata(MediaMetadata.Builder().setTitle(st.name).setArtist(st.country).build()).build())
                    mc.prepare(); mc.play()
                    toast("Playing Radio: ${st.name}")
                }
            }

            LaunchedEffect(screen, currentPath, folderSearch, alphaFilter, sortOrder, showHidden, reloadNonce, currentCategory) {
                when (screen) {
                    ArkScreen.FOLDER -> folderItems = ArkFileOps.listDirectory(currentPath, showHidden, sortOrder, folderSearch, alphaFilter)
                    ArkScreen.CATEGORY -> folderItems = ArkFileOps.scanCategory(currentCategory)
                    ArkScreen.CLEANER -> cleanerReport = ArkFileOps.scanCleaner()
                    ArkScreen.TRASH -> trashItems = prefs.loadTrash()
                    else -> {}
                }
            }

            LaunchedEffect(isPlaying, eqEnabled, bands16, bassStrength, virtStrength, loudnessMb, dolbyOn, dolbyStrength, hdClarityOn) {
                val sid = AudioSessionBridge.sessionId
                if (isPlaying && sid != 0) SoundEngine.attach(sid, eqEnabled, bands16, bassStrength, virtStrength, loudnessMb, 0, dolbyOn, dolbyStrength, hdClarityOn)
            }

            LaunchedEffect(isPlaying) {
                while (isPlaying) {
                    val mc = controller
                    if (mc != null) {
                        posMs = mc.currentPosition.coerceAtLeast(0L)
                        durMs = mc.duration.coerceAtLeast(0L)
                        val a = abStartMs; val b = abEndMs
                        if (a != null && b != null && b > a && posMs >= b) mc.seekTo(a)
                        if (activeRadio == null && queue.isNotEmpty()) prefs.savePlaybackResume(queue.map { it.filePath }, mc.currentMediaItemIndex, posMs, currentTrack?.isVideo == true)
                    }
                    delay(1000L)
                }
            }

            LaunchedEffect(sleepMinutes) {
                if (sleepMinutes > 0) { delay(sleepMinutes * 60_000L); controller?.pause(); sleepMinutes = 0; toast("Sleep timer paused playback") }
            }

            fun openFileItem(item: FileItem) {
                if (item.isDirectory) {
                    selectedPaths = emptySet(); folderSearch = ""; alphaFilter = "All"
                    currentPath = item.path; screen = ArkScreen.FOLDER; return
                }
                val overrides = prefs.loadTagOverrides()
                when (item.mimeKind) {
                    MimeKind.AUDIO -> {
                        val all = folderItems.filter { it.mimeKind == MimeKind.AUDIO }.map { ArkFileOps.toMediaFile(it, overrides) }
                        val idx = all.indexOfFirst { it.filePath == item.path }.coerceAtLeast(0)
                        playMediaQueue(all.ifEmpty { listOf(ArkFileOps.toMediaFile(item, overrides)) }, idx, 0L, false)
                    }
                    MimeKind.VIDEO -> {
                        val all = folderItems.filter { it.mimeKind == MimeKind.VIDEO }.map { ArkFileOps.toMediaFile(it, overrides) }
                        val idx = all.indexOfFirst { it.filePath == item.path }.coerceAtLeast(0)
                        playMediaQueue(all.ifEmpty { listOf(ArkFileOps.toMediaFile(item, overrides)) }, idx, 0L, true)
                    }
                    MimeKind.TEXT -> { viewingFilePath = item.path; screen = ArkScreen.TEXT_EDITOR }
                    MimeKind.IMAGE -> { viewingFilePath = item.path; screen = ArkScreen.IMAGE_VIEWER }
                    MimeKind.PDF -> { viewingFilePath = item.path; screen = ArkScreen.PDF_VIEWER }
                    MimeKind.ARCHIVE -> propsItem = item
                    MimeKind.APK -> {
                        try {
                            val uri = FileProvider.getUriForFile(ctx, "${packageName}.fileprovider", File(item.path))
                            startActivity(Intent(Intent.ACTION_VIEW).apply { setDataAndType(uri, "application/vnd.android.package-archive"); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) })
                        } catch (_: Throwable) { toast("Enable Install Unknown Apps to install APKs") }
                    }
                    else -> {
                        try {
                            val uri = FileProvider.getUriForFile(ctx, "${packageName}.fileprovider", File(item.path))
                            startActivity(Intent.createChooser(Intent(Intent.ACTION_VIEW).apply { setDataAndType(uri, "*/*"); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }, "Open ${item.name}"))
                        } catch (_: Throwable) { toast("No app found to open ${item.name}") }
                    }
                }
            }

            BackHandler(enabled = screen != ArkScreen.HOME) {
                if (screen == ArkScreen.FOLDER) {
                    val parent = File(currentPath).parentFile
                    if (parent != null && currentPath != "/storage/emulated/0" && currentPath != "/storage") currentPath = parent.absolutePath
                    else screen = ArkScreen.HOME
                } else screen = ArkScreen.HOME
            }

            MaterialTheme {
                ModalNavigationDrawer(
                    drawerState = drawerState,
                    drawerContent = {
                        AppNavigationDrawerContent(volumes, palette, onGoHome = { screen = ArkScreen.HOME }, onOpenVolume = { p -> currentPath = p; screen = ArkScreen.FOLDER }, onGoScreen = { screen = it }, onCloseDrawer = { scope.launch { drawerState.close() } })
                    }
                ) {
                    Scaffold(
                        containerColor = palette.bg,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        topBar = {
                            TopAppBar(
                                colors = TopAppBarDefaults.topAppBarColors(containerColor = palette.surface),
                                navigationIcon = {
                                    if (screen == ArkScreen.HOME) IconButton(onClick = { scope.launch { drawerState.open() } }) { Icon(Icons.Rounded.Menu, contentDescription = "Show Navigation Drawer", tint = palette.primary) }
                                    else IconButton(onClick = { screen = ArkScreen.HOME }) { Icon(Icons.Rounded.ArrowBack, contentDescription = "Back to Home", tint = palette.primary) }
                                },
                                title = {
                                    Text(
                                        when (screen) {
                                            ArkScreen.HOME -> "ArkFile"; ArkScreen.FOLDER -> File(currentPath).name.ifBlank { "Storage" }
                                            ArkScreen.CATEGORY -> currentCategory.name; ArkScreen.CLEANER -> "Storage Cleaner"; ArkScreen.TRASH -> "Recycle Bin"
                                            ArkScreen.AUDIO_PLAYER -> "Audio Player"; ArkScreen.VIDEO_PLAYER -> "Video Player"
                                            ArkScreen.RADIO -> "Online Radio"; ArkScreen.TEXT_EDITOR -> "Text Editor"; ArkScreen.IMAGE_VIEWER -> "Image Viewer"
                                            ArkScreen.PDF_VIEWER -> "PDF Viewer"; ArkScreen.SETTINGS -> "Settings"
                                        },
                                        color = palette.textPrimary, fontWeight = FontWeight.Bold
                                    )
                                },
                                actions = {
                                    if (screen == ArkScreen.HOME) {
                                        IconButton(onClick = { showHomeMore = true }) { Icon(Icons.Rounded.MoreVert, contentDescription = "More Options", tint = palette.primary) }
                                        DropdownMenu(expanded = showHomeMore, onDismissRequest = { showHomeMore = false }) {
                                            DropdownMenuItem(text = { Text("Change Theme") }, onClick = { showHomeMore = false; screen = ArkScreen.SETTINGS })
                                            DropdownMenuItem(text = { Text("Storage Cleaner") }, onClick = { showHomeMore = false; screen = ArkScreen.CLEANER })
                                            DropdownMenuItem(text = { Text("Settings") }, onClick = { showHomeMore = false; screen = ArkScreen.SETTINGS })
                                            DropdownMenuItem(text = { Text("Exit App") }, onClick = { showHomeMore = false; finish() })
                                        }
                                    }
                                }
                            )
                        },
                        bottomBar = {
                            if ((currentTrack != null || activeRadio != null) && screen != ArkScreen.AUDIO_PLAYER && screen != ArkScreen.VIDEO_PLAYER) {
                                Box(Modifier.background(palette.bg).padding(8.dp)) {
                                    MiniPlayerBar(
                                        title = activeRadio?.name ?: currentTrack?.title ?: "Playing",
                                        subtitle = activeRadio?.country ?: currentTrack?.artist ?: "",
                                        isPlaying = isPlaying, palette = palette,
                                        onTogglePlay = { controller?.let { if (it.isPlaying) it.pause() else it.play() } },
                                        onNext = { controller?.seekToNextMediaItem() },
                                        onOpenFull = { screen = if (currentTrack?.isVideo == true) ArkScreen.VIDEO_PLAYER else ArkScreen.AUDIO_PLAYER }
                                    )
                                }
                            }
                        }
                    ) { pad ->
                        Box(Modifier.fillMaxSize().padding(pad).padding(12.dp)) {
                            when (screen) {
                                ArkScreen.HOME -> HomeDashboardScreen(
                                    volumes, safRoots, bookmarks, palette, homeSearch,
                                    onSearchQueryChange = { homeSearch = it },
                                    onRunGlobalSearch = { folderSearch = homeSearch; currentPath = volumes.firstOrNull()?.rootPath ?: "/storage/emulated/0"; screen = ArkScreen.FOLDER },
                                    onOpenVolume = { p -> currentPath = p; folderSearch = ""; alphaFilter = "All"; screen = ArkScreen.FOLDER },
                                    onOpenCategory = { c -> currentCategory = c; screen = ArkScreen.CATEGORY },
                                    onOpenSafRoot = { sr -> folderItems = SafBridge.listSafChildren(ctx, sr.uriString); toast("Loaded ${folderItems.size} SAF items") },
                                    onAddSafRoot = { safLauncher.launch(null) },
                                    onOpenBookmark = { bm -> currentPath = bm.path; screen = ArkScreen.FOLDER },
                                    onOpenCleaner = { screen = ArkScreen.CLEANER },
                                    onOpenTrash = { screen = ArkScreen.TRASH }
                                )

                                ArkScreen.FOLDER, ArkScreen.CATEGORY -> FolderBrowserScreen(
                                    currentPath = if (screen == ArkScreen.CATEGORY) "/${currentCategory.name}" else currentPath,
                                    items = folderItems, selectedPaths = selectedPaths, clipboardCount = clipboardItems.size, clipboardIsMove = clipboardIsMove,
                                    searchQuery = folderSearch, alphaFilter = alphaFilter, sortOrder = sortOrder, isGridView = isGridView, showHidden = showHidden, palette = palette,
                                    onNavigateUp = { val p = File(currentPath).parentFile; if (p != null && currentPath != "/storage/emulated/0") currentPath = p.absolutePath else screen = ArkScreen.HOME },
                                    onJumpToPath = { p -> currentPath = p; screen = ArkScreen.FOLDER },
                                    onSearchChange = { folderSearch = it }, onAlphaChange = { alphaFilter = it },
                                    onSortChange = { s -> sortOrder = s; prefs.setSortOrder(s) },
                                    onToggleGrid = { isGridView = !isGridView; prefs.setGridView(isGridView) },
                                    onToggleHidden = { showHidden = !showHidden; prefs.setShowHidden(showHidden) },
                                    onSelectAll = { selectedPaths = folderItems.map { it.path }.toSet() },
                                    onClearSelection = { selectedPaths = emptySet() },
                                    onToggleSelectItem = { sel -> selectedPaths = if (sel.path in selectedPaths) selectedPaths - sel.path else selectedPaths + sel.path },
                                    onOpenItem = ::openFileItem,
                                    onPlayAllFolder = { shuf ->
                                        val ov = prefs.loadTagOverrides()
                                        val media = folderItems.filter { it.mimeKind == MimeKind.AUDIO || it.mimeKind == MimeKind.VIDEO }.map { ArkFileOps.toMediaFile(it, ov) }
                                        if (media.isNotEmpty()) { val list = if (shuf) media.shuffled() else media; playMediaQueue(list, 0, 0L, list.first().isVideo) }
                                    },
                                    onPasteHere = {
                                        val n = ArkFileOps.copyOrMove(clipboardItems, currentPath, clipboardIsMove)
                                        clipboardItems = emptyList(); reloadNonce++
                                        toast("${if (clipboardIsMove) "Moved" else "Copied"} $n item(s)")
                                    },
                                    onBookmarkFolder = {
                                        val lbl = File(currentPath).name.ifBlank { "Folder" }
                                        bookmarks = bookmarks.filterNot { it.path == currentPath } + BookmarkItem(lbl, currentPath)
                                        prefs.saveBookmarks(bookmarks); toast("Bookmarked $lbl")
                                    },
                                    onNewFolder = { dlgInputA = ""; showNewFolderDlg = true },
                                    onNewFile = { dlgInputA = ""; showNewFileDlg = true },
                                    onCopySelected = { clipboardItems = folderItems.filter { it.path in selectedPaths }; clipboardIsMove = false; selectedPaths = emptySet(); toast("Copied. Open target folder and Paste.") },
                                    onMoveSelected = { clipboardItems = folderItems.filter { it.path in selectedPaths }; clipboardIsMove = true; selectedPaths = emptySet(); toast("Ready to move. Open target folder and Paste.") },
                                    onShareSelected = { shareFiles(folderItems.filter { it.path in selectedPaths }) },
                                    onRenameSelected = { dlgInputA = folderItems.firstOrNull { it.path in selectedPaths }?.name ?: ""; showRenameDlg = true },
                                    onBatchRenameSelected = { dlgInputA = "Item"; showBatchRenameDlg = true },
                                    onDeleteSelected = {
                                        val targets = folderItems.filter { it.path in selectedPaths }
                                        val n = if (useTrash) ArkFileOps.moveToTrash(ctx, targets, prefs) else ArkFileOps.deleteForever(targets)
                                        selectedPaths = emptySet(); reloadNonce++; toast("Removed $n item(s)")
                                    },
                                    onZipSelected = {
                                        val targets = folderItems.filter { it.path in selectedPaths }
                                        val dest = File(currentPath, "Archive_${System.currentTimeMillis() % 10000}.zip").absolutePath
                                        if (ArkFileOps.zipItems(targets, dest)) { selectedPaths = emptySet(); reloadNonce++; toast("Created ZIP archive") }
                                    },
                                    onShareItem = { item -> shareFiles(listOf(item)) },
                                    onPropertiesItem = { propsItem = it },
                                    onOpenCleaner = { screen = ArkScreen.CLEANER }
                                )

                                ArkScreen.CLEANER -> CleanerAndTrashScreen(
                                    false, cleanerReport, trashItems, palette,
                                    onRefreshCleaner = { reloadNonce++ },
                                    onDeleteFiles = { list -> ArkFileOps.deleteForever(list); reloadNonce++; toast("Cleaned ${list.size} item(s)") },
                                    onRestoreTrash = {}, onDeleteTrashForever = {}, onEmptyTrash = {}
                                )

                                ArkScreen.TRASH -> CleanerAndTrashScreen(
                                    true, null, trashItems, palette,
                                    onRefreshCleaner = {}, onDeleteFiles = {},
                                    onRestoreTrash = { tr -> ArkFileOps.restoreFromTrash(tr, prefs); reloadNonce++; toast("Restored ${tr.name}") },
                                    onDeleteTrashForever = { tr -> File(tr.trashPath).deleteRecursively(); prefs.saveTrash(trashItems.filterNot { it.id == tr.id }); reloadNonce++ },
                                    onEmptyTrash = { trashItems.forEach { File(it.trashPath).deleteRecursively() }; prefs.saveTrash(emptyList()); reloadNonce++ }
                                )

                                ArkScreen.AUDIO_PLAYER -> ArkAudioPlayerScreen(
                                    currentTrack, activeRadio, isPlaying, posMs, durMs, shuffleOn, repeatMode, speed, pitch432,
                                    eqEnabled, activePresetId, bands16, bassStrength, virtStrength, loudnessMb, dolbyOn, dolbyStrength,
                                    hdClarityOn, langCode, lyrics, lyricsLoading, abStartMs, abEndMs, sleepMinutes, timedBookmarks, alarm,
                                    currentTrack?.contentUri?.toString() in favMedia, palette,
                                    onTogglePlay = { controller?.let { if (it.isPlaying) it.pause() else it.play() } },
                                    onPrev = { controller?.seekToPreviousMediaItem() },
                                    onNext = { controller?.seekToNextMediaItem() },
                                    onSeek = { controller?.seekTo(it) },
                                    onToggleShuffle = { shuffleOn = !shuffleOn; controller?.shuffleModeEnabled = shuffleOn },
                                    onCycleRepeat = {
                                        repeatMode = when (repeatMode) { Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL; Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE; else -> Player.REPEAT_MODE_OFF }
                                        controller?.repeatMode = repeatMode
                                    },
                                    onSpeedChange = { s -> speed = s; controller?.playbackParameters = PlaybackParameters(s, if (pitch432) 0.9818f else 1f) },
                                    onToggle432 = { p -> pitch432 = p; controller?.playbackParameters = PlaybackParameters(speed, if (p) 0.9818f else 1f) },
                                    onToggleFav = { currentTrack?.contentUri?.toString()?.let { u -> favMedia = if (u in favMedia) favMedia - u else favMedia + u; prefs.saveFavorites(favMedia) } },
                                    onEditTags = { currentTrack?.let { t -> dlgInputA = t.title; dlgInputB = t.artist; dlgInputC = t.album; showTagEditorDlg = true } },
                                    onShareTrack = { currentTrack?.filePath?.takeIf { it.isNotBlank() }?.let(::sharePath) },
                                    onFetchLyrics = { currentTrack?.let { tr -> scope.launch { lyricsLoading = true; lyrics = LyricsEngine.fetchOnline(ctx, tr); lyricsLoading = false } } },
                                    onPickLrcFile = { lrcPicker.launch(arrayOf("*/*")) },
                                    onToggleEq = { eqEnabled = it },
                                    onSelectPreset = { p -> activePresetId = p.id; bands16 = p.bands; bassStrength = p.bass; virtStrength = p.virt },
                                    onBandChange = { idx, v -> bands16 = bands16.toMutableList().also { it[idx] = v } },
                                    onBassChange = { bassStrength = it }, onVirtChange = { virtStrength = it }, onLoudnessChange = { loudnessMb = it },
                                    onToggleDolby = { dolbyOn = it }, onDolbyStrength = { dolbyStrength = it }, onToggleHdClarity = { hdClarityOn = it },
                                    onSetAbA = { abStartMs = posMs }, onSetAbB = { abEndMs = posMs }, onClearAb = { abStartMs = null; abEndMs = null },
                                    onAddBookmark = { currentTrack?.let { tr -> timedBookmarks = timedBookmarks + TimedBookmark("${System.currentTimeMillis()}", tr.contentUri.toString(), tr.title, posMs) } },
                                    onJumpBookmark = { controller?.seekTo(it) }, onSetSleep = { sleepMinutes = it },
                                    onToggleAlarm = { en -> alarm = alarm.copy(enabled = en); prefs.saveAlarm(alarm); if (en) ArkAlarmReceiver.schedule(ctx, alarm.hour, alarm.minute) else ArkAlarmReceiver.cancel(ctx) }
                                )

                                ArkScreen.VIDEO_PLAYER -> ArkVideoPlayerScreen(
                                    controller, currentTrack?.title ?: "Video Player", isPlaying, speed, resizeMode, videoLocked, videoAudioOnly, palette,
                                    onTogglePlay = { controller?.let { if (it.isPlaying) it.pause() else it.play() } },
                                    onSeekDelta = { d -> controller?.let { it.seekTo((it.currentPosition + d).coerceAtLeast(0L)) } },
                                    onSpeedChange = { s -> speed = s; controller?.playbackParameters = PlaybackParameters(s, 1f) },
                                    onCycleResize = { resizeMode = when (resizeMode) { AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM; AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_FILL; else -> AspectRatioFrameLayout.RESIZE_MODE_FIT } },
                                    onToggleLock = { videoLocked = !videoLocked }, onToggleAudioOnly = { videoAudioOnly = !videoAudioOnly }, onPickSubtitle = { lrcPicker.launch(arrayOf("*/*")) }
                                )

                                ArkScreen.RADIO -> OnlineRadioScreen(
                                    radioApi, favRadios, customRadios, lockedCountry, activeRadio, palette,
                                    onLockCountry = { lockedCountry = it }, onPlayRadio = ::playRadioStation,
                                    onToggleFavRadio = { st -> favRadios = if (favRadios.any { it.streamUrl == st.streamUrl }) favRadios.filterNot { it.streamUrl == st.streamUrl } else favRadios + st; prefs.saveFavRadios(favRadios) },
                                    onOpenAddCustomRadio = { dlgInputA = ""; dlgInputB = ""; showCustomRadioDlg = true }
                                )

                                ArkScreen.TEXT_EDITOR -> TextEditorScreen(viewingFilePath, palette, onBack = { screen = ArkScreen.FOLDER }, onShare = { sharePath(viewingFilePath) }, onSaved = ::toast)
                                ArkScreen.IMAGE_VIEWER -> ImageViewerScreen(viewingFilePath, palette, onBack = { screen = ArkScreen.FOLDER }, onShare = { sharePath(viewingFilePath) })
                                ArkScreen.PDF_VIEWER -> PdfViewerScreen(viewingFilePath, palette, onBack = { screen = ArkScreen.FOLDER }, onShare = { sharePath(viewingFilePath) })

                                ArkScreen.SETTINGS -> SettingsScreen(
                                    themeId, showHidden, useTrash, isGridView, langCode, dolbyOn, hdClarityOn, ultraBatteryOn, silenceSkipOn, palette,
                                    onSelectTheme = { themeId = it; prefs.saveTheme(it) }, onToggleHidden = { showHidden = it; prefs.setShowHidden(it) },
                                    onToggleTrash = { useTrash = it; prefs.setUseTrash(it) }, onToggleGrid = { isGridView = it; prefs.setGridView(it) },
                                    onSelectLang = { langCode = it; prefs.setLangCode(it) }, onToggleDolby = { dolbyOn = it },
                                    onToggleHdClarity = { hdClarityOn = it }, onToggleUltraBattery = { ultraBatteryOn = it },
                                    onToggleSilenceSkip = { silenceSkipOn = it }, onRequestAllFilesPermission = ::requestAllFilesAccess, onOpenPrivacy = { showPrivacyDlg = true }
                                )
                            }
                        }
                    }
                }

                propsItem?.let { item ->
                    FilePropertiesDialog(
                        item = item, palette = palette,
                        onShare = if (!item.isDirectory) ({ shareFiles(listOf(item)); propsItem = null }) else null,
                        onExtractZip = if (item.extension == "zip") ({
                            val dest = File(File(item.path).parentFile, File(item.path).nameWithoutExtension).absolutePath
                            if (ArkFileOps.unzipFile(item.path, dest)) { reloadNonce++; toast("Extracted to ${File(dest).name}") } else toast("ZIP extract failed")
                            propsItem = null
                        }) else null,
                        onDismiss = { propsItem = null }
                    )
                }

                if (showNewFolderDlg) AlertDialog(onDismissRequest = { showNewFolderDlg = false }, title = { Text("New Folder") }, text = { OutlinedTextField(value = dlgInputA, onValueChange = { dlgInputA = it }, label = { Text("Folder Name") }, singleLine = true) }, confirmButton = { TextButton(onClick = { if (ArkFileOps.createFolder(currentPath, dlgInputA)) { reloadNonce++; toast("Folder created") }; showNewFolderDlg = false }) { Text("Create") } }, dismissButton = { TextButton(onClick = { showNewFolderDlg = false }) { Text("Cancel") } })
                if (showNewFileDlg) AlertDialog(onDismissRequest = { showNewFileDlg = false }, title = { Text("New Text File") }, text = { OutlinedTextField(value = dlgInputA, onValueChange = { dlgInputA = it }, label = { Text("File Name") }, singleLine = true) }, confirmButton = { TextButton(onClick = { if (ArkFileOps.createFile(currentPath, dlgInputA)) { reloadNonce++; toast("File created") }; showNewFileDlg = false }) { Text("Create") } }, dismissButton = { TextButton(onClick = { showNewFileDlg = false }) { Text("Cancel") } })
                if (showRenameDlg) AlertDialog(onDismissRequest = { showRenameDlg = false }, title = { Text("Rename") }, text = { OutlinedTextField(value = dlgInputA, onValueChange = { dlgInputA = it }, label = { Text("New Name") }, singleLine = true) }, confirmButton = { TextButton(onClick = { val f = folderItems.firstOrNull { it.path in selectedPaths }; if (f != null && ArkFileOps.renameItem(f, dlgInputA)) { selectedPaths = emptySet(); reloadNonce++; toast("Renamed") }; showRenameDlg = false }) { Text("Rename") } }, dismissButton = { TextButton(onClick = { showRenameDlg = false }) { Text("Cancel") } })
                if (showBatchRenameDlg) AlertDialog(onDismissRequest = { showBatchRenameDlg = false }, title = { Text("Batch Rename") }, text = { OutlinedTextField(value = dlgInputA, onValueChange = { dlgInputA = it }, label = { Text("Prefix") }, singleLine = true) }, confirmButton = { TextButton(onClick = { val n = ArkFileOps.batchRename(folderItems.filter { it.path in selectedPaths }, dlgInputA); selectedPaths = emptySet(); reloadNonce++; toast("Renamed $n item(s)"); showBatchRenameDlg = false }) { Text("Apply") } }, dismissButton = { TextButton(onClick = { showBatchRenameDlg = false }) { Text("Cancel") } })
                if (showTagEditorDlg) AlertDialog(onDismissRequest = { showTagEditorDlg = false }, title = { Text("Edit Track Info") }, text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { OutlinedTextField(value = dlgInputA, onValueChange = { dlgInputA = it }, label = { Text("Title") }, singleLine = true); OutlinedTextField(value = dlgInputB, onValueChange = { dlgInputB = it }, label = { Text("Artist") }, singleLine = true); OutlinedTextField(value = dlgInputC, onValueChange = { dlgInputC = it }, label = { Text("Album") }, singleLine = true) } }, confirmButton = { TextButton(onClick = { currentTrack?.let { tr -> prefs.saveTagOverride(tr.contentUri.toString(), TrackTagOverride(dlgInputA, dlgInputB, dlgInputC)); currentTrack = tr.copy(title = dlgInputA, artist = dlgInputB, album = dlgInputC); toast("Updated track info") }; showTagEditorDlg = false }) { Text("Save") } }, dismissButton = { TextButton(onClick = { showTagEditorDlg = false }) { Text("Cancel") } })
                if (showCustomRadioDlg) AlertDialog(onDismissRequest = { showCustomRadioDlg = false }, title = { Text("Add Custom Radio URL") }, text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { OutlinedTextField(value = dlgInputA, onValueChange = { dlgInputA = it }, label = { Text("Station Name") }, singleLine = true); OutlinedTextField(value = dlgInputB, onValueChange = { dlgInputB = it }, label = { Text("Stream URL") }, singleLine = true) } }, confirmButton = { TextButton(onClick = { if (dlgInputA.isNotBlank() && dlgInputB.startsWith("http", true)) { val st = RadioStation("cust_${System.currentTimeMillis()}", dlgInputA.trim(), dlgInputB.trim(), "Custom"); customRadios = customRadios + st; prefs.saveCustomRadios(customRadios); toast("Added ${st.name}") }; showCustomRadioDlg = false }) { Text("Add") } }, dismissButton = { TextButton(onClick = { showCustomRadioDlg = false }) { Text("Cancel") } })
                if (showPrivacyDlg) AlertDialog(onDismissRequest = { showPrivacyDlg = false }, title = { Text("Privacy Policy & Terms") }, text = { Text("ArkFile is 100% ad-free and processes all local files on your device. Online Radio and Lyrics queries connect only when requested.") }, confirmButton = { TextButton(onClick = { showPrivacyDlg = false }) { Text("OK") } })
            }
        }
    }
}
