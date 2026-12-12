package com.lumina.downloader.ui.components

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
import com.lumina.downloader.ui.theme.LocalLuminaBackdrop
import com.lumina.downloader.ui.theme.LocalLuminaPalette
import com.lumina.downloader.ui.theme.LocalLuminaStrings
import com.lumina.downloader.ui.theme.MediaWallpaperBox
import com.lumina.downloader.ui.theme.ObsidianCanvas
import com.lumina.downloader.ui.theme.LuminaDefaultHeroBanner
import com.lumina.downloader.ui.theme.LuminaTheme
import com.lumina.downloader.util.Formatters
import java.io.File


import com.lumina.downloader.R

@Composable
fun SearchBarField(
    visible: Boolean,
    query: String,
    placeholder: String,
    onQueryChange: (String) -> Unit
) {
    AnimatedVisibility(visible = visible) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text(placeholder) },
            singleLine = true,
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = null)
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun DownloadCard(
    item: DownloadUiItem,
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    onClick: () -> Unit,
    onDoubleClick: (() -> Unit)? = null,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onDelete: () -> Unit
) {
    val entity = item.entity
    val palette = LocalLuminaPalette.current
    val strings = LocalLuminaStrings.current
    val statusColor = when (entity.status) {
        DownloadStatus.DOWNLOADING, DownloadStatus.PROBING -> palette.accent
        DownloadStatus.QUEUED -> palette.neutral
        DownloadStatus.PAUSED -> palette.warning
        DownloadStatus.COMPLETED -> palette.success
        DownloadStatus.FAILED, DownloadStatus.CANCELLED -> palette.danger
    }

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        onDoubleClick = onDoubleClick
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isSelectionMode) {
                    Checkbox(
                        checked = isSelected,
                        onCheckedChange = { onClick() }
                    )
                    Spacer(Modifier.width(4.dp))
                }
                CategoryIconTile(category = entity.category)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = entity.fileName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(6.dp))
                        val protoTag = com.lumina.downloader.engine.UrlValidator.protocolShortLabel(entity.url)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(palette.accent.copy(alpha = 0.12f))
                                .border(0.5.dp, palette.accent.copy(alpha = 0.28f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 5.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = protoTag,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.accent,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        StatusBadge(
                            label = when (entity.status) {
                                DownloadStatus.DOWNLOADING -> "${item.activeConnections.coerceAtLeast(1)} ${strings.statusConn}"
                                DownloadStatus.PROBING -> if (item.activeConnections > 0) {
                                    "${strings.statusProbing} · ${item.activeConnections}"
                                } else {
                                    strings.statusProbing
                                }
                                DownloadStatus.QUEUED -> strings.statusQueued
                                DownloadStatus.PAUSED -> strings.statusPaused
                                DownloadStatus.COMPLETED -> strings.statusDone
                                DownloadStatus.FAILED -> strings.statusFailed
                                DownloadStatus.CANCELLED -> strings.statusCancelled
                            },
                            color = statusColor
                        )
                    }

                    Spacer(Modifier.height(8.dp))

                    if (item.segments.isNotEmpty() && item.totalBytes > 0L) {
                        SegmentMapBar(segments = item.segments, totalBytes = item.totalBytes)
                    } else if (entity.status.isActive && item.totalBytes > 0L) {
                        val animatedProgress by animateFloatAsState(
                            targetValue = item.progress,
                            animationSpec = tween(durationMillis = 200, easing = androidx.compose.animation.core.LinearEasing),
                            label = "activeDownloadProgress"
                        )
                        LinearProgressIndicator(
                            progress = { animatedProgress },
                            color = palette.accentSolid,
                            trackColor = palette.surfaceSunken,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                    } else if (entity.status.isActive) {
                        LinearProgressIndicator(
                            color = palette.accentSolid,
                            trackColor = palette.surfaceSunken,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                    } else {
                        val animatedProgress by animateFloatAsState(
                            targetValue = item.progress,
                            animationSpec = tween(durationMillis = 200, easing = androidx.compose.animation.core.LinearEasing),
                            label = "downloadProgress"
                        )
                        LinearProgressIndicator(
                            progress = { animatedProgress },
                            color = statusColor,
                            trackColor = palette.surfaceSunken,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val pctPrefix = if (item.totalBytes > 0L && (entity.status.isActive || entity.status == DownloadStatus.PAUSED)) {
                    "${(item.progress * 100f).toInt().coerceIn(0, 100)}% • "
                } else ""
                val sizeText = if (item.totalBytes > 0) {
                    "$pctPrefix${Formatters.formatBytes(item.downloadedBytes)} / ${Formatters.formatBytes(item.totalBytes)}"
                } else {
                    Formatters.formatBytes(item.downloadedBytes)
                }

                val metaText = when {
                    entity.status == DownloadStatus.DOWNLOADING ||
                        (entity.status == DownloadStatus.PROBING && (item.speedBytesPerSec > 0L || item.downloadedBytes > 0L)) -> {
                        val eta = Formatters.formatEta(
                            (item.totalBytes - item.downloadedBytes).coerceAtLeast(0L),
                            item.speedBytesPerSec
                        )
                        "$sizeText • ${Formatters.formatSpeed(item.speedBytesPerSec)} • ${strings.etaPrefix} $eta"
                    }
                    entity.status == DownloadStatus.PROBING -> "$sizeText • ${Formatters.formatSpeed(item.speedBytesPerSec)}"
                    entity.status == DownloadStatus.FAILED -> entity.errorMessage ?: strings.statusFailed
                    else -> sizeText
                }

                Text(
                    text = metaText,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (entity.status == DownloadStatus.FAILED) palette.danger else palette.textTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Row {
                    when (entity.status) {
                        DownloadStatus.DOWNLOADING, DownloadStatus.PROBING, DownloadStatus.QUEUED -> {
                            IconButton(onClick = onPause, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Rounded.Pause, contentDescription = strings.pauseAction, modifier = Modifier.size(18.dp))
                            }
                        }
                        DownloadStatus.PAUSED -> {
                            IconButton(onClick = onResume, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = strings.resumeAction, modifier = Modifier.size(18.dp))
                            }
                        }
                        DownloadStatus.FAILED -> {
                            IconButton(onClick = onResume, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Rounded.Refresh, contentDescription = strings.retryAction, modifier = Modifier.size(18.dp))
                            }
                        }
                        DownloadStatus.COMPLETED -> {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = strings.statusDone,
                                tint = palette.success,
                                modifier = Modifier
                                    .padding(7.dp)
                                    .size(18.dp)
                            )
                        }
                        DownloadStatus.CANCELLED -> Unit
                    }

                    IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = strings.removeAction,
                            tint = palette.textTertiary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DownloadDetailSheet(
    item: DownloadUiItem,
    connectionModeLabel: String = "Direct",
    showArchiveButton: Boolean = true,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRefreshUrl: (String) -> Unit,
    onVerifySha256: () -> Unit,
    onOpenFile: () -> Unit,
    onShareFile: () -> Unit,
    onCopyUrl: () -> Unit,
    onCopySavePath: () -> Unit,
    onArchive: () -> Unit
) {
    val entity = item.entity
    val palette = LocalLuminaPalette.current
    val strings = LocalLuminaStrings.current
    var showRefreshDialog by remember { mutableStateOf(false) }
    val isBtPt = entity.url.contains(".torrent", ignoreCase = true) ||
        entity.url.startsWith("magnet:", ignoreCase = true) ||
        entity.fileName.endsWith(".torrent", ignoreCase = true)
    val localFileMissing = entity.status == DownloadStatus.COMPLETED && !File(entity.savePath).exists()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CategoryIconTile(category = entity.category)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entity.fileName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
                Text(
                    text = entity.url,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textTertiary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Action Buttons moved to TOP of panel
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (entity.status == DownloadStatus.COMPLETED && !localFileMissing) {
                Button(
                    onClick = onOpenFile,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accentSolid,
                        contentColor = palette.onAccentSolid
                    )
                ) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.openAction)
                }
                OutlinedButton(onClick = onShareFile) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.shareAction)
                }
                OutlinedButton(onClick = onVerifySha256) {
                    Icon(Icons.Rounded.VerifiedUser, contentDescription = strings.verifySha256Action, modifier = Modifier.size(16.dp))
                }
            }
            if (entity.status.isActive) {
                OutlinedButton(onClick = onPause) { Text(strings.pauseAction) }
            } else if (entity.status == DownloadStatus.PAUSED || entity.status == DownloadStatus.FAILED) {
                Button(
                    onClick = onResume,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accentSolid,
                        contentColor = palette.onAccentSolid
                    )
                ) { Text(strings.resumeAction) }
                OutlinedButton(onClick = { showRefreshDialog = true }) {
                    Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.refreshUrlAction)
                }
            }
            OutlinedButton(onClick = onCopyUrl) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (isBtPt) strings.copyBtPtLinkAction else strings.copyUrlAction)
            }
            OutlinedButton(onClick = onCopySavePath) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(strings.copyPathAction)
            }
            if (showArchiveButton) {
                OutlinedButton(onClick = onArchive) {
                    Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.archiveAction)
                }
            }
        }

        // File Info moved ABOVE Thread Distribution
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(palette.surfaceSunken)
                .border(1.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (localFileMissing) {
                Text(
                    text = strings.localFileDeletedLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.danger
                )
            }
            DetailRow(strings.categoryRow, strings.categoryLabel(entity.category))
            DetailRow(strings.connectionModeRow, connectionModeLabel)
            DetailRow(strings.resumableRow, if (entity.resumable) strings.resumableYes else strings.resumableNo)
            DetailRow(strings.maxConnRow, "${entity.maxConnections}")
            DetailRow(strings.savedToRow, entity.savePath)
            entity.computedSha256?.let { sha ->
                DetailRow("SHA-256", sha)
            }
        }

        if (item.speedHistory.size >= 2) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "${strings.liveSpeedLabel} • ${Formatters.formatSpeed(item.speedBytesPerSec)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.accent
                )
                SpeedSparkline(
                    samples = item.speedHistory,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                )
            }
        }

        if (item.segments.isNotEmpty() && item.totalBytes > 0) {
            Column(
                modifier = Modifier.padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "${strings.spectrumMapLabel} (${item.segments.size} • ${item.activeConnections} ${strings.statusConn})",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary
                )
                SegmentMapBar(segments = item.segments, totalBytes = item.totalBytes)
                ConnectionLanesList(segments = item.segments)
            }
        }
    }

    if (showRefreshDialog) {
        var newUrl by remember { mutableStateOf(entity.url) }
        LuminaGlassDialog(
            onDismissRequest = { showRefreshDialog = false },
            title = { Text(strings.refreshUrlTitle) },
            text = {
                OutlinedTextField(
                    value = newUrl,
                    onValueChange = { newUrl = it },
                    label = { Text(strings.newUrlLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (newUrl.isNotBlank()) {
                        onRefreshUrl(newUrl)
                        showRefreshDialog = false
                    }
                }) {
                    Text(strings.updateAndResume)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRefreshDialog = false }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    val palette = LocalLuminaPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = palette.textTertiary
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = if (label == "SHA-256" || label == "Saved To" || label == "保存路径") FontFamily.Monospace else FontFamily.Default,
            fontWeight = FontWeight.Medium,
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun EmptyState(modifier: Modifier = Modifier) {
    val palette = LocalLuminaPalette.current
    val strings = LocalLuminaStrings.current
    val scope = rememberCoroutineScope()
    var quoteText by remember { mutableStateOf("...") }
    var quoteFrom by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        val (q, f) = fetchHitokotoQuote()
        quoteText = q
        quoteFrom = f
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Rounded.Download,
            contentDescription = null,
            tint = palette.accent.copy(alpha = 0.75f),
            modifier = Modifier.size(64.dp)
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = quoteText,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = palette.textPrimary,
            textAlign = TextAlign.Center
        )
        if (quoteFrom.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "—— $quoteFrom",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                textAlign = TextAlign.Center
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = strings.hitokotoTapHint,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textTertiary,
            modifier = Modifier.clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null
            ) {
                scope.launch {
                    val (q, f) = fetchHitokotoQuote()
                    quoteText = q
                    quoteFrom = f
                }
            }
        )
    }
}

fun openDownloadedFile(context: Context, path: String) {
    val file = File(path)
    if (!file.exists()) {
        Toast.makeText(context, "File not found", Toast.LENGTH_SHORT).show()
        return
    }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val ext = file.extension.lowercase()
    val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "*/*"
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, mime)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching { context.startActivity(intent) }
        .onFailure { Toast.makeText(context, "No app available to open this file", Toast.LENGTH_SHORT).show() }
}

