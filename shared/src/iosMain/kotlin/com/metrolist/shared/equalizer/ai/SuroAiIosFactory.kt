package com.metrolist.shared.equalizer.ai

import com.metrolist.shared.equalizer.Suro16DSpatializer
import kotlinx.coroutines.Dispatchers

fun createIosUltraAiController(
    bridge: SuroIosOnnxBridge,
    spatializer: Suro16DSpatializer,
): SuroUltraAiController {
    val storage = IosModelStorage()
    val downloader = IosResumableDownloader()
    val modelManager = SuroAiModelManager(
        storage = storage,
        downloader = downloader,
        ioDispatcher = Dispatchers.Default,
    )
    val stemEngine = SuroAiStemEngine(
        modelManager = modelManager,
        onnxFactory = IosOnnxSessionFactory(bridge),
        decoder = IosAudioDecoder(downloader),
        stemIO = IosStemFileIO(),
        computeDispatcher = Dispatchers.Default,
        streamDispatcher = Dispatchers.Default,
    )
    return SuroUltraAiController(
        spatializer = spatializer,
        modelManager = modelManager,
        stemEngine = stemEngine,
        totalRamMb = iosTotalRamMb(),
        isIos = true,
        dispatcher = Dispatchers.Default,
    )
}
