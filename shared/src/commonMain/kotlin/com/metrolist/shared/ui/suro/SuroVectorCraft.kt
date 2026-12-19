package com.metrolist.shared.ui.suro

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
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
import androidx.compose.ui.graphics.drawscope.clipPath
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

/**
 * Suro — 5-Layer Modular Combinatorial Anime-Studio Renderer (40,960+ Visual Realities).
 *
 * 100% Pure Kotlin Multiplatform (Android Skia + iOS Metal Skia + Desktop Skia):
 * Pre-bakes 6 painterly ImageBitmaps ONCE per song on Dispatchers.Default via CanvasDrawScope:
 *   sky, moon, cloudsFar, cloudsNear, modular(farHorizon + heroStructure), grain
 * Then renders real-time 60fps living cinema:
 *   aurora, twinkling stars, shooting stars, parallax clouds, volumetric crepuscular rays,
 *   horizontal broken specular water reflections, modular living hero, modular impossible physics,
 *   climax reverse-gravity light ribbons, foreground parallax, and zone-aware touch sparks.
 */
data class SuroBakedWorldBitmaps(
    val blueprintKey: String,
    val width: Int,
    val height: Int,
    val sky: ImageBitmap,
    val moon: ImageBitmap,
    val cloudsFar: ImageBitmap,
    val cloudsNear: ImageBitmap,
    val midground: ImageBitmap,
    val grain: ImageBitmap,
)

data class SuroTouchRipple(
    val xFrac: Float,
    val yFrac: Float,
    val createdAtSec: Float,
)

data class SuroTouchSpark(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val gravity: Float,
    val size: Float,
    val createdAtSec: Float,
    val color: Color,
    val isStar: Boolean,
)

object SuroWorldBaker {
    private const val BAKE_W = 540
    private const val BAKE_H = 960

    fun bakeWorld(blueprint: SuroSongBlueprint): SuroBakedWorldBitmaps {
        return SuroBakedWorldBitmaps(
            blueprintKey = blueprint.blueprintKey,
            width = BAKE_W,
            height = BAKE_H,
            sky = bakeSky(blueprint),
            moon = bakeMoon(blueprint),
            cloudsFar = bakeClouds(blueprint, near = false),
            cloudsNear = bakeClouds(blueprint, near = true),
            midground = bakeModularLandscape(blueprint),
            grain = bakeFilmGrain(blueprint.seed),
        )
    }

    private fun bakeBitmap(
        width: Int,
        height: Int,
        block: DrawScope.() -> Unit,
    ): ImageBitmap {
        val imageBitmap = ImageBitmap(width, height, ImageBitmapConfig.Argb8888)
        val drawScope = CanvasDrawScope()
        drawScope.draw(
            density = Density(1f),
            layoutDirection = LayoutDirection.Ltr,
            canvas = Canvas(imageBitmap),
            size = Size(width.toFloat(), height.toFloat()),
            block = block,
        )
        return imageBitmap
    }

    private fun bakeSky(bp: SuroSongBlueprint): ImageBitmap =
        bakeBitmap(BAKE_W, BAKE_H) {
            val rand = Random(bp.seed xor 0x5512)
            val waterY = BAKE_H * bp.waterYFrac
            val moonX = BAKE_W * bp.moonXFrac
            val moonY = BAKE_H * bp.moonYFrac

            val upperMid = lerp(bp.palette.skyTop, bp.palette.skyMid, 0.45f)
            val lowerMid = lerp(bp.palette.skyMid, bp.palette.skyHorizon, 0.52f)
            drawRect(
                brush =
                    Brush.verticalGradient(
                        colorStops =
                            arrayOf(
                                0f to bp.palette.skyTop,
                                0.24f to upperMid,
                                0.52f to bp.palette.skyMid,
                                0.80f to lowerMid,
                                1f to bp.palette.skyHorizon,
                            ),
                        startY = 0f,
                        endY = waterY + 70f,
                    ),
                size = size,
            )

            // Subtle Milky Way / twilight nebula dust ribbon
            withTransform({
                translate(left = BAKE_W * 0.46f, top = BAKE_H * 0.21f)
                rotate(degrees = -28f, pivot = Offset.Zero)
            }) {
                for (i in 0 until 20) {
                    val rx = (rand.nextFloat() - 0.5f) * 480f
                    val ry = (rand.nextFloat() - 0.5f) * 90f
                    val rad = 38f + rand.nextFloat() * 82f
                    val tint = if (i % 3 == 0) bp.palette.warmAccent else bp.palette.coolAccent
                    drawCircle(
                        brush =
                            Brush.radialGradient(
                                colors = listOf(tint.copy(alpha = 0.055f), Color.Transparent),
                                center = Offset(rx, ry),
                                radius = rad,
                            ),
                        radius = rad,
                        center = Offset(rx, ry),
                    )
                }
            }

            // High-altitude wispy cirrus streaks
            for (i in 0 until 8) {
                val cy = 55f + rand.nextFloat() * 190f
                val cx = rand.nextFloat() * BAKE_W * 0.6f
                val len = 110f + rand.nextFloat() * 170f
                val wisp =
                    ComposePath().apply {
                        moveTo(cx, cy)
                        quadraticTo(cx + len * 0.5f, cy - 16f, cx + len, cy - 6f)
                    }
                drawPath(
                    path = wisp,
                    brush =
                        Brush.linearGradient(
                            colorStops =
                                arrayOf(
                                    0f to Color.Transparent,
                                    0.5f to bp.palette.cloudRim.copy(alpha = 0.14f),
                                    1f to Color.Transparent,
                                ),
                            start = Offset(cx, cy),
                            end = Offset(cx + len, cy - 14f),
                        ),
                    style = Stroke(width = 1.6f + rand.nextFloat() * 2.4f, cap = StrokeCap.Round),
                )
            }

            // Soft lunar bloom
            drawRect(
                brush =
                    Brush.radialGradient(
                        colorStops =
                            arrayOf(
                                0f to bp.palette.cloudRim.copy(alpha = 0.36f),
                                0.40f to bp.palette.coolAccent.copy(alpha = 0.15f),
                                1f to Color.Transparent,
                            ),
                        center = Offset(moonX, moonY),
                        radius = 285f,
                    ),
                size = size,
            )

            // Multi-scale crisp starfield
            for (i in 0 until 165) {
                val sx = rand.nextFloat() * BAKE_W
                val sy = rand.nextFloat() * (BAKE_H * 0.60f)
                val sr = 0.55f + rand.nextFloat().pow(3.2f) * 2.1f
                val alpha = 0.20f + rand.nextFloat() * 0.72f
                val col =
                    when {
                        i % 7 == 0 -> bp.palette.warmAccent.copy(alpha = alpha)
                        i % 5 == 0 -> bp.palette.coolAccent.copy(alpha = alpha)
                        else -> Color.White.copy(alpha = alpha)
                    }
                drawCircle(color = col, radius = sr, center = Offset(sx, sy))
            }
        }

