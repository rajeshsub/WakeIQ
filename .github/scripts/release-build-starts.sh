#!/usr/bin/env bash
# Installs the shrunk release build on the running emulator and opens it. The tests run on the debug
# build, so only this finds code that shrinking removed. It matters most for an app that updates
# itself: a version that cannot start cannot fetch the one that repairs it.
set -euo pipefail

export KEYSTORE_PATH="${RUNNER_TEMP:-/tmp}/throwaway.jks" KEYSTORE_PASSWORD=throwaway KEY_ALIAS=throwaway
rm -f "$KEYSTORE_PATH"
keytool -genkeypair -keystore "$KEYSTORE_PATH" -storepass "$KEYSTORE_PASSWORD" -keypass "$KEYSTORE_PASSWORD" \
  -alias "$KEY_ALIAS" -keyalg RSA -keysize 2048 -validity 1 -dname CN=throwaway
./gradlew assembleFullRelease

adb uninstall com.wakeiq > /dev/null 2>&1 || true
adb install app/build/outputs/apk/full/release/app-full-release.apk
adb logcat -b crash -c
adb shell am start -W -n com.wakeiq/.MainActivity
sleep 10
# Sets all alarms again, as after a flight.
adb shell cmd alarm set-timezone Australia/Perth
sleep 10
if ! adb shell pidof com.wakeiq || adb logcat -b crash -d | grep -q com.wakeiq; then
  adb logcat -b crash -d
  echo "::error::The release build does not start."
  exit 1
fi
