package com.metrolist.shared.ui.suro

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.metrolist.shared.model.LyricsEntry
import com.metrolist.shared.settings.defaultMultiplatformSettings
import com.russhwolf.settings.Settings
import kotlin.math.abs

/**
 * Six genuinely independent visual world archetypes — each with its own
 * camera language, silhouette, depth hierarchy, and composition grammar.
 */
enum class SuroSceneArchetype(
    val displayTitle: String,
    val cameraLanguage: String,
    val lyricSafeYFrac: Float,
) {
    COZY_RAINY_WINDOW(
        displayTitle = "Cozy Rainy Window",
        cameraLanguage = "Warm Lamp & Glass Rain",
        lyricSafeYFrac = 0.25f,
    ),
    NEON_HIGHWAY(
        displayTitle = "Neon Highway",
        cameraLanguage = "Midnight Perspective Drive",
        lyricSafeYFrac = 0.23f,
    ),
    DIYA_COURTYARD(
        displayTitle = "Diya Courtyard",
        cameraLanguage = "Sandstone & Incense Glow",
        lyricSafeYFrac = 0.24f,
    ),
    COSMIC_NEBULA(
        displayTitle = "Cosmic Nebula",
        cameraLanguage = "Orbital Stardust Drift",
        lyricSafeYFrac = 0.28f,
    ),
    GOLDEN_MEADOW(
        displayTitle = "Golden Meadow",
        cameraLanguage = "Sunlit Breeze & Petals",
        lyricSafeYFrac = 0.24f,
    ),
    MOONLIT_MIRROR_LAKE(
        displayTitle = "Moonlit Mirror Lake",
        cameraLanguage = "Silver Horizon & Reflections",
        lyricSafeYFrac = 0.24f,
    ),
}

data class SuroSceneBlueprint(
    val songKey: String,
    val blueprintKey: String,
    val seed: Int,
    val archetype: SuroSceneArchetype,
    val emotion: SuroEmotionStyle,
    val palette: SuroWorldPalette,
    val lyricSafeYFrac: Float,
    val lyricSafeXFrac: Float,
    val whisperLabel: String,
)

/**
 * Full-song Scene Lock memory:
 * - Restores the exact recognizable archetype when the same song is replayed.
 * - Prevents consecutive distinct songs from repeating the same scene composition.
 */
object SuroSceneLockMemory {
    private const val PREF_KEY = "suro_scene_lock_archetypes_v1"
    private const val MAX_RECENT = 4
    private const val MAX_SONG_CACHE = 200

    private val recentArchetypes = ArrayDeque<SuroSceneArchetype>()
    private val songArchetypeMap = LinkedHashMap<String, SuroSceneArchetype>()
    private var loaded = false
    private val settings: Settings? by lazy {
        runCatching { defaultMultiplatformSettings() }.getOrNull()
    }

    fun resolveLockedArchetype(
        songKey: String,
        rankedCandidates: List<SuroSceneArchetype>,
    ): SuroSceneArchetype {
        ensureLoaded()
        songArchetypeMap.remove(songKey)?.let { existing ->
            // Touch LRU order and restore exact locked archetype on replay (Condition #2)
            songArchetypeMap[songKey] = existing
            recordRecent(existing)
            return existing
        }
        // Recent history influences ONLY initial selection for a previously unseen song
        val lastOne = recentArchetypes.lastOrNull()
        val lastTwo = recentArchetypes.takeLast(2).toSet()
        val chosen =
            rankedCandidates.firstOrNull { it !in lastTwo }
                ?: rankedCandidates.firstOrNull { it != lastOne }
                ?: rankedCandidates.first()
        songArchetypeMap[songKey] = chosen
        while (songArchetypeMap.size > MAX_SONG_CACHE) {
            val oldestKey = songArchetypeMap.keys.firstOrNull() ?: break
            songArchetypeMap.remove(oldestKey)
        }
        persistSafely()
        recordRecent(chosen)
        return chosen
    }

