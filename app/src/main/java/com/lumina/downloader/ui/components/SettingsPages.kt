package com.lumina.downloader.ui.components

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.lumina.downloader.BuildConfig
import com.lumina.downloader.data.AppLanguage
import com.lumina.downloader.data.FileCategory
import com.lumina.downloader.data.PageTransitionStyle
import com.lumina.downloader.data.LuminaAccent
import com.lumina.downloader.data.LuminaSettings
import com.lumina.downloader.data.ProxyType
import com.lumina.downloader.data.SegmentState
import com.lumina.downloader.data.ThemeMode
import com.lumina.downloader.proxy.ProxyNode
import com.lumina.downloader.proxy.SingBoxProxyManager
import com.lumina.downloader.ui.theme.LocalLuminaBackdrop
import com.lumina.downloader.ui.theme.LocalLuminaPalette
import com.lumina.downloader.ui.theme.LocalLuminaStrings
import com.lumina.downloader.ui.theme.LuminaSpectrum
import com.lumina.downloader.ui.theme.categoryTint
import com.lumina.downloader.util.Formatters
import com.lumina.downloader.util.LogLevel
import com.lumina.downloader.util.LuminaLogEntry
import kotlinx.coroutines.launch
import kotlin.math.roundToInt


@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsSheetContent(
    settings: LuminaSettings,
    cacheSizeBytes: Long,
    onOpenThemeSettings: () -> Unit,
    onOpenDownloadSettings: () -> Unit,
    onOpenGithubProxy: () -> Unit,
    onOpenProxySettings: () -> Unit,
    onOpenAbout: () -> Unit,
    onRequestPermissions: () -> Unit,
    onClearCache: () -> Unit,
    onClearDownloadData: () -> Unit
) {
    val palette = LocalLuminaPalette.current
    val strings = LocalLuminaStrings.current
    var showClearCacheDialog by remember { mutableStateOf(false) }
    var showClearDataDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(strings.settingsTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

        // 1. Appearance & Language
        Text(strings.appearanceLabel, style = MaterialTheme.typography.labelLarge, color = palette.accent)
        SettingsLinkCard(
            title = strings.themeSettingsTitle,
            subtitle = strings.themeSettingsDesc,
            icon = Icons.Rounded.ColorLens,
            onClick = onOpenThemeSettings
        )

        // 2. Download & Storage
        Text(strings.downloadSettingsTitle, style = MaterialTheme.typography.labelLarge, color = palette.accent)
        SettingsLinkCard(
            title = strings.downloadSettingsTitle,
            subtitle = strings.downloadSettingsDesc,
            icon = Icons.Rounded.Download,
            onClick = onOpenDownloadSettings
        )

        // 3. Network & Proxy
        Text(strings.proxySectionLabel, style = MaterialTheme.typography.labelLarge, color = palette.accent)
        val ghAllowed = settings.proxyType == ProxyType.NONE
        SettingsLinkCard(
            title = strings.githubProxyTitle,
            subtitle = if (!ghAllowed) {
                strings.githubProxyDisabledHint
            } else if (settings.githubProxyEnabled) {
                settings.githubProxyUrl
            } else {
                strings.githubProxyDesc
            },
            icon = Icons.AutoMirrored.Rounded.OpenInNew,
            enabled = ghAllowed,
            onClick = onOpenGithubProxy
        )

        val proxySummary = when (settings.proxyType) {
            ProxyType.NONE -> "${strings.proxyCurrentModePrefix}${strings.proxyNoneLabel}\n${strings.proxySettingsDesc}"
            ProxyType.HTTP -> "${strings.proxyCurrentModePrefix}HTTP (${settings.proxyHost.ifBlank { "127.0.0.1" }}:${settings.proxyPort})"
            ProxyType.SOCKS -> "${strings.proxyCurrentModePrefix}SOCKS5 (${settings.proxyHost.ifBlank { "127.0.0.1" }}:${settings.proxyPort})"
            ProxyType.NODE -> {
                val active = ProxyNode.listFromJson(settings.proxyNodesJson).find { it.id == settings.activeNodeId }
                "${strings.proxyCurrentModePrefix}${strings.proxyModeNode}\n${strings.proxyCurrentNodePrefix}${active?.name ?: "-"}"
            }
        }
        SettingsLinkCard(
            title = strings.proxySettingsTitle,
            subtitle = proxySummary,
            icon = Icons.Rounded.Code,
            onClick = onOpenProxySettings
        )

        // 4. Cache & Data
        Text(strings.clearCacheTitle, style = MaterialTheme.typography.labelLarge, color = palette.accent)
        SettingsLinkCard(
            title = strings.clearCacheTitle,
            subtitle = "${Formatters.formatBytes(cacheSizeBytes)} • ${strings.clearCacheDesc}",
            icon = Icons.Rounded.DeleteSweep,
            onClick = { showClearCacheDialog = true }
        )
        SettingsLinkCard(
            title = strings.clearDataTitle,
            subtitle = strings.clearDataDesc,
            icon = Icons.Rounded.DeleteSweep,
            onClick = { showClearDataDialog = true }
        )

        // 5. System & About
        Text(strings.aboutLabel, style = MaterialTheme.typography.labelLarge, color = palette.accent)
        SettingsLinkCard(
            title = strings.permissionsRequestLabel,
            subtitle = strings.permissionsRequestDesc,
            icon = Icons.Rounded.Android,
            onClick = onRequestPermissions
        )
        SettingsLinkCard(
            title = strings.aboutLabel,
            subtitle = "${strings.versionLabel} v${BuildConfig.VERSION_NAME} • ${strings.aboutCardDesc}",
            icon = Icons.Rounded.Description,
            onClick = onOpenAbout
        )

        if (showClearCacheDialog) {
            LuminaGlassDialog(
                onDismissRequest = { showClearCacheDialog = false },
                title = { Text(strings.clearCacheTitle, fontWeight = FontWeight.Bold) },
                text = { Text(strings.clearCacheWarn) },
                confirmButton = {
                    Button(
                        onClick = {
                            onClearCache()
                            showClearCacheDialog = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.warning, contentColor = Color.Black)
                    ) { Text(strings.clearCacheTitle) }
                },
                dismissButton = {
                    TextButton(onClick = { showClearCacheDialog = false }) { Text(strings.cancel) }
                }
            )
        }

        if (showClearDataDialog) {
            LuminaGlassDialog(
                onDismissRequest = { showClearDataDialog = false },
                title = { Text(strings.clearDataTitle, fontWeight = FontWeight.Bold) },
                text = { Text(strings.clearDataWarn) },
                confirmButton = {
                    Button(
                        onClick = {
                            onClearDownloadData()
                            showClearDataDialog = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.danger, contentColor = Color.White)
                    ) { Text(strings.clearDataTitle) }
                },
                dismissButton = {
                    TextButton(onClick = { showClearDataDialog = false }) { Text(strings.cancel) }
                }
            )
        }

        Spacer(Modifier.height(100.dp))
    }
}

