#ifndef AEGIS_YARA_POC_H
#define AEGIS_YARA_POC_H
#include <stdbool.h>
#include <stddef.h>
#include <stdint.h>
#ifdef __cplusplus
extern "C" {
#endif
#define AEGIS_YARA_OK 0
#define AEGIS_YARA_ERR_INVALID_ARGUMENT (-1)
#define AEGIS_YARA_ERR_TIMEOUT (-2)
#define AEGIS_YARA_ERR_ENGINE (-3)
#define AEGIS_YARA_ERR_INVALID_HANDLE (-4)
#define AEGIS_YARA_ERR_INTERNAL (-5)
uint32_t aegis_yara_version(void);
int32_t aegis_yara_rules_compile(const uint8_t *source, size_t source_len, void **out_handle);
int32_t aegis_yara_scan(void *handle, const uint8_t *data, size_t data_len, uint64_t timeout_ms, bool *matched);
int32_t aegis_yara_rules_destroy(void *handle);
size_t aegis_yara_live_rules(void);
size_t aegis_yara_live_scanners(void);
#ifdef __cplusplus
}
#endif
#endif
