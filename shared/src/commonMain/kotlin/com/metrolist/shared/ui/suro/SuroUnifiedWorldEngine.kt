package com.metrolist.shared.ui.suro

import com.metrolist.shared.model.LyricsEntry
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Song-arc emotional phases resolved from section metadata, repeated chorus lines,
 * or smooth adaptive duration fallback.
 */
enum class SuroSongSection(val label: String) {
    INTRO("Intro"),
    VERSE("Verse"),
    PRE_CHORUS("Pre-Chorus"),
    CHORUS("Chorus"),
    BRIDGE("Bridge"),
    OUTRO("Outro"),
}

data class SuroSectionSpan(
    val section: SuroSongSection,
    val startMs: Long,
    val endMs: Long,
    val confidence: Float,
)

/**
 * Immutable shared environmental state driving all 6 independent worlds.
 * `energy` (sustained section momentum) is kept strictly separate from
 * `eventPulse` (temporary discrete lyric/emotional peak).
 */
data class SuroWorldField(
    val windX: Float = 0.22f,
    val windY: Float = 0.0f,
    val gravity: Float = 1.0f,
    val stillness: Float = 0.20f,
    val energy: Float = 0.45f,
    val lightIntensity: Float = 0.65f,
    val atmosphere: Float = 0.40f,
    val eventPulse: Float = 0.0f,
) {
    fun isCloseTo(other: SuroWorldField, eps: Float = 0.015f): Boolean =
        abs(windX - other.windX) < eps &&
            abs(windY - other.windY) < eps &&
            abs(gravity - other.gravity) < eps &&
            abs(stillness - other.stillness) < eps &&
            abs(energy - other.energy) < eps &&
            abs(lightIntensity - other.lightIntensity) < eps &&
            abs(atmosphere - other.atmosphere) < eps &&
            abs(eventPulse - other.eventPulse) < eps
}

/**
 * Lightweight deterministic visual memory record (no pixel storage).
 * Reconstructed purely from `correctedPosMs` so seek, pause, resume, and replay
 * always produce consistent visual memory. Strictly separate from touch effects.
 */
data class VisualMemoryEvent(
    val id: String,
    val timestampMs: Long,
    val anchorX: Float,
    val anchorY: Float,
    val intensity: Float,
    val durationMs: Long,
    val eventType: SuroSemanticEventType,
)

data class SuroDirectedState(
    val section: SuroSongSection,
    val sectionConfidence: Float,
    val field: SuroWorldField,
)

/**
 * Song Timeline Resolver (Condition #1):
 * 1. High-confidence: explicit `LyricsEntry.songPart` metadata when available.
 * 2. Medium-confidence: repeated chorus line clustering from synced lyrics.
 * 3. Fallback: smooth adaptive duration arc with zero abrupt jumps.
 */