    private fun bakeMoon(bp: SuroSongBlueprint): ImageBitmap =
        bakeBitmap(240, 240) {
            val cx = 120f
            val cy = 120f
            val r = 40f

            // Outer lunar atmospheric corona
            drawCircle(
                brush =
                    Brush.radialGradient(
                        colorStops =
                            arrayOf(
                                0f to bp.palette.cloudRim.copy(alpha = 0.52f),
                                0.36f to bp.palette.coolAccent.copy(alpha = 0.24f),
                                1f to Color.Transparent,
                            ),
                        center = Offset(cx, cy),
                        radius = 118f,
                    ),
                radius = 118f,
                center = Offset(cx, cy),
            )

            // Luminous lunar disc
            val discPath =
                ComposePath().apply {
                    addOval(Rect(cx - r, cy - r, cx + r, cy + r))
                }
            drawCircle(
                brush =
                    Brush.radialGradient(
                        colorStops =
                            arrayOf(
                                0f to Color(0xFFFFFEFA),
                                0.52f to bp.palette.cloudRim,
                                1f to lerp(bp.palette.cloudRim, bp.palette.coolAccent, 0.35f),
                            ),
                        center = Offset(cx - 10f, cy - 10f),
                        radius = r * 1.15f,
                    ),
                radius = r,
                center = Offset(cx, cy),
            )

            // Subtle painterly lunar maria
            clipPath(discPath) {
                val mariaColor = lerp(bp.palette.skyMid, bp.palette.cloudShadow, 0.5f).copy(alpha = 0.20f)
                drawOval(color = mariaColor, topLeft = Offset(cx - 26f, cy - 22f), size = Size(24f, 18f))
                drawOval(color = mariaColor, topLeft = Offset(cx + 2f, cy - 8f), size = Size(26f, 22f))
                drawOval(color = mariaColor.copy(alpha = 0.14f), topLeft = Offset(cx - 16f, cy + 8f), size = Size(22f, 15f))
                if (bp.sky == SuroSkyAtmosphere.SILVER_ECLIPSE) {
                    drawCircle(
                        color = bp.palette.skyTop.copy(alpha = 0.90f),
                        radius = r * 0.92f,
                        center = Offset(cx + 6f, cy + 4f),
                    )
                }
            }
        }

    private fun bakeClouds(
        bp: SuroSongBlueprint,
        near: Boolean,
    ): ImageBitmap =
        bakeBitmap(900, 340) {
            val rand = Random(bp.seed xor if (near) 0x9103 else 0x3719)
            val rimDir = if (bp.moonXFrac > 0.5f) 1f else -1f

            fun drawVolumetricCluster(
                cx: Float,
                cy: Float,
                sx: Float,
                sy: Float,
                puffs: Int,
            ) {
                for (i in 0 until puffs) {
                    val f = i.toFloat() / max(1, puffs - 1)
                    val px = cx + (f - 0.5f) * sx
                    val arch = sin(f * PI).toFloat()
                    val py = cy - arch * sy * 0.52f + (rand.nextFloat() - 0.5f) * sy * 0.18f
                    val rx = (28f + arch * 36f + rand.nextFloat() * 14f) * (if (near) 1.12f else 0.92f)
                    val ry = rx * (0.60f + rand.nextFloat() * 0.14f)

                    // Shadow underside
                    drawOval(
                        brush =
                            Brush.radialGradient(
                                colors = listOf(bp.palette.cloudShadow.copy(alpha = if (near) 0.58f else 0.44f), Color.Transparent),
                                center = Offset(px - rimDir * rx * 0.12f, py + ry * 0.22f),
                                radius = rx * 1.15f,
                            ),
                        topLeft = Offset(px - rx, py - ry * 0.8f),
                        size = Size(rx * 2f, ry * 2f),
                    )
                    // Mid body
                    drawOval(
                        brush =
                            Brush.radialGradient(
                                colors = listOf(bp.palette.cloudBody.copy(alpha = if (near) 0.54f else 0.40f), Color.Transparent),
                                center = Offset(px, py),
                                radius = rx * 1.05f,
                            ),
                        topLeft = Offset(px - rx * 0.96f, py - ry * 0.96f),
                        size = Size(rx * 1.92f, ry * 1.92f),
                    )
                    // Silver-gold Shinkai moonlight rim
                    drawOval(
                        brush =
                            Brush.radialGradient(
                                colors = listOf(bp.palette.cloudRim.copy(alpha = if (near) 0.46f else 0.34f), Color.Transparent),
                                center = Offset(px + rimDir * rx * 0.24f, py - ry * 0.28f),
                                radius = rx * 0.85f,
                            ),
                        topLeft = Offset(px - rx * 0.85f + rimDir * rx * 0.16f, py - ry * 1.02f),
                        size = Size(rx * 1.68f, ry * 1.48f),
                    )
                }
            }

            val clusters = if (near) 4 else 5
            for (cIdx in 0 until clusters) {
                val cx = 110f + cIdx * (720f / clusters) + (rand.nextFloat() - 0.5f) * 50f
                val cy = if (near) 175f + (cIdx % 2) * 34f else 130f + (cIdx % 3) * 28f
                val sx = if (near) 210f + rand.nextFloat() * 70f else 170f + rand.nextFloat() * 60f
                val sy = if (near) 72f + rand.nextFloat() * 24f else 56f + rand.nextFloat() * 20f
                drawVolumetricCluster(cx, cy, sx, sy, puffs = if (near) 7 else 6)
            }
        }

    private fun bakeModularLandscape(bp: SuroSongBlueprint): ImageBitmap =
        bakeBitmap(BAKE_W, BAKE_H) {
            bakeFarHorizon(bp)
            bakeAtmosphericMistSeparator(bp)
            bakeHeroStructure(bp)
        }

    private fun DrawScope.bakeAtmosphericMistSeparator(bp: SuroSongBlueprint) {
        val waterY = BAKE_H * bp.waterYFrac
        drawRect(
            brush =
                Brush.verticalGradient(
                    colorStops =
                        arrayOf(
                            0f to Color.Transparent,
                            0.55f to bp.palette.skyHorizon.copy(alpha = 0.26f),
                            1f to Color.Transparent,
                        ),
                    startY = waterY - 125f,
                    endY = waterY + 26f,
                ),
            topLeft = Offset(0f, waterY - 125f),
            size = Size(BAKE_W.toFloat(), 151f),
        )
    }

