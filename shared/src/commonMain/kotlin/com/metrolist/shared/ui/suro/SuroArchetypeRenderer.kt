package com.metrolist.shared.ui.suro

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random
import androidx.compose.ui.graphics.Path as ComposePath

data class SuroBakedArchetypeScene(
    val blueprintKey: String,
    val archetype: SuroSceneArchetype,
    val width: Int,
    val height: Int,
    val backdrop: ImageBitmap,
    val architecture: ImageBitmap,
    val grain: ImageBitmap,
)

/**
 * Phase 1 + Phase 2 Off-Main-Thread Pre-Baker & 60fps Renderer for all 6 Independent Scene Archetypes.
 *
 * Every archetype has its own camera language, depth hierarchy, lighting, and silhouette:
 * 1. COZY_RAINY_WINDOW — indoor close-up, warm bedside lamp, wooden sill, window mullions, glass droplets.
 * 2. NEON_HIGHWAY — one-point perspective wet road, skyline towers, receding streetlamps, tail-light trails.
 * 3. DIYA_COURTYARD — cusped sandstone arch framing, stone ledge, flickering brass diyas, rising incense.
 * 4. COSMIC_NEBULA — zero-horizon orbital nebula clouds, tilted rings, floating crystal fragments, constellations.
 * 5. GOLDEN_MEADOW — low-angle sunlit macro hills, diagonal sunbeams, swaying foreground grass & backlit blooms.
 * 6. MOONLIT_MIRROR_LAKE — wide cinematic indigo skyline, luminous moon, distant mountains, reflective mirror lake.
 */
object SuroArchetypeBaker {
    private const val BAKE_W = 540
    private const val BAKE_H = 960

    fun bakeScene(blueprint: SuroSceneBlueprint): SuroBakedArchetypeScene {
        val backdrop = bakeBackdrop(blueprint)
        val architecture = bakeArchitecture(blueprint)
        val grain = bakeFilmGrain(blueprint.seed)
        return SuroBakedArchetypeScene(
            blueprintKey = blueprint.blueprintKey,
            archetype = blueprint.archetype,
            width = BAKE_W,
            height = BAKE_H,
            backdrop = backdrop,
            architecture = architecture,
            grain = grain,
        )
    }

    private fun bakeBitmap(block: DrawScope.() -> Unit): ImageBitmap {
        val bmp = ImageBitmap(BAKE_W, BAKE_H, ImageBitmapConfig.Argb8888)
        val scope = CanvasDrawScope()
        scope.draw(
            density = Density(1f, 1f),
            layoutDirection = LayoutDirection.Ltr,
            canvas = Canvas(bmp),
            size = Size(BAKE_W.toFloat(), BAKE_H.toFloat()),
            block = block,
        )
        return bmp
    }

