#include <jni.h>
#include <cstddef>
#include <cstdint>
#include "aegis_yara_poc.h"

static_assert(sizeof(bool) == 1, "Rust bool ABI requires a one-byte C++ bool");
static_assert(sizeof(void*) <= sizeof(jlong), "JNI handle storage is too small for native pointers");
static_assert(AEGIS_YARA_OK == 0, "YARA-X success status changed");
static_assert(AEGIS_YARA_ERR_INVALID_ARGUMENT == -1, "YARA-X invalid-argument status changed");
static_assert(AEGIS_YARA_ERR_TIMEOUT == -2, "YARA-X timeout status changed");
static_assert(AEGIS_YARA_ERR_ENGINE == -3, "YARA-X compile/engine status changed");
static_assert(AEGIS_YARA_ERR_INVALID_HANDLE == -4, "YARA-X invalid-handle status changed");
static_assert(AEGIS_YARA_ERR_INTERNAL == -5, "YARA-X internal status changed");

extern "C" {

JNIEXPORT jint JNICALL
Java_org_akefadaka_aegis_malware_NativeYaraX_nativeVersion(JNIEnv*, jobject) {
    return static_cast<jint>(aegis_yara_version());
}

JNIEXPORT jint JNICALL
Java_org_akefadaka_aegis_malware_NativeYaraX_nativeCreateRules(
    JNIEnv* env, jobject, jbyteArray source, jlongArray handle_out
) {
    if (source == nullptr || handle_out == nullptr || env->GetArrayLength(handle_out) != 1) {
        return AEGIS_YARA_ERR_INVALID_ARGUMENT;
    }
    const jlong empty_handle = 0;
    env->SetLongArrayRegion(handle_out, 0, 1, &empty_handle);
    if (env->ExceptionCheck()) return AEGIS_YARA_ERR_INTERNAL;

    const jsize length = env->GetArrayLength(source);
    if (length <= 0 || length > 1024 * 1024) return AEGIS_YARA_ERR_INVALID_ARGUMENT;

    jbyte* bytes = env->GetByteArrayElements(source, nullptr);
    if (bytes == nullptr) return AEGIS_YARA_ERR_INTERNAL;

    void* handle = nullptr;
    const auto status = aegis_yara_rules_compile(
        reinterpret_cast<const std::uint8_t*>(bytes),
        static_cast<std::size_t>(length),
        &handle
    );
    env->ReleaseByteArrayElements(source, bytes, JNI_ABORT);

    if (status != AEGIS_YARA_OK) return static_cast<jint>(status);
    if (handle == nullptr) return AEGIS_YARA_ERR_INTERNAL;

    const jlong raw_handle = reinterpret_cast<jlong>(handle);
    env->SetLongArrayRegion(handle_out, 0, 1, &raw_handle);
    if (env->ExceptionCheck()) {
        (void)aegis_yara_rules_destroy(handle);
        return AEGIS_YARA_ERR_INTERNAL;
    }
    return AEGIS_YARA_OK;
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

JNIEXPORT jint JNICALL
Java_org_akefadaka_aegis_malware_NativeYaraX_nativeDestroyRules(
    JNIEnv*, jobject, jlong raw_handle
) {
    if (raw_handle == 0) return AEGIS_YARA_ERR_INVALID_ARGUMENT;
    return static_cast<jint>(aegis_yara_rules_destroy(reinterpret_cast<void*>(raw_handle)));
}

}
