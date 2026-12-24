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
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Path
import android.graphics.RectF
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
import com.metrolist.android.MainActivity
import com.metrolist.android.R
import com.metrolist.android.suro.pass.SuroCustomizationStore
import com.metrolist.android.utils.AppIcon
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.theme.SuroCustomizationState
import com.metrolist.shared.ui.theme.SuroPassIconId
import java.util.Calendar
import java.util.concurrent.TimeUnit

class SuroBuddyWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val ctx = applicationContext
        var deferredByActiveUse = false
        try {
            com.metrolist.android.config.SuroRemoteConfigFetcher.loadCached(ctx)
            com.metrolist.android.suro.pass.SuroPassManager.initialize(ctx)
            val hasPass = com.metrolist.android.suro.pass.SuroPassManager.passState.value.hasPassAccess
            com.metrolist.shared.suro.SuroPassGate.updateAccess(hasPass)
            runCatching { SuroCustomizationStore.hydrate(ctx, hasPass) }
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
        const val WATCHDOG_WORK_NAME = "suro_buddy_watchdog"
        const val NOTIFICATION_ID = 141801
        const val EXTRA_BUDDY_ID = "suro_buddy_id"
        const val EXTRA_BUDDY_FEATURE = "suro_buddy_feature"
        private const val SURO_BRASS_ACCENT_COLOR = 0xFFD49A5B.toInt()
        private const val LARGE_ICON_SIZE_PX = 192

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

            val selectedLogoBitmap = resolveSelectedAppLogoBitmap(context)

            val builder =
                NotificationCompat.Builder(context, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_launcher_monochrome)
                    .setColor(SURO_BRASS_ACCENT_COLOR)
                    .setContentTitle(item.title)
                    .setContentText(item.body)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(item.body))
                    .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .setAutoCancel(true)
                    .setContentIntent(contentPending)
                    .setDeleteIntent(deletePending)

            if (selectedLogoBitmap != null) {
                builder.setLargeIcon(selectedLogoBitmap)
            }

            runCatching {
                NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, builder.build())
            }
        }

        /**
         * Renders the user's currently active app icon (Suro Pass icon if selected, otherwise their
         * selected AppIcon preference) into a crisp rounded-square Bitmap for the notification largeIcon.
         */
        private fun resolveSelectedAppLogoBitmap(context: Context): Bitmap? =
            runCatching {
                val size = LARGE_ICON_SIZE_PX
                val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(out)
                val radius = size * 0.24f
                val clipPath =
                    Path().apply {
                        addRoundRect(RectF(0f, 0f, size.toFloat(), size.toFloat()), radius, radius, Path.Direction.CW)
                    }
                canvas.save()
                canvas.clipPath(clipPath)

                val passIcon = SuroCustomizationState.activeIcon
                val passDrawableRes =
                    when (passIcon) {
                        SuroPassIconId.AURUM_NOIR -> R.drawable.ic_pass_aurum_noir
                        SuroPassIconId.LIQUID_MERCURY -> R.drawable.ic_pass_liquid_mercury
                        SuroPassIconId.MONOLITH_CERAMIC -> R.drawable.ic_pass_monolith_ceramic
                        SuroPassIconId.RAAT_RESHAM -> R.drawable.ic_pass_raat_resham
                        SuroPassIconId.STUDIO_HARDWARE -> R.drawable.ic_pass_studio_hardware
                        SuroPassIconId.ZENITH_PRISM -> R.drawable.ic_pass_zenith_prism
                        SuroPassIconId.DEFAULT -> null
                    }

                var drew = false
                if (passDrawableRes != null) {
                    val d = ContextCompat.getDrawable(context, passDrawableRes)
                    if (d != null) {
                        d.setBounds(0, 0, size, size)
                        d.draw(canvas)
                        drew = true
                    }
                }

                if (!drew) {
                    val selectedAppIcon =
                        runCatching { AppIcon.fromPreference(Settings.shared.appIcon) }
                            .getOrDefault(AppIcon.ORIGINAL)
                    selectedAppIcon.previewBackgroundRes?.let { bgRes ->
                        ContextCompat.getDrawable(context, bgRes)?.apply {
                            setBounds(0, 0, size, size)
                            draw(canvas)
                        }
                    }
                    val fg = ContextCompat.getDrawable(context, selectedAppIcon.previewRes)
                    if (fg != null) {
                        fg.setBounds(0, 0, size, size)
                        fg.draw(canvas)
                        drew = true
                    }
                }

                if (!drew) {
                    val appDrawable = context.applicationInfo.loadIcon(context.packageManager)
                    appDrawable.setBounds(0, 0, size, size)
                    appDrawable.draw(canvas)
                }

                canvas.restore()
                out
            }.getOrNull()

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
            shortRetry: Boolean = false,
        ) {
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
            val watchdog =
                PeriodicWorkRequestBuilder<SuroBuddyWorker>(2L, TimeUnit.HOURS)
                    .build()
            workManager.enqueueUniquePeriodicWork(
                WATCHDOG_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                watchdog,
            )
        }
    }
}
