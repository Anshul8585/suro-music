package music.suro.pass.audio

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlinx.coroutines.launch
import music.suro.pass.core.SuroBrassPrimaryButton
import music.suro.pass.core.SuroHapticStyle
import music.suro.pass.core.SuroLuxuryColors
import music.suro.pass.core.SuroLuxuryTypography
import music.suro.pass.core.SuroOverlayEvent
import music.suro.pass.core.SuroPassStore
import music.suro.pass.core.suroBrassHairlineBorder
import music.suro.pass.core.suroInnerVignette
import music.suro.pass.core.suroPressScale

enum class SuroHapticAction(val title: String, val subtitle: String) {
    PLAY_PAUSE("Play / Pause", "Primary detent"),
    LIKE_TRACK("Like Track", "Double heart tap"),
    SKIP_TRACK("Skip Track", "Crisp switch click"),
    SCRUB_TICK("Scrub Tick", "Fine dial notch")
}

/**
 * Platform bridge for Android VibrationEffect.createWaveform / iOS UIImpactFeedbackGenerator.
 * Official Default #9 (SuroHapticStyle.OFF) always no-ops safely.
 */
interface SuroHapticDriver {
    fun vibrateWaveform(timingsMs: LongArray, amplitudes: IntArray)
}

object NoOpSuroHapticDriver : SuroHapticDriver {
    override fun vibrateWaveform(timingsMs: LongArray, amplitudes: IntArray) = Unit
}

class SuroHapticEngine(
    private val driver: SuroHapticDriver = NoOpSuroHapticDriver
) {
    fun trigger(style: SuroHapticStyle, action: SuroHapticAction) {
        if (style == SuroHapticStyle.OFF) return
        val (timings, amplitudes) = waveformFor(style, action)
        driver.vibrateWaveform(timings, amplitudes)
    }

    fun triggerVinylScratchDetent(style: SuroHapticStyle) {
        if (style == SuroHapticStyle.OFF) return
        driver.vibrateWaveform(longArrayOf(0L, 4L), intArrayOf(0, if (style == SuroHapticStyle.ANALOG_DETENT) 130 else 90))
    }

    companion object {
        fun waveformFor(style: SuroHapticStyle, action: SuroHapticAction): Pair<LongArray, IntArray> =
            when (style) {
                SuroHapticStyle.OFF -> longArrayOf() to intArrayOf()
                SuroHapticStyle.ANALOG_DETENT -> when (action) {
                    SuroHapticAction.PLAY_PAUSE -> longArrayOf(0L, 12L) to intArrayOf(0, 185)
                    SuroHapticAction.LIKE_TRACK -> longArrayOf(0L, 10L, 38L, 14L) to intArrayOf(0, 160, 0, 210)
                    SuroHapticAction.SKIP_TRACK -> longArrayOf(0L, 8L) to intArrayOf(0, 170)
                    SuroHapticAction.SCRUB_TICK -> longArrayOf(0L, 4L) to intArrayOf(0, 125)
                }
                SuroHapticStyle.VELVET_PULSE -> when (action) {
                    SuroHapticAction.PLAY_PAUSE -> longArrayOf(0L, 22L) to intArrayOf(0, 140)
                    SuroHapticAction.LIKE_TRACK -> longArrayOf(0L, 18L, 45L, 24L) to intArrayOf(0, 120, 0, 165)
                    SuroHapticAction.SKIP_TRACK -> longArrayOf(0L, 15L) to intArrayOf(0, 130)
                    SuroHapticAction.SCRUB_TICK -> longArrayOf(0L, 6L) to intArrayOf(0, 95)
                }
            }
    }
}

/**
 * Tab 17 (100% Prototype-Identical): Tactile Haptics Studio Sheet.
 * Includes Live Oscilloscope Canvas, 2 Pass Modes (Analog Detent / Velvet Pulse),
 * and 4 interactive test pads (Official Default OFF remains untouched).
 */
