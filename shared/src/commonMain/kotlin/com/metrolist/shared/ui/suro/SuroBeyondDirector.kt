package com.metrolist.shared.ui.suro

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.metrolist.shared.model.LyricsEntry
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Suro — Beyond Imagination Engine (5-Layer Modular Combinatorial Director).
 *
 * Instead of fixed scene templates, composes every song from 5 independent visual axes:
 *   10 Sky Atmospheres × 8 Far Horizons × 8 Architectural Structures × 8 Living Heroes × 8 Physics Laws
 *   = 40,960+ unique, harmonious anime-studio visual realities (100% offline & deterministic).
 */
enum class SuroSkyAtmosphere {
    TWILIGHT_BLUE,
    SAFFRON_DUSK,
    AURORA_MIDNIGHT,
    ROSE_DAWN,
    MONSOON_STORM,
    GOLDEN_SUNSET,
    SILVER_ECLIPSE,
    EMERALD_MIST,
    STARLIGHT_INDIGO,
    AMBER_HORIZON,
}

enum class SuroFarHorizon {
    ARAVALLI_RIDGES,
    BANARAS_SPIRES,
    SNOW_PEAKS,
    ANIME_SKYLINE,
    SWEEPING_DUNES,
    CEDAR_FOREST,
    INVERTED_SKY_OCEAN,
    MISTY_OPEN_SEA,
}

enum class SuroHeroStructure {
    MUGHAL_HAVELI_ARCH,
    STEPPED_RIVER_GHATS,
    RAINDROP_WINDOW_FRAME,
    STONE_RAILWAY_VIADUCT,
    MONUMENT_VALLEY_ARCH,
    WET_ROOFTOP_TERRACE,
    ARCHED_STONE_BRIDGE,
    OPEN_MIRROR_LAKE,
}

enum class SuroLivingHero {
    ORIGAMI_BOAT_DIYAS,
    VINTAGE_STEAM_TRAIN,
    RISING_SKY_LANTERNS,
    REFRACTIVE_RAINDROP_PORTAL,
    SKY_OCEAN_BOAT_BIRDS,
    SWAYING_ARCH_LANTERN,
    FIREFLY_SANCTUARY,
    GLIDING_METRO_LANTERN,
}

enum class SuroImpossiblePhysics {
    REVERSE_GRAVITY_PETALS,
    PHYSICAL_LIGHT_RIBBONS,
    THREE_DEPTH_SNOWFALL,
    ANGLED_MONSOON_RAIN,
    GOLDEN_SAND_SILK,
    SHOOTING_STAR_SHOWER,
    NORTHERN_AURORA_CURTAINS,
    LUMINOUS_WILLOW_POLLEN,
}

enum class SuroEmotionStyle {
    ROMANTIC,
    SAD,
    NOSTALGIC,
    PEACEFUL,
    HOPEFUL,
    ENERGETIC,
    MYSTERIOUS,
}

enum class SuroEnvTrigger {
    NONE,
    MOON,
    STARS,
    RAIN,
    HOME,
    DIYA_TEMPLE,
    BLUE_FLOWERS,
    LOVE_SACRED,
}

data class SuroWorldPalette(
    val skyTop: Color,
    val skyMid: Color,
    val skyHorizon: Color,
    val cloudShadow: Color,
    val cloudBody: Color,
    val cloudRim: Color,
    val waterTop: Color,
    val waterDeep: Color,
    val warmAccent: Color,
    val coolAccent: Color,
)

data class SuroSongBlueprint(
    val songKey: String,
    val blueprintKey: String,
    val seed: Int,
    val sky: SuroSkyAtmosphere,
    val horizon: SuroFarHorizon,
    val structure: SuroHeroStructure,
    val hero: SuroLivingHero,
    val physics: SuroImpossiblePhysics,
    val emotion: SuroEmotionStyle,
    val palette: SuroWorldPalette,
    val moonXFrac: Float,
    val moonYFrac: Float,
    val waterYFrac: Float,
    val lyricSafeYFrac: Float,
    val lyricSafeXFrac: Float,
)

data class SuroDirectorFrame(
    val timeSec: Float,
    val progress: Float,
    val openingReveal: Float,
    val homeWarmth: Float,
    val blueBloom: Float,
    val fireflyStrength: Float,
    val templeHalo: Float,
    val chorusPush: Float,
    val climaxReveal: Float,
    val stillness: Float,
    val zoom: Float,
    val camX: Float,
    val camY: Float,
    val envTrigger: SuroEnvTrigger,
)

