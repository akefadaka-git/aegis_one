cmake_minimum_required(VERSION 3.22.1)
project(aegis_yara_jni LANGUAGES C CXX)

if(NOT ANDROID OR NOT CMAKE_ANDROID_ARCH_ABI STREQUAL "arm64-v8a")
    message(FATAL_ERROR "AEGIS YARA-X P1 currently supports only Android arm64-v8a")
endif()

find_program(CARGO_EXECUTABLE cargo REQUIRED)

get_filename_component(REPOSITORY_ROOT "${CMAKE_CURRENT_LIST_DIR}/../../../.." ABSOLUTE)
set(RUST_CRATE "${REPOSITORY_ROOT}/tools/yara-x-android-poc")
set(RUST_TARGET_DIR "${REPOSITORY_ROOT}/app/build/generated/yaraX/cargo-target")
set(JNI_LIB_DIR "${REPOSITORY_ROOT}/app/build/generated/yaraX/jniLibs/arm64-v8a")
set(RUST_LIBRARY "${JNI_LIB_DIR}/libaegis_yara_poc.so")
set(RUST_TARGET_LIBRARY "${RUST_TARGET_DIR}/aarch64-linux-android/release/libaegis_yara_poc.so")
set(NDK_TOOLCHAIN_ROOT "${CMAKE_ANDROID_NDK}/toolchains/llvm/prebuilt/linux-x86_64")
set(NDK_CLANG "${NDK_TOOLCHAIN_ROOT}/bin/aarch64-linux-android26-clang")
set(NDK_CLANGXX "${NDK_TOOLCHAIN_ROOT}/bin/aarch64-linux-android26-clang++")
set(NDK_LLVM_AR "${NDK_TOOLCHAIN_ROOT}/bin/llvm-ar")
set(NDK_LLVM_RANLIB "${NDK_TOOLCHAIN_ROOT}/bin/llvm-ranlib")
set(NDK_SYSROOT "${NDK_TOOLCHAIN_ROOT}/sysroot")

foreach(NDK_TOOL IN ITEMS NDK_CLANG NDK_CLANGXX NDK_LLVM_AR NDK_LLVM_RANLIB)
    if(NOT EXISTS "${${NDK_TOOL}}")
        message(FATAL_ERROR "Pinned Android NDK tool not found: ${${NDK_TOOL}}")
    endif()
endforeach()
if(NOT EXISTS "${NDK_SYSROOT}/usr/include")
    message(FATAL_ERROR "Pinned Android NDK sysroot is missing: ${NDK_SYSROOT}")
endif()

file(MAKE_DIRECTORY "${JNI_LIB_DIR}")

add_custom_command(
    OUTPUT "${RUST_LIBRARY}"
    COMMAND "${CMAKE_COMMAND}" -E env
        "CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER=${NDK_CLANG}"
        "CC_aarch64-linux-android=${NDK_CLANG}"
        "CFLAGS_aarch64-linux-android=--target=aarch64-linux-android26 --sysroot=${NDK_SYSROOT}"
        "CXX_aarch64-linux-android=${NDK_CLANGXX}"
        "CXXFLAGS_aarch64-linux-android=--target=aarch64-linux-android26 --sysroot=${NDK_SYSROOT}"
        "AR_aarch64-linux-android=${NDK_LLVM_AR}"
        "RANLIB_aarch64-linux-android=${NDK_LLVM_RANLIB}"
        "${CARGO_EXECUTABLE}" build
        --manifest-path "${RUST_CRATE}/Cargo.toml"
        --target aarch64-linux-android
        --release
        --locked
        --target-dir "${RUST_TARGET_DIR}"
    COMMAND "${CMAKE_COMMAND}" -E copy_if_different
        "${RUST_TARGET_LIBRARY}" "${RUST_LIBRARY}"
    DEPENDS
        "${RUST_CRATE}/Cargo.toml"
        "${RUST_CRATE}/Cargo.lock"
        "${RUST_CRATE}/include/aegis_yara_poc.h"
        "${RUST_CRATE}/src/lib.rs"
    WORKING_DIRECTORY "${RUST_CRATE}"
    COMMENT "Building locked YARA-X Rust engine for Android arm64-v8a"
    VERBATIM
)

add_custom_target(aegis_yara_rust_build DEPENDS "${RUST_LIBRARY}")

add_library(aegis_yara_poc SHARED IMPORTED GLOBAL)
set_target_properties(aegis_yara_poc PROPERTIES
    IMPORTED_LOCATION "${RUST_LIBRARY}"
    IMPORTED_NO_SONAME TRUE
)
add_dependencies(aegis_yara_poc aegis_yara_rust_build)

add_library(aegis_yara_jni SHARED yara_jni.cpp)
target_include_directories(aegis_yara_jni PRIVATE "${RUST_CRATE}/include")
add_dependencies(aegis_yara_jni aegis_yara_rust_build)
target_compile_features(aegis_yara_jni PRIVATE cxx_std_17)
target_link_libraries(aegis_yara_jni PRIVATE aegis_yara_poc log)
