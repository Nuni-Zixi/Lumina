package com.lumina.downloader.ui.theme

import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.graphics.drawable.AnimatedImageDrawable
import android.media.MediaPlayer
import android.os.Build
import android.view.Surface
import android.view.TextureView
import android.widget.ImageView
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.lumina.downloader.data.AppLanguage
import com.lumina.downloader.data.FileCategory
import com.lumina.downloader.data.LuminaAccent
import com.lumina.downloader.data.ThemeMode
import java.io.File
import kotlin.math.cos
import kotlin.math.sin

data class LuminaPalette(
    val isDark: Boolean,
    val pureBlackDark: Boolean,
    val liquidGlassEnabled: Boolean,
    val cardBlurEnabled: Boolean,
    val cardBlurDp: Float,
    val cardOpacity: Float,
    val subCardOpacity: Float,
    val subCardBlurDp: Float,
    val glassBlurDp: Float,
    val bgCanvas: Color,
    val surfaceSunken: Color,
    val surfaceBase: Color,
    val surfaceRaised: Color,
    val surfaceOverlay: Color,
    val glassSurface: Color,
    val glassHighlight: Color,
    val borderSubtle: Color,
    val borderDefault: Color,
    val borderStrong: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val accent: Color,
    val accentSolid: Color,
    val onAccentSolid: Color,
    val accentPartner: Color,
    val success: Color,
    val warning: Color,
    val danger: Color,
    val info: Color,
    val neutral: Color
)

object LuminaSpectrum {
    val Dark = listOf(
        Color(0xFF8B7BFF),
        Color(0xFF6A8CFF),
        Color(0xFF46A8FF),
        Color(0xFF2FCBE6),
        Color(0xFF2ED3A9),
        Color(0xFF7AD66A),
        Color(0xFFF2C14E),
        Color(0xFFFF7F8F)
    )

    val Light = listOf(
        Color(0xFF5E4CE6),
        Color(0xFF3E63DD),
        Color(0xFF1D7FD8),
        Color(0xFF0A8FA8),
        Color(0xFF0E9F77),
        Color(0xFF439A38),
        Color(0xFFC68A12),
        Color(0xFFD6455D)
    )

    fun colorForConnection(index: Int, isDark: Boolean): Color {
        val list = if (isDark) Dark else Light
        return list[((index % list.size) + list.size) % list.size]
    }
}

fun categoryTint(category: FileCategory): Color = when (category) {
    FileCategory.VIDEO -> Color(0xFF8B7BFF)
    FileCategory.AUDIO -> Color(0xFF2ED3A9)
    FileCategory.IMAGE -> Color(0xFFFF7F8F)
    FileCategory.ARCHIVE -> Color(0xFFF2C14E)
    FileCategory.DOCUMENT -> Color(0xFF46A8FF)
    FileCategory.PROGRAM -> Color(0xFF2FCBE6)
    FileCategory.OTHER, FileCategory.ALL -> Color(0xFF8A8FA0)
}

private fun accentTokens(accent: LuminaAccent, isDark: Boolean): Triple<Color, Color, Color> {
    return if (isDark) {
        when (accent) {
            LuminaAccent.PRISM -> Triple(Color(0xFF8E8CFF), Color(0xFF6461F2), Color.White)
            LuminaAccent.CYAN -> Triple(Color(0xFF4FD3EE), Color(0xFF36C5E6), Color(0xFF03141B))
            LuminaAccent.EMERALD -> Triple(Color(0xFF46D99C), Color(0xFF2FC489), Color(0xFF04150E))
            LuminaAccent.AMBER -> Triple(Color(0xFFF5BD55), Color(0xFFF2B54A), Color(0xFF1A1203))
            LuminaAccent.ROSE -> Triple(Color(0xFFFF8AA5), Color(0xFFD03A64), Color.White)
            LuminaAccent.GRAPHITE -> Triple(Color(0xFFD6D9E2), Color(0xFFE6E8EE), Color(0xFF111318))
        }
    } else {
        when (accent) {
            LuminaAccent.PRISM -> Triple(Color(0xFF4F4BE0), Color(0xFF5653EA), Color.White)
            LuminaAccent.CYAN -> Triple(Color(0xFF0A7899), Color(0xFF0B7FA0), Color.White)
            LuminaAccent.EMERALD -> Triple(Color(0xFF087F53), Color(0xFF087F53), Color.White)
            LuminaAccent.AMBER -> Triple(Color(0xFFA35F00), Color(0xFFA86200), Color.White)
            LuminaAccent.ROSE -> Triple(Color(0xFFC42D58), Color(0xFFCF3760), Color.White)
            LuminaAccent.GRAPHITE -> Triple(Color(0xFF2B2F38), Color(0xFF1F2229), Color.White)
        }
    }
}