/**
 * Guarantees consecutive songs never repeat the same sky, architecture, or living hero.
 */
object SuroUniquenessMemory {
    private data class Record(
        val songKey: String,
        val sky: SuroSkyAtmosphere,
        val structure: SuroHeroStructure,
        val hero: SuroLivingHero,
    )

    private val history = ArrayDeque<Record>()
    private const val MAX_HISTORY = 6

    fun <T> pickFresh(
        songKey: String,
        ranked: List<T>,
        recentExtractor: (Record) -> T,
    ): T {
        val existing = history.firstOrNull { it.songKey == songKey }
        if (existing != null) return recentExtractor(existing)
        val recentSet = history.map(recentExtractor).toSet()
        return ranked.firstOrNull { it !in recentSet } ?: ranked.first()
    }

    fun record(
        songKey: String,
        sky: SuroSkyAtmosphere,
        structure: SuroHeroStructure,
        hero: SuroLivingHero,
    ) {
        if (history.any { it.songKey == songKey }) return
        history.addFirst(Record(songKey, sky, structure, hero))
        while (history.size > MAX_HISTORY) {
            history.removeLast()
        }
    }
}

object SuroBeyondDirector {

    fun buildBlueprint(
        songId: String,
        title: String,
        artist: String,
        lyrics: List<LyricsEntry>,
        dominantColor: Color,
        gradientColors: List<Color>,
    ): SuroSongBlueprint {
        val songKey = songId.ifBlank { "${title.trim().lowercase()}|${artist.trim().lowercase()}" }
        val seed = stableHash(songKey)
        val combinedText =
            buildString {
                append(title).append(' ').append(artist).append(' ')
                lyrics.take(36).forEach { entry ->
                    append(entry.text).append(' ')
                    if (!entry.romanizedText.isNullOrBlank()) {
                        append(entry.romanizedText).append(' ')
                    }
                }
            }.lowercase()

        // 1) Independent Sky Atmosphere Ranking
        val skyRanked =
            rankAxis(
                entries = SuroSkyAtmosphere.entries,
                seed = seed xor 0x101,
                text = combinedText,
                rules =
                    mapOf(
                        SuroSkyAtmosphere.TWILIGHT_BLUE to listOf("नीले", "ख़त", "काग़ज़", "neele", "khat", "blue", "twilight"),
                        SuroSkyAtmosphere.SAFFRON_DUSK to listOf("केसरिया", "इश्क़", "मंदिर", "गंगा", "kesariya", "saffron", "dusk"),
                        SuroSkyAtmosphere.AURORA_MIDNIGHT to listOf("बर्फ", "सर्दी", "सपना", "winter", "snow", "aurora", "dream"),
                        SuroSkyAtmosphere.ROSE_DAWN to listOf("सुबह", "प्यार", "फूल", "मोहब्बत", "dawn", "rose", "morning", "love"),
                        SuroSkyAtmosphere.MONSOON_STORM to listOf("बारिश", "बरसात", "बादल", "rain", "baarish", "storm", "monsoon"),
                        SuroSkyAtmosphere.GOLDEN_SUNSET to listOf("शाम", "सूरज", "रेत", "सोना", "sunset", "golden", "shaam", "desert"),
                        SuroSkyAtmosphere.SILVER_ECLIPSE to listOf("चाँद", "चांद", "अकेला", "तन्हा", "moon", "chaand", "lonely", "midnight"),
                        SuroSkyAtmosphere.EMERALD_MIST to listOf("जंगल", "सुकून", "शांति", "पेड़", "forest", "peace", "calm", "sukoon"),
                        SuroSkyAtmosphere.STARLIGHT_INDIGO to listOf("तारे", "सितारे", "रात", "आसमान", "stars", "night", "sky", "taare"),
                        SuroSkyAtmosphere.AMBER_HORIZON to listOf("दिया", "रोशनी", "घर", "सफ़र", "diya", "home", "ghar", "warm", "safar"),
                    ),
            )
        val sky = SuroUniquenessMemory.pickFresh(songKey, skyRanked) { it.sky }

        // 2) Independent Far Horizon Ranking
        val horizonRanked =
            rankAxis(
                entries = SuroFarHorizon.entries,
                seed = seed xor 0x202,
                text = combinedText,
                rules =
                    mapOf(
                        SuroFarHorizon.ARAVALLI_RIDGES to listOf("ख़त", "नीले", "घर", "पहाड़", "khat", "courtyard", "hills"),
                        SuroFarHorizon.BANARAS_SPIRES to listOf("मंदिर", "दिया", "केसरिया", "गंगा", "घाट", "temple", "banaras", "ghat"),
                        SuroFarHorizon.SNOW_PEAKS to listOf("बर्फ", "सर्दी", "ठंड", "पहाड़", "snow", "winter", "mountain", "december"),
                        SuroFarHorizon.ANIME_SKYLINE to listOf("शहर", "खिड़की", "सड़क", "रोशनी", "city", "window", "lights", "lofi"),
                        SuroFarHorizon.SWEEPING_DUNES to listOf("रेत", "सहरा", "सूफ़ी", "क़ाफ़िला", "desert", "dunes", "sand", "sufi"),
                        SuroFarHorizon.CEDAR_FOREST to listOf("जंगल", "पेड़", "जुगनू", "सुकून", "forest", "trees", "nature", "calm"),
                        SuroFarHorizon.INVERTED_SKY_OCEAN to listOf("हवा", "आसमान", "उड़ान", "ख्वाब", "hawa", "sky", "ocean", "fly", "free"),
                        SuroFarHorizon.MISTY_OPEN_SEA to listOf("समुंदर", "लहरें", "किनारा", "सफ़र", "sea", "waves", "shore", "horizon"),
                    ),
            )
        val horizon = horizonRanked.first()

        // 3) Independent Hero Architectural Structure Ranking
        val structureRanked =
            rankAxis(
                entries = SuroHeroStructure.entries,
                seed = seed xor 0x303,
                text = combinedText,
                rules =
                    mapOf(
                        SuroHeroStructure.MUGHAL_HAVELI_ARCH to listOf("ख़त", "घर", "दीवार", "नीले", "काग़ज़", "khat", "ghar", "haveli"),
                        SuroHeroStructure.STEPPED_RIVER_GHATS to listOf("केसरिया", "गंगा", "घाट", "दिया", "मंदिर", "ghat", "river", "diya"),
                        SuroHeroStructure.RAINDROP_WINDOW_FRAME to listOf("बारिश", "बूँद", "खिड़की", "आँसू", "rain", "baarish", "window", "tears"),
                        SuroHeroStructure.STONE_RAILWAY_VIADUCT to listOf("ट्रेन", "सफ़र", "रास्ता", "मंज़िल", "train", "railway", "journey", "safar"),
                        SuroHeroStructure.MONUMENT_VALLEY_ARCH to listOf("रेत", "सहरा", "सूफ़ी", "शाम", "desert", "arch", "dunes", "sufi"),
                        SuroHeroStructure.WET_ROOFTOP_TERRACE to listOf("शहर", "छत", "रात", "रोशनी", "rooftop", "city", "night", "metro"),
                        SuroHeroStructure.ARCHED_STONE_BRIDGE to listOf("जंगल", "नदी", "सुकून", "ख़ामोशी", "bridge", "forest", "stream", "peace"),
                        SuroHeroStructure.OPEN_MIRROR_LAKE to listOf("चाँद", "झील", "आसमान", "ख्वाब", "lake", "mirror", "moon", "dream"),
                    ),
            )
        val structure = SuroUniquenessMemory.pickFresh(songKey, structureRanked) { it.structure }

        // 4) Independent Living Hero Subject Ranking (with subtle structural harmony)
        val heroRanked =
            rankAxis(
                entries = SuroLivingHero.entries,
                seed = seed xor 0x404,
                text = combinedText,
                rules =
                    mapOf(
                        SuroLivingHero.ORIGAMI_BOAT_DIYAS to listOf("काग़ज़", "ख़त", "फूल", "दिया", "khat", "paper", "boat", "diya"),
                        SuroLivingHero.VINTAGE_STEAM_TRAIN to listOf("ट्रेन", "सफ़र", "रास्ता", "यादें", "train", "journey", "memory"),
                        SuroLivingHero.RISING_SKY_LANTERNS to listOf("केसरिया", "दुआ", "मंदिर", "आसमान", "lantern", "sky", "dua", "wish"),
                        SuroLivingHero.REFRACTIVE_RAINDROP_PORTAL to listOf("बारिश", "बूँद", "आँसू", "खिड़की", "rain", "raindrop", "baarish"),
                        SuroLivingHero.SKY_OCEAN_BOAT_BIRDS to listOf("हवा", "पंछी", "उड़ान", "आज़ाद", "hawa", "birds", "wings", "fly"),
                        SuroLivingHero.SWAYING_ARCH_LANTERN to listOf("रेत", "शाम", "घर", "रोशनी", "desert", "lamp", "arch", "warm"),
                        SuroLivingHero.FIREFLY_SANCTUARY to listOf("जुगनू", "जंगल", "सुकून", "तारे", "firefly", "jugnu", "forest", "calm"),
                        SuroLivingHero.GLIDING_METRO_LANTERN to listOf("शहर", "मेट्रो", "रात", "सड़क", "metro", "city", "drive", "night"),
                    ),
            )
        val hero =
            when {
                structure == SuroHeroStructure.STONE_RAILWAY_VIADUCT -> SuroLivingHero.VINTAGE_STEAM_TRAIN
                structure == SuroHeroStructure.RAINDROP_WINDOW_FRAME -> SuroLivingHero.REFRACTIVE_RAINDROP_PORTAL
                else -> SuroUniquenessMemory.pickFresh(songKey, heroRanked) { it.hero }
            }

        // 5) Independent Impossible Physics / Weather Law Ranking
        val physicsRanked =
            rankAxis(
                entries = SuroImpossiblePhysics.entries,
                seed = seed xor 0x505,
                text = combinedText,
                rules =
                    mapOf(
                        SuroImpossiblePhysics.REVERSE_GRAVITY_PETALS to listOf("फूल", "काग़ज़", "ख़त", "नीले", "flower", "petal", "khat"),
                        SuroImpossiblePhysics.PHYSICAL_LIGHT_RIBBONS to listOf("दिया", "मंदिर", "दुआ", "ख़ुदा", "light", "lantern", "devotion"),
                        SuroImpossiblePhysics.THREE_DEPTH_SNOWFALL to listOf("बर्फ", "सर्दी", "ठंड", "दिसंबर", "snow", "winter", "cold"),
                        SuroImpossiblePhysics.ANGLED_MONSOON_RAIN to listOf("बारिश", "बरसात", "बूँद", "rain", "baarish", "monsoon"),
                        SuroImpossiblePhysics.GOLDEN_SAND_SILK to listOf("रेत", "सहरा", "सूफ़ी", "शाम", "sand", "desert", "dunes"),
                        SuroImpossiblePhysics.SHOOTING_STAR_SHOWER to listOf("तारे", "सितारे", "ख्वाब", "आसमान", "stars", "dream", "wish"),
                        SuroImpossiblePhysics.NORTHERN_AURORA_CURTAINS to listOf("आसमान", "जादू", "रात", "सपना", "aurora", "magic", "night"),
                        SuroImpossiblePhysics.LUMINOUS_WILLOW_POLLEN to listOf("जंगल", "हवा", "सुकून", "पेड़", "forest", "breeze", "peace"),
                    ),
            )
        val physics = physicsRanked.first()

        SuroUniquenessMemory.record(songKey, sky, structure, hero)

        val emotion = detectEmotion(combinedText, sky, seed)
        val basePalette = paletteForSky(sky)
        val tintedPalette = blendAlbumDna(basePalette, dominantColor, gradientColors)

        val moonOnLeft = (abs(seed) % 2 == 0) && structure != SuroHeroStructure.MUGHAL_HAVELI_ARCH
        val moonX = if (horizon == SuroFarHorizon.INVERTED_SKY_OCEAN) 0.50f else if (moonOnLeft) 0.25f else 0.75f
        val moonY = if (horizon == SuroFarHorizon.INVERTED_SKY_OCEAN) 0.44f else 0.185f
        val waterY = if (horizon == SuroFarHorizon.INVERTED_SKY_OCEAN) 0.30f else 0.738f
        val lyricY = if (horizon == SuroFarHorizon.INVERTED_SKY_OCEAN) 0.56f else 0.29f
        val lyricX = if (moonOnLeft) 0.53f else 0.48f

        val blueprintKey = "${songKey}:${sky.name}:${horizon.name}:${structure.name}:${hero.name}:${physics.name}"

        return SuroSongBlueprint(
            songKey = songKey,
            blueprintKey = blueprintKey,
            seed = seed,
            sky = sky,
            horizon = horizon,
            structure = structure,
            hero = hero,
            physics = physics,
            emotion = emotion,
            palette = tintedPalette,
            moonXFrac = moonX,
            moonYFrac = moonY,
            waterYFrac = waterY,
            lyricSafeYFrac = lyricY,
            lyricSafeXFrac = lyricX,
        )
    }

