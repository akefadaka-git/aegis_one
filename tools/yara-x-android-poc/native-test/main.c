#include <stdbool.h>
#include <pthread.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
extern uint32_t aegis_yara_version(void);
extern void *aegis_yara_rules_compile(const uint8_t *, size_t);
extern int32_t aegis_yara_scan(void *, const uint8_t *, size_t, uint64_t, bool *);
extern void aegis_yara_rules_destroy(void *);
extern size_t aegis_yara_live_rules(void);
extern size_t aegis_yara_live_scanners(void);
#define CHECK(x, msg) do { if (!(x)) { fprintf(stderr, "FAIL: %s\n", msg); return 1; } } while (0)
typedef struct {
    void *rules;
    int32_t result;
    bool matched;
} concurrent_scan_t;
static void *run_concurrent_scan(void *opaque) {
    concurrent_scan_t *scan = (concurrent_scan_t *)opaque;
    const uint8_t fixture[] = "X5O!P%@AP[4\\PZX54(P^)7CC)7}$EICAR-STANDARD-ANTIVIRUS-TEST-FILE!$H+H*";
    scan->matched = false;
    scan->result = aegis_yara_scan(scan->rules, fixture, sizeof(fixture) - 1, 5000, &scan->matched);
    return NULL;
}
int main(void) {
    CHECK(aegis_yara_version() == 1250000u, "shared library load/version");
    puts("PASS:1 shared library loaded and version verified");
    const char *rule = "rule aegis_eicar_test { strings: $eicar = \"EICAR-STANDARD-ANTIVIRUS-TEST-FILE\" condition: $eicar }";
    const uint8_t fixture[] = "X5O!P%@AP[4\\PZX54(P^)7CC)7}$EICAR-STANDARD-ANTIVIRUS-TEST-FILE!$H+H*";
    void *rules = aegis_yara_rules_compile((const uint8_t *)rule, strlen(rule));
    CHECK(rules != NULL, "harmless YARA rule compilation");
    CHECK(aegis_yara_live_rules() == 1, "compiled rule handle accounting");
    puts("PASS:2 YARA rule compilation and handle accounting");
    bool matched = false;
    int32_t result = aegis_yara_scan(rules, fixture, sizeof(fixture) - 1, 5000, &matched);
    CHECK(result == 0 && matched, "EICAR test fixture detection");
    puts("PASS:3 EICAR fixture detected");
    CHECK(aegis_yara_live_scanners() == 0, "scanner cleanup after successful scan");
    const uint8_t benign[] = "ordinary harmless fixture";
    matched = true;
    result = aegis_yara_scan(rules, benign, sizeof(benign) - 1, 5000, &matched);
    CHECK(result == 0 && !matched, "negative fixture");
    puts("PASS:4 benign fixture remains unmatched");
    CHECK(aegis_yara_live_scanners() == 0, "scanner cleanup after negative scan");
    pthread_t workers[4];
    concurrent_scan_t scans[4] = {0};
    for (size_t i = 0; i < 4; ++i) {
        scans[i].rules = rules;
        CHECK(pthread_create(&workers[i], NULL, run_concurrent_scan, &scans[i]) == 0,
              "concurrent scanner thread creation");
    }
    for (size_t i = 0; i < 4; ++i) {
        CHECK(pthread_join(workers[i], NULL) == 0, "concurrent scanner thread join");
        CHECK(scans[i].result == 0 && scans[i].matched,
              "concurrent scanner isolation and matching");
    }
    CHECK(aegis_yara_live_scanners() == 0, "scanner cleanup after concurrent scans");
    puts("PASS:5 four concurrent scans complete without cross-contamination");
    aegis_yara_rules_destroy(rules);
    CHECK(aegis_yara_live_rules() == 0, "compiled rule cleanup");
    const char *slow_rule = "rule timeout_probe { strings: $needle = \"definitely-not-present\" condition: $needle }";
    rules = aegis_yara_rules_compile((const uint8_t *)slow_rule, strlen(slow_rule));
    CHECK(rules != NULL, "timeout rule compilation");
    const size_t size = 32u * 1024u * 1024u;
    uint8_t *large = (uint8_t *)calloc(size, 1);
    CHECK(large != NULL, "bounded timeout fixture allocation");
    matched = false;
    result = aegis_yara_scan(rules, large, size, 1, &matched);
    free(large);
    CHECK(result == -2, "YARA-X scan timeout surfaced as timeout");
    puts("PASS:6 bounded scan timeout surfaced correctly");
    CHECK(aegis_yara_live_scanners() == 0, "scanner cleanup after timeout");
    aegis_yara_rules_destroy(rules);
    CHECK(aegis_yara_live_rules() == 0, "rule cleanup after timeout");
    puts("PASS:7 scanner and rule resources fully cleaned up");
    puts("PASS: all 7 Android ARM64 scanner acceptance checks");
    return 0;
}
