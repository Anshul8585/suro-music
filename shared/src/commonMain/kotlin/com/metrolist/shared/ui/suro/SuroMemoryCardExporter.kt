package com.metrolist.shared.ui.suro

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.metrolist.shared.ui.suro.SuroArchetypeRenderer.drawArchetypeWorld
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Suro — 1-Tap 9:16 "Memory Card" Story Exporter (v14.1.6 V3 6-Archetype KMP).
 *
 * Renders the active locked archetype world + live choreography state +
 * current handwritten lyric line + poetic world whisper + `suro` signature
 * into a crisp 1080x1920 PNG ready for Instagram Stories / WhatsApp Status.
 */
object SuroMemoryCardExporter {
    private const val CARD_WIDTH = 1080
    private const val CARD_HEIGHT = 1920

    suspend fun exportAndShare(
        textMeasurer: TextMeasurer,
        baked: SuroBakedArchetypeScene,
        blueprint: SuroSceneBlueprint,
        timeSec: Float,
        worldField: SuroWorldField,
        choreography: SuroActiveChoreography,
        fonts: SuroHandwrittenFonts,
        activeLyric: String,
        songTitle: String,
        songArtist: String,
        shareCard: suspend (ImageBitmap, String) -> Boolean,
    ): Boolean {
        val cardBitmap =
            withContext(Dispatchers.Main.immediate) {
                renderMemoryCardBitmap(
                    textMeasurer = textMeasurer,
                    baked = baked,
                    blueprint = blueprint,
                    timeSec = timeSec,
                    worldField = worldField,
                    choreography = choreography,
                    fonts = fonts,
                    activeLyric = activeLyric,
                    songTitle = songTitle,
                    songArtist = songArtist,
                )
            }
        return shareCard(cardBitmap, "Share Suro Memory")
    }

