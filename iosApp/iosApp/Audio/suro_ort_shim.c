/* Uses the onnxruntime-c pod on iOS. Options mirror the Android adapter, which was measured. */
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include "suro_ort_shim.h"

#if defined(__has_include) && __has_include(<onnxruntime/onnxruntime_c_api.h>)
#include <onnxruntime/onnxruntime_c_api.h>
#else
#include "onnxruntime_c_api.h"
#endif
#if defined(__APPLE__) && __has_include(<onnxruntime/coreml_provider_factory.h>)
#include <onnxruntime/coreml_provider_factory.h>
#define SURO_HAS_COREML 1
#elif defined(__APPLE__) && __has_include("coreml_provider_factory.h")
#include "coreml_provider_factory.h"
#define SURO_HAS_COREML 1
#endif

struct SuroOrtSession {
    OrtEnv *env;
    OrtSession *session;
    OrtMemoryInfo *memory;
    char *input_name;
    char *output_name;
    OrtValue *output;
};

static const OrtApi *ort(void) {
    static const OrtApi *api;
    if (!api) api = OrtGetApiBase()->GetApi(ORT_API_VERSION);
    return api;
}

static int failed(OrtStatus *status, char *err, size_t err_len) {
    if (!status) return 0;
    if (err && err_len) snprintf(err, err_len, "%s", ort()->GetErrorMessage(status));
    ort()->ReleaseStatus(status);
    return 1;
}

static int copy_name(SuroOrtSession *s, int is_input, char *err, size_t err_len) {
    OrtAllocator *allocator = NULL;
    char *name = NULL;
    if (failed(ort()->GetAllocatorWithDefaultOptions(&allocator), err, err_len)) return 0;
    if (failed(is_input ? ort()->SessionGetInputName(s->session, 0, allocator, &name)
                        : ort()->SessionGetOutputName(s->session, 0, allocator, &name), err, err_len)) return 0;
    char *copy = strdup(name);
    if (failed(ort()->AllocatorFree(allocator, name), err, err_len)) { free(copy); return 0; }
    if (is_input) s->input_name = copy; else s->output_name = copy;
    return copy != NULL;
}

void suro_ort_close(SuroOrtSession *s) {
    if (!s) return;
    if (s->output) ort()->ReleaseValue(s->output);
    if (s->session) ort()->ReleaseSession(s->session);
    if (s->memory) ort()->ReleaseMemoryInfo(s->memory);
    if (s->env) ort()->ReleaseEnv(s->env);
    free(s->input_name);
    free(s->output_name);
    free(s);
}

static SuroOrtSession *open_once(const char *path, int threads, int disable_opt, int use_arena, int coreml,
                                 char *err, size_t err_len) {
    SuroOrtSession *s = calloc(1, sizeof *s);
    OrtSessionOptions *o = NULL;
    int ok = s != NULL &&
        !failed(ort()->CreateEnv(ORT_LOGGING_LEVEL_WARNING, "suro", &s->env), err, err_len) &&
        !failed(ort()->CreateSessionOptions(&o), err, err_len) &&
        !failed(ort()->SetIntraOpNumThreads(o, threads), err, err_len) &&
        !failed(ort()->SetSessionGraphOptimizationLevel(o, disable_opt ? ORT_DISABLE_ALL : ORT_ENABLE_ALL), err, err_len) &&
        !failed(ort()->DisableMemPattern(o), err, err_len) &&
        (use_arena || !failed(ort()->DisableCpuMemArena(o), err, err_len));
#ifdef SURO_HAS_COREML
    if (ok && coreml) ok = !failed(OrtSessionOptionsAppendExecutionProvider_CoreML(o, 0), err, err_len);
#else
    (void)coreml;
#endif
    ok = ok && !failed(ort()->CreateSession(s->env, path, o, &s->session), err, err_len) &&
         copy_name(s, 1, err, err_len) && copy_name(s, 0, err, err_len) &&
         !failed(ort()->CreateCpuMemoryInfo(OrtArenaAllocator, OrtMemTypeDefault, &s->memory), err, err_len);
    if (o) ort()->ReleaseSessionOptions(o);
    if (!ok) { suro_ort_close(s); return NULL; }
    return s;
}

SuroOrtSession *suro_ort_open(const char *model_path, int threads, int disable_graph_optimization,
                              int use_cpu_arena, int prefer_coreml, char *err, size_t err_len) {
    SuroOrtSession *s = NULL;
    if (prefer_coreml) s = open_once(model_path, threads, disable_graph_optimization, use_cpu_arena, 1, err, err_len);
    if (!s) s = open_once(model_path, threads, disable_graph_optimization, use_cpu_arena, 0, err, err_len);
    return s;
}

const char *suro_ort_input_name(const SuroOrtSession *s) { return s->input_name; }
const char *suro_ort_output_name(const SuroOrtSession *s) { return s->output_name; }

const float *suro_ort_run(SuroOrtSession *s, const float *input, size_t input_count, const int64_t *shape,
                          size_t dims, size_t *output_count, char *err, size_t err_len) {
    OrtValue *in = NULL;
    OrtTensorTypeAndShapeInfo *info = NULL;
    float *data = NULL;
    if (s->output) { ort()->ReleaseValue(s->output); s->output = NULL; }
    if (failed(ort()->CreateTensorWithDataAsOrtValue(s->memory, (void *)input, input_count * sizeof(float), shape,
                                                     dims, ONNX_TENSOR_ELEMENT_DATA_TYPE_FLOAT, &in), err, err_len))
        return NULL;
    const char *in_names[] = {s->input_name};
    const char *out_names[] = {s->output_name};
    const OrtValue *inputs[] = {in};
    int bad = failed(ort()->Run(s->session, NULL, in_names, inputs, 1, out_names, 1, &s->output), err, err_len);
    ort()->ReleaseValue(in);
    if (bad) return NULL;
    if (failed(ort()->GetTensorTypeAndShape(s->output, &info), err, err_len)) return NULL;
    bad = failed(ort()->GetTensorShapeElementCount(info, output_count), err, err_len);
    ort()->ReleaseTensorTypeAndShapeInfo(info);
    if (bad || failed(ort()->GetTensorMutableData(s->output, (void **)&data), err, err_len)) return NULL;
    return data;
}
