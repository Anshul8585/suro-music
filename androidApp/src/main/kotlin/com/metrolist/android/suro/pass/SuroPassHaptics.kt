package com.metrolist.android.suro.pass

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import com.metrolist.shared.suro.SuroPassGate
import com.metrolist.shared.ui.theme.SuroCustomizationState
import com.metrolist.shared.ui.theme.SuroHapticStyle

/**
 * Zero-permission Tactile Studio haptic helper for Suro Pass.
 * Uses Android's View.performHapticFeedback so no VIBRATE permission is required.
 */
object SuroPassHaptics {
    fun performControlTick(
        view: View,
        overrideStyle: SuroHapticStyle? = null,
    ) {
        val style = overrideStyle ?: activePassStyle()
        when (style) {
            SuroHapticStyle.OFF -> Unit
            SuroHapticStyle.VINYL_CLICK -> {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            }

            SuroHapticStyle.SOFT_PULSE -> {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            }
        }
    }

    fun performPrimaryPulse(
        view: View,
        overrideStyle: SuroHapticStyle? = null,
    ) {
        val style = overrideStyle ?: activePassStyle()
        when (style) {
            SuroHapticStyle.OFF -> Unit
            SuroHapticStyle.VINYL_CLICK -> {
                val constant =
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        HapticFeedbackConstants.CONTEXT_CLICK
                    } else {
                        HapticFeedbackConstants.VIRTUAL_KEY
                    }
                view.performHapticFeedback(constant)
            }

            SuroHapticStyle.SOFT_PULSE -> {
                val constant =
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        HapticFeedbackConstants.CONFIRM
                    } else {
                        HapticFeedbackConstants.VIRTUAL_KEY
                    }
                view.performHapticFeedback(constant)
            }
        }
    }

    private fun activePassStyle(): SuroHapticStyle =
        if (SuroPassGate.hasPassAccess.value) {
            SuroCustomizationState.activeHapticStyle
        } else {
            SuroHapticStyle.OFF
        }
}