fun buildLuminaPalette(
    isDark: Boolean,
    pureBlackDark: Boolean = false,
    customColorEnabled: Boolean = false,
    customColorArgb: Long = 0xFF6461F2L,
    liquidGlassEnabled: Boolean = true,
    cardBlurEnabled: Boolean = true,
    cardBlurDp: Float = 12f,
    cardOpacity: Float = 0.56f,
    subCardOpacity: Float = 0.35f,
    subCardBlurDp: Float = 10f,
    glassBlurDp: Float = 18f,
    accent: LuminaAccent,
    monetScheme: ColorScheme? = null
): LuminaPalette {
    val (fallbackAccent, fallbackSolid, fallbackOnSolid) = accentTokens(accent, isDark)
    val fallbackPartner = when (accent) {
        LuminaAccent.PRISM -> Color(0xFF46A8FF)
        LuminaAccent.CYAN -> Color(0xFF6A8CFF)
        LuminaAccent.EMERALD -> Color(0xFF2FCBE6)
        LuminaAccent.AMBER -> Color(0xFFFF7F8F)
        LuminaAccent.ROSE -> Color(0xFF8E8CFF)
        LuminaAccent.GRAPHITE -> Color(0xFF8A8FA0)
    }

    val customColor = if (customColorEnabled) Color(customColorArgb) else null
    val accentText = customColor ?: monetScheme?.primary ?: fallbackAccent
    val accentSolid = customColor ?: monetScheme?.primary ?: fallbackSolid
    val onAccentSolid = if (customColor != null) Color.White else monetScheme?.onPrimary ?: fallbackOnSolid
    val partner = monetScheme?.tertiary ?: fallbackPartner

    return if (isDark) {
        val bg = if (pureBlackDark) Color(0xFF000000) else monetScheme?.background ?: Color(0xFF07080B)
        val raised = if (pureBlackDark) Color(0xFF0E0E10) else monetScheme?.surfaceContainerHigh ?: Color(0xFF14151C)
        val glass = if (pureBlackDark) Color(0xCC0D0D10) else (monetScheme?.surfaceContainer ?: Color(0xFF14161F)).copy(alpha = 0.72f)
        LuminaPalette(
            isDark = true,
            pureBlackDark = pureBlackDark,
            liquidGlassEnabled = liquidGlassEnabled,
            cardBlurEnabled = cardBlurEnabled,
            cardBlurDp = cardBlurDp,
            cardOpacity = cardOpacity,
            subCardOpacity = subCardOpacity,
            subCardBlurDp = subCardBlurDp,
            glassBlurDp = glassBlurDp,
            bgCanvas = bg,
            surfaceSunken = if (pureBlackDark) Color(0xFF060608) else monetScheme?.surfaceContainerLowest ?: Color(0xFF090A0E),
            surfaceBase = bg,
            surfaceRaised = raised,
            surfaceOverlay = if (pureBlackDark) Color(0xFF161618) else monetScheme?.surfaceContainerHighest ?: Color(0xFF1A1B23),
            glassSurface = glass,
            glassHighlight = Color(0x1FFFFFFF),
            borderSubtle = Color(0x0FFFFFFF),
            borderDefault = Color(0x1AFFFFFF),
            borderStrong = Color(0x29FFFFFF),
            textPrimary = monetScheme?.onSurface ?: Color(0xFFECEEF4),
            textSecondary = monetScheme?.onSurfaceVariant ?: Color(0xFFA3A7B5),
            textTertiary = (monetScheme?.onSurfaceVariant ?: Color(0xFF888DA1)).copy(alpha = 0.82f),
            accent = accentText,
            accentSolid = accentSolid,
            onAccentSolid = onAccentSolid,
            accentPartner = partner,
            success = Color(0xFF3DD68C),
            warning = Color(0xFFF5B544),
            danger = Color(0xFFFF6B6B),
            info = Color(0xFF5CC8F0),
            neutral = Color(0xFF8A8FA0)
        )
    } else {
        LuminaPalette(
            isDark = false,
            pureBlackDark = false,
            liquidGlassEnabled = liquidGlassEnabled,
            cardBlurEnabled = cardBlurEnabled,
            cardBlurDp = cardBlurDp,
            cardOpacity = cardOpacity,
            subCardOpacity = subCardOpacity,
            subCardBlurDp = subCardBlurDp,
            glassBlurDp = glassBlurDp,
            bgCanvas = monetScheme?.background ?: Color(0xFFE6E8EE),
            surfaceSunken = monetScheme?.surfaceContainerLow ?: Color(0xFFF0F1F5),
            surfaceBase = monetScheme?.surface ?: Color(0xFFFBFBFD),
            surfaceRaised = monetScheme?.surfaceContainerLowest ?: Color(0xFFFFFFFF),
            surfaceOverlay = Color(0xFFFFFFFF),
            glassSurface = (monetScheme?.surface ?: Color(0xFFFFFFFF)).copy(alpha = 0.84f),
            glassHighlight = Color(0x80FFFFFF),
            borderSubtle = Color(0x0F0F172A),
            borderDefault = Color(0x1A0F172A),
            borderStrong = Color(0x2B0F172A),
            textPrimary = monetScheme?.onSurface ?: Color(0xFF111318),
            textSecondary = monetScheme?.onSurfaceVariant ?: Color(0xFF4A4F5C),
            textTertiary = (monetScheme?.onSurfaceVariant ?: Color(0xFF5E6373)).copy(alpha = 0.85f),
            accent = accentText,
            accentSolid = accentSolid,
            onAccentSolid = onAccentSolid,
            accentPartner = partner,
            success = Color(0xFF0A7D50),
            warning = Color(0xFF9A5800),
            danger = Color(0xFFC42F35),
            info = Color(0xFF0A70A0),
            neutral = Color(0xFF646979)
        )
    }
}

