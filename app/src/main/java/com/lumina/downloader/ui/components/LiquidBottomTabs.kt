package com.lumina.downloader.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.lumina.downloader.ui.theme.LocalLuminaBackdrop
import com.lumina.downloader.ui.theme.LocalLuminaPalette
import com.lumina.downloader.ui.theme.LocalLuminaStrings
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Physics-driven Liquid Glass bottom navigation bar modeled after Kyant0's LiquidBottomTabs.
 *
 * Supports both tap and horizontal drag: a refracting, jelly-stretching glass droplet glides
 * across the tabs and magnifies the icons/labels underneath via [rememberCombinedBackdrop].
 */
@Composable
fun LiquidGlassBottomBar(
    currentTab: LuminaTab,
    activeCount: Int,
    onSelectTab: (LuminaTab) -> Unit,
    modifier: Modifier = Modifier,
    contentBackdrop: LayerBackdrop? = null
) {
    val palette = LocalLuminaPalette.current
    val strings = LocalLuminaStrings.current
    val outerBackdrop = contentBackdrop ?: LocalLuminaBackdrop.current
    val tabsBackdrop = rememberLayerBackdrop()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    val tabs = listOf(
        Triple(LuminaTab.DOWNLOADS, Icons.Rounded.Download, strings.tabDownloads),
        Triple(LuminaTab.HISTORY, Icons.Rounded.History, strings.tabHistory),
        Triple(LuminaTab.LOGS, Icons.Rounded.Terminal, strings.tabLogs),
        Triple(LuminaTab.SETTINGS, Icons.Rounded.Settings, strings.tabSettings)
    )

    val selectedIndex = LuminaTab.entries.indexOf(currentTab).coerceIn(0, tabs.lastIndex)
    val animatedIndex = remember { Animatable(selectedIndex.toFloat()) }
    var isDragging by remember { mutableStateOf(false) }

    LaunchedEffect(selectedIndex, isDragging) {
        if (!isDragging) {
            animatedIndex.animateTo(
                targetValue = selectedIndex.toFloat(),
                animationSpec = spring(
                    dampingRatio = 0.68f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
    }

    val delta = abs(animatedIndex.value - selectedIndex.toFloat())
    val isMoving = isDragging || delta > 0.03f
    val popScale by animateFloatAsState(
        targetValue = if (isMoving) 1.12f else 1.0f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "dropletPop"
    )
    val stretchX by animateFloatAsState(
        targetValue = if (isMoving) (1f + (delta.coerceAtMost(1.2f) * 0.14f)) else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "dropletStretchX"
    )
    val stretchY by animateFloatAsState(
        targetValue = if (isMoving) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "dropletStretchY"
    )
    val barJellyX by animateFloatAsState(
        targetValue = if (isMoving) 1.028f else 1.0f,
        animationSpec = spring(dampingRatio = 0.48f, stiffness = Spring.StiffnessMediumLow),
        label = "barJellyX"
    )
    val barJellyY by animateFloatAsState(
        targetValue = if (isMoving) 0.972f else 1.0f,
        animationSpec = spring(dampingRatio = 0.48f, stiffness = Spring.StiffnessMediumLow),
        label = "barJellyY"
    )

    val pillShape = RoundedCornerShape(32.dp)
    val containerBaseModifier = if (outerBackdrop != null && palette.liquidGlassEnabled) {
        Modifier
            .fillMaxWidth()
            .height(66.dp)
            .shadow(
                elevation = if (palette.isDark) 20.dp else 14.dp,
                shape = pillShape,
                ambientColor = palette.accentSolid.copy(alpha = 0.25f),
                spotColor = Color.Black.copy(alpha = 0.35f)
            )
            .drawBackdrop(
                backdrop = outerBackdrop,
                shape = { pillShape },
                effects = {
                    vibrancy()
                    if (palette.glassBlurDp > 0.5f) {
                        blur(palette.glassBlurDp.dp.toPx())
                    }
                    lens(
                        16.dp.toPx(),
                        32.dp.toPx(),
                        depthEffect = true
                    )
                },
                onDrawSurface = {
                    drawRect(
                        if (palette.isDark) Color(0xFF0E111A).copy(alpha = 0.28f)
                        else Color.White.copy(alpha = 0.34f)
                    )
                }
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = if (palette.isDark) 0.32f else 0.72f),
                        Color.White.copy(alpha = 0.08f)
                    )
                ),
                shape = pillShape
            )
    } else {
        Modifier
            .fillMaxWidth()
            .height(66.dp)
            .shadow(
                elevation = if (palette.isDark) 20.dp else 14.dp,
                shape = pillShape,
                ambientColor = palette.accentSolid.copy(alpha = 0.25f),
                spotColor = Color.Black.copy(alpha = 0.35f)
            )
            .clip(pillShape)
            .background(palette.glassSurface.copy(alpha = 0.90f))
            .border(1.dp, palette.borderDefault, pillShape)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 12.dp)
            .graphicsLayer {
                scaleX = barJellyX
                scaleY = barJellyY
            }
    ) {
        BoxWithConstraints(modifier = containerBaseModifier.padding(4.dp)) {
            val totalWidthPx = with(density) { maxWidth.toPx() }
            val tabWidthPx = totalWidthPx / tabs.size.toFloat()
            val tabWidthDp = maxWidth / tabs.size

            // 1. Underlying tabs layer (captured by tabsBackdrop so the floating lens magnifies them!)
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(tabsBackdrop)
                    .pointerInput(tabs.size) {
                        detectHorizontalDragGestures(
                            onDragStart = { offset ->
                                isDragging = true
                                val idx = (offset.x / tabWidthPx).coerceIn(0f, tabs.lastIndex.toFloat())
                                scope.launch { animatedIndex.snapTo(idx) }
                            },
                            onHorizontalDrag = { change, _ ->
                                change.consume()
                                val idx = (change.position.x / tabWidthPx).coerceIn(0f, tabs.lastIndex.toFloat())
                                scope.launch { animatedIndex.snapTo(idx) }
                            },
                            onDragEnd = {
                                val target = animatedIndex.value.roundToInt().coerceIn(0, tabs.lastIndex)
                                isDragging = false
                                onSelectTab(LuminaTab.entries[target])
                            },
                            onDragCancel = {
                                isDragging = false
                            }
                        )
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                tabs.forEachIndexed { idx, (tab, icon, label) ->
                    val selected = idx == selectedIndex
                    val tint = if (selected) palette.accent else palette.textSecondary
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onSelectTab(tab) },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = label,
                                    tint = tint,
                                    modifier = Modifier.size(21.dp)
                                )
                                if (tab == LuminaTab.DOWNLOADS && activeCount > 0) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(palette.accent)
                                    )
                                }
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = tint,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                            )
                        }
                    }
                }
            }

            // 2. Floating refracting Liquid Glass droplet lens
            val dropletShape = RoundedCornerShape(28.dp)
            val combinedBackdrop = if (outerBackdrop != null && palette.liquidGlassEnabled) {
                rememberCombinedBackdrop(outerBackdrop, tabsBackdrop)
            } else {
                null
            }

            val dropletModifier = if (combinedBackdrop != null) {
                Modifier
                    .offset { IntOffset((animatedIndex.value * tabWidthPx).roundToInt(), 0) }
                    .width(tabWidthDp)
                    .fillMaxHeight()
                    .graphicsLayer {
                        scaleX = popScale * stretchX
                        scaleY = popScale * stretchY
                    }
                    .drawBackdrop(
                        backdrop = combinedBackdrop,
                        shape = { dropletShape },
                        effects = {
                            if (isMoving) {
                                lens(
                                    16.dp.toPx(),
                                    32.dp.toPx(),
                                    depthEffect = true
                                )
                            } else {
                                vibrancy()
                                lens(
                                    8.dp.toPx(),
                                    14.dp.toPx(),
                                    depthEffect = true
                                )
                            }
                        },
                        onDrawSurface = {
                            val tintAlpha = if (isMoving) 0.06f else if (palette.isDark) 0.16f else 0.24f
                            drawRect(palette.accentSolid.copy(alpha = tintAlpha))
                        }
                    )
                    .border(
                        width = if (isMoving) 1.25.dp else 1.dp,
                        brush = Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = if (isMoving) 0.65f else 0.35f),
                                Color.White.copy(alpha = 0.08f)
                            )
                        ),
                        shape = dropletShape
                    )
            } else {
                Modifier
                    .offset { IntOffset((animatedIndex.value * tabWidthPx).roundToInt(), 0) }
                    .width(tabWidthDp)
                    .fillMaxHeight()
                    .graphicsLayer {
                        scaleX = popScale * stretchX
                        scaleY = popScale * stretchY
                    }
                    .clip(dropletShape)
                    .background(palette.accentSolid.copy(alpha = 0.16f))
                    .border(1.dp, palette.borderDefault, dropletShape)
            }

            Box(modifier = dropletModifier)
        }
    }
}
