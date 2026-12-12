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


@Composable
fun LogsPageContent(
    logs: List<LuminaLogEntry>,
    onCopyLogs: () -> Unit,
    onExportLogs: () -> Unit,
    onDeleteSelectedLogs: (Set<Long>) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLuminaPalette.current
    val strings = LocalLuminaStrings.current
    var selectedLevel by remember { mutableStateOf<LogLevel?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var logSelectionMode by remember { mutableStateOf(false) }
    var selectedLogIds by remember { mutableStateOf<Set<Long>>(emptySet()) }

    val filteredLogs = remember(logs, selectedLevel, searchQuery) {
        val q = searchQuery.trim()
        logs.filter { entry ->
            val levelMatch = selectedLevel == null || entry.level == selectedLevel
            val queryMatch = q.isEmpty() ||
                entry.message.contains(q, ignoreCase = true) ||
                entry.source.contains(q, ignoreCase = true) ||
                entry.level.tag.contains(q, ignoreCase = true)
            levelMatch && queryMatch
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (selectedLevel == null && searchQuery.isBlank()) {
                    "${strings.logsTitle} (${logs.size})"
                } else {
                    "${strings.logsTitle} (${filteredLogs.size}/${logs.size})"
                },
                style = MaterialTheme.typography.titleSmall,
                color = palette.textSecondary,
                fontWeight = FontWeight.SemiBold
            )
            Row {
                IconButton(
                    onClick = {
                        logSelectionMode = !logSelectionMode
                        if (!logSelectionMode) selectedLogIds = emptySet()
                    },
                    enabled = logs.isNotEmpty()
                ) {
                    Icon(
                        Icons.Rounded.Checklist,
                        contentDescription = strings.batchDeleteTitle,
                        tint = if (logSelectionMode) palette.accent else palette.textSecondary
                    )
                }
                IconButton(onClick = onExportLogs, enabled = logs.isNotEmpty()) {
                    Icon(Icons.Rounded.Download, contentDescription = strings.exportLogsAction, tint = palette.textSecondary)
                }
                IconButton(onClick = onCopyLogs, enabled = logs.isNotEmpty()) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = strings.copyLogs, tint = palette.textSecondary)
                }
            }
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text(strings.logsSearchPlaceholder) },
            singleLine = true,
            leadingIcon = {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = palette.textTertiary)
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Rounded.Close, contentDescription = null)
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LuminaGlassChip(
                label = strings.logsFilterAll,
                selected = selectedLevel == null,
                onClick = { selectedLevel = null }
            )
            LogLevel.entries.forEach { level ->
                LuminaGlassChip(
                    label = level.tag,
                    selected = selectedLevel == level,
                    onClick = { selectedLevel = if (selectedLevel == level) null else level }
                )
            }
        }

        if (filteredLogs.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (logs.isEmpty()) strings.logsEmpty else strings.logsNoMatches,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textTertiary
                )
            }
        } else {
            Box(modifier = Modifier.weight(1f)) {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        bottom = if (logSelectionMode) 150.dp else 110.dp
                    )
                ) {
                    items(filteredLogs.asReversed(), key = { it.id }) { entry ->
                        val levelColor = when (entry.level) {
                            LogLevel.INFO -> palette.info
                            LogLevel.WARN -> palette.warning
                            LogLevel.ERROR -> palette.danger
                        }
                        val isSel = entry.id in selectedLogIds
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = if (logSelectionMode) {
                                {
                                    selectedLogIds = if (isSel) selectedLogIds - entry.id else selectedLogIds + entry.id
                                }
                            } else null
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (logSelectionMode) {
                                    Checkbox(
                                        checked = isSel,
                                        onCheckedChange = {
                                            selectedLogIds = if (isSel) selectedLogIds - entry.id else selectedLogIds + entry.id
                                        }
                                    )
                                    Spacer(Modifier.width(4.dp))
                                }
                                Text(
                                    text = entry.formattedTime(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = palette.textTertiary
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = entry.level.tag,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = levelColor,
                                    modifier = Modifier.width(36.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "[${entry.source}] ${entry.message}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = palette.textPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                if (logSelectionMode) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(bottom = 92.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val allIds = filteredLogs.map { it.id }.toSet()
                        val allSelected = selectedLogIds.size == allIds.size && allIds.isNotEmpty()
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    selectedLogIds = if (allSelected) emptySet() else allIds
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.surfaceRaised,
                                    contentColor = palette.textPrimary
                                )
                            ) {
                                Text(if (allSelected) strings.deselectAllLabel else strings.selectAllLabel)
                            }
                            if (selectedLogIds.isNotEmpty()) {
                                Button(
                                    onClick = { selectedLogIds = allIds - selectedLogIds },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = palette.surfaceRaised,
                                        contentColor = palette.textPrimary
                                    )
                                ) {
                                    Text(strings.invertSelectionLabel)
                                }
                            }
                        }
                        Button(
                            onClick = {
                                onDeleteSelectedLogs(selectedLogIds)
                                selectedLogIds = emptySet()
                                logSelectionMode = false
                            },
                            enabled = selectedLogIds.isNotEmpty(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.danger,
                                contentColor = Color.White
                            )
                        ) {
                            Text("${strings.deleteSelectedLabel} (${selectedLogIds.size})")
                        }
                    }
                }
            }
        }
    }
}

