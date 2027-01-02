package com.metrolist.shared.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.ui.theme.SuroMotion

/**
 * In-place text transition: outgoing text blurs & fades out while incoming text sharpens in.
 * Fixed footprint prevents layout jumps; rapid updates cancel in-flight work so changes never pile up.
 */
@Composable
fun BlurReplaceText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
    style: TextStyle = LocalTextStyle.current,
    textAlign: TextAlign? = null,
    overflow: TextOverflow = TextOverflow.Ellipsis,
    softWrap: Boolean = true,
    maxLines: Int = 1,
    maxBlurRadius: Dp = 8.dp,
) {
    val reducedMotion = rememberReducedMotion()
    var currentText by remember { mutableStateOf(text) }
    var previousText by remember { mutableStateOf<String?>(null) }
    val progress = remember { Animatable(1f) }

    LaunchedEffect(text) {
        if (text != currentText) {
            previousText = currentText
            currentText = text
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = if (reducedMotion) SuroMotion.reducedSpec() else SuroMotion.quickSpring(),
            )
            previousText = null
        }
    }

    val t = progress.value.coerceIn(0f, 1f)
    val contentAlignment =
        when (textAlign) {
            TextAlign.Center -> Alignment.Center
            TextAlign.End, TextAlign.Right -> Alignment.CenterEnd
            else -> Alignment.CenterStart
        }

    Box(modifier = modifier, contentAlignment = contentAlignment) {
        val outgoing = previousText
        if (outgoing != null && t < 0.995f) {
            val outAlpha = (1f - t).coerceIn(0f, 1f)
            val outBlur = if (reducedMotion) 0.dp else maxBlurRadius * t
            Text(
                text = outgoing,
                style = style,
                fontWeight = fontWeight,
                color = color,
                maxLines = maxLines,
                softWrap = softWrap,
                overflow = overflow,
                textAlign = textAlign,
                modifier =
                    Modifier
                        .clearAndSetSemantics { hideFromAccessibility() }
                        .then(if (outBlur > 0.2.dp) Modifier.blur(outBlur) else Modifier)
                        .graphicsLayer { alpha = outAlpha },
            )
        }

        val inBlur = if (reducedMotion || t >= 0.995f) 0.dp else maxBlurRadius * (1f - t)
        Text(
            text = currentText,
            style = style,
            fontWeight = fontWeight,
            color = color,
            maxLines = maxLines,
            softWrap = softWrap,
            overflow = overflow,
            textAlign = textAlign,
            modifier =
                Modifier
                    .then(if (inBlur > 0.2.dp) Modifier.blur(inBlur) else Modifier)
                    .graphicsLayer { alpha = t },
        )
    }
}
