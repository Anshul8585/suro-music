package com.metrolist.android.suro

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import kotlin.math.abs

/**
 * Continuous, non-fixed Living World state.
 * Every field smoothly morphs mid-song based on real song metadata, album-art colors,
 * and live synced lyrics — never locked into static templates.
 */
data class LivingWorldTarget(
    val skyTop: Color,
    val skyMid: Color,
    val skyHorizon: Color,
    val waterTint: Color,
    val accentGlow: Color,
    val secondaryGlow: Color,
    val celestialElevation: Float, // 0.14 (high) .. 0.36 (low near horizon)
    val celestialWarmth: Float, // 0f = silver moon, 1f = golden warm orb
    val auroraIntensity: Float,
    val rainIntensity: Float,
    val fireflyIntensity: Float,
    val lanternIntensity: Float,
    val petalIntensity: Float,
    val starDensity: Float,
    val cloudDensity: Float,
    val mistOpacity: Float,
    val mountainScale: Float,
    val motionTempo: Float,
)

object SuroLivingStoryEngine {
    private val rainWords =
        listOf(
            "baarish", "barish", "rain", "boond", "bheeg", "saawan", "sawan", "barsaat",
            "barsat", "rimjhim", "monsoon", "drop", "tears", "aansu", "ansoo", "aansoo",
            "wet", "storm", "toofan", "baarishon", "bheege",
        )
    private val nightWords =
        listOf(
            "raat", "chand", "chaand", "moon", "taare", "sitaare", "sitare", "star",
            "night", "neend", "khwaab", "khwab", "sapna", "sapne", "andhera", "shaam",
            "midnight", "dark", "shadow", "saaya", "chup", "khamosh", "khamoshi",
        )
    private val goldenWords =
        listOf(
            "dhoop", "subah", "savera", "suraj", "roshni", "ujala", "sun", "morning",
            "golden", "shine", "light", "chamke", "kiran", "sooraj", "sunrise", "dawn",
            "kesariya", "rang", "saffron", "amber", "glow",
        )
    private val loveWords =
        listOf(
            "dil", "ishq", "pyaar", "pyar", "mohabbat", "yaad", "sukoon", "love",
            "heart", "jaan", "tera", "tum", "saath", "milna", "chahat", "aarzu",
            "arzu", "ehsaas", "feel", "soul", "rooh", "dhadkan", "zindagi", "hum",
        )
    private val skyJourneyWords =
        listOf(
            "hawa", "hawaa", "badal", "baadal", "aasman", "aasmaan", "sky", "wind",
            "pahad", "pahaad", "safar", "raasta", "rasta", "samundar", "lehar", "ocean",
            "sea", "wave", "fly", "udna", "parinde", "cloud", "mountain", "horizon",
        )
    private val emberWords =
        listOf(
            "aag", "junoon", "jalna", "fire", "flame", "burn", "spark", "energy",
            "beat", "dance", "nach", "josh", "wild", "thunder", "bijli",
        )

