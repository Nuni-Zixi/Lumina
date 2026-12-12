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
fun ThemeSettingsPage(
    settings: LuminaSettings,
    onBack: () -> Unit,
    onThemeChange: (ThemeMode) -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onTransitionStyleChange: (PageTransitionStyle) -> Unit,
    onTransitionSpeedChange: (Float) -> Unit,
    onPureBlackChange: (Boolean) -> Unit,
    onCustomColorToggle: (Boolean) -> Unit,
    onCustomColorSelect: (Long) -> Unit,
    onMonetChange: (Boolean) -> Unit,
    onAccentChange: (LuminaAccent) -> Unit,
    onLiquidGlassChange: (Boolean) -> Unit,
    onDynamicAuroraChange: (Boolean) -> Unit,
    onAuroraSpeedChange: (Float) -> Unit,
    onAuroraCustomColorToggle: (Boolean) -> Unit,
    onAuroraColorSelect: (Int, Long) -> Unit,
    onWallpaperDimChange: (Float) -> Unit,
    onCardOpacityChange: (Float) -> Unit,
    onGlassBlurChange: (Float) -> Unit,
    onWallpaperBlurChange: (Boolean) -> Unit,
    onWallpaperBlurDpChange: (Float) -> Unit,
    onCardBlurChange: (Boolean) -> Unit,
    onCardBlurDpChange: (Float) -> Unit,
    onSubCardOpacityChange: (Float) -> Unit,
    onSubCardBlurDpChange: (Float) -> Unit,
    onHeroCardChange: (Boolean) -> Unit,
    onPickHeroMedia: () -> Unit,
    onClearHeroMedia: () -> Unit,
    onHeroCornerRadiusChange: (Float) -> Unit,
    onHeroWidthFractionChange: (Float) -> Unit,
    onHeroHeightDpChange: (Float) -> Unit,
    onTapEffectToggle: (Boolean) -> Unit,
    onTapEffectTextChange: (String) -> Unit,
    onPickTapImage: () -> Unit,
    onClearTapImage: () -> Unit,
    onConfettiToggle: (Boolean) -> Unit,
    onHapticToggle: (Boolean) -> Unit,
    onResetThemeDefaults: () -> Unit,
    onPickWallpaper: () -> Unit,
    onClearWallpaper: () -> Unit
) {
    val palette = LocalLuminaPalette.current
    val strings = LocalLuminaStrings.current
    val supportsMonet = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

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
                text = strings.themeSettingsTitle,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary
            )
        }

        // Appearance & Colors
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(strings.appearanceLabel, style = MaterialTheme.typography.labelLarge, color = palette.accent)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ThemeMode.entries.forEach { mode ->
                        LuminaGlassChip(
                            label = strings.themeLabel(mode),
                            selected = settings.themeMode == mode,
                            onClick = { onThemeChange(mode) }
                        )
                    }
                }

                Text(strings.languageLabel, style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AppLanguage.entries.forEach { lang ->
                        LuminaGlassChip(
                            label = strings.languageOptionLabel(lang),
                            selected = settings.language == lang,
                            onClick = { onLanguageChange(lang) }
                        )
                    }
                }

                Text(strings.transitionSectionLabel, style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PageTransitionStyle.entries.forEach { style ->
                        LuminaGlassChip(
                            label = strings.transitionLabel(style),
                            selected = settings.pageTransitionStyle == style,
                            onClick = { onTransitionStyleChange(style) }
                        )
                    }
                }
                LabeledSlider(
                    label = strings.transitionSpeedLabel,
                    valueText = "${String.format("%.1f", settings.pageTransitionSpeed)}x",
                    value = settings.pageTransitionSpeed,
                    range = 0.4f..2.5f,
                    onValueChange = onTransitionSpeedChange
                )

                GlassSwitchRow(
                    title = strings.pureBlackLabel,
                    subtitle = strings.pureBlackDesc,
                    checked = settings.pureBlackDark,
                    onCheckedChange = onPureBlackChange
                )

                GlassSwitchRow(
                    title = strings.monetLabel,
                    subtitle = if (supportsMonet) strings.monetDesc else strings.monetUnsupported,
                    checked = settings.monetEnabled && supportsMonet,
                    enabled = supportsMonet,
                    onCheckedChange = onMonetChange
                )

                GlassSwitchRow(
                    title = strings.customColorLabel,
                    subtitle = strings.customColorDesc,
                    checked = settings.customColorEnabled,
                    onCheckedChange = onCustomColorToggle
                )

                if (settings.customColorEnabled) {
                    val customSwatches = listOf(
                        0xFF6461F2L, 0xFF3482FFL, 0xFF00B4D8L, 0xFF2FC489L,
                        0xFFF2B54AL, 0xFFD03A64L, 0xFFFF6B6BL, 0xFF8B7BFFL
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        customSwatches.forEach { argb ->
                            val selected = settings.customColorArgb == argb
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color(argb))
                                    .border(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) Color.White else palette.borderSubtle,
                                        shape = CircleShape
                                    )
                                    .clickable { onCustomColorSelect(argb) },
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Icon(
                                        Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    // RGB Palette Sliders
                    val curArgb = settings.customColorArgb.toInt()
                    val rVal = (curArgb ushr 16) and 0xFF
                    val gVal = (curArgb ushr 8) and 0xFF
                    val bVal = curArgb and 0xFF
                    val hexStr = String.format("#%02X%02X%02X", rVal, gVal, bVal)

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(settings.customColorArgb))
                                .border(1.dp, palette.borderSubtle, RoundedCornerShape(8.dp))
                        )
                        Text(
                            text = "RGB  $hexStr",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                    }

                    LabeledSlider(
                        label = "R",
                        valueText = "$rVal",
                        value = rVal.toFloat(),
                        range = 0f..255f,
                        onValueChange = { nr ->
                            val newColor = (0xFF shl 24) or ((nr.roundToInt().coerceIn(0, 255)) shl 16) or (gVal shl 8) or bVal
                            onCustomColorSelect(newColor.toLong() and 0xFFFFFFFFL)
                        }
                    )
                    LabeledSlider(
                        label = "G",
                        valueText = "$gVal",
                        value = gVal.toFloat(),
                        range = 0f..255f,
                        onValueChange = { ng ->
                            val newColor = (0xFF shl 24) or (rVal shl 16) or ((ng.roundToInt().coerceIn(0, 255)) shl 8) or bVal
                            onCustomColorSelect(newColor.toLong() and 0xFFFFFFFFL)
                        }
                    )
                    LabeledSlider(
                        label = "B",
                        valueText = "$bVal",
                        value = bVal.toFloat(),
                        range = 0f..255f,
                        onValueChange = { nb ->
                            val newColor = (0xFF shl 24) or (rVal shl 16) or (gVal shl 8) or (nb.roundToInt().coerceIn(0, 255))
                            onCustomColorSelect(newColor.toLong() and 0xFFFFFFFFL)
                        }
                    )
                } else if (!settings.monetEnabled) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LuminaAccent.entries.forEach { accent ->
                            val swatch = when (accent) {
                                LuminaAccent.PRISM -> Color(0xFF6461F2)
                                LuminaAccent.CYAN -> Color(0xFF36C5E6)
                                LuminaAccent.EMERALD -> Color(0xFF2FC489)
                                LuminaAccent.AMBER -> Color(0xFFF2B54A)
                                LuminaAccent.ROSE -> Color(0xFFD03A64)
                                LuminaAccent.GRAPHITE -> Color(0xFF8A8FA0)
                            }
                            val selected = settings.accent == accent
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(if (selected) swatch.copy(alpha = 0.20f) else palette.surfaceSunken)
                                    .border(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) swatch else palette.borderSubtle,
                                        shape = RoundedCornerShape(50)
                                    )
                                    .clickable { onAccentChange(accent) }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(swatch)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(strings.accentLabel(accent), style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }

        // Backdrop, Live Wallpaper & Glass Material
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(strings.wallpaperSectionLabel, style = MaterialTheme.typography.labelLarge, color = palette.accent)

                GlassSwitchRow(
                    title = strings.liquidGlassLabel,
                    subtitle = strings.liquidGlassDesc,
                    checked = settings.liquidGlassEnabled,
                    onCheckedChange = onLiquidGlassChange
                )

                val auroraAllowed = settings.wallpaperPath == null
                GlassSwitchRow(
                    title = strings.dynamicAuroraLabel,
                    subtitle = strings.dynamicAuroraDesc,
                    checked = settings.dynamicAuroraEnabled && auroraAllowed,
                    enabled = auroraAllowed,
                    onCheckedChange = onDynamicAuroraChange
                )

                if (settings.dynamicAuroraEnabled && auroraAllowed) {
                    LabeledSlider(
                        label = strings.auroraSpeedLabel,
                        valueText = "${String.format("%.1f", settings.auroraSpeed)}x",
                        value = settings.auroraSpeed,
                        range = 0.2f..3.0f,
                        onValueChange = onAuroraSpeedChange
                    )

                    GlassSwitchRow(
                        title = strings.auroraCustomColorLabel,
                        subtitle = strings.auroraCustomColorDesc,
                        checked = settings.auroraCustomColorEnabled,
                        onCheckedChange = onAuroraCustomColorToggle
                    )

                    if (settings.auroraCustomColorEnabled) {
                        var selectedSlot by remember { mutableIntStateOf(1) }
                        val slotColors = listOf(
                            1 to settings.auroraColor1Argb,
                            2 to settings.auroraColor2Argb,
                            3 to settings.auroraColor3Argb
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            slotColors.forEach { (slot, argb) ->
                                val isSelected = selectedSlot == slot
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(if (isSelected) palette.accent.copy(alpha = 0.16f) else Color.Transparent)
                                        .border(
                                            width = if (isSelected) 1.5.dp else 1.dp,
                                            color = if (isSelected) palette.accent else palette.borderSubtle,
                                            shape = RoundedCornerShape(50)
                                        )
                                        .clickable { selectedSlot = slot }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clip(CircleShape)
                                            .background(Color(argb))
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("#$slot", style = MaterialTheme.typography.labelMedium, color = palette.textPrimary)
                                }
                            }
                        }

                        val activeArgb = when (selectedSlot) {
                            1 -> settings.auroraColor1Argb
                            2 -> settings.auroraColor2Argb
                            else -> settings.auroraColor3Argb
                        }.toInt()
                        val rA = (activeArgb ushr 16) and 0xFF
                        val gA = (activeArgb ushr 8) and 0xFF
                        val bA = activeArgb and 0xFF

                        val auroraSwatches = listOf(
                            0xFF6461F2L, 0xFF2FCBE6L, 0xFF2ED3A9L, 0xFFFF7F8FL,
                            0xFFF2C14EL, 0xFF8B7BFFL, 0xFF3482FFL, 0xFFD03A64L
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            auroraSwatches.forEach { swatchArgb ->
                                val isSel = (activeArgb.toLong() and 0xFFFFFFFFL) == swatchArgb
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(Color(swatchArgb))
                                        .border(
                                            width = if (isSel) 2.dp else 1.dp,
                                            color = if (isSel) Color.White else palette.borderSubtle,
                                            shape = CircleShape
                                        )
                                        .clickable { onAuroraColorSelect(selectedSlot, swatchArgb) }
                                )
                            }
                        }

                        LabeledSlider(
                            label = "R",
                            valueText = "$rA",
                            value = rA.toFloat(),
                            range = 0f..255f,
                            onValueChange = { nr ->
                                val c = (0xFF shl 24) or (nr.roundToInt().coerceIn(0, 255) shl 16) or (gA shl 8) or bA
                                onAuroraColorSelect(selectedSlot, c.toLong() and 0xFFFFFFFFL)
                            }
                        )
                        LabeledSlider(
                            label = "G",
                            valueText = "$gA",
                            value = gA.toFloat(),
                            range = 0f..255f,
                            onValueChange = { ng ->
                                val c = (0xFF shl 24) or (rA shl 16) or (ng.roundToInt().coerceIn(0, 255) shl 8) or bA
                                onAuroraColorSelect(selectedSlot, c.toLong() and 0xFFFFFFFFL)
                            }
                        )
                        LabeledSlider(
                            label = "B",
                            valueText = "$bA",
                            value = bA.toFloat(),
                            range = 0f..255f,
                            onValueChange = { nb ->
                                val c = (0xFF shl 24) or (rA shl 16) or (gA shl 8) or nb.roundToInt().coerceIn(0, 255)
                                onAuroraColorSelect(selectedSlot, c.toLong() and 0xFFFFFFFFL)
                            }
                        )
                    }
                }

                SettingsLinkCard(
                    title = strings.wallpaperLabel,
                    subtitle = if (settings.wallpaperPath != null) strings.wallpaperSetDesc else strings.wallpaperUnsetDesc,
                    icon = Icons.Rounded.Image,
                    onClick = onPickWallpaper
                )

                if (settings.wallpaperPath != null) {
                    SettingsLinkCard(
                        title = strings.clearWallpaperAction,
                        subtitle = strings.clearWallpaperDesc,
                        icon = Icons.Rounded.DeleteSweep,
                        onClick = onClearWallpaper
                    )
                }

                LabeledSlider(
                    label = strings.wallpaperDimLabel,
                    valueText = "${(settings.wallpaperDim * 100).roundToInt()}%",
                    value = settings.wallpaperDim,
                    range = 0f..0.85f,
                    onValueChange = onWallpaperDimChange
                )

                LabeledSlider(
                    label = strings.cardOpacityLabel,
                    valueText = "${(settings.cardOpacity * 100).roundToInt()}%",
                    value = settings.cardOpacity,
                    range = 0f..1.0f,
                    onValueChange = onCardOpacityChange
                )

                LabeledSlider(
                    label = strings.glassBlurLabel,
                    valueText = "${settings.glassBlurDp.roundToInt()} dp",
                    value = settings.glassBlurDp,
                    range = 0f..28f,
                    onValueChange = onGlassBlurChange
                )

                GlassSwitchRow(
                    title = strings.cardBlurLabel,
                    subtitle = strings.cardBlurDesc,
                    checked = settings.cardBlurEnabled,
                    onCheckedChange = onCardBlurChange
                )

                if (settings.cardBlurEnabled) {
                    LabeledSlider(
                        label = strings.cardBlurRadiusLabel,
                        valueText = "${settings.cardBlurDp.roundToInt()} dp",
                        value = settings.cardBlurDp,
                        range = 0f..32f,
                        onValueChange = onCardBlurDpChange
                    )
                }

                LabeledSlider(
                    label = strings.subCardOpacityLabel,
                    valueText = "${(settings.subCardOpacity * 100).roundToInt()}%",
                    value = settings.subCardOpacity,
                    range = 0f..1.0f,
                    onValueChange = onSubCardOpacityChange
                )

                LabeledSlider(
                    label = strings.subCardBlurLabel,
                    valueText = "${settings.subCardBlurDp.roundToInt()} dp",
                    value = settings.subCardBlurDp,
                    range = 0f..32f,
                    onValueChange = onSubCardBlurDpChange
                )

                GlassSwitchRow(
                    title = strings.wallpaperBlurLabel,
                    subtitle = strings.wallpaperBlurDesc,
                    checked = settings.wallpaperBlurEnabled,
                    onCheckedChange = onWallpaperBlurChange
                )

                if (settings.wallpaperBlurEnabled) {
                    LabeledSlider(
                        label = strings.wallpaperBlurRadiusLabel,
                        valueText = "${settings.wallpaperBlurDp.roundToInt()} dp",
                        value = settings.wallpaperBlurDp,
                        range = 0f..36f,
                        onValueChange = onWallpaperBlurDpChange
                    )
                }
            }
        }

        // Home Top Custom Hero Card
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(strings.heroSectionLabel, style = MaterialTheme.typography.labelLarge, color = palette.accent)

                GlassSwitchRow(
                    title = strings.heroEnableLabel,
                    subtitle = strings.heroEnableDesc,
                    checked = settings.heroCardEnabled,
                    onCheckedChange = onHeroCardChange
                )

                if (settings.heroCardEnabled) {
                    SettingsLinkCard(
                        title = strings.heroPickLabel,
                        subtitle = if (settings.heroMediaPath != null) strings.wallpaperSetDesc else strings.wallpaperUnsetDesc,
                        icon = Icons.Rounded.Image,
                        onClick = onPickHeroMedia
                    )

                    if (settings.heroMediaPath != null) {
                        SettingsLinkCard(
                            title = strings.heroClearLabel,
                            subtitle = strings.clearWallpaperDesc,
                            icon = Icons.Rounded.DeleteSweep,
                            onClick = onClearHeroMedia
                        )
                    }

                    LabeledSlider(
                        label = strings.heroCornerLabel,
                        valueText = "${settings.heroCornerRadiusDp.roundToInt()} dp",
                        value = settings.heroCornerRadiusDp,
                        range = 4f..48f,
                        onValueChange = onHeroCornerRadiusChange
                    )

                    LabeledSlider(
                        label = strings.heroWidthLabel,
                        valueText = "${(settings.heroWidthFraction * 100).roundToInt()}%",
                        value = settings.heroWidthFraction,
                        range = 0.45f..1.0f,
                        onValueChange = onHeroWidthFractionChange
                    )

                    LabeledSlider(
                        label = strings.heroHeightLabel,
                        valueText = "${settings.heroHeightDp.roundToInt()} dp",
                        value = settings.heroHeightDp,
                        range = 80f..320f,
                        onValueChange = onHeroHeightDpChange
                    )
                }
            }
        }

        // Global Tap Effects
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(strings.tapEffectSectionLabel, style = MaterialTheme.typography.labelLarge, color = palette.accent)

                GlassSwitchRow(
                    title = strings.confettiEnabledLabel,
                    subtitle = strings.confettiEnabledDesc,
                    checked = settings.confettiEnabled,
                    onCheckedChange = onConfettiToggle
                )

                GlassSwitchRow(
                    title = strings.hapticEnabledLabel,
                    subtitle = strings.hapticEnabledDesc,
                    checked = settings.hapticEnabled,
                    onCheckedChange = onHapticToggle
                )

                GlassSwitchRow(
                    title = strings.tapEffectEnableLabel,
                    subtitle = strings.tapEffectEnableDesc,
                    checked = settings.tapEffectEnabled,
                    onCheckedChange = onTapEffectToggle
                )

                if (settings.tapEffectEnabled) {
                    Text(strings.tapEffectPresetLabel, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                    val presets = listOf("✨", "🌸", "❄️", "⚡", "💎", "🔥", "🍀", "❤️", "Lumina.")
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        presets.forEach { item ->
                            val selected = settings.tapEffectImagePath == null && settings.tapEffectText == item
                            LuminaGlassChip(
                                label = item,
                                selected = selected,
                                onClick = {
                                    if (settings.tapEffectImagePath != null) onClearTapImage()
                                    onTapEffectTextChange(item)
                                }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = settings.tapEffectText,
                        onValueChange = {
                            if (settings.tapEffectImagePath != null) onClearTapImage()
                            onTapEffectTextChange(it)
                        },
                        label = { Text(strings.tapEffectCustomInputLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    SettingsLinkCard(
                        title = strings.tapEffectPickImageLabel,
                        subtitle = if (settings.tapEffectImagePath != null) strings.wallpaperSetDesc else strings.wallpaperUnsetDesc,
                        icon = Icons.Rounded.Image,
                        onClick = onPickTapImage
                    )

                    if (settings.tapEffectImagePath != null) {
                        SettingsLinkCard(
                            title = strings.tapEffectClearImageLabel,
                            subtitle = strings.clearWallpaperDesc,
                            icon = Icons.Rounded.DeleteSweep,
                            onClick = onClearTapImage
                        )
                    }
                }
            }
        }

        SettingsLinkCard(
            title = strings.resetToDefaultsLabel,
            subtitle = strings.resetToDefaultsDesc,
            icon = Icons.Rounded.DeleteSweep,
            onClick = onResetThemeDefaults
        )

        Spacer(Modifier.height(100.dp))
    }
}


