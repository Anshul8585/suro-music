package com.metrolist.shared.ui.suro

import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.Typeface
import android.os.PowerManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
internal actual fun rememberSuroHandwrittenFonts(): SuroHandwrittenFonts {
    val context = LocalContext.current
    return remember(context) {
        val devSoft = loadAssetFont(context, "fonts/kalam_regular.ttf") ?: FontFamily.Serif
        val devCalli = loadAssetFont(context, "fonts/amita_regular.ttf") ?: devSoft
        val latHand = loadAssetFont(context, "fonts/caveat_regular.ttf") ?: FontFamily.Cursive
        val latCalli = loadAssetFont(context, "fonts/allura_regular.ttf") ?: latHand
        SuroHandwrittenFonts(
            devanagariSoft = devSoft,
            devanagariCalligraphy = devCalli,
            latinHandwritten = latHand,
            latinCalligraphy = latCalli,
        )
    }
}

private fun loadAssetFont(context: Context, assetPath: String): FontFamily? {
    return try {
        FontFamily(Typeface.createFromAsset(context.assets, assetPath))
    } catch (_: Exception) {
        null
    }
}

@Composable
internal actual fun rememberSuroPowerSaveMode(): Boolean {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var isPowerSaveMode by remember(context) {
        mutableStateOf(
            (context.getSystemService(Context.POWER_SERVICE) as? PowerManager)?.isPowerSaveMode == true,
        )
    }

    DisposableEffect(context, lifecycleOwner) {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val lifecycleObserver =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    isPowerSaveMode = powerManager?.isPowerSaveMode == true
                }
            }
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)

        val powerReceiver =
            object : BroadcastReceiver() {
                override fun onReceive(ctx: Context?, intent: Intent?) {
                    isPowerSaveMode = powerManager?.isPowerSaveMode == true
                }
            }
        runCatching {
            ContextCompat.registerReceiver(
                context,
                powerReceiver,
                IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        }

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
            runCatching { context.unregisterReceiver(powerReceiver) }
        }
    }
    return isPowerSaveMode
}

@Composable
internal actual fun rememberSuroMemoryCardSharer(): suspend (ImageBitmap, String) -> Boolean {
    val context = LocalContext.current
    return remember(context) {
        { image, chooserTitle ->
            val uri =
                withContext(Dispatchers.IO) {
                    val directory = File(context.cacheDir, "images").apply { mkdirs() }
                    val file = File.createTempFile("suro_memory_", ".png", directory)
                    try {
                        file.outputStream().use {
                            check(image.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it))
                        }
                        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                    } catch (e: Exception) {
                        file.delete()
                        throw e
                    }
                }
            withContext(Dispatchers.Main) {
                val intent =
                    Intent(Intent.ACTION_SEND).apply {
                        type = "image/png"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        clipData = ClipData.newUri(context.contentResolver, chooserTitle, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                context.startActivity(
                    Intent.createChooser(intent, chooserTitle).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
            true
        }
    }
}