    private fun recordRecent(archetype: SuroSceneArchetype) {
        if (recentArchetypes.lastOrNull() == archetype) return
        recentArchetypes.addLast(archetype)
        while (recentArchetypes.size > MAX_RECENT) {
            recentArchetypes.removeFirst()
        }
    }

    private fun ensureLoaded() {
        if (loaded) return
        loaded = true
        runCatching {
            val raw = settings?.getStringOrNull(PREF_KEY).orEmpty()
            if (raw.isBlank()) return
            for (line in raw.split('\n')) {
                val sep = line.lastIndexOf('=')
                if (sep <= 0 || sep >= line.lastIndex) continue
                val key = line.substring(0, sep)
                val name = line.substring(sep + 1)
                val parsed = SuroSceneArchetype.entries.firstOrNull { it.name == name } ?: continue
                if (key.isNotBlank()) {
                    songArchetypeMap.remove(key)
                    songArchetypeMap[key] = parsed
                }
            }
            while (songArchetypeMap.size > MAX_SONG_CACHE) {
                val oldestKey = songArchetypeMap.keys.firstOrNull() ?: break
                songArchetypeMap.remove(oldestKey)
            }
        }.onFailure {
            songArchetypeMap.clear()
        }
    }

    private fun persistSafely() {
        runCatching {
            val serialized =
                buildString {
                    var first = true
                    for ((k, v) in songArchetypeMap) {
                        val safeKey = k.replace('\n', ' ').replace('=', '_')
                        if (!first) append('\n')
                        append(safeKey)
                        append('=')
                        append(v.name)
                        first = false
                    }
                }
            if (serialized.isNotEmpty()) {
                settings?.putString(PREF_KEY, serialized)
            }
        }
    }
}

/**
 * Phase 1 Scene Director:
 * Evaluates overall lyrics meaning, repeated emotional themes, song mood,
 * album-art palette, and recent scene history to lock ONE primary archetype
 * for the entire song. Individual lyrics trigger contextual reactions inside
 * that locked world rather than flipping the world.
 */
object SuroSceneDirector {
    fun stableSongKey(
        songId: String,
        title: String,
        artist: String,
    ): String {
        val cleanId = songId.trim()
        if (cleanId.isNotEmpty()) return "id:$cleanId"
        val normTitle = title.trim().lowercase()
        val normArtist = artist.trim().lowercase()
        return "meta:$normTitle|$normArtist"
    }

    fun buildSceneBlueprint(
        songId: String,
        title: String,
        artist: String,
        lyrics: List<LyricsEntry>,
        dominantColor: Color = Color.Unspecified,
        gradientColors: List<Color> = emptyList(),
    ): SuroSceneBlueprint {
        val songKey = stableSongKey(songId, title, artist)
        val seed = stableHash("$songKey|${title.lowercase()}|${artist.lowercase()}")
        val allText =
            buildString {
                append(title.lowercase())
                append(' ')
                append(artist.lowercase())
                for (entry in lyrics) {
                    append(' ')
                    append(entry.text.lowercase())
                    if (!entry.romanizedText.isNullOrBlank()) {
                        append(' ')
                        append(entry.romanizedText.orEmpty().lowercase())
                    }
                }
            }
        val tokens = tokenize(allText)
        val scores = scoreArchetypes(tokens, allText, dominantColor, seed)
        val ranked = scores.entries.sortedByDescending { it.value }.map { it.key }
        val lockedArchetype = SuroSceneLockMemory.resolveLockedArchetype(songKey, ranked)
        val emotion = inferEmotion(tokens, lockedArchetype, seed)
        val basePalette = paletteFor(lockedArchetype, seed)
        val blendedPalette = blendAlbumDna(basePalette, dominantColor, gradientColors)

        val whisper = "${lockedArchetype.displayTitle} · ${lockedArchetype.cameraLanguage}"
        val blueprintKey = "$songKey|${lockedArchetype.name}|${emotion.name}|${abs(seed) % 97}"

        return SuroSceneBlueprint(
            songKey = songKey,
            blueprintKey = blueprintKey,
            seed = seed,
            archetype = lockedArchetype,
            emotion = emotion,
            palette = blendedPalette,
            lyricSafeYFrac = lockedArchetype.lyricSafeYFrac,
            lyricSafeXFrac = 0.50f,
            whisperLabel = whisper,
        )
    }