@Composable
fun SuroHapticsSheet(
    store: SuroPassStore,
    hapticEngine: SuroHapticEngine,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by store.state.collectAsState()
    var previewStyle by remember {
        mutableStateOf(
            if (uiState.hapticStyle == SuroHapticStyle.OFF) SuroHapticStyle.ANALOG_DETENT
            else uiState.hapticStyle
        )
    }
    var lastSpecReadout by remember { mutableStateOf("12ms • 185/255") }
    val pulseAnim = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val wavePath = remember { Path() }

    fun fireDemo(action: SuroHapticAction) {
        hapticEngine.trigger(previewStyle, action)
        val (timings, amps) = SuroHapticEngine.waveformFor(previewStyle, action)
        val ms = timings.lastOrNull() ?: 12L
        val amp = amps.lastOrNull() ?: 185
        lastSpecReadout = "${ms}ms • $amp/255"
        scope.launch {
            pulseAnim.snapTo(1f)
            pulseAnim.animateTo(0f, animationSpec = tween(580))
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(SuroLuxuryColors.ElevatedSurface, SuroLuxuryColors.Void)
                )
            )
            .suroInnerVignette(0.32f)
            .suroBrassHairlineBorder(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${previewStyle.name.replace('_', ' ')} • LIVE OSCILLOSCOPE",
                color = SuroLuxuryColors.WarmBrass,
                fontSize = SuroLuxuryTypography.MinLegibleFloor,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.9.sp
            )
            Text(
                text = lastSpecReadout,
                color = SuroLuxuryColors.BotanicalSage,
                fontSize = SuroLuxuryTypography.MinLegibleFloor,
                fontFamily = FontFamily.Monospace
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Live Oscilloscope Waveform Canvas
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(84.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(SuroLuxuryColors.Void)
                .suroBrassHairlineBorder(RoundedCornerShape(18.dp), width = 0.85.dp)
                .padding(horizontal = 10.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val midY = size.height / 2f
                val energy = pulseAnim.value
                val freq = if (previewStyle == SuroHapticStyle.ANALOG_DETENT) 22f else 9f
                val steps = 48
                wavePath.reset()
                for (i in 0..steps) {
                    val t = i.toFloat() / steps
                    val x = size.width * t
                    val env = exp(-((t - 0.5f) * 5.2f) * ((t - 0.5f) * 5.2f))
                    val y = midY + sin(t * PI * freq).toFloat() * env * (4.dp.toPx() + energy * 26.dp.toPx())
                    if (i == 0) wavePath.moveTo(x, y) else wavePath.lineTo(x, y)
                }
                drawPath(
                    path = wavePath,
                    color = if (previewStyle == SuroHapticStyle.ANALOG_DETENT) SuroLuxuryColors.WarmBrass
                    else SuroLuxuryColors.BotanicalSage,
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 2 Pass Haptic Modes (Default OFF untouched)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            HapticModeCard(
                title = "Analog Detent",
                subtitle = "Crisp watch-crown tick",
                selected = previewStyle == SuroHapticStyle.ANALOG_DETENT,
                onClick = {
                    previewStyle = SuroHapticStyle.ANALOG_DETENT
                    fireDemo(SuroHapticAction.PLAY_PAUSE)
                },
                modifier = Modifier.weight(1f)
            )
            HapticModeCard(
                title = "Velvet Pulse",
                subtitle = "Warm sub-bass thump",
                selected = previewStyle == SuroHapticStyle.VELVET_PULSE,
                onClick = {
                    previewStyle = SuroHapticStyle.VELVET_PULSE
                    fireDemo(SuroHapticAction.PLAY_PAUSE)
                },
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 4 Interactive Haptic Test Pads
        SuroHapticAction.entries.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                pair.forEach { action ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .suroPressScale()
                            .clip(RoundedCornerShape(15.dp))
                            .background(SuroLuxuryColors.ObsidianOlive)
                            .suroBrassHairlineBorder(RoundedCornerShape(15.dp), width = 0.75.dp)
                            .clickable { fireDemo(action) }
                            .padding(12.dp)
                    ) {
                        Text(
                            text = action.title,
                            color = SuroLuxuryColors.BoneWhite,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = action.subtitle,
                            color = SuroLuxuryColors.MutedBone,
                            fontSize = SuroLuxuryTypography.MinLegibleFloor
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        SuroBrassPrimaryButton(
            text = "Apply ${previewStyle.name.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() }} ✦",
            onClick = {
                if (uiState.hasPassEntitlement) {
                    store.setHapticStyle(previewStyle)
                    onDismiss()
                } else {
                    store.dispatchOverlay(SuroOverlayEvent.OpenContextualUnlock("Tactile Haptics", "haptics"))
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun HapticModeCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .suroPressScale()
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (selected) SuroLuxuryColors.WarmBrass.copy(alpha = 0.18f)
                else SuroLuxuryColors.ObsidianOlive
            )
            .suroBrassHairlineBorder(RoundedCornerShape(16.dp), if (selected) 1.15.dp else 0.7.dp)
            .clickable(onClick = onClick)
            .padding(12.dp)
    ) {
        Text(
            text = title,
            color = if (selected) SuroLuxuryColors.Champagne else SuroLuxuryColors.BoneWhite,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = subtitle,
            color = SuroLuxuryColors.MutedBone,
            fontSize = SuroLuxuryTypography.MinLegibleFloor
        )
    }
}