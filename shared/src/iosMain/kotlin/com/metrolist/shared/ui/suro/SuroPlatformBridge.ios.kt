package com.metrolist.shared.ui.suro

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.uikit.LocalUIViewController
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.metrolist.shared.ui.settings.IosNativeFiles
import platform.Foundation.NSProcessInfo
import platform.Foundation.isLowPowerModeEnabled

@Composable
internal actual fun rememberSuroHandwrittenFonts(): SuroHandwrittenFonts =
    remember {
        SuroHandwrittenFonts(
            devanagariSoft = FontFamily.Serif,
            devanagariCalligraphy = FontFamily.Serif,
            latinHandwritten = FontFamily.Cursive,
            latinCalligraphy = FontFamily.Cursive,
        )
    }

@Composable
internal actual fun rememberSuroPowerSaveMode(): Boolean {
    val lifecycleOwner = LocalLifecycleOwner.current
    var isLowPower by remember {
        mutableStateOf(NSProcessInfo.processInfo.isLowPowerModeEnabled())
    }
    DisposableEffect(lifecycleOwner) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    isLowPower = NSProcessInfo.processInfo.isLowPowerModeEnabled()
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    return isLowPower
}

@Composable
internal actual fun rememberSuroMemoryCardSharer(): suspend (ImageBitmap, String) -> Boolean {
    val presenter = LocalUIViewController.current
    return remember(presenter) {
        { image, _ ->
            IosNativeFiles.shareImage(
                presenter = presenter,
                image = image,
            )
        }
    }
}
