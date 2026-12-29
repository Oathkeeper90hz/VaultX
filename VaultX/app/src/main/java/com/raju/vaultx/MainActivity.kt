package com.raju.vaultx

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.raju.vaultx.data.fs.FileItem
import com.raju.vaultx.data.fs.formatCompactDate
import com.raju.vaultx.data.fs.formatSize
import com.raju.vaultx.data.fs.guessMimeType
import com.raju.vaultx.data.prefs.AppThemeMode
import com.raju.vaultx.data.prefs.UserPreferences
import com.raju.vaultx.service.media.AudioPlayerController
import com.raju.vaultx.service.transfer.TransferForegroundService
import com.raju.vaultx.service.transfer.TransferStateHolder
import com.raju.vaultx.ui.browser.BrowserViewModel
import com.raju.vaultx.ui.browser.DirectoryBrowserScreen
import com.raju.vaultx.ui.dialogs.GlobalIconPackDialog
import com.raju.vaultx.ui.dialogs.SettingsDialog
import com.raju.vaultx.ui.dialogs.TransferProgressDialog
import com.raju.vaultx.ui.drawer.AppNavigationDrawerContent
import com.raju.vaultx.ui.home.AppsManagerScreen
import com.raju.vaultx.ui.home.HomeDashboardScreen
import com.raju.vaultx.ui.home.HomeViewModel
import com.raju.vaultx.ui.player.FullAudioPlayerScreen
import com.raju.vaultx.ui.player.ImageViewerScreen
import com.raju.vaultx.ui.player.PersistentAudioMiniPlayer
import com.raju.vaultx.ui.player.TextEditorScreen
import com.raju.vaultx.ui.player.VideoPlayerScreen
import com.raju.vaultx.ui.theme.VaultXTheme
import com.raju.vaultx.ui.vault.PrivateVaultScreen
import com.raju.vaultx.ui.vault.VaultViewModel
import kotlinx.coroutines.launch
import java.io.File

private object Routes {
    const val HOME = "home"
    const val BROWSER = "browser"
    const val VAULT = "vault"
    const val APPS = "apps"
    const val VIDEO_PLAYER = "video_player"
    const val AUDIO_PLAYER = "audio_player"
    const val IMAGE_VIEWER = "image_viewer"
    const val TEXT_EDITOR = "text_editor"
}

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        adaptToHighestRefreshRate()
        setContent {
            VaultXRoot()
        }
    }

    /**
     * Adapts window to the device's highest smooth display refresh rate (>= 60Hz: 60/90/120Hz).
     */
    private fun adaptToHighestRefreshRate() {
        runCatching {
            val currentDisplay = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) display else {
                @Suppress("DEPRECATION")
                windowManager.defaultDisplay
            }
            val bestMode = currentDisplay?.supportedModes?.maxByOrNull { it.refreshRate }
            if (bestMode != null && bestMode.refreshRate >= 60f) {
                val attrs = window.attributes
                attrs.preferredDisplayModeId = bestMode.modeId
                attrs.preferredRefreshRate = bestMode.refreshRate
                window.attributes = attrs
            }
        }
    }
}

private fun hasAllFilesPermission(context: android.content.Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        Environment.isExternalStorageManager()
    } else {
        context.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
    }
}

