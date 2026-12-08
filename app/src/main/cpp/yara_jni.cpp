#include <jni.h>
#include <cstddef>
#include <cstdint>
#include "aegis_yara_poc.h"

static_assert(sizeof(bool) == 1, "Rust bool ABI requires a one-byte C++ bool");

extern "C" {

JNIEXPORT jint JNICALL
Java_org_akefadaka_aegis_malware_NativeYaraX_nativeVersion(JNIEnv*, jobject) {
    return static_cast<jint>(aegis_yara_version());
}

JNIEXPORT jlong JNICALL
Java_org_akefadaka_aegis_malware_NativeYaraX_nativeCreateRules(
    JNIEnv* env, jobject, jbyteArray source
) {
    if (source == nullptr) return 0;
    const jsize length = env->GetArrayLength(source);
    if (length <= 0 || length > 1024 * 1024) return 0;

    jbyte* bytes = env->GetByteArrayElements(source, nullptr);
    if (bytes == nullptr) return 0;

    void* handle = nullptr;
    const auto status = aegis_yara_rules_compile(
        reinterpret_cast<const std::uint8_t*>(bytes),
        static_cast<std::size_t>(length),
        &handle
    );
    env->ReleaseByteArrayElements(source, bytes, JNI_ABORT);

    if (status != AEGIS_YARA_OK || handle == nullptr) return 0;
    return reinterpret_cast<jlong>(handle);
}

JNIEXPORT jint JNICALL
Java_org_akefadaka_aegis_malware_NativeYaraX_nativeScan(
    JNIEnv* env, jobject, jlong raw_handle, jbyteArray input, jlong timeout_ms
) {
    if (raw_handle == 0) return AEGIS_YARA_ERR_INVALID_HANDLE;
    if (input == nullptr || timeout_ms <= 0 || timeout_ms > 30000) {
        return AEGIS_YARA_ERR_INVALID_ARGUMENT;
    }
    const jsize length = env->GetArrayLength(input);
    if (length < 0 || length > 25 * 1024 * 1024) return AEGIS_YARA_ERR_INVALID_ARGUMENT;

    jbyte* bytes = env->GetByteArrayElements(input, nullptr);
    if (bytes == nullptr) return AEGIS_YARA_ERR_INTERNAL;

    bool matched = false;
    const auto status = aegis_yara_scan(
        reinterpret_cast<void*>(raw_handle),
        reinterpret_cast<const std::uint8_t*>(bytes),
        static_cast<std::size_t>(length),
        static_cast<std::uint64_t>(timeout_ms),
        &matched
    );
    env->ReleaseByteArrayElements(input, bytes, JNI_ABORT);

    if (status != AEGIS_YARA_OK) return static_cast<jint>(status);
    return matched ? 1 : 0;
}

JNIEXPORT void JNICALL
Java_org_akefadaka_aegis_malware_NativeYaraX_nativeDestroyRules(
    JNIEnv*, jobject, jlong raw_handle
) {
    if (raw_handle != 0) {
        (void)aegis_yara_rules_destroy(reinterpret_cast<void*>(raw_handle));
    }
}

}