val LocalLuminaPalette = staticCompositionLocalOf {
    buildLuminaPalette(isDark = true, accent = LuminaAccent.PRISM)
}

val LocalLuminaBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }

@Composable
fun LuminaTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    pureBlackDark: Boolean = false,
    customColorEnabled: Boolean = false,
    customColorArgb: Long = 0xFF6461F2L,
    liquidGlassEnabled: Boolean = true,
    cardBlurEnabled: Boolean = true,
    cardBlurDp: Float = 12f,
    cardOpacity: Float = 0.56f,
    subCardOpacity: Float = 0.35f,
    subCardBlurDp: Float = 10f,
    glassBlurDp: Float = 18f,
    accent: LuminaAccent = LuminaAccent.PRISM,
    monetEnabled: Boolean = false,
    language: AppLanguage = AppLanguage.SYSTEM,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }

    val context = LocalContext.current
    val monetScheme = if (monetEnabled && !customColorEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        null
    }

    val palette = buildLuminaPalette(
        isDark = isDark,
        pureBlackDark = pureBlackDark,
        customColorEnabled = customColorEnabled,
        customColorArgb = customColorArgb,
        liquidGlassEnabled = liquidGlassEnabled,
        cardBlurEnabled = cardBlurEnabled,
        cardBlurDp = cardBlurDp,
        cardOpacity = cardOpacity,
        subCardOpacity = subCardOpacity,
        subCardBlurDp = subCardBlurDp,
        glassBlurDp = glassBlurDp,
        accent = accent,
        monetScheme = monetScheme
    )
    val strings = resolveStrings(language)

    val colorScheme = monetScheme ?: if (isDark) {
        darkColorScheme(
            primary = palette.accent,
            secondary = palette.accentPartner,
            background = palette.bgCanvas,
            surface = palette.surfaceRaised,
            surfaceVariant = palette.surfaceSunken,
            onPrimary = palette.onAccentSolid,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary,
            onSurfaceVariant = palette.textSecondary,
            error = palette.danger
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            secondary = palette.accentPartner,
            background = palette.bgCanvas,
            surface = palette.surfaceRaised,
            surfaceVariant = palette.surfaceSunken,
            onPrimary = palette.onAccentSolid,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary,
            onSurfaceVariant = palette.textSecondary,
            error = palette.danger
        )
    }

    CompositionLocalProvider(
        LocalLuminaPalette provides palette,
        LocalLuminaStrings provides strings
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content
        )
    }
}

