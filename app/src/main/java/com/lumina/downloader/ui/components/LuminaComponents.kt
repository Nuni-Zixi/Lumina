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


enum class LuminaTab {
    DOWNLOADS,
    HISTORY,
    LOGS,
    SETTINGS
}

val CONNECTION_TIERS = listOf(1, 4, 8, 16, 32, 64, 128, 256, 512)

@Composable
fun ConnectionTierSelector(
    selectedThreads: Int,
    onSelect: (Int) -> Unit
) {
    val palette = LocalLuminaPalette.current
    val strings = LocalLuminaStrings.current
    val currentIdx = remember(selectedThreads) {
        CONNECTION_TIERS.indexOfFirst { it >= selectedThreads }.let { if (it == -1) CONNECTION_TIERS.lastIndex else it }
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(strings.connectionsLabel, style = MaterialTheme.typography.bodyMedium)
            Text(
                "${CONNECTION_TIERS[currentIdx]} ${strings.threadsUnit}",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.accent,
                fontWeight = FontWeight.SemiBold
            )
        }
        Slider(
            value = currentIdx.toFloat(),
            onValueChange = { raw ->
                val idx = raw.roundToInt().coerceIn(0, CONNECTION_TIERS.lastIndex)
                onSelect(CONNECTION_TIERS[idx])
            },
            valueRange = 0f..CONNECTION_TIERS.lastIndex.toFloat(),
            steps = CONNECTION_TIERS.size - 2
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            listOf(1, 8, 32, 128, 512).forEach { label ->
                Text(
                    text = "$label",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textTertiary
                )
            }
        }
        if (CONNECTION_TIERS[currentIdx] >= 64) {
            Text(
                text = strings.highThreadsHint,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textTertiary
            )
        }
    }
}