    private fun bakeBackdrop(blueprint: SuroSceneBlueprint): ImageBitmap =
        bakeBitmap {
            val w = size.width
            val h = size.height
            val p = blueprint.palette
            val rng = Random(blueprint.seed)

            when (blueprint.archetype) {
                SuroSceneArchetype.COZY_RAINY_WINDOW -> {
                    // Exterior rainy city night sky visible through the window glass
                    drawRect(
                        brush =
                            Brush.verticalGradient(
                                colorStops =
                                    arrayOf(
                                        0f to p.skyTop,
                                        0.55f to p.skyMid,
                                        1f to p.skyHorizon,
                                    ),
                            ),
                        size = size,
                    )
                    // Soft blurred distant city bokeh lights outside the glass
                    repeat(28) { idx ->
                        val bx = w * (0.26f + rng.nextFloat() * 0.68f)
                        val by = h * (0.42f + rng.nextFloat() * 0.34f)
                        val r = 10f + rng.nextFloat() * 24f
                        val c = if (idx % 3 == 0) p.warmAccent else p.coolAccent
                        drawCircle(
                            brush =
                                Brush.radialGradient(
                                    colors = listOf(c.copy(alpha = 0.28f), c.copy(alpha = 0.08f), Color.Transparent),
                                    center = Offset(bx, by),
                                    radius = r,
                                ),
                            radius = r,
                            center = Offset(bx, by),
                        )
                    }
                    // Distant soft rainy skyline silhouettes outside
                    var sx = w * 0.20f
                    while (sx < w * 0.96f) {
                        val bw = 24f + rng.nextFloat() * 38f
                        val bh = h * (0.14f + rng.nextFloat() * 0.22f)
                        drawRect(
                            color = p.waterDeep.copy(alpha = 0.72f),
                            topLeft = Offset(sx, h * 0.74f - bh),
                            size = Size(bw, bh + h * 0.14f),
                        )
                        sx += bw - 4f
                    }
                }

                SuroSceneArchetype.NEON_HIGHWAY -> {
                    // Midnight neon-washed city sky + horizon glow
                    drawRect(
                        brush =
                            Brush.verticalGradient(
                                colorStops =
                                    arrayOf(
                                        0f to p.skyTop,
                                        0.48f to p.skyMid,
                                        0.56f to p.skyHorizon,
                                        1f to p.waterDeep,
                                    ),
                            ),
                        size = size,
                    )
                    val vpY = h * 0.54f
                    // Atmospheric neon horizon bloom
                    drawCircle(
                        brush =
                            Brush.radialGradient(
                                colors =
                                    listOf(
                                        p.warmAccent.copy(alpha = 0.34f),
                                        p.coolAccent.copy(alpha = 0.16f),
                                        Color.Transparent,
                                    ),
                                center = Offset(w * 0.50f, vpY),
                                radius = w * 0.68f,
                            ),
                        radius = w * 0.68f,
                        center = Offset(w * 0.50f, vpY),
                    )
                    // Distant cyberpunk skyline towers with tiny lit window grids
                    var tx = -10f
                    while (tx < w + 10f) {
                        val tw = 22f + rng.nextFloat() * 44f
                        val distFromCenter = abs((tx + tw * 0.5f) / w - 0.5f)
                        val th = h * (0.08f + distFromCenter * 0.24f + rng.nextFloat() * 0.12f)
                        val topY = vpY - th
                        drawRect(
                            color = Color(0xFF0A0918),
                            topLeft = Offset(tx, topY),
                            size = Size(tw, th + 6f),
                        )
                        // Subtle neon window dots
                        val cols = (tw / 8f).toInt().coerceAtLeast(2)
                        val rows = (th / 11f).toInt().coerceAtLeast(3)
                        for (r in 1 until rows) {
                            for (c in 0 until cols) {
                                if (rng.nextFloat() < 0.22f) {
                                    val winColor = if (rng.nextFloat() < 0.55f) p.coolAccent else p.warmAccent
                                    drawRect(
                                        color = winColor.copy(alpha = 0.42f),
                                        topLeft = Offset(tx + 3f + c * 7.5f, topY + r * 10f),
                                        size = Size(3f, 4f),
                                    )
                                }
                            }
                        }
                        tx += tw + 2f
                    }
                    // Wet asphalt highway trapezoid converging to central vanishing point
                    val roadPath =
                        ComposePath().apply {
                            moveTo(w * 0.44f, vpY)
                            lineTo(w * 0.56f, vpY)
                            lineTo(w * 1.18f, h)
                            lineTo(-w * 0.18f, h)
                            close()
                        }
                    drawPath(
                        path = roadPath,
                        brush =
                            Brush.verticalGradient(
                                colors = listOf(Color(0xFF151226), Color(0xFF0A0914), Color(0xFF06060D)),
                                startY = vpY,
                                endY = h,
                            ),
                    )
                    // Curb shoulders with subtle wet reflection sheen
                    drawLine(
                        color = p.coolAccent.copy(alpha = 0.48f),
                        start = Offset(w * 0.44f, vpY),
                        end = Offset(-w * 0.10f, h),
                        strokeWidth = 3f,
                    )
                    drawLine(
                        color = p.warmAccent.copy(alpha = 0.48f),
                        start = Offset(w * 0.56f, vpY),
                        end = Offset(w * 1.10f, h),
                        strokeWidth = 3f,
                    )
                }

                SuroSceneArchetype.DIYA_COURTYARD -> {
                    // Rich twilight courtyard sky
                    drawRect(
                        brush =
                            Brush.verticalGradient(
                                colorStops =
                                    arrayOf(
                                        0f to p.skyTop,
                                        0.52f to p.skyMid,
                                        0.82f to p.skyHorizon,
                                        1f to p.waterDeep,
                                    ),
                            ),
                        size = size,
                    )
                    // Soft warm courtyard sanctuary glow from below
                    drawCircle(
                        brush =
                            Brush.radialGradient(
                                colors =
                                    listOf(
                                        p.warmAccent.copy(alpha = 0.38f),
                                        p.skyHorizon.copy(alpha = 0.18f),
                                        Color.Transparent,
                                    ),
                                center = Offset(w * 0.50f, h * 0.78f),
                                radius = w * 0.72f,
                            ),
                        radius = w * 0.72f,
                        center = Offset(w * 0.50f, h * 0.78f),
                    )
                    // Distant temple domes / haveli roofline in twilight haze
                    val domeY = h * 0.60f
                    drawCircle(
                        color = p.cloudShadow.copy(alpha = 0.55f),
                        radius = w * 0.14f,
                        center = Offset(w * 0.50f, domeY),
                    )
                    drawRect(
                        color = p.cloudShadow.copy(alpha = 0.65f),
                        topLeft = Offset(w * 0.14f, domeY),
                        size = Size(w * 0.72f, h * 0.20f),
                    )
                    // Warm arched inner doorway glow
                    drawRoundRect(
                        brush =
                            Brush.verticalGradient(
                                colors = listOf(p.warmAccent.copy(alpha = 0.46f), p.skyHorizon.copy(alpha = 0.18f)),
                                startY = h * 0.62f,
                                endY = h * 0.78f,
                            ),
                        topLeft = Offset(w * 0.41f, h * 0.62f),
                        size = Size(w * 0.18f, h * 0.16f),
                        cornerRadius = CornerRadius(48f, 48f),
                    )
                }

                SuroSceneArchetype.COSMIC_NEBULA -> {
                    // Deep space obsidian-violet gradient (ZERO horizon / ZERO water)
                    drawRect(
                        brush =
                            Brush.verticalGradient(
                                colorStops =
                                    arrayOf(
                                        0f to p.skyTop,
                                        0.48f to p.skyMid,
                                        1f to p.waterDeep,
                                    ),
                            ),
                        size = size,
                    )
                    // Multi-lobed volumetric nebula clouds
                    val lobes =
                        listOf(
                            Triple(Offset(w * 0.28f, h * 0.38f), w * 0.58f, p.coolAccent.copy(alpha = 0.24f)),
                            Triple(Offset(w * 0.72f, h * 0.56f), w * 0.62f, p.warmAccent.copy(alpha = 0.22f)),
                            Triple(Offset(w * 0.48f, h * 0.66f), w * 0.52f, p.skyHorizon.copy(alpha = 0.26f)),
                            Triple(Offset(w * 0.56f, h * 0.26f), w * 0.44f, p.cloudRim.copy(alpha = 0.16f)),
                        )
                    for ((center, rad, col) in lobes) {
                        drawCircle(
                            brush = Brush.radialGradient(listOf(col, Color.Transparent), center = center, radius = rad),
                            radius = rad,
                            center = center,
                        )
                    }
                    // Deep starfield dust
                    repeat(130) {
                        val sx = rng.nextFloat() * w
                        val sy = rng.nextFloat() * h
                        val sr = 0.7f + rng.nextFloat() * 1.9f
                        val alpha = 0.22f + rng.nextFloat() * 0.68f
                        drawCircle(Color.White.copy(alpha = alpha), radius = sr, center = Offset(sx, sy))
                    }
                }

                SuroSceneArchetype.GOLDEN_MEADOW -> {
                    // Warm golden-hour sky transitioning from lavender-dusk top to radiant peach-gold horizon
                    drawRect(
                        brush =
                            Brush.verticalGradient(
                                colorStops =
                                    arrayOf(
                                        0f to p.skyTop,
                                        0.42f to p.skyMid,
                                        0.72f to p.skyHorizon,
                                        1f to p.waterDeep,
                                    ),
                            ),
                        size = size,
                    )
                    // Warm low sun disc + radiant golden halo on upper right
                    val sunCenter = Offset(w * 0.76f, h * 0.44f)
                    drawCircle(
                        brush =
                            Brush.radialGradient(
                                colors =
                                    listOf(
                                        Color(0xFFFFF6D6).copy(alpha = 0.85f),
                                        p.warmAccent.copy(alpha = 0.44f),
                                        p.skyHorizon.copy(alpha = 0.14f),
                                        Color.Transparent,
                                    ),
                                center = sunCenter,
                                radius = w * 0.54f,
                            ),
                        radius = w * 0.54f,
                        center = sunCenter,
                    )
                    // Rolling sunlit distant hills (layered silhouettes)
                    val farHill =
                        ComposePath().apply {
                            moveTo(0f, h * 0.70f)
                            cubicTo(w * 0.28f, h * 0.60f, w * 0.62f, h * 0.66f, w, h * 0.62f)
                            lineTo(w, h)
                            lineTo(0f, h)
                            close()
                        }
                    drawPath(farHill, color = lerp(p.skyHorizon, p.waterTop, 0.55f))

                    val nearHill =
                        ComposePath().apply {
                            moveTo(0f, h * 0.76f)
                            cubicTo(w * 0.34f, h * 0.72f, w * 0.68f, h * 0.69f, w, h * 0.78f)
                            lineTo(w, h)
                            lineTo(0f, h)
                            close()
                        }
                    drawPath(
                        nearHill,
                        brush =
                            Brush.verticalGradient(
                                colors = listOf(p.waterTop, p.waterDeep),
                                startY = h * 0.70f,
                                endY = h,
                            ),
                    )
                }

                SuroSceneArchetype.MOONLIT_MIRROR_LAKE -> {
                    val waterY = h * 0.64f
                    // Wide indigo twilight sky
                    drawRect(
                        brush =
                            Brush.verticalGradient(
                                colorStops =
                                    arrayOf(
                                        0f to p.skyTop,
                                        0.52f to p.skyMid,
                                        1f to p.skyHorizon,
                                    ),
                                startY = 0f,
                                endY = waterY,
                            ),
                        topLeft = Offset.Zero,
                        size = Size(w, waterY + 2f),
                    )
                    // Subtle starfield above horizon
                    repeat(70) {
                        val sx = rng.nextFloat() * w
                        val sy = rng.nextFloat() * (waterY * 0.85f)
                        drawCircle(
                            color = Color.White.copy(alpha = 0.20f + rng.nextFloat() * 0.55f),
                            radius = 0.7f + rng.nextFloat() * 1.4f,
                            center = Offset(sx, sy),
                        )
                    }
                    // Luminous moon & atmospheric halo
                    val moonCenter = Offset(w * 0.72f, h * 0.20f)
                    drawCircle(
                        brush =
                            Brush.radialGradient(
                                colors =
                                    listOf(
                                        Color(0xFFF6FBFF).copy(alpha = 0.36f),
                                        p.coolAccent.copy(alpha = 0.14f),
                                        Color.Transparent,
                                    ),
                                center = moonCenter,
                                radius = w * 0.32f,
                            ),
                        radius = w * 0.32f,
                        center = moonCenter,
                    )
                    drawCircle(
                        color = Color(0xFFF4F8FF),
                        radius = w * 0.068f,
                        center = moonCenter,
                    )
                    // Distant layered mountain ranges
                    val mtPath =
                        ComposePath().apply {
                            moveTo(0f, waterY)
                            lineTo(w * 0.18f, waterY - h * 0.11f)
                            lineTo(w * 0.38f, waterY - h * 0.05f)
                            lineTo(w * 0.60f, waterY - h * 0.13f)
                            lineTo(w * 0.84f, waterY - h * 0.06f)
                            lineTo(w, waterY - h * 0.09f)
                            lineTo(w, waterY + 4f)
                            close()
                        }
                    drawPath(mtPath, color = p.cloudShadow.copy(alpha = 0.88f))
                    // Calm mirror lake across lower 36%
                    drawRect(
                        brush =
                            Brush.verticalGradient(
                                colors = listOf(p.waterTop, p.waterDeep),
                                startY = waterY,
                                endY = h,
                            ),
                        topLeft = Offset(0f, waterY),
                        size = Size(w, h - waterY),
                    )
                }
            }
        }