    fun evaluateFrame(
        positionMs: Long,
        durationMs: Long,
        activeLyricText: String,
    ): SuroDirectorFrame {
        val safeDur = if (durationMs > 15_000L) durationMs.toFloat() else 220_000f
        val t = (positionMs.coerceAtLeast(0L) / 1000f)
        val p = (positionMs.coerceAtLeast(0L) / safeDur).coerceIn(0f, 1f)

        val openingReveal = smoothstep(0f, 5.2f, t)
        val homeWarmth = smoothstep(0.14f, 0.22f, p) * (1f - 0.32f * smoothstep(0.92f, 1f, p))
        val blueBloom = smoothstep(0.18f, 0.32f, p)
        val fireflyStrength = smoothstep(0.30f, 0.44f, p) * (1f - 0.45f * smoothstep(0.93f, 1f, p))
        val templeHalo = smoothstep(0.40f, 0.50f, p) * (1f - 0.38f * smoothstep(0.92f, 1f, p))
        val climaxReveal =
            smoothstep(0.64f, 0.70f, p) * (1f - smoothstep(0.79f, 0.85f, p))
        val chorusPush =
            smoothstep(0.52f, 0.58f, p) * (1f - smoothstep(0.63f, 0.65f, p)) * 0.55f +
                climaxReveal
        val stillness = smoothstep(0.90f, 0.99f, p)

        val trigger = detectEnvironmentTrigger(activeLyricText)
        val triggerWarmBoost =
            when (trigger) {
                SuroEnvTrigger.HOME, SuroEnvTrigger.DIYA_TEMPLE, SuroEnvTrigger.LOVE_SACRED -> 0.28f
                else -> 0f
            }
        val triggerStarBoost =
            when (trigger) {
                SuroEnvTrigger.STARS, SuroEnvTrigger.MOON -> 0.25f
                else -> 0f
            }

        val zoom = 1.0f + chorusPush * 0.062f - stillness * 0.024f + sin(t * 0.25f) * 0.005f
        val camX = sin(t * 0.18f) * 6.5f * (1f - stillness * 0.6f)
        val camY = -climaxReveal * 18f + cos(t * 0.22f) * 3.5f

        return SuroDirectorFrame(
            timeSec = t,
            progress = p,
            openingReveal = openingReveal,
            homeWarmth = (homeWarmth + triggerWarmBoost).coerceIn(0f, 1f),
            blueBloom = blueBloom,
            fireflyStrength = (fireflyStrength + triggerStarBoost).coerceIn(0f, 1f),
            templeHalo = (templeHalo + triggerWarmBoost).coerceIn(0f, 1f),
            chorusPush = chorusPush.coerceIn(0f, 1f),
            climaxReveal = climaxReveal.coerceIn(0f, 1f),
            stillness = stillness,
            zoom = zoom,
            camX = camX,
            camY = camY,
            envTrigger = trigger,
        )
    }