    private fun scoreArchetypes(
        tokens: List<String>,
        fullText: String,
        dominantColor: Color,
        seed: Int,
    ): Map<SuroSceneArchetype, Float> {
        val map = LinkedHashMap<SuroSceneArchetype, Float>()
        for (a in SuroSceneArchetype.entries) {
            // Deterministic subtle tie-breaker so instrumental / lyric-less songs still spread evenly
            val tieBreak = ((abs(stableHash("${a.name}|$seed")) % 100) / 1000f)
            map[a] = tieBreak
        }

        fun addWeight(archetype: SuroSceneArchetype, hits: Int, weight: Float) {
            if (hits > 0) {
                // Logarithmic diminishing returns so 1 isolated keyword never hijacks the world,
                // while repeated themes across the song decisively lock the archetype.
                val score = if (hits == 1) weight * 0.55f else weight * (1.1f + (hits - 1).coerceAtMost(6) * 0.42f)
                map[archetype] = (map[archetype] ?: 0f) + score
            }
        }

        val rainWindowHits =
            countTokenMatches(
                tokens,
                setOf(
                    "baarish", "barish", "barsaat", "boond", "bheeg", "khidki", "kamra", "chai", "khat",
                    "rain", "window", "coffee", "room", "lonely", "tanha", "aansu", "dard", "yaad", "yaadein",
                    "बारिश", "बरसात", "बूँद", "बूंद", "भीग", "खिड़की", "कमरा", "ख़त", "खत", "तन्हा", "आँसू", "दर्द", "याद",
                ),
            )
        val neonDriveHits =
            countTokenMatches(
                tokens,
                setOf(
                    "shehar", "shahar", "sadak", "raasta", "safar", "gaadi", "car", "drive", "highway",
                    "neon", "city", "lights", "nightlife", "party", "beat", "fast", "speed", "midnight",
                    "शहर", "सड़क", "रास्ता", "सफ़र", "सफर", "तेज़", "रफ़्तार", "शाम",
                ),
            )
        val diyaCourtyardHits =
            countTokenMatches(
                tokens,
                setOf(
                    "diya", "mandir", "dua", "khuda", "rab", "ghar", "aangan", "haveli", "shama", "chirag",
                    "ibadat", "sajda", "noor", "roshni", "temple", "prayer", "candle", "home", "sacred", "ishq",
                    "दिया", "मंदिर", "दुआ", "ख़ुदा", "खुदा", "रब", "घर", "आँगन", "शमा", "इबादत", "नूर", "रोशनी", "इश्क़",
                ),
            )
        val cosmicHits =
            countTokenMatches(
                tokens,
                setOf(
                    "taare", "sitare", "aasman", "falak", "khwaab", "sapna", "jannat", "brahmand", "antariksh",
                    "stars", "galaxy", "space", "cosmos", "nebula", "universe", "dream", "floating", "infinite", "gravity",
                    "तारे", "सितारे", "आसमान", "फ़लक", "ख़्वाब", "सपना", "जन्नत", "अंतरिक्ष",
                ),
            )
        val meadowHits =
            countTokenMatches(
                tokens,
                setOf(
                    "phool", "gulab", "bahaar", "subah", "dhoop", "savera", "hawa", "khushboo", "bagiya", "muskaan",
                    "flower", "flowers", "petals", "sun", "sunlight", "morning", "spring", "meadow", "breeze", "smile", "bloom",
                    "फूल", "गुलाब", "बहार", "सुबह", "धूप", "सवेरा", "हवा", "खुशबू", "बगिया", "मुस्कान", "हँसी",
                ),
            )
        val lakeHits =
            countTokenMatches(
                tokens,
                setOf(
                    "chaand", "chand", "chandni", "dariya", "nadi", "samundar", "kinara", "ghat", "kashti", "lehar",
                    "moon", "moonlight", "lake", "river", "ocean", "sea", "shore", "wave", "waves", "reflection",
                    "चाँद", "चांद", "चाँदनी", "दरिया", "नदी", "समंदर", "किनारा", "घाट", "कश्ती", "लहर",
                ),
            )

        addWeight(SuroSceneArchetype.COZY_RAINY_WINDOW, rainWindowHits, 1.35f)
        addWeight(SuroSceneArchetype.NEON_HIGHWAY, neonDriveHits, 1.30f)
        addWeight(SuroSceneArchetype.DIYA_COURTYARD, diyaCourtyardHits, 1.35f)
        addWeight(SuroSceneArchetype.COSMIC_NEBULA, cosmicHits, 1.28f)
        addWeight(SuroSceneArchetype.GOLDEN_MEADOW, meadowHits, 1.32f)
        addWeight(SuroSceneArchetype.MOONLIT_MIRROR_LAKE, lakeHits, 1.25f)

        // Album-art color temperature gently nudges mood without overriding strong lyrics
        if (dominantColor != Color.Unspecified && dominantColor.alpha > 0.5f) {
            val warmth = dominantColor.red - dominantColor.blue
            val luminance = dominantColor.red * 0.3f + dominantColor.green * 0.59f + dominantColor.blue * 0.11f
            when {
                warmth > 0.22f && luminance > 0.45f ->
                    map[SuroSceneArchetype.GOLDEN_MEADOW] = (map[SuroSceneArchetype.GOLDEN_MEADOW] ?: 0f) + 0.45f
                warmth > 0.18f ->
                    map[SuroSceneArchetype.DIYA_COURTYARD] = (map[SuroSceneArchetype.DIYA_COURTYARD] ?: 0f) + 0.42f
                dominantColor.red > 0.45f && dominantColor.blue > 0.45f ->
                    map[SuroSceneArchetype.NEON_HIGHWAY] = (map[SuroSceneArchetype.NEON_HIGHWAY] ?: 0f) + 0.42f
                luminance < 0.24f && fullText.length < 40 ->
                    map[SuroSceneArchetype.COSMIC_NEBULA] = (map[SuroSceneArchetype.COSMIC_NEBULA] ?: 0f) + 0.35f
            }
        }
        return map
    }

