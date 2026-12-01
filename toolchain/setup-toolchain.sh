#!/usr/bin/env bash
# one-time toolchain setup for building the applemusic-m3e companion app.
# everything downloaded here is gitignored; only this script is committed.
set -euo pipefail
cd "$(dirname "$0")"
SDK="$PWD/sdk"
mkdir -p "$SDK/cmdline-tools"
if [ ! -x "$SDK/cmdline-tools/latest/bin/sdkmanager" ]; then
  curl -sL -o /tmp/cmdline-tools.zip https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip
  unzip -q -o /tmp/cmdline-tools.zip -d "$SDK/cmdline-tools"
  mv "$SDK/cmdline-tools/cmdline-tools" "$SDK/cmdline-tools/latest"
fi
export ANDROID_HOME="$SDK"
yes | "$SDK/cmdline-tools/latest/bin/sdkmanager" --licenses >/dev/null || true
# android-37.2 platform: compose ui 1.13 requires compileSdk >= 37.1 (see ui/app/build.gradle.kts)
"$SDK/cmdline-tools/latest/bin/sdkmanager" "platforms;android-37.2" "build-tools;37.0.0" "platform-tools"
echo "sdk ready at $SDK"
echo "build: (cd ../ui && ./gradlew :app:assembleRelease --no-daemon)"