/**
 * Obsidian Glass background canvas with subtle accent-tinted ambient light pools.
 */
@Composable
fun ObsidianCanvas(
    wallpaperPath: String? = null,
    wallpaperIsVideo: Boolean = false,
    dynamicAuroraEnabled: Boolean = true,
    auroraSpeed: Float = 1.0f,
    auroraCustomColorEnabled: Boolean = false,
    auroraColor1Argb: Long = 0xFF6461F2L,
    auroraColor2Argb: Long = 0xFF2FCBE6L,
    auroraColor3Argb: Long = 0xFF8B7BFFL,
    wallpaperDim: Float = 0f,
    wallpaperBlurEnabled: Boolean = false,
    wallpaperBlurDp: Float = 12f,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val palette = LocalLuminaPalette.current
    val backdrop = rememberLayerBackdrop()
    val hasWallpaper = remember(wallpaperPath) { wallpaperPath != null && File(wallpaperPath).exists() }

    val activeAurora = dynamicAuroraEnabled && !hasWallpaper
    val auroraPhaseState = if (activeAurora) {
        val durationMs = (10_000f / auroraSpeed.coerceIn(0.2f, 3.0f)).toInt().coerceIn(2500, 50000)
        rememberInfiniteTransition(label = "aurora").animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * Math.PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = durationMs, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "auroraPhase"
        )
    } else {
        remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(backdrop)
        ) {
            if (hasWallpaper) {
                val blurMod = if (wallpaperBlurEnabled && wallpaperBlurDp > 0f) {
                    Modifier.fillMaxSize().blur(wallpaperBlurDp.dp)
                } else {
                    Modifier.fillMaxSize()
                }
                Box(modifier = blurMod) {
                    MediaWallpaperBox(
                        path = wallpaperPath!!,
                        isVideo = wallpaperIsVideo,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            Canvas(modifier = Modifier.fillMaxSize()) {
                if (!hasWallpaper) {
                    drawRect(color = palette.bgCanvas)
                } else {
                    // Explicit darkness dim overlay on top of wallpaper
                    drawRect(color = Color.Black.copy(alpha = wallpaperDim))
                }

                // In AMOLED Pure Black without wallpaper & without aurora, keep #000000 pure black
                val showAuroraOrPools = !palette.pureBlackDark || hasWallpaper || dynamicAuroraEnabled
                if (showAuroraOrPools && (!hasWallpaper || dynamicAuroraEnabled)) {
                    val auroraPhase = auroraPhaseState.value
                    val c1x = if (activeAurora) size.width * (0.28f + 0.24f * cos(auroraPhase)) else size.width * 0.15f
                    val c1y = if (activeAurora) size.height * (0.20f + 0.14f * sin(auroraPhase)) else size.height * 0.08f
                    val c2x = if (activeAurora) size.width * (0.72f + 0.24f * sin(auroraPhase)) else size.width * 0.88f
                    val c2y = if (activeAurora) size.height * (0.72f + 0.16f * cos(auroraPhase)) else size.height * 0.85f
                    val c3x = size.width * (0.50f + 0.26f * cos(2f * auroraPhase + 1.5f))
                    val c3y = size.height * (0.48f + 0.18f * sin(2f * auroraPhase + 1.5f))

                    val alpha1 = if (activeAurora) 0.52f else if (palette.isDark) 0.22f else 0.15f
                    val alpha2 = if (activeAurora) 0.42f else if (palette.isDark) 0.16f else 0.12f

                    val pool1 = if (auroraCustomColorEnabled) Color(auroraColor1Argb) else palette.accentSolid
                    val pool2 = if (auroraCustomColorEnabled) Color(auroraColor2Argb) else palette.accentPartner
                    val pool3 = if (auroraCustomColorEnabled) Color(auroraColor3Argb) else Color(0xFF2ED3A9)

                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(pool1.copy(alpha = alpha1), Color.Transparent),
                            center = Offset(c1x, c1y),
                            radius = size.maxDimension * 0.65f
                        ),
                        radius = size.maxDimension * 0.65f,
                        center = Offset(c1x, c1y)
                    )

                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(pool2.copy(alpha = alpha2), Color.Transparent),
                            center = Offset(c2x, c2y),
                            radius = size.maxDimension * 0.60f
                        ),
                        radius = size.maxDimension * 0.60f,
                        center = Offset(c2x, c2y)
                    )

                    if (activeAurora) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(pool3.copy(alpha = 0.28f), Color.Transparent),
                                center = Offset(c3x, c3y),
                                radius = size.maxDimension * 0.50f
                            ),
                            radius = size.maxDimension * 0.50f,
                            center = Offset(c3x, c3y)
                        )
                    }
                }
            }
        }
        CompositionLocalProvider(LocalLuminaBackdrop provides backdrop) {
            content()
        }
    }
}

