// Swift glue for the Kotlin SuroIosOnnxBridge. Bridging header: #include "suro_ort_shim.h"
// Pod: onnxruntime-c. NOT compiled in this audit (no Swift toolchain); the C shim it calls was run.
import Foundation
import Shared // <- your KMP framework name

final class SuroOnnxBridge: NSObject, SuroIosOnnxBridge {
    func openNativeSession(modelPath: String, preferCoreMl: Bool, threads: Int32,
                           disableGraphOptimization: Bool, useCpuArena: Bool) throws -> SuroIosNativeSession {
        var message = [CChar](repeating: 0, count: 512)
        guard let handle = suro_ort_open(modelPath, threads, disableGraphOptimization ? 1 : 0,
                                         useCpuArena ? 1 : 0, preferCoreMl ? 1 : 0, &message, message.count)
        else { throw SuroOrtError(message: String(cString: message)) }
        return SuroOrtNativeSession(handle: handle)
    }
}

struct SuroOrtError: LocalizedError {
    let message: String
    var errorDescription: String? { message }
}

private final class SuroOrtNativeSession: NSObject, SuroIosNativeSession {
    private var handle: OpaquePointer?

    init(handle: OpaquePointer) { self.handle = handle }

    deinit { closeSession() }

    var inputName: String {
        guard let handle else { return "" }
        return String(cString: suro_ort_input_name(handle))
    }

    var outputName: String {
        guard let handle else { return "" }
        return String(cString: suro_ort_output_name(handle))
    }

    func runFloatTensor(inputData: Data, inputShape: [KotlinLong]) throws -> Data {
        guard let handle else { throw SuroOrtError(message: "ONNX session is closed") }
        let shape = inputShape.map { $0.int64Value }
        var message = [CChar](repeating: 0, count: 512)
        var count = 0
        let output: UnsafePointer<Float>? = inputData.withUnsafeBytes { raw in
            suro_ort_run(handle, raw.bindMemory(to: Float.self).baseAddress, inputData.count / 4,
                         shape, shape.count, &count, &message, message.count)
        }
        guard let output else { throw SuroOrtError(message: String(cString: message)) }
        return Data(bytes: output, count: count * MemoryLayout<Float>.stride)
    }

    func closeSession() {
        guard let handle else { return }
        self.handle = nil
        suro_ort_close(handle)
    }
}