    private fun renderMemoryCardBitmap(
        textMeasurer: TextMeasurer,
        baked: SuroBakedArchetypeScene,
        blueprint: SuroSceneBlueprint,
        timeSec: Float,
        worldField: SuroWorldField,
        choreography: SuroActiveChoreography,
        fonts: SuroHandwrittenFonts,
        activeLyric: String,
        songTitle: String,
        songArtist: String,
    ): ImageBitmap {
        val imageBitmap = ImageBitmap(CARD_WIDTH, CARD_HEIGHT, ImageBitmapConfig.Argb8888)
        val drawScope = CanvasDrawScope()
        val displayLine = activeLyric.trim().ifBlank { songTitle.trim() }
        val whisper = blueprint.whisperLabel

        drawScope.draw(
            density = Density(density = 3f, fontScale = 1f),
            layoutDirection = LayoutDirection.Ltr,
            canvas = Canvas(imageBitmap),
            size = Size(CARD_WIDTH.toFloat(), CARD_HEIGHT.toFloat()),
        ) {
            // 1. Live archetype world + choreography at full studio clarity
            drawArchetypeWorld(
                baked = baked,
                blueprint = blueprint,
                timeSec = timeSec,
                worldField = worldField,
                choreography = choreography,
                ripples = emptyList(),
                sparks = emptyList(),
                qualityTier = SuroQualityTier.HIGH,
            )

            // 2. Editorial bottom scrim for crystal-clear song title & signature
            drawRect(
                brush =
                    Brush.verticalGradient(
                        colorStops =
                            arrayOf(
                                0f to Color.Transparent,
                                0.55f to Color(0x8C03060E),
                                1f to Color(0xE003060E),
                            ),
                        startY = CARD_HEIGHT * 0.72f,
                        endY = CARD_HEIGHT.toFloat(),
                    ),
                topLeft = Offset(0f, CARD_HEIGHT * 0.72f),
                size = Size(CARD_WIDTH.toFloat(), CARD_HEIGHT * 0.28f),
            )

            // 3. HarfBuzz/Skia-shaped Handwritten Lyric Line (Devanagari & Latin safe)
            if (displayLine.isNotEmpty()) {
                val isWarmInk =
                    blueprint.emotion == SuroEmotionStyle.NOSTALGIC ||
                        blueprint.emotion == SuroEmotionStyle.ROMANTIC ||
                        blueprint.emotion == SuroEmotionStyle.HOPEFUL
                val inkColor = if (isWarmInk) Color(0xFFFFF8EC) else Color(0xFFF4F8FF)
                val glowColor = if (isWarmInk) Color(0x66FFD694) else Color(0x5CA8D8FF)
                val fontSizeSp =
                    when {
                        displayLine.length > 56 -> 20.sp
                        displayLine.length > 36 -> 24.sp
                        else -> 28.sp
                    }
                val fontFamily = fonts.selectFontFamily(displayLine, blueprint.emotion)
                val maxWidthPx = (CARD_WIDTH * 0.82f).toInt()
                val lyricLayout =
                    textMeasurer.measure(
                        text = displayLine,
                        style =
                            TextStyle(
                                color = inkColor,
                                fontSize = fontSizeSp,
                                fontFamily = fontFamily,
                                textAlign = TextAlign.Center,
                                lineHeight = (fontSizeSp.value * 1.32f).sp,
                                shadow =
                                    Shadow(
                                        color = Color(0xCC03060E),
                                        offset = Offset(0f, 6f),
                                        blurRadius = 20f,
                                    ),
                            ),
                        constraints = Constraints(maxWidth = maxWidthPx),
                    )
                val left = (CARD_WIDTH - lyricLayout.size.width) * 0.5f
                val targetCenterY = (CARD_HEIGHT * blueprint.lyricSafeYFrac).coerceIn(360f, 1260f)
                val top = (targetCenterY - lyricLayout.size.height * 0.5f).coerceIn(220f, 1340f)

                drawText(
                    textLayoutResult = lyricLayout,
                    color = glowColor,
                    topLeft = Offset(left, top),
                    shadow = Shadow(color = glowColor, offset = Offset.Zero, blurRadius = 32f),
                )
                drawText(
                    textLayoutResult = lyricLayout,
                    topLeft = Offset(left, top),
                )
            }

            // 4. Poetic World Whisper + Song Title + Artist + subtle `suro` signature
            val footerWidth = (CARD_WIDTH * 0.86f).toInt()
            val whisperLayout =
                textMeasurer.measure(
                    text = whisper,
                    style =
                        TextStyle(
                            color = Color(0x99D6E6FF),
                            fontSize = 8.sp,
                            fontStyle = FontStyle.Italic,
                            letterSpacing = 0.6.sp,
                            textAlign = TextAlign.Center,
                        ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    constraints = Constraints(maxWidth = footerWidth),
                )
            drawText(
                textLayoutResult = whisperLayout,
                topLeft = Offset((CARD_WIDTH - whisperLayout.size.width) * 0.5f, CARD_HEIGHT - 256f),
            )

            val titleLayout =
                textMeasurer.measure(
                    text = songTitle,
                    style =
                        TextStyle(
                            color = Color(0xFFF6F9FF),
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            shadow = Shadow(color = Color(0xAA02050D), offset = Offset(0f, 3f), blurRadius = 12f),
                        ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    constraints = Constraints(maxWidth = footerWidth),
                )
            drawText(
                textLayoutResult = titleLayout,
                topLeft = Offset((CARD_WIDTH - titleLayout.size.width) * 0.5f, CARD_HEIGHT - 208f),
            )

            if (songArtist.isNotBlank()) {
                val artistLayout =
                    textMeasurer.measure(
                        text = songArtist,
                        style =
                            TextStyle(
                                color = Color(0xBFD6E4FF),
                                fontSize = 9.5.sp,
                                textAlign = TextAlign.Center,
                            ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        constraints = Constraints(maxWidth = footerWidth),
                    )
                drawText(
                    textLayoutResult = artistLayout,
                    topLeft = Offset((CARD_WIDTH - artistLayout.size.width) * 0.5f, CARD_HEIGHT - 156f),
                )
            }

            val sigLayout =
                textMeasurer.measure(
                    text = "suro",
                    style =
                        TextStyle(
                            color = Color(0x94FFFFFF),
                            fontSize = 8.5.sp,
                            fontFamily = FontFamily.Serif,
                            fontStyle = FontStyle.Italic,
                            letterSpacing = 2.6.sp,
                            textAlign = TextAlign.Center,
                        ),
                )
            drawText(
                textLayoutResult = sigLayout,
                topLeft = Offset((CARD_WIDTH - sigLayout.size.width) * 0.5f, CARD_HEIGHT - 86f),
            )
        }
        return imageBitmap
    }
}