    private fun bakeArchitecture(blueprint: SuroSceneBlueprint): ImageBitmap =
        bakeBitmap {
            val w = size.width
            val h = size.height
            val p = blueprint.palette

            when (blueprint.archetype) {
                SuroSceneArchetype.COZY_RAINY_WINDOW -> {
                    val frameColor = Color(0xFF120E14)
                    val woodHighlight = Color(0xFF2B2026)
                    // Left interior wall & recessed window surround
                    drawRect(frameColor, Offset.Zero, Size(w * 0.18f, h))
                    drawRect(frameColor, Offset(w * 0.90f, 0f), Size(w * 0.10f, h))
                    drawRect(frameColor, Offset.Zero, Size(w, h * 0.09f))
                    // Bottom wooden window sill
                    drawRect(
                        brush =
                            Brush.verticalGradient(
                                colors = listOf(woodHighlight, Color(0xFF140E12), Color(0xFF090609)),
                                startY = h * 0.76f,
                                endY = h,
                            ),
                        topLeft = Offset(0f, h * 0.76f),
                        size = Size(w, h * 0.24f),
                    )
                    // Window glass mullions (architectural cross bars)
                    drawRect(Color(0xFF1A141D), Offset(w * 0.54f, h * 0.08f), Size(w * 0.022f, h * 0.69f))
                    drawRect(Color(0xFF1A141D), Offset(w * 0.17f, h * 0.48f), Size(w * 0.74f, h * 0.015f))
                    // Warm vintage bedside lamp silhouette on left sill
                    val lampX = w * 0.22f
                    val lampY = h * 0.67f
                    // Lamp stem & base
                    drawRect(Color(0xFF281D1A), Offset(lampX - 4f, lampY + 26f), Size(8f, h * 0.085f))
                    drawRoundRect(
                        color = Color(0xFF332520),
                        topLeft = Offset(lampX - 28f, h * 0.752f),
                        size = Size(56f, 12f),
                        cornerRadius = CornerRadius(6f, 6f),
                    )
                    // Lamp shade
                    val shade =
                        ComposePath().apply {
                            moveTo(lampX - 24f, lampY - 22f)
                            lineTo(lampX + 24f, lampY - 22f)
                            lineTo(lampX + 42f, lampY + 28f)
                            lineTo(lampX - 42f, lampY + 28f)
                            close()
                        }
                    drawPath(
                        shade,
                        brush =
                            Brush.verticalGradient(
                                colors = listOf(Color(0xFFD18E52), p.warmAccent, Color(0xFFFFE4B5)),
                                startY = lampY - 22f,
                                endY = lampY + 28f,
                            ),
                    )
                }

                SuroSceneArchetype.DIYA_COURTYARD -> {
                    // Layered Rajasthani/Mughal sandstone arch framing the outer edges
                    val archDark = Color(0xFF180C0E)
                    val archMid = Color(0xFF2B1618)
                    val archPath =
                        ComposePath().apply {
                            moveTo(0f, 0f)
                            lineTo(w, 0f)
                            lineTo(w, h * 0.84f)
                            lineTo(w * 0.88f, h * 0.84f)
                            lineTo(w * 0.88f, h * 0.24f)
                            cubicTo(w * 0.86f, h * 0.11f, w * 0.66f, h * 0.08f, w * 0.50f, h * 0.05f)
                            cubicTo(w * 0.34f, h * 0.08f, w * 0.14f, h * 0.11f, w * 0.12f, h * 0.24f)
                            lineTo(w * 0.12f, h * 0.84f)
                            lineTo(0f, h * 0.84f)
                            close()
                        }
                    drawPath(
                        archPath,
                        brush =
                            Brush.verticalGradient(
                                colors = listOf(archDark, archMid, archDark),
                                startY = 0f,
                                endY = h * 0.84f,
                            ),
                    )
                    // Subtle warm sandstone rim along the inner arch curve
                    val rimPath =
                        ComposePath().apply {
                            moveTo(w * 0.12f, h * 0.78f)
                            lineTo(w * 0.12f, h * 0.24f)
                            cubicTo(w * 0.14f, h * 0.11f, w * 0.34f, h * 0.08f, w * 0.50f, h * 0.05f)
                            cubicTo(w * 0.66f, h * 0.08f, w * 0.86f, h * 0.11f, w * 0.88f, h * 0.24f)
                            lineTo(w * 0.88f, h * 0.78f)
                        }
                    drawPath(rimPath, color = p.warmAccent.copy(alpha = 0.24f), style = Stroke(width = 2.5f))

                    // Carved stone foreground ledge holding the brass diyas
                    drawRect(
                        brush =
                            Brush.verticalGradient(
                                colors = listOf(Color(0xFF331B1B), Color(0xFF1A0D0E), Color(0xFF0B0506)),
                                startY = h * 0.80f,
                                endY = h,
                            ),
                        topLeft = Offset(0f, h * 0.80f),
                        size = Size(w, h * 0.20f),
                    )
                    // 5 Hand-crafted brass diya bowls seated on the ledge
                    val diyaPositions = listOf(0.18f, 0.34f, 0.50f, 0.66f, 0.82f)
                    for (xf in diyaPositions) {
                        val cx = w * xf
                        val cy = h * 0.805f
                        val bowl =
                            ComposePath().apply {
                                moveTo(cx - 22f, cy)
                                quadraticTo(cx, cy + 16f, cx + 22f, cy)
                                lineTo(cx + 15f, cy - 5f)
                                lineTo(cx - 15f, cy - 5f)
                                close()
                            }
                        drawPath(bowl, color = Color(0xFF6B3E26))
                    }
                }

                else -> {
                    // Other archetypes render their dynamic layers live at 60fps
                }
            }
        }

    private fun bakeFilmGrain(seed: Int): ImageBitmap =
        bakeBitmap {
            val rng = Random(seed xor 0x3A5B7C)
            val w = size.width
            val h = size.height
            repeat(1800) {
                val gx = rng.nextFloat() * w
                val gy = rng.nextFloat() * h
                val bright = rng.nextBoolean()
                drawRect(
                    color = if (bright) Color.White.copy(alpha = 0.032f) else Color.Black.copy(alpha = 0.032f),
                    topLeft = Offset(gx, gy),
                    size = Size(1.5f, 1.5f),
                )
            }
        }
}