@Composable
fun MediaWallpaperBox(
    path: String,
    isVideo: Boolean,
    modifier: Modifier = Modifier
) {
    val isAnimatedImage = !isVideo && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
        (path.endsWith(".gif", true) || path.endsWith(".webp", true))

    val bitmap by androidx.compose.runtime.produceState<androidx.compose.ui.graphics.ImageBitmap?>(
        initialValue = null,
        key1 = path,
        key2 = isVideo,
        key3 = isAnimatedImage
    ) {
        value = if (!isVideo && !isAnimatedImage) {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                decodeSampledBitmap(path, maxDimPx = 1920)?.asImageBitmap()
            }
        } else {
            null
        }
    }

    when {
        isVideo -> VideoWallpaperSurface(path = path, modifier = modifier)
        isAnimatedImage && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P ->
            AnimatedImageWallpaper(path = path, modifier = modifier)
        bitmap != null -> bitmap?.let { bmp ->
            Image(
                bitmap = bmp,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = modifier
            )
        }
    }
}

@Composable
private fun AnimatedImageWallpaper(path: String, modifier: Modifier = Modifier) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            ImageView(ctx).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
            }
        },
        update = { view ->
            if (view.tag == path) return@AndroidView
            view.tag = path
            runCatching {
                val source = ImageDecoder.createSource(File(path))
                val drawable = ImageDecoder.decodeDrawable(source)
                view.setImageDrawable(drawable)
                if (drawable is AnimatedImageDrawable) {
                    drawable.start()
                }
            }
        }
    )
}

private fun decodeSampledBitmap(path: String, maxDimPx: Int): android.graphics.Bitmap? = runCatching {
    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, opts)
    var sample = 1
    while ((opts.outWidth / sample) > maxDimPx || (opts.outHeight / sample) > maxDimPx) {
        sample *= 2
    }
    val decodeOpts = BitmapFactory.Options().apply {
        inSampleSize = sample
        inPreferredConfig = android.graphics.Bitmap.Config.RGB_565
    }
    BitmapFactory.decodeFile(path, decodeOpts)
}.getOrNull()

@Composable
private fun VideoWallpaperSurface(path: String, modifier: Modifier = Modifier) {
    val playerHolder = remember(path) { arrayOfNulls<MediaPlayer>(1) }
    val surfaceHolder = remember(path) { arrayOfNulls<Surface>(1) }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner, path) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_PAUSE -> runCatching {
                    playerHolder[0]?.takeIf { it.isPlaying }?.pause()
                }
                androidx.lifecycle.Lifecycle.Event.ON_RESUME -> runCatching {
                    playerHolder[0]?.takeIf { !it.isPlaying }?.start()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            runCatching {
                playerHolder[0]?.stop()
                playerHolder[0]?.release()
                playerHolder[0] = null
            }
            runCatching {
                surfaceHolder[0]?.release()
                surfaceHolder[0] = null
            }
        }
    }

    androidx.compose.runtime.key(path) {
        AndroidView(
            modifier = modifier,
            factory = { ctx ->
                TextureView(ctx).apply {
                    isOpaque = true
                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                        private var videoW = 0
                        private var videoH = 0

                        private fun applyCenterCropTransform(viewW: Int, viewH: Int) {
                            if (viewW <= 0 || viewH <= 0 || videoW <= 0 || videoH <= 0) return
                            val sx = viewW.toFloat() / videoW.toFloat()
                            val sy = viewH.toFloat() / videoH.toFloat()
                            val scale = maxOf(sx, sy)
                            val scaledW = videoW * scale
                            val scaledH = videoH * scale
                            val dx = (viewW - scaledW) / 2f
                            val dy = (viewH - scaledH) / 2f
                            val matrix = Matrix().apply {
                                setScale(scaledW / viewW.toFloat(), scaledH / viewH.toFloat())
                                postTranslate(dx, dy)
                            }
                            setTransform(matrix)
                        }

                        override fun onSurfaceTextureAvailable(st: SurfaceTexture, width: Int, height: Int) {
                            runCatching {
                                val surf = Surface(st).also { s ->
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                        // 0f clears any video-fps hint so SurfaceFlinger keeps 120Hz/144Hz UI refresh rate
                                        s.setFrameRate(0f, Surface.FRAME_RATE_COMPATIBILITY_DEFAULT)
                                    }
                                    surfaceHolder[0] = s
                                }
                                val mp = MediaPlayer().apply {
                                    setDataSource(path)
                                    setSurface(surf)
                                    isLooping = true
                                    setVolume(0f, 0f)
                                    setOnVideoSizeChangedListener { _, vw, vh ->
                                        videoW = vw
                                        videoH = vh
                                        applyCenterCropTransform(width, height)
                                    }
                                    prepareAsync()
                                    setOnPreparedListener { it.start() }
                                }
                                playerHolder[0] = mp
                            }
                        }

                        override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) {
                            applyCenterCropTransform(w, h)
                        }

                        override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                            runCatching {
                                playerHolder[0]?.release()
                                playerHolder[0] = null
                            }
                            runCatching {
                                surfaceHolder[0]?.release()
                                surfaceHolder[0] = null
                            }
                            return true
                        }

                        override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
                    }
                }
            }
        )
    }
}

