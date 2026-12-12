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
import com.lumina.downloader.engine.DownloadProtocol
import com.lumina.downloader.engine.UrlValidationResult
import com.lumina.downloader.engine.UrlValidator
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


@Composable
fun AddDownloadDialog(
    initialUrl: String = "",
    defaultConnections: Int = 16,
    settings: LuminaSettings = LuminaSettings(),
    onSetGithubProxyEnabled: (Boolean) -> Unit = {},
    onSelectGithubMirror: (String) -> Unit = {},
    onOpenProxyDialog: () -> Unit = {},
    onDismiss: () -> Unit,
    onConfirmSingle: (
        url: String,
        fileName: String?,
        connections: Int,
        referer: String?,
        cookies: String?,
        expectedSha256: String?
    ) -> Unit,
    onConfirmBatch: (rawText: String, connections: Int) -> Unit
) {
    val strings = LocalLuminaStrings.current
    var tabIndex by remember { mutableIntStateOf(0) }
    var url by remember(initialUrl) { mutableStateOf(initialUrl) }
    var batchText by remember { mutableStateOf("") }
    var fileName by remember { mutableStateOf("") }
    var connections by remember { mutableIntStateOf(defaultConnections.coerceIn(1, 512)) }
    var showAdvanced by remember { mutableStateOf(false) }
    var referer by remember { mutableStateOf("") }
    var cookies by remember { mutableStateOf("") }
    var expectedSha256 by remember { mutableStateOf("") }

    val singleValidation = remember(url) { UrlValidator.validate(url) }
    val isValidSingle = singleValidation is UrlValidationResult.Valid
    val batchStats = remember(batchText) {
        val lines = batchText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val validCount = lines.count { UrlValidator.validate(it) is UrlValidationResult.Valid }
        validCount to (lines.size - validCount)
    }
    val isValidBatch = batchStats.first > 0
    val dialogContext = LocalContext.current
    val torrentPickerLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val dest = java.io.File(dialogContext.cacheDir, "picked_${System.currentTimeMillis()}.torrent")
                dialogContext.contentResolver.openInputStream(uri)?.use { input ->
                    dest.outputStream().use { output -> input.copyTo(output) }
                }
                if (dest.exists() && dest.length() > 0L) {
                    url = "file://${dest.absolutePath}"
                }
            }
        }
    }

    LuminaGlassDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.newDownload, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val tabContainerShape = RoundedCornerShape(14.dp)
                val dialogPalette = LocalLuminaPalette.current
                val tabContext = androidx.compose.ui.platform.LocalContext.current
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(tabContainerShape)
                        .background(dialogPalette.surfaceSunken.copy(alpha = 0.50f))
                        .border(1.dp, dialogPalette.borderSubtle, tabContainerShape)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(strings.singleUrlTab, strings.batchRangeTab).forEachIndexed { idx, label ->
                        val selected = tabIndex == idx
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (selected) dialogPalette.accent.copy(alpha = 0.18f) else Color.Transparent
                                )
                                .then(
                                    if (selected) Modifier.border(
                                        1.dp,
                                        dialogPalette.accent.copy(alpha = 0.45f),
                                        RoundedCornerShape(10.dp)
                                    ) else Modifier
                                )
                                .clickable {
                                    triggerLuminaHaptic(tabContext, settings.hapticEnabled)
                                    tabIndex = idx
                                }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (selected) dialogPalette.accent else dialogPalette.textSecondary
                            )
                        }
                    }
                }

                if (tabIndex == 0) {
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        label = { Text(strings.downloadUrlLabel) },
                        placeholder = { Text("https://example.com/file.zip") },
                        singleLine = true,
                        isError = url.isNotBlank() && singleValidation is UrlValidationResult.Invalid,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (url.isNotBlank()) {
                        when (val res = singleValidation) {
                            is UrlValidationResult.Valid -> {
                                val protoLabel = when (res.protocol) {
                                    DownloadProtocol.HTTP_DIRECT -> if (strings.isZh) "HTTP / HTTPS 直链" else "HTTP / HTTPS Direct"
                                    DownloadProtocol.HLS_M3U8 -> if (strings.isZh) "HLS 流媒体 (.m3u8)" else "HLS Stream (.m3u8)"
                                    DownloadProtocol.TORRENT_FILE -> if (strings.isZh) "BitTorrent / PT 种子" else "BitTorrent / PT (.torrent)"
                                    DownloadProtocol.MAGNET -> if (strings.isZh) "Magnet 磁力链接" else "Magnet Link"
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(dialogPalette.success.copy(alpha = 0.12f))
                                        .border(1.dp, dialogPalette.success.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = dialogPalette.success,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = if (strings.isZh) "已识别协议：$protoLabel" else "Detected: $protoLabel",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = dialogPalette.success,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            is UrlValidationResult.Invalid -> {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(dialogPalette.danger.copy(alpha = 0.12f))
                                        .border(1.dp, dialogPalette.danger.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = null,
                                        tint = dialogPalette.danger,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = res.message(strings.isZh),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = dialogPalette.danger,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                    OutlinedTextField(
                        value = fileName,
                        onValueChange = { fileName = it },
                        label = { Text(strings.fileNameOptional) },
                        placeholder = { Text(strings.autoDetectServer) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showAdvanced = !showAdvanced }
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            strings.headersAndChecksum,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Icon(
                            imageVector = if (showAdvanced) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }

                    if (showAdvanced) {
                        OutlinedTextField(
                            value = referer,
                            onValueChange = { referer = it },
                            label = { Text(strings.refererOptional) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = cookies,
                            onValueChange = { cookies = it },
                            label = { Text(strings.cookieOptional) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = expectedSha256,
                            onValueChange = { expectedSha256 = it },
                            label = { Text(strings.expectedSha256Optional) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                } else {
                    OutlinedTextField(
                        value = batchText,
                        onValueChange = { batchText = it },
                        label = { Text(strings.batchUrlsLabel) },
                        placeholder = { Text("https://example.com/part_[01-05].zip") },
                        minLines = 4,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (batchText.isNotBlank()) {
                        val (okCnt, badCnt) = batchStats
                        Text(
                            text = if (strings.isZh) {
                                if (badCnt > 0) "有效链接 $okCnt 条，已自动忽略 $badCnt 条无效或不支持的链接"
                                else "已识别 $okCnt 条可下载链接"
                            } else {
                                if (badCnt > 0) "$okCnt valid links ($badCnt invalid/unsupported skipped)"
                                else "$okCnt downloadable links detected"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (okCnt > 0) dialogPalette.success else dialogPalette.danger
                        )
                    }
                }

                ConnectionTierSelector(
                    selectedThreads = connections,
                    onSelect = { connections = it }
                )

                if (tabIndex == 0) {
                    val isGithub = SingBoxProxyManager.isGithubUrl(url)
                    var showGhMirrorPicker by remember { mutableStateOf(false) }

                    if (isGithub && settings.proxyType == ProxyType.NONE && settings.githubProxyEnabled) {
                        Text(
                            text = strings.githubAutoProxyBadge,
                            style = MaterialTheme.typography.labelSmall,
                            color = LocalLuminaPalette.current.success
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                if (isGithub) {
                                    showGhMirrorPicker = true
                                } else {
                                    onOpenProxyDialog()
                                }
                            }
                        ) {
                            Text(if (isGithub) strings.githubProxyBtnLabel else strings.proxyBtnLabel)
                        }
                        OutlinedButton(
                            onClick = { torrentPickerLauncher.launch(arrayOf("application/x-bittorrent", "*/*")) }
                        ) {
                            Text(strings.pickTorrentLabel)
                        }
                    }

                    val activeNode = remember(settings.proxyNodesJson, settings.activeNodeId) {
                        ProxyNode.listFromJson(settings.proxyNodesJson).find { it.id == settings.activeNodeId }
                    }
                    val proxyStatusLine = when (settings.proxyType) {
                        ProxyType.NONE -> if (isGithub && settings.githubProxyEnabled) {
                            "${strings.proxyDirectShort}：${settings.githubProxyUrl}"
                        } else {
                            strings.proxyDirectShort
                        }
                        ProxyType.SOCKS -> "SOCKS：${settings.proxyHost.ifBlank { "127.0.0.1" }}:${settings.proxyPort}"
                        ProxyType.HTTP -> "HTTP：${settings.proxyHost.ifBlank { "127.0.0.1" }}:${settings.proxyPort}"
                        ProxyType.NODE -> "${strings.proxyNodeShort}：${activeNode?.name ?: "-"}"
                    }
                    Text(
                        text = proxyStatusLine,
                        style = MaterialTheme.typography.labelSmall,
                        color = LocalLuminaPalette.current.textSecondary,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )

                    if (showGhMirrorPicker) {
                        var customMirror by remember { mutableStateOf(settings.githubProxyUrl) }
                        val mirrorLatencies = remember { androidx.compose.runtime.mutableStateMapOf<String, String>() }
                        var testingMirrors by remember { mutableStateOf(true) }

                        LaunchedEffect(Unit) {
                            testingMirrors = true
                            val allMirrors = (settings.customGithubMirrors + SingBoxProxyManager.GITHUB_PUBLIC_MIRRORS).distinct()
                            allMirrors.forEach { mirror ->
                                val res = SingBoxProxyManager.testGithubMirrorLatency(mirror)
                                mirrorLatencies[mirror] = res.fold(
                                    onSuccess = { "${it} ms" },
                                    onFailure = { "ERR" }
                                )
                            }
                            testingMirrors = false
                        }

                        LuminaGlassDialog(
                            onDismissRequest = { showGhMirrorPicker = false },
                            title = { Text(strings.githubProxyTitle, fontWeight = FontWeight.Bold) },
                            text = {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (testingMirrors) {
                                        Text(
                                            text = strings.proxyTestingNotice,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = LocalLuminaPalette.current.accent
                                        )
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(LocalLuminaPalette.current.surfaceSunken)
                                            .border(
                                                1.dp,
                                                if (!settings.githubProxyEnabled) LocalLuminaPalette.current.accent else LocalLuminaPalette.current.borderSubtle,
                                                RoundedCornerShape(10.dp)
                                            )
                                            .clickable {
                                                url = SingBoxProxyManager.stripGithubMirror(url)
                                                onSetGithubProxyEnabled(false)
                                                showGhMirrorPicker = false
                                            }
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = strings.proxyNoneLabel,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium,
                                            color = LocalLuminaPalette.current.textPrimary
                                        )
                                        if (!settings.githubProxyEnabled) {
                                            Text(
                                                text = "✓",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = LocalLuminaPalette.current.accent
                                            )
                                        }
                                    }
                                    (settings.customGithubMirrors + SingBoxProxyManager.GITHUB_PUBLIC_MIRRORS).distinct().forEach { mirror ->
                                        val latency = mirrorLatencies[mirror] ?: "..."
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(LocalLuminaPalette.current.surfaceSunken)
                                                .border(1.dp, LocalLuminaPalette.current.borderSubtle, RoundedCornerShape(10.dp))
                                                .clickable {
                                                    url = SingBoxProxyManager.applyGithubMirror(url, mirror)
                                                    onSelectGithubMirror(mirror)
                                                    showGhMirrorPicker = false
                                                }
                                                .padding(horizontal = 10.dp, vertical = 8.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = mirror,
                                                style = MaterialTheme.typography.bodySmall,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = latency,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (latency.endsWith("ms")) LocalLuminaPalette.current.success else LocalLuminaPalette.current.textTertiary
                                            )
                                        }
                                    }
                                    OutlinedTextField(
                                        value = customMirror,
                                        onValueChange = { customMirror = it },
                                        label = { Text(strings.githubProxyCustomLabel) },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            },
                            confirmButton = {
                                Button(
                                    onClick = {
                                        if (customMirror.isNotBlank()) {
                                            url = SingBoxProxyManager.applyGithubMirror(url, customMirror)
                                            onSelectGithubMirror(customMirror)
                                        }
                                        showGhMirrorPicker = false
                                    }
                                ) { Text(strings.downloadAction.take(2)) }
                            },
                            dismissButton = {
                                TextButton(onClick = { showGhMirrorPicker = false }) { Text(strings.cancel) }
                            }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = if (tabIndex == 0) isValidSingle else isValidBatch,
                colors = ButtonDefaults.buttonColors(
                    containerColor = LocalLuminaPalette.current.accentSolid,
                    contentColor = LocalLuminaPalette.current.onAccentSolid
                ),
                onClick = {
                    if (tabIndex == 0) {
                        onConfirmSingle(
                            url.trim(),
                            fileName.trim().takeIf { it.isNotEmpty() },
                            connections,
                            referer.trim().takeIf { it.isNotEmpty() },
                            cookies.trim().takeIf { it.isNotEmpty() },
                            expectedSha256.trim().takeIf { it.isNotEmpty() }
                        )
                    } else {
                        onConfirmBatch(batchText, connections)
                    }
                }
            ) {
                Text(if (tabIndex == 0) strings.downloadAction else strings.queueAllAction)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}

@Composable
fun DeleteConfirmDialog(
    onDismiss: () -> Unit,
    onConfirm: (deleteFile: Boolean) -> Unit
) {
    val strings = LocalLuminaStrings.current
    val palette = LocalLuminaPalette.current
    var deleteFile by remember { mutableStateOf(false) }

    LuminaGlassDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.deleteConfirmTitle, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(strings.deleteConfirmMessage)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { deleteFile = !deleteFile }
                ) {
                    Checkbox(checked = deleteFile, onCheckedChange = { deleteFile = it })
                    Text(strings.alsoDeleteFile, style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(deleteFile) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.danger,
                    contentColor = Color.White
                )
            ) {
                Text(strings.confirmDelete)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}