    fun resolveLivingWorld(
        songKey: String,
        songTitle: String,
        artist: String,
        activeLyric: String,
        dominantColor: Color,
        evolutionStep: Int,
    ): LivingWorldTarget {
        val hash = abs((songKey + songTitle + artist).hashCode())
        val seedA = (hash % 100) / 100f
        val seedB = ((hash / 100) % 100) / 100f
        val seedC = ((hash / 10000) % 100) / 100f

        // Deepen the song's real album-art color into a soothing ambient twilight base
        val ambientDominant =
            Color(
                red = (dominantColor.red * 0.42f + 0.04f).coerceIn(0.03f, 0.48f),
                green = (dominantColor.green * 0.42f + 0.05f).coerceIn(0.04f, 0.50f),
                blue = (dominantColor.blue * 0.48f + 0.09f).coerceIn(0.08f, 0.58f),
                alpha = 1f,
            )
        val softAccent =
            Color(
                red = (dominantColor.red * 0.55f + 0.42f).coerceIn(0.35f, 0.98f),
                green = (dominantColor.green * 0.55f + 0.42f).coerceIn(0.35f, 0.98f),
                blue = (dominantColor.blue * 0.55f + 0.45f).coerceIn(0.45f, 1.0f),
                alpha = 1f,
            )

        // Base breathing palette unique to this song (evolves gently across phases)
        val phaseDrift = (evolutionStep % 5) / 4f
        var skyTop = lerp(Color(0xFF050A19), ambientDominant.copy(alpha = 1f), 0.24f + seedA * 0.14f)
        var skyMid = lerp(Color(0xFF0E1D3B), ambientDominant, 0.46f)
        var skyHorizon = lerp(Color(0xFF1A3658), softAccent, 0.26f + phaseDrift * 0.12f)
        var waterTint = lerp(Color(0xFF040914), skyMid, 0.35f)
        var accentGlow = softAccent
        var secondaryGlow = lerp(Color(0xFF818CF8), softAccent, 0.45f)

        var celestialElevation = 0.18f + seedB * 0.10f + phaseDrift * 0.04f
        var celestialWarmth = 0.25f + seedC * 0.35f
        var auroraIntensity = 0.45f + seedA * 0.35f
        var rainIntensity = 0f
        var fireflyIntensity = 0.52f + seedB * 0.3f
        var lanternIntensity = 0.15f + seedC * 0.25f
        var petalIntensity = 0.18f
        var starDensity = 0.72f
        var cloudDensity = 0.48f + seedA * 0.25f
        var mistOpacity = 0.45f
        var mountainScale = 0.85f + seedB * 0.35f
        var motionTempo = 0.92f + seedC * 0.22f

        val lyric = activeLyric.lowercase()
        val combined = "$lyric ${songTitle.lowercase()}"

        val hasRain = rainWords.any { it in lyric } || (lyric.isBlank() && rainWords.any { it in combined })
        val hasNight = nightWords.any { it in lyric } || (lyric.isBlank() && nightWords.any { it in combined })
        val hasGolden = goldenWords.any { it in lyric } || (lyric.isBlank() && goldenWords.any { it in combined })
        val hasLove = loveWords.any { it in lyric } || (lyric.isBlank() && loveWords.any { it in combined })
        val hasSky = skyJourneyWords.any { it in lyric } || (lyric.isBlank() && skyJourneyWords.any { it in combined })
        val hasEmber = emberWords.any { it in lyric }

        // Smoothly layer emotional & environmental shifts on top of the song's unique base
        if (hasRain) {
            skyTop = lerp(skyTop, Color(0xFF07111F), 0.58f)
            skyMid = lerp(skyMid, Color(0xFF132A3E), 0.60f)
            skyHorizon = lerp(skyHorizon, Color(0xFF285570), 0.55f)
            accentGlow = lerp(accentGlow, Color(0xFF7DD3FC), 0.60f)
            secondaryGlow = lerp(secondaryGlow, Color(0xFF38BDF8), 0.55f)
            rainIntensity = 0.92f
            cloudDensity = 0.85f
            mistOpacity = 0.72f
            starDensity = 0.25f
            auroraIntensity = 0.28f
            celestialWarmth = 0.10f
            motionTempo = 1.15f
        }

        if (hasNight) {
            skyTop = lerp(skyTop, Color(0xFF030616), 0.55f)
            skyMid = lerp(skyMid, Color(0xFF0D173A), 0.52f)
            skyHorizon = lerp(skyHorizon, Color(0xFF1E3266), 0.48f)
            accentGlow = lerp(accentGlow, Color(0xFFBAE6FD), 0.55f)
            secondaryGlow = lerp(secondaryGlow, Color(0xFFA78BFA), 0.55f)
            starDensity = 1.0f
            auroraIntensity = 0.85f
            celestialElevation = 0.16f
            celestialWarmth = 0.12f
            fireflyIntensity = 0.65f
        }

        if (hasGolden) {
            skyTop = lerp(skyTop, Color(0xFF1B1432), 0.55f)
            skyMid = lerp(skyMid, Color(0xFF4A2545), 0.52f)
            skyHorizon = lerp(skyHorizon, Color(0xFFE88B5A), 0.62f)
            waterTint = lerp(waterTint, Color(0xFF1E1426), 0.55f)
            accentGlow = lerp(accentGlow, Color(0xFFFDE68A), 0.68f)
            secondaryGlow = lerp(secondaryGlow, Color(0xFFFB923C), 0.55f)
            celestialElevation = 0.31f
            celestialWarmth = 0.95f
            starDensity = 0.30f
            petalIntensity = 0.65f
            lanternIntensity = 0.55f
            auroraIntensity = 0.32f
        }

        if (hasLove) {
            skyTop = lerp(skyTop, Color(0xFF140B24), 0.48f)
            skyMid = lerp(skyMid, Color(0xFF311842), 0.48f)
            skyHorizon = lerp(skyHorizon, Color(0xFF833864), 0.48f)
            accentGlow = lerp(accentGlow, Color(0xFFF9A8D4), 0.55f)
            secondaryGlow = lerp(secondaryGlow, Color(0xFFFDBA74), 0.52f)
            lanternIntensity = 0.90f
            fireflyIntensity = 0.88f
            petalIntensity = 0.72f
            celestialWarmth = 0.68f
            auroraIntensity = 0.58f
        }

        if (hasSky) {
            skyTop = lerp(skyTop, Color(0xFF061529), 0.45f)
            skyMid = lerp(skyMid, Color(0xFF123656), 0.48f)
            skyHorizon = lerp(skyHorizon, Color(0xFF38BDF8), 0.36f)
            auroraIntensity = 0.95f
            cloudDensity = 0.78f
            mountainScale = 1.15f
            mistOpacity = 0.62f
        }

        if (hasEmber) {
            skyTop = lerp(skyTop, Color(0xFF190A14), 0.50f)
            skyMid = lerp(skyMid, Color(0xFF421522), 0.50f)
            skyHorizon = lerp(skyHorizon, Color(0xFFEA580C), 0.45f)
            accentGlow = lerp(accentGlow, Color(0xFFFDBA74), 0.68f)
            secondaryGlow = lerp(secondaryGlow, Color(0xFFF43F5E), 0.52f)
            lanternIntensity = 0.85f
            fireflyIntensity = 1.0f
            auroraIntensity = 0.75f
            motionTempo = 1.28f
        }

        return LivingWorldTarget(
            skyTop = skyTop,
            skyMid = skyMid,
            skyHorizon = skyHorizon,
            waterTint = waterTint,
            accentGlow = accentGlow,
            secondaryGlow = secondaryGlow,
            celestialElevation = celestialElevation.coerceIn(0.14f, 0.36f),
            celestialWarmth = celestialWarmth.coerceIn(0f, 1f),
            auroraIntensity = auroraIntensity.coerceIn(0.15f, 1f),
            rainIntensity = rainIntensity.coerceIn(0f, 1f),
            fireflyIntensity = fireflyIntensity.coerceIn(0.2f, 1f),
            lanternIntensity = lanternIntensity.coerceIn(0f, 1f),
            petalIntensity = petalIntensity.coerceIn(0f, 1f),
            starDensity = starDensity.coerceIn(0.2f, 1f),
            cloudDensity = cloudDensity.coerceIn(0.25f, 1f),
            mistOpacity = mistOpacity.coerceIn(0.25f, 0.85f),
            mountainScale = mountainScale.coerceIn(0.75f, 1.25f),
            motionTempo = motionTempo.coerceIn(0.8f, 1.35f),
        )
    }
}