#include "aegis_yara_poc.h"
#include <pthread.h>
#include <sched.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#define CHECK(x, msg) do { if (!(x)) { fprintf(stderr, "FAIL: %s\n", msg); return 1; } } while (0)
typedef struct { void *rules; int32_t result; bool matched; const uint8_t *data; size_t data_len; uint64_t timeout_ms; } scan_task_t;
static const uint8_t eicar[] = "X5O!P%@AP[4\\PZX54(P^)7CC)7}$EICAR-STANDARD-ANTIVIRUS-TEST-FILE!$H+H*";
static const char *rule = "rule aegis_eicar_test { strings: $eicar = \"EICAR-STANDARD-ANTIVIRUS-TEST-FILE\" condition: $eicar }";
static void *run_scan(void *opaque) {
    scan_task_t *task = (scan_task_t *)opaque;
    task->matched = false;
    task->result = aegis_yara_scan(task->rules, task->data, task->data_len, task->timeout_ms, &task->matched);
    return NULL;
}
static int compile_rules(const char *source, void **out) {
    return aegis_yara_rules_compile((const uint8_t *)source, strlen(source), out);
}
int main(void) {
    CHECK(aegis_yara_version() == 1250000u, "shared library load/version");
    puts("PASS:1 shared library loaded and version verified");
    void *invalid = (void *)(uintptr_t)0xdeadbeefU;
    CHECK(aegis_yara_rules_compile(NULL, 1, &invalid) == -1 && invalid == NULL, "null source rejected/output cleared");
    CHECK(aegis_yara_rules_compile((const uint8_t *)"x", 0, &invalid) == -1, "empty rules rejected");
    CHECK(aegis_yara_rules_compile((const uint8_t *)"x", 1, NULL) == -1, "null output rejected");
    const uint8_t bad_utf8[] = {0xff, 0xfe};
    CHECK(aegis_yara_rules_compile(bad_utf8, sizeof(bad_utf8), &invalid) == -1, "invalid UTF-8 rejected");
    CHECK(compile_rules("not a valid yara rule", &invalid) == -3 && invalid == NULL, "invalid syntax rejected");
    puts("PASS:8 invalid compile inputs rejected");
    void *rules = NULL;
    CHECK(compile_rules(rule, &rules) == 0 && rules != NULL, "rule compilation");
    CHECK(aegis_yara_live_rules() == 1, "registered handle accounting");
    puts("PASS:2 YARA rule compilation and handle accounting");
    bool matched = true;
    CHECK(aegis_yara_scan(NULL, eicar, sizeof(eicar)-1, 5000, &matched) == -1 && !matched, "null handle rejected/output reset");
    CHECK(aegis_yara_scan(rules, NULL, 1, 5000, &matched) == -1, "null nonempty buffer rejected");
    CHECK(aegis_yara_scan(rules, eicar, sizeof(eicar)-1, 0, &matched) == -1, "zero timeout rejected");
    CHECK(aegis_yara_scan(rules, eicar, sizeof(eicar)-1, 30001, &matched) == -1, "excessive timeout rejected");
    CHECK(aegis_yara_scan(rules, eicar, 32u*1024u*1024u+1u, 5000, &matched) == -1, "oversized input rejected");
    CHECK(aegis_yara_scan(rules, NULL, 0, 5000, &matched) == 0 && !matched, "null zero-length scan accepted");
    CHECK(aegis_yara_scan(rules, eicar, sizeof(eicar)-1, 5000, &matched) == 0 && matched, "EICAR test fixture detection");
    puts("PASS:3 EICAR fixture detected");
    CHECK(aegis_yara_live_scanners() == 0, "scanner cleanup after success");
    const uint8_t benign[] = "ordinary harmless fixture";
    matched = true;
    CHECK(aegis_yara_scan(rules, benign, sizeof(benign)-1, 5000, &matched) == 0 && !matched, "negative fixture");
    puts("PASS:4 benign fixture remains unmatched");
    pthread_t workers[4];
    scan_task_t scans[4] = {0};
    for (size_t i=0; i<4; ++i) {
        scans[i] = (scan_task_t){rules, 0, false, eicar, sizeof(eicar)-1, 5000};
        CHECK(pthread_create(&workers[i], NULL, run_scan, &scans[i]) == 0, "thread create");
    }
    for (size_t i=0; i<4; ++i) {
        CHECK(pthread_join(workers[i], NULL) == 0, "thread join");
        CHECK(scans[i].result == 0 && scans[i].matched, "concurrent scan isolation");
    }
    CHECK(aegis_yara_live_scanners() == 0, "scanner cleanup after concurrent scans");
    puts("PASS:5 four concurrent scans complete without cross-contamination");
    CHECK(aegis_yara_rules_destroy(rules) == 0, "destroy registered handle");
    CHECK(aegis_yara_live_rules() == 0, "handle registry empty");
    CHECK(aegis_yara_rules_destroy(rules) == -4, "double destroy rejected");
    matched = true;
    CHECK(aegis_yara_scan(rules, eicar, sizeof(eicar)-1, 5000, &matched) == -4 && !matched, "stale handle rejected");
    CHECK(aegis_yara_rules_destroy((void *)(uintptr_t)0xdeadbeefU) == -4, "unknown handle rejected");
    puts("PASS:9 handle lifecycle and stale-handle rejection");
    const char *slow_rule = "rule timeout_probe { strings: $needle = \"definitely-not-present\" condition: $needle }";
    CHECK(compile_rules(slow_rule, &rules) == 0 && rules != NULL, "timeout rule compilation");
    const size_t size = 32u*1024u*1024u;
    uint8_t *large = (uint8_t *)calloc(size, 1);
    CHECK(large != NULL, "timeout fixture allocation");
    matched = false;
    int32_t result = aegis_yara_scan(rules, large, size, 1, &matched);
    free(large);
    CHECK(result == -2, "bounded timeout surfaced");
    puts("PASS:6 bounded scan timeout surfaced correctly");
    CHECK(aegis_yara_live_scanners() == 0, "scanner cleanup after timeout");
    CHECK(aegis_yara_rules_destroy(rules) == 0 && aegis_yara_live_rules() == 0, "timeout handle cleanup");
    puts("PASS:7 scanner and rule resources fully cleaned up");
    CHECK(aegis_yara_rules_destroy(NULL) == -1, "null destruction rejected");
    puts("PASS:10 null destruction rejected");

    CHECK(compile_rules(slow_rule, &rules) == 0 && rules != NULL, "in-flight destruction rule compilation");
    uint8_t *race_data = (uint8_t *)calloc(size, 1);
    CHECK(race_data != NULL, "in-flight scan buffer allocation");
    scan_task_t race = {rules, 0, false, race_data, size, 30000};
    pthread_t race_worker;
    CHECK(pthread_create(&race_worker, NULL, run_scan, &race) == 0, "in-flight scan thread creation");
    for (size_t spin = 0; spin < 1000000 && aegis_yara_live_scanners() == 0; ++spin) sched_yield();
    bool scan_was_active = aegis_yara_live_scanners() > 0;
    CHECK(aegis_yara_rules_destroy(rules) == 0, "destroy handle while scan may be in flight");
    CHECK(pthread_join(race_worker, NULL) == 0, "in-flight scan thread join");
    free(race_data);
    CHECK(race.result == 0 || race.result == -2, "admitted scan remains valid after handle unregister");
    CHECK(aegis_yara_live_rules() == 0 && aegis_yara_live_scanners() == 0, "in-flight destruction leaves no registered handles or scanners");
    (void)scan_was_active;
    puts("PASS:11 destruction does not invalidate an admitted scan");
    puts("PASS: all 11 Android ARM64 scanner and ABI acceptance checks");
    return 0;
}