@Composable
fun DownloadSettingsPage(
    settings: LuminaSettings,
    saveDirPath: String,
    onBack: () -> Unit,
    onDefaultConnectionsChange: (Int) -> Unit,
    onSpeedLimitChange: (Long) -> Unit,
    onClipboardMonitorChange: (Boolean) -> Unit,
    onClipboardLinkLimitChange: (Int) -> Unit,
    onPickSaveDir: () -> Unit,
    onResetSaveDir: () -> Unit,
    onLogRetentionChange: (Int) -> Unit
) {
    val palette = LocalLuminaPalette.current
    val strings = LocalLuminaStrings.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(vertical = 4.dp)
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = null,
                    tint = palette.textPrimary
                )
            }
            Text(
                text = strings.downloadSettingsTitle,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary
            )
        }

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                ConnectionTierSelector(
                    selectedThreads = settings.defaultConnections,
                    onSelect = onDefaultConnectionsChange
                )

                val speedLimitMb = (settings.globalSpeedLimitBytesPerSec / (1024f * 1024f)).coerceIn(0f, 100f)
                LabeledSlider(
                    label = strings.globalSpeedLimitLabel,
                    valueText = if (settings.globalSpeedLimitBytesPerSec == 0L) {
                        strings.unlimited
                    } else {
                        Formatters.formatSpeed(settings.globalSpeedLimitBytesPerSec)
                    },
                    value = speedLimitMb,
                    range = 0f..100f,
                    onValueChange = { v ->
                        val mb = v.roundToInt()
                        onSpeedLimitChange(if (mb <= 0) 0L else mb * 1024L * 1024L)
                    }
                )
            }
        }

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                GlassSwitchRow(
                    title = strings.clipboardMonitorLabel,
                    subtitle = strings.clipboardMonitorDesc,
                    checked = settings.clipboardMonitorEnabled,
                    onCheckedChange = onClipboardMonitorChange
                )

                LabeledSlider(
                    label = strings.clipboardLinkLimitLabel,
                    valueText = "${settings.clipboardLinkLimit} ${strings.linksUnit}",
                    value = settings.clipboardLinkLimit.toFloat(),
                    range = 1f..20f,
                    onValueChange = { onClipboardLinkLimitChange(it.roundToInt().coerceIn(1, 20)) }
                )

                SettingsLinkCard(
                    title = strings.downloadFolderLabel,
                    subtitle = settings.customSaveDirLabel ?: "$saveDirPath\n${strings.pickSaveDirHint}",
                    icon = Icons.Rounded.FolderZip,
                    onClick = onPickSaveDir
                )
                if (settings.customSaveDirUri != null) {
                    TextButton(
                        onClick = onResetSaveDir,
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text(strings.resetSaveDirAction, color = palette.accent)
                    }
                }

                LabeledSlider(
                    label = strings.logRetentionLabel,
                    valueText = "${settings.logRetentionDays} ${strings.daysUnit}",
                    value = settings.logRetentionDays.toFloat(),
                    range = 1f..30f,
                    onValueChange = { onLogRetentionChange(it.roundToInt().coerceIn(1, 30)) }
                )
            }
        }

        Spacer(Modifier.height(100.dp))
    }
}



