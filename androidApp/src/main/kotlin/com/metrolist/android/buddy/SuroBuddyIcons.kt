/**
 * Notification icons built from the logo the user has actually selected.
 */

package com.metrolist.android.buddy

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.IconCompat
import com.metrolist.android.R
import com.metrolist.android.utils.AppIcon
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.theme.SuroCustomizationState
import com.metrolist.shared.ui.theme.SuroPassIconId

object SuroBuddyIcons {
    private const val TAG = "SuroBuddyIcons"
    private const val LARGE_PX = 192
    private const val SMALL_PX = 96

    /** [glyph] is the logo without its backdrop. */
    class Logo(
        val glyph: Drawable,
        val backdrop: Drawable? = null,
        val full: Drawable? = null,
    )

    fun selectedLogo(context: Context): Logo? =
        attempt { passLogo(context) }
            ?: attempt { preferenceLogo(context) }
            ?: attempt { launcherLogo(context) }

    private fun attempt(load: () -> Logo?): Logo? =
        runCatching(load)
            .onFailure { Log.w(TAG, "Could not load selected logo", it) }
            .getOrNull()

    private fun passLogo(context: Context): Logo? {
        val res =
            when (SuroCustomizationState.activeIcon) {
                SuroPassIconId.AURUM_NOIR -> R.drawable.ic_pass_aurum_noir
                SuroPassIconId.LIQUID_MERCURY -> R.drawable.ic_pass_liquid_mercury
                SuroPassIconId.MONOLITH_CERAMIC -> R.drawable.ic_pass_monolith_ceramic
                SuroPassIconId.RAAT_RESHAM -> R.drawable.ic_pass_raat_resham
                SuroPassIconId.STUDIO_HARDWARE -> R.drawable.ic_pass_studio_hardware
                SuroPassIconId.ZENITH_PRISM -> R.drawable.ic_pass_zenith_prism
                SuroPassIconId.DEFAULT -> return null
            }
        return ContextCompat.getDrawable(context, res)?.let(::fromDrawable)
    }

    private fun preferenceLogo(context: Context): Logo? {
        val icon = AppIcon.fromPreference(Settings.shared.appIcon)
        if (icon == AppIcon.ORIGINAL) return null
        val glyph = ContextCompat.getDrawable(context, icon.previewRes) ?: return null
        val backdrop = icon.previewBackgroundRes?.let { ContextCompat.getDrawable(context, it) }
        return if (backdrop == null) fromDrawable(glyph) else Logo(glyph, backdrop)
    }

    /** Whatever icon is on the home screen right now. Works even when settings are not loaded. */
    private fun launcherLogo(context: Context): Logo? {
        val pm = context.packageManager
        val component = pm.getLaunchIntentForPackage(context.packageName)?.component ?: return null
        return fromDrawable(pm.getActivityIcon(component))
    }

    // Not the monochrome layer: aliases often share one monochrome layer
    private fun fromDrawable(drawable: Drawable): Logo =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && drawable is AdaptiveIconDrawable) {
            Logo(glyph = drawable.foreground ?: drawable, full = drawable)
        } else {
            Logo(glyph = drawable)
        }

    fun largeBitmap(logo: Logo): Bitmap {
        val out = Bitmap.createBitmap(LARGE_PX, LARGE_PX, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val edge = LARGE_PX.toFloat()
        val radius = edge * 0.24f
        canvas.clipPath(Path().apply { addRoundRect(RectF(0f, 0f, edge, edge), radius, radius, Path.Direction.CW) })
        val layers = logo.full?.let { listOf(it) } ?: listOfNotNull(logo.backdrop, logo.glyph)
        layers.forEach {
            it.setBounds(0, 0, LARGE_PX, LARGE_PX)
            it.draw(canvas)
        }
        return out
    }

    /**
     * Trimmed shape of the logo for the status bar, or null when the art is a filled square or disc
     * (it would show as a blank blob, so the caller keeps the static monochrome icon).
     */
    fun silhouette(logo: Logo): IconCompat? =
        runCatching {
            val size = LARGE_PX
            val source = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            logo.glyph.setBounds(0, 0, size, size)
            logo.glyph.draw(Canvas(source))
            val pixels = IntArray(size * size)
            source.getPixels(pixels, 0, size, 0, 0, size, size)

            var left = size
            var top = size
            var right = -1
            var bottom = -1
            var solid = 0
            for (i in pixels.indices) {
                if (Color.alpha(pixels[i]) <= 96) continue
                val x = i % size
                val y = i / size
                left = minOf(left, x)
                right = maxOf(right, x)
                top = minOf(top, y)
                bottom = maxOf(bottom, y)
                solid++
            }
            val width = right - left + 1
            val height = bottom - top + 1
            if (solid == 0 || solid > width * height * 0.72f) return@runCatching null

            val scale = SMALL_PX * 0.92f / maxOf(width, height)
            val dx = (SMALL_PX - width * scale) / 2f
            val dy = (SMALL_PX - height * scale) / 2f
            val out = Bitmap.createBitmap(SMALL_PX, SMALL_PX, Bitmap.Config.ARGB_8888)
            Canvas(out).drawBitmap(
                source,
                Rect(left, top, right + 1, bottom + 1),
                RectF(dx, dy, dx + width * scale, dy + height * scale),
                Paint(Paint.FILTER_BITMAP_FLAG),
            )
            IconCompat.createWithBitmap(out)
        }.getOrNull()
}
