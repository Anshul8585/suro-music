package com.metrolist.shared.ui.suro
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.ui.theme.SuroCustomizationState
import com.metrolist.shared.ui.theme.SuroPassIntroId
import com.metrolist.shared.ui.theme.suroDisplayFontFamily
object SharedSuroIntroSession { var completed: Boolean = false }
@Composable
fun SharedSuroIntroOverlay(previewIntro: SuroPassIntroId? = null, onFinished: () -> Unit = {}) {
    val skip = remember(previewIntro) { previewIntro == null && SharedSuroIntroSession.completed }
    if (skip) { LaunchedEffect(Unit) { onFinished() }; return }
    val intro = remember(previewIntro) { previewIntro ?: SuroCustomizationState.activeIntro }
    val pAnim = remember(intro) { Animatable(0f) }
    val fade = remember(intro) { Animatable(1f) }
    LaunchedEffect(intro) { pAnim.animateTo(1f, tween(1700, easing = FastOutSlowInEasing)); fade.animateTo(0f, tween(360)); if (previewIntro == null) SharedSuroIntroSession.completed = true; onFinished() }
    val p = pAnim.value; val bg = Color(intro.bgHex); val primary = Color(intro.primaryHex); val light = Color(intro.lightHex); val deep = Color(intro.deepHex)
    Box(Modifier.fillMaxSize().alpha(fade.value).background(bg).clickable { if (previewIntro == null) SharedSuroIntroSession.completed = true; onFinished() }, Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val c = Offset(size.width * 0.5f, size.height * 0.5f); val mR = size.minDimension * 0.65f
            drawCircle(Brush.radialGradient(listOf(primary.copy(0.42f * p), deep.copy(0.18f), Color.Transparent), c, (mR * (0.35f + p)).coerceAtLeast(1f)), mR * (0.35f + p), c)
            listOf(0.28f, 0.48f, 0.68f).forEachIndexed { i, f -> val rp = ((p - i * 0.12f) / 0.85f).coerceIn(0f, 1f); drawCircle(light.copy((0.35f * (1f - rp * 0.65f)).coerceIn(0f, 1f)), mR * f * (0.5f + rp * 0.7f), c, style = Stroke(2.dp.toPx())) }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.alpha((p * 2.2f).coerceIn(0f, 1f))) {
            Text("SURO", color = light, fontSize = 36.sp, fontWeight = FontWeight.Bold, fontFamily = suroDisplayFontFamily(), letterSpacing = 8.sp)
            Text(intro.displayName.uppercase(), color = light.copy(0.72f), fontSize = 11.sp, fontWeight = FontWeight.Medium, letterSpacing = 2.4.sp)
        }
    }
}
