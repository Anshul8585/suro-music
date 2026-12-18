package com.metrolist.android.suro

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

enum class StoryEnvironment {
    BANARAS_GHAT,
    MOONLIT_LAKE,
    MOUNTAIN_CABIN,
    COASTAL_LIGHTHOUSE,
    MIDNIGHT_TRAIN,
    AUTUMN_MEADOW,
}

enum class StorySubject {
    LANTERN_BOAT,
    MEMORY_TREE,
    LIT_WINDOW,
    TWO_SILHOUETTES,
    DRIFTING_TRAIN,
    ANALOG_ROOM,
}

enum class StoryWeather {
    CLEAR_STARLIGHT,
    PETAL_BREEZE,
    GENTLE_RAIN,
    SOFT_SNOW,
    FIREFLY_MIST,
}

data class SuroWorldIdentity(
    val seed: Int,
    val environment: StoryEnvironment,
    val subject: StorySubject,
    val weather: StoryWeather,
    val skyTop: Color,
    val skyMid: Color,
    val skyHorizon: Color,
    val accentGlow: Color,
    val waterTint: Color,
)

object SuroWorldDirector {
    private val recentEnvs = ArrayDeque<StoryEnvironment>()
    private val recentSubjects = ArrayDeque<StorySubject>()
    private val cache = mutableMapOf<String, SuroWorldIdentity>()

    private val palettes =
        listOf(
            // Saffron Twilight (Kesariya / Romantic)
            listOf(Color(0xFF140C24), Color(0xFF5A2438), Color(0xFFE87A30), Color(0xFFFFB85C), Color(0xFF281628)),
            // Moonlit Indigo (Dreamy / Night)
            listOf(Color(0xFF060B1E), Color(0xFF14244C), Color(0xFF3A5A8C), Color(0xFFB8DCFF), Color(0xFF0C1834)),
            // Rose Dusk (Nostalgic / Soft)
            listOf(Color(0xFF120A22), Color(0xFF4A1F42), Color(0xFFC85B74), Color(0xFFFFB2C4), Color(0xFF22122A)),
            // Aurora Pine (Calm / Lofi)
            listOf(Color(0xFF05101A), Color(0xFF0E2C3A), Color(0xFF26686C), Color(0xFF7CE8D2), Color(0xFF081B24)),
            // Winter Cabin (Sad / Rain / Snow)
            listOf(Color(0xFF090D1C), Color(0xFF1C2744), Color(0xFF485E82), Color(0xFFFFC978), Color(0xFF10182C)),
            // Golden Dawn (Uplifting / Hopeful)
            listOf(Color(0xFF18102A), Color(0xFF6B3246), Color(0xFFF29A4B), Color(0xFFFFE094), Color(0xFF2C1B30)),
        )

    fun resolveWorld(
        songKey: String,
        title: String,
    ): SuroWorldIdentity {
        cache[songKey]?.let { return it }

        val lower = title.lowercase()
        val baseHash = abs((songKey + title).hashCode())
        val envs = StoryEnvironment.entries
        val subjects = StorySubject.entries
        val weathers = StoryWeather.entries

        var env =
            when {
                "kesariya" in lower || "banaras" in lower || "ishq" in lower -> StoryEnvironment.BANARAS_GHAT
                "rain" in lower || "baarish" in lower || "saawan" in lower -> StoryEnvironment.MOUNTAIN_CABIN
                "moon" in lower || "chanda" in lower || "raat" in lower -> StoryEnvironment.MOONLIT_LAKE
                "train" in lower || "safar" in lower -> StoryEnvironment.MIDNIGHT_TRAIN
                else -> envs[baseHash % envs.size]
            }
        // Visual Uniqueness Memory: avoid repeating the exact last environment
        if (recentEnvs.lastOrNull() == env) {
            env = envs[(env.ordinal + 1 + (baseHash % (envs.size - 1))) % envs.size]
        }

        var subject = subjects[(baseHash / 7) % subjects.size]
        if (recentSubjects.lastOrNull() == subject) {
            subject = subjects[(subject.ordinal + 1) % subjects.size]
        }

        val weather =
            when {
                "rain" in lower || "baarish" in lower || "cry" in lower -> StoryWeather.GENTLE_RAIN
                "snow" in lower || "winter" in lower || "barf" in lower -> StoryWeather.SOFT_SNOW
                "kesariya" in lower || "rang" in lower || "phool" in lower -> StoryWeather.PETAL_BREEZE
                else -> weathers[(baseHash / 13) % weathers.size]
            }

        val pal =
            when {
                "kesariya" in lower -> palettes[0]
                "moon" in lower || "chanda" in lower -> palettes[1]
                "rain" in lower || "baarish" in lower -> palettes[4]
                else -> palettes[(baseHash / 19) % palettes.size]
            }

        val world =
            SuroWorldIdentity(
                seed = baseHash,
                environment = env,
                subject = subject,
                weather = weather,
                skyTop = pal[0],
                skyMid = pal[1],
                skyHorizon = pal[2],
                accentGlow = pal[3],
                waterTint = pal[4],
            )
        cache[songKey] = world
        recentEnvs.addLast(env)
        if (recentEnvs.size > 6) recentEnvs.removeFirst()
        recentSubjects.addLast(subject)
        if (recentSubjects.size > 6) recentSubjects.removeFirst()
        return world
    }