    private fun inferEmotion(
        tokens: List<String>,
        archetype: SuroSceneArchetype,
        seed: Int,
    ): SuroEmotionStyle {
        val sad = countTokenMatches(tokens, setOf("dard", "aansu", "tanha", "judai", "alvida", "sad", "cry", "broken", "दर्द", "आँसू", "तन्हा", "जुदाई"))
        val nostalgic = countTokenMatches(tokens, setOf("yaad", "yaadein", "khat", "beeta", "purana", "memory", "memories", "याद", "ख़त", "बीता"))
        val romantic = countTokenMatches(tokens, setOf("ishq", "mohabbat", "pyaar", "dil", "sanam", "love", "heart", "इश्क़", "मोहब्बत", "प्यार", "दिल"))
        val hopeful = countTokenMatches(tokens, setOf("subah", "roshni", "noor", "dua", "khwaab", "hope", "light", "dream", "सुबह", "रोशनी", "दुआ", "ख़्वाब"))
        val energetic = countTokenMatches(tokens, setOf("junoon", "aag", "raftaar", "party", "dance", "fire", "fast", "जुनून", "आग"))

        return when {
            sad >= 2 -> SuroEmotionStyle.SAD
            nostalgic >= 2 -> SuroEmotionStyle.NOSTALGIC
            romantic >= 2 -> SuroEmotionStyle.ROMANTIC
            energetic >= 2 -> SuroEmotionStyle.ENERGETIC
            hopeful >= 2 -> SuroEmotionStyle.HOPEFUL
            else ->
                when (archetype) {
                    SuroSceneArchetype.COZY_RAINY_WINDOW -> SuroEmotionStyle.SAD
                    SuroSceneArchetype.NEON_HIGHWAY -> SuroEmotionStyle.ENERGETIC
                    SuroSceneArchetype.DIYA_COURTYARD -> SuroEmotionStyle.NOSTALGIC
                    SuroSceneArchetype.COSMIC_NEBULA -> SuroEmotionStyle.MYSTERIOUS
                    SuroSceneArchetype.GOLDEN_MEADOW -> SuroEmotionStyle.HOPEFUL
                    SuroSceneArchetype.MOONLIT_MIRROR_LAKE ->
                        if (abs(seed) % 2 == 0) SuroEmotionStyle.ROMANTIC else SuroEmotionStyle.PEACEFUL
                }
        }
    }