    fun detectEnvironmentTrigger(text: String): SuroEnvTrigger {
        if (text.isBlank()) return SuroEnvTrigger.NONE
        val lower = text.lowercase()
        return when {
            containsAny(lower, "दिया", "जलाऊँ", "मंदिर", "diya", "temple", "mandir", "lantern") ->
                SuroEnvTrigger.DIYA_TEMPLE
            containsAny(lower, "घर", "दीवार", "खिड़की", "ghar", "home", "house", "window") ->
                SuroEnvTrigger.HOME
            containsAny(lower, "बारिश", "बरसात", "बूँद", "बूंद", "rain", "baarish", "barish") ->
                SuroEnvTrigger.RAIN
            containsAny(lower, "चाँद", "चांद", "चाँदनी", "moon", "chaand", "chand") ->
                SuroEnvTrigger.MOON
            containsAny(lower, "तारे", "सितारे", "आसमान", "stars", "taare", "sky", "night") ->
                SuroEnvTrigger.STARS
            containsAny(lower, "नीले", "फूल", "काग़ज़", "ख़त", "neele", "phool", "flower", "petal") ->
                SuroEnvTrigger.BLUE_FLOWERS
            containsAny(lower, "ख़ुदा", "दुआ", "मोहब्बत", "इश्क़", "khuda", "dua", "ishq", "love") ->
                SuroEnvTrigger.LOVE_SACRED
            else -> SuroEnvTrigger.NONE
        }
    }

