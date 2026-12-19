package com.metrolist.shared.ui.suro

import com.metrolist.shared.model.LyricsEntry

/**
 * Eight semantic visual event families for context-aware lyric choreography.
 */
enum class SuroSemanticEventType(val label: String) {
    NONE("ambient"),
    NATURE_BLOOM("nature.petals"),
    WRITING_INK("writing.ink_ribbon"),
    WEATHER_RAIN("weather.rain_surge"),
    CELESTIAL_GLOW("celestial.starlight"),
    WARM_LIGHT("light.warm_glow"),
    EMOTION_PULSE("emotion.heart_pulse"),
    EMOTION_STILLNESS("emotion.stillness"),
    SPIRITUAL_RAYS("spiritual.light_rays"),
    MEMORY_MOTIF("memory.bokeh_echo"),
}

data class SuroScheduledEvent(
    val lyricIndex: Int,
    val startMs: Long,
    val endMs: Long,
    val primary: SuroSemanticEventType,
    val supporting: SuroSemanticEventType,
    val confidence: Float,
    val matchedPhrase: String,
    val isChorusBoost: Boolean,
)

data class SuroVisualMemoryState(
    val lingeringPetals: Float = 0f,
    val lingeringEmbers: Float = 0f,
    val lingeringRain: Float = 0f,
    val lingeringInkMotes: Float = 0f,
    val lingeringStarlight: Float = 0f,
    val lingeringMemoryBokeh: Float = 0f,
)

data class SuroActiveChoreography(
    val primary: SuroSemanticEventType = SuroSemanticEventType.NONE,
    val supporting: SuroSemanticEventType = SuroSemanticEventType.NONE,
    val primaryIntensity: Float = 0f,
    val supportingIntensity: Float = 0f,
    val matchedPhrase: String = "",
    val memory: SuroVisualMemoryState = SuroVisualMemoryState(),
    val memoryEvents: List<VisualMemoryEvent> = emptyList(),
)

data class SuroChoreographyTimeline(
    val events: List<SuroScheduledEvent>,
) {
    /**
     * Pure deterministic evaluation at any playback timestamp (seek-safe!).
     * Reconstructs BOTH the active event and persistent Visual Event Memory
     * from earlier lines in the song.
     */
    fun evaluateAt(correctedPosMs: Long): SuroActiveChoreography {
        if (events.isEmpty()) return SuroActiveChoreography()

        var activePrimary = SuroSemanticEventType.NONE
        var activeSupporting = SuroSemanticEventType.NONE
        var primaryStrength = 0f
        var supportingStrength = 0f
        var matched = ""

        var petalsMem = 0f
        var embersMem = 0f
        var rainMem = 0f
        var inkMem = 0f
        var starMem = 0f
        var bokehMem = 0f
        val recentMemoryEvents = ArrayList<VisualMemoryEvent>(8)

        for (ev in events) {
            if (ev.startMs > correctedPosMs) break

            val duration = (ev.endMs - ev.startMs).coerceAtLeast(1_600L).toFloat()
            val elapsed = (correctedPosMs - ev.startMs).toFloat()

            if (correctedPosMs <= ev.endMs) {
                val norm = (elapsed / duration).coerceIn(0f, 1f)
                val env =
                    when {
                        norm < 0.16f -> norm / 0.16f
                        norm > 0.78f -> ((1f - norm) / 0.22f).coerceIn(0f, 1f)
                        else -> 1f
                    }
                val boost = if (ev.isChorusBoost) 1.15f else 1f
                activePrimary = ev.primary
                activeSupporting = ev.supporting
                primaryStrength = (env * ev.confidence * boost).coerceIn(0f, 1f)
                supportingStrength =
                    if (ev.supporting != SuroSemanticEventType.NONE) {
                        (env * 0.55f).coerceIn(0f, 0.7f)
                    } else {
                        0f
                    }
                matched = ev.matchedPhrase
            }

            // Visual Event Memory: once triggered, motif softly lingers in the world
            // with a gentle decay tail (26s strong + subtle 0.22 floor for story continuity)
            val ageMs = (correctedPosMs - ev.startMs).coerceAtLeast(0L)
            val ageSec = ageMs / 1000f
            val tail = (1f - ageSec / 34f).coerceIn(0.20f, 1f) * ev.confidence
            if (ageMs <= 34_000L && ev.primary != SuroSemanticEventType.NONE) {
                val ax = 0.18f + ((ev.lyricIndex * 37 + 13) % 64) / 100f
                val ay = 0.28f + ((ev.lyricIndex * 29 + 19) % 44) / 100f
                recentMemoryEvents.add(
                    VisualMemoryEvent(
                        id = "${ev.lyricIndex}:${ev.primary.name}",
                        timestampMs = ev.startMs,
                        anchorX = ax,
                        anchorY = ay,
                        intensity = tail,
                        durationMs = 34_000L,
                        eventType = ev.primary,
                    ),
                )
                if (recentMemoryEvents.size > 6) {
                    recentMemoryEvents.removeAt(0)
                }
            }
            when (ev.primary) {
                SuroSemanticEventType.NATURE_BLOOM -> petalsMem = maxOf(petalsMem, tail)
                SuroSemanticEventType.WARM_LIGHT, SuroSemanticEventType.EMOTION_PULSE -> embersMem = maxOf(embersMem, tail)
                SuroSemanticEventType.WEATHER_RAIN -> rainMem = maxOf(rainMem, tail)
                SuroSemanticEventType.WRITING_INK -> inkMem = maxOf(inkMem, tail)
                SuroSemanticEventType.CELESTIAL_GLOW, SuroSemanticEventType.SPIRITUAL_RAYS -> starMem = maxOf(starMem, tail)
                SuroSemanticEventType.MEMORY_MOTIF -> bokehMem = maxOf(bokehMem, tail)
                else -> Unit
            }
        }

        return SuroActiveChoreography(
            primary = activePrimary,
            supporting = activeSupporting,
            primaryIntensity = primaryStrength,
            supportingIntensity = supportingStrength,
            matchedPhrase = matched,
            memory =
                SuroVisualMemoryState(
                    lingeringPetals = petalsMem,
                    lingeringEmbers = embersMem,
                    lingeringRain = rainMem,
                    lingeringInkMotes = inkMem,
                    lingeringStarlight = starMem,
                    lingeringMemoryBokeh = bokehMem,
                ),
            memoryEvents = recentMemoryEvents,
        )
    }
}

