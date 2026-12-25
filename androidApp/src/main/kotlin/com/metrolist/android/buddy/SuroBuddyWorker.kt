/*
 * Suro Music — Suro Buddy v4 Background Scheduler & Notification Worker
 */

package com.metrolist.android.buddy

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.metrolist.android.MainActivity
import com.metrolist.android.R
import java.util.Calendar
import java.util.concurrent.TimeUnit

class SuroBuddyWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val ctx = applicationContext
        try {
            com.metrolist.android.config.SuroRemoteConfigFetcher.loadCached(ctx)
            com.metrolist.android.suro.pass.SuroPassManager.initialize(ctx)
            com.metrolist.shared.suro.SuroPassGate.updateAccess(
                com.metrolist.android.suro.pass.SuroPassManager.passState.value.hasPassAccess,
            )
            if (!SuroBuddyPrefs.isEnabled(ctx) || !com.metrolist.shared.config.SuroRemoteConfig.isBuddyAllowed) {
                return Result.success()
            }

            val now = Calendar.getInstance()
            val remoteBuddy = com.metrolist.shared.config.SuroRemoteConfig.current.buddy
            val effectiveDailyCap =
                (remoteBuddy.dailyCapOverride ?: SuroBuddyPrefs.getDailyCap(ctx)).coerceIn(0, 10)
            val shouldSkip =
                SuroBuddyEngine.isQuietHours(now) ||
                    SuroBuddyPrefs.isInSmartBackoff(ctx, now.timeInMillis) ||
                    SuroBuddyPrefs.isAppInForeground ||
                    isAudioCurrentlyPlaying(ctx) ||
                    SuroBuddyPrefs.getSentTodayCount(ctx, now) >= effectiveDailyCap

            if (!shouldSkip && hasNotificationPermission(ctx)) {
                val liveCandidate =
                    remoteBuddy.liveMessages
                        .filter { it.id.isNotBlank() && it.title.isNotBlank() && it.body.isNotBlank() }
                        .takeIf { it.isNotEmpty() && kotlin.random.Random.nextFloat() < 0.35f }
                        ?.random()
                        ?.let { msg ->
                            SuroNotification(
                                id = "live_${msg.id}",
                                title = msg.title,
                                body = msg.body,
                                bucket = NotificationBucket.entries.first(),
                            )
                        }
                val notification = liveCandidate ?: SuroBuddyEngine.pickNotification(ctx, now)
                if (notification != null) {
                    postBuddyNotification(ctx, notification)
                    SuroBuddyPrefs.recordSent(ctx, notification.id, now)
                }
            }
        } finally {
            if (SuroBuddyPrefs.isEnabled(ctx) && com.metrolist.shared.config.SuroRemoteConfig.isBuddyAllowed) {
                scheduleNext(ctx, fromWorker = true)
            }
        }
        return Result.success()
    }

    private fun isAudioCurrentlyPlaying(context: Context): Boolean {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        return audioManager?.isMusicActive == true
    }

    private fun hasNotificationPermission(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

    private fun postBuddyNotification(context: Context, item: SuroNotification) {
        ensureChannel(context)

        val openIntent =
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_BUDDY_ID, item.id)
                putExtra(EXTRA_BUDDY_FEATURE, item.featureFlag)
            }
        val contentPending =
            PendingIntent.getActivity(
                context,
                item.id.hashCode(),
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

        val dismissIntent =
            Intent(context, SuroBuddyReceiver::class.java).apply {
                action = SuroBuddyReceiver.ACTION_DISMISSED
                putExtra(EXTRA_BUDDY_ID, item.id)
            }
        val deletePending =
            PendingIntent.getBroadcast(
                context,
                (item.id.hashCode() xor 0x5A5A),
                dismissIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

        val notification =
            NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_launcher_monochrome)
                .setContentTitle(item.title)
                .setContentText(item.body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(item.body))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .setContentIntent(contentPending)
                .setDeleteIntent(deletePending)
                .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        }
    }

    companion object {
        const val CHANNEL_ID = "suro_buddy_channel"
        const val WORK_NAME = "suro_buddy_next_ping"
        const val NOTIFICATION_ID = 141801
        const val EXTRA_BUDDY_ID = "suro_buddy_id"
        const val EXTRA_BUDDY_FEATURE = "suro_buddy_feature"

        fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val manager = context.getSystemService(NotificationManager::class.java) ?: return
                if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                    val channel =
                        NotificationChannel(
                            CHANNEL_ID,
                            "Suro Buddy",
                            NotificationManager.IMPORTANCE_DEFAULT,
                        ).apply {
                            description = "Friendly music check-ins, daily vibes & gentle reminders from Suro"
                        }
                    manager.createNotificationChannel(channel)
                }
            }
        }

        fun scheduleNext(
            context: Context,
            fromWorker: Boolean = false,
        ) {
            if (!SuroBuddyPrefs.isEnabled(context)) return
            ensureChannel(context)
            val isFirstEverPing = SuroBuddyPrefs.getRecentSentIds(context).isEmpty()
            val delayMinutes =
                if (isFirstEverPing && !fromWorker) {
                    kotlin.random.Random.nextLong(20L, 36L)
                } else {
                    SuroBuddyEngine.computeNextDelayMinutes()
                }
            val request =
                OneTimeWorkRequestBuilder<SuroBuddyWorker>()
                    .setInitialDelay(delayMinutes, TimeUnit.MINUTES)
                    .build()
            // CRITICAL: When rescheduling from inside a running worker, KEEP would drop the new work!
            val policy =
                if (fromWorker) {
                    ExistingWorkPolicy.APPEND_OR_REPLACE
                } else {
                    ExistingWorkPolicy.KEEP
                }
            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                WORK_NAME,
                policy,
                request,
            )
        }
    }
}