/**
 * Liquid Glass card using LocalLuminaBackdrop (background wallpaper/aurora layer)
 * so cards refract the wallpaper cleanly while keeping LazyColumn scrolling smooth.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onDoubleClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val palette = LocalLuminaPalette.current
    val backdrop = LocalLuminaBackdrop.current
    val shape = RoundedCornerShape(18.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (onClick != null && isPressed) 0.965f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "cardBounce"
    )

    val clickMod = if (onClick != null) {
        Modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
                onDoubleClick = onDoubleClick
            )
    } else {
        Modifier
    }

    val cardModifier = if (backdrop != null && palette.liquidGlassEnabled && palette.cardBlurEnabled) {
        modifier
            .then(clickMod)
            .drawBackdrop(
                backdrop = backdrop,
                shape = { shape },
                effects = {
                    vibrancy()
                    if (palette.cardBlurDp > 0.5f) {
                        blur(palette.cardBlurDp.dp.toPx())
                    }
                    lens(
                        6.dp.toPx(),
                        12.dp.toPx(),
                        depthEffect = false
                    )
                },
                onDrawSurface = {
                    drawRect(palette.glassSurface.copy(alpha = palette.cardOpacity))
                }
            )
            .border(1.dp, palette.borderDefault, shape)
    } else {
        modifier
            .then(clickMod)
            .clip(shape)
            .background(palette.glassSurface.copy(alpha = palette.cardOpacity))
            .background(
                Brush.verticalGradient(
                    colors = listOf(palette.glassHighlight.copy(alpha = 0.08f), Color.Transparent)
                )
            )
            .border(1.dp, palette.borderDefault, shape)
    }

    Box(modifier = cardModifier) {
        content()
    }
}

@Composable
fun LuminaGlassChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLuminaPalette.current
    val shape = RoundedCornerShape(12.dp)
    val bgColor = if (selected) {
        palette.accent.copy(alpha = 0.22f)
    } else {
        palette.glassSurface.copy(alpha = if (palette.isDark) 0.22f else 0.28f)
    }
    val borderColor = if (selected) {
        palette.accent.copy(alpha = 0.72f)
    } else {
        palette.borderSubtle
    }
    Box(
        modifier = modifier
            .clip(shape)
            .background(bgColor)
            .border(1.dp, borderColor, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) palette.accent else palette.textPrimary
        )
    }
}

@Composable
fun LuminaGlassDialog(
    onDismissRequest: () -> Unit,
    title: @Composable () -> Unit,
    text: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null
) {
    val palette = LocalLuminaPalette.current
    val shape = RoundedCornerShape(24.dp)
    val glassAlpha = if (palette.liquidGlassEnabled) palette.subCardOpacity.coerceIn(0.68f, 0.90f) else 1f
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismissRequest) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(palette.surfaceRaised.copy(alpha = glassAlpha))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            palette.glassHighlight.copy(alpha = if (palette.isDark) 0.12f else 0.36f),
                            Color.Transparent
                        )
                    )
                )
                .border(1.dp, palette.borderDefault, shape)
                .padding(horizontal = 22.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.material3.LocalContentColor provides palette.textPrimary,
                androidx.compose.material3.LocalTextStyle provides MaterialTheme.typography.titleLarge
            ) {
                title()
            }
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.material3.LocalContentColor provides palette.textSecondary,
                androidx.compose.material3.LocalTextStyle provides MaterialTheme.typography.bodyMedium
            ) {
                text()
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (dismissButton != null) {
                    dismissButton()
                    Spacer(Modifier.width(8.dp))
                }
                confirmButton()
            }
        }
    }
}

@Composable
fun LuminaGlassSheetContainer(
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    val palette = LocalLuminaPalette.current
    val shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val glassAlpha = if (palette.liquidGlassEnabled) palette.subCardOpacity.coerceIn(0.72f, 0.90f) else 1f
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.surfaceRaised.copy(alpha = glassAlpha))
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        palette.glassHighlight.copy(alpha = if (palette.isDark) 0.12f else 0.38f),
                        Color.Transparent
                    )
                )
            )
            .border(1.dp, palette.borderDefault, shape)
            .padding(top = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .width(38.dp)
                .height(4.dp)
                .clip(CircleShape)
                .background(palette.textTertiary.copy(alpha = 0.45f))
        )
        Spacer(Modifier.height(6.dp))
        content()
    }
}

@Composable
fun CategoryIconTile(
    category: FileCategory,
    modifier: Modifier = Modifier
) {
    val tint = categoryTint(category)
    val icon = when (category) {
        FileCategory.VIDEO -> Icons.Rounded.Movie
        FileCategory.AUDIO -> Icons.Rounded.MusicNote
        FileCategory.IMAGE -> Icons.Rounded.Image
        FileCategory.ARCHIVE -> Icons.Rounded.FolderZip
        FileCategory.DOCUMENT -> Icons.Rounded.Description
        FileCategory.PROGRAM -> Icons.Rounded.Android
        FileCategory.OTHER, FileCategory.ALL -> Icons.Rounded.InsertDriveFile
    }
    Box(
        modifier = modifier
            .size(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(tint.copy(alpha = 0.16f))
            .border(1.dp, tint.copy(alpha = 0.30f), RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = category.label,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
fun SegmentMapBar(
    segments: List<SegmentState>,
    totalBytes: Long,
    modifier: Modifier = Modifier
) {
    val palette = LocalLuminaPalette.current
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(9.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(palette.surfaceSunken)
            .border(0.5.dp, palette.borderSubtle, RoundedCornerShape(5.dp))
    ) {
        if (totalBytes <= 0L || segments.isEmpty()) return@Canvas
        val w = size.width
        val h = size.height

        for (seg in segments) {
            val segLeft = (seg.start.toFloat() / totalBytes.toFloat()) * w
            val segDoneWidth = ((seg.pos - seg.start).coerceAtLeast(0L).toFloat() / totalBytes.toFloat()) * w
            if (segDoneWidth >= 0.75f) {
                val color = LuminaSpectrum.colorForConnection(seg.id, palette.isDark)
                drawRect(
                    color = color,
                    topLeft = Offset(segLeft, 0f),
                    size = Size(segDoneWidth, h)
                )
            }
        }
    }
}

@Composable
fun ConnectionLanesList(
    segments: List<SegmentState>,
    modifier: Modifier = Modifier
) {
    val palette = LocalLuminaPalette.current
    val strings = LocalLuminaStrings.current
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        for (seg in segments.take(16)) {
            val color = LuminaSpectrum.colorForConnection(seg.id, palette.isDark)
            val pct = if (seg.total > 0) ((seg.downloaded * 100L) / seg.total).toInt().coerceIn(0, 100) else 0
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(color)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "#${seg.id + 1}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = palette.textSecondary,
                    modifier = Modifier.width(32.dp)
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(palette.surfaceSunken)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(pct / 100f)
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(color)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "$pct%",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = palette.textTertiary,
                    modifier = Modifier.width(36.dp)
                )
            }
        }
        if (segments.size > 16) {
            Text(
                text = "+ ${segments.size - 16} ${strings.moreSegments}",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textTertiary
            )
        }
    }
}

@Composable
fun SpeedSparkline(
    samples: List<Long>,
    modifier: Modifier = Modifier
) {
    val palette = LocalLuminaPalette.current
    Canvas(modifier = modifier) {
        if (samples.size < 2) return@Canvas
        val maxVal = (samples.maxOrNull() ?: 1L).coerceAtLeast(1L).toFloat()
        val w = size.width
        val h = size.height
        val stepX = w / (samples.size - 1).coerceAtLeast(1)

        val linePath = Path()
        val fillPath = Path()

        samples.forEachIndexed { idx, value ->
            val x = idx * stepX
            val y = h - (value.toFloat() / maxVal) * (h * 0.85f) - (h * 0.05f)
            if (idx == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, h)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
            if (idx == samples.lastIndex) {
                fillPath.lineTo(x, h)
                fillPath.close()
            }
        }

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(palette.accent.copy(alpha = 0.35f), Color.Transparent)
            )
        )
        drawPath(
            path = linePath,
            brush = Brush.horizontalGradient(listOf(palette.accent, palette.accentPartner)),
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

@Composable
fun StatusBadge(
    label: String,
    color: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.16f))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.SemiBold
        )
    }
}


@Composable
fun SettingsLinkCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    outlinedOnly: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val palette = LocalLuminaPalette.current
    val backdrop = LocalLuminaBackdrop.current
    val shape = RoundedCornerShape(14.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (enabled && isPressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "linkCardBounce"
    )
    val baseMod = Modifier
        .fillMaxWidth()
        .alpha(if (enabled) 1f else 0.45f)
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }

    val surfaceMod = if (outlinedOnly) {
        baseMod
            .clip(shape)
            .border(1.dp, palette.borderDefault, shape)
    } else if (backdrop != null && palette.subCardBlurDp > 0.5f) {
        baseMod
            .drawBackdrop(
                backdrop = backdrop,
                shape = { shape },
                effects = {
                    vibrancy()
                    blur(palette.subCardBlurDp.dp.toPx())
                    lens(4.dp.toPx(), 8.dp.toPx(), depthEffect = false)
                },
                onDrawSurface = {
                    drawRect(palette.glassSurface.copy(alpha = palette.subCardOpacity))
                }
            )
            .border(1.dp, palette.borderSubtle, shape)
    } else {
        baseMod
            .clip(shape)
            .background(palette.glassSurface.copy(alpha = palette.subCardOpacity))
            .border(1.dp, palette.borderSubtle, shape)
    }

    Row(
        modifier = surfaceMod
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = palette.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textTertiary
            )
        }
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = palette.accent,
            modifier = Modifier.size(18.dp)
        )
    }
}


@Composable
fun GlassSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = LocalLuminaPalette.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val rowScale by animateFloatAsState(
        targetValue = if (enabled && isPressed) 0.975f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "switchRowBounce"
    )
    val switchScale by animateFloatAsState(
        targetValue = if (checked) 1.04f else 0.96f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "switchToggleBounce"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = rowScale
                scaleY = rowScale
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled
            ) { onCheckedChange(!checked) }
            .alpha(if (enabled) 1f else 0.5f),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = palette.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = palette.textTertiary)
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.graphicsLayer {
                scaleX = switchScale
                scaleY = switchScale
            }
        )
    }
}

@Composable
fun LabeledSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    val palette = LocalLuminaPalette.current
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
            Text(valueText, style = MaterialTheme.typography.bodySmall, color = palette.accent, fontWeight = FontWeight.SemiBold)
        }
        Slider(value = value, onValueChange = onValueChange, valueRange = range)
    }
}