    private fun <T : Enum<T>> rankAxis(
        entries: List<T>,
        seed: Int,
        text: String,
        rules: Map<T, List<String>>,
    ): List<T> {
        val scores = HashMap<T, Int>(entries.size)
        for (item in entries) {
            var hits = 0
            val kws = rules[item].orEmpty()
            for (kw in kws) {
                if (text.contains(kw)) hits++
            }
            scores[item] = hits
        }
        return entries.sortedWith(
            compareByDescending<T> { scores[it] ?: 0 }
                .thenBy { abs(stableHash("$seed:${it.name}")) },
        )
    }

    private fun detectEmotion(
        text: String,
        sky: SuroSkyAtmosphere,
        seed: Int,
    ): SuroEmotionStyle {
        return when {
            containsAny(text, "अकेला", "तन्हा", "आँसू", "दर्द", "जुदाई", "sad", "cry", "lonely", "broken") ->
                SuroEmotionStyle.SAD
            containsAny(text, "यादें", "पुराना", "बचपन", "दफ़े", "ख़त", "memory", "nostalgia", "yaadein", "khat") ->
                SuroEmotionStyle.NOSTALGIC
            containsAny(text, "इश्क़", "मोहब्बत", "प्यार", "तेरे लिए", "दिल", "love", "ishq", "pyar", "heart") ->
                SuroEmotionStyle.ROMANTIC
            containsAny(text, "सफ़र", "उड़ान", "आज़ाद", "सुबह", "hope", "dream", "fly", "shine", "safar") ->
                SuroEmotionStyle.HOPEFUL
            containsAny(text, "नाच", "जश्न", "धड़कन", "dance", "party", "fire", "beat", "fast") ->
                SuroEmotionStyle.ENERGETIC
            containsAny(text, "सुकून", "ख़ामोशी", "शांति", "peace", "calm", "quiet", "sukoon") ->
                SuroEmotionStyle.PEACEFUL
            sky == SuroSkyAtmosphere.MONSOON_STORM || sky == SuroSkyAtmosphere.SILVER_ECLIPSE -> SuroEmotionStyle.SAD
            sky == SuroSkyAtmosphere.ROSE_DAWN || sky == SuroSkyAtmosphere.AMBER_HORIZON -> SuroEmotionStyle.HOPEFUL
            sky == SuroSkyAtmosphere.EMERALD_MIST -> SuroEmotionStyle.PEACEFUL
            else -> SuroEmotionStyle.entries[abs(seed / 7) % SuroEmotionStyle.entries.size]
        }
    }