    private fun DrawScope.bakeFarHorizon(bp: SuroSongBlueprint) {
        val waterY = BAKE_H * bp.waterYFrac
        val rand = Random(bp.seed xor 0x7741)
        val farColor = lerp(bp.palette.skyMid, bp.palette.waterDeep, 0.52f)
        val midColor = lerp(bp.palette.skyTop, bp.palette.waterDeep, 0.78f)

        when (bp.horizon) {
            SuroFarHorizon.ARAVALLI_RIDGES -> {
                for (layer in 0..2) {
                    val baseY = waterY - 78f + layer * 24f
                    val col = if (layer == 0) farColor else lerp(farColor, midColor, layer * 0.45f)
                    val path = ComposePath().apply { moveTo(0f, waterY + 12f) }
                    for (x in 0..BAKE_W step 18) {
                        val f = x.toFloat() / BAKE_W
                        val h = sin(f * PI * (2.4 + layer * 0.9) + layer * 1.4).toFloat() * (28f - layer * 5f)
                        val ridge = cos(f * PI * 7.2 + layer).toFloat() * 9f
                        path.lineTo(x.toFloat(), baseY - abs(h) - ridge)
                    }
                    path.lineTo(BAKE_W.toFloat(), waterY + 12f)
                    path.close()
                    drawPath(path, col.copy(alpha = 0.72f + layer * 0.12f))
                }
            }

            SuroFarHorizon.BANARAS_SPIRES -> {
                val basePath = ComposePath().apply { moveTo(0f, waterY + 8f) }
                var x = 0f
                while (x <= BAKE_W) {
                    val spireH = 26f + rand.nextFloat() * 58f
                    val w = 18f + rand.nextFloat() * 20f
                    basePath.lineTo(x, waterY - spireH * 0.45f)
                    basePath.lineTo(x + w * 0.5f, waterY - spireH)
                    basePath.lineTo(x + w, waterY - spireH * 0.45f)
                    x += w * 0.9f
                }
                basePath.lineTo(BAKE_W.toFloat(), waterY + 8f)
                basePath.close()
                drawPath(basePath, midColor.copy(alpha = 0.86f))
            }

            SuroFarHorizon.SNOW_PEAKS -> {
                for (layer in 0..1) {
                    val path = ComposePath().apply { moveTo(0f, waterY + 10f) }
                    val peaks = if (layer == 0) 6 else 5
                    for (i in 0..peaks) {
                        val px = BAKE_W * i / peaks.toFloat()
                        val py = waterY - (if (i % 2 == 1) 118f - layer * 24f else 44f - layer * 10f)
                        path.lineTo(px, py)
                    }
                    path.lineTo(BAKE_W.toFloat(), waterY + 10f)
                    path.close()
                    drawPath(path, if (layer == 0) farColor.copy(alpha = 0.80f) else midColor.copy(alpha = 0.92f))
                }
                // Moonlit snow ridgelines
                for (i in 1..5 step 2) {
                    val px = BAKE_W * i / 6f
                    val py = waterY - 118f
                    val snowCap =
                        ComposePath().apply {
                            moveTo(px, py)
                            lineTo(px + 26f, py + 30f)
                            lineTo(px + 6f, py + 24f)
                            lineTo(px - 14f, py + 28f)
                            close()
                        }
                    drawPath(snowCap, bp.palette.cloudRim.copy(alpha = 0.30f))
                }
            }

            SuroFarHorizon.ANIME_SKYLINE -> {
                var bx = 0f
                while (bx < BAKE_W) {
                    val bw = 18f + rand.nextFloat() * 34f
                    val bh = 38f + rand.nextFloat() * 116f
                    drawRect(
                        color = midColor.copy(alpha = 0.88f),
                        topLeft = Offset(bx, waterY - bh),
                        size = Size(bw - 2f, bh + 8f),
                    )
                    val winRows = (bh / 14f).toInt().coerceAtMost(8)
                    for (r in 0 until winRows) {
                        if (rand.nextFloat() > 0.45f) {
                            drawRect(
                                color = bp.palette.warmAccent.copy(alpha = 0.42f + rand.nextFloat() * 0.35f),
                                topLeft = Offset(bx + 4f, waterY - bh + 8f + r * 12f),
                                size = Size((bw - 10f).coerceAtLeast(4f), 3.5f),
                            )
                        }
                    }
                    bx += bw
                }
            }

            SuroFarHorizon.SWEEPING_DUNES -> {
                for (layer in 0..2) {
                    val y0 = waterY - 52f + layer * 42f
                    val dune =
                        ComposePath().apply {
                            moveTo(0f, BAKE_H.toFloat())
                            lineTo(0f, y0)
                            quadraticTo(BAKE_W * 0.30f, y0 - 38f + layer * 8f, BAKE_W * 0.62f, y0 + 10f)
                            quadraticTo(BAKE_W * 0.85f, y0 + 28f, BAKE_W.toFloat(), y0 - 18f)
                            lineTo(BAKE_W.toFloat(), BAKE_H.toFloat())
                            close()
                        }
                    drawPath(dune, lerp(farColor, bp.palette.waterDeep, 0.35f + layer * 0.25f))
                }
            }

            SuroFarHorizon.CEDAR_FOREST -> {
                val baseY = waterY - 12f
                val path = ComposePath().apply { moveTo(0f, waterY + 12f) }
                var tx = 0f
                while (tx <= BAKE_W) {
                    val th = 30f + rand.nextFloat() * 64f
                    path.lineTo(tx, baseY - th * 0.25f)
                    path.lineTo(tx + 7f, baseY - th)
                    path.lineTo(tx + 14f, baseY - th * 0.25f)
                    tx += 12f
                }
                path.lineTo(BAKE_W.toFloat(), waterY + 12f)
                path.close()
                drawPath(path, midColor.copy(alpha = 0.92f))
            }

            SuroFarHorizon.INVERTED_SKY_OCEAN -> {
                drawRect(
                    brush =
                        Brush.verticalGradient(
                            colors =
                                listOf(
                                    bp.palette.skyHorizon.copy(alpha = 0.45f),
                                    bp.palette.skyMid.copy(alpha = 0.65f),
                                    bp.palette.skyTop.copy(alpha = 0.92f),
                                ),
                            startY = waterY,
                            endY = BAKE_H.toFloat(),
                        ),
                    topLeft = Offset(0f, waterY),
                    size = Size(BAKE_W.toFloat(), BAKE_H - waterY),
                )
            }

            SuroFarHorizon.MISTY_OPEN_SEA -> {
                drawRect(
                    brush =
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, bp.palette.skyHorizon.copy(alpha = 0.42f)),
                            startY = waterY - 40f,
                            endY = waterY + 6f,
                        ),
                    topLeft = Offset(0f, waterY - 40f),
                    size = Size(BAKE_W.toFloat(), 46f),
                )
            }
        }
    }

    private fun DrawScope.bakeHeroStructure(bp: SuroSongBlueprint) {
        val waterY = BAKE_H * bp.waterYFrac
        val deep = bp.palette.waterDeep
        val mid = bp.palette.cloudShadow
        val rim = bp.palette.cloudRim.copy(alpha = 0.24f)

        when (bp.structure) {
            SuroHeroStructure.MUGHAL_HAVELI_ARCH -> {
                // Left & Right carved Haveli wings framing the central mirror pool
                val leftWing =
                    ComposePath().apply {
                        moveTo(0f, waterY + 10f)
                        lineTo(0f, waterY - 190f)
                        lineTo(94f, waterY - 190f)
                        lineTo(118f, waterY - 140f)
                        lineTo(126f, waterY + 10f)
                        close()
                    }
                val rightWing =
                    ComposePath().apply {
                        moveTo(BAKE_W.toFloat(), waterY + 10f)
                        lineTo(BAKE_W.toFloat(), waterY - 190f)
                        lineTo(BAKE_W - 94f, waterY - 190f)
                        lineTo(BAKE_W - 118f, waterY - 140f)
                        lineTo(BAKE_W - 126f, waterY + 10f)
                        close()
                    }
                drawPath(leftWing, deep)
                drawPath(rightWing, deep)
                // Twin Chhatri domes
                for (dx in floatArrayOf(52f, BAKE_W - 52f)) {
                    drawArc(
                        color = mid,
                        startAngle = 180f,
                        sweepAngle = 180f,
                        useCenter = true,
                        topLeft = Offset(dx - 32f, waterY - 224f),
                        size = Size(64f, 68f),
                    )
                    drawLine(rim, Offset(dx, waterY - 242f), Offset(dx, waterY - 222f), strokeWidth = 2.4f)
                }
                // Warm Jharokha window alcoves
                for (wx in floatArrayOf(56f, BAKE_W - 56f)) {
                    drawRoundRect(
                        color = bp.palette.warmAccent.copy(alpha = 0.42f),
                        topLeft = Offset(wx - 14f, waterY - 122f),
                        size = Size(28f, 44f),
                        cornerRadius = CornerRadius(14f, 14f),
                    )
                }
            }

            SuroHeroStructure.STEPPED_RIVER_GHATS -> {
                for (step in 0 until 6) {
                    val sy = waterY - 72f + step * 13f
                    drawRect(
                        color = lerp(mid, deep, step / 6f),
                        topLeft = Offset(0f, sy),
                        size = Size(BAKE_W.toFloat(), 14f),
                    )
                    drawLine(rim.copy(alpha = 0.16f), Offset(0f, sy), Offset(BAKE_W.toFloat(), sy), strokeWidth = 1.2f)
                }
                for (px in floatArrayOf(82f, BAKE_W - 82f)) {
                    drawRect(deep, Offset(px - 22f, waterY - 142f), Size(44f, 74f))
                    drawArc(mid, 180f, 180f, true, Offset(px - 26f, waterY - 166f), Size(52f, 48f))
                }
            }

            SuroHeroStructure.RAINDROP_WINDOW_FRAME -> {
                // Dark cozy interior window mullions framing the rainy world
                drawRect(deep, Offset(0f, 0f), Size(32f, BAKE_H.toFloat()))
                drawRect(deep, Offset(BAKE_W - 32f, 0f), Size(32f, BAKE_H.toFloat()))
                drawRect(deep, Offset(0f, BAKE_H - 94f), Size(BAKE_W.toFloat(), 94f))
                drawRect(mid.copy(alpha = 0.85f), Offset(0f, waterY - 4f), Size(BAKE_W.toFloat(), 10f))
                drawLine(rim, Offset(32f, 0f), Offset(32f, BAKE_H - 94f), strokeWidth = 1.6f)
                drawLine(rim, Offset(BAKE_W - 32f, 0f), Offset(BAKE_W - 32f, BAKE_H - 94f), strokeWidth = 1.6f)
            }

            SuroHeroStructure.STONE_RAILWAY_VIADUCT -> {
                val deckY = waterY - 108f
                drawRect(deep, Offset(0f, deckY), Size(BAKE_W.toFloat(), 20f))
                drawLine(rim, Offset(0f, deckY), Offset(BAKE_W.toFloat(), deckY), strokeWidth = 1.8f)
                val arches = 4
                val span = BAKE_W.toFloat() / arches
                for (i in 0..arches) {
                    val px = i * span
                    drawRect(deep, Offset(px - 14f, deckY + 18f), Size(28f, 96f))
                }
            }

            SuroHeroStructure.MONUMENT_VALLEY_ARCH -> {
                val arch =
                    ComposePath().apply {
                        moveTo(0f, waterY + 20f)
                        lineTo(0f, waterY - 180f)
                        quadraticTo(BAKE_W * 0.5f, waterY - 260f, BAKE_W.toFloat(), waterY - 180f)
                        lineTo(BAKE_W.toFloat(), waterY + 20f)
                        lineTo(BAKE_W - 72f, waterY + 20f)
                        quadraticTo(BAKE_W * 0.5f, waterY - 175f, 72f, waterY + 20f)
                        close()
                    }
                drawPath(arch, deep)
            }

            SuroHeroStructure.WET_ROOFTOP_TERRACE -> {
                val parapetY = waterY - 26f
                drawRect(deep, Offset(0f, parapetY), Size(BAKE_W.toFloat(), 36f))
                drawLine(rim, Offset(0f, parapetY), Offset(BAKE_W.toFloat(), parapetY), strokeWidth = 2f)
                for (postX in 36..BAKE_W step 64) {
                    drawLine(mid, Offset(postX.toFloat(), parapetY - 24f), Offset(postX.toFloat(), parapetY), strokeWidth = 2.6f)
                }
                drawLine(mid, Offset(0f, parapetY - 24f), Offset(BAKE_W.toFloat(), parapetY - 24f), strokeWidth = 2.4f)
            }

            SuroHeroStructure.ARCHED_STONE_BRIDGE -> {
                val bridge =
                    ComposePath().apply {
                        moveTo(0f, waterY + 12f)
                        lineTo(0f, waterY - 38f)
                        quadraticTo(BAKE_W * 0.5f, waterY - 118f, BAKE_W.toFloat(), waterY - 38f)
                        lineTo(BAKE_W.toFloat(), waterY + 12f)
                        lineTo(BAKE_W - 64f, waterY + 12f)
                        quadraticTo(BAKE_W * 0.5f, waterY - 74f, 64f, waterY + 12f)
                        close()
                    }
                drawPath(bridge, deep)
                val rail =
                    ComposePath().apply {
                        moveTo(0f, waterY - 46f)
                        quadraticTo(BAKE_W * 0.5f, waterY - 126f, BAKE_W.toFloat(), waterY - 46f)
                    }
                drawPath(rail, rim, style = Stroke(width = 2.2f))
            }

            SuroHeroStructure.OPEN_MIRROR_LAKE -> {
                // Distant reed tufts along the left & right shores for clean depth
                for (rx in floatArrayOf(28f, 44f, 62f, BAKE_W - 62f, BAKE_W - 44f, BAKE_W - 28f)) {
                    drawLine(deep, Offset(rx, waterY + 6f), Offset(rx + 4f, waterY - 28f), strokeWidth = 2.2f)
                }
            }
        }
    }

    private fun bakeFilmGrain(seed: Int): ImageBitmap =
        bakeBitmap(180, 320) {
            val rand = Random(seed xor 0x3A91)
            for (i in 0 until 720) {
                val gx = rand.nextFloat() * 180f
                val gy = rand.nextFloat() * 320f
                val light = rand.nextBoolean()
                drawRect(
                    color = if (light) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.09f),
                    topLeft = Offset(gx, gy),
                    size = Size(1.5f, 1.5f),
                )
            }
        }
}

