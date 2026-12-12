package com.lumina.downloader

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.PowerManager
import android.provider.Settings
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.combinedClickable
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import kotlinx.coroutines.launch
import com.lumina.downloader.data.DownloadStatus
import com.lumina.downloader.data.FileCategory
import com.lumina.downloader.data.PageTransitionStyle
import com.lumina.downloader.data.ProxyType
import com.lumina.downloader.ui.DownloadFilter
import com.lumina.downloader.ui.DownloadUiItem
import com.lumina.downloader.ui.DownloadsViewModel
import com.lumina.downloader.ui.components.AboutPage
import com.lumina.downloader.ui.components.AddDownloadDialog
import com.lumina.downloader.ui.components.CategoryIconTile
import com.lumina.downloader.ui.components.ConfettiBurstOverlay
import com.lumina.downloader.ui.components.ConnectionLanesList
import com.lumina.downloader.ui.components.DeleteConfirmDialog
import com.lumina.downloader.ui.components.DownloadSettingsPage
import com.lumina.downloader.ui.components.GitHubProxyPage
import com.lumina.downloader.ui.components.GlassCard
import com.lumina.downloader.ui.components.GlassSwitchRow
import com.lumina.downloader.ui.components.GlobalTapEffectHost
import com.lumina.downloader.ui.components.LabeledSlider
import com.lumina.downloader.ui.components.LiquidGlassBottomBar
import com.lumina.downloader.ui.components.LogsPageContent
import com.lumina.downloader.ui.components.LuminaGlassDialog
import com.lumina.downloader.ui.components.LuminaGlassSheetContainer
import com.lumina.downloader.ui.components.LuminaTab
import com.lumina.downloader.ui.components.DownloadCard
import com.lumina.downloader.ui.components.DownloadDetailSheet
import com.lumina.downloader.ui.components.EmptyState
import com.lumina.downloader.ui.components.PermissionsManagerDialog
import com.lumina.downloader.ui.components.SearchBarField
import com.lumina.downloader.ui.components.extractClipboardDownloadUrls
import com.lumina.downloader.ui.components.luminaPageTransition
import com.lumina.downloader.ui.components.openDownloadedFile
import com.lumina.downloader.ui.components.shareDownloadedFile
import com.lumina.downloader.ui.components.ProxySettingsPage
import com.lumina.downloader.ui.components.SegmentMapBar
import com.lumina.downloader.ui.components.SettingsLinkCard
import com.lumina.downloader.ui.components.SettingsSheetContent
import com.lumina.downloader.ui.components.SpeedSparkline
import com.lumina.downloader.ui.components.StatusBadge
import com.lumina.downloader.ui.components.ThemeSettingsPage
import com.lumina.downloader.ui.components.fetchHitokotoQuote
import com.lumina.downloader.ui.components.triggerLuminaHaptic
import com.lumina.downloader.ui.theme.LocalLuminaBackdrop
import com.lumina.downloader.ui.theme.LocalLuminaPalette
import com.lumina.downloader.ui.theme.LocalLuminaStrings
import com.lumina.downloader.ui.theme.MediaWallpaperBox
import com.lumina.downloader.ui.theme.ObsidianCanvas
import com.lumina.downloader.ui.theme.LuminaDefaultHeroBanner
import com.lumina.downloader.ui.theme.LuminaTheme
import com.lumina.downloader.util.Formatters
import java.io.File

class MainActivity : ComponentActivity() {

    private val viewModel: DownloadsViewModel by viewModels()
    private val sharedUrlState = mutableStateOf<String?>(null)