/**
 * Phase 2 Lyric Choreography Engine:
 * - Level A: 100+ Hindi (Devanagari + Romanized Hinglish) & English keywords in 8 semantic families.
 * - Level B: Token-boundary matching (never substring), phrase-first evaluation, confidence gating (>= 0.62).
 * - Level C: Max 1 primary + max 1 supporting event per line, 2.8s duplicate cooldown, chorus boost.
 */
object SuroLyricChoreographer {
    private const val MIN_CONFIDENCE = 0.62f
    private const val SAME_EVENT_COOLDOWN_MS = 2_800L

    private data class PhraseRule(
        val phrase: String,
        val event: SuroSemanticEventType,
        val confidence: Float,
    )

    private val phraseRules =
        listOf(
            PhraseRule("kagaz ke phool", SuroSemanticEventType.NATURE_BLOOM, 0.96f),
            PhraseRule("काग़ज़ के फूल", SuroSemanticEventType.NATURE_BLOOM, 0.96f),
            PhraseRule("नीले फूल", SuroSemanticEventType.NATURE_BLOOM, 0.95f),
            PhraseRule("neele phool", SuroSemanticEventType.NATURE_BLOOM, 0.95f),
            PhraseRule("khat likhu", SuroSemanticEventType.WRITING_INK, 0.96f),
            PhraseRule("ख़त लिखूँ", SuroSemanticEventType.WRITING_INK, 0.96f),
            PhraseRule("shayar bana", SuroSemanticEventType.WRITING_INK, 0.92f),
            PhraseRule("शायर बना", SuroSemanticEventType.WRITING_INK, 0.92f),
            PhraseRule("nagma likha", SuroSemanticEventType.WRITING_INK, 0.92f),
            PhraseRule("नग़्मा लिखा", SuroSemanticEventType.WRITING_INK, 0.92f),
            PhraseRule("diya jalau", SuroSemanticEventType.WARM_LIGHT, 0.96f),
            PhraseRule("दिया जलाऊँ", SuroSemanticEventType.WARM_LIGHT, 0.96f),
            PhraseRule("ghar banau", SuroSemanticEventType.WARM_LIGHT, 0.90f),
            PhraseRule("घर बनाऊँ", SuroSemanticEventType.WARM_LIGHT, 0.90f),
            PhraseRule("maangu dua", SuroSemanticEventType.SPIRITUAL_RAYS, 0.95f),
            PhraseRule("माँगूँ दुआ", SuroSemanticEventType.SPIRITUAL_RAYS, 0.95f),
            PhraseRule("tu khuda", SuroSemanticEventType.SPIRITUAL_RAYS, 0.96f),
            PhraseRule("तू ख़ुदा", SuroSemanticEventType.SPIRITUAL_RAYS, 0.96f),
            PhraseRule("beeta kal", SuroSemanticEventType.MEMORY_MOTIF, 0.94f),
            PhraseRule("बीता कल", SuroSemanticEventType.MEMORY_MOTIF, 0.94f),
            PhraseRule("chaand taare", SuroSemanticEventType.CELESTIAL_GLOW, 0.95f),
            PhraseRule("चाँद तारे", SuroSemanticEventType.CELESTIAL_GLOW, 0.95f),
            PhraseRule("falling rain", SuroSemanticEventType.WEATHER_RAIN, 0.94f),
            PhraseRule("shooting star", SuroSemanticEventType.CELESTIAL_GLOW, 0.96f),
        )