object SuroVectorCraft {

    fun DrawScope.drawSuroLivingWorld(
        baked: SuroBakedWorldBitmaps,
        blueprint: SuroSongBlueprint,
        frame: SuroDirectorFrame,
        ripples: List<SuroTouchRipple>,
        sparks: List<SuroTouchSpark>,
        particleScale: Float = 1f,
    ) {
        val w = size.width
        val h = size.height
        if (w <= 4f || h <= 4f) return
        val t = frame.timeSec
        val waterY = h * blueprint.waterYFrac
        val moonX = w * blueprint.moonXFrac
        val moonY = h * blueprint.moonYFrac

        withTransform({
            translate(left = w * 0.5f + frame.camX, top = h * 0.5f + frame.camY)
            scale(scaleX = frame.zoom, scaleY = frame.zoom, pivot = Offset.Zero)
            translate(left = -w * 0.5f, top = -h * 0.5f)
        }) {
            // LAYER 1: Pre-baked Makoto Shinkai Sky
            drawImage(
                image = baked.sky,
                dstOffset = IntOffset.Zero,
                dstSize = IntSize(w.toInt(), h.toInt()),
            )

            // Conditional Northern Aurora Curtains
            if (blueprint.physics == SuroImpossiblePhysics.NORTHERN_AURORA_CURTAINS ||
                blueprint.sky == SuroSkyAtmosphere.AURORA_MIDNIGHT
            ) {
                drawAuroraCurtains(blueprint, frame)
            }

            // Live twinkling 4-point anime stars + shooting star meteors
            drawTwinklingStars(blueprint, frame, particleScale)
            drawShootingStars(blueprint, frame)

            // LAYER 2: Drifting Volumetric Clouds (Far + Near Parallax)
            val farShift = -((t * 10f) % (w * 0.55f)).toInt()
            drawImage(
                image = baked.cloudsFar,
                dstOffset = IntOffset(farShift, (h * 0.06f).toInt()),
                dstSize = IntSize((w * 1.65f).toInt(), (h * 0.38f).toInt()),
                alpha = 0.86f,
            )
            val nearShift = -((t * 18f) % (w * 0.60f)).toInt()
            drawImage(
                image = baked.cloudsNear,
                dstOffset = IntOffset(nearShift, (h * 0.14f).toInt()),
                dstSize = IntSize((w * 1.70f).toInt(), (h * 0.38f).toInt()),
                alpha = 0.66f,
            )

            // LAYER 3: Radiant Moon + Volumetric Diagonal Crepuscular Rays
            val moonSz = (w * 0.28f).toInt()
            drawImage(
                image = baked.moon,
                dstOffset = IntOffset((moonX - moonSz * 0.5f).toInt(), (moonY - moonSz * 0.5f).toInt()),
                dstSize = IntSize(moonSz, moonSz),
            )
            drawCrepuscularRays(moonX, moonY, blueprint, frame)

            // LAYER 4: Pre-Baked Modular Far Horizon + Hero Structure
            drawImage(
                image = baked.midground,
                dstOffset = IntOffset.Zero,
                dstSize = IntSize(w.toInt(), h.toInt()),
            )

            // Warm Jharokha window beams whenever Mughal Haveli Arch is active
            if (blueprint.structure == SuroHeroStructure.MUGHAL_HAVELI_ARCH && frame.homeWarmth > 0.04f) {
                drawHaveliWindowBeams(waterY, frame)
            }

            // LAYER 5: Specular Broken Water Reflections
            if (blueprint.horizon != SuroFarHorizon.INVERTED_SKY_OCEAN &&
                blueprint.horizon != SuroFarHorizon.SWEEPING_DUNES
            ) {
                drawSpecularWaterPool(waterY, moonX, blueprint, frame, ripples)
            }

            // LAYER 6: Modular Living Hero Motion (any of the 8 animated heroes!)
            drawLivingHero(waterY, blueprint, frame)

            // LAYER 7: Modular Impossible Physics & Weather Law + Climax Light Ribbons
            drawImpossiblePhysics(waterY, blueprint, frame, particleScale)
            if (frame.climaxReveal > 0.02f || blueprint.physics == SuroImpossiblePhysics.PHYSICAL_LIGHT_RIBBONS) {
                val strength = max(frame.climaxReveal, if (blueprint.physics == SuroImpossiblePhysics.PHYSICAL_LIGHT_RIBBONS) 0.42f + frame.chorusPush * 0.58f else 0f)
                if (strength > 0.02f) {
                    drawClimaxLightRibbons(waterY, blueprint, frame, strength)
                }
            }

            // Zone-Aware Touch Sparks
            for (sp in sparks) {
                val age = (t - sp.createdAtSec).coerceAtLeast(0f)
                val life = (1f - age * 0.82f).coerceIn(0f, 1f)
                if (life > 0.01f) {
                    val px = sp.x + sp.vx * age
                    val py = sp.y + sp.vy * age + 0.5f * sp.gravity * age * age
                    if (sp.isStar) {
                        drawStar4(px, py, sp.size, life, sp.color)
                    } else {
                        drawCircle(color = sp.color.copy(alpha = life), radius = sp.size, center = Offset(px, py))
                    }
                }
            }

            // LAYER 8: Camera-Close Dark Foreground Parallax Framing
            drawForegroundParallax(blueprint, frame)
        }

        // LAYER 9: Subtle Anime Film Grain + Theatrical Vignette
        drawImage(
            image = baked.grain,
            dstOffset = IntOffset.Zero,
            dstSize = IntSize(w.toInt(), h.toInt()),
            alpha = 0.22f,
        )
        drawRect(
            brush =
                Brush.radialGradient(
                    colors = listOf(Color.Transparent, Color(0x8202050E)),
                    center = Offset(w * 0.5f, h * 0.48f),
                    radius = h * 0.72f,
                ),
            size = size,
        )

        if (frame.openingReveal < 0.995f) {
            drawRect(color = Color(0xFF03060E).copy(alpha = 1f - frame.openingReveal), size = size)
        }
    }

