package com.metrolist.android

import android.app.Application
import android.os.Build
import android.os.StrictMode
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal object SuroBetaDiagnostics {
    private const val CRASH_FILE = "suro_beta_last_crash.txt"

    fun install(app: Application) {
        // 1. StrictMode (Log-Only): catches main-thread disk/network jank without killing beta
        StrictMode.setThreadPolicy(
            StrictMode.ThreadPolicy.Builder()
                .detectDiskReads()
                .detectDiskWrites()
                .detectNetwork()
                .penaltyLog()
                .build()
        )

        // 2. Local Crash Blackbox: saves full stacktrace before handing off to default handler
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val sw = StringWriter()
                throwable.printStackTrace(PrintWriter(sw))
                val ts = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
                val report = buildString {
                    appendLine("=== SURO BETA CRASH BLACKBOX ===")
                    appendLine("Time: $ts")
                    appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (SDK${Build.VERSION.SDK_INT})")
                    appendLine("Thread: ${thread.name}")
                    appendLine("--------------------------------")
                    append(sw.toString())
                }
                File(app.filesDir, CRASH_FILE).writeText(report)
            }
            previousHandler?.uncaughtException(thread, throwable)
        }
    }
}
