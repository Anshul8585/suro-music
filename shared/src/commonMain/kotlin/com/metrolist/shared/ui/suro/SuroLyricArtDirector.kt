package com.metrolist.shared.ui.suro

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.sp
import com.metrolist.shared.model.LyricsEntry
import kotlin.math.min
import kotlin.math.sin

/**
 * Suro — Living Handwritten Lyrics & Invisible Pen Engine (Pro Max).
 *
 * - Offline bundled script-matched fonts (Devanagari: Kalam/Amita; Latin: Caveat/Allura)
 *   with zero-crash fallback if `.ttf` assets are not yet bundled.
 * - Pre-shapes the entire lyric line ONCE via Compose TextMeasurer (HarfBuzz/Skia)
 *   so Devanagari matras and conjunct clusters NEVER break during organic writing.
 * - 4-Stage Invisible Pen Lifecycle:
 *     1) Ink Awakening
 *     2) Organic Writing (exact WordTimestamp sync when available, emotion-curved line sync otherwise)
 *        + soft pen-tip ink bloom & floating micro-motes
 *     3) Emotional Hold (crisp warm/cool ink harmony with zero boxy background)
 *     4) Memory Dissolve + "The Last Word Lingers" (final word drifts softly upward before fading)
 */
data class SuroHandwrittenFonts(
    val devanagariSoft: FontFamily = FontFamily.Serif,
    val devanagariCalligraphy: FontFamily = FontFamily.Serif,
    val latinHandwritten: FontFamily = FontFamily.Cursive,
    val latinCalligraphy: FontFamily = FontFamily.Cursive,
) {
    fun selectFontFamily(text: String, emotion: SuroEmotionStyle): FontFamily {
        val hasDevanagari = text.any { it in '\u0900'..'\u097F' }
        return if (hasDevanagari) {
            when (emotion) {
                SuroEmotionStyle.NOSTALGIC, SuroEmotionStyle.ROMANTIC -> devanagariCalligraphy
                else -> devanagariSoft
            }
        } else {
            when (emotion) {
                SuroEmotionStyle.NOSTALGIC, SuroEmotionStyle.ROMANTIC -> latinCalligraphy
                else -> latinHandwritten
            }
        }
    }
}

object SuroLyricArtDirector {

