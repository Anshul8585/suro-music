package music.suro.pass.core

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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Shared Suro Music v3 luxury chrome tokens — exact :root palette from Suro_Music_Premium_v3.html.
 * Used exclusively by Suro Pass overlays, sheets, and non-default Pass experiences.
 * Never overrides the official Obsidian Olive default app theme or Lyrics styling.
 */
object SuroLuxuryColors {
    val Void: Color = Color(0xFF040706)          // --suro-void
    val ObsidianOlive: Color = Color(0xFF0B100E) // --suro-olive
    val ElevatedSurface: Color = Color(0xFF101714) // --suro-surface
    val BotanicalSage: Color = Color(0xFFB0D5C6) // --suro-sage
    val WarmBrass: Color = Color(0xFFD49A5B)     // --suro-brass
    val WarmBrassDeep: Color = Color(0xFFA8733B)
    val Champagne: Color = Color(0xFFEFE1BC)     // --suro-champagne
    val RimGold: Color = Color(0xFFF8EBD0)       // --suro-rim
    val BoneWhite: Color = Color(0xFFF3EAD9)     // --suro-bone
    val MutedBone: Color = Color(0xFF8E9C95)     // --suro-muted
    val BrassHairline: Color = Color(0x38D49A5B)
    val AmberUrgency: Color = Color(0xFFF59E0B)
}

object SuroLuxuryTypography {
    /** Global v3 minimum legible floor across all Pass badges, metadata, and captions. */
    val MinLegibleFloor: TextUnit = 11.sp
}

/**
 * Hairline metallic brass border brush matching Suro_Music_Premium_v3.html cards and sheets.
 */
fun Modifier.suroBrassHairlineBorder(
    shape: Shape = RoundedCornerShape(24.dp),
    width: Dp = 1.dp
): Modifier = this.border(
    width = width,
    brush = Brush.linearGradient(
        colors = listOf(
            SuroLuxuryColors.RimGold.copy(alpha = 0.36f),
            SuroLuxuryColors.WarmBrass.copy(alpha = 0.20f),
            SuroLuxuryColors.BotanicalSage.copy(alpha = 0.16f)
        )
    ),
    shape = shape
)

/**
 * Rotating metallic conic bezel glint (exact prototype .tab01-bezel-glint / .tab02-pass-bezel / .tab03-bezel-spin).
 */
fun Modifier.suroConicBezelSpin(
    cornerRadius: Dp = 24.dp,
    strokeWidth: Dp = 1.25.dp,
    durationMillis: Int = 7_500
): Modifier = composed {
    val transition = rememberInfiniteTransition(label = "suro_conic_bezel")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMillis, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "suro_conic_angle"
    )
    this.drawBehind {
        val radiusPx = cornerRadius.toPx()
        val strokePx = strokeWidth.toPx()
        rotate(degrees = angle, pivot = center) {
            drawRoundRect(
                brush = Brush.sweepGradient(
                    colors = listOf(
                        Color.Transparent,
                        SuroLuxuryColors.WarmBrass.copy(alpha = 0.22f),
                        SuroLuxuryColors.RimGold.copy(alpha = 0.85f),
                        SuroLuxuryColors.BotanicalSage.copy(alpha = 0.28f),
                        Color.Transparent,
                        Color.Transparent
                    )
                ),
                cornerRadius = CornerRadius(radiusPx, radiusPx),
                style = Stroke(width = strokePx)
            )
        }
    }
}

/**
 * Animated warm-brass diagonal sheen (.sx-cta polish from Suro_Music_Premium_v3.html).
 */
fun Modifier.suroBrassSheen(
    enabled: Boolean = true,
    durationMillis: Int = 3_400
): Modifier = composed {
    if (!enabled) return@composed this
    val transition = rememberInfiniteTransition(label = "suro_brass_sheen")
    val progress by transition.animateFloat(
        initialValue = -0.6f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMillis, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "suro_sheen_progress"
    )
    this.drawWithContent {
        drawContent()
        val width = size.width
        val height = size.height
        val startX = width * progress
        val sheenWidth = width * 0.36f
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.Transparent,
                    SuroLuxuryColors.RimGold.copy(alpha = 0.26f),
                    Color.Transparent
                ),
                start = Offset(startX - sheenWidth, 0f),
                end = Offset(startX + sheenWidth, height)
            )
        )
    }
}

/**
 * Subtle screen inner vignette for Pass sheets and stages.
 */
fun Modifier.suroInnerVignette(alpha: Float = 0.42f): Modifier = this.drawWithContent {
    drawContent()
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                Color.Transparent,
                SuroLuxuryColors.Void.copy(alpha = alpha)
            ),
            radius = size.maxDimension * 0.78f
        )
    )
}

/**
 * Hand-drawn curved brass & sage divider with central champagne diamond
 * (exact SVG path from prototype Tabs 01, 02, 03).
 */
