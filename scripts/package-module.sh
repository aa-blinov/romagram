#!/usr/bin/env bash
# Build the debug-signed Romagram module APK and stage it under dist/.
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

: "${ANDROID_HOME:=${ANDROID_HOME:-$HOME/Library/Android/sdk}}"
export ANDROID_HOME
if [ -z "${JAVA_HOME:-}" ] && [ -x /opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home/bin/java ]; then
  export JAVA_HOME="/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home"
  export PATH="$JAVA_HOME/bin:$PATH"
fi

./gradlew :app:assembleDebug --no-daemon
mkdir -p dist
cp app/build/outputs/apk/debug/app-debug.apk dist/romagram-module.apk
shasum -a 256 dist/romagram-module.apk > dist/romagram-module.apk.sha256
printf 'Staged %s\n' "$ROOT/dist/romagram-module.apk"
cat dist/romagram-module.apk.sha256
