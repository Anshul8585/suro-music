package com.metrolist.android.suro.pass

import android.content.Context
import java.util.Calendar

data class PromptCadenceInput(
    val tier: SuroPassTier,
    val isAdmin: Boolean,
    val dayOfWeek: Int,
    val hourOfDay: Int,
    val nowMs: Long,
    val lastShownAtMs: Long,
    val isPlaybackActive: Boolean,
    val isIntroVisible: Boolean,
    val isOnboardingVisible: Boolean,
    val cooldownMs: Long = SuroPassPromptCadence.DEFAULT_COOLDOWN_MILLIS,
)

enum class PromptSuppressionReason {
    ELIGIBLE,
    NOT_FREE_TIER,
    WEEKEND,
    OUTSIDE_MORNING_WINDOW,
    PLAYBACK_ACTIVE,
    INTRO_OR_ONBOARDING_VISIBLE,
    COOLDOWN_ACTIVE,
}

/**
 * Evaluates whether the gentle Free vs Suro Pass prompt may appear.
 * Strictly limited to Free users on working-day mornings (Mon–Fri, 07:00–10:59 local time),
 * never during active playback, intro choreography, or onboarding.
 */
object SuroPassPromptCadence {
    const val WINDOW_START_HOUR = 7
    const val WINDOW_END_HOUR_EXCLUSIVE = 11
    const val DEFAULT_COOLDOWN_MILLIS = 72L * 60 * 60 * 1000L

    fun evaluate(input: PromptCadenceInput): PromptSuppressionReason {
        if (input.isAdmin || input.tier != SuroPassTier.FREE) {
            return PromptSuppressionReason.NOT_FREE_TIER
        }
        if (input.isIntroVisible || input.isOnboardingVisible) {
            return PromptSuppressionReason.INTRO_OR_ONBOARDING_VISIBLE
        }
        if (input.isPlaybackActive) {
            return PromptSuppressionReason.PLAYBACK_ACTIVE
        }
        if (!isWorkingDay(input.dayOfWeek)) {
            return PromptSuppressionReason.WEEKEND
        }
        if (input.hourOfDay !in WINDOW_START_HOUR until WINDOW_END_HOUR_EXCLUSIVE) {
            return PromptSuppressionReason.OUTSIDE_MORNING_WINDOW
        }
        if (input.lastShownAtMs > 0L && input.nowMs - input.lastShownAtMs < input.cooldownMs) {
            return PromptSuppressionReason.COOLDOWN_ACTIVE
        }
        return PromptSuppressionReason.ELIGIBLE
    }

    fun shouldShowNow(
        context: Context,
        snapshot: SuroPassSnapshot,
        isPlaybackActive: Boolean,
        isIntroVisible: Boolean,
        isOnboardingVisible: Boolean,
        calendar: Calendar = Calendar.getInstance(),
    ): Boolean {
        val lastShownAtMs = readLastShownAtMs(context)
        val reason =
            evaluate(
                PromptCadenceInput(
                    tier = snapshot.tier,
                    isAdmin = snapshot.isAdmin,
                    dayOfWeek = calendar.get(Calendar.DAY_OF_WEEK),
                    hourOfDay = calendar.get(Calendar.HOUR_OF_DAY),
                    nowMs = calendar.timeInMillis,
                    lastShownAtMs = lastShownAtMs,
                    isPlaybackActive = isPlaybackActive,
                    isIntroVisible = isIntroVisible,
                    isOnboardingVisible = isOnboardingVisible,
                ),
            )
        return reason == PromptSuppressionReason.ELIGIBLE
    }

    fun recordPromptShown(
        context: Context,
        nowMs: Long = System.currentTimeMillis(),
    ) {
        context.applicationContext
            .getSharedPreferences(SURO_PASS_PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_LAST_PROMPT_SHOWN_MS, nowMs)
            .apply()
    }

    fun readLastShownAtMs(context: Context): Long =
        context.applicationContext
            .getSharedPreferences(SURO_PASS_PREFS_NAME, Context.MODE_PRIVATE)
            .getLong(KEY_LAST_PROMPT_SHOWN_MS, 0L)

    private fun isWorkingDay(dayOfWeek: Int): Boolean =
        dayOfWeek in Calendar.MONDAY..Calendar.FRIDAY

    private const val KEY_LAST_PROMPT_SHOWN_MS = "pass_prompt_last_shown_ms"
}
