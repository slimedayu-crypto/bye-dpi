#!/usr/bin/env bash
set -euo pipefail
export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$PATH"
# Keep avdmanager and the emulator on one explicit SDK state directory.
export ANDROID_USER_HOME="${RUNNER_TEMP:-$PWD/build}/luma-android"
export ANDROID_AVD_HOME="$ANDROID_USER_HOME/avd"
mkdir -p build/device "$ANDROID_AVD_HOME"
if ! test -w /dev/kvm; then
    sudo setfacl -m "u:$USER:rw" /dev/kvm
fi
echo no | avdmanager create avd --device pixel_4 -n LumaCheck -k 'system-images;android-33;google_apis;x86_64' --force -p "$ANDROID_AVD_HOME/LumaCheck.avd"
test -s "$ANDROID_AVD_HOME/LumaCheck.avd/config.ini"
if [[ ! -s "$ANDROID_AVD_HOME/LumaCheck.ini" ]]; then
    printf 'avd.ini.encoding=UTF-8\npath=%s/LumaCheck.avd\ntarget=android-33\n' "$ANDROID_AVD_HOME" > "$ANDROID_AVD_HOME/LumaCheck.ini"
fi
emulator -list-avds | grep -w LumaCheck
emulator -avd LumaCheck -no-window -gpu swiftshader_indirect -no-audio -no-boot-anim -no-snapshot > build/device/emulator.log 2>&1 &
pid=$!
finish() {
    status=$?
    if [[ $status -ne 0 ]]; then tail -60 build/device/emulator.log; fi
    timeout 10 adb logcat -d -b crash > build/device/crash.log || true
    if [[ $status -ne 0 ]]; then tail -40 build/device/crash.log; fi
    kill "$pid" || true
}
trap finish EXIT
for attempt in {1..75}; do
    kill -0 "$pid" || exit 1
    if timeout 2 adb get-state 2>/dev/null | grep -q device; then break; fi
    sleep 2
done
timeout 5 adb get-state
timeout 180 bash -c 'until adb shell getprop sys.boot_completed | grep -q 1; do sleep 2; done'
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
# All installs run inside this temporary emulator. Keep Beta 4 installed throughout.
adb emu avd name | tr -d '\r' | grep -Fx LumaCheck
adb devices
curl --fail --location --retry 2 --max-time 45 --silent --show-error \
    https://github.com/slimedayu-crypto/bye-dpi/releases/download/v1.0.0-beta4/Luma-1.0-beta4.apk -o build/baseline.apk
echo 'c943326e615a3ef4cf55ec455ba90cd06b3a20a81bb78c032ecbeb2023999ab5  build/baseline.apk' | sha256sum -c -
adb install build/baseline.apk
if [[ -n "${LUMA_SIGNED:-}" ]]; then
    export LUMA_PACKAGE=dev.slimedayu.luma.fx
    export LUMA_UPDATE="$LUMA_SIGNED"
    "$ANDROID_HOME/build-tools/35.0.0/apksigner" verify --print-certs "$LUMA_SIGNED" |
        grep -F 'certificate SHA-256 digest: e053ea0c2272868bb34d87d96fa941b8cf8608d166e1fb4271cfcf7fe1e3ee33'
    curl --fail --location --retry 2 --max-time 60 --silent --show-error \
        https://github.com/slimedayu-crypto/bye-dpi/releases/download/v1.0.0-beta5/Luma-FX-1.0-beta5.apk -o build/previous-fx.apk
    echo 'e80dd5899904d507248e9c2a30bf73323ee4cc62721b48b54fd866c2170f5313  build/previous-fx.apk' | sha256sum -c -
    adb install build/previous-fx.apk
else
    adb install build/outputs/apk/debug/Luma-debug.apk
    adb install build/outputs/apk/androidTest/debug/Luma-debug-androidTest.apk
    adb shell pm grant dev.slimedayu.luma.fx.debug android.permission.POST_NOTIFICATIONS
    adb shell appops set dev.slimedayu.luma.fx.debug ACTIVATE_VPN allow
    timeout 120 adb shell am instrument -w -e requireVpn yes dev.slimedayu.luma.fx.debug.test/androidx.test.runner.AndroidJUnitRunner | tee build/device/tests.log
    grep -Eq 'OK \(3 tests\)' build/device/tests.log
    export LUMA_PACKAGE=dev.slimedayu.luma.fx.preview
    export LUMA_UPDATE=build/outputs/apk/preview/Luma-preview.apk
    adb install build/outputs/apk/upgradeSeed/Luma-upgradeSeed.apk
fi
adb shell am start -W -n "$LUMA_PACKAGE/dev.luma.MainActivity"
sleep 2
adb shell pidof "$LUMA_PACKAGE"
python3 tests/navigation.py
adb shell pm path dev.slimedayu.luma | grep '^package:'
adb shell pm path "$LUMA_PACKAGE" | grep '^package:'