    private val tokenVocab: Map<SuroSemanticEventType, Set<String>> =
        mapOf(
            SuroSemanticEventType.NATURE_BLOOM to
                setOf(
                    "phool", "gulab", "patte", "kali", "bagiya", "bahaar", "khushboo", "mehak", "ped", "shaakh",
                    "flower", "flowers", "petal", "petals", "rose", "bloom", "blossom", "garden", "leaves", "meadow",
                    "फूल", "गुलाब", "पत्ते", "कली", "बगिया", "बहार", "खुशबू", "महक", "शाख",
                ),
            SuroSemanticEventType.WRITING_INK to
                setOf(
                    "khat", "likhu", "likha", "likhna", "shayar", "shayari", "nagma", "alfaaz", "kagaz", "syahi", "kalam",
                    "letter", "letters", "write", "writing", "poem", "poetry", "ink", "paper", "verse",
                    "ख़त", "खत", "लिखूँ", "लिखा", "लिखना", "शायर", "शायरी", "नग़्मा", "अल्फ़ाज़", "काग़ज़", "कागज", "स्याही", "कलम",
                ),
            SuroSemanticEventType.WEATHER_RAIN to
                setOf(
                    "baarish", "barish", "barsaat", "boond", "boondein", "bheeg", "bheega", "rimjhim", "badal", "toofan", "aandhi",
                    "rain", "raining", "raindrop", "raindrops", "drizzle", "monsoon", "storm", "thunder", "mist",
                    "बारिश", "बरसात", "बूँद", "बूंद", "भीग", "भीगा", "रिमझिम", "बादल", "तूफ़ान", "आँधी",
                ),
            SuroSemanticEventType.CELESTIAL_GLOW to
                setOf(
                    "chaand", "chand", "chandni", "taare", "sitare", "aasman", "falak", "ambhar", "raat", "sitaron", "nakshtra",
                    "moon", "moonlight", "star", "stars", "starlight", "sky", "night", "galaxy", "constellation", "aurora",
                    "चाँद", "चांद", "चाँदनी", "तारे", "सितारे", "आसमान", "फ़लक", "अंबर", "रात",
                ),
            SuroSemanticEventType.WARM_LIGHT to
                setOf(
                    "diya", "diye", "roshni", "chirag", "shama", "ujala", "ghar", "khidki", "mandir", "aangan", "dhoop", "savera",
                    "lamp", "candle", "lantern", "glow", "light", "home", "window", "temple", "dawn", "sunlight", "golden",
                    "दिया", "दीया", "रोशनी", "चिराग", "शमा", "उजाला", "घर", "खिड़की", "मंदिर", "आँगन", "धूप", "सवेरा",
                ),
            SuroSemanticEventType.EMOTION_PULSE to
                setOf(
                    "dil", "ishq", "mohabbat", "pyaar", "pyar", "dhadkan", "aag", "junoon", "chahat", "deewana", "sanam", "humsafar",
                    "heart", "heartbeat", "love", "passion", "flame", "fire", "soul", "forever",
                    "दिल", "इश्क़", "इश्क", "मोहब्बत", "प्यार", "धड़कन", "आग", "जुनून", "चाहत", "दीवाना", "सनम",
                ),
            SuroSemanticEventType.EMOTION_STILLNESS to
                setOf(
                    "dard", "aansu", "tanha", "tanhaai", "khamosh", "khamoshi", "judai", "alvida", "toota", "akela", "sannata",
                    "pain", "tears", "lonely", "silence", "silent", "goodbye", "broken", "empty", "quiet",
                    "दर्द", "आँसू", "आंसू", "तन्हा", "तन्हाई", "ख़ामोश", "खामोशी", "जुदाई", "अलविदा", "अकेला", "सन्नाटा",
                ),
            SuroSemanticEventType.SPIRITUAL_RAYS to
                setOf(
                    "dua", "khuda", "rab", "ibadat", "jannat", "noor", "sajda", "barkat", "ishwar", "bhagwan",
                    "prayer", "pray", "heaven", "divine", "sacred", "blessing", "grace", "angel",
                    "दुआ", "ख़ुदा", "खुदा", "रब", "इबादत", "जन्नत", "नूर", "सजदा", "ईश्वर",
                ),
            SuroSemanticEventType.MEMORY_MOTIF to
                setOf(
                    "yaad", "yaadein", "lamha", "lamhe", "beeta", "khwaab", "sapna", "sapne", "waqt", "kal", "kahani", "dastaan",
                    "memory", "memories", "dream", "dreams", "yesterday", "nostalgia", "moment", "story", "echo",
                    "याद", "यादें", "लम्हा", "लम्हे", "बीता", "ख़्वाब", "सपना", "सपने", "वक़्त", "कहानी",
                ),
        )

