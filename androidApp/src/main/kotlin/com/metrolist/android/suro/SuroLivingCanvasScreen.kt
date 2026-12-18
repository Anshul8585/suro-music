package com.metrolist.android.suro

import android.view.KeyEvent
import android.widget.Toast
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private data class MagicTapSpark(
    val x: Float,
    val y: Float,
    val createdAt: Float,
)

@Composable
fun SuroLivingCanvasScreen(
    songKey: String,
    songTitle: String,
    activeLyric: String,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val world = remember(songKey, songTitle) { SuroWorldDirector.resolveWorld(songKey, songTitle) }
    val energy = remember(activeLyric) { SuroWorldDirector.detectLyricEnergyBoost(activeLyric) }
    var isPlaying by remember { mutableStateOf(true) }
    var isExporting by remember { mutableStateOf(false) }
    val tapSparks = remember { mutableStateListOf<MagicTapSpark>() }

    val transition = rememberInfiniteTransition(label = "suro_story_clock")
    val clock by transition.animateFloat(
        initialValue = 0f,
        targetValue = 100f,
        animationSpec = infiniteRepeatable(tween(100_000, easing = LinearEasing), RepeatMode.Restart),
        label = "clock",
    )

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(Color(0xFF040610))
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (tapSparks.size > 16) tapSparks.removeAt(0)
                        tapSparks.add(MagicTapSpark(offset.x, offset.y, clock))
                    }
                },
    ) {
        // Live Procedural World Canvas
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val horizonY = h * 0.585f
            val t = if (isPlaying) clock else 0f
            val p = (t % 30f) / 30f

            // 1. Multi-stop painterly sky
            drawRect(
                brush = Brush.verticalGradient(listOf(world.skyTop, world.skyMid, world.skyHorizon), 0f, horizonY),
                size = Size(w, horizonY + 2f),
            )

            // 2. Horizon bloom
            val sunX = w * (0.5f + sin(p * PI).toFloat() * 0.08f)
            drawCircle(
                brush =
                    Brush.radialGradient(
                        colors = listOf(world.accentGlow.copy(alpha = 0.42f * energy), Color.Transparent),
                        center = Offset(sunX, horizonY),
                        radius = w * 0.72f,
                    ),
                center = Offset(sunX, horizonY),
                radius = w * 0.72f,
            )

            // 3. Stars
            for (i in 0 until 65) {
                val sx = ((i * 73 + world.seed) % 1000) / 1000f * w
                val sy = ((i * 41 + world.seed) % 1000) / 1000f * (horizonY * 0.85f)
                val tw = 0.35f + 0.65f * ((sin(t * 2.2f + i) + 1f) * 0.5f)
                drawCircle(Color(0xFFFFF4DC).copy(alpha = tw * 0.8f), radius = 1.6f + (i % 3) * 0.7f, center = Offset(sx, sy))
            }

            // 4. Luminous Moon + 22° Halo
            val moonX = w * (0.76f - p * 0.48f)
            val moonY = h * (0.145f - sin(p * PI).toFloat() * 0.03f)
            val moonR = minOf(w, h) * 0.042f
            drawCircle(
                brush =
                    Brush.radialGradient(
                        listOf(Color(0x66FFF6DE), Color(0x18FFD494), Color.Transparent),
                        center = Offset(moonX, moonY),
                        radius = moonR * 4.5f,
                    ),
                center = Offset(moonX, moonY),
                radius = moonR * 4.5f,
            )
            drawCircle(
                color = Color(0x28FFF0D4),
                radius = moonR * 2.5f,
                center = Offset(moonX, moonY),
                style = Stroke(width = 1.5f),
            )
            drawCircle(Color(0xFFFFF8E8), radius = moonR, center = Offset(moonX, moonY))

            // 5. Environment Silhouette
            val silPath = Path()
            silPath.moveTo(0f, horizonY)
            for (step in 0..16) {
                val x = (step / 16f) * w
                val ridge =
                    when (world.environment) {
                        StoryEnvironment.BANARAS_GHAT -> if (step % 4 == 2) 52f else 18f
                        StoryEnvironment.MOUNTAIN_CABIN -> 26f + abs(sin(step * 0.9f)) * 58f
                        else -> 14f + sin(step * 0.7f + world.seed) * 16f
                    }
                silPath.lineTo(x, horizonY - ridge)
            }
            silPath.lineTo(w, horizonY)
            silPath.close()
            drawPath(silPath, color = Color(0xFF0C0A18))

            // 6. Mirror Water + Shimmer
            drawRect(
                brush = Brush.verticalGradient(listOf(world.waterTint, Color(0xFF040610)), horizonY, h),
                topLeft = Offset(0f, horizonY),
                size = Size(w, h - horizonY),
            )
            for (i in 0 until 18) {
                val frac = i / 18f
                val y = horizonY + 8f + frac * frac * (h - horizonY) * 0.85f
                val sway = sin(t * 2f + i) * (8f + frac * 14f)
                val bw = (w * 0.16f + frac * w * 0.28f)
                drawRect(
                    color = world.accentGlow.copy(alpha = (1f - frac * 0.75f) * 0.22f * energy),
                    topLeft = Offset(sunX - bw * 0.5f + sway, y),
                    size = Size(bw, 2.2f + frac * 2.5f),
                )
            }

            // 7. Hero Subject (Lantern Boat / Glowing Memory Tree / Warm Lit Window)
            val bob = sin(t * 1.8f) * 5f
            val cx = w * (0.34f + p * 0.28f)
            val cy = horizonY + (h - horizonY) * 0.28f + bob
            if (world.subject == StorySubject.MEMORY_TREE) {
                drawLine(Color(0xFF120E1C), Offset(w * 0.5f, horizonY + 12f), Offset(w * 0.5f, horizonY - 120f), strokeWidth = 10f)
                drawCircle(world.accentGlow.copy(alpha = 0.25f * energy), radius = 95f, center = Offset(w * 0.5f, horizonY - 120f))
            } else {
                // Boat + Warm Bow Lantern
                drawOval(Color(0xFF140E1E), topLeft = Offset(cx - 72f, cy - 8f), size = Size(144f, 24f))
                drawCircle(
                    brush =
                        Brush.radialGradient(
                            listOf(Color(0xCCFFEAB8), world.accentGlow.copy(alpha = 0.4f), Color.Transparent),
                            center = Offset(cx + 62f, cy - 22f),
                            radius = 58f,
                        ),
                    center = Offset(cx + 62f, cy - 22f),
                    radius = 58f,
                )
                drawCircle(Color(0xFFFFF6D2), radius = 5.5f, center = Offset(cx + 62f, cy - 22f))
            }

            // 8. Weather Particles (Petals / Rain / Snow / Fireflies)
            for (i in 0 until 28) {
                val px = ((i * 97f + t * (26f + (i % 4) * 12f)) % w)
                val py = ((i * 67f + t * (34f + (i % 5) * 14f)) % (h * 0.88f))
                when (world.weather) {
                    StoryWeather.GENTLE_RAIN -> {
                        drawLine(Color(0x55CFE4FF), Offset(px, py), Offset(px - 4f, py + 18f), strokeWidth = 1.6f)
                    }

                    StoryWeather.SOFT_SNOW -> {
                        drawCircle(Color(0xAAFFFFFF), radius = 2.5f + (i % 3), center = Offset(px, py))
                    }

                    else -> {
                        drawCircle(world.accentGlow.copy(alpha = 0.72f), radius = 3.2f + (i % 3) * 1.2f, center = Offset(px, py))
                    }
                }
            }

            // 9. Emotional Memory Motif Wisp
            val mx = w * (0.5f + sin(t * 0.7f) * 0.32f)
            val my = h * (0.44f + cos(t * 1.1f) * 0.08f)
            drawCircle(
                brush = Brush.radialGradient(listOf(Color(0xEEFFF8DC), world.accentGlow.copy(alpha = 0.45f), Color.Transparent), Offset(mx, my), 26f),
                center = Offset(mx, my),
                radius = 26f,
            )

            // 10. Touch-to-Magic Ripples / Sparks
            tapSparks.forEach { sp ->
                val age = (t - sp.createdAt).coerceIn(0f, 3f)
                val alpha = (1f - age / 3f).coerceIn(0f, 1f)
                if (alpha > 0.02f) {
                    drawCircle(
                        color = world.accentGlow.copy(alpha = alpha * 0.7f),
                        radius = 12f + age * 46f,
                        center = Offset(sp.x, sp.y),
                        style = Stroke(width = 2f),
                    )
                }
            }
        }

        // 1. Minimal Top Bar: Song Name + Download Button
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = "←",
                    color = Color(0xFFFFF8EE),
                    fontSize = 20.sp,
                    modifier = Modifier.clickable { onClose() }.padding(4.dp),
                )
                Text(
                    text = songTitle,
                    color = Color(0xFFFFFAF2),
                    fontFamily = FontFamily.Serif,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }

            Box(
                modifier =
                    Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0x520A0E1C))
                        .border(1.dp, Color(0x30FFE0B2), RoundedCornerShape(999.dp))
                        .clickable(enabled = !isExporting) {
                            scope.launch {
                                isExporting = true
                                Toast.makeText(context, "Saving Living Story video…", Toast.LENGTH_SHORT).show()
                                val res =
                                    SuroVideoExporter.exportLivingCanvasClip(
                                        context = context,
                                        songTitle = songTitle,
                                        activeLyric = activeLyric,
                                        world = world,
                                    )
                                isExporting = false
                                val msg = res.getOrElse { "Export failed: ${it.localizedMessage}" }
                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                            }
                        }.padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Text(
                    text = if (isExporting) "Saving…" else "↓ Download",
                    color = Color(0xFFFFF8EE),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }

        // Center Floating Active Lyric (Zero Clutter)
        Box(
            modifier =
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 175.dp, start = 28.dp, end = 28.dp),
        ) {
            Text(
                text = activeLyric,
                color = Color(0xFFFFFAF2),
                fontFamily = FontFamily.Serif,
                fontSize = 29.sp,
                lineHeight = 36.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
        }

        // 2. Essential Playback Controls Only
        Column(
            modifier =
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MinimalControlCircle("⏮") {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    dispatchSuroMediaKey(context, KeyEvent.KEYCODE_MEDIA_PREVIOUS)
                }
                MinimalControlCircle("↺") {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    dispatchSuroMediaKey(context, KeyEvent.KEYCODE_MEDIA_REWIND)
                }
                Box(
                    modifier =
                        Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(Color(0xFFFF993B), Color(0xFFFFD275))))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                isPlaying = !isPlaying
                                dispatchSuroMediaKey(context, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
                            },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (isPlaying) "❚❚" else "▶",
                        color = Color(0xFF1C1005),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                MinimalControlCircle("↻") {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    dispatchSuroMediaKey(context, KeyEvent.KEYCODE_MEDIA_FAST_FORWARD)
                }
                MinimalControlCircle("⏭") {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    dispatchSuroMediaKey(context, KeyEvent.KEYCODE_MEDIA_NEXT)
                }
            }
            Spacer(Modifier.height(6.dp))
        }

        // Small tasteful bottom-right Suro Watermark
        Text(
            text = "• Suro",
            color = Color(0x88FFEED6),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier =
                Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 14.dp, bottom = 8.dp),
        )
    }
}

@Composable
private fun MinimalControlCircle(
    symbol: String,
    onClick: () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(Color(0x400A0E1C))
                .border(1.dp, Color(0x22FFE0B2), CircleShape)
                .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(symbol, color = Color(0xFFFFF8EE), fontSize = 14.sp)
    }
}