@Composable
fun LuminaDefaultHeroBanner(modifier: Modifier = Modifier) {
    val infinite = rememberInfiniteTransition(label = "luminaHeroBanner")
    val dashPhase by infinite.animateFloat(
        initialValue = 48f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "auroraFlow"
    )
    val starBob by infinite.animateFloat(
        initialValue = 0f,
        targetValue = -7f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200),
            repeatMode = RepeatMode.Reverse
        ),
        label = "starBob"
    )
    val twinkle by infinite.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800),
            repeatMode = RepeatMode.Reverse
        ),
        label = "twinkle"
    )

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Cosmic obsidian twilight background + nebula glows
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFF050711), Color(0xFF0D1229), Color(0xFF071324)),
                    start = Offset.Zero,
                    end = Offset(w, h)
                )
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x558B5CF6), Color.Transparent),
                    center = Offset(w * 0.22f, h * 0.45f),
                    radius = w * 0.44f
                ),
                center = Offset(w * 0.22f, h * 0.45f),
                radius = w * 0.44f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x4522D3EE), Color.Transparent),
                    center = Offset(w * 0.78f, h * 0.36f),
                    radius = w * 0.42f
                ),
                center = Offset(w * 0.78f, h * 0.36f),
                radius = w * 0.42f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x33F472B6), Color.Transparent),
                    center = Offset(w * 0.56f, h * 0.85f),
                    radius = w * 0.35f
                ),
                center = Offset(w * 0.56f, h * 0.85f),
                radius = w * 0.35f
            )

            // Flowing aurora light ribbons (kept low so they frame below the title)
            val ribbon1 = Path().apply {
                moveTo(0f, h * 0.82f)
                cubicTo(w * 0.28f, h * 0.64f, w * 0.62f, h * 0.86f, w, h * 0.68f)
            }
            drawPath(
                path = ribbon1,
                brush = Brush.horizontalGradient(
                    listOf(Color.Transparent, Color(0xCC38BDF8), Color(0xDDA78BFA), Color.Transparent)
                ),
                style = Stroke(
                    width = 2.2.dp.toPx(),
                    cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(28f, 16f), phase = dashPhase)
                )
            )
            val ribbon2 = Path().apply {
                moveTo(0f, h * 0.92f)
                cubicTo(w * 0.34f, h * 0.96f, w * 0.66f, h * 0.74f, w, h * 0.86f)
            }
            drawPath(
                path = ribbon2,
                brush = Brush.horizontalGradient(
                    listOf(Color.Transparent, Color(0xB3F472B6), Color(0xCC38BDF8), Color.Transparent)
                ),
                style = Stroke(
                    width = 1.8.dp.toPx(),
                    cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(20f, 14f), phase = -dashPhase * 0.85f)
                )
            )

            // Subtle twinkling starfield
            val stars = listOf(
                Offset(w * 0.10f, h * 0.22f) to 1.6f,
                Offset(w * 0.38f, h * 0.16f) to 1.8f,
                Offset(w * 0.52f, h * 0.84f) to 1.4f,
                Offset(w * 0.76f, h * 0.18f) to 1.6f,
                Offset(w * 0.92f, h * 0.82f) to 1.7f
            )
            stars.forEachIndexed { idx, (pos, r) ->
                val a = if (idx % 2 == 0) twinkle else (1.15f - twinkle).coerceIn(0.2f, 0.95f)
                drawCircle(color = Color(0xFFE0F2FE).copy(alpha = a), radius = r.dp.toPx(), center = pos)
            }

            // Radiant 4-point Lumina star emblem (positioned cleanly in the left third)
            val cx = w * 0.17f
            val cy = h * 0.48f + starBob
            val rOuter = minOf(w, h) * 0.25f
            val cCurve = rOuter * 0.16f
            val starPath = Path().apply {
                moveTo(cx, cy - rOuter)
                cubicTo(cx + cCurve, cy - cCurve, cx + cCurve, cy - cCurve, cx + rOuter, cy)
                cubicTo(cx + cCurve, cy + cCurve, cx + cCurve, cy + cCurve, cx, cy + rOuter)
                cubicTo(cx - cCurve, cy + cCurve, cx - cCurve, cy + cCurve, cx - rOuter, cy)
                cubicTo(cx - cCurve, cy - cCurve, cx - cCurve, cy - cCurve, cx, cy - rOuter)
                close()
            }
            drawPath(
                path = starPath,
                brush = Brush.linearGradient(
                    colors = listOf(Color.White, Color(0xFF7DD3FC), Color(0xFFA78BFA), Color(0xFFF472B6)),
                    start = Offset(cx - rOuter, cy - rOuter),
                    end = Offset(cx + rOuter, cy + rOuter)
                )
            )
            val rInner = rOuter * 0.44f
            val cInner = rInner * 0.16f
            val innerPath = Path().apply {
                moveTo(cx, cy - rInner)
                cubicTo(cx + cInner, cy - cInner, cx + cInner, cy - cInner, cx + rInner, cy)
                cubicTo(cx + cInner, cy + cInner, cx + cInner, cy + cInner, cx, cy + rInner)
                cubicTo(cx - cInner, cy + cInner, cx - cInner, cy + cInner, cx - rInner, cy)
                cubicTo(cx - cInner, cy - cInner, cx - cInner, cy - cInner, cx, cy - rInner)
                close()
            }
            drawPath(path = innerPath, color = Color.White.copy(alpha = 0.94f))

            // Companion mini-sparkles synced with GitHub README hero banner
            fun drawMiniSparkle(mx: Float, my: Float, mr: Float, color: Color) {
                val mc = mr * 0.18f
                val p = Path().apply {
                    moveTo(mx, my - mr)
                    cubicTo(mx + mc, my - mc, mx + mc, my - mc, mx + mr, my)
                    cubicTo(mx + mc, my + mc, mx + mc, my + mc, mx, my + mr)
                    cubicTo(mx - mc, my + mc, mx - mc, my + mc, mx - mr, my)
                    cubicTo(mx - mc, my - mc, mx - mc, my - mc, mx, my - mr)
                    close()
                }
                drawPath(path = p, color = color)
            }
            drawMiniSparkle(
                mx = cx + rOuter * 0.72f,
                my = cy - rOuter * 0.56f,
                mr = rOuter * 0.22f,
                color = Color(0xFFBAE6FD).copy(alpha = twinkle)
            )
            drawMiniSparkle(
                mx = cx - rOuter * 0.68f,
                my = cy + rOuter * 0.52f,
                mr = rOuter * 0.16f,
                color = Color(0xFFF9A8D4).copy(alpha = (1.15f - twinkle).coerceIn(0.25f, 0.95f))
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(start = 108.dp, end = 18.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = "Lumina",
                color = Color(0xFFF8FAFC),
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1
            )
            Text(
                text = "Where starlight drifts beneath a silver moon,",
                color = Color(0xFFE2E8F0),
                fontSize = 11.5.sp,
                fontFamily = FontFamily.Serif,
                fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
            Text(
                text = "A quiet lumen flows in endless gleam.",
                color = Color(0xFF93C5FD),
                fontSize = 11.sp,
                fontFamily = FontFamily.Serif,
                fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
        }
    }
}
