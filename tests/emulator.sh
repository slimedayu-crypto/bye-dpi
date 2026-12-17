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
adb install build/outputs/apk/debug/Luma-debug.apk
adb install build/outputs/apk/androidTest/debug/Luma-debug-androidTest.apk
adb shell pm grant dev.slimedayu.luma android.permission.POST_NOTIFICATIONS
adb shell appops set dev.slimedayu.luma ACTIVATE_VPN allow
timeout 120 adb shell am instrument -w -e requireVpn yes dev.slimedayu.luma.test/androidx.test.runner.AndroidJUnitRunner | tee build/device/tests.log
grep -Eq 'OK \(3 tests\)' build/device/tests.log
adb uninstall dev.slimedayu.luma.test
adb install -r dist/Luma-1.0-beta2.apk
adb shell am start -W -n dev.slimedayu.luma/dev.luma.MainActivity
sleep 2
adb shell pidof dev.slimedayu.luma
python3 tests/navigation.py