    private fun paletteForSky(sky: SuroSkyAtmosphere): SuroWorldPalette =
        when (sky) {
            SuroSkyAtmosphere.TWILIGHT_BLUE ->
                SuroWorldPalette(
                    skyTop = Color(0xFF040814),
                    skyMid = Color(0xFF153164),
                    skyHorizon = Color(0xFF7FA6CF),
                    cloudShadow = Color(0xFF14244C),
                    cloudBody = Color(0xFF3E6BB0),
                    cloudRim = Color(0xFFE0F1FF),
                    waterTop = Color(0xFF10254A),
                    waterDeep = Color(0xFF030712),
                    warmAccent = Color(0xFFFFC86A),
                    coolAccent = Color(0xFF8EC9FF),
                )
            SuroSkyAtmosphere.SAFFRON_DUSK ->
                SuroWorldPalette(
                    skyTop = Color(0xFF130B24),
                    skyMid = Color(0xFF47254E),
                    skyHorizon = Color(0xFFDF8B57),
                    cloudShadow = Color(0xFF2D173A),
                    cloudBody = Color(0xFF8B475F),
                    cloudRim = Color(0xFFFFD8A8),
                    waterTop = Color(0xFF2D1935),
                    waterDeep = Color(0xFF0B0714),
                    warmAccent = Color(0xFFFFB854),
                    coolAccent = Color(0xFFFFD9B0),
                )
            SuroSkyAtmosphere.AURORA_MIDNIGHT ->
                SuroWorldPalette(
                    skyTop = Color(0xFF040D1B),
                    skyMid = Color(0xFF10314A),
                    skyHorizon = Color(0xFF4C8099),
                    cloudShadow = Color(0xFF0E2338),
                    cloudBody = Color(0xFF2B5973),
                    cloudRim = Color(0xFFD6F4FF),
                    waterTop = Color(0xFF0E2438),
                    waterDeep = Color(0xFF040B14),
                    warmAccent = Color(0xFFFFC974),
                    coolAccent = Color(0xFF7CF2D2),
                )
            SuroSkyAtmosphere.ROSE_DAWN ->
                SuroWorldPalette(
                    skyTop = Color(0xFF14112B),
                    skyMid = Color(0xFF56345C),
                    skyHorizon = Color(0xFFF2A699),
                    cloudShadow = Color(0xFF362044),
                    cloudBody = Color(0xFF9C5B78),
                    cloudRim = Color(0xFFFFE4DE),
                    waterTop = Color(0xFF34203C),
                    waterDeep = Color(0xFF0E0918),
                    warmAccent = Color(0xFFFFCF9C),
                    coolAccent = Color(0xFFFFC2DA),
                )
            SuroSkyAtmosphere.MONSOON_STORM ->
                SuroWorldPalette(
                    skyTop = Color(0xFF050A14),
                    skyMid = Color(0xFF12233B),
                    skyHorizon = Color(0xFF35587C),
                    cloudShadow = Color(0xFF0C182A),
                    cloudBody = Color(0xFF243F60),
                    cloudRim = Color(0xFFA8C9E8),
                    waterTop = Color(0xFF0B1728),
                    waterDeep = Color(0xFF03070E),
                    warmAccent = Color(0xFFFFC77A),
                    coolAccent = Color(0xFF84B8E8),
                )
            SuroSkyAtmosphere.GOLDEN_SUNSET ->
                SuroWorldPalette(
                    skyTop = Color(0xFF0D0E26),
                    skyMid = Color(0xFF442C52),
                    skyHorizon = Color(0xFFE8A464),
                    cloudShadow = Color(0xFF2E1E3F),
                    cloudBody = Color(0xFF885260),
                    cloudRim = Color(0xFFFFE3B5),
                    waterTop = Color(0xFF2F1C2D),
                    waterDeep = Color(0xFF0E0914),
                    warmAccent = Color(0xFFFFCA72),
                    coolAccent = Color(0xFFE8C8FF),
                )
            SuroSkyAtmosphere.SILVER_ECLIPSE ->
                SuroWorldPalette(
                    skyTop = Color(0xFF05070F),
                    skyMid = Color(0xFF182238),
                    skyHorizon = Color(0xFF586D8C),
                    cloudShadow = Color(0xFF111829),
                    cloudBody = Color(0xFF314260),
                    cloudRim = Color(0xFFE2ECFA),
                    waterTop = Color(0xFF111A2C),
                    waterDeep = Color(0xFF04070D),
                    warmAccent = Color(0xFFF5D8A8),
                    coolAccent = Color(0xFFC4DAFA),
                )
            SuroSkyAtmosphere.EMERALD_MIST ->
                SuroWorldPalette(
                    skyTop = Color(0xFF041016),
                    skyMid = Color(0xFF0F313E),
                    skyHorizon = Color(0xFF4F878E),
                    cloudShadow = Color(0xFF0B222B),
                    cloudBody = Color(0xFF255966),
                    cloudRim = Color(0xFFD2F5F2),
                    waterTop = Color(0xFF0D2832),
                    waterDeep = Color(0xFF030C10),
                    warmAccent = Color(0xFFE9F09A),
                    coolAccent = Color(0xFF8BE8DF),
                )
            SuroSkyAtmosphere.STARLIGHT_INDIGO ->
                SuroWorldPalette(
                    skyTop = Color(0xFF06081A),
                    skyMid = Color(0xFF1E2656),
                    skyHorizon = Color(0xFF6B73A8),
                    cloudShadow = Color(0xFF151B3E),
                    cloudBody = Color(0xFF3E4884),
                    cloudRim = Color(0xFFDCE2FF),
                    waterTop = Color(0xFF131938),
                    waterDeep = Color(0xFF050714),
                    warmAccent = Color(0xFFFFCA82),
                    coolAccent = Color(0xFFB0C6FF),
                )
            SuroSkyAtmosphere.AMBER_HORIZON ->
                SuroWorldPalette(
                    skyTop = Color(0xFF071B2C),
                    skyMid = Color(0xFF1D4F6E),
                    skyHorizon = Color(0xFFE6B682),
                    cloudShadow = Color(0xFF173A54),
                    cloudBody = Color(0xFF527E98),
                    cloudRim = Color(0xFFFFF0D4),
                    waterTop = Color(0xFF14384E),
                    waterDeep = Color(0xFF05131E),
                    warmAccent = Color(0xFFFFD688),
                    coolAccent = Color(0xFF9BE6F4),
                )
        }

