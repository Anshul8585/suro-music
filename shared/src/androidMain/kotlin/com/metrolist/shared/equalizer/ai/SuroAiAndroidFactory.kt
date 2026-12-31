package com.metrolist.shared.equalizer.ai

import android.content.Context
import com.metrolist.shared.equalizer.Suro16DSpatializer
import kotlinx.coroutines.Dispatchers

fun createAndroidUltraAiController(
    context: Context,
    spatializer: Suro16DSpatializer,
): SuroUltraAiController {
    val appCtx = context.applicationContext
    val storage = AndroidModelStorage(appCtx)
    val downloader = AndroidResumableDownloader()
    val modelManager = SuroAiModelManager(
        storage = storage,
        downloader = downloader,
        ioDispatcher = Dispatchers.IO,
    )
    val stemEngine = SuroAiStemEngine(
        modelManager = modelManager,
        onnxFactory = AndroidOnnxSessionFactory(),
        decoder = AndroidAudioDecoder(appCtx),
        stemIO = AndroidStemFileIO(appCtx),
        computeDispatcher = Dispatchers.Default,
        streamDispatcher = Dispatchers.IO,
    )
    return SuroUltraAiController(
        spatializer = spatializer,
        modelManager = modelManager,
        stemEngine = stemEngine,
        totalRamMb = androidTotalRamMb(appCtx),
        isIos = false,
        dispatcher = Dispatchers.Default,
    )
}
