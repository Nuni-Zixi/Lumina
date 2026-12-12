package com.lumina.downloader.ui.components

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import kotlin.math.cos
import kotlin.random.Random

private data class ConfettiPiece(
    val startX: Float,
    val startY: Float,
    val vx: Float,
    val vy: Float,
    val rotSpeed: Float,
    val initRot: Float,
    val width: Float,
    val height: Float,
    val color: Color,
    val shapeType: Int, // 0 = ribbon rect, 1 = circle sparkle, 2 = 4-point star
    val createdAtNs: Long
)

private const val CONFETTI_LIFETIME_SEC = 2.8f
private const val CONFETTI_GRAVITY = 940f

@Composable
fun ConfettiBurstOverlay(
    burstKey: Int,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    val pieces = remember { mutableStateListOf<ConfettiPiece>() }
    var frameClockNs by remember { mutableLongStateOf(0L) }

    val confettiColors = remember {
        listOf(
            Color(0xFFFFFFFF),
            Color(0xFF7DD3FC),
            Color(0xFFA78BFA),
            Color(0xFFF472B6),
            Color(0xFF2ED3A9),
            Color(0xFFFDE047),
            Color(0xFFFF7F8F),
            Color(0xFF38BDF8),
            Color(0xFFFFA94D)
        )
    }

    LaunchedEffect(enabled) {
        if (!enabled) {
            pieces.clear()
            return@LaunchedEffect
        }
        snapshotFlow { pieces.isNotEmpty() }.collectLatest { active ->
            if (!active) return@collectLatest
            while (isActive && pieces.isNotEmpty()) {
                withFrameNanos {
                    val now = System.nanoTime()
                    frameClockNs = now
                    pieces.removeAll { (now - it.createdAtNs) / 1_000_000_000f >= CONFETTI_LIFETIME_SEC }
                }
            }
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val widthPx = constraints.maxWidth.toFloat()
        val heightPx = constraints.maxHeight.toFloat()

        LaunchedEffect(burstKey, enabled) {
            if (!enabled || burstKey <= 0 || widthPx <= 0f || heightPx <= 0f) return@LaunchedEffect
            val now = System.nanoTime()
            // High-intensity 4-edge + corner cannon burst (150 particles)
            repeat(150) { idx ->
                val edge = idx % 5
                val sx: Float
                val sy: Float
                val vx: Float
                val vy: Float
                when (edge) {
                    0 -> { // Left cannon shooting inward & high
                        sx = -8f
                        sy = heightPx * (0.20f + Random.nextFloat() * 0.65f)
                        vx = 420f + Random.nextFloat() * 720f
                        vy = -(420f + Random.nextFloat() * 680f)
                    }
                    1 -> { // Right cannon shooting inward & high
                        sx = widthPx + 8f
                        sy = heightPx * (0.20f + Random.nextFloat() * 0.65f)
                        vx = -(420f + Random.nextFloat() * 720f)
                        vy = -(420f + Random.nextFloat() * 680f)
                    }
                    2 -> { // Top wide celebratory shower
                        sx = widthPx * Random.nextFloat()
                        sy = -10f
                        vx = (Random.nextFloat() - 0.5f) * 620f
                        vy = 180f + Random.nextFloat() * 480f
                    }
                    3 -> { // Bottom-left fountain
                        sx = widthPx * (0.04f + Random.nextFloat() * 0.24f)
                        sy = heightPx + 10f
                        vx = 140f + Random.nextFloat() * 480f
                        vy = -(960f + Random.nextFloat() * 640f)
                    }
                    else -> { // Bottom-right fountain
                        sx = widthPx * (0.72f + Random.nextFloat() * 0.24f)
                        sy = heightPx + 10f
                        vx = -(140f + Random.nextFloat() * 480f)
                        vy = -(960f + Random.nextFloat() * 640f)
                    }
                }
                pieces.add(
                    ConfettiPiece(
                        startX = sx,
                        startY = sy,
                        vx = vx,
                        vy = vy,
                        rotSpeed = (Random.nextFloat() - 0.5f) * 580f,
                        initRot = Random.nextFloat() * 360f,
                        width = 13f + Random.nextFloat() * 14f,
                        height = 7f + Random.nextFloat() * 9f,
                        color = confettiColors[idx % confettiColors.size],
                        shapeType = when {
                            idx % 7 == 0 -> 2
                            idx % 3 == 0 -> 1
                            else -> 0
                        },
                        createdAtNs = now
                    )
                )
            }
            frameClockNs = now
        }

        if (enabled) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                if (pieces.isEmpty()) return@Canvas
                val now = frameClockNs.takeIf { it > 0L } ?: System.nanoTime()
                pieces.forEach { p ->
                    val t = ((now - p.createdAtNs) / 1_000_000_000f).coerceIn(0f, CONFETTI_LIFETIME_SEC)
                    val progress = t / CONFETTI_LIFETIME_SEC
                    val alpha = (1f - progress * progress * progress).coerceIn(0f, 1f)
                    val drag = (1f - 0.16f * t).coerceAtLeast(0.45f)
                    val x = p.startX + p.vx * t * drag
                    val y = p.startY + p.vy * t + 0.5f * CONFETTI_GRAVITY * t * t
                    val angle = p.initRot + p.rotSpeed * t
                    val flutter = cos(t * 11f).coerceIn(-1f, 1f)

                    withTransform({
                        translate(left = x, top = y)
                        rotate(degrees = angle, pivot = Offset.Zero)
                        scale(scaleX = 1f, scaleY = if (p.shapeType == 0) flutter.coerceAtLeast(0.28f) else 1f, pivot = Offset.Zero)
                    }) {
                        val c = p.color.copy(alpha = alpha)
                        when (p.shapeType) {
                            1 -> drawCircle(color = c, radius = p.height * 0.68f, center = Offset.Zero)
                            2 -> {
                                val r = p.width * 0.55f
                                val star = androidx.compose.ui.graphics.Path().apply {
                                    moveTo(0f, -r)
                                    lineTo(r * 0.25f, -r * 0.25f)
                                    lineTo(r, 0f)
                                    lineTo(r * 0.25f, r * 0.25f)
                                    lineTo(0f, r)
                                    lineTo(-r * 0.25f, r * 0.25f)
                                    lineTo(-r, 0f)
                                    lineTo(-r * 0.25f, -r * 0.25f)
                                    close()
                                }
                                drawPath(star, color = c)
                            }
                            else -> drawRect(
                                color = c,
                                topLeft = Offset(-p.width / 2f, -p.height / 2f),
                                size = Size(p.width, p.height)
                            )
                        }
                    }
                }
            }
        }
    }
}