fun shareDownloadedFile(context: Context, path: String) {
    val file = File(path)
    if (!file.exists()) {
        Toast.makeText(context, "File not found", Toast.LENGTH_SHORT).show()
        return
    }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val ext = file.extension.lowercase()
    val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "*/*"
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = mime
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Share file"))
}

fun extractClipboardDownloadUrls(context: Context): List<String> {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return emptyList()
    val clip = cm.primaryClip ?: return emptyList()
    if (clip.itemCount == 0) return emptyList()
    val raw = clip.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
    if (raw.isBlank()) return emptyList()
    val regex = Regex("(https?://[^\\s\"'<>]+|magnet:\\?xt=urn:btih:[^\\s\"'<>]+)", RegexOption.IGNORE_CASE)
    return regex.findAll(raw)
        .map { it.value.trimEnd('.', ',', ';', ')', ']', '}') }
        .filter { it.length > 10 }
        .distinct()
        .toList()
}

@Composable
fun PermissionsManagerDialog(
    onDismiss: () -> Unit,
    onRequestRuntimePermissions: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalLuminaPalette.current
    val strings = LocalLuminaStrings.current
    val lifecycleOwner = LocalLifecycleOwner.current

    fun checkNotif(): Boolean = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    } else true

    fun checkMedia(): Boolean = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED
    } else {
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
    }

    fun checkStorage(): Boolean = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        Environment.isExternalStorageManager()
    } else {
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
    }

    fun checkBattery(): Boolean {
        val pm = context.getSystemService(PowerManager::class.java)
        return pm?.isIgnoringBatteryOptimizations(context.packageName) ?: true
    }

    var notifGranted by remember { mutableStateOf(checkNotif()) }
    var mediaGranted by remember { mutableStateOf(checkMedia()) }
    var storageGranted by remember { mutableStateOf(checkStorage()) }
    var batteryGranted by remember { mutableStateOf(checkBattery()) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notifGranted = checkNotif()
                mediaGranted = checkMedia()
                storageGranted = checkStorage()
                batteryGranted = checkBattery()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun openAppDetails() {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
            )
        }
    }

    LuminaGlassDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.permissionsRequestLabel, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PermissionToggleRow(
                    title = strings.permNotifTitle,
                    granted = notifGranted,
                    grantedLabel = strings.permGrantedLabel,
                    deniedLabel = strings.permDeniedLabel,
                    onToggle = {
                        if (!notifGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            onRequestRuntimePermissions()
                        } else {
                            runCatching {
                                context.startActivity(
                                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                    }
                                )
                            }.onFailure { openAppDetails() }
                        }
                    }
                )
                PermissionToggleRow(
                    title = strings.permMediaTitle,
                    granted = mediaGranted,
                    grantedLabel = strings.permGrantedLabel,
                    deniedLabel = strings.permDeniedLabel,
                    onToggle = {
                        if (!mediaGranted) {
                            onRequestRuntimePermissions()
                        } else {
                            openAppDetails()
                        }
                    }
                )
                PermissionToggleRow(
                    title = strings.permStorageTitle,
                    granted = storageGranted,
                    grantedLabel = strings.permGrantedLabel,
                    deniedLabel = strings.permDeniedLabel,
                    onToggle = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            runCatching {
                                context.startActivity(
                                    Intent(
                                        Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                                        Uri.parse("package:${context.packageName}")
                                    )
                                )
                            }.onFailure { openAppDetails() }
                        } else {
                            openAppDetails()
                        }
                    }
                )
                PermissionToggleRow(
                    title = strings.permBatteryTitle,
                    granted = batteryGranted,
                    grantedLabel = strings.permGrantedLabel,
                    deniedLabel = strings.permDeniedLabel,
                    onToggle = {
                        if (!batteryGranted) {
                            runCatching {
                                context.startActivity(
                                    Intent(
                                        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                        Uri.parse("package:${context.packageName}")
                                    )
                                )
                            }.onFailure { openAppDetails() }
                        } else {
                            runCatching {
                                context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                            }.onFailure { openAppDetails() }
                        }
                    }
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}