@Composable
private fun VaultXRoot() {
    val context = LocalContext.current
    val app = context.applicationContext as VaultXApp
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    val prefs by app.prefs.prefsFlow.collectAsState(initial = UserPreferences())
    val pinnedList by app.db.pinnedDao().observeAll().collectAsState(initial = emptyList())
    val customIconList by app.db.customIconDao().observeAll().collectAsState(initial = emptyList())
    val historyList by app.db.historyDao().observeRecent().collectAsState(initial = emptyList())
    val transferState by TransferStateHolder.state.collectAsState()
    val audioState by AudioPlayerController.state.collectAsState()

    val pinnedPaths = remember(pinnedList) { pinnedList.map { it.path }.toSet() }
    val customIconsMap = remember(customIconList) { customIconList.associateBy { it.path } }

    val homeVm: HomeViewModel = viewModel()
    val browserVm: BrowserViewModel = viewModel()
    val vaultVm: VaultViewModel = viewModel()

    val homeState by homeVm.state.collectAsState()
    val browserState by browserVm.state.collectAsState()
    val vaultState by vaultVm.state.collectAsState()

    var storageGranted by remember { mutableStateOf(hasAllFilesPermission(context)) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var showIconPackDialog by remember { mutableStateOf(false) }

    var videoPlaylist by remember { mutableStateOf<List<FileItem>>(emptyList()) }
    var videoInitialIdx by remember { mutableIntStateOf(0) }
    var imageGallery by remember { mutableStateOf<List<FileItem>>(emptyList()) }
    var imageInitialIdx by remember { mutableIntStateOf(0) }
    var editingTextItem by remember { mutableStateOf<FileItem?>(null) }

    val navController = rememberNavController()
    val navEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navEntry?.destination?.route ?: Routes.HOME
    val drawerState = rememberDrawerState(DrawerValue.Closed)

    val legacyPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        storageGranted = hasAllFilesPermission(context)
        if (storageGranted) homeVm.refreshDashboard()
    }

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    val sdSafLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            scope.launch {
                app.prefs.setSdCardTreeUri(uri.toString())
                Toast.makeText(context, "SD Card SAF permission saved", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun requestAllFilesAccess() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                context.startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                        Uri.parse("package:${context.packageName}")
                    )
                )
            }.onFailure {
                context.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
            }
        } else {
            legacyPermLauncher.launch(
                arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE)
            )
        }
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        val nowGranted = hasAllFilesPermission(context)
        if (nowGranted && !storageGranted) homeVm.refreshDashboard()
        storageGranted = nowGranted
    }

    LaunchedEffect(transferState.finishedVersion) {
        if (transferState.finishedVersion > 0L) {
            browserVm.refresh()
            homeVm.refreshDashboard()
        }
    }

    LaunchedEffect(browserState.message) {
        browserState.message?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            browserVm.clearMessage()
        }
    }
    LaunchedEffect(vaultState.statusMessage) {
        vaultState.statusMessage?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            vaultVm.clearStatus()
        }
    }

    fun openFileItem(item: FileItem, siblings: List<FileItem>) {
        if (item.vaultId == null) browserVm.recordFileAccess(item)
        when {
            item.isVideo -> {
                val vids = siblings.filter { it.isVideo }.ifEmpty { listOf(item) }
                videoPlaylist = vids
                videoInitialIdx = vids.indexOfFirst { it.path == item.path }.coerceAtLeast(0)
                navController.navigate(Routes.VIDEO_PLAYER)
            }
            item.isAudio -> {
                val tracks = siblings.filter { it.isAudio }.ifEmpty { listOf(item) }
                val idx = tracks.indexOfFirst { it.path == item.path }.coerceAtLeast(0)
                AudioPlayerController.playQueue(context, tracks, idx)
            }
            item.isImage -> {
                val imgs = siblings.filter { it.isImage }.ifEmpty { listOf(item) }
                imageGallery = imgs
                imageInitialIdx = imgs.indexOfFirst { it.path == item.path }.coerceAtLeast(0)
                navController.navigate(Routes.IMAGE_VIEWER)
            }
            item.isTextEditable -> {
                editingTextItem = item
                navController.navigate(Routes.TEXT_EDITOR)
            }
            item.isArchive && item.vaultId == null -> {
                browserVm.extractZipFile(item.path)
            }
            item.vaultId == null -> {
                runCatching {
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(item.path))
                    val intent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(uri, item.mimeType)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(intent, "Open ${item.name}"))
                }.onFailure {
                    Toast.makeText(context, "No installed app can open ${item.name}", Toast.LENGTH_SHORT).show()
                }
            }
            else -> {
                Toast.makeText(context, "Unsupported file format inside Vault", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun openPrivateVault() {
        vaultVm.refreshAuthMeta()
        if (currentRoute != Routes.VAULT) {
            navController.navigate(Routes.VAULT)
        }
    }

    VaultXTheme(themeMode = prefs.themeMode) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.onBackground
        ) {
            if (!storageGranted) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(28.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Filled.Folder, null, tint = Color(0xFFF0B43C), modifier = Modifier.size(72.dp))
                    Spacer(Modifier.height(16.dp))
                    Text("VaultX", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Grant All Files Access to browse Main Storage & SD Card, run the Storage Analyzer, play media, and use your isolated Private Vault.",
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(24.dp))
                    Button(onClick = { requestAllFilesAccess() }) {
                        Text("Grant All Files Access")
                    }
                }
                return@Surface
            }

            val drawerGesturesEnabled = currentRoute == Routes.HOME || currentRoute == Routes.BROWSER

            ModalNavigationDrawer(
                drawerState = drawerState,
                gesturesEnabled = drawerGesturesEnabled,
                drawerContent = {
                    AppNavigationDrawerContent(
                        currentBrowserPath = if (currentRoute == Routes.BROWSER) browserState.activePinCandidatePath else "",
                        volumes = homeState.volumes,
                        pinnedItems = pinnedList,
                        historyItems = historyList,
                        hideVaultShortcut = prefs.vaultStealthHideShortcut,
                        onNavigateHome = {
                            scope.launch { drawerState.close() }
                            navController.popBackStack(Routes.HOME, inclusive = false)
                        },
                        onOpenPath = { path, isDir ->
                            scope.launch { drawerState.close() }
                            if (isDir) {
                                browserVm.openDirectory(path, keepAnalyzerMode = false)
                                if (currentRoute != Routes.BROWSER) navController.navigate(Routes.BROWSER)
                            } else {
                                val f = File(path)
                                if (f.exists()) {
                                    val sz = f.length()
                                    val mod = f.lastModified()
                                    openFileItem(
                                        FileItem(
                                            name = f.name,
                                            path = f.absolutePath,
                                            isDirectory = false,
                                            sizeBytes = sz,
                                            lastModifiedMs = mod,
                                            extension = f.extension,
                                            mimeType = guessMimeType(f.name),
                                            formattedSize = formatSize(sz),
                                            formattedDate = formatCompactDate(mod)
                                        ),
                                        emptyList()
                                    )
                                }
                            }
                        },
                        onTogglePinCurrentFolder = { path, name ->
                            browserVm.togglePinPath(path, name, true) { msg ->
                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                            }
                        },
                        onUnpin = { path ->
                            scope.launch { app.db.pinnedDao().deleteByPath(path) }
                        },
                        onReorderPinned = { fromIdx, toIdx ->
                            if (fromIdx in pinnedList.indices && toIdx in pinnedList.indices) {
                                val mutable = pinnedList.toMutableList()
                                val moved = mutable.removeAt(fromIdx)
                                mutable.add(toIdx, moved)
                                val updated = mutable.mapIndexed { idx, entity -> entity.copy(sortOrder = idx) }
                                scope.launch { app.db.pinnedDao().upsertAll(updated) }
                            }
                        },
                        onClearHistory = { scope.launch { app.db.historyDao().clearAll() } },
                        onOpenVault = {
                            scope.launch { drawerState.close() }
                            openPrivateVault()
                        },
                        onOpenSettings = {
                            scope.launch { drawerState.close() }
                            showSettingsDialog = true
                        }
                    )
                }
            ) {
                Box(Modifier.fillMaxSize()) {
                    Column(Modifier.fillMaxSize()) {
                        Box(Modifier.weight(1f)) {
                            NavHost(navController = navController, startDestination = Routes.HOME) {
                                composable(Routes.HOME) {
                                    HomeDashboardScreen(
                                        homeState = homeState,
                                        themeMode = prefs.themeMode,
                                        hideVaultShortcut = prefs.vaultStealthHideShortcut,
                                        downloadsPath = app.fsRepo.getDownloadsPath(),
                                        onOpenDrawer = { scope.launch { drawerState.open() } },
                                        onCycleTheme = {
                                            val next = when (prefs.themeMode) {
                                                AppThemeMode.DARK -> AppThemeMode.AMOLED
                                                AppThemeMode.AMOLED -> AppThemeMode.LIGHT
                                                AppThemeMode.LIGHT -> AppThemeMode.SYSTEM
                                                AppThemeMode.SYSTEM -> AppThemeMode.DARK
                                            }
                                            scope.launch { app.prefs.setThemeMode(next) }
                                        },
                                        onOpenVault = { openPrivateVault() },
                                        onOpenSettings = { showSettingsDialog = true },
                                        onOpenIconPack = { showIconPackDialog = true },
                                        onRequestStoragePerms = { requestAllFilesAccess() },
                                        onOpenDirectory = { path ->
                                            browserVm.openDirectory(path, keepAnalyzerMode = false)
                                            navController.navigate(Routes.BROWSER)
                                        },
                                        onOpenCategory = { key, title ->
                                            browserVm.openCategory(key, title)
                                            navController.navigate(Routes.BROWSER)
                                        },
                                        onOpenApps = {
                                            homeVm.loadApps()
                                            navController.navigate(Routes.APPS)
                                        }
                                    )
                                }

                                composable(Routes.BROWSER) {
                                    BackHandler {
                                        when {
                                            browserState.selectedPaths.isNotEmpty() -> browserVm.clearSelection()
                                            browserState.searchActive -> browserVm.toggleSearchBar(false)
                                            browserVm.navigateUp() -> Unit
                                            else -> navController.popBackStack()
                                        }
                                    }
                                    DirectoryBrowserScreen(
                                        state = browserState,
                                        volumes = homeState.volumes,
                                        pinnedPaths = pinnedPaths,
                                        customIcons = customIconsMap,
                                        iconPack = prefs.iconPack,
                                        showHidden = prefs.showHiddenFiles,
                                        onOpenDrawer = { scope.launch { drawerState.open() } },
                                        onNavigateHome = { navController.popBackStack(Routes.HOME, inclusive = false) },
                                        onOpenDirectory = { path -> browserVm.openDirectory(path) },
                                        onOpenCategoryFolder = { folder -> browserVm.openCategoryFolder(folder) },
                                        onOpenFile = { item, siblings -> openFileItem(item, siblings) },
                                        onToggleAnalyzer = { browserVm.toggleAnalyzerMode() },
                                        onNavigateUp = { if (!browserVm.navigateUp()) navController.popBackStack() },
                                        onToggleSearch = { browserVm.toggleSearchBar(it) },
                                        onRunSearch = { browserVm.runSearch(it) },
                                        onApplySortView = { cfg, folderOnly, hidden -> browserVm.applySortAndView(cfg, folderOnly, hidden) },
                                        onToggleSelect = { browserVm.toggleSelection(it) },
                                        onSetSelection = { browserVm.setSelection(it) },
                                        onSelectAll = { browserVm.selectAll() },
                                        onInvertSelect = { browserVm.invertSelection() },
                                        onClearSelect = { browserVm.clearSelection() },
                                        onTogglePinPath = { p, n, d ->
                                            browserVm.togglePinPath(p, n, d) { msg -> Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() }
                                        },
                                        onCopyOrCut = { browserVm.copySelectedToClipboard(it) },
                                        onPaste = { browserVm.pasteIntoCurrentDir() },
                                        onDeleteSelected = { browserVm.deleteSelected() },
                                        onMoveToVault = { browserVm.moveSelectedToVault { } },
                                        onCreateFolder = { browserVm.createNewFolder(it) },
                                        onCreateFile = { browserVm.createNewFile(it) },
                                        onRenameSingle = { oldP, newN -> browserVm.renameSingle(oldP, newN) },
                                        onPreviewBatchRename = { items, spec -> browserVm.previewBatchRename(items, spec) },
                                        onApplyBatchRename = { browserVm.applyBatchRename(it) },
                                        onUndoBatchRename = { browserVm.undoLastBatchRename() },
                                        onCompressZip = { browserVm.compressSelected(it) },
                                        onSaveCustomIcon = { p, g, t -> browserVm.saveCustomIcon(p, g, t) },
                                        onResetCustomIcon = { browserVm.resetCustomIcon(it) },
                                        onOpenSettings = { showSettingsDialog = true },
                                        onOpenGlobalIconPack = { showIconPackDialog = true }
                                    )
                                }

                                composable(Routes.VAULT) {
                                    BackHandler {
                                        when {
                                            vaultState.selectedIds.isNotEmpty() -> vaultVm.clearSelection()
                                            vaultState.unlocked && vaultVm.navigateUp() -> Unit
                                            else -> navController.popBackStack() // Stays unlocked for session!
                                        }
                                    }
                                    PrivateVaultScreen(
                                        vm = vaultVm,
                                        state = vaultState,
                                        prefs = prefs,
                                        iconPack = prefs.iconPack,
                                        onSetVaultEncrypt = { scope.launch { app.prefs.setVaultEncryptFiles(it) } },
                                        onSetVaultStealth = { scope.launch { app.prefs.setVaultStealth(it) } },
                                        onSetHidePatternLine = { scope.launch { app.prefs.setVaultHidePatternLine(it) } },
                                        onOpenVaultFile = { item, siblings -> openFileItem(item, siblings) },
                                        onExitVault = { navController.popBackStack() }
                                    )
                                }

                                composable(Routes.APPS) {
                                    AppsManagerScreen(
                                        state = homeState,
                                        onBack = { navController.popBackStack() },
                                        onToggleSystem = { homeVm.loadApps(it) },
                                        onExtractApk = { info ->
                                            homeVm.extractApk(info) { res ->
                                                val msg = res.fold(
                                                    onSuccess = { "Extracted APK to Downloads/Extracted_APKs/${it.name}" },
                                                    onFailure = { "Extract failed: ${it.message}" }
                                                )
                                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                            }
                                        }
                                    )
                                }

                                composable(Routes.VIDEO_PLAYER) {
                                    VideoPlayerScreen(
                                        playlist = videoPlaylist,
                                        initialIndex = videoInitialIdx,
                                        onBack = { navController.popBackStack() }
                                    )
                                }

                                composable(Routes.AUDIO_PLAYER) {
                                    FullAudioPlayerScreen(
                                        state = audioState,
                                        onCollapse = { navController.popBackStack() }
                                    )
                                }

                                composable(Routes.IMAGE_VIEWER) {
                                    ImageViewerScreen(
                                        images = imageGallery,
                                        initialIndex = imageInitialIdx,
                                        onMoveToVault = { img ->
                                            scope.launch {
                                                app.vaultRepo.movePublicItemsToVault(listOf(img.path), "/", prefs.vaultEncryptFiles)
                                                browserVm.refresh()
                                            }
                                        },
                                        onDeleteImage = { img ->
                                            scope.launch {
                                                if (img.vaultId != null) app.vaultRepo.deleteVaultItems(listOf(img.vaultId))
                                                else {
                                                    app.fsRepo.deletePathWithSafFallback(img.path, prefs.sdCardTreeUri)
                                                    browserVm.refresh()
                                                }
                                            }
                                        },
                                        onBack = { navController.popBackStack() }
                                    )
                                }

                                composable(Routes.TEXT_EDITOR) {
                                    editingTextItem?.let { target ->
                                        TextEditorScreen(item = target, onBack = { navController.popBackStack() })
                                    }
                                }
                            }
                        }

                        // Instant Audio Mini-Player positioned cleanly ABOVE the phone navigation bar!
                        if (audioState.isActive && currentRoute != Routes.VIDEO_PLAYER && currentRoute != Routes.AUDIO_PLAYER) {
                            PersistentAudioMiniPlayer(
                                state = audioState,
                                onExpandFullPlayer = { navController.navigate(Routes.AUDIO_PLAYER) }
                            )
                        }
                    }

                    // Right-Edge Swipe-Left Gesture -> Slide into Private Vault
                    if (currentRoute == Routes.HOME || currentRoute == Routes.BROWSER) {
                        var edgeAccum by remember { mutableFloatStateOf(0f) }
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .width(24.dp)
                                .fillMaxHeight(0.42f)
                                .pointerInput(currentRoute) {
                                    detectHorizontalDragGestures(
                                        onDragStart = { edgeAccum = 0f },
                                        onDragEnd = { edgeAccum = 0f },
                                        onDragCancel = { edgeAccum = 0f },
                                        onHorizontalDrag = { _, dragAmount ->
                                            if (dragAmount < 0f) {
                                                edgeAccum += -dragAmount
                                                if (edgeAccum >= 85f) {
                                                    edgeAccum = 0f
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    openPrivateVault()
                                                }
                                            }
                                        }
                                    )
                                },
                            contentAlignment = Alignment.CenterEnd
                        ) {
                            if (!prefs.vaultStealthHideShortcut) {
                                Box(
                                    modifier = Modifier
                                        .padding(end = 2.dp)
                                        .width(4.dp)
                                        .height(44.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(Color(0x882DD4BF))
                                )
                            }
                        }
                    }
                }
            }

            TransferProgressDialog(
                state = transferState,
                onPauseResume = {
                    val action = if (transferState.paused) TransferForegroundService.ACTION_RESUME else TransferForegroundService.ACTION_PAUSE
                    context.startService(Intent(context, TransferForegroundService::class.java).apply { this.action = action })
                },
                onCancel = {
                    context.startService(Intent(context, TransferForegroundService::class.java).apply { action = TransferForegroundService.ACTION_CANCEL })
                },
                onResolveConflict = { action, applyAll -> app.transferEngine.resolveConflict(action, applyAll) }
            )

            if (showSettingsDialog) {
                SettingsDialog(
                    prefs = prefs,
                    onSetTheme = { scope.launch { app.prefs.setThemeMode(it) } },
                    onSetIconPack = { scope.launch { app.prefs.setIconPack(it) } },
                    onSetShowHidden = { scope.launch { app.prefs.setShowHiddenFiles(it); browserVm.refresh() } },
                    onSetVaultEncrypt = { scope.launch { app.prefs.setVaultEncryptFiles(it) } },
                    onSetVaultStealth = { scope.launch { app.prefs.setVaultStealth(it) } },
                    onGrantSdCard = { sdSafLauncher.launch(null) },
                    onDismiss = { showSettingsDialog = false }
                )
            }

            if (showIconPackDialog) {
                GlobalIconPackDialog(
                    current = prefs.iconPack,
                    onSelect = { scope.launch { app.prefs.setIconPack(it) } },
                    onDismiss = { showIconPackDialog = false }
                )
            }
        }
    }
}
