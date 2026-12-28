/*
 * Suro Music — Suro Buddy v4 Dismiss / Smart Backoff & Boot Reschedule Receiver
 */

package com.metrolist.android.buddy

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class SuroBuddyReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        when (intent?.action) {
            ACTION_DISMISSED -> { SuroBuddyPrefs.recordDismissed(context); runCatching { androidx.core.app.NotificationManagerCompat.from(context).cancel(SuroBuddyWorker.NOTIFICATION_ID) } }
            ACTION_OPENED -> SuroBuddyPrefs.recordAppOpened(context)
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            -> {
                if (SuroBuddyPrefs.isEnabled(context)) {
                    SuroBuddyWorker.scheduleNext(context, fromWorker = false)
                }
            }
        }
    }

    companion object {
        const val ACTION_DISMISSED = "app.suro.music.action.SURO_BUDDY_DISMISSED"
        const val ACTION_OPENED = "app.suro.music.action.SURO_BUDDY_OPENED"
    }
}