    fun findActiveLyricIndex(lyrics: List<LyricsEntry>, positionMs: Long): Int {
        if (lyrics.isEmpty()) return -1
        var lo = 0
        var hi = lyrics.lastIndex
        var ans = -1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (lyrics[mid].time <= positionMs) {
                ans = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        return ans
    }

    fun preferredLineText(entry: LyricsEntry): String {
        return entry.text.trim().ifBlank { entry.romanizedText?.trim().orEmpty() }
    }

    fun DrawScope.drawInvisiblePenLyric(
        textMeasurer: TextMeasurer,
        fonts: SuroHandwrittenFonts,
        blueprint: SuroSongBlueprint,
        frame: SuroDirectorFrame,
        lyrics: List<LyricsEntry>,
        activeIndex: Int,
        effectivePosMs: Long,
        songTitle: String,
    ) {
        if (size.width <= 40f || size.height <= 40f) return

        // Opening poetic handwritten title card during first 6.8s when no lyric is active yet
        if (activeIndex < 0 && frame.timeSec in 1.2f..7.2f && songTitle.isNotBlank()) {
            val titleAlpha =
                smoothstep(1.2f, 2.8f, frame.timeSec) *
                    (1f - smoothstep(5.4f, 7.2f, frame.timeSec))
            if (titleAlpha > 0.01f) {
                val style =
                    TextStyle(
                        color = Color(0xFFF4F8FF).copy(alpha = titleAlpha * 0.94f),
                        fontSize = 30.sp,
                        fontFamily = fonts.selectFontFamily(songTitle, blueprint.emotion),
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        shadow =
                            Shadow(
                                color = Color(0xFF04091A).copy(alpha = 0.88f * titleAlpha),
                                offset = Offset(0f, 3f),
                                blurRadius = 20f,
                            ),
                    )
                val layout =
                    textMeasurer.measure(
                        text = songTitle,
                        style = style,
                        constraints = Constraints(maxWidth = (size.width * 0.82f).toInt().coerceAtLeast(120)),
                    )
                val x = (size.width - layout.size.width) * 0.5f
                val y = size.height * blueprint.lyricSafeYFrac - layout.size.height * 0.5f
                drawText(textLayoutResult = layout, topLeft = Offset(x, y))
            }
            return
        }

        if (activeIndex !in lyrics.indices) return
        val entry = lyrics[activeIndex]
        val lineText = preferredLineText(entry)
        if (lineText.isBlank()) return

        val nextTimeMs =
            entry.endTime
                ?: lyrics.getOrNull(activeIndex + 1)?.time
                ?: (entry.time + 4_800L)
        val lineDurationMs = (nextTimeMs - entry.time).coerceIn(1_800L, 8_500L)
        val elapsedMs = (effectivePosMs - entry.time).coerceAtLeast(0L)

        // Extra 850ms grace window for "The Last Word Lingers"
        val lingerExtraMs = 850L
        if (elapsedMs > lineDurationMs + lingerExtraMs) return

        val normProgress = (elapsedMs.toFloat() / lineDurationMs.toFloat()).coerceIn(0f, 1.35f)
        val writeFraction = computeWriteFraction(entry, effectivePosMs, normProgress, blueprint.emotion)

        val awakening = smoothstep(0f, 0.12f, normProgress)
        val mainDissolve = 1f - smoothstep(0.83f, 1.0f, normProgress)
        val mainAlpha = (awakening * mainDissolve).coerceIn(0f, 1f)
        val lastWordAlpha = (awakening * (1f - smoothstep(0.96f, 1.22f, normProgress))).coerceIn(0f, 1f)
        if (mainAlpha <= 0.01f && lastWordAlpha <= 0.01f) return

        val isWarmEmotion =
            blueprint.emotion == SuroEmotionStyle.NOSTALGIC ||
                frame.envTrigger == SuroEnvTrigger.DIYA_TEMPLE ||
                frame.envTrigger == SuroEnvTrigger.HOME ||
                frame.envTrigger == SuroEnvTrigger.LOVE_SACRED

        val inkColor =
            when {
                isWarmEmotion -> Color(0xFFFFECC8)
                frame.envTrigger == SuroEnvTrigger.BLUE_FLOWERS -> Color(0xFFD8F0FF)
                else -> Color(0xFFF6F9FF)
            }

        val fontFamily = fonts.selectFontFamily(lineText, blueprint.emotion)
        val fontSizeSp = if (lineText.length > 34) 21.sp else 25.sp
        val fontStyle =
            if (blueprint.emotion == SuroEmotionStyle.ROMANTIC || blueprint.emotion == SuroEmotionStyle.SAD) {
                FontStyle.Italic
            } else {
                FontStyle.Normal
            }

        val maxTextWidth = (size.width * 0.84f).toInt().coerceAtLeast(160)
        val baseStyle =
            TextStyle(
                color = inkColor,
                fontSize = fontSizeSp,
                lineHeight = (fontSizeSp.value * 1.40f).sp,
                fontFamily = fontFamily,
                fontWeight = FontWeight.Medium,
                fontStyle = fontStyle,
                textAlign = TextAlign.Center,
                shadow =
                    Shadow(
                        color = Color(0xFF030816).copy(alpha = 0.92f),
                        offset = Offset(0f, 2.5f),
                        blurRadius = 18f,
                    ),
            )

        // Pre-shape FULL Devanagari/English line ONCE (zero broken matras or ligatures!)
        val fullLayout =
            textMeasurer.measure(
                text = lineText,
                style = baseStyle,
                constraints = Constraints(maxWidth = maxTextWidth),
            )

        val anchorX = size.width * blueprint.lyricSafeXFrac
        val anchorY = size.height * (blueprint.lyricSafeYFrac - frame.climaxReveal * 0.025f)
        val driftY = (1f - awakening) * 14f
        val topLeft =
            Offset(
                x = (anchorX - fullLayout.size.width * 0.5f).coerceIn(20f, (size.width - fullLayout.size.width - 20f).coerceAtLeast(20f)),
                y = anchorY - fullLayout.size.height * 0.5f + driftY,
            )

        // Soft invisible atmospheric contrast halo behind text (zero boxy card!)
        val haloAlpha = maxOf(mainAlpha, lastWordAlpha) * 0.56f
        val haloRadius = (fullLayout.size.width * 0.70f).coerceAtLeast(185f)
        drawCircle(
            brush =
                Brush.radialGradient(
                    colors =
                        listOf(
                            Color(0xFF040A1A).copy(alpha = haloAlpha),
                            Color(0xFF040A1A).copy(alpha = haloAlpha * 0.35f),
                            Color.Transparent,
                        ),
                    center = Offset(anchorX, topLeft.y + fullLayout.size.height * 0.5f),
                    radius = haloRadius,
                ),
            radius = haloRadius,
            center = Offset(anchorX, topLeft.y + fullLayout.size.height * 0.5f),
        )

        // Stage 1–3: Organic Invisible Pen horizontal stroke clip across pre-shaped text
        if (mainAlpha > 0.01f) {
            val revealWidth = fullLayout.size.width * writeFraction
            val clipRight = topLeft.x + revealWidth + 14f
            clipRect(
                left = topLeft.x - 12f,
                top = topLeft.y - 16f,
                right = clipRight,
                bottom = topLeft.y + fullLayout.size.height + 20f,
            ) {
                drawText(
                    textLayoutResult = fullLayout,
                    topLeft = topLeft,
                    alpha = mainAlpha,
                )
            }

            // Luminous invisible pen-tip ink bloom + rising micro ink-motes while writing
            if (writeFraction in 0.03f..0.96f) {
                val penX = topLeft.x + revealWidth
                val penY = topLeft.y + fullLayout.size.height * 0.52f
                drawCircle(
                    brush =
                        Brush.radialGradient(
                            colors =
                                listOf(
                                    blueprint.palette.warmAccent.copy(alpha = 0.60f * mainAlpha),
                                    Color.Transparent,
                                ),
                            center = Offset(penX, penY),
                            radius = 24f,
                        ),
                    radius = 24f,
                    center = Offset(penX, penY),
                    blendMode = BlendMode.Screen,
                )
                for (m in 0..2) {
                    val mx = penX - m * 8f + sin(frame.timeSec * 6f + m * 2.1f) * 4f
                    val my = penY - 6f - m * 7f
                    drawCircle(
                        color = blueprint.palette.cloudRim.copy(alpha = (0.55f - m * 0.15f) * mainAlpha),
                        radius = 1.8f - m * 0.3f,
                        center = Offset(mx, my),
                        blendMode = BlendMode.Screen,
                    )
                }
            }
        }

        // Stage 4: "The Last Word Lingers" — final meaningful word drifts gently upward & glows
        if (normProgress > 0.80f && lastWordAlpha > 0.02f) {
            val lastWordRange = findLastWordRange(lineText)
            if (lastWordRange != null && lastWordRange.first < fullLayout.layoutInput.text.length) {
                val lingerLift = smoothstep(0.84f, 1.22f, normProgress) * 9f
                val startBox = fullLayout.getBoundingBox(lastWordRange.first)
                val endIndex = min(lastWordRange.last, fullLayout.layoutInput.text.length - 1)
                val endBox = fullLayout.getBoundingBox(endIndex)
                val wordLeft = topLeft.x + min(startBox.left, endBox.left) - 6f
                val wordRight = topLeft.x + maxOf(startBox.right, endBox.right) + 8f
                val wordTop = topLeft.y - lingerLift + min(startBox.top, endBox.top) - 6f
                val wordBottom = topLeft.y - lingerLift + maxOf(startBox.bottom, endBox.bottom) + 8f

                clipRect(
                    left = wordLeft,
                    top = wordTop,
                    right = wordRight,
                    bottom = wordBottom,
                ) {
                    drawText(
                        textLayoutResult = fullLayout,
                        topLeft = Offset(topLeft.x, topLeft.y - lingerLift),
                        color = blueprint.palette.warmAccent,
                        alpha = lastWordAlpha * 0.95f,
                    )
                }
            }
        }
    }

    private fun computeWriteFraction(
        entry: LyricsEntry,
        effectivePosMs: Long,
        normProgress: Float,
        emotion: SuroEmotionStyle,
    ): Float {
        val words = entry.words?.filter { !it.isBackground }
        if (!words.isNullOrEmpty()) {
            val posSec = effectivePosMs / 1000.0
            val firstStart = words.first().startTime
            val lastEnd = words.last().endTime.coerceAtLeast(firstStart + 0.5)
            val wordProg = ((posSec - firstStart) / (lastEnd - firstStart)).toFloat().coerceIn(0f, 1f)
            return smoothstep(0f, 1f, wordProg)
        }

        val writeEnd =
            when (emotion) {
                SuroEmotionStyle.ENERGETIC -> 0.42f
                SuroEmotionStyle.HOPEFUL -> 0.52f
                SuroEmotionStyle.ROMANTIC -> 0.60f
                SuroEmotionStyle.NOSTALGIC -> 0.64f
                SuroEmotionStyle.SAD, SuroEmotionStyle.PEACEFUL -> 0.70f
                SuroEmotionStyle.MYSTERIOUS -> 0.66f
            }
        return smoothstep(0.03f, writeEnd, normProgress)
    }

    private fun findLastWordRange(text: String): IntRange? {
        val trimmed = text.trimEnd()
        if (trimmed.isEmpty()) return null
        val lastSpace = trimmed.lastIndexOf(' ')
        val start = if (lastSpace >= 0) lastSpace + 1 else 0
        if (start >= trimmed.length) return null
        return start until trimmed.length
    }

    private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }
}