    private val requestMultiplePermissions = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        requestSpecialPermissionsIfNeeded()
    }

    private val pickWallpaperLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.setWallpaperFromUri(uri)
        }
    }

    private val pickHeroMediaLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.setHeroMediaFromUri(uri)
        }
    }

    private val pickSaveDirLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            runCatching {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            val label = uri.lastPathSegment?.substringAfterLast(':')?.takeIf { it.isNotBlank() } ?: uri.toString()
            viewModel.setCustomSaveDir(uri, label)
        }
    }

    private val pickTapImageLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.setTapEffectImageFromUri(uri)
        }
    }

    private val exportLogsLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) {
            val text = viewModel.logs.value.joinToString("\n") {
                "${it.formattedTime()} ${it.level.tag} [${it.source}] ${it.message}"
            }
            runCatching {
                contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(text.toByteArray(Charsets.UTF_8))
                }
                Toast.makeText(this, com.lumina.downloader.ui.theme.resolveStrings(viewModel.settings.value.language).exportLogsSuccess, Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        enableMaxRefreshRate()
        if (!viewModel.settings.value.hasRequestedInitialPermissions) {
            requestAllPermissions()
        }
        handleIncomingIntent(intent)

        setContent {
            val settings by viewModel.settings.collectAsState()
            LuminaTheme(
                themeMode = settings.themeMode,
                pureBlackDark = settings.pureBlackDark,
                customColorEnabled = settings.customColorEnabled,
                customColorArgb = settings.customColorArgb,
                liquidGlassEnabled = settings.liquidGlassEnabled,
                cardOpacity = settings.cardOpacity,
                subCardOpacity = settings.subCardOpacity,
                subCardBlurDp = settings.subCardBlurDp,
                glassBlurDp = settings.glassBlurDp,
                cardBlurEnabled = settings.cardBlurEnabled,
                cardBlurDp = settings.cardBlurDp,
                accent = settings.accent,
                monetEnabled = settings.monetEnabled,
                language = settings.language
            ) {
                ObsidianCanvas(
                    wallpaperPath = settings.wallpaperPath,
                    wallpaperIsVideo = settings.wallpaperIsVideo,
                    dynamicAuroraEnabled = settings.dynamicAuroraEnabled,
                    auroraSpeed = settings.auroraSpeed,
                    auroraCustomColorEnabled = settings.auroraCustomColorEnabled,
                    auroraColor1Argb = settings.auroraColor1Argb,
                    auroraColor2Argb = settings.auroraColor2Argb,
                    auroraColor3Argb = settings.auroraColor3Argb,
                    wallpaperDim = settings.wallpaperDim,
                    wallpaperBlurEnabled = settings.wallpaperBlurEnabled,
                    wallpaperBlurDp = settings.wallpaperBlurDp
                ) {
                    GlobalTapEffectHost(
                        enabled = settings.tapEffectEnabled,
                        text = settings.tapEffectText,
                        imagePath = settings.tapEffectImagePath
                    ) {
                        LuminaScreen(
                            viewModel = viewModel,
                            incomingSharedUrl = sharedUrlState.value,
                            onConsumeSharedUrl = { sharedUrlState.value = null },
                            onPickWallpaper = { pickWallpaperLauncher.launch(arrayOf("image/*", "video/*")) },
                            onPickHeroMedia = { pickHeroMediaLauncher.launch(arrayOf("image/*", "video/*")) },
                            onPickSaveDir = { pickSaveDirLauncher.launch(null) },
                            onPickTapImage = { pickTapImageLauncher.launch(arrayOf("image/*")) },
                            onExportLogs = {
                                val fmt = java.text.SimpleDateFormat("yyyyMMdd_HHmm", java.util.Locale.US)
                                exportLogsLauncher.launch("lumina_logs_${fmt.format(java.util.Date())}.txt")
                            },
                            onRequestPermissions = { requestAllPermissions(force = true) }
                        )
                    }
                }
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            checkClipboard()
        }
    }

    override fun onResume() {
        super.onResume()
        enableMaxRefreshRate()
        checkClipboard()
        viewModel.syncDeletedLocalFilesToHistory()
    }

    private var lastClipboardCheckMs = 0L

    private fun checkClipboard() {
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - lastClipboardCheckMs < 600L) return
        lastClipboardCheckMs = now
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val clipText = clipboard?.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString()
        viewModel.onClipboardTextObserved(clipText)
        val extracted = extractClipboardDownloadUrls(this)
        if (extracted.isNotEmpty()) {
            viewModel.recordRecentClipboardLinks(extracted)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val text = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim() ?: return
            val urlMatch = Regex("(https?://\\S+|magnet:\\?xt=urn:btih:\\S+)", RegexOption.IGNORE_CASE).find(text)?.value
            if (urlMatch != null) {
                sharedUrlState.value = urlMatch
            }
        } else if (intent?.action == Intent.ACTION_VIEW) {
            val data = intent.dataString?.trim() ?: return
            if (data.startsWith("magnet:", ignoreCase = true) ||
                data.startsWith("http://", ignoreCase = true) ||
                data.startsWith("https://", ignoreCase = true)
            ) {
                sharedUrlState.value = data
            }
        }
    }

    private fun enableMaxRefreshRate() {
        runCatching {
            val currentDisplay = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                display ?: windowManager.defaultDisplay
            } else {
                @Suppress("DEPRECATION")
                windowManager.defaultDisplay
            } ?: return
            val curMode = currentDisplay.mode
            val sameResModes = currentDisplay.supportedModes.filter {
                it.physicalWidth == curMode.physicalWidth && it.physicalHeight == curMode.physicalHeight
            }
            val maxMode = (sameResModes.ifEmpty { currentDisplay.supportedModes.toList() })
                .maxByOrNull { it.refreshRate } ?: return
            val attrs = window.attributes
            if (attrs.preferredDisplayModeId != maxMode.modeId || attrs.preferredRefreshRate != maxMode.refreshRate) {
                attrs.preferredDisplayModeId = maxMode.modeId
                attrs.preferredRefreshRate = maxMode.refreshRate
                window.attributes = attrs
            }
        }
    }

    private fun requestAllPermissions(force: Boolean = false) {
        viewModel.markInitialPermissionsRequested()
        val missing = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            listOf(
                Manifest.permission.POST_NOTIFICATIONS,
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO
            ).forEach { perm ->
                if (ContextCompat.checkSelfPermission(this, perm) != PackageManager.PERMISSION_GRANTED) {
                    missing.add(perm)
                }
            }
        } else {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                missing.add(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
            if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.Q &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
            ) {
                missing.add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            }
        }
        if (missing.isNotEmpty()) {
            requestMultiplePermissions.launch(missing.toTypedArray())
        } else if (force || !hasAllSpecialPermissions()) {
            requestSpecialPermissionsIfNeeded()
        }
    }

    private fun hasAllSpecialPermissions(): Boolean {
        val pm = getSystemService(PowerManager::class.java)
        val batteryOk = pm?.isIgnoringBatteryOptimizations(packageName) ?: true
        val filesOk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else true
        return batteryOk && filesOk
    }

    private fun requestSpecialPermissionsIfNeeded() {
        val pm = getSystemService(PowerManager::class.java)
        if (pm != null && !pm.isIgnoringBatteryOptimizations(packageName)) {
            runCatching {
                startActivity(
                    Intent(
                        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse("package:$packageName")
                    )
                )
            }
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !Environment.isExternalStorageManager()) {
            runCatching {
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun LuminaScreen(
    viewModel: DownloadsViewModel,
    incomingSharedUrl: String?,
    onConsumeSharedUrl: () -> Unit,
    onPickWallpaper: () -> Unit,
    onPickHeroMedia: () -> Unit,
    onPickSaveDir: () -> Unit,
    onPickTapImage: () -> Unit,
    onExportLogs: () -> Unit,
    onRequestPermissions: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val logs by viewModel.logs.collectAsState()
    val clipboardUrl by viewModel.clipboardCandidate.collectAsState()
    val palette = LocalLuminaPalette.current
    val strings = LocalLuminaStrings.current
    val context = LocalContext.current

    var currentTab by remember { mutableStateOf(LuminaTab.DOWNLOADS) }
    var showThemeSettings by remember { mutableStateOf(false) }
    var showDownloadSettings by remember { mutableStateOf(false) }
    var showGithubProxy by remember { mutableStateOf(false) }
    var showProxySettings by remember { mutableStateOf(false) }
    var showAboutPage by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var showQuickProxySheet by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    var selectedItem by remember { mutableStateOf<DownloadUiItem?>(null) }
    var pendingDeleteId by remember { mutableStateOf<String?>(null) }
    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var batchDeleteLocalFiles by remember { mutableStateOf(false) }
    var showClipboardDialog by remember { mutableStateOf(false) }
    var clipboardLinksPopup by remember { mutableStateOf<List<String>>(emptyList()) }
    var fabInitialUrl by remember { mutableStateOf<String?>(null) }
    var showPermissionsSheet by remember { mutableStateOf(false) }
    var showHeroEditDialog by remember { mutableStateOf(false) }
    var showWallpaperEditDialog by remember { mutableStateOf(false) }
    var confettiBurstKey by remember { mutableIntStateOf(0) }
    var knownCompletedIds by remember { mutableStateOf<Set<String>?>(null) }
    var lastBackPressMs by remember { mutableStateOf(0L) }

    androidx.activity.compose.BackHandler {
        triggerLuminaHaptic(context, settings.hapticEnabled)
        when {
            showAddDialog -> {
                showAddDialog = false
                fabInitialUrl = null
                onConsumeSharedUrl()
            }
            showQuickProxySheet -> showQuickProxySheet = false
            showClipboardDialog -> showClipboardDialog = false
            showPermissionsSheet -> showPermissionsSheet = false
            showHeroEditDialog -> showHeroEditDialog = false
            showWallpaperEditDialog -> showWallpaperEditDialog = false
            pendingDeleteId != null -> pendingDeleteId = null
            selectedItem != null -> selectedItem = null
            showSearch -> {
                showSearch = false
                viewModel.setSearchQuery("")
            }
            selectionMode -> {
                selectionMode = false
                selectedIds = emptySet()
                batchDeleteLocalFiles = false
            }
            showThemeSettings -> showThemeSettings = false
            showDownloadSettings -> showDownloadSettings = false
            showGithubProxy -> showGithubProxy = false
            showProxySettings -> showProxySettings = false
            showAboutPage -> showAboutPage = false
            currentTab != LuminaTab.DOWNLOADS -> currentTab = LuminaTab.DOWNLOADS
            else -> {
                val now = System.currentTimeMillis()
                if (now - lastBackPressMs <= 2000L) {
                    (context as? android.app.Activity)?.finish()
                } else {
                    lastBackPressMs = now
                    Toast.makeText(context, strings.pressBackAgainToExit, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val homeItems = remember(state.items, settings.hiddenFromHomeIds) {
        state.items.filter {
            it.entity.id !in settings.hiddenFromHomeIds && it.entity.status != DownloadStatus.CANCELLED
        }
    }
    val completedIdsKey = remember(state.items) {
        state.items.filter { it.entity.status == DownloadStatus.COMPLETED }.map { it.entity.id }
    }

    LaunchedEffect(completedIdsKey) {
        val currentCompleted = completedIdsKey.toSet()
        val prev = knownCompletedIds
        if (prev != null && (currentCompleted - prev).isNotEmpty()) {
            confettiBurstKey++
            triggerLuminaHaptic(context, settings.hapticEnabled, celebrate = true)
        }
        knownCompletedIds = currentCompleted
    }

    if (incomingSharedUrl != null) {
        currentTab = LuminaTab.DOWNLOADS
        showAddDialog = true
    }
    LaunchedEffect(completedIdsKey) {
        viewModel.syncDeletedLocalFilesToHistory()
    }
    val historyItems = remember(state.items) {
        state.items.filter {
            it.entity.status == DownloadStatus.COMPLETED || it.entity.status == DownloadStatus.CANCELLED
        }
    }

    val contentBackdrop = rememberLayerBackdrop()

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(contentBackdrop),
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent
                    ),
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color.White)
                                    .border(1.dp, palette.borderSubtle, RoundedCornerShape(10.dp))
                                    .combinedClickable(
                                        onClick = {},
                                        onLongClick = {
                                            triggerLuminaHaptic(context, settings.hapticEnabled)
                                            showWallpaperEditDialog = true
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                androidx.compose.foundation.Image(
                                    painter = androidx.compose.ui.res.painterResource(id = R.drawable.ic_launcher_foreground),
                                    contentDescription = strings.appTitle,
                                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize().padding(1.dp)
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = strings.appTitle,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.textPrimary
                                )
                                val subtitle = buildString {
                                    if (state.activeCount > 0) {
                                        append("${state.activeCount} ${strings.activeLabel} • ${Formatters.formatSpeed(state.totalSpeedBytesPerSec)}")
                                    } else {
                                        append(strings.subtitleIdle)
                                    }
                                    if (settings.globalSpeedLimitBytesPerSec > 0L) {
                                        append(" • ${strings.capLabel} ${Formatters.formatSpeed(settings.globalSpeedLimitBytesPerSec)}")
                                    }
                                }
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (state.activeCount > 0) palette.accent else palette.textTertiary
                                )
                            }
                        }
                    },
                    actions = {
                        if (currentTab == LuminaTab.DOWNLOADS || currentTab == LuminaTab.HISTORY) {
                            IconButton(onClick = {
                                triggerLuminaHaptic(context, settings.hapticEnabled)
                                showSearch = !showSearch
                            }) {
                                Icon(
                                    Icons.Rounded.Search,
                                    contentDescription = strings.searchDesc,
                                    tint = if (showSearch) palette.accent else palette.textPrimary
                                )
                            }
                        }
                        if (currentTab == LuminaTab.DOWNLOADS) {
                            if (homeItems.isNotEmpty()) {
                                IconButton(onClick = {
                                    selectionMode = !selectionMode
                                    if (!selectionMode) selectedIds = emptySet()
                                }) {
                                    Icon(
                                        Icons.Rounded.Checklist,
                                        contentDescription = strings.batchDeleteTitle,
                                        tint = if (selectionMode) palette.accent else palette.textSecondary
                                    )
                                }
                            }
                            if (state.activeCount > 0) {
                                IconButton(onClick = { viewModel.pauseAll() }) {
                                    Icon(
                                        Icons.Rounded.PauseCircleOutline,
                                        contentDescription = strings.pauseAll,
                                        tint = palette.warning
                                    )
                                }
                            } else if (state.pausedCount > 0) {
                                IconButton(onClick = { viewModel.resumeAllPaused() }) {
                                    Icon(
                                        Icons.Rounded.PlayCircleOutline,
                                        contentDescription = strings.resumeAll,
                                        tint = palette.accent
                                    )
                                }
                            }
                        }
                        if (currentTab == LuminaTab.HISTORY && historyItems.isNotEmpty()) {
                            IconButton(onClick = {
                                triggerLuminaHaptic(context, settings.hapticEnabled)
                                selectionMode = !selectionMode
                                if (!selectionMode) {
                                    selectedIds = emptySet()
                                    batchDeleteLocalFiles = false
                                }
                            }) {
                                Icon(
                                    Icons.Rounded.Checklist,
                                    contentDescription = strings.batchDeleteTitle,
                                    tint = if (selectionMode) palette.accent else palette.textSecondary
                                )
                            }
                        }
                    }
                )
            },
            floatingActionButton = {
                if (currentTab == LuminaTab.DOWNLOADS || currentTab == LuminaTab.HISTORY) {
                    val activeList = if (currentTab == LuminaTab.DOWNLOADS) homeItems else historyItems
                    if (selectionMode) {
                        val allIds = activeList.map { it.entity.id }.toSet()
                        val allSelected = selectedIds.size == allIds.size && allIds.isNotEmpty()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 32.dp, bottom = 86.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FlowRow(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Button(
                                    onClick = {
                                        selectedIds = if (allSelected) emptySet() else allIds
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = palette.surfaceRaised,
                                        contentColor = palette.textPrimary
                                    )
                                ) {
                                    Text(if (allSelected) strings.deselectAllLabel else strings.selectAllLabel)
                                }
                                if (selectedIds.isNotEmpty()) {
                                    Button(
                                        onClick = { selectedIds = allIds - selectedIds },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = palette.surfaceRaised,
                                            contentColor = palette.textPrimary
                                        )
                                    ) {
                                        Text(strings.invertSelectionLabel)
                                    }
                                    Button(
                                        onClick = { batchDeleteLocalFiles = !batchDeleteLocalFiles },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (batchDeleteLocalFiles) palette.warning else palette.surfaceRaised,
                                            contentColor = if (batchDeleteLocalFiles) Color.Black else palette.textPrimary
                                        )
                                    ) {
                                        Text(strings.deleteLocalFilesOption)
                                    }
                                    if (currentTab == LuminaTab.DOWNLOADS) {
                                        Button(
                                            onClick = {
                                                viewModel.batchDelete(selectedIds, deleteFiles = false, keepInHistory = true)
                                                selectedIds = emptySet()
                                                selectionMode = false
                                                batchDeleteLocalFiles = false
                                                Toast.makeText(context, strings.archivedToHistoryToast, Toast.LENGTH_SHORT).show()
                                            },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = palette.accentSolid,
                                                contentColor = palette.onAccentSolid
                                            )
                                        ) {
                                            Text(strings.archiveToHistoryAction)
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    viewModel.batchDelete(
                                        selectedIds,
                                        deleteFiles = batchDeleteLocalFiles,
                                        keepInHistory = false
                                    )
                                    selectedIds = emptySet()
                                    selectionMode = false
                                    batchDeleteLocalFiles = false
                                },
                                enabled = selectedIds.isNotEmpty(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.danger,
                                    contentColor = Color.White
                                )
                            ) {
                                Text("${strings.deleteSelectedLabel} (${selectedIds.size})")
                            }
                        }
                    } else if (currentTab == LuminaTab.DOWNLOADS) {
                        FloatingActionButton(
                            onClick = {
                                fabInitialUrl = extractClipboardDownloadUrls(context).firstOrNull() ?: clipboardUrl
                                showAddDialog = true
                            },
                            containerColor = palette.accentSolid,
                            contentColor = palette.onAccentSolid,
                            modifier = Modifier.padding(bottom = 86.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = strings.newDownload)
                        }
                    }
                }
            }
        ) { padding ->
        AnimatedContent(
            targetState = currentTab,
            transitionSpec = { luminaPageTransition(settings.pageTransitionStyle, settings.pageTransitionSpeed) },
            label = "mainTabTransition",
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) { tabState ->
            Column(modifier = Modifier.fillMaxSize()) {
            when (tabState) {
                LuminaTab.DOWNLOADS -> {
                    if (settings.heroCardEnabled) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(settings.heroWidthFraction)
                                    .height(settings.heroHeightDp.dp)
                                    .clip(RoundedCornerShape(settings.heroCornerRadiusDp.dp))
                                    .border(1.dp, palette.borderSubtle, RoundedCornerShape(settings.heroCornerRadiusDp.dp))
                                    .combinedClickable(
                                        onClick = {},
                                        onLongClick = {
                                            triggerLuminaHaptic(context, settings.hapticEnabled)
                                            showHeroEditDialog = true
                                        }
                                    )
                            ) {
                                if (settings.heroMediaPath != null) {
                                    MediaWallpaperBox(
                                        path = settings.heroMediaPath!!,
                                        isVideo = settings.heroMediaIsVideo,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    LuminaDefaultHeroBanner(modifier = Modifier.fillMaxSize())
                                }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                    ) {
                        SettingsLinkCard(
                            title = strings.clipboardCardTitle,
                            subtitle = if (settings.recentClipboardLinks.isEmpty()) {
                                strings.clipboardCardEmpty
                            } else {
                                "${strings.clipboardCardEmpty} (${settings.recentClipboardLinks.size})"
                            },
                            icon = Icons.Rounded.ContentPaste,
                            onClick = {
                                val currentExtracted = extractClipboardDownloadUrls(context)
                                if (currentExtracted.isNotEmpty()) {
                                    viewModel.recordRecentClipboardLinks(currentExtracted)
                                }
                                clipboardLinksPopup = (currentExtracted + settings.recentClipboardLinks)
                                    .distinct()
                                    .take(settings.clipboardLinkLimit)
                                showClipboardDialog = true
                            }
                        )
                    }

                    SearchBarField(
                        visible = showSearch,
                        query = state.searchQuery,
                        placeholder = strings.searchPlaceholder,
                        onQueryChange = { viewModel.setSearchQuery(it) }
                    )

                    AnimatedVisibility(visible = clipboardUrl != null) {
                        clipboardUrl?.let { url ->
                            GlassCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Rounded.ContentPaste,
                                        contentDescription = null,
                                        tint = palette.accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            strings.linkInClipboard,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = palette.accent,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            url,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    TextButton(onClick = {
                                        fabInitialUrl = url
                                        viewModel.dismissClipboardCandidate()
                                        showAddDialog = true
                                    }) {
                                        Text(strings.grab)
                                    }
                                    IconButton(
                                        onClick = { viewModel.dismissClipboardCandidate() },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }

                    var activeFilterMenu by remember { mutableStateOf<String?>(null) }
                    val statusArrowRot by animateFloatAsState(
                        targetValue = if (activeFilterMenu == "status") 180f else 0f,
                        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium),
                        label = "statusArrow"
                    )
                    val typeArrowRot by animateFloatAsState(
                        targetValue = if (activeFilterMenu == "type") 180f else 0f,
                        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium),
                        label = "typeArrow"
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        GlassCard(
                            modifier = Modifier.weight(1f),
                            onClick = {
                                activeFilterMenu = if (activeFilterMenu == "status") null else "status"
                            }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${strings.filterTabStatus}: ${strings.filterLabel(state.filter)}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (activeFilterMenu == "status") palette.accent else palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = Icons.Rounded.ExpandMore,
                                    contentDescription = null,
                                    tint = palette.accent,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .graphicsLayer { rotationZ = statusArrowRot }
                                )
                            }
                        }

                        GlassCard(
                            modifier = Modifier.weight(1f),
                            onClick = {
                                activeFilterMenu = if (activeFilterMenu == "type") null else "type"
                            }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${strings.filterTabType}: ${strings.categoryLabel(state.category)}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (activeFilterMenu == "type") palette.accent else palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = Icons.Rounded.ExpandMore,
                                    contentDescription = null,
                                    tint = palette.accent,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .graphicsLayer { rotationZ = typeArrowRot }
                                )
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = activeFilterMenu != null,
                        enter = fadeIn(tween(180)) +
                            expandVertically(
                                animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium)
                            ) +
                            scaleIn(
                                initialScale = 0.94f,
                                transformOrigin = TransformOrigin(0.5f, 0f),
                                animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium)
                            ),
                        exit = fadeOut(tween(140)) +
                            shrinkVertically(animationSpec = tween(160)) +
                            scaleOut(
                                targetScale = 0.95f,
                                transformOrigin = TransformOrigin(0.5f, 0f),
                                animationSpec = tween(140)
                            )
                    ) {
                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                if (activeFilterMenu == "status") {
                                    listOf(
                                        DownloadFilter.ALL,
                                        DownloadFilter.ACTIVE,
                                        DownloadFilter.PAUSED,
                                        DownloadFilter.COMPLETED
                                    ).forEach { filter ->
                                        val checked = state.filter == filter
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable {
                                                    viewModel.setFilter(filter)
                                                    activeFilterMenu = null
                                                }
                                                .padding(horizontal = 6.dp, vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Checkbox(
                                                checked = checked,
                                                onCheckedChange = {
                                                    viewModel.setFilter(filter)
                                                    activeFilterMenu = null
                                                }
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = strings.filterLabel(filter),
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = if (checked) palette.accent else palette.textPrimary
                                            )
                                        }
                                    }
                                } else if (activeFilterMenu == "type") {
                                    FileCategory.entries.forEach { cat ->
                                        val checked = state.category == cat
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable {
                                                    viewModel.setCategory(cat)
                                                    activeFilterMenu = null
                                                }
                                                .padding(horizontal = 6.dp, vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Checkbox(
                                                checked = checked,
                                                onCheckedChange = {
                                                    viewModel.setCategory(cat)
                                                    activeFilterMenu = null
                                                }
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = strings.categoryLabel(cat),
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = if (checked) palette.accent else palette.textPrimary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(4.dp))

                    if (homeItems.isEmpty()) {
                        EmptyState(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp)
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 110.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(homeItems, key = { it.entity.id }) { item ->
                                val isSelected = item.entity.id in selectedIds
                                DownloadCard(
                                    item = item,
                                    isSelectionMode = selectionMode,
                                    isSelected = isSelected,
                                    onClick = {
                                        if (selectionMode) {
                                            selectedIds = if (isSelected) selectedIds - item.entity.id else selectedIds + item.entity.id
                                        } else {
                                            selectedItem = item
                                        }
                                    },
                                    onDoubleClick = {
                                        if (!selectionMode && item.entity.status == DownloadStatus.COMPLETED) {
                                            openDownloadedFile(context, item.entity.savePath)
                                        }
                                    },
                                    onPause = { viewModel.pause(item.entity.id) },
                                    onResume = { viewModel.resume(item.entity.id) },
                                    onDelete = { pendingDeleteId = item.entity.id }
                                )
                            }
                        }
                    }
                }

                LuminaTab.HISTORY -> {
                    SearchBarField(
                        visible = showSearch,
                        query = state.searchQuery,
                        placeholder = strings.searchPlaceholder,
                        onQueryChange = { viewModel.setSearchQuery(it) }
                    )

                    var historyFilterExpanded by remember { mutableStateOf(false) }
                    val historyArrowRot by animateFloatAsState(
                        targetValue = if (historyFilterExpanded) 180f else 0f,
                        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium),
                        label = "historyFilterArrow"
                    )
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        onClick = { historyFilterExpanded = !historyFilterExpanded }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${strings.filterTabType}: ${strings.categoryLabel(state.category)}",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (historyFilterExpanded) palette.accent else palette.textPrimary
                            )
                            Icon(
                                imageVector = Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier
                                    .size(18.dp)
                                    .graphicsLayer { rotationZ = historyArrowRot }
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = historyFilterExpanded,
                        enter = fadeIn(tween(180)) +
                            expandVertically(
                                animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium)
                            ) +
                            scaleIn(
                                initialScale = 0.94f,
                                transformOrigin = TransformOrigin(0.5f, 0f),
                                animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium)
                            ),
                        exit = fadeOut(tween(140)) +
                            shrinkVertically(animationSpec = tween(160)) +
                            scaleOut(
                                targetScale = 0.95f,
                                transformOrigin = TransformOrigin(0.5f, 0f),
                                animationSpec = tween(140)
                            )
                    ) {
                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                FileCategory.entries.forEach { cat ->
                                    val checked = state.category == cat
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable {
                                                viewModel.setCategory(cat)
                                                historyFilterExpanded = false
                                            }
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = checked,
                                            onCheckedChange = {
                                                viewModel.setCategory(cat)
                                                historyFilterExpanded = false
                                            }
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = strings.categoryLabel(cat),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (checked) palette.accent else palette.textPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (historyItems.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = null,
                                tint = palette.accent.copy(alpha = 0.7f),
                                modifier = Modifier.size(64.dp)
                            )
                            Spacer(Modifier.height(16.dp))
                            Text(
                                text = strings.historyEmptyTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = palette.textPrimary
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = strings.historyEmptySubtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary
                            )
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 110.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(historyItems, key = { it.entity.id }) { item ->
                                val isSelected = item.entity.id in selectedIds
                                DownloadCard(
                                    item = item,
                                    isSelectionMode = selectionMode,
                                    isSelected = isSelected,
                                    onClick = {
                                        if (selectionMode) {
                                            selectedIds = if (isSelected) selectedIds - item.entity.id else selectedIds + item.entity.id
                                        } else {
                                            selectedItem = item
                                        }
                                    },
                                    onDoubleClick = {
                                        if (!selectionMode && item.entity.status == DownloadStatus.COMPLETED) {
                                            openDownloadedFile(context, item.entity.savePath)
                                        }
                                    },
                                    onPause = { viewModel.pause(item.entity.id) },
                                    onResume = { viewModel.resume(item.entity.id) },
                                    onDelete = { pendingDeleteId = item.entity.id }
                                )
                            }
                        }
                    }
                }

                LuminaTab.LOGS -> {
                    LogsPageContent(
                        logs = logs,
                        onCopyLogs = {
                            val text = logs.joinToString("\n") {
                                "${it.formattedTime()} ${it.level.tag} [${it.source}] ${it.message}"
                            }
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("prism_logs", text))
                            Toast.makeText(context, strings.copiedToast, Toast.LENGTH_SHORT).show()
                        },
                        onExportLogs = onExportLogs,
                        onDeleteSelectedLogs = { ids ->
                            triggerLuminaHaptic(context, settings.hapticEnabled)
                            viewModel.deleteLogsByIds(ids)
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                LuminaTab.SETTINGS -> {
                    val settingsSubPage = when {
                        showThemeSettings -> "theme"
                        showDownloadSettings -> "download"
                        showGithubProxy -> "github"
                        showProxySettings -> "proxy"
                        showAboutPage -> "about"
                        else -> "main"
                    }
                    AnimatedContent(
                        targetState = settingsSubPage,
                        transitionSpec = { luminaPageTransition(settings.pageTransitionStyle, settings.pageTransitionSpeed) },
                        label = "settingsSubTransition"
                    ) { sub ->
                    when (sub) {
                    "theme" -> {
                        ThemeSettingsPage(
                            settings = settings,
                            onBack = {
                                triggerLuminaHaptic(context, settings.hapticEnabled)
                                showThemeSettings = false
                            },
                            onThemeChange = { viewModel.setThemeMode(it) },
                            onLanguageChange = { viewModel.setLanguage(it) },
                            onTransitionStyleChange = { viewModel.setPageTransitionStyle(it) },
                            onTransitionSpeedChange = { viewModel.setPageTransitionSpeed(it) },
                            onPureBlackChange = { viewModel.setPureBlackDark(it) },
                            onCustomColorToggle = { viewModel.setCustomColorEnabled(it) },
                            onCustomColorSelect = { viewModel.setCustomColorArgb(it) },
                            onMonetChange = { viewModel.setMonetEnabled(it) },
                            onAccentChange = { viewModel.setAccent(it) },
                            onLiquidGlassChange = { viewModel.setLiquidGlassEnabled(it) },
                            onDynamicAuroraChange = { viewModel.setDynamicAuroraEnabled(it) },
                            onAuroraSpeedChange = { viewModel.setAuroraSpeed(it) },
                            onAuroraCustomColorToggle = { viewModel.setAuroraCustomColorEnabled(it) },
                            onAuroraColorSelect = { slot, argb -> viewModel.setAuroraColor(slot, argb) },
                            onWallpaperDimChange = { viewModel.setWallpaperDim(it) },
                            onCardOpacityChange = { viewModel.setCardOpacity(it) },
                            onGlassBlurChange = { viewModel.setGlassBlurDp(it) },
                            onWallpaperBlurChange = { viewModel.setWallpaperBlurEnabled(it) },
                            onWallpaperBlurDpChange = { viewModel.setWallpaperBlurDp(it) },
                            onCardBlurChange = { viewModel.setCardBlurEnabled(it) },
                            onCardBlurDpChange = { viewModel.setCardBlurDp(it) },
                            onSubCardOpacityChange = { viewModel.setSubCardOpacity(it) },
                            onSubCardBlurDpChange = { viewModel.setSubCardBlurDp(it) },
                            onHeroCardChange = { viewModel.setHeroCardEnabled(it) },
                            onPickHeroMedia = onPickHeroMedia,
                            onClearHeroMedia = { viewModel.clearHeroMedia() },
                            onHeroCornerRadiusChange = { viewModel.setHeroCornerRadiusDp(it) },
                            onHeroWidthFractionChange = { viewModel.setHeroWidthFraction(it) },
                            onHeroHeightDpChange = { viewModel.setHeroHeightDp(it) },
                            onTapEffectToggle = { viewModel.setTapEffectEnabled(it) },
                            onTapEffectTextChange = { viewModel.setTapEffectText(it) },
                            onPickTapImage = onPickTapImage,
                            onClearTapImage = { viewModel.clearTapEffectImage() },
                            onConfettiToggle = {
                                triggerLuminaHaptic(context, settings.hapticEnabled)
                                viewModel.setConfettiEnabled(it)
                            },
                            onHapticToggle = {
                                viewModel.setHapticEnabled(it)
                                if (it) triggerLuminaHaptic(context, true)
                            },
                            onResetThemeDefaults = { viewModel.resetThemeDefaults() },
                            onPickWallpaper = onPickWallpaper,
                            onClearWallpaper = { viewModel.clearWallpaper() }
                        )
                    }
                    "download" -> {
                        DownloadSettingsPage(
                            settings = settings,
                            saveDirPath = viewModel.defaultSaveDirPath(),
                            onBack = {
                                triggerLuminaHaptic(context, settings.hapticEnabled)
                                showDownloadSettings = false
                            },
                            onDefaultConnectionsChange = { viewModel.setDefaultConnections(it) },
                            onSpeedLimitChange = { viewModel.setGlobalSpeedLimit(it) },
                            onClipboardMonitorChange = { viewModel.setClipboardMonitor(it) },
                            onClipboardLinkLimitChange = { viewModel.setClipboardLinkLimit(it) },
                            onPickSaveDir = onPickSaveDir,
                            onResetSaveDir = { viewModel.resetCustomSaveDir() },
                            onLogRetentionChange = { viewModel.setLogRetentionDays(it) }
                        )
                    }
                    "github" -> {
                        GitHubProxyPage(
                            settings = settings,
                            onBack = {
                                triggerLuminaHaptic(context, settings.hapticEnabled)
                                showGithubProxy = false
                            },
                            onEnabledChange = { viewModel.setGithubProxyEnabled(it) },
                            onMirrorUrlChange = { viewModel.setGithubProxyUrl(it) },
                            onAddCustomMirror = { viewModel.addCustomGithubMirror(it) },
                            onRemoveCustomMirror = { viewModel.removeCustomGithubMirror(it) }
                        )
                    }
                    "proxy" -> {
                        ProxySettingsPage(
                            settings = settings,
                            onBack = {
                                triggerLuminaHaptic(context, settings.hapticEnabled)
                                showProxySettings = false
                            },
                            onProxyChange = { type, host, port -> viewModel.setProxy(type, host, port) },
                            onImportNodes = { raw -> viewModel.importProxyNodes(raw) },
                            onSelectNode = { node -> viewModel.selectProxyNode(node) },
                            onDeleteNode = { id -> viewModel.deleteProxyNode(id) },
                            onTestProxy = { viewModel.testProxyLatency() },
                            onTestAllNodes = { cb -> viewModel.testAllNodesLatency(cb) },
                            onFetchIpCountry = { viewModel.fetchProxyIpCountry() },
                            onMaskAddressChange = { viewModel.setMaskProxyAddress(it) }
                        )
                    }
                    "about" -> {
                        AboutPage(onBack = {
                            triggerLuminaHaptic(context, settings.hapticEnabled)
                            showAboutPage = false
                        })
                    }
                    else -> {
                        var cacheBytes by remember(currentTab) { mutableStateOf(viewModel.calculateCacheSizeBytes()) }
                        SettingsSheetContent(
                            settings = settings,
                            cacheSizeBytes = cacheBytes,
                            onOpenThemeSettings = { showThemeSettings = true },
                            onOpenDownloadSettings = { showDownloadSettings = true },
                            onOpenGithubProxy = { showGithubProxy = true },
                            onOpenProxySettings = { showProxySettings = true },
                            onOpenAbout = { showAboutPage = true },
                            onRequestPermissions = { showPermissionsSheet = true },
                            onClearCache = {
                                viewModel.clearAppCache()
                                cacheBytes = 0L
                                Toast.makeText(context, strings.cacheClearedToast, Toast.LENGTH_SHORT).show()
                            },
                            onClearDownloadData = {
                                viewModel.clearAllDownloadData()
                                Toast.makeText(context, strings.dataClearedToast, Toast.LENGTH_SHORT).show()
                            }
                        )
                    }
                    }
                    }
                }
            }
        }
        }
    }

        LiquidGlassBottomBar(
            currentTab = currentTab,
            activeCount = state.activeCount,
            onSelectTab = {
                triggerLuminaHaptic(context, settings.hapticEnabled)
                currentTab = it
                selectionMode = false
                selectedIds = emptySet()
                batchDeleteLocalFiles = false
                if (it != LuminaTab.SETTINGS) {
                    showThemeSettings = false
                    showDownloadSettings = false
                    showGithubProxy = false
                    showProxySettings = false
                    showAboutPage = false
                }
            },
            contentBackdrop = contentBackdrop,
            modifier = Modifier.align(Alignment.BottomCenter)
        )

        ConfettiBurstOverlay(
            burstKey = confettiBurstKey,
            enabled = settings.confettiEnabled,
            modifier = Modifier.fillMaxSize()
        )
    }

    if (showAddDialog) {
        AddDownloadDialog(
            initialUrl = incomingSharedUrl ?: fabInitialUrl ?: "",
            defaultConnections = settings.defaultConnections,
            settings = settings,
            onSetGithubProxyEnabled = { enabled -> viewModel.setGithubProxyEnabled(enabled) },
            onSelectGithubMirror = { mirror -> viewModel.selectGithubMirror(mirror) },
            onOpenProxyDialog = { showQuickProxySheet = true },
            onDismiss = {
                showAddDialog = false
                fabInitialUrl = null
                onConsumeSharedUrl()
            },
            onConfirmSingle = { url, fileName, connections, referer, cookies, sha ->
                viewModel.addDownload(url, fileName, connections, referer, cookies, sha)
                showAddDialog = false
                fabInitialUrl = null
                onConsumeSharedUrl()
            },
            onConfirmBatch = { rawText, connections ->
                viewModel.addBatchDownloads(rawText, connections)
                showAddDialog = false
                fabInitialUrl = null
                onConsumeSharedUrl()
            }
        )
    }

    if (showQuickProxySheet) {
        ModalBottomSheet(
            onDismissRequest = { showQuickProxySheet = false },
            containerColor = palette.surfaceRaised
        ) {
            androidx.compose.runtime.CompositionLocalProvider(
                com.lumina.downloader.ui.theme.LocalLuminaBackdrop provides null,
                com.lumina.downloader.ui.theme.LocalLuminaPalette provides palette.copy(
                    liquidGlassEnabled = false,
                    cardBlurEnabled = false,
                    cardOpacity = 1f,
                    subCardOpacity = 1f,
                    subCardBlurDp = 0f,
                    glassSurface = palette.surfaceRaised
                )
            ) {
                ProxySettingsPage(
                    settings = settings,
                    onBack = { showQuickProxySheet = false },
                    onProxyChange = { type, host, port -> viewModel.setProxy(type, host, port) },
                    onImportNodes = { raw -> viewModel.importProxyNodes(raw) },
                    onSelectNode = { node -> viewModel.selectProxyNode(node) },
                    onDeleteNode = { id -> viewModel.deleteProxyNode(id) },
                    onTestProxy = { viewModel.testProxyLatency() },
                    onTestAllNodes = { cb -> viewModel.testAllNodesLatency(cb) },
                    onFetchIpCountry = { viewModel.fetchProxyIpCountry() },
                    onMaskAddressChange = { viewModel.setMaskProxyAddress(it) }
                )
            }
        }
    }

    if (showClipboardDialog) {
        ModalBottomSheet(
            onDismissRequest = { showClipboardDialog = false },
            containerColor = Color.Transparent,
            dragHandle = null
        ) {
            LuminaGlassSheetContainer {
                Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = strings.clipboardDialogTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
                if (clipboardLinksPopup.isEmpty()) {
                    Text(
                        text = strings.clipboardCardEmpty,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textTertiary,
                        modifier = Modifier.padding(vertical = 16.dp)
                    )
                } else {
                    Text(
                        text = strings.tapLinkToExpandHint,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textTertiary
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        clipboardLinksPopup.forEach { link ->
                            var expanded by remember(link) { mutableStateOf(false) }
                            val subShape = RoundedCornerShape(14.dp)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(subShape)
                                    .background(palette.glassSurface.copy(alpha = settings.subCardOpacity))
                                    .border(1.dp, palette.borderSubtle, subShape)
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = link,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textPrimary,
                                    maxLines = if (expanded) Int.MAX_VALUE else 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { expanded = !expanded }
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        cm?.setPrimaryClip(ClipData.newPlainText("url", link))
                                        Toast.makeText(context, strings.copiedToast, Toast.LENGTH_SHORT).show()
                                    }) {
                                        Text(strings.copyUrlAction)
                                    }
                                    Button(
                                        onClick = {
                                            fabInitialUrl = link
                                            showClipboardDialog = false
                                            showAddDialog = true
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = palette.accentSolid,
                                            contentColor = palette.onAccentSolid
                                        )
                                    ) {
                                        Text(strings.downloadAction)
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(18.dp))
                    }
                }
            }
            }
        }
    }

    if (showPermissionsSheet) {
        PermissionsManagerDialog(
            onDismiss = { showPermissionsSheet = false },
            onRequestRuntimePermissions = onRequestPermissions
        )
    }

    if (showHeroEditDialog) {
        LuminaGlassDialog(
            onDismissRequest = { showHeroEditDialog = false },
            title = { Text(strings.heroSectionLabel, fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GlassSwitchRow(
                        title = strings.heroEnableLabel,
                        subtitle = strings.heroEnableDesc,
                        checked = settings.heroCardEnabled,
                        onCheckedChange = {
                            triggerLuminaHaptic(context, settings.hapticEnabled)
                            viewModel.setHeroCardEnabled(it)
                        }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onPickHeroMedia() },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(strings.heroPickLabel)
                        }
                        if (settings.heroMediaPath != null) {
                            OutlinedButton(
                                onClick = {
                                    triggerLuminaHaptic(context, settings.hapticEnabled)
                                    viewModel.clearHeroMedia()
                                }
                            ) {
                                Text(strings.heroClearLabel)
                            }
                        }
                    }
                    LabeledSlider(
                        label = strings.heroCornerLabel,
                        valueText = "${settings.heroCornerRadiusDp.toInt()} dp",
                        value = settings.heroCornerRadiusDp,
                        range = 4f..40f,
                        onValueChange = { viewModel.setHeroCornerRadiusDp(it) }
                    )
                    LabeledSlider(
                        label = strings.heroWidthLabel,
                        valueText = "${(settings.heroWidthFraction * 100).toInt()}%",
                        value = settings.heroWidthFraction,
                        range = 0.55f..1.0f,
                        onValueChange = { viewModel.setHeroWidthFraction(it) }
                    )
                    LabeledSlider(
                        label = strings.heroHeightLabel,
                        valueText = "${settings.heroHeightDp.toInt()} dp",
                        value = settings.heroHeightDp,
                        range = 80f..320f,
                        onValueChange = { viewModel.setHeroHeightDp(it) }
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showHeroEditDialog = false }) {
                    Text(strings.cancel)
                }
            }
        )
    }

    if (showWallpaperEditDialog) {
        LuminaGlassDialog(
            onDismissRequest = { showWallpaperEditDialog = false },
            title = { Text(strings.wallpaperLabel, fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onPickWallpaper() },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(strings.wallpaperLabel)
                        }
                        if (settings.wallpaperPath != null) {
                            OutlinedButton(
                                onClick = {
                                    triggerLuminaHaptic(context, settings.hapticEnabled)
                                    viewModel.clearWallpaper()
                                }
                            ) {
                                Text(strings.clearWallpaperAction)
                            }
                        }
                    }
                    LabeledSlider(
                        label = strings.wallpaperDimLabel,
                        valueText = "${(settings.wallpaperDim * 100).toInt()}%",
                        value = settings.wallpaperDim,
                        range = 0f..0.85f,
                        onValueChange = { viewModel.setWallpaperDim(it) }
                    )
                    GlassSwitchRow(
                        title = strings.wallpaperBlurLabel,
                        subtitle = strings.wallpaperBlurDesc,
                        checked = settings.wallpaperBlurEnabled,
                        onCheckedChange = {
                            triggerLuminaHaptic(context, settings.hapticEnabled)
                            viewModel.setWallpaperBlurEnabled(it)
                        }
                    )
                    if (settings.wallpaperBlurEnabled) {
                        LabeledSlider(
                            label = strings.wallpaperBlurRadiusLabel,
                            valueText = "${settings.wallpaperBlurDp.toInt()} dp",
                            value = settings.wallpaperBlurDp,
                            range = 0f..36f,
                            onValueChange = { viewModel.setWallpaperBlurDp(it) }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showWallpaperEditDialog = false }) {
                    Text(strings.cancel)
                }
            }
        )
    }

    pendingDeleteId?.let { idToDelete ->
        DeleteConfirmDialog(
            onDismiss = { pendingDeleteId = null },
            onConfirm = { deleteFile ->
                viewModel.delete(idToDelete, deleteFile = deleteFile)
                if (selectedItem?.entity?.id == idToDelete) {
                    selectedItem = null
                }
                pendingDeleteId = null
            }
        )
    }

    selectedItem?.let { current ->
        val latest = state.items.find { it.entity.id == current.entity.id } ?: current
        val modeLabel = remember(latest.entity.id, settings.downloadProxyModesJson) {
            runCatching {
                org.json.JSONObject(settings.downloadProxyModesJson).optString(latest.entity.id, "")
            }.getOrDefault("")
        }
        ModalBottomSheet(
            onDismissRequest = { selectedItem = null },
            containerColor = Color.Transparent,
            dragHandle = null
        ) {
            LuminaGlassSheetContainer {
                DownloadDetailSheet(
                item = latest,
                connectionModeLabel = modeLabel.ifBlank { if (strings.isZh) "直连" else "Direct" },
                showArchiveButton = currentTab != LuminaTab.HISTORY,
                onPause = { viewModel.pause(latest.entity.id) },
                onResume = { viewModel.resume(latest.entity.id) },
                onRefreshUrl = { newUrl -> viewModel.refreshUrl(latest.entity.id, newUrl) },
                onVerifySha256 = { viewModel.verifySha256(latest.entity.id) },
                onOpenFile = { openDownloadedFile(context, latest.entity.savePath) },
                onShareFile = { shareDownloadedFile(context, latest.entity.savePath) },
                onCopyUrl = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    cm?.setPrimaryClip(ClipData.newPlainText("url", latest.entity.url))
                    Toast.makeText(context, strings.copiedToast, Toast.LENGTH_SHORT).show()
                },
                onCopySavePath = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    cm?.setPrimaryClip(ClipData.newPlainText("save_path", latest.entity.savePath))
                    Toast.makeText(context, strings.copiedToast, Toast.LENGTH_SHORT).show()
                },
                onArchive = {
                    viewModel.archiveToHistory(latest.entity.id)
                    selectedItem = null
                    Toast.makeText(context, strings.archivedToHistoryToast, Toast.LENGTH_SHORT).show()
                }
            )
            }
        }
    }
}