    fun precomputeTimeline(lyrics: List<LyricsEntry>): SuroChoreographyTimeline {
        if (lyrics.isEmpty()) return SuroChoreographyTimeline(emptyList())

        val lineFrequency = HashMap<String, Int>()
        for (entry in lyrics) {
            val norm = normalizeText(entry)
            if (norm.length >= 6) {
                lineFrequency[norm] = (lineFrequency[norm] ?: 0) + 1
            }
        }

        val scheduled = ArrayList<SuroScheduledEvent>(lyrics.size)
        val lastFiredByType = HashMap<SuroSemanticEventType, Long>()

        for (i in lyrics.indices) {
            val entry = lyrics[i]
            val norm = normalizeText(entry)
            if (norm.isBlank()) continue

            val startMs = entry.time
            val nextTime = lyrics.getOrNull(i + 1)?.time ?: (startMs + 4_500L)
            val endMs = (entry.endTime ?: nextTime).coerceAtLeast(startMs + 1_600L)
            val tokens = tokenize(norm)

            val candidateScores = LinkedHashMap<SuroSemanticEventType, Pair<Float, String>>()

            // Step 1: Phrase-first matching (highest contextual confidence)
            for (rule in phraseRules) {
                if (containsWholePhrase(norm, rule.phrase)) {
                    val prev = candidateScores[rule.event]
                    if (prev == null || rule.confidence > prev.first) {
                        candidateScores[rule.event] = rule.confidence to rule.phrase
                    }
                }
            }

            // Step 2: Strict token-boundary matching (never substring)
            for ((eventType, vocab) in tokenVocab) {
                var hits = 0
                var firstMatchedToken = ""
                for (tok in tokens) {
                    if (tok in vocab) {
                        hits++
                        if (firstMatchedToken.isEmpty()) firstMatchedToken = tok
                    }
                }
                if (hits > 0) {
                    val conf = (0.70f + (hits - 1).coerceAtMost(2) * 0.11f).coerceAtMost(0.92f)
                    val prev = candidateScores[eventType]
                    if (prev == null || conf > prev.first) {
                        candidateScores[eventType] = conf to firstMatchedToken
                    }
                }
            }

            if (candidateScores.isEmpty()) continue

            val ranked = candidateScores.entries.sortedByDescending { it.value.first }
            val top = ranked.first()
            if (top.value.first < MIN_CONFIDENCE) continue

            // Cooldown gate: prevent noisy duplicate triggers on back-to-back repeated words
            val lastTime = lastFiredByType[top.key]
            val isChorus = (lineFrequency[norm] ?: 0) >= 2
            if (lastTime != null && (startMs - lastTime) < SAME_EVENT_COOLDOWN_MS && !isChorus) {
                continue
            }

            val supporting =
                ranked.getOrNull(1)?.takeIf { it.value.first >= 0.68f }?.key
                    ?: SuroSemanticEventType.NONE

            scheduled.add(
                SuroScheduledEvent(
                    lyricIndex = i,
                    startMs = startMs,
                    endMs = endMs,
                    primary = top.key,
                    supporting = supporting,
                    confidence = top.value.first,
                    matchedPhrase = top.value.second,
                    isChorusBoost = isChorus,
                ),
            )
            lastFiredByType[top.key] = startMs
        }

        return SuroChoreographyTimeline(scheduled)
    }

    private fun normalizeText(entry: LyricsEntry): String {
        val raw =
            buildString {
                append(entry.text.trim())
                if (!entry.romanizedText.isNullOrBlank()) {
                    append(' ')
                    append(entry.romanizedText.orEmpty().trim())
                }
            }
        return raw.lowercase()
    }

    private fun tokenize(text: String): List<String> {
        val list = ArrayList<String>(12)
        val sb = StringBuilder()
        for (ch in text) {
            if (ch.isLetterOrDigit() || ch in '\u0900'..'\u097F') {
                sb.append(ch)
            } else if (sb.isNotEmpty()) {
                list.add(sb.toString())
                sb.clear()
            }
        }
        if (sb.isNotEmpty()) list.add(sb.toString())
        return list
    }

    private fun containsWholePhrase(text: String, phrase: String): Boolean {
        val idx = text.indexOf(phrase)
        if (idx < 0) return false
        val beforeOk = idx == 0 || !isWordChar(text[idx - 1])
        val afterIdx = idx + phrase.length
        val afterOk = afterIdx >= text.length || !isWordChar(text[afterIdx])
        return beforeOk && afterOk
    }

    private fun isWordChar(ch: Char): Boolean = ch.isLetterOrDigit() || ch in '\u0900'..'\u097F'
}