object SuroSongTimelineResolver {
    fun resolve(
        lyrics: List<LyricsEntry>,
        durationMs: Long,
    ): List<SuroSectionSpan> {
        val safeDur = durationMs.coerceAtLeast(30_000L)

        // Tier 1: Explicit songPart metadata from LyricsEntry
        val partEntries = lyrics.filter { !it.songPart.isNullOrBlank() }
        if (partEntries.size >= 4) {
            val spans = ArrayList<SuroSectionSpan>()
            var currentSection = mapSongPart(partEntries.first().songPart.orEmpty())
            var spanStart = 0L
            for (entry in partEntries) {
                val mapped = mapSongPart(entry.songPart.orEmpty())
                if (mapped != currentSection && entry.time > spanStart + 3_000L) {
                    spans.add(SuroSectionSpan(currentSection, spanStart, entry.time, 0.94f))
                    currentSection = mapped
                    spanStart = entry.time
                }
            }
            spans.add(SuroSectionSpan(currentSection, spanStart, safeDur, 0.94f))
            if (spans.size >= 2) return spans
        }

        // Tier 2: Repeated chorus line detection (medium confidence)
        if (lyrics.size >= 8) {
            val freq = HashMap<String, Int>()
            for (entry in lyrics) {
                val norm = entry.text.trim().lowercase()
                if (norm.length >= 8) {
                    freq[norm] = (freq[norm] ?: 0) + 1
                }
            }
            val repeatedLines = freq.filterValues { it >= 2 }.keys
            if (repeatedLines.isNotEmpty()) {
                val spans = ArrayList<SuroSectionSpan>()
                val introEnd = (lyrics.first().time).coerceIn((safeDur * 0.06f).toLong(), (safeDur * 0.18f).toLong())
                spans.add(SuroSectionSpan(SuroSongSection.INTRO, 0L, introEnd, 0.72f))

                var cursor = introEnd
                var inChorus = false
                for (entry in lyrics) {
                    if (entry.time <= introEnd) continue
                    val norm = entry.text.trim().lowercase()
                    val isChorusLine = norm in repeatedLines
                    if (isChorusLine && !inChorus && entry.time > cursor + 4_000L) {
                        val preStart = (entry.time - 6_000L).coerceAtLeast(cursor)
                        if (preStart > cursor + 3_000L) {
                            spans.add(SuroSectionSpan(SuroSongSection.VERSE, cursor, preStart, 0.68f))
                            spans.add(SuroSectionSpan(SuroSongSection.PRE_CHORUS, preStart, entry.time, 0.65f))
                        } else {
                            spans.add(SuroSectionSpan(SuroSongSection.VERSE, cursor, entry.time, 0.68f))
                        }
                        cursor = entry.time
                        inChorus = true
                    } else if (!isChorusLine && inChorus && entry.time > cursor + 8_000L) {
                        spans.add(SuroSectionSpan(SuroSongSection.CHORUS, cursor, entry.time, 0.74f))
                        cursor = entry.time
                        inChorus = false
                    }
                }
                val outroStart = (safeDur * 0.86f).toLong().coerceAtLeast(cursor)
                if (outroStart > cursor + 2_000L) {
                    val tailSec = if (inChorus) SuroSongSection.CHORUS else SuroSongSection.BRIDGE
                    spans.add(SuroSectionSpan(tailSec, cursor, outroStart, 0.65f))
                }
                spans.add(SuroSectionSpan(SuroSongSection.OUTRO, outroStart, safeDur, 0.72f))
                return spans
            }
        }

        // Tier 3: Adaptive smooth duration fallback arc (low-confidence gentle transitions)
        return listOf(
            SuroSectionSpan(SuroSongSection.INTRO, 0L, (safeDur * 0.12f).toLong(), 0.45f),
            SuroSectionSpan(SuroSongSection.VERSE, (safeDur * 0.12f).toLong(), (safeDur * 0.34f).toLong(), 0.45f),
            SuroSectionSpan(SuroSongSection.PRE_CHORUS, (safeDur * 0.34f).toLong(), (safeDur * 0.44f).toLong(), 0.45f),
            SuroSectionSpan(SuroSongSection.CHORUS, (safeDur * 0.44f).toLong(), (safeDur * 0.68f).toLong(), 0.45f),
            SuroSectionSpan(SuroSongSection.BRIDGE, (safeDur * 0.68f).toLong(), (safeDur * 0.85f).toLong(), 0.45f),
            SuroSectionSpan(SuroSongSection.OUTRO, (safeDur * 0.85f).toLong(), safeDur, 0.45f),
        )
    }

    private fun mapSongPart(raw: String): SuroSongSection {
        val norm = raw.trim().lowercase()
        return when {
            "intro" in norm -> SuroSongSection.INTRO
            "pre" in norm && "chorus" in norm -> SuroSongSection.PRE_CHORUS
            "chorus" in norm || "hook" in norm || "refrain" in norm -> SuroSongSection.CHORUS
            "bridge" in norm || "interlude" in norm -> SuroSongSection.BRIDGE
            "outro" in norm || "ending" in norm -> SuroSongSection.OUTRO
            else -> SuroSongSection.VERSE
        }
    }
}

