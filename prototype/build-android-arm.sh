#!/usr/bin/env bash
set -euo pipefail
variant=${1:?Usage: build-android-arm.sh mobile|tv}
case "$variant" in mobile) export EXPO_TV=0;; tv) export EXPO_TV=1;; *) exit 2;; esac
: "${JAVA_HOME:?JDK 17 requis}" "${ANDROID_HOME:?SDK Android requis}"
cd "$(dirname "$0")"
export CI=1 EXPO_NO_TELEMETRY=1
npm ci --no-audit --no-fund
npx expo prebuild --platform android --clean --no-install --template expo-template-bare-minimum@56.0.38
# Metro's shared cache can retain the previous inlined catalogue URL.
metro_tmp=$(mktemp -d "${TMPDIR:-/tmp}/cineligia-metro.XXXXXX")
trap 'rm -rf -- "$metro_tmp"' EXIT
(cd android && TMPDIR="$metro_tmp" ./gradlew :app:assembleRelease -PreactNativeArchitectures=arm64-v8a,armeabi-v7a --max-workers=4)
mkdir -p artifacts
cp android/app/build/outputs/apk/release/app-release.apk "artifacts/cinechoix-prototype-$variant-arm.apk"
sha256sum "artifacts/cinechoix-prototype-$variant-arm.apk"