@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AboutPage(
    onBack: () -> Unit
) {
    val palette = LocalLuminaPalette.current
    val strings = LocalLuminaStrings.current
    val context = LocalContext.current
    var showAppInfoDialog by remember { mutableStateOf(false) }
    val appIconBitmap = remember(context) {
        runCatching {
            context.packageManager.getApplicationIcon(context.packageName).toBitmap().asImageBitmap()
        }.getOrNull()
    }
    val protocolTags = remember {
        listOf(
            "HTTP / HTTPS",
            "512 Threads",
            "HLS (.m3u8)",
            "AES-128",
            "BitTorrent",
            "Magnet / PT",
            "sing-box",
            "GitHub Mirror",
            "SHA-256"
        )
    }
    val openSourceStack = remember {
        listOf(
            "Backdrop (AndroidLiquidGlass)" to "Apache-2.0",
            "libtorrent4j" to "MIT License",
            "sing-box" to "GPL-3.0",
            "OkHttp" to "Apache-2.0",
            "AndroidX Compose & Room" to "Apache-2.0",
            "Kotlin & Coroutines" to "Apache-2.0"
        )
    }

    fun openUrl(url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(vertical = 4.dp)
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = null,
                    tint = palette.textPrimary
                )
            }
            Text(
                text = strings.aboutLabel,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary
            )
        }

        // Hero identity card (tap app icon for detailed app info dialog)
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (appIconBitmap != null) {
                    Image(
                        bitmap = appIconBitmap,
                        contentDescription = "Lumina",
                        modifier = Modifier
                            .size(84.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .border(1.dp, palette.borderSubtle, RoundedCornerShape(22.dp))
                            .clickable { showAppInfoDialog = true }
                    )
                }
                Text(
                    text = "Lumina",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = palette.textPrimary
                )
                Text(
                    text = strings.aboutTagline,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AboutBadgeChip(
                        label = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                        tint = palette.accent
                    )
                    AboutBadgeChip(
                        label = "MIT License",
                        tint = palette.success
                    )
                }
                Text(
                    text = strings.aboutTapIconHint,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textTertiary
                )
            }
        }

        // Overview & supported protocols
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = strings.aboutPageDesc,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textPrimary
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(palette.borderSubtle)
                )
                Text(
                    text = strings.aboutProtocolsTitle,
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.accent,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    protocolTags.forEach { tag ->
                        AboutBadgeChip(label = tag, tint = palette.textPrimary)
                    }
                }
                Text(
                    text = strings.aboutProtocolsBody,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
        }

        // Open-source repositories & references
        Text(
            text = strings.aboutReferencesTitle,
            style = MaterialTheme.typography.labelLarge,
            color = palette.accent,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 4.dp)
        )

        SettingsLinkCard(
            title = strings.projectRepoTitle,
            subtitle = strings.projectRepoDesc,
            icon = Icons.Rounded.Code,
            onClick = { openUrl("https://github.com/Nuni-Zixi/Lumina") }
        )

        SettingsLinkCard(
            title = strings.upstreamRepoTitle,
            subtitle = "${strings.upstreamRepoDesc} · ${if (strings.isZh) "分段引擎与光谱分布设计致敬" else "Segmented engine & spectrum UI tribute"}",
            icon = Icons.AutoMirrored.Rounded.OpenInNew,
            onClick = { openUrl("https://github.com/FortoGraphy/prism-download-manager") }
        )

        SettingsLinkCard(
            title = "SukiSU-Nova",
            subtitle = "SukiSU-Nova/SukiSU-Nova · ${if (strings.isZh) "主题配色与外观自定义交互借鉴" else "Theme & appearance customization reference"}",
            icon = Icons.Rounded.ColorLens,
            onClick = { openUrl("https://github.com/SukiSU-Nova/SukiSU-Nova") }
        )

        SettingsLinkCard(
            title = "LeiFetch",
            subtitle = "bileizhen/LeiFetch · ${if (strings.isZh) "全局连接预算、限流降级与大块 I/O 思路借鉴" else "Connection budget, host throttling & I/O strategy reference"}",
            icon = Icons.Rounded.Download,
            onClick = { openUrl("https://github.com/bileizhen/LeiFetch") }
        )

        // Third-party libraries & licenses
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = strings.aboutStackTitle,
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.accent,
                    fontWeight = FontWeight.SemiBold
                )
                openSourceStack.forEachIndexed { idx, (name, license) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = name,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textPrimary,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = license,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textTertiary,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    if (idx < openSourceStack.lastIndex) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(palette.borderSubtle.copy(alpha = 0.5f))
                        )
                    }
                }
            }
        }

        // Disclaimer & tribute attribution
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = strings.aboutDisclaimerTitle,
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.accent,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = strings.aboutDisclaimerBody,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(palette.borderSubtle)
                )
                Text(
                    text = strings.aboutTributeCredit,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.accent,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        // Telegram contact card at bottom
        SettingsLinkCard(
            title = strings.aboutTelegramTitle,
            subtitle = strings.aboutTelegramDesc,
            icon = Icons.AutoMirrored.Rounded.OpenInNew,
            onClick = { openUrl("https://t.me/nvda_dev") }
        )

        Spacer(Modifier.height(100.dp))
    }

    if (showAppInfoDialog) {
        val abi = remember { Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a" }
        val rows = remember(strings.isZh) {
            if (strings.isZh) {
                listOf(
                    "应用名称" to "Lumina",
                    "包名" to context.packageName,
                    "版本号" to "v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                    "目标架构" to abi,
                    "系统要求" to "Android 8.0+ (API 26+)",
                    "内置引擎" to "HTTP/1.1 · HLS · libtorrent4j · sing-box",
                    "开源协议" to "MIT License"
                )
            } else {
                listOf(
                    "App Name" to "Lumina",
                    "Package" to context.packageName,
                    "Version" to "v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                    "Architecture" to abi,
                    "Requirement" to "Android 8.0+ (API 26+)",
                    "Engines" to "HTTP/1.1 · HLS · libtorrent4j · sing-box",
                    "License" to "MIT License"
                )
            }
        }
        LuminaGlassDialog(
            onDismissRequest = { showAppInfoDialog = false },
            title = { Text(strings.aboutAppInfoTitle, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    rows.forEachIndexed { idx, (k, v) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = k,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textTertiary
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = v,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.Medium,
                                fontFamily = if (k == "包名" || k == "Package" || k == "版本号" || k == "Version") FontFamily.Monospace else FontFamily.Default
                            )
                        }
                        if (idx < rows.lastIndex) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(palette.borderSubtle.copy(alpha = 0.5f))
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAppInfoDialog = false }) {
                    Text(if (strings.isZh) "确定" else "OK")
                }
            }
        )
    }
}

@Composable
private fun AboutBadgeChip(
    label: String,
    tint: Color
) {
    val palette = LocalLuminaPalette.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(tint.copy(alpha = 0.12f))
            .border(1.dp, palette.borderSubtle, RoundedCornerShape(999.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}


