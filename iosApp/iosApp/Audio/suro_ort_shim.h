/* Suro 16D AI Ultra — minimal ONNX Runtime C API wrapper for iOS (add to the Xcode bridging header). */
#ifndef SURO_ORT_SHIM_H
#define SURO_ORT_SHIM_H
#include <stddef.h>
#include <stdint.h>

typedef struct SuroOrtSession SuroOrtSession;

/* Returns NULL and fills err on failure. Memory-pattern planning is always off. */
SuroOrtSession *suro_ort_open(const char *model_path, int threads, int disable_graph_optimization,
                              int use_cpu_arena, int prefer_coreml, char *err, size_t err_len);
const char *suro_ort_input_name(const SuroOrtSession *s);
const char *suro_ort_output_name(const SuroOrtSession *s);
/* One float32 input, one float32 output. The returned pointer is valid until the next run or close. */
const float *suro_ort_run(SuroOrtSession *s, const float *input, size_t input_count, const int64_t *shape,
                          size_t dims, size_t *output_count, char *err, size_t err_len);
void suro_ort_close(SuroOrtSession *s);
#endif