fun triggerLuminaHaptic(context: Context, enabled: Boolean, celebrate: Boolean = false) {
    if (!enabled) return
    runCatching {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        } ?: return

        if (!vibrator.hasVibrator()) return
        val effect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (celebrate) {
                VibrationEffect.createWaveform(longArrayOf(0, 36, 60, 56), -1)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK)
            } else {
                VibrationEffect.createOneShot(22, VibrationEffect.DEFAULT_AMPLITUDE)
            }
        } else null

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && effect != null) {
            val attrs = android.os.VibrationAttributes.Builder()
                .setUsage(
                    if (celebrate) android.os.VibrationAttributes.USAGE_NOTIFICATION
                    else android.os.VibrationAttributes.USAGE_TOUCH
                )
                .build()
            vibrator.vibrate(effect, attrs)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && effect != null) {
            vibrator.vibrate(effect)
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(if (celebrate) 50L else 22L)
        }
    }
}

private val FALLBACK_HITOKOTO = listOf(
    "光之所以能被看见，是因为它穿过夜空后化作星芒。" to "Lumina",
    "星光不问赶路人，时光不负有心人。" to "大冰",
    "山高路远，看世界，也找自己。" to "网络",
    "凡是过往，皆为序章。" to "莎士比亚",
    "心之所向，素履以往。" to "七堇年",
    "保持热爱，奔赴山海。" to "网络"
)

private val hitokotoClient = OkHttpClient.Builder()
    .connectTimeout(4, TimeUnit.SECONDS)
    .readTimeout(4, TimeUnit.SECONDS)
    .build()

suspend fun fetchHitokotoQuote(): Pair<String, String> = withContext(Dispatchers.IO) {
    runCatching {
        val req = Request.Builder()
            .url("https://v1.hitokoto.cn/?encode=json")
            .header("User-Agent", "Lumina-Android/1.0")
            .build()
        hitokotoClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code}")
            val obj = JSONObject(resp.body?.string().orEmpty())
            val text = if (obj.isNull("hitokoto")) "" else obj.optString("hitokoto", "").trim()
            val fromWho = if (obj.isNull("from_who")) "" else obj.optString("from_who", "").trim().takeIf { it != "null" }.orEmpty()
            val fromSrc = if (obj.isNull("from")) "" else obj.optString("from", "").trim().takeIf { it != "null" }.orEmpty()
            val from = fromWho.ifBlank { fromSrc }
            if (text.isBlank()) error("empty")
            text to (from.ifBlank { "一言" })
        }
    }.getOrElse {
        FALLBACK_HITOKOTO.random()
    }
}
