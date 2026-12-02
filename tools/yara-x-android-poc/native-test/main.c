#include <stdbool.h>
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
int main(void) {
    CHECK(aegis_yara_version() == 1250000u, "shared library load/version");
    const char *rule = "rule aegis_eicar_test { strings: $eicar = \"EICAR-STANDARD-ANTIVIRUS-TEST-FILE\" condition: $eicar }";
    const uint8_t fixture[] = "X5O!P%@AP[4\\PZX54(P^)7CC)7}$EICAR-STANDARD-ANTIVIRUS-TEST-FILE!$H+H*";
    void *rules = aegis_yara_rules_compile((const uint8_t *)rule, strlen(rule));
    CHECK(rules != NULL, "harmless YARA rule compilation");
    CHECK(aegis_yara_live_rules() == 1, "compiled rule handle accounting");
    bool matched = false;
    int32_t result = aegis_yara_scan(rules, fixture, sizeof(fixture) - 1, 5000, &matched);
    CHECK(result == 0 && matched, "EICAR test fixture detection");
    CHECK(aegis_yara_live_scanners() == 0, "scanner cleanup after successful scan");
    const uint8_t benign[] = "ordinary harmless fixture";
    matched = true;
    result = aegis_yara_scan(rules, benign, sizeof(benign) - 1, 5000, &matched);
    CHECK(result == 0 && !matched, "negative fixture");
    CHECK(aegis_yara_live_scanners() == 0, "scanner cleanup after negative scan");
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
    CHECK(aegis_yara_live_scanners() == 0, "scanner cleanup after timeout");
    aegis_yara_rules_destroy(rules);
    CHECK(aegis_yara_live_rules() == 0, "rule cleanup after timeout");
    puts("PASS: load, compile, EICAR match, negative, timeout, RAII cleanup");
    return 0;
}
