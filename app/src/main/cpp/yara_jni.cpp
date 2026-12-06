#include <jni.h>
#include <cstddef>
#include <cstdint>

extern "C" {
std::uint32_t aegis_yara_version();
void* aegis_yara_rules_compile(const std::uint8_t* source, std::size_t source_len);
std::int32_t aegis_yara_scan(
    void* handle,
    const std::uint8_t* data,
    std::size_t data_len,
    std::uint64_t timeout_ms,
    bool* matched
);
void aegis_yara_rules_destroy(void* handle);
}

extern "C" JNIEXPORT jint JNICALL
Java_org_akefadaka_aegis_malware_NativeYaraX_nativeVersion(JNIEnv*, jobject) {
    return static_cast<jint>(aegis_yara_version());
}

extern "C" JNIEXPORT jlong JNICALL
Java_org_akefadaka_aegis_malware_NativeYaraX_nativeCreateRules(
    JNIEnv* env, jobject, jbyteArray source
) {
    if (source == nullptr) return 0;
    const jsize length = env->GetArrayLength(source);
    if (length <= 0 || length > 1024 * 1024) return 0;

    jbyte* bytes = env->GetByteArrayElements(source, nullptr);
    if (bytes == nullptr) return 0;

    void* handle = aegis_yara_rules_compile(
        reinterpret_cast<const std::uint8_t*>(bytes),
        static_cast<std::size_t>(length)
    );
    env->ReleaseByteArrayElements(source, bytes, JNI_ABORT);
    return reinterpret_cast<jlong>(handle);
}

extern "C" JNIEXPORT jint JNICALL
Java_org_akefadaka_aegis_malware_NativeYaraX_nativeScan(
    JNIEnv* env, jobject, jlong raw_handle, jbyteArray input, jlong timeout_ms
) {
    if (raw_handle == 0 || input == nullptr || timeout_ms <= 0 || timeout_ms > 30000) {
        return -1;
    }
    const jsize length = env->GetArrayLength(input);
    if (length < 0 || length > 25 * 1024 * 1024) return -1;

    jbyte* bytes = env->GetByteArrayElements(input, nullptr);
    if (bytes == nullptr) return -3;

    bool matched = false;
    const auto status = aegis_yara_scan(
        reinterpret_cast<void*>(raw_handle),
        reinterpret_cast<const std::uint8_t*>(bytes),
        static_cast<std::size_t>(length),
        static_cast<std::uint64_t>(timeout_ms),
        &matched
    );
    env->ReleaseByteArrayElements(input, bytes, JNI_ABORT);

    if (status == 0) return matched ? 1 : 0;
    if (status == -2) return -2;
    if (status == -1) return -1;
    return -3;
}

extern "C" JNIEXPORT void JNICALL
Java_org_akefadaka_aegis_malware_NativeYaraX_nativeDestroyRules(
    JNIEnv*, jobject, jlong raw_handle
) {
    if (raw_handle != 0) {
        aegis_yara_rules_destroy(reinterpret_cast<void*>(raw_handle));
    }
}
