#!/usr/bin/env bash
set -euo pipefail
export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$PATH"
mkdir -p build/device
if ! test -w /dev/kvm; then
    sudo setfacl -m "u:$USER:rw" /dev/kvm
fi
echo no | avdmanager create avd -n LumaCheck -k 'system-images;android-33;aosp_atd;x86_64' --force
emulator -avd LumaCheck -no-window -gpu swiftshader_indirect -no-audio -no-boot-anim -no-snapshot -no-metrics > build/device/emulator.log 2>&1 &
pid=$!
trap 'adb logcat -d -b crash > build/device/crash.log || true; kill "$pid" || true' EXIT
timeout 150 adb wait-for-device
timeout 180 bash -c 'until adb shell getprop sys.boot_completed | grep -q 1; do sleep 2; done'
adb install build/outputs/apk/debug/Luma-debug.apk
adb install build/outputs/apk/androidTest/debug/Luma-debug-androidTest.apk
adb shell pm grant dev.slimedayu.luma android.permission.POST_NOTIFICATIONS
adb shell appops set dev.slimedayu.luma ACTIVATE_VPN allow
timeout 120 adb shell am instrument -w -e requireVpn yes dev.slimedayu.luma.test/androidx.test.runner.AndroidJUnitRunner | tee build/device/tests.log
grep -Eq 'OK \(2 tests\)' build/device/tests.log
adb uninstall dev.slimedayu.luma.test
adb install -r dist/Luma-1.0-beta.apk
adb shell am start -W -n dev.slimedayu.luma/dev.luma.MainActivity
sleep 2
adb shell pidof dev.slimedayu.luma
adb exec-out screencap -p > build/device/preview.png