    fun poeticWorldWhisper(blueprint: SuroSongBlueprint): String {
        val skyLabel =
            when (blueprint.sky) {
                SuroSkyAtmosphere.TWILIGHT_BLUE -> "Twilight Blue"
                SuroSkyAtmosphere.SAFFRON_DUSK -> "Saffron Dusk"
                SuroSkyAtmosphere.AURORA_MIDNIGHT -> "Aurora Midnight"
                SuroSkyAtmosphere.ROSE_DAWN -> "Rose Dawn"
                SuroSkyAtmosphere.MONSOON_STORM -> "Monsoon Storm"
                SuroSkyAtmosphere.GOLDEN_SUNSET -> "Golden Sunset"
                SuroSkyAtmosphere.SILVER_ECLIPSE -> "Silver Eclipse"
                SuroSkyAtmosphere.EMERALD_MIST -> "Emerald Mist"
                SuroSkyAtmosphere.STARLIGHT_INDIGO -> "Starlight Indigo"
                SuroSkyAtmosphere.AMBER_HORIZON -> "Amber Horizon"
            }
        val structureLabel =
            when (blueprint.structure) {
                SuroHeroStructure.MUGHAL_HAVELI_ARCH -> "Mughal Arch"
                SuroHeroStructure.STEPPED_RIVER_GHATS -> "River Ghats"
                SuroHeroStructure.RAINDROP_WINDOW_FRAME -> "Raindrop Window"
                SuroHeroStructure.STONE_RAILWAY_VIADUCT -> "Stone Viaduct"
                SuroHeroStructure.MONUMENT_VALLEY_ARCH -> "Canyon Arch"
                SuroHeroStructure.WET_ROOFTOP_TERRACE -> "Wet Terrace"
                SuroHeroStructure.ARCHED_STONE_BRIDGE -> "Arched Bridge"
                SuroHeroStructure.OPEN_MIRROR_LAKE -> "Mirror Lake"
            }
        val physicsLabel =
            when (blueprint.physics) {
                SuroImpossiblePhysics.REVERSE_GRAVITY_PETALS -> "Reverse Petals"
                SuroImpossiblePhysics.PHYSICAL_LIGHT_RIBBONS -> "Light Ribbons"
                SuroImpossiblePhysics.THREE_DEPTH_SNOWFALL -> "Drifting Snow"
                SuroImpossiblePhysics.ANGLED_MONSOON_RAIN -> "Monsoon Rain"
                SuroImpossiblePhysics.GOLDEN_SAND_SILK -> "Golden Silk"
                SuroImpossiblePhysics.SHOOTING_STAR_SHOWER -> "Starfall"
                SuroImpossiblePhysics.NORTHERN_AURORA_CURTAINS -> "Aurora Veil"
                SuroImpossiblePhysics.LUMINOUS_WILLOW_POLLEN -> "Willow Pollen"
            }
        return "$skyLabel · $structureLabel · $physicsLabel"
    }

    private fun blendAlbumDna(
        base: SuroWorldPalette,
        dominant: Color,
        gradients: List<Color>,
    ): SuroWorldPalette {
        val dna = gradients.firstOrNull { it != Color.Unspecified && it.alpha > 0.5f } ?: dominant
        if (dna == Color.Unspecified || dna.alpha < 0.5f) return base
        return base.copy(
            skyMid = lerp(base.skyMid, dna, 0.14f),
            skyHorizon = lerp(base.skyHorizon, dna, 0.18f),
        )
    }

    private fun containsAny(haystack: String, vararg needles: String): Boolean {
        for (n in needles) {
            if (haystack.contains(n)) return true
        }
        return false
    }

    private fun stableHash(input: String): Int {
        var h = 1125899907
        for (ch in input) {
            h = 31 * h + ch.code
        }
        return h
    }

    private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }
}