/**
 * Decoupled Emotional Event Director (Zero Compose/Skia drawing code).
 * Evaluates deterministic `SuroWorldField` from `correctedPosMs` and reuses
 * the previous immutable snapshot when deltas are negligible (Condition #4).
 */
class EmotionalEventDirector {
    private var cachedField: SuroWorldField = SuroWorldField()
    private var cachedSection: SuroSongSection = SuroSongSection.INTRO
    private var cachedConfidence: Float = 0.45f

    fun evaluate(
        correctedPosMs: Long,
        durationMs: Long,
        spans: List<SuroSectionSpan>,
        choreography: SuroActiveChoreography,
        emotion: SuroEmotionStyle,
    ): SuroDirectedState {
        val safeDur = durationMs.coerceAtLeast(1L)
        val songProgress = (correctedPosMs.toFloat() / safeDur.toFloat()).coerceIn(0f, 1f)
        val timeSec = correctedPosMs / 1000f

        val activeSpan =
            spans.firstOrNull { correctedPosMs in it.startMs..it.endMs }
                ?: spans.lastOrNull()
                ?: SuroSectionSpan(SuroSongSection.VERSE, 0L, safeDur, 0.45f)

        // Smooth section envelope so transitions are never abrupt
        val spanLen = (activeSpan.endMs - activeSpan.startMs).coerceAtLeast(2_000L).toFloat()
        val spanFrac = ((correctedPosMs - activeSpan.startMs).toFloat() / spanLen).coerceIn(0f, 1f)
        val ramp = sin(spanFrac * PI).toFloat().coerceIn(0f, 1f)

        val baseEnergy =
            when (activeSpan.section) {
                SuroSongSection.INTRO -> 0.22f + spanFrac * 0.14f
                SuroSongSection.VERSE -> 0.42f + ramp * 0.10f
                SuroSongSection.PRE_CHORUS -> 0.54f + spanFrac * 0.20f
                SuroSongSection.CHORUS -> 0.78f + ramp * 0.16f
                SuroSongSection.BRIDGE -> 0.36f + ramp * 0.12f
                SuroSongSection.OUTRO -> (0.40f * (1f - spanFrac)).coerceAtLeast(0.10f)
            }

        val emotionEnergyBias =
            when (emotion) {
                SuroEmotionStyle.ENERGETIC -> 0.14f
                SuroEmotionStyle.HOPEFUL -> 0.06f
                SuroEmotionStyle.SAD, SuroEmotionStyle.PEACEFUL -> -0.10f
                else -> 0f
            }

        val stillnessFromEvent =
            if (choreography.primary == SuroSemanticEventType.EMOTION_STILLNESS) {
                choreography.primaryIntensity * 0.55f
            } else {
                0f
            }

        val energy = (baseEnergy + emotionEnergyBias - stillnessFromEvent * 0.4f).coerceIn(0.08f, 1f)
        val stillness =
            (
                when (activeSpan.section) {
                    SuroSongSection.INTRO -> 0.58f
                    SuroSongSection.OUTRO -> 0.55f + spanFrac * 0.35f
                    SuroSongSection.BRIDGE -> 0.42f
                    SuroSongSection.CHORUS -> 0.12f
                    else -> 0.24f
                } + stillnessFromEvent
            ).coerceIn(0f, 1f)

        val windBase = 0.18f + energy * 0.55f
        val windX = (windBase * (0.75f + sin(timeSec * 0.28f) * 0.35f) * (1f - stillness * 0.5f)).coerceIn(-1f, 1f)
        val windY = (sin(timeSec * 0.19f) * 0.12f).coerceIn(-0.4f, 0.4f)
        val gravity = if (choreography.primary == SuroSemanticEventType.SPIRITUAL_RAYS) 0.72f else 1.0f

        val lightLift =
            when (choreography.primary) {
                SuroSemanticEventType.WARM_LIGHT, SuroSemanticEventType.SPIRITUAL_RAYS -> choreography.primaryIntensity * 0.28f
                SuroSemanticEventType.EMOTION_STILLNESS -> -choreography.primaryIntensity * 0.18f
                else -> 0f
            }
        val lightIntensity = (0.45f + energy * 0.36f + lightLift).coerceIn(0.20f, 1f)
        val atmosphere = (0.30f + songProgress * 0.45f + choreography.memory.lingeringRain * 0.20f).coerceIn(0.15f, 1f)
        val eventPulse =
            if (choreography.primary != SuroSemanticEventType.NONE &&
                choreography.primary != SuroSemanticEventType.EMOTION_STILLNESS
            ) {
                choreography.primaryIntensity
            } else {
                0f
            }

        val candidate =
            SuroWorldField(
                windX = windX,
                windY = windY,
                gravity = gravity,
                stillness = stillness,
                energy = energy,
                lightIntensity = lightIntensity,
                atmosphere = atmosphere,
                eventPulse = eventPulse,
            )

        // Reuse existing immutable snapshot when values haven't meaningfully changed (Condition #4)
        if (!cachedField.isCloseTo(candidate)) {
            cachedField = candidate
        }
        cachedSection = activeSpan.section
        cachedConfidence = activeSpan.confidence

        return SuroDirectedState(
            section = cachedSection,
            sectionConfidence = cachedConfidence,
            field = cachedField,
        )
    }
}