    private fun DrawScope.drawHaveliWindowBeams(waterY: Float, frame: SuroDirectorFrame) {
        val w = size.width
        val h = size.height
        val wa = frame.homeWarmth * (0.92f + sin(frame.timeSec * 2.1f) * 0.08f)
        for ((idx, wxFrac) in floatArrayOf(0.104f, 0.896f).withIndex()) {
            val wx = w * wxFrac
            val wy = h * 0.565f
            val dirSign = if (idx == 0) 1f else -1f
            drawCircle(
                brush = Brush.radialGradient(listOf(Color(0xFFFFE498).copy(alpha = 0.86f * wa), Color.Transparent), Offset(wx, wy), w * 0.11f),
                radius = w * 0.11f,
                center = Offset(wx, wy),
                blendMode = BlendMode.Screen,
            )
            val beam =
                ComposePath().apply {
                    moveTo(wx - 16f, wy + 34f)
                    lineTo(wx + 16f, wy + 34f)
                    lineTo(wx + dirSign * w * 0.21f, waterY - 8f)
                    lineTo(wx + dirSign * w * 0.07f, waterY - 8f)
                    close()
                }
            drawPath(
                path = beam,
                brush = Brush.linearGradient(listOf(Color(0xFFFFC86C).copy(alpha = 0.22f * wa), Color.Transparent), Offset(wx, wy + 34f), Offset(wx + dirSign * w * 0.18f, waterY - 8f)),
                blendMode = BlendMode.Screen,
            )
        }
    }

