#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
OUT_BASE="${SCRIPT_DIR}/../jniLibs"

NDK_HOME="${ANDROID_NDK_HOME:-${ANDROID_HOME:-$HOME/Android/Sdk}/ndk/27.3.13750724}"
SYSROOT="${NDK_HOME}/toolchains/llvm/prebuilt/linux-x86_64/sysroot"
API_LEVEL=26
TMP_DIR="$(mktemp -d)"
trap 'rm -rf "$TMP_DIR"' EXIT

build_abi() {
    local abi="$1"
    local zig_target="$2"
    local ndk_triple="$3"
    local out_dir="${OUT_BASE}/${abi}"
    mkdir -p "${out_dir}"

    local libc_cfg="${TMP_DIR}/libc_${abi}.txt"
    cat > "${libc_cfg}" <<EOF
include_dir=${SYSROOT}/usr/include
sys_include_dir=${SYSROOT}/usr/include/${ndk_triple}
crt_dir=${SYSROOT}/usr/lib/${ndk_triple}/${API_LEVEL}
msvc_lib_dir=
kernel32_lib_dir=
gcc_dir=
EOF

    echo "Building libkvaesitso_native.so for ${abi} (${zig_target})..."
    zig build-lib \
        "${SCRIPT_DIR}/kvaesitso_native.zig" \
        -target "${zig_target}" \
        --libc "${libc_cfg}" \
        -OReleaseFast \
        -dynamic \
        -fstrip \
        -fsoname=libkvaesitso_native.so \
        -z max-page-size=16384 \
        -L "${SYSROOT}/usr/lib/${ndk_triple}/${API_LEVEL}" \
        -L "${SYSROOT}/usr/lib/${ndk_triple}" \
        -ljnigraphics \
        -lc \
        -femit-bin="${out_dir}/libkvaesitso_native.so"
}

build_abi "arm64-v8a" "aarch64-linux-android.${API_LEVEL}" "aarch64-linux-android"
build_abi "armeabi-v7a" "arm-linux-androideabi.${API_LEVEL}" "arm-linux-androideabi"
build_abi "x86_64" "x86_64-linux-android.${API_LEVEL}" "x86_64-linux-android"
build_abi "x86" "x86-linux-android.${API_LEVEL}" "i686-linux-android"

ls -lh "${OUT_BASE}"/*/libkvaesitso_native.so