object SuroArchetypeRenderer {
    fun DrawScope.drawArchetypeWorld(
        baked: SuroBakedArchetypeScene,
        blueprint: SuroSceneBlueprint,
        timeSec: Float,
        worldField: SuroWorldField,
        choreography: SuroActiveChoreography,
        ripples: List<SuroTouchRipple>,
        sparks: List<SuroTouchSpark>,
        qualityTier: SuroQualityTier = SuroQualityTier.HIGH,
    ) {
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return

        val dstSize = IntSize(w.toInt().coerceAtLeast(1), h.toInt().coerceAtLeast(1))
        val particleScale = qualityTier.particleScale
        val motionScale = (1f - worldField.stillness * 0.55f).coerceIn(0.25f, 1.15f)
        val breatheX = sin(timeSec * 0.28f) * w * 0.008f * motionScale + worldField.windX * w * 0.004f
        val breatheY = cos(timeSec * 0.22f) * h * 0.005f * motionScale
        val arcZoom = 1.03f + worldField.energy * 0.025f

        // 1. Baked Backdrop with subtle SuroWorldField-driven camera breathing & arc push-in
        withTransform({
            translate(left = breatheX, top = breatheY)
            scale(scaleX = arcZoom, scaleY = arcZoom, pivot = Offset(w * 0.5f, h * 0.5f))
        }) {
            drawImage(image = baked.backdrop, dstOffset = IntOffset.Zero, dstSize = dstSize)
        }

        // 2. Archetype-specific 60fps living motion layer
        when (blueprint.archetype) {
            SuroSceneArchetype.COZY_RAINY_WINDOW -> drawCozyRainyWindowLive(baked, blueprint, timeSec, worldField, choreography, particleScale)
            SuroSceneArchetype.NEON_HIGHWAY -> drawNeonHighwayLive(blueprint, timeSec, worldField, choreography, particleScale)
            SuroSceneArchetype.DIYA_COURTYARD -> drawDiyaCourtyardLive(baked, blueprint, timeSec, worldField, choreography, particleScale)
            SuroSceneArchetype.COSMIC_NEBULA -> drawCosmicNebulaLive(blueprint, timeSec, worldField, choreography, particleScale)
            SuroSceneArchetype.GOLDEN_MEADOW -> drawGoldenMeadowLive(blueprint, timeSec, worldField, choreography, particleScale)
            SuroSceneArchetype.MOONLIT_MIRROR_LAKE -> drawMoonlitLakeLive(blueprint, timeSec, worldField, choreography, ripples, particleScale)
        }

        // 3. Phase 2 Context-Aware Lyric Choreography + Deterministic VisualMemoryEvent Traces
        drawChoreographyAndMemory(blueprint, timeSec, worldField, choreography, particleScale, qualityTier.enableExtraLighting)
        drawVisualMemoryTraces(blueprint, timeSec, worldField, choreography.memoryEvents)

        // 4. Temporary touch sparks & ripples (strictly separate from song-authored VisualMemoryEvent)
        drawTouchInteractions(blueprint, timeSec, ripples, sparks)

        // 5. Subtle studio film grain & soft vignette
        drawImage(image = baked.grain, dstOffset = IntOffset.Zero, dstSize = dstSize, alpha = 0.65f)
        drawRect(
            brush =
                Brush.radialGradient(
                    colors = listOf(Color.Transparent, Color(0x6602040A)),
                    center = Offset(w * 0.5f, h * 0.48f),
                    radius = max(w, h) * 0.78f,
                ),
            size = size,
        )
    }

    private fun DrawScope.drawCozyRainyWindowLive(
        baked: SuroBakedArchetypeScene,
        blueprint: SuroSceneBlueprint,
        timeSec: Float,
        worldField: SuroWorldField,
        choreography: SuroActiveChoreography,
        particleScale: Float,
    ) {
        val w = size.width
        val h = size.height
        val p = blueprint.palette
        val dstSize = IntSize(w.toInt().coerceAtLeast(1), h.toInt().coerceAtLeast(1))

        // Exterior rain streaks visible through glass before window mullions
        val rainBoost =
            if (choreography.primary == SuroSemanticEventType.WEATHER_RAIN) {
                1f + choreography.primaryIntensity * 0.9f
            } else {
                1f + choreography.memory.lingeringRain * 0.45f
            }
        val streakCount = (34 * particleScale * rainBoost).toInt().coerceIn(14, 72)
        for (i in 0 until streakCount) {
            val h1 = hashFloat(i * 19 + blueprint.seed)
            val h2 = hashFloat(i * 37 + blueprint.seed + 7)
            val speed = (0.42f + h2 * 0.55f) * worldField.gravity
            val yFrac = ((timeSec * speed + h1) % 1f)
            val rx = w * (0.19f + hashFloat(i * 53 + 11) * 0.70f)
            val ry = h * (0.10f + yFrac * 0.66f)
            val len = 16f + h2 * 24f
            drawLine(
                color = p.coolAccent.copy(alpha = 0.16f + h1 * 0.14f),
                start = Offset(rx, ry),
                end = Offset(rx - len * (0.18f + worldField.windX * 0.28f), ry + len),
                strokeWidth = 1.2f,
                cap = StrokeCap.Round,
            )
        }

        // Baked interior room frame, wooden sill & bedside lamp
        drawImage(image = baked.architecture, dstOffset = IntOffset.Zero, dstSize = dstSize)

        // Sliding glass raindrops clinging to the windowpane
        val dropCount = (22 * particleScale * rainBoost).toInt().coerceIn(10, 44)
        for (i in 0 until dropCount) {
            val s1 = hashFloat(i * 29 + blueprint.seed)
            val s2 = hashFloat(i * 61 + 3)
            val gx = w * (0.21f + s1 * 0.66f)
            val gy = h * (0.11f + ((timeSec * (0.045f + s2 * 0.07f) + s2) % 0.63f))
            val r = 2.2f + s2 * 3.0f
            drawCircle(Color.White.copy(alpha = 0.24f), radius = r, center = Offset(gx, gy))
            drawCircle(p.warmAccent.copy(alpha = 0.20f), radius = r * 0.55f, center = Offset(gx - r * 0.2f, gy - r * 0.2f))
        }

        // Warm living lamp glow radiating onto wall & sill
        val flicker = (0.86f + worldField.lightIntensity * 0.20f) + sin(timeSec * 4.2f) * 0.04f + cos(timeSec * 7.1f) * 0.02f
        val lampGlowCenter = Offset(w * 0.22f, h * 0.68f)
        drawCircle(
            brush =
                Brush.radialGradient(
                    colors =
                        listOf(
                            p.warmAccent.copy(alpha = 0.44f * flicker),
                            p.warmAccent.copy(alpha = 0.16f * flicker),
                            Color.Transparent,
                        ),
                    center = lampGlowCenter,
                    radius = w * 0.56f,
                ),
            radius = w * 0.56f,
            center = lampGlowCenter,
            blendMode = BlendMode.Screen,
        )
    }