    fun detectLyricEnergyBoost(lyricLine: String): Float {
        val l = lyricLine.lowercase()
        return when {
            listOf("kesariya", "rang", "phuljhadi", "tyohar", "fire", "bloom", "ishq").any { it in l } -> 1.0f
            listOf("chanda", "moon", "taare", "star", "glow", "roshni").any { it in l } -> 0.72f
            listOf("baarish", "rain", "patjhad", "amavas").any { it in l } -> 0.35f
            else -> 0.55f
        }
    }
}

object SuroVideoExporter {
    suspend fun exportLivingCanvasClip(
        context: Context,
        songTitle: String,
        activeLyric: String,
        world: SuroWorldIdentity,
        durationSeconds: Int = 10,
    ): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val width = 720
                val height = 1280
                val fps = 30
                val totalFrames = durationSeconds * fps
                val safeTitle = songTitle.replace(Regex("[^A-Za-z0-9_]"), "_").take(28).ifBlank { "Suro_Track" }
                val fileName = "${safeTitle}_Suro_${System.currentTimeMillis() % 10000}.mp4"
                val tempFile = File(context.cacheDir, fileName)

                val format =
                    MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
                        setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                        setInteger(MediaFormat.KEY_BIT_RATE, 3_200_000)
                        setInteger(MediaFormat.KEY_FRAME_RATE, fps)
                        setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 2)
                    }

                val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
                codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                val inputSurface = codec.createInputSurface()
                codec.start()

                val muxer = MediaMuxer(tempFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
                val bufferInfo = MediaCodec.BufferInfo()
                var trackIndex = -1
                var muxerStarted = false

                val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                val bmpCanvas = Canvas(bitmap)

                try {
                    for (frame in 0 until totalFrames) {
                        val t = frame.toFloat() / fps.toFloat()
                        val p = frame.toFloat() / totalFrames.toFloat()
                        drawExportFrame(bmpCanvas, width, height, t, p, world, songTitle, activeLyric)

                        val surfaceCanvas = inputSurface.lockHardwareCanvas()
                        try {
                            surfaceCanvas.drawBitmap(bitmap, 0f, 0f, null)
                        } finally {
                            inputSurface.unlockCanvasAndPost(surfaceCanvas)
                        }

                        trackIndex =
                            drainEncoder(codec, muxer, bufferInfo, trackIndex, false) {
                                muxerStarted = true
                            }
                    }

                    codec.signalEndOfInputStream()
                    trackIndex =
                        drainEncoder(codec, muxer, bufferInfo, trackIndex, true) {
                            muxerStarted = true
                        }
                } finally {
                    bitmap.recycle()
                    runCatching { codec.stop() }
                    runCatching { codec.release() }
                    runCatching { inputSurface.release() }
                    if (muxerStarted) {
                        runCatching { muxer.stop() }
                    }
                    runCatching { muxer.release() }
                }

                // Publish cleanly to Android Gallery (Movies/Suro)
                val values =
                    ContentValues().apply {
                        put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                        put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/Suro")
                        }
                    }
                val uri = context.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        tempFile.inputStream().use { inp -> inp.copyTo(out) }
                    }
                    tempFile.delete()
                }
                "Saved to Movies/Suro/$fileName"
            }
        }

    private fun drainEncoder(
        codec: MediaCodec,
        muxer: MediaMuxer,
        info: MediaCodec.BufferInfo,
        currentTrackIndex: Int,
        endOfStream: Boolean,
        onMuxerStarted: () -> Unit,
    ): Int {
        var trackIndex = currentTrackIndex
        while (true) {
            val outIdx = codec.dequeueOutputBuffer(info, if (endOfStream) 10_000L else 0L)
            when {
                outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                    if (!endOfStream) break
                }

                outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    trackIndex = muxer.addTrack(codec.outputFormat)
                    muxer.start()
                    onMuxerStarted()
                }

                outIdx >= 0 -> {
                    val encoded = codec.getOutputBuffer(outIdx)
                    if (encoded != null && info.size > 0 && (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                        encoded.position(info.offset)
                        encoded.limit(info.offset + info.size)
                        if (trackIndex >= 0) {
                            muxer.writeSampleData(trackIndex, encoded, info)
                        }
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                }
            }
        }
        return trackIndex
    }

    private fun drawExportFrame(
        canvas: Canvas,
        w: Int,
        h: Int,
        t: Float,
        p: Float,
        world: SuroWorldIdentity,
        songTitle: String,
        activeLyric: String,
    ) {
        val horizonY = h * 0.58f
        val skyPaint =
            Paint().apply {
                shader =
                    LinearGradient(
                        0f,
                        0f,
                        0f,
                        horizonY,
                        intArrayOf(world.skyTop.toArgbInt(), world.skyMid.toArgbInt(), world.skyHorizon.toArgbInt()),
                        floatArrayOf(0f, 0.56f, 1f),
                        Shader.TileMode.CLAMP,
                    )
            }
        canvas.drawRect(0f, 0f, w.toFloat(), horizonY, skyPaint)

        val waterPaint =
            Paint().apply {
                shader =
                    LinearGradient(
                        0f,
                        horizonY,
                        0f,
                        h.toFloat(),
                        world.waterTint.toArgbInt(),
                        0xFF040610.toInt(),
                        Shader.TileMode.CLAMP,
                    )
            }
        canvas.drawRect(0f, horizonY, w.toFloat(), h.toFloat(), waterPaint)

        // Luminous Moon
        val moonX = w * (0.74f - p * 0.42f)
        val moonY = h * (0.16f - sin(p * PI).toFloat() * 0.03f)
        val haloPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader =
                    RadialGradient(
                        moonX,
                        moonY,
                        130f,
                        intArrayOf(0x99FFF5DC.toInt(), 0x22FFD89B, 0x00000000),
                        floatArrayOf(0f, 0.45f, 1f),
                        Shader.TileMode.CLAMP,
                    )
            }
        canvas.drawCircle(moonX, moonY, 130f, haloPaint)
        val moonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFF8E8.toInt() }
        canvas.drawCircle(moonX, moonY, 34f, moonPaint)

        // Floating glowing petals / stars
        val particlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = world.accentGlow.toArgbInt() }
        for (i in 0 until 32) {
            val px = ((i * 89f + t * (28f + (i % 5) * 10f)) % w)
            val py = ((i * 53f + t * (22f + (i % 4) * 8f) + cos(t + i).toFloat() * 14f) % (h * 0.85f))
            particlePaint.alpha = 140 + (i % 4) * 28
            canvas.drawCircle(px, py, 3.5f + (i % 3) * 1.5f, particlePaint)
        }

        // Song title top-left
        val titlePaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFFDF6EA.toInt()
                textSize = 38f
                isFakeBoldText = true
            }
        canvas.drawText(songTitle, 44f, 88f, titlePaint)

        // Active lyric centered in upper sky
        val lyricPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFFFFAF2.toInt()
                textSize = 46f
                textAlign = Paint.Align.CENTER
                isFakeBoldText = true
                setShadowLayer(14f, 0f, 4f, 0xAA000000.toInt())
            }
        canvas.drawText(activeLyric.take(40), w * 0.5f, h * 0.34f, lyricPaint)

        // Small tasteful bottom-right Suro watermark
        val wmPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0x88FFEED6.toInt()
                textSize = 24f
                textAlign = Paint.Align.RIGHT
                isFakeBoldText = true
            }
        canvas.drawText("• Suro", w - 32f, h - 32f, wmPaint)
    }

    private fun Color.toArgbInt(): Int =
        ((alpha * 255f).toInt() shl 24) or
            ((red * 255f).toInt() shl 16) or
            ((green * 255f).toInt() shl 8) or
            (blue * 255f).toInt()
}