    private fun paletteFor(archetype: SuroSceneArchetype, seed: Int): SuroWorldPalette {
        val variant = abs(seed) % 2
        return when (archetype) {
            SuroSceneArchetype.COZY_RAINY_WINDOW ->
                SuroWorldPalette(
                    skyTop = Color(0xFF0A101E),
                    skyMid = Color(0xFF17253D),
                    skyHorizon = Color(0xFF283952),
                    cloudShadow = Color(0xFF141824),
                    cloudBody = Color(0xFF2B221D),
                    cloudRim = Color(0xFFFFD9A0),
                    waterTop = Color(0xFF1A1410),
                    waterDeep = Color(0xFF0A0807),
                    warmAccent = Color(0xFFFFBE66),
                    coolAccent = Color(0xFF8CC4F5),
                )

            SuroSceneArchetype.NEON_HIGHWAY ->
                if (variant == 0) {
                    SuroWorldPalette(
                        skyTop = Color(0xFF070716),
                        skyMid = Color(0xFF191236),
                        skyHorizon = Color(0xFF3E194D),
                        cloudShadow = Color(0xFF140E26),
                        cloudBody = Color(0xFF251A42),
                        cloudRim = Color(0xFFFF72B6),
                        waterTop = Color(0xFF121024),
                        waterDeep = Color(0xFF06060F),
                        warmAccent = Color(0xFFFF4D8D),
                        coolAccent = Color(0xFF42E8FF),
                    )
                } else {
                    SuroWorldPalette(
                        skyTop = Color(0xFF060C18),
                        skyMid = Color(0xFF11203B),
                        skyHorizon = Color(0xFF2C264A),
                        cloudShadow = Color(0xFF0E1629),
                        cloudBody = Color(0xFF1D2C4D),
                        cloudRim = Color(0xFFFF9A62),
                        waterTop = Color(0xFF0F1524),
                        waterDeep = Color(0xFF050810),
                        warmAccent = Color(0xFFFF784F),
                        coolAccent = Color(0xFF56E0FF),
                    )
                }

            SuroSceneArchetype.DIYA_COURTYARD ->
                SuroWorldPalette(
                    skyTop = Color(0xFF130B0D),
                    skyMid = Color(0xFF2B1816),
                    skyHorizon = Color(0xFF5A2F20),
                    cloudShadow = Color(0xFF241411),
                    cloudBody = Color(0xFF3B221B),
                    cloudRim = Color(0xFFFFDFA6),
                    waterTop = Color(0xFF23140E),
                    waterDeep = Color(0xFF0D0705),
                    warmAccent = Color(0xFFFFB84D),
                    coolAccent = Color(0xFFFFE5B8),
                )

            SuroSceneArchetype.COSMIC_NEBULA ->
                if (variant == 0) {
                    SuroWorldPalette(
                        skyTop = Color(0xFF040510),
                        skyMid = Color(0xFF101336),
                        skyHorizon = Color(0xFF27184A),
                        cloudShadow = Color(0xFF0D0F29),
                        cloudBody = Color(0xFF20225A),
                        cloudRim = Color(0xFFC2B8FF),
                        waterTop = Color(0xFF0A0D24),
                        waterDeep = Color(0xFF03040B),
                        warmAccent = Color(0xFFFF9AD5),
                        coolAccent = Color(0xFF7CE8FF),
                    )
                } else {
                    SuroWorldPalette(
                        skyTop = Color(0xFF030B12),
                        skyMid = Color(0xFF0A2438),
                        skyHorizon = Color(0xFF164259),
                        cloudShadow = Color(0xFF081B2B),
                        cloudBody = Color(0xFF12364C),
                        cloudRim = Color(0xFF9EFFEE),
                        waterTop = Color(0xFF071926),
                        waterDeep = Color(0xFF020910),
                        warmAccent = Color(0xFFFFD28E),
                        coolAccent = Color(0xFF69F0DF),
                    )
                }

            SuroSceneArchetype.GOLDEN_MEADOW ->
                SuroWorldPalette(
                    skyTop = Color(0xFF253B6E),
                    skyMid = Color(0xFF6B5E82),
                    skyHorizon = Color(0xFFF0A768),
                    cloudShadow = Color(0xFF4A4461),
                    cloudBody = Color(0xFF8C6E6B),
                    cloudRim = Color(0xFFFFF1C7),
                    waterTop = Color(0xFF384020),
                    waterDeep = Color(0xFF141B0D),
                    warmAccent = Color(0xFFFFD878),
                    coolAccent = Color(0xFFFFB7C5),
                )

            SuroSceneArchetype.MOONLIT_MIRROR_LAKE ->
                SuroWorldPalette(
                    skyTop = Color(0xFF060E24),
                    skyMid = Color(0xFF142B54),
                    skyHorizon = Color(0xFF2F5480),
                    cloudShadow = Color(0xFF10203F),
                    cloudBody = Color(0xFF25416E),
                    cloudRim = Color(0xFFE6F2FF),
                    waterTop = Color(0xFF16355C),
                    waterDeep = Color(0xFF050E1E),
                    warmAccent = Color(0xFFFFD07B),
                    coolAccent = Color(0xFF8EC5FF),
                )
        }
    }

