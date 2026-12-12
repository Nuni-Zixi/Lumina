package com.lumina.downloader.ui.components

import android.graphics.BitmapFactory
import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.lumina.downloader.ui.theme.LocalLuminaPalette
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import java.io.File
import kotlin.math.roundToInt
import kotlin.random.Random

private data class TapParticle(
    val id: Long,
    val startX: Float,
    val startY: Float,
    val vx: Float,
    val vy: Float,
    val rotSpeed: Float,
    val initRot: Float,
    val scale: Float,
    val createdAtNs: Long
)

private const val PARTICLE_LIFETIME_SEC = 0.95f
private const val GRAVITY_PX_PER_SEC2 = 980f

@Composable
fun GlobalTapEffectHost(
    enabled: Boolean,
    text: String,
    imagePath: String?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val palette = LocalLuminaPalette.current
    val density = LocalDensity.current
    val particles = remember { mutableStateListOf<TapParticle>() }
    var frameClockNs by remember { mutableLongStateOf(0L) }
    var nextId by remember { mutableLongStateOf(1L) }

    val customBitmap: ImageBitmap? = remember(imagePath) {
        if (imagePath.isNullOrBlank()) null
        else runCatching {
            val file = File(imagePath)
            if (file.exists()) BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap() else null
        }.getOrNull()
    }

    val textPaint = remember(palette.textPrimary, density) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = with(density) { 24.dp.toPx() }
            color = palette.textPrimary.toArgb()
        }
    }

    // Drive animation smoothly whenever particles exist, without restarting on each tap
    LaunchedEffect(enabled) {
        if (!enabled) {
            particles.clear()
            return@LaunchedEffect
        }
        snapshotFlow { particles.isNotEmpty() }.collectLatest { hasParticles ->
            if (!hasParticles) return@collectLatest
            while (isActive && particles.isNotEmpty()) {
                withFrameNanos {
                    val now = System.nanoTime()
                    frameClockNs = now
                    particles.removeAll { (now - it.createdAtNs) / 1_000_000_000f >= PARTICLE_LIFETIME_SEC }
                }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val now = System.nanoTime()
                        var spawned = false
                        event.changes.forEach { change ->
                            if (change.changedToDownIgnoreConsumed()) {
                                val pos = change.position
                                repeat(6) {
                                    val vx = (Random.nextFloat() - 0.5f) * 340f
                                    val vy = -200f - Random.nextFloat() * 240f
                                    particles.add(
                                        TapParticle(
                                            id = nextId++,
                                            startX = pos.x,
                                            startY = pos.y,
                                            vx = vx,
                                            vy = vy,
                                            rotSpeed = (Random.nextFloat() - 0.5f) * 260f,
                                            initRot = (Random.nextFloat() - 0.5f) * 40f,
                                            scale = 0.75f + Random.nextFloat() * 0.55f,
                                            createdAtNs = now
                                        )
                                    )
                                }
                                spawned = true
                            }
                        }
                        if (spawned) {
                            frameClockNs = now
                            if (particles.size > 90) {
                                particles.removeRange(0, particles.size - 90)
                            }
                        }
                    }
                }
            }
    ) {
        content()

        if (enabled) {
            val renderText = text.ifBlank { "✨" }
            val imgBaseSizePx = with(density) { 32.dp.toPx() }

            Canvas(modifier = Modifier.fillMaxSize()) {
                if (particles.isEmpty()) return@Canvas
                val now = frameClockNs.takeIf { it > 0L } ?: System.nanoTime()
                particles.forEach { p ->
                    val t = ((now - p.createdAtNs) / 1_000_000_000f).coerceIn(0f, PARTICLE_LIFETIME_SEC)
                    val progress = t / PARTICLE_LIFETIME_SEC
                    val alpha = (1f - progress * progress).coerceIn(0f, 1f)
                    val x = p.startX + p.vx * t
                    val y = p.startY + p.vy * t + 0.5f * GRAVITY_PX_PER_SEC2 * t * t
                    val angle = p.initRot + p.rotSpeed * t

                    if (customBitmap != null) {
                        val sizePx = (imgBaseSizePx * p.scale).roundToInt().coerceAtLeast(1)
                        withTransform({
                            translate(left = x, top = y)
                            rotate(degrees = angle, pivot = Offset.Zero)
                        }) {
                            drawImage(
                                image = customBitmap,
                                dstOffset = IntOffset(-sizePx / 2, -sizePx / 2),
                                dstSize = IntSize(sizePx, sizePx),
                                alpha = alpha
                            )
                        }
                    } else {
                        withTransform({
                            translate(left = x, top = y)
                            rotate(degrees = angle, pivot = Offset.Zero)
                            scale(scaleX = p.scale, scaleY = p.scale, pivot = Offset.Zero)
                        }) {
                            textPaint.alpha = (alpha * 255).roundToInt().coerceIn(0, 255)
                            drawContext.canvas.nativeCanvas.drawText(renderText, 0f, 0f, textPaint)
                        }
                    }
                }
            }
        }
    }
}