    private fun DrawScope.drawAuroraCurtains(bp: SuroSongBlueprint, frame: SuroDirectorFrame) {
        val t = frame.timeSec
        for (band in 0..1) {
            val path = ComposePath()
            val baseY = size.height * (0.14f + band * 0.06f)
            path.moveTo(0f, baseY)
            for (i in 0..16) {
                val f = i / 16f
                val x = size.width * f
                val y = baseY + sin(f * 5.4f + t * 0.55f + band * 2f) * 28f
                path.lineTo(x, y)
            }
            path.lineTo(size.width, baseY + 78f)
            path.lineTo(0f, baseY + 78f)
            path.close()
            drawPath(
                path = path,
                brush =
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, bp.palette.coolAccent.copy(alpha = 0.17f + frame.chorusPush * 0.09f), Color.Transparent),
                        startY = baseY - 28f,
                        endY = baseY + 78f,
                    ),
                blendMode = BlendMode.Screen,
            )
        }
    }

    private fun DrawScope.drawShootingStars(bp: SuroSongBlueprint, frame: SuroDirectorFrame) {
        val count = if (bp.physics == SuroImpossiblePhysics.SHOOTING_STAR_SHOWER) 3 else 1
        val cycle = if (count > 1) 7.5f else 15.0f
        for (idx in 0 until count) {
            val local = (frame.timeSec + idx * 2.4f) % cycle
            if (local !in 1.4f..2.55f) continue
            val p = (local - 1.4f) / 1.15f
            val alpha = sin(p * PI.toFloat()) * 0.88f
            val startX = size.width * (0.14f + ((abs(bp.seed) + idx * 23) % 48) / 100f)
            val startY = size.height * (0.07f + idx * 0.05f)
            val headX = startX + p * size.width * 0.42f
            val headY = startY + p * size.height * 0.14f
            val tailX = headX - size.width * 0.11f
            val tailY = headY - size.height * 0.036f
            drawLine(
                brush = Brush.linearGradient(listOf(Color.Transparent, bp.palette.cloudRim.copy(alpha = alpha)), Offset(tailX, tailY), Offset(headX, headY)),
                start = Offset(tailX, tailY),
                end = Offset(headX, headY),
                strokeWidth = 2.0f,
                cap = StrokeCap.Round,
                blendMode = BlendMode.Screen,
            )
            drawStar4(headX, headY, 2.4f, alpha, Color.White)
        }
    }

    private fun DrawScope.drawTwinklingStars(bp: SuroSongBlueprint, frame: SuroDirectorFrame, particleScale: Float) {
        val rand = Random(bp.seed xor 0x114)
        val t = frame.timeSec
        val boost = if (frame.envTrigger == SuroEnvTrigger.STARS) 0.25f else 0f
        val starCount = (26 * particleScale.coerceIn(0.4f, 1f)).toInt().coerceAtLeast(10)
        for (i in 0 until starCount) {
            val sx = (0.05f + rand.nextFloat() * 0.90f) * size.width
            val sy = (0.04f + rand.nextFloat() * 0.34f) * size.height
            val sz = 1.8f + rand.nextFloat() * 3.0f
            val phase = rand.nextFloat() * 6.28f
            val speed = 1.1f + rand.nextFloat() * 2.0f
            val tw = (0.28f + 0.72f * (0.5f + 0.5f * sin(t * speed + phase)) + boost).coerceIn(0f, 1f)
            val col = if (i % 3 == 0) bp.palette.warmAccent else bp.palette.cloudRim
            drawStar4(sx, sy, sz, tw * 0.82f, col)
        }
    }

    private fun DrawScope.drawStar4(cx: Float, cy: Float, r: Float, alpha: Float, color: Color) {
        val path =
            ComposePath().apply {
                moveTo(cx, cy - r * 2.2f)
                quadraticTo(cx + r * 0.18f, cy - r * 0.18f, cx + r * 2.2f, cy)
                quadraticTo(cx + r * 0.18f, cy + r * 0.18f, cx, cy + r * 2.2f)
                quadraticTo(cx - r * 0.18f, cy + r * 0.18f, cx - r * 2.2f, cy)
                quadraticTo(cx - r * 0.18f, cy - r * 0.18f, cx, cy - r * 2.2f)
                close()
            }
        drawPath(path = path, color = color.copy(alpha = alpha))
    }

    private fun DrawScope.drawCrepuscularRays(
        moonX: Float,
        moonY: Float,
        bp: SuroSongBlueprint,
        frame: SuroDirectorFrame,
    ) {
        val strength = 0.075f + frame.climaxReveal * 0.14f + frame.chorusPush * 0.06f
        val angles = floatArrayOf(2.14f, 2.36f, 2.58f)
        val spreads = floatArrayOf(0.15f, 0.22f, 0.14f)
        val len = size.height * 0.74f
        for (i in angles.indices) {
            val sway = sin(frame.timeSec * 0.35f + i * 1.7f) * 0.03f
            val a1 = angles[i] + sway
            val a2 = a1 + spreads[i]
            val x1 = moonX + cos(a1) * len
            val y1 = moonY + sin(a1) * len
            val x2 = moonX + cos(a2) * len
            val y2 = moonY + sin(a2) * len
            val rayPath =
                ComposePath().apply {
                    moveTo(moonX, moonY)
                    lineTo(x1, y1)
                    lineTo(x2, y2)
                    close()
                }
            drawPath(
                path = rayPath,
                brush = Brush.linearGradient(listOf(bp.palette.cloudRim.copy(alpha = strength), Color.Transparent), Offset(moonX, moonY), Offset((x1 + x2) * 0.5f, (y1 + y2) * 0.5f)),
                blendMode = BlendMode.Screen,
            )
        }
    }

    private fun DrawScope.drawSpecularWaterPool(
        waterY: Float,
        moonX: Float,
        bp: SuroSongBlueprint,
        frame: SuroDirectorFrame,
        ripples: List<SuroTouchRipple>,
    ) {
        val poolH = size.height - waterY
        if (poolH <= 4f) return
        val t = frame.timeSec

        drawRect(
            brush = Brush.verticalGradient(listOf(bp.palette.waterTop, bp.palette.waterDeep), waterY, size.height),
            topLeft = Offset(0f, waterY),
            size = Size(size.width, poolH),
        )

        for (i in 0 until 36) {
            val f = i / 36f
            val ry = waterY + 6f + f.pow(1.32f) * (poolH - 18f)
            val wave = sin(t * 2.2f + i * 0.72f) * (5f + f * 18f)
            val sw = (24f + f * 72f) * (0.65f + 0.35f * sin(t * 3.1f + i * 1.4f))
            val alpha = ((0.34f - f * 0.26f) * (0.75f + 0.25f * cos(t * 2.6f + i))).coerceIn(0.02f, 0.38f)
            drawRect(
                color = bp.palette.cloudRim.copy(alpha = alpha),
                topLeft = Offset(moonX - 36f + wave - sw * 0.5f, ry),
                size = Size(sw, 1.8f + f * 1.6f),
                blendMode = BlendMode.Screen,
            )
        }

        for (rp in ripples) {
            val age = (t - rp.createdAtSec).coerceAtLeast(0f)
            if (age in 0f..1.4f) {
                val p = age / 1.4f
                val rx = rp.xFrac * size.width
                val ry = rp.yFrac * size.height
                drawOval(
                    color = bp.palette.cloudRim.copy(alpha = (1f - p) * 0.65f),
                    topLeft = Offset(rx - (14f + p * 88f), ry - (4f + p * 24f)),
                    size = Size((14f + p * 88f) * 2f, (4f + p * 24f) * 2f),
                    style = Stroke(width = 1.6f * (1f - p * 0.5f)),
                )
            }
        }
    }

    private fun DrawScope.drawLivingHero(
        waterY: Float,
        bp: SuroSongBlueprint,
        frame: SuroDirectorFrame,
    ) {
        val w = size.width
        val h = size.height
        val t = frame.timeSec

        when (bp.hero) {
            SuroLivingHero.ORIGAMI_BOAT_DIYAS -> {
                val diyaXs = floatArrayOf(0.28f, 0.355f, 0.43f, 0.50f, 0.57f, 0.645f, 0.72f)
                val lit = (0.35f + frame.templeHalo * 0.65f).coerceIn(0f, 1f)
                for (i in diyaXs.indices) {
                    val dx = w * diyaXs[i]
                    val dy = waterY - 12f
                    val flick = 0.88f + sin(t * 9.2f + i * 1.3f) * 0.09f + sin(t * 16.5f + i) * 0.03f
                    drawCircle(
                        brush = Brush.radialGradient(listOf(bp.palette.warmAccent.copy(alpha = 0.45f * lit * flick), Color.Transparent), Offset(dx, dy - 4f), 48f * lit),
                        radius = 48f * lit,
                        center = Offset(dx, dy - 4f),
                        blendMode = BlendMode.Screen,
                    )
                    drawOval(color = bp.palette.warmAccent.copy(alpha = 0.96f * lit), topLeft = Offset(dx - 2.8f, dy - 14f * flick), size = Size(5.6f, 13f * flick))
                    drawOval(color = Color(0xFFFFFAE0).copy(alpha = 0.98f * lit), topLeft = Offset(dx - 1.3f, dy - 9f * flick), size = Size(2.6f, 6.5f * flick))
                    for (j in 0..7) {
                        val jf = j / 7f
                        val ry = waterY + 6f + jf * 86f
                        val sw = (9f + jf * 9f) * flick
                        drawRect(
                            color = bp.palette.warmAccent.copy(alpha = (0.32f - jf * 0.25f) * lit),
                            topLeft = Offset(dx - sw * 0.5f + sin(t * 3.4f + i + j) * 3.5f, ry),
                            size = Size(sw, 1.8f),
                            blendMode = BlendMode.Screen,
                        )
                    }
                }
                val bx = w * 0.18f + ((t * 10f) % (w * 0.64f))
                val by = waterY + (h - waterY) * 0.32f + sin(t * 1.9f) * 2.5f
                drawOrigamiBoat(bx, by, frame.homeWarmth)
            }

            SuroLivingHero.VINTAGE_STEAM_TRAIN -> {
                val deckY = h * 0.578f
                val trainX = -200f + ((t * 36f) % (w + 400f))
                for (sIdx in 0..5) {
                    val sx = trainX + 150f - sIdx * 24f
                    val sy = deckY - 22f - sIdx * 7f + sin(t * 2.4f + sIdx) * 4f
                    drawCircle(color = bp.palette.cloudRim.copy(alpha = (0.34f - sIdx * 0.05f).coerceAtLeast(0.04f)), radius = 7f + sIdx * 3.5f, center = Offset(sx, sy))
                }
                val beam =
                    ComposePath().apply {
                        moveTo(trainX + 172f, deckY - 10f)
                        lineTo(trainX + 255f, deckY - 26f)
                        lineTo(trainX + 255f, deckY + 6f)
                        close()
                    }
                drawPath(beam, Brush.horizontalGradient(listOf(bp.palette.warmAccent.copy(alpha = 0.42f), Color.Transparent), trainX + 172f, trainX + 255f), blendMode = BlendMode.Screen)
                drawRect(color = Color(0xFF0A1420), topLeft = Offset(trainX, deckY - 16f), size = Size(172f, 15f))
                for (cIdx in 0..8) {
                    val wx = trainX + 10f + cIdx * 17f
                    drawRect(color = bp.palette.warmAccent, topLeft = Offset(wx, deckY - 12f), size = Size(10f, 6f))
                    drawCircle(brush = Brush.radialGradient(listOf(bp.palette.warmAccent.copy(alpha = 0.30f), Color.Transparent), Offset(wx + 5f, deckY - 9f), 22f), radius = 22f, center = Offset(wx + 5f, deckY - 9f), blendMode = BlendMode.Screen)
                }
            }

            SuroLivingHero.RISING_SKY_LANTERNS -> {
                for (i in 0..10) {
                    val lx = w * (0.09f + i * 0.082f) + sin(t * 0.68f + i * 1.2f) * 20f
                    val ly = h * 0.66f - ((t * (13f + (i % 4) * 3f) + i * 56f) % (h * 0.60f))
                    val flick = 0.88f + sin(t * 7.5f + i) * 0.12f
                    drawCircle(brush = Brush.radialGradient(listOf(bp.palette.warmAccent.copy(alpha = 0.56f * flick), Color.Transparent), Offset(lx, ly), 28f), radius = 28f, center = Offset(lx, ly), blendMode = BlendMode.Screen)
                    drawRoundRect(color = Color(0xFFFFE6AA), topLeft = Offset(lx - 4.5f, ly - 6.5f), size = Size(9f, 13f))
                }
            }

            SuroLivingHero.REFRACTIVE_RAINDROP_PORTAL -> {
                val dropCx = w * 0.50f
                val dropCy = h * 0.55f
                val dropR = w * 0.195f
                val dropPath =
                    ComposePath().apply {
                        moveTo(dropCx, dropCy - dropR * 1.38f)
                        cubicTo(dropCx + dropR * 0.85f, dropCy - dropR * 0.35f, dropCx + dropR * 1.1f, dropCy + dropR * 0.95f, dropCx, dropCy + dropR)
                        cubicTo(dropCx - dropR * 1.1f, dropCy + dropR * 0.95f, dropCx - dropR * 0.85f, dropCy - dropR * 0.35f, dropCx, dropCy - dropR * 1.38f)
                        close()
                    }
                clipPath(dropPath) {
                    drawRect(brush = Brush.verticalGradient(listOf(bp.palette.skyMid, bp.palette.waterDeep), dropCy - dropR * 1.4f, dropCy + dropR), topLeft = Offset(dropCx - dropR * 1.2f, dropCy - dropR * 1.4f), size = Size(dropR * 2.4f, dropR * 2.5f))
                    drawCircle(color = Color(0xFFFFF4D4), radius = dropR * 0.22f, center = Offset(dropCx + dropR * 0.28f, dropCy + dropR * 0.35f))
                    drawRect(color = Color(0xCC060D1C), topLeft = Offset(dropCx - dropR, dropCy - dropR * 0.15f), size = Size(dropR * 2f, dropR * 0.35f))
                    drawOval(color = Color(0x66FFFFFF), topLeft = Offset(dropCx - dropR * 0.55f, dropCy - dropR * 0.55f), size = Size(dropR * 0.24f, dropR * 0.55f))
                }
                drawPath(path = dropPath, color = bp.palette.cloudRim.copy(alpha = 0.72f), style = Stroke(width = 2.4f))
            }

            SuroLivingHero.SKY_OCEAN_BOAT_BIRDS -> {
                val bx = w * 0.14f + ((t * 14f) % (w * 0.74f))
                val by = (if (bp.horizon == SuroFarHorizon.INVERTED_SKY_OCEAN) waterY + 6f else waterY + 46f) + sin(t * 1.8f) * 3f
                if (bp.horizon == SuroFarHorizon.INVERTED_SKY_OCEAN) {
                    withTransform({
                        translate(bx, by)
                        scale(1f, -1f, pivot = Offset.Zero)
                    }) { drawOrigamiBoat(0f, 0f, 0.85f) }
                } else {
                    drawOrigamiBoat(bx, by, 0.85f)
                }
                for (i in 0..6) {
                    val gx = ((t * (20f + i * 4.5f) + i * 95f) % (w + 60f)) - 30f
                    val gy = h * (0.48f + i * 0.032f) + sin(t * 2.5f + i) * 8f
                    val wing = sin(t * 6.5f + i * 1.3f) * 5.5f
                    drawLine(bp.palette.waterDeep.copy(alpha = 0.85f), Offset(gx - 9f, gy - wing), Offset(gx, gy), 1.8f, StrokeCap.Round)
                    drawLine(bp.palette.waterDeep.copy(alpha = 0.85f), Offset(gx, gy), Offset(gx + 9f, gy - wing), 1.8f, StrokeCap.Round)
                }
            }

            SuroLivingHero.SWAYING_ARCH_LANTERN -> {
                val sway = sin(t * 1.4f) * 5f
                val lx = w * 0.50f + sway
                val ly = waterY - 62f
                drawLine(bp.palette.warmAccent.copy(alpha = 0.55f), Offset(w * 0.50f, waterY - 110f), Offset(lx, ly), 1.2f)
                drawCircle(brush = Brush.radialGradient(listOf(bp.palette.warmAccent.copy(alpha = 0.75f), Color.Transparent), Offset(lx, ly), 68f), radius = 68f, center = Offset(lx, ly), blendMode = BlendMode.Screen)
                drawCircle(color = Color(0xFFFFF4CC), radius = 4.5f, center = Offset(lx, ly))
            }

            SuroLivingHero.FIREFLY_SANCTUARY -> {
                val rand = Random(bp.seed xor 0x919)
                for (i in 0 until 28) {
                    val fx = w * (0.08f + rand.nextFloat() * 0.84f) + sin(t * 0.65f + i) * 28f
                    val fy = h * (0.36f + rand.nextFloat() * 0.36f) + cos(t * 0.55f + i) * 20f
                    val pulse = 0.38f + 0.62f * (0.5f + 0.5f * sin(t * 3.2f + i * 1.7f))
                    drawCircle(brush = Brush.radialGradient(listOf(bp.palette.warmAccent.copy(alpha = pulse * 0.90f), Color.Transparent), Offset(fx, fy), 14f), radius = 14f, center = Offset(fx, fy), blendMode = BlendMode.Screen)
                }
            }

            SuroLivingHero.GLIDING_METRO_LANTERN -> {
                val lx = w * 0.22f + sin(t * 1.3f) * 3f
                val ly = waterY - 48f
                drawCircle(brush = Brush.radialGradient(listOf(bp.palette.warmAccent.copy(alpha = 0.62f), Color.Transparent), Offset(lx, ly), 62f), radius = 62f, center = Offset(lx, ly), blendMode = BlendMode.Screen)
                drawCircle(color = Color(0xFFFFE8B8), radius = 5f, center = Offset(lx, ly))
                val mx = -95f + ((t * 62f) % (w + 190f))
                drawRect(color = bp.palette.warmAccent.copy(alpha = 0.85f), topLeft = Offset(mx, waterY - 82f), size = Size(78f, 4f))
            }
        }
    }

    private fun DrawScope.drawImpossiblePhysics(
        waterY: Float,
        bp: SuroSongBlueprint,
        frame: SuroDirectorFrame,
        particleScale: Float,
    ) {
        val densityScale = particleScale.coerceIn(0.4f, 1f)
        val rand = Random(bp.seed xor 0x612)
        val t = frame.timeSec
        val w = size.width
        val h = size.height

        when (bp.physics) {
            SuroImpossiblePhysics.THREE_DEPTH_SNOWFALL -> {
                for (i in 0 until (54 * densityScale).toInt().coerceAtLeast(18)) {
                    val depth = (i % 3) + 1
                    val speed = (14f + rand.nextFloat() * 20f) * (0.6f + depth * 0.35f)
                    val x = (rand.nextFloat() * w + sin(t * 0.9f + i) * (16f + depth * 8f) + w) % w
                    val y = (t * speed + i * 43f) % h
                    drawCircle(color = Color(0xFFF2FAFF).copy(alpha = 0.45f + depth * 0.18f), radius = 1.2f + depth * 1.0f, center = Offset(x, y))
                }
            }

            SuroImpossiblePhysics.ANGLED_MONSOON_RAIN -> {
                for (i in 0 until (36 * densityScale).toInt().coerceAtLeast(14)) {
                    val rx = ((i * 37f + abs(bp.seed)) % w)
                    val ry = ((t * (165f + (i % 5) * 40f) + i * 83f) % h)
                    drawLine(bp.palette.cloudRim.copy(alpha = 0.36f), Offset(rx, ry), Offset(rx - 5f, ry + 26f), 1.3f, StrokeCap.Round)
                }
            }

            SuroImpossiblePhysics.GOLDEN_SAND_SILK -> {
                for (i in 0 until (26 * densityScale).toInt().coerceAtLeast(10)) {
                    val sx = ((t * (38f + (i % 4) * 14f) + i * 51f) % (w + 80f)) - 40f
                    val sy = h * (0.50f + rand.nextFloat() * 0.36f) + sin(t * 1.8f + i) * 10f
                    drawLine(bp.palette.warmAccent.copy(alpha = 0.34f), Offset(sx, sy), Offset(sx + 28f, sy - 4f), 1.4f, StrokeCap.Round, blendMode = BlendMode.Screen)
                }
            }

            else -> {
                // Two-facet 3D shaded origami petals / luminous pollen (reverses gravity on climax!)
                val reverse = frame.climaxReveal > 0.25f || bp.physics == SuroImpossiblePhysics.LUMINOUS_WILLOW_POLLEN
                for (i in 0 until (30 * densityScale).toInt().coerceAtLeast(12)) {
                    val baseX = rand.nextFloat() * w
                    val speed = 13f + rand.nextFloat() * 22f
                    val phase = rand.nextFloat() * 6.28f
                    val rawY =
                        if (reverse) {
                            waterY - ((t * speed * 1.35f + i * 43f) % waterY.coerceAtLeast(120f))
                        } else {
                            (t * speed + i * 43f) % waterY.coerceAtLeast(120f)
                        }
                    val x = (baseX + sin(t * 0.9f + phase) * 24f + w) % w
                    val s = 4.6f + (i % 4) * 1.4f
                    val flip = 0.35f + abs(cos(t * 1.8f + phase)) * 0.65f
                    val leftCol = if (i % 2 == 0) bp.palette.coolAccent else bp.palette.warmAccent
                    val leftFacet =
                        ComposePath().apply {
                            moveTo(x, rawY - s * flip)
                            lineTo(x - s * 0.72f, rawY)
                            lineTo(x, rawY + s * 0.85f * flip)
                            close()
                        }
                    val rightFacet =
                        ComposePath().apply {
                            moveTo(x, rawY - s * flip)
                            lineTo(x + s * 0.72f, rawY)
                            lineTo(x, rawY + s * 0.85f * flip)
                            close()
                        }
                    drawPath(leftFacet, leftCol.copy(alpha = 0.88f))
                    drawPath(rightFacet, leftCol.copy(alpha = 0.52f))
                }
            }
        }
    }

    private fun DrawScope.drawOrigamiBoat(bx: Float, by: Float, warmth: Float) {
        drawOval(color = Color(0x88040A18), topLeft = Offset(bx - 26f, by + 5f), size = Size(52f, 9f))
        val backSail =
            ComposePath().apply {
                moveTo(bx - 2f, by - 20f)
                lineTo(bx + 13f, by + 1f)
                lineTo(bx - 12f, by + 1f)
                close()
            }
        drawPath(backSail, Color(0xFFB4CCEB))
        val sail =
            ComposePath().apply {
                moveTo(bx, by - 25f)
                lineTo(bx + 10f, by + 2f)
                lineTo(bx - 9f, by + 2f)
                close()
            }
        drawPath(sail, Color(0xFFEEF6FF))
        val hullLeft =
            ComposePath().apply {
                moveTo(bx - 26f, by - 3f)
                lineTo(bx, by + 7f)
                lineTo(bx - 16f, by + 8f)
                close()
            }
        drawPath(hullLeft, Color(0xFFD3E5FA))
        val hullRight =
            ComposePath().apply {
                moveTo(bx + 26f, by - 3f)
                lineTo(bx, by + 7f)
                lineTo(bx + 16f, by + 8f)
                close()
            }
        drawPath(hullRight, Color(0xFF8CB1DC))
        drawCircle(
            brush = Brush.radialGradient(listOf(Color(0xFFFFE094).copy(alpha = 0.68f + warmth * 0.25f), Color.Transparent), Offset(bx, by - 3f), 19f),
            radius = 19f,
            center = Offset(bx, by - 3f),
            blendMode = BlendMode.Screen,
        )
    }

    private fun DrawScope.drawClimaxLightRibbons(
        waterY: Float,
        bp: SuroSongBlueprint,
        frame: SuroDirectorFrame,
        strength: Float,
    ) {
        val t = frame.timeSec
        for (i in 0..4) {
            val baseX = size.width * (0.24f + i * 0.13f)
            val path = ComposePath()
            for (s in 0..20) {
                val f = s / 20f
                val y = waterY - 12f - (waterY - size.height * (0.12f + i * 0.025f)) * f * strength
                val x = baseX + sin(f * 5.2f + t * 1.4f + i) * (20f + f * 28f)
                if (s == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(
                path = path,
                brush = Brush.verticalGradient(listOf(Color.Transparent, bp.palette.coolAccent.copy(alpha = 0.38f * strength), bp.palette.warmAccent.copy(alpha = 0.48f * strength))),
                style = Stroke(width = 2.4f, cap = StrokeCap.Round),
                blendMode = BlendMode.Screen,
            )
            val tipY = waterY - 12f - (waterY - size.height * (0.12f + i * 0.025f)) * strength
            val tipX = baseX + sin(5.2f + t * 1.4f + i) * 48f
            drawStar4(tipX, tipY, 3.4f * strength, 0.88f * strength, bp.palette.warmAccent)
        }
    }

    private fun DrawScope.drawForegroundParallax(bp: SuroSongBlueprint, frame: SuroDirectorFrame) {
        val sway = sin(frame.timeSec * 1.05f) * 7f * (1f - frame.stillness * 0.55f)
        val w = size.width
        val h = size.height

        val branch =
            ComposePath().apply {
                moveTo(-10f, h * 0.075f)
                quadraticTo(w * 0.13f + sway * 0.4f, h * 0.10f + sway * 0.3f, w * 0.29f + sway, h * 0.145f + sway * 0.6f)
            }
        drawPath(branch, Color(0xFF050A18), style = Stroke(width = 6.2f, cap = StrokeCap.Round))

        for (idx in 0..3) {
            val f = (idx + 1) / 4.5f
            val bx = w * 0.29f * f + sway * f
            val by = h * (0.085f + 0.058f * f) + sway * 0.45f * f
            drawCircle(
                brush = Brush.radialGradient(listOf(bp.palette.coolAccent.copy(alpha = 0.78f), Color.Transparent), Offset(bx, by), 13f),
                radius = 13f,
                center = Offset(bx, by),
                blendMode = BlendMode.Screen,
            )
            drawCircle(color = Color(0xFFEAF6FF), radius = 2.5f, center = Offset(bx, by))
        }

        for (i in 0..7) {
            val gx = i * 16f
            val gh = 46f + (i % 3) * 20f
            val bladeL =
                ComposePath().apply {
                    moveTo(gx, h + 4f)
                    quadraticTo(gx + 8f + sway * 0.4f, h - gh * 0.6f, gx + 14f + sway, h - gh)
                    lineTo(gx + 7f, h + 4f)
                    close()
                }
            drawPath(bladeL, Color(0xFF03060F))

            val rx = w - i * 16f
            val bladeR =
                ComposePath().apply {
                    moveTo(rx, h + 4f)
                    quadraticTo(rx - 8f + sway * 0.4f, h - gh * 0.6f, rx - 14f + sway, h - gh)
                    lineTo(rx - 7f, h + 4f)
                    close()
                }
            drawPath(bladeR, Color(0xFF03060F))
        }
    }
}
