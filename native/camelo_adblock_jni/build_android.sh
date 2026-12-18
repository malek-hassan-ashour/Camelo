#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_ROOT="$(cd "$SCRIPT_DIR/../.." && pwd)"
JNI_LIBS_DIR="$PROJECT_ROOT/app/src/main/jniLibs"

NDK_HOME="${ANDROID_NDK_HOME:-${ANDROID_SDK_ROOT:-/opt/android/sdk}/ndk/28.2.13676358}"
NDK_BIN="$NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin"
API_LEVEL=26

if [ ! -d "$NDK_BIN" ]; then
  echo "ERROR: Android NDK toolchain not found at $NDK_BIN" >&2
  exit 1
fi

if [ -f "$HOME/.cargo/env" ]; then
  # shellcheck disable=SC1091
  source "$HOME/.cargo/env"
fi

export CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER="$NDK_BIN/aarch64-linux-android${API_LEVEL}-clang"
export CARGO_TARGET_ARMV7_LINUX_ANDROIDEABI_LINKER="$NDK_BIN/armv7a-linux-androideabi${API_LEVEL}-clang"
export CARGO_TARGET_X86_64_LINUX_ANDROID_LINKER="$NDK_BIN/x86_64-linux-android${API_LEVEL}-clang"

export CARGO_TARGET_AARCH64_LINUX_ANDROID_RUSTFLAGS="-C link-arg=-Wl,-z,max-page-size=16384"
export CARGO_TARGET_X86_64_LINUX_ANDROID_RUSTFLAGS="-C link-arg=-Wl,-z,max-page-size=16384"

export CC_aarch64_linux_android="$NDK_BIN/aarch64-linux-android${API_LEVEL}-clang"
export CC_armv7_linux_androideabi="$NDK_BIN/armv7a-linux-androideabi${API_LEVEL}-clang"
export CC_x86_64_linux_android="$NDK_BIN/x86_64-linux-android${API_LEVEL}-clang"
export AR_aarch64_linux_android="$NDK_BIN/llvm-ar"
export AR_armv7_linux_androideabi="$NDK_BIN/llvm-ar"
export AR_x86_64_linux_android="$NDK_BIN/llvm-ar"

cd "$SCRIPT_DIR"

cargo build --release --target aarch64-linux-android
cargo build --release --target armv7-linux-androideabi
cargo build --release --target x86_64-linux-android

mkdir -p "$JNI_LIBS_DIR/arm64-v8a" "$JNI_LIBS_DIR/armeabi-v7a" "$JNI_LIBS_DIR/x86_64"

cp "$SCRIPT_DIR/target/aarch64-linux-android/release/libcamelo_adblock.so" "$JNI_LIBS_DIR/arm64-v8a/libcamelo_adblock.so"
cp "$SCRIPT_DIR/target/armv7-linux-androideabi/release/libcamelo_adblock.so" "$JNI_LIBS_DIR/armeabi-v7a/libcamelo_adblock.so"
cp "$SCRIPT_DIR/target/x86_64-linux-android/release/libcamelo_adblock.so" "$JNI_LIBS_DIR/x86_64/libcamelo_adblock.so"

echo "Built and packaged libcamelo_adblock.so:"
ls -lh "$JNI_LIBS_DIR"/*/libcamelo_adblock.so
