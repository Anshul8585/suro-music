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
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.launch
import com.metrolist.android.MainActivity
import com.metrolist.android.R
import com.metrolist.android.suro.pass.SuroCustomizationStore
import java.util.Calendar
import java.util.concurrent.TimeUnit

class SuroBuddyWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val ctx = applicationContext
        if (WATCHDOG_WORK_NAME in tags) {
            // Watchdog only revives a lost ping: it never sends and never resets the timer
            runCatching { checkAndDeliverBroadcast(ctx) }
            scheduleNext(ctx, fromWorker = false)
            return Result.success()
        }
        var deferredByActiveUse = false
        try {
            com.metrolist.android.config.SuroRemoteConfigFetcher.loadCached(ctx)
            com.metrolist.android.suro.pass.SuroPassManager.initialize(ctx)
            val hasPass = com.metrolist.android.suro.pass.SuroPassManager.passState.value.hasPassAccess
            com.metrolist.shared.suro.SuroPassGate.updateAccess(hasPass)
            runCatching { SuroCustomizationStore.hydrate(ctx, hasPass) }
            runCatching { checkAndDeliverBroadcast(ctx) }
            if (!SuroBuddyPrefs.isEnabled(ctx) || !com.metrolist.shared.config.SuroRemoteConfig.isBuddyAllowed) {
                return Result.success()
            }

            val now = Calendar.getInstance()
            val remoteBuddy = com.metrolist.shared.config.SuroRemoteConfig.current.buddy
            val effectiveDailyCap =
                (remoteBuddy.dailyCapOverride ?: SuroBuddyPrefs.getDailyCap(ctx)).coerceIn(0, 10)
            val hardBlocked =
                SuroBuddyEngine.isQuietHours(now) ||
                    SuroBuddyPrefs.isInSmartBackoff(ctx, now.timeInMillis) ||
                    SuroBuddyPrefs.getSentTodayCount(ctx, now) >= effectiveDailyCap
            val activeNow = SuroBuddyPrefs.isAppInForeground || isAudioCurrentlyPlaying(ctx)

            if (!hardBlocked && activeNow) {
                // Don't burn a 4-hour gap just because user was actively listening; retry in 25–45 min.
                deferredByActiveUse = true
            } else if (!hardBlocked && !activeNow && hasNotificationPermission(ctx)) {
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
                scheduleNext(
                    context = ctx,
                    fromWorker = true,
                    shortRetry = deferredByActiveUse,
                )
            }
        }
        return Result.success()
    }

    private fun isAudioCurrentlyPlaying(context: Context): Boolean {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        return audioManager?.isMusicActive == true
    }

    companion object {
        const val CHANNEL_ID = "suro_buddy_channel"
        const val WORK_NAME = "suro_buddy_next_ping"
        const val WATCHDOG_WORK_NAME = "suro_buddy_watchdog_v2"
        const val NOTIFICATION_ID = 141801
        const val BROADCAST_CHANNEL_ID = "suro_broadcast_channel"
        const val BROADCAST_NOTIFICATION_ID = 141802
        const val EXTRA_BUDDY_ID = "suro_buddy_id"
        const val EXTRA_BUDDY_FEATURE = "suro_buddy_feature"
        private const val SURO_BRASS_ACCENT_COLOR = 0xFFD49A5B.toInt()

        fun hasNotificationPermission(context: Context): Boolean =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED
            } else {
                true
            }

        /**
         * Immediately posts a live Suro Buddy notification (used by Owner Console for instant verification
         * of notification permission, channel, and currently selected app icon).
         */
        fun sendTestPingNow(context: Context): Boolean {
            val ctx = context.applicationContext
            if (!hasNotificationPermission(ctx)) return false
            val hasPass = com.metrolist.android.suro.pass.SuroPassManager.passState.value.hasPassAccess
            runCatching { SuroCustomizationStore.hydrate(ctx, hasPass) }
            val sample = SuroBuddyEngine.pickTestNotification(ctx)
            postBuddyNotification(ctx, sample)
            return true
        }

        fun postBuddyNotification(context: Context, item: SuroNotification) {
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

            val logo = SuroBuddyIcons.selectedLogo(context)

            val builder =
                NotificationCompat.Builder(context, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_suro_notif_small)
                    .setColor(SURO_BRASS_ACCENT_COLOR)
                    .setContentTitle(item.title)
                    .setContentText(item.body)
                    .setSubText(when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) { in 5..11 -> "Morning Vibe"; in 12..16 -> "Afternoon Chill"; in 17..21 -> "Evening Unwind"; else -> "Late Night" })
                    .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .setAutoCancel(true)
                    .setContentIntent(contentPending)
                    .setDeleteIntent(deletePending)
                    .addAction(0, "Open Suro", contentPending)
                    .addAction(0, "Later", deletePending)

            logo?.let { s -> runCatching { builder.setLargeIcon(SuroBuddyIcons.largeBitmap(s)) } }
            builder.setStyle(NotificationCompat.BigTextStyle().bigText(item.body).setBigContentTitle(item.title))
            logo?.let { selected -> SuroBuddyIcons.silhouette(selected)?.let { builder.setSmallIcon(it) } }

            runCatching {
                NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, builder.build())
            }
        }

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
        fun ensureBroadcastChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val m = context.getSystemService(NotificationManager::class.java) ?: return
                if (m.getNotificationChannel(BROADCAST_CHANNEL_ID) == null) {
                    m.createNotificationChannel(NotificationChannel(BROADCAST_CHANNEL_ID, "Suro Announcements", NotificationManager.IMPORTANCE_HIGH).apply { description = "Important announcements and updates from Suro" })
                }
            }
        }
        suspend fun checkAndDeliverBroadcast(context: Context) {
            val ctx = context.applicationContext
            if (!hasNotificationPermission(ctx)) return
            val msg = com.metrolist.android.suro.pass.SuroPassV2Repository.fetchLatestBroadcast() ?: return
            if (msg.id.isBlank() || msg.title.isBlank() || msg.body.isBlank()) return
            if (SuroBuddyPrefs.getLastBroadcastId(ctx) == msg.id) return
            if (msg.sentAtMs > 0L && System.currentTimeMillis() - msg.sentAtMs > 604800000L) return
            com.metrolist.android.suro.pass.SuroPassManager.initialize(ctx)
            val hasPass = com.metrolist.android.suro.pass.SuroPassManager.passState.value.hasPassAccess
            val t = msg.target.trim().lowercase()
            if ((t == "pass" && !hasPass) || (t == "free" && hasPass)) return
            SuroBuddyPrefs.setLastBroadcastId(ctx, msg.id)
            ensureBroadcastChannel(ctx)
            val open = PendingIntent.getActivity(ctx, msg.id.hashCode(), Intent(ctx, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP }, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val b = NotificationCompat.Builder(ctx, BROADCAST_CHANNEL_ID).setSmallIcon(R.drawable.ic_suro_notif_small).setColor(SURO_BRASS_ACCENT_COLOR).setContentTitle(msg.title).setContentText(msg.body).setSubText("Suro Announcement").setStyle(NotificationCompat.BigTextStyle().bigText(msg.body).setBigContentTitle(msg.title)).setPriority(NotificationCompat.PRIORITY_HIGH).setAutoCancel(true).setContentIntent(open)
            SuroBuddyIcons.selectedLogo(ctx)?.let { s -> runCatching { b.setLargeIcon(SuroBuddyIcons.largeBitmap(s)) }; SuroBuddyIcons.silhouette(s)?.let { b.setSmallIcon(it) } }
            runCatching { NotificationManagerCompat.from(ctx).notify(BROADCAST_NOTIFICATION_ID, b.build()) }
        }

        fun scheduleNext(
            context: Context,
            fromWorker: Boolean = false,
            shortRetry: Boolean = false,
        ) {
            if (!fromWorker) { kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch { runCatching { checkAndDeliverBroadcast(context.applicationContext) } } }
            if (!SuroBuddyPrefs.isEnabled(context)) return
            ensureChannel(context)
            val appCtx = context.applicationContext
            val workManager = WorkManager.getInstance(appCtx)

            val isFirstEverPing = SuroBuddyPrefs.getRecentSentIds(appCtx).isEmpty()
            val delayMinutes =
                when {
                    shortRetry -> SuroBuddyEngine.computeShortRetryMinutes()
                    isFirstEverPing && !fromWorker -> kotlin.random.Random.nextLong(20L, 36L)
                    else -> SuroBuddyEngine.computeNextDelayMinutes()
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
            workManager.enqueueUniqueWork(
                WORK_NAME,
                policy,
                request,
            )

            // Dual-guard 2-hour periodic watchdog so OEM battery savers cannot permanently drop Buddy.
            // The old watchdog reset the pending ping every 2 hours, so remove it
            workManager.cancelUniqueWork("suro_buddy_watchdog")
            val watchdog =
                PeriodicWorkRequestBuilder<SuroBuddyWorker>(2L, TimeUnit.HOURS)
                    .addTag(WATCHDOG_WORK_NAME)
                    .build()
            workManager.enqueueUniquePeriodicWork(
                WATCHDOG_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                watchdog,
            )
        }
    }
}
