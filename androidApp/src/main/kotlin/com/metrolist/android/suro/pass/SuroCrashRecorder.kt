package com.metrolist.android.suro.pass
import android.content.Context
import android.os.Build
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
object SuroCrashRecorder {
    private const val FILE_NAME = "suro_last_crash.txt"
    @Volatile private var installed = false
    fun install(context: Context) {
        if (installed) return; installed = true
        val appCtx = context.applicationContext
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val ts = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
                val header = "=== SURO CRASH ===\nTime: $ts\nDevice: ${Build.MANUFACTURER} ${Build.MODEL} (SDK ${Build.VERSION.SDK_INT})\nThread: ${thread.name}\n\n"
                File(appCtx.filesDir, FILE_NAME).writeText((header + throwable.stackTraceToString()).take(12000))
            }
            prev?.uncaughtException(thread, throwable)
        }
    }
    fun readLastCrash(context: Context): String? = runCatching { File(context.filesDir, FILE_NAME).takeIf { it.exists() }?.readText()?.takeIf { it.isNotBlank() } }.getOrNull()
    fun clear(context: Context) { runCatching { File(context.filesDir, FILE_NAME).delete() } }
}