@Composable
private fun PermissionToggleRow(
    title: String,
    granted: Boolean,
    grantedLabel: String,
    deniedLabel: String,
    onToggle: () -> Unit
) {
    val palette = LocalLuminaPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
            Text(
                text = if (granted) grantedLabel else deniedLabel,
                style = MaterialTheme.typography.labelSmall,
                color = if (granted) palette.success else palette.warning
            )
        }
        Switch(checked = granted, onCheckedChange = { onToggle() })
    }
}

fun luminaPageTransition(style: PageTransitionStyle, speed: Float): ContentTransform {
    val dur = (280f / speed.coerceIn(0.4f, 2.5f)).toInt().coerceIn(80, 900)
    val fast = (dur * 0.7f).toInt().coerceAtLeast(60)
    return when (style) {
        PageTransitionStyle.SPRING_SLIDE -> (slideInHorizontally(spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)) { it / 5 } + fadeIn(tween(dur)))
            .togetherWith(slideOutHorizontally(tween(fast)) { -it / 6 } + fadeOut(tween(fast)))
        PageTransitionStyle.FADE_SLIDE -> (slideInHorizontally(tween(dur)) { it / 3 } + fadeIn(tween(dur)))
            .togetherWith(slideOutHorizontally(tween(fast)) { -it / 4 } + fadeOut(tween(fast)))
        PageTransitionStyle.SCALE_FADE -> (scaleIn(initialScale = 0.92f, animationSpec = tween(dur)) + fadeIn(tween(dur)))
            .togetherWith(scaleOut(targetScale = 1.04f, animationSpec = tween(fast)) + fadeOut(tween(fast)))
        PageTransitionStyle.VERTICAL_LIFT -> (slideInVertically(tween(dur)) { it / 6 } + fadeIn(tween(dur)))
            .togetherWith(slideOutVertically(tween(fast)) { -it / 10 } + fadeOut(tween(fast)))
        PageTransitionStyle.ZOOM_IN -> (scaleIn(initialScale = 0.85f, animationSpec = spring(dampingRatio = 0.75f)) + fadeIn(tween(dur)))
            .togetherWith(scaleOut(targetScale = 0.92f, animationSpec = tween(fast)) + fadeOut(tween(fast)))
        PageTransitionStyle.DEPTH_STACK -> (slideInHorizontally(tween(dur)) { it / 4 } + scaleIn(initialScale = 0.95f, animationSpec = tween(dur)) + fadeIn(tween(dur)))
            .togetherWith(scaleOut(targetScale = 0.90f, animationSpec = tween(fast)) + fadeOut(tween(fast)))
        PageTransitionStyle.ELASTIC_BOUNCE -> (scaleIn(initialScale = 0.90f, animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium)) + fadeIn(tween(dur)))
            .togetherWith(fadeOut(tween(fast)))
        PageTransitionStyle.SOFT_PUSH -> (slideInHorizontally(tween(dur)) { it / 2 } + fadeIn(tween(dur)))
            .togetherWith(slideOutHorizontally(tween(dur)) { -it / 2 } + fadeOut(tween(fast)))
        PageTransitionStyle.CROSSFADE -> fadeIn(tween(dur)).togetherWith(fadeOut(tween(fast)))
        PageTransitionStyle.INSTANT -> fadeIn(tween(0)).togetherWith(fadeOut(tween(0)))
    }
}