enum class SuroQualityTier(
    val label: String,
    val particleScale: Float,
    val enableExtraLighting: Boolean,
) {
    HIGH("High", 1.0f, true),
    BALANCED("Balanced", 0.68f, true),
    CONSERVATIVE("Conservative", 0.42f, false),
}

/**
 * Adaptive Performance Governor:
 * Monitors rolling frame-time and adapts particle/lighting budgets under load
 * or Power Save mode while strictly preserving scene identity.
 */
class AdaptivePerformanceGovernor {
    private var emaFrameMs: Float = 16.6f
    private var slowStreak: Int = 0
    private var fastStreak: Int = 0
    private var currentTier: SuroQualityTier = SuroQualityTier.HIGH

    fun observeFrame(
        frameDeltaMs: Float,
        isPowerSaveMode: Boolean,
    ): SuroQualityTier {
        if (isPowerSaveMode) {
            currentTier = SuroQualityTier.CONSERVATIVE
            return currentTier
        }
        val clamped = frameDeltaMs.coerceIn(4f, 120f)
        emaFrameMs = emaFrameMs * 0.88f + clamped * 0.12f

        if (emaFrameMs > 24f) {
            slowStreak++
            fastStreak = 0
            if (slowStreak >= 18) {
                currentTier =
                    when (currentTier) {
                        SuroQualityTier.HIGH -> SuroQualityTier.BALANCED
                        SuroQualityTier.BALANCED -> SuroQualityTier.CONSERVATIVE
                        SuroQualityTier.CONSERVATIVE -> SuroQualityTier.CONSERVATIVE
                    }
                slowStreak = 0
            }
        } else if (emaFrameMs < 18.5f) {
            fastStreak++
            slowStreak = 0
            if (fastStreak >= 90) {
                currentTier =
                    when (currentTier) {
                        SuroQualityTier.CONSERVATIVE -> SuroQualityTier.BALANCED
                        SuroQualityTier.BALANCED -> SuroQualityTier.HIGH
                        SuroQualityTier.HIGH -> SuroQualityTier.HIGH
                    }
                fastStreak = 0
            }
        }
        return currentTier
    }

    fun reset() {
        emaFrameMs = 16.6f
        slowStreak = 0
        fastStreak = 0
        currentTier = SuroQualityTier.HIGH
    }
}