    private fun DrawScope.drawNeonHighwayLive(
        blueprint: SuroSceneBlueprint,
        timeSec: Float,
        worldField: SuroWorldField,
        choreography: SuroActiveChoreography,
        particleScale: Float,
    ) {
        val w = size.width
        val h = size.height
        val p = blueprint.palette
        val vpX = w * 0.50f + sin(timeSec * 0.45f) * w * 0.014f
        val vpY = h * 0.54f

        // Moving perspective center lane markers
        val dashCount = 9
        for (i in 0 until dashCount) {
            val phase = ((timeSec * (0.55f + worldField.energy * 0.45f) + i.toFloat() / dashCount) % 1f)
            val z0 = phase.pow(2.4f)
            val z1 = (phase + 0.055f).coerceAtMost(1f).pow(2.4f)
            val y0 = vpY + (h - vpY) * z0
            val y1 = vpY + (h - vpY) * z1
            val stroke = 1.5f + z0 * 6.5f
            drawLine(
                color = p.warmAccent.copy(alpha = (0.18f + z0 * 0.72f).coerceIn(0f, 0.9f)),
                start = Offset(vpX, y0),
                end = Offset(vpX, y1),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }

        // Receding roadside neon streetlamps on both sides
        val poleCount = 6
        for (i in 0 until poleCount) {
            val phase = ((timeSec * 0.42f + i.toFloat() / poleCount) % 1f)
            val z = phase.pow(2.2f)
            val baseY = vpY + (h - vpY) * z
            val poleHeight = (22f + z * h * 0.34f)
            val leftX = vpX - (w * 0.07f + z * w * 0.56f)
            val rightX = vpX + (w * 0.07f + z * w * 0.56f)
            val alpha = (0.12f + z * 0.80f).coerceIn(0f, 0.92f)

            drawLine(
                color = Color(0xFF1A1C2E).copy(alpha = alpha),
                start = Offset(leftX, baseY),
                end = Offset(leftX, baseY - poleHeight),
                strokeWidth = 1.5f + z * 3.5f,
            )
            drawLine(
                color = Color(0xFF1A1C2E).copy(alpha = alpha),
                start = Offset(rightX, baseY),
                end = Offset(rightX, baseY - poleHeight),
                strokeWidth = 1.5f + z * 3.5f,
            )

            val glowR = 14f + z * 46f
            drawCircle(
                brush =
                    Brush.radialGradient(
                        colors = listOf(p.coolAccent.copy(alpha = alpha * 0.72f), Color.Transparent),
                        center = Offset(leftX, baseY - poleHeight),
                        radius = glowR,
                    ),
                radius = glowR,
                center = Offset(leftX, baseY - poleHeight),
                blendMode = BlendMode.Screen,
            )
            drawCircle(
                brush =
                    Brush.radialGradient(
                        colors = listOf(p.warmAccent.copy(alpha = alpha * 0.72f), Color.Transparent),
                        center = Offset(rightX, baseY - poleHeight),
                        radius = glowR,
                    ),
                radius = glowR,
                center = Offset(rightX, baseY - poleHeight),
                blendMode = BlendMode.Screen,
            )
        }

        // Streaking crimson tail-light trails along the right lane
        val trailCount = (10 * particleScale).toInt().coerceAtLeast(5)
        for (i in 0 until trailCount) {
            val phase = ((timeSec * 0.58f + i * 0.13f) % 1f)
            val z0 = phase.pow(2.3f)
            val z1 = (phase + 0.09f).coerceAtMost(1f).pow(2.3f)
            val laneOffset = if (i % 2 == 0) 0.18f else 0.30f
            val x0 = vpX + (w * 0.03f + z0 * w * laneOffset)
            val y0 = vpY + (h - vpY) * z0
            val x1 = vpX + (w * 0.03f + z1 * w * laneOffset)
            val y1 = vpY + (h - vpY) * z1
            drawLine(
                color = Color(0xFFFF3D6E).copy(alpha = 0.25f + z0 * 0.65f),
                start = Offset(x0, y0),
                end = Offset(x1, y1),
                strokeWidth = 2f + z0 * 5f,
                cap = StrokeCap.Round,
                blendMode = BlendMode.Screen,
            )
        }
        // Subtle wet-asphalt reflection shimmer
        val shimmerAlpha = 0.10f + worldField.eventPulse * 0.14f + (if (choreography.primary == SuroSemanticEventType.WARM_LIGHT) 0.10f else 0f)
        drawRect(
            brush =
                Brush.verticalGradient(
                    colors = listOf(p.warmAccent.copy(alpha = shimmerAlpha), Color.Transparent),
                    startY = vpY,
                    endY = h,
                ),
            topLeft = Offset(0f, vpY),
            size = Size(w, h - vpY),
            blendMode = BlendMode.Screen,
        )
    }

    private fun DrawScope.drawDiyaCourtyardLive(
        baked: SuroBakedArchetypeScene,
        blueprint: SuroSceneBlueprint,
        timeSec: Float,
        worldField: SuroWorldField,
        choreography: SuroActiveChoreography,
        particleScale: Float,
    ) {
        val w = size.width
        val h = size.height
        val p = blueprint.palette
        val dstSize = IntSize(w.toInt().coerceAtLeast(1), h.toInt().coerceAtLeast(1))

        // Subtle rising incense smoke curls behind the arch ledge
        val curlCount = (4 * particleScale).toInt().coerceAtLeast(2)
        for (c in 0 until curlCount) {
            val baseX = w * (0.28f + c * 0.16f)
            val smokePath = ComposePath()
            smokePath.moveTo(baseX, h * 0.79f)
            for (step in 1..7) {
                val frac = step / 7f
                val sy = h * (0.79f - frac * 0.34f)
                val sx = baseX + worldField.windX * frac * 34f + sin(timeSec * 0.9f + frac * 5f + c * 1.4f) * (12f + frac * 20f)
                smokePath.lineTo(sx, sy)
            }
            drawPath(
                path = smokePath,
                color = p.cloudRim.copy(alpha = 0.11f),
                style = Stroke(width = 7f, cap = StrokeCap.Round),
            )
        }

        // Baked sandstone arch + ledge + brass diya bowls
        drawImage(image = baked.architecture, dstOffset = IntOffset.Zero, dstSize = dstSize)

        // Flickering living flames & warm radial halos on all 5 foreground diyas
        val diyaPositions = listOf(0.18f, 0.34f, 0.50f, 0.66f, 0.82f)
        val warmBoost = (0.88f + worldField.lightIntensity * 0.28f) * (if (choreography.primary == SuroSemanticEventType.WARM_LIGHT) 1.22f else 1f)
        for ((idx, xf) in diyaPositions.withIndex()) {
            val cx = w * xf
            val cy = h * 0.795f
            val flicker = 0.90f + sin(timeSec * 6.5f + idx * 1.7f) * 0.08f + cos(timeSec * 11f + idx) * 0.04f
            val sway = sin(timeSec * 4.2f + idx * 2.1f) * 2.4f

            // Radiant amber halo
            val haloR = w * 0.16f * flicker * warmBoost
            drawCircle(
                brush =
                    Brush.radialGradient(
                        colors =
                            listOf(
                                Color(0xFFFFD88A).copy(alpha = 0.42f * flicker),
                                p.warmAccent.copy(alpha = 0.16f * flicker),
                                Color.Transparent,
                            ),
                        center = Offset(cx, cy - 12f),
                        radius = haloR,
                    ),
                radius = haloR,
                center = Offset(cx, cy - 12f),
                blendMode = BlendMode.Screen,
            )
            // Outer tear-drop flame
            val flameH = 22f * flicker * warmBoost
            val flamePath =
                ComposePath().apply {
                    moveTo(cx, cy + 2f)
                    cubicTo(cx - 10f, cy - flameH * 0.35f, cx - 6f + sway, cy - flameH * 0.82f, cx + sway, cy - flameH)
                    cubicTo(cx + 6f + sway, cy - flameH * 0.82f, cx + 10f, cy - flameH * 0.35f, cx, cy + 2f)
                    close()
                }
            drawPath(flamePath, color = p.warmAccent.copy(alpha = 0.94f))
            // Bright white-gold core
            drawCircle(Color(0xFFFFFCE0), radius = 4.2f * flicker, center = Offset(cx + sway * 0.25f, cy - 6f))
        }
    }

    private fun DrawScope.drawCosmicNebulaLive(
        blueprint: SuroSceneBlueprint,
        timeSec: Float,
        worldField: SuroWorldField,
        choreography: SuroActiveChoreography,
        particleScale: Float,
    ) {
        val w = size.width
        val h = size.height
        val p = blueprint.palette
        val core = Offset(w * 0.52f, h * 0.58f)

        // Tilted rotating orbital nebula rings
        val ringRadii = listOf(w * 0.22f, w * 0.36f, w * 0.50f)
        for ((idx, rad) in ringRadii.withIndex()) {
            val angleDeg = -22f + idx * 14f + sin(timeSec * 0.18f + idx) * 6f
            withTransform({
                rotate(degrees = angleDeg, pivot = core)
                scale(scaleX = 1.25f, scaleY = 0.42f, pivot = core)
            }) {
                drawCircle(
                    color = (if (idx % 2 == 0) p.coolAccent else p.warmAccent).copy(alpha = 0.26f - idx * 0.05f),
                    radius = rad,
                    center = core,
                    style = Stroke(width = 2.4f),
                )
            }
        }

        // Orbiting glowing stardust & crystalline fragments
        val fragCount = (28 * particleScale).toInt().coerceAtLeast(12)
        val starBoost = if (choreography.primary == SuroSemanticEventType.CELESTIAL_GLOW) 1.35f else 1f
        val nodes = ArrayList<Offset>(6)
        for (i in 0 until fragCount) {
            val orbitR = w * (0.14f + hashFloat(i * 17 + blueprint.seed) * 0.46f)
            val speed = (0.08f + worldField.energy * 0.12f + hashFloat(i * 31) * 0.14f) * (if (i % 2 == 0) 1f else -1f)
            val ang = timeSec * speed + hashFloat(i * 43) * (2f * PI.toFloat())
            val fx = core.x + cos(ang) * orbitR * 1.15f
            val fy = core.y + sin(ang) * orbitR * 0.72f
            if (i < 6) nodes.add(Offset(fx, fy))
            val r = (2.0f + hashFloat(i * 59) * 3.2f) * starBoost
            val col = if (i % 3 == 0) p.warmAccent else p.coolAccent
            drawCircle(col.copy(alpha = 0.76f), radius = r, center = Offset(fx, fy), blendMode = BlendMode.Screen)
        }

        // Delicate constellation threads between nearby orbital nodes
        for (i in 0 until nodes.lastIndex) {
            drawLine(
                color = p.cloudRim.copy(alpha = 0.16f),
                start = nodes[i],
                end = nodes[i + 1],
                strokeWidth = 1f,
            )
        }
    }

    private fun DrawScope.drawGoldenMeadowLive(
        blueprint: SuroSceneBlueprint,
        timeSec: Float,
        worldField: SuroWorldField,
        choreography: SuroActiveChoreography,
        particleScale: Float,
    ) {
        val w = size.width
        val h = size.height
        val p = blueprint.palette

        // Soft diagonal golden sunbeams slanting from top-right
        for (i in 0 until 3) {
            val rayPath =
                ComposePath().apply {
                    val startX = w * (0.64f + i * 0.14f)
                    moveTo(startX, h * 0.36f)
                    lineTo(startX + w * 0.08f, h * 0.36f)
                    lineTo(startX - w * 0.36f, h * 0.96f)
                    lineTo(startX - w * 0.50f, h * 0.96f)
                    close()
                }
            val pulse = 0.09f + sin(timeSec * 0.6f + i * 1.3f) * 0.03f
            drawPath(
                rayPath,
                brush = Brush.verticalGradient(listOf(p.warmAccent.copy(alpha = pulse), Color.Transparent)),
                blendMode = BlendMode.Screen,
            )
        }

        // Low-angle macro foreground: swaying backlit wild grass blades & delicate meadow stems
        val bladeCount = (38 * particleScale).toInt().coerceAtLeast(18)
        for (i in 0 until bladeCount) {
            val bx = w * (i.toFloat() / bladeCount + (hashFloat(i * 23) - 0.5f) * 0.03f)
            val bh = h * (0.14f + hashFloat(i * 41 + blueprint.seed) * 0.17f)
            val sway = worldField.windX * (26f + bh * 0.14f) + sin(timeSec * (1.1f + worldField.energy * 0.6f) + i * 0.5f) * (14f + bh * 0.07f)
            val bladePath =
                ComposePath().apply {
                    moveTo(bx, h + 10f)
                    quadraticTo(bx + sway * 0.45f, h - bh * 0.55f, bx + sway, h - bh)
                }
            val col = if (i % 4 == 0) p.warmAccent.copy(alpha = 0.52f) else p.waterDeep.copy(alpha = 0.88f)
            drawPath(
                bladePath,
                color = col,
                style = Stroke(width = 2.6f + hashFloat(i * 19) * 2.4f, cap = StrokeCap.Round),
            )
        }

        // Drifting golden sunlit pollen / meadow bokeh
        val pollenCount = (24 * particleScale).toInt().coerceAtLeast(12)
        val bloomBoost = if (choreography.primary == SuroSemanticEventType.NATURE_BLOOM) 1.35f else 1f
        for (i in 0 until pollenCount) {
            val px = ((w * hashFloat(i * 31) + timeSec * (12f + hashFloat(i * 17) * 18f)) % (w + 40f)) - 20f
            val py = h * (0.42f + hashFloat(i * 47) * 0.48f) + sin(timeSec * 1.1f + i) * 14f
            val r = (2.2f + hashFloat(i * 61) * 4.5f) * bloomBoost
            drawCircle(
                color = Color(0xFFFFE5A8).copy(alpha = 0.34f + sin(timeSec * 1.7f + i) * 0.14f),
                radius = r,
                center = Offset(px, py),
                blendMode = BlendMode.Screen,
            )
        }
    }

    private fun DrawScope.drawMoonlitLakeLive(
        blueprint: SuroSceneBlueprint,
        timeSec: Float,
        worldField: SuroWorldField,
        choreography: SuroActiveChoreography,
        ripples: List<SuroTouchRipple>,
        particleScale: Float,
    ) {
        val w = size.width
        val h = size.height
        val p = blueprint.palette
        val waterY = h * 0.64f
        val moonX = w * 0.72f

        // Shimmering broken moonlight reflection ribbons across the mirror lake
        val ribCount = (22 * particleScale).toInt().coerceAtLeast(12)
        for (i in 0 until ribCount) {
            val frac = i.toFloat() / ribCount
            val ry = waterY + 8f + frac * (h - waterY - 14f)
            val halfW = (18f + frac * 54f) * (0.75f + sin(timeSec * 2.2f + i * 0.9f) * 0.25f)
            val drift = sin(timeSec * (1.2f + worldField.energy * 0.7f) + i * 1.3f) * (8f + worldField.eventPulse * 6f)
            val alpha = (0.44f - frac * 0.28f).coerceIn(0.08f, 0.50f)
            drawLine(
                color = Color(0xFFEAF4FF).copy(alpha = alpha),
                start = Offset(moonX - halfW + drift, ry),
                end = Offset(moonX + halfW + drift, ry),
                strokeWidth = 1.6f + frac * 2.4f,
                cap = StrokeCap.Round,
                blendMode = BlendMode.Screen,
            )
        }

        // Shoreline drifting fireflies / silver motes
        val moteCount = (18 * particleScale).toInt().coerceAtLeast(8)
        for (i in 0 until moteCount) {
            val mx = w * hashFloat(i * 37 + blueprint.seed) + sin(timeSec * 0.7f + i) * 18f
            val my = waterY - h * 0.08f + cos(timeSec * 0.9f + i * 1.4f) * h * 0.06f
            val glow = (0.35f + sin(timeSec * 2.4f + i) * 0.30f).coerceIn(0.1f, 0.75f)
            drawCircle(
                color = (if (i % 2 == 0) p.warmAccent else p.coolAccent).copy(alpha = glow),
                radius = 2.4f,
                center = Offset(mx, my),
                blendMode = BlendMode.Screen,
            )
        }

        // Expanding water ripples on tap
        for (rip in ripples) {
            val age = timeSec - rip.createdAtSec
            if (age in 0f..2.2f) {
                val prog = age / 2.2f
                val cx = rip.xFrac * w
                val cy = max(rip.yFrac * h, waterY + 6f)
                val rx = 14f + prog * 92f
                val ry = rx * 0.28f
                drawOval(
                    color = p.coolAccent.copy(alpha = (1f - prog) * 0.52f),
                    topLeft = Offset(cx - rx, cy - ry),
                    size = Size(rx * 2f, ry * 2f),
                    style = Stroke(width = 1.8f * (1f - prog * 0.5f)),
                )
            }
        }
        // Subtle celestial boost on moonlit chorus
        if (choreography.primary == SuroSemanticEventType.CELESTIAL_GLOW) {
            drawCircle(
                brush =
                    Brush.radialGradient(
                        colors = listOf(p.coolAccent.copy(alpha = 0.22f * choreography.primaryIntensity), Color.Transparent),
                        center = Offset(moonX, h * 0.20f),
                        radius = w * 0.44f,
                    ),
                radius = w * 0.44f,
                center = Offset(moonX, h * 0.20f),
                blendMode = BlendMode.Screen,
            )
        }
    }

    /**
     * Phase 2 Context-Aware Visual Events + Deterministic Persistent Visual Event Memory.
     */
    private fun DrawScope.drawChoreographyAndMemory(
        blueprint: SuroSceneBlueprint,
        timeSec: Float,
        worldField: SuroWorldField,
        choreography: SuroActiveChoreography,
        particleScale: Float,
        enableExtraLighting: Boolean,
    ) {
        val mem = choreography.memory

        // 1. 2.5D Layered Petals (Active NATURE_BLOOM or lingering petals memory)
        val petalStrength =
            max(
                if (choreography.primary == SuroSemanticEventType.NATURE_BLOOM) choreography.primaryIntensity else 0f,
                mem.lingeringPetals * 0.52f,
            )
        if (petalStrength > 0.06f) {
            drawLayered25DPetals(blueprint, timeSec, worldField, petalStrength, particleScale)
        }

        // 2. Floating Calligraphic Ink Ribbon (Active WRITING_INK or lingering ink motes)
        val inkStrength =
            max(
                if (choreography.primary == SuroSemanticEventType.WRITING_INK) choreography.primaryIntensity else 0f,
                mem.lingeringInkMotes * 0.45f,
            )
        if (inkStrength > 0.06f) {
            drawInkRibbon(blueprint, timeSec, inkStrength)
        }

        // 3. Weather Rain Intensification (for non-window worlds; window handles rain behind glass)
        if (blueprint.archetype != SuroSceneArchetype.COZY_RAINY_WINDOW) {
            val rainStrength =
                max(
                    if (choreography.primary == SuroSemanticEventType.WEATHER_RAIN) choreography.primaryIntensity else 0f,
                    mem.lingeringRain * 0.42f,
                )
            if (rainStrength > 0.08f) {
                drawAmbientRainOverlay(blueprint, timeSec, worldField, rainStrength, particleScale)
            }
        }

        // 4. Contextual Celestial Starlight (stays outside window frame if in Cozy Rainy Window)
        val starStrength =
            max(
                if (choreography.primary == SuroSemanticEventType.CELESTIAL_GLOW) choreography.primaryIntensity else 0f,
                mem.lingeringStarlight * 0.48f,
            )
        if (starStrength > 0.08f) {
            drawCelestialStarlight(blueprint, timeSec, starStrength, particleScale)
        }

        // 5. Warm Illumination & Rising Embers (WARM_LIGHT / EMOTION_PULSE / lingering embers)
        val warmStrength =
            max(
                when (choreography.primary) {
                    SuroSemanticEventType.WARM_LIGHT, SuroSemanticEventType.EMOTION_PULSE -> choreography.primaryIntensity
                    else -> 0f
                },
                mem.lingeringEmbers * 0.48f,
            )
        if (warmStrength > 0.08f) {
            drawWarmGlowAndEmbers(
                blueprint = blueprint,
                timeSec = timeSec,
                strength = warmStrength,
                isHeartbeat = choreography.primary == SuroSemanticEventType.EMOTION_PULSE,
                particleScale = particleScale,
            )
        }

        // 6. Emotional Stillness Cool-Down
        if (choreography.primary == SuroSemanticEventType.EMOTION_STILLNESS && choreography.primaryIntensity > 0.08f) {
            drawRect(
                color = Color(0xFF0A142E).copy(alpha = 0.22f * choreography.primaryIntensity),
                size = size,
            )
        }

        // 7. Spiritual Volumetric Light Rays (gated by AdaptivePerformanceGovernor lighting tier)
        if (enableExtraLighting && choreography.primary == SuroSemanticEventType.SPIRITUAL_RAYS && choreography.primaryIntensity > 0.08f) {
            drawSpiritualLightRays(blueprint, timeSec, choreography.primaryIntensity * worldField.lightIntensity)
        }

        // 8. Nostalgic Memory Bokeh Echoes
        val bokehStrength =
            max(
                if (choreography.primary == SuroSemanticEventType.MEMORY_MOTIF) choreography.primaryIntensity else 0f,
                mem.lingeringMemoryBokeh * 0.50f,
            )
        if (bokehStrength > 0.08f) {
            drawMemoryBokeh(blueprint, timeSec, bokehStrength, particleScale)
        }
    }

    /**
     * 2.5D depth-layered petals with soft gradient shading, gentle wind arc, and zero heavy shaders.
     */
    private fun DrawScope.drawLayered25DPetals(
        blueprint: SuroSceneBlueprint,
        timeSec: Float,
        worldField: SuroWorldField,
        strength: Float,
        particleScale: Float,
    ) {
        val w = size.width
        val h = size.height
        val count = (20 * strength * particleScale).toInt().coerceIn(5, 28)
        val baseWarm = lerp(blueprint.palette.warmAccent, Color(0xFFFFB7C5), 0.55f)
        val baseHighlight = Color(0xFFFFE9F0)

        for (i in 0 until count) {
            val depth = 0.55f + hashFloat(i * 19 + blueprint.seed) * 0.85f
            val speedY = (32f + hashFloat(i * 31) * 44f) * depth * worldField.gravity
            val xSeed = hashFloat(i * 47 + 5) * w
            val y = ((timeSec * speedY + hashFloat(i * 23) * h) % (h + 60f)) - 30f
            val windDrift = timeSec * (12f + worldField.windX * 26f)
            val x = (xSeed + sin(timeSec * (1.1f + depth * 0.5f) + i * 1.4f) * (28f * depth) + windDrift) % (w + 50f) - 25f
            val rotDeg = (timeSec * (28f + i % 5 * 9f) + i * 37f) % 360f
            val rx = (6.5f + depth * 4.5f)
            val ry = rx * 0.58f
            val alpha = (0.34f + depth * 0.42f) * strength

            withTransform({
                translate(left = x, top = y)
                rotate(degrees = rotDeg)
            }) {
                drawOval(
                    brush = Brush.linearGradient(listOf(baseHighlight.copy(alpha = alpha), baseWarm.copy(alpha = alpha * 0.85f))),
                    topLeft = Offset(-rx, -ry),
                    size = Size(rx * 2f, ry * 2f),
                )
            }
        }
    }

    private fun DrawScope.drawInkRibbon(
        blueprint: SuroSceneBlueprint,
        timeSec: Float,
        strength: Float,
    ) {
        val w = size.width
        val h = size.height
        val centerY = h * (blueprint.lyricSafeYFrac + 0.08f)
        val path = ComposePath()
        for (step in 0..16) {
            val frac = step / 16f
            val x = w * (0.06f + frac * 0.88f)
            val y = centerY + sin(frac * 5.2f - timeSec * 1.4f) * 26f * strength
            if (step == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            brush =
                Brush.horizontalGradient(
                    colors =
                        listOf(
                            Color.Transparent,
                            blueprint.palette.cloudRim.copy(alpha = 0.34f * strength),
                            blueprint.palette.warmAccent.copy(alpha = 0.28f * strength),
                            Color.Transparent,
                        ),
                ),
            style = Stroke(width = 3.2f, cap = StrokeCap.Round),
            blendMode = BlendMode.Screen,
        )
    }

    private fun DrawScope.drawAmbientRainOverlay(
        blueprint: SuroSceneBlueprint,
        timeSec: Float,
        worldField: SuroWorldField,
        strength: Float,
        particleScale: Float,
    ) {
        val w = size.width
        val h = size.height
        val count = (42 * strength * particleScale).toInt().coerceIn(12, 64)
        for (i in 0 until count) {
            val h1 = hashFloat(i * 29 + blueprint.seed)
            val h2 = hashFloat(i * 43 + 9)
            val x = h1 * w
            val y = ((timeSec * (480f + h2 * 320f) * worldField.gravity + h2 * h) % (h + 40f)) - 20f
            val len = 18f + h2 * 22f
            drawLine(
                color = blueprint.palette.coolAccent.copy(alpha = (0.14f + h1 * 0.20f) * strength),
                start = Offset(x, y),
                end = Offset(x - len * (0.20f + worldField.windX * 0.30f), y + len),
                strokeWidth = 1.25f,
                cap = StrokeCap.Round,
            )
        }
    }

    private fun DrawScope.drawCelestialStarlight(
        blueprint: SuroSceneBlueprint,
        timeSec: Float,
        strength: Float,
        particleScale: Float,
    ) {
        val w = size.width
        val h = size.height
        val minX = if (blueprint.archetype == SuroSceneArchetype.COZY_RAINY_WINDOW) w * 0.20f else w * 0.04f
        val maxX = if (blueprint.archetype == SuroSceneArchetype.COZY_RAINY_WINDOW) w * 0.88f else w * 0.96f
        val maxY = if (blueprint.archetype == SuroSceneArchetype.COZY_RAINY_WINDOW) h * 0.46f else h * 0.56f
        val count = (18 * strength * particleScale).toInt().coerceIn(6, 26)
        for (i in 0 until count) {
            val sx = minX + hashFloat(i * 37 + blueprint.seed) * (maxX - minX)
            val sy = h * 0.10f + hashFloat(i * 61 + 5) * (maxY - h * 0.10f)
            val twinkle = 0.45f + sin(timeSec * (2.6f + hashFloat(i * 17) * 2.2f) + i) * 0.45f
            val r = 1.6f + hashFloat(i * 11) * 2.4f
            drawCircle(
                color = Color(0xFFF4F9FF).copy(alpha = twinkle * strength * 0.85f),
                radius = r,
                center = Offset(sx, sy),
                blendMode = BlendMode.Screen,
            )
        }
    }

    private fun DrawScope.drawWarmGlowAndEmbers(
        blueprint: SuroSceneBlueprint,
        timeSec: Float,
        strength: Float,
        isHeartbeat: Boolean,
        particleScale: Float,
    ) {
        val w = size.width
        val h = size.height
        val pulse = if (isHeartbeat) 0.72f + abs(sin(timeSec * 3.1f)) * 0.35f else 1f
        drawCircle(
            brush =
                Brush.radialGradient(
                    colors = listOf(blueprint.palette.warmAccent.copy(alpha = 0.20f * strength * pulse), Color.Transparent),
                    center = Offset(w * 0.5f, h * 0.62f),
                    radius = w * 0.68f,
                ),
            radius = w * 0.68f,
            center = Offset(w * 0.5f, h * 0.62f),
            blendMode = BlendMode.Screen,
        )
        val count = (16 * strength * particleScale).toInt().coerceIn(5, 24)
        for (i in 0 until count) {
            val ex = w * hashFloat(i * 23 + blueprint.seed) + sin(timeSec * 1.4f + i) * 16f
            val ey = h - ((timeSec * (34f + hashFloat(i * 41) * 42f) + hashFloat(i * 19) * h) % h)
            drawCircle(
                color = blueprint.palette.warmAccent.copy(alpha = 0.65f * strength),
                radius = 1.8f + hashFloat(i * 53) * 2.2f,
                center = Offset(ex, ey),
                blendMode = BlendMode.Screen,
            )
        }
    }

    private fun DrawScope.drawSpiritualLightRays(
        blueprint: SuroSceneBlueprint,
        timeSec: Float,
        strength: Float,
    ) {
        val w = size.width
        val h = size.height
        for (i in 0 until 4) {
            val cx = w * (0.20f + i * 0.20f) + sin(timeSec * 0.4f + i) * 18f
            val rayW = w * 0.08f
            drawRect(
                brush =
                    Brush.verticalGradient(
                        colors =
                            listOf(
                                Color(0xFFFFF4D6).copy(alpha = 0.16f * strength),
                                blueprint.palette.warmAccent.copy(alpha = 0.06f * strength),
                                Color.Transparent,
                            ),
                    ),
                topLeft = Offset(cx - rayW * 0.5f, 0f),
                size = Size(rayW, h * 0.78f),
                blendMode = BlendMode.Screen,
            )
        }
    }

    private fun DrawScope.drawMemoryBokeh(
        blueprint: SuroSceneBlueprint,
        timeSec: Float,
        strength: Float,
        particleScale: Float,
    ) {
        val w = size.width
        val h = size.height
        val count = (12 * strength * particleScale).toInt().coerceIn(4, 18)
        for (i in 0 until count) {
            val bx = w * hashFloat(i * 41 + blueprint.seed) + cos(timeSec * 0.5f + i) * 20f
            val by = h - ((timeSec * (16f + hashFloat(i * 17) * 22f) + hashFloat(i * 29) * h) % h)
            val r = 10f + hashFloat(i * 53) * 20f
            val c = if (i % 2 == 0) blueprint.palette.warmAccent else blueprint.palette.cloudRim
            drawCircle(
                brush = Brush.radialGradient(listOf(c.copy(alpha = 0.22f * strength), Color.Transparent), Offset(bx, by), r),
                radius = r,
                center = Offset(bx, by),
                blendMode = BlendMode.Screen,
            )
        }
    }

    /**
     * Renders deterministic, lightweight VisualMemoryEvent traces (no pixel buffer storage).
     * On Mirror Lake, draws lingering golden/silver reflection echoes on the water surface;
     * in other worlds, renders subtle atmospheric memory rings anchored at each event point.
     */
    private fun DrawScope.drawVisualMemoryTraces(
        blueprint: SuroSceneBlueprint,
        timeSec: Float,
        worldField: SuroWorldField,
        memoryEvents: List<VisualMemoryEvent>,
    ) {
        if (memoryEvents.isEmpty()) return
        val w = size.width
        val h = size.height
        val isLake = blueprint.archetype == SuroSceneArchetype.MOONLIT_MIRROR_LAKE
        val pulseLift = 1f + worldField.eventPulse * 0.25f

        for (ev in memoryEvents) {
            val strength = (ev.intensity * 0.42f * pulseLift).coerceIn(0f, 0.52f)
            if (strength < 0.04f) continue
            val cx = ev.anchorX * w
            val cy = if (isLake) h * (0.68f + ev.anchorY * 0.24f) else ev.anchorY * h
            val col =
                when (ev.eventType) {
                    SuroSemanticEventType.WARM_LIGHT,
                    SuroSemanticEventType.SPIRITUAL_RAYS,
                    SuroSemanticEventType.MEMORY_MOTIF,
                    -> blueprint.palette.warmAccent
                    else -> blueprint.palette.coolAccent
                }
            if (isLake) {
                val rx = 24f + (1f - ev.intensity) * 56f + sin(timeSec * 1.3f + cx) * 4f
                val ry = rx * 0.22f
                drawOval(
                    color = col.copy(alpha = strength),
                    topLeft = Offset(cx - rx, cy - ry),
                    size = Size(rx * 2f, ry * 2f),
                    style = Stroke(width = 1.4f),
                )
            } else {
                val rad = 18f + (1f - ev.intensity) * 30f
                drawCircle(
                    brush = Brush.radialGradient(listOf(col.copy(alpha = strength * 0.55f), Color.Transparent), Offset(cx, cy), rad),
                    radius = rad,
                    center = Offset(cx, cy),
                    blendMode = BlendMode.Screen,
                )
            }
        }
    }

    private fun DrawScope.drawTouchInteractions(
        blueprint: SuroSceneBlueprint,
        timeSec: Float,
        ripples: List<SuroTouchRipple>,
        sparks: List<SuroTouchSpark>,
    ) {
        val w = size.width
        val h = size.height
        if (blueprint.archetype != SuroSceneArchetype.MOONLIT_MIRROR_LAKE) {
            for (rip in ripples) {
                val age = timeSec - rip.createdAtSec
                if (age in 0f..1.6f) {
                    val prog = age / 1.6f
                    drawCircle(
                        color = blueprint.palette.warmAccent.copy(alpha = (1f - prog) * 0.36f),
                        radius = 12f + prog * 68f,
                        center = Offset(rip.xFrac * w, rip.yFrac * h),
                        style = Stroke(width = 1.6f),
                    )
                }
            }
        }
        for (sp in sparks) {
            val age = timeSec - sp.createdAtSec
            if (age in 0f..1.5f) {
                val alpha = (1f - age / 1.5f).coerceIn(0f, 1f)
                val sx = sp.x + sp.vx * age
                val sy = sp.y + sp.vy * age + 0.5f * sp.gravity * age * age
                drawCircle(
                    color = sp.color.copy(alpha = alpha * 0.85f),
                    radius = sp.size * (0.6f + alpha * 0.5f),
                    center = Offset(sx, sy),
                    blendMode = BlendMode.Screen,
                )
            }
        }
    }

    private fun hashFloat(n: Int): Float {
        var x = n
        x = (x xor (x ushr 16)) * 0x45d9f3b
        x = (x xor (x ushr 16)) * 0x45d9f3b
        x = x xor (x ushr 16)
        return (abs(x) % 10_000) / 10_000f
    }
}