    private fun blendAlbumDna(
        base: SuroWorldPalette,
        dominant: Color,
        gradients: List<Color>,
    ): SuroWorldPalette {
        val dna = gradients.firstOrNull { it != Color.Unspecified && it.alpha > 0.5f } ?: dominant
        if (dna == Color.Unspecified || dna.alpha < 0.5f) return base
        return base.copy(
            skyMid = lerp(base.skyMid, dna, 0.12f),
            skyHorizon = lerp(base.skyHorizon, dna, 0.16f),
        )
    }

    private fun tokenize(text: String): List<String> {
        if (text.isBlank()) return emptyList()
        val result = ArrayList<String>(64)
        val sb = StringBuilder()
        for (ch in text) {
            if (ch.isLetterOrDigit() || ch in '\u0900'..'\u097F') {
                sb.append(ch)
            } else if (sb.isNotEmpty()) {
                result.add(sb.toString())
                sb.clear()
            }
        }
        if (sb.isNotEmpty()) result.add(sb.toString())
        return result
    }

    private fun countTokenMatches(tokens: List<String>, vocab: Set<String>): Int {
        var count = 0
        for (t in tokens) {
            if (t in vocab) count++
        }
        return count
    }

    private fun stableHash(input: String): Int {
        var h = 1125899907
        for (ch in input) {
            h = 31 * h + ch.code
        }
        return h
    }
}