@Composable
fun SuroHandDrawnDivider(modifier: Modifier = Modifier) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(12.dp)
    ) {
        val w = size.width
        val midY = size.height / 2f
        val midX = w / 2f

        val wavePath = Path().apply {
            moveTo(2f, midY)
            lineTo(midX - 16f, midY)
            cubicTo(midX - 10f, midY, midX - 6f, midY - 3.5f, midX, midY)
            cubicTo(midX + 6f, midY + 3.5f, midX + 10f, midY, midX + 16f, midY)
            lineTo(w - 2f, midY)
        }
        drawPath(
            path = wavePath,
            brush = Brush.horizontalGradient(
                colorStops = arrayOf(
                    0.0f to SuroLuxuryColors.WarmBrass.copy(alpha = 0f),
                    0.35f to SuroLuxuryColors.WarmBrass.copy(alpha = 0.60f),
                    0.50f to SuroLuxuryColors.RimGold.copy(alpha = 0.90f),
                    0.65f to SuroLuxuryColors.BotanicalSage.copy(alpha = 0.55f),
                    1.0f to SuroLuxuryColors.BotanicalSage.copy(alpha = 0f)
                )
            ),
            style = Stroke(width = 1.2f, cap = StrokeCap.Round)
        )

        val diamond = Path().apply {
            moveTo(midX, midY - 3.8f)
            lineTo(midX + 2.4f, midY)
            lineTo(midX, midY + 3.8f)
            lineTo(midX - 2.4f, midY)
            close()
        }
        drawPath(path = diamond, color = SuroLuxuryColors.RimGold.copy(alpha = 0.88f))
    }
}

/**
 * Engraved 4-corner brass filigree brackets with corner bead dot
 * (exact prototype .tab01-corner-svg / .tab02-pass-corner / .tab03-jewel-corner).
 */
@Composable
fun SuroFiligreeCorners(
    modifier: Modifier = Modifier,
    inset: Dp = 8.dp,
    armLength: Dp = 18.dp,
    alpha: Float = 0.62f
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val pad = inset.toPx()
        val arm = armLength.toPx()
        val r = arm * 0.42f
        val stroke = Stroke(width = 1.1.dp.toPx(), cap = StrokeCap.Round)
        val strokeColor = SuroLuxuryColors.RimGold.copy(alpha = alpha)
        val dotColor = SuroLuxuryColors.WarmBrass.copy(alpha = (alpha + 0.18f).coerceAtMost(1f))
        val dotR = 1.5.dp.toPx()

        // Top-Left
        drawPath(
            Path().apply {
                moveTo(pad, pad + arm)
                lineTo(pad, pad + r)
                quadraticTo(pad, pad, pad + r, pad)
                lineTo(pad + arm, pad)
            },
            color = strokeColor,
            style = stroke
        )
        drawCircle(dotColor, radius = dotR, center = Offset(pad + 5.5.dp.toPx(), pad + 5.5.dp.toPx()))

        // Top-Right
        val right = size.width - pad
        drawPath(
            Path().apply {
                moveTo(right - arm, pad)
                lineTo(right - r, pad)
                quadraticTo(right, pad, right, pad + r)
                lineTo(right, pad + arm)
            },
            color = strokeColor,
            style = stroke
        )
        drawCircle(dotColor, radius = dotR, center = Offset(right - 5.5.dp.toPx(), pad + 5.5.dp.toPx()))

        // Bottom-Left
        val bottom = size.height - pad
        drawPath(
            Path().apply {
                moveTo(pad, bottom - arm)
                lineTo(pad, bottom - r)
                quadraticTo(pad, bottom, pad + r, bottom)
                lineTo(pad + arm, bottom)
            },
            color = strokeColor,
            style = stroke
        )
        drawCircle(dotColor, radius = dotR, center = Offset(pad + 5.5.dp.toPx(), bottom - 5.5.dp.toPx()))

        // Bottom-Right
        drawPath(
            Path().apply {
                moveTo(right - arm, bottom)
                lineTo(right - r, bottom)
                quadraticTo(right, bottom, right, bottom - r)
                lineTo(right, bottom - arm)
            },
            color = strokeColor,
            style = stroke
        )
        drawCircle(dotColor, radius = dotR, center = Offset(right - 5.5.dp.toPx(), bottom - 5.5.dp.toPx()))
    }
}

@Composable
fun SuroBrassPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(16.dp),
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 14.dp)
) {
    val backgroundBrush = if (enabled) {
        Brush.horizontalGradient(
            colors = listOf(
                SuroLuxuryColors.WarmBrass,
                SuroLuxuryColors.Champagne,
                SuroLuxuryColors.WarmBrass
            )
        )
    } else {
        Brush.horizontalGradient(
            colors = listOf(
                SuroLuxuryColors.WarmBrassDeep.copy(alpha = 0.35f),
                SuroLuxuryColors.WarmBrassDeep.copy(alpha = 0.35f)
            )
        )
    }

    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .suroPressScale(enabled = enabled)
            .clip(shape)
            .background(backgroundBrush)
            .suroBrassSheen(enabled = enabled)
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(contentPadding),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (enabled) SuroLuxuryColors.Void else SuroLuxuryColors.MutedBone.copy(alpha = 0.6f),
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.2.sp
        )
    }
}