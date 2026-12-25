package com.metrolist.android.suro.pass.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.ui.theme.SuroColors
import com.metrolist.shared.ui.theme.SuroPassIntroId
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun SuroIntroMiniPreviewCard(intro: SuroPassIntroId) {
    var replayTick by remember { mutableIntStateOf(0) }
    val progress = remember { Animatable(0f) }

    LaunchedEffect(intro.id, replayTick) {
        progress.snapTo(0f)
        progress.animateTo(1f, animationSpec = tween(durationMillis = 1500))
    }

    val bg = Color(intro.bgHex)
    val primary = Color(intro.primaryHex)
    val light = Color(intro.lightHex)
    val p = progress.value

    Surface(
        modifier = Modifier.fillMaxWidth().height(92.dp),
        shape = RoundedCornerShape(16.dp),
        color = bg,
        border = BorderStroke(1.dp, primary.copy(alpha = 0.6f)),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width * 0.5f
                val cy = size.height * 0.5f
                val r = 18.dp.toPx() + (p * 26.dp.toPx())
                drawCircle(color = primary.copy(alpha = (1f - p) * 0.55f), radius = r, center = Offset(cx, cy), style = Stroke(2.dp.toPx()))
                drawCircle(color = light.copy(alpha = 0.35f), radius = 16.dp.toPx(), center = Offset(cx, cy), style = Stroke(1.5.dp.toPx()))
                val ang = p * 6.283f
                val ox = cx + cos(ang) * 26.dp.toPx()
                val oy = cy + sin(ang) * 18.dp.toPx()
                drawCircle(color = light, radius = 3.5.dp.toPx(), center = Offset(ox, oy))
            }
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(text = intro.displayName, color = light, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Surface(
                    modifier = Modifier.clickable { replayTick += 1 },
                    shape = RoundedCornerShape(999.dp),
                    color = SuroColors.Background.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, primary.copy(alpha = 0.7f)),
                ) {
                    Text(
                        text = "▶ Replay",
                        color = light,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
            Text(
                text = "SURO",
                color = light.copy(alpha = (0.35f + p * 0.65f).coerceIn(0f, 1f)),
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 3.sp,
                modifier = Modifier.align(Alignment.Center),
            )
        }
    }
}
