# eARC Fix

A small Android TV app that automatically switches an LG soundbar (tested: S95QR) back to
**Optical/HDMI ARC (eARC)** after the TV is turned on, if the soundbar wrongly starts up on an
HDMI input. Tested with a TCL 75Q7D Pro (Google TV).

## Why

When the TCL TV turns on, it apparently sends the wrong HDMI-CEC signal, so the LG soundbar
starts on HDMI 1 instead of eARC. On the TCL, HDMI-CEC is locked for apps and for the ADB shell.
The app works around this by controlling the soundbar **over Wi-Fi**, using the same protocol
as the LG app (port 9741, see [temescal](https://pypi.org/project/temescal/)).

## How it works

- A foreground service waits for "screen on" (TV turned on) and for system boot.
- It then checks the soundbar's current input every 3 seconds for 45 seconds.
- If the soundbar is on a "wrong" input (default: 6, 10, 11 = HDMI 1–3), the service switches it
  to the target input (default: 15 = Optical/HDMI ARC). It tries at most 3 times per power-on.
- Other inputs (Bluetooth, Wi-Fi, etc.) are left alone.

## Setup

1. Connect the soundbar to Wi-Fi and give it a fixed IP address in your router.
2. `adb install -r eARC-Fix.apk`
3. Open the app on the TV, enter the IP and press **Save & start**.
4. **Check now** tests the switching right away.

## Building

No Gradle needed, just the Debian/Ubuntu packages (see `build.sh`):

```
sudo apt install android-sdk-platform-23 aapt dalvik-exchange apksigner zipalign default-jdk
```

Create a signing key once:

```
keytool -genkeypair -keystore key.jks -storepass earcfix -keypass earcfix \
  -alias earcfix -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=eARC Fix"
./build.sh
```

An update can only be installed over an existing install if it is signed with the same key.
That's why `key.jks` is kept out of the repository (see `.gitignore`).

## Files

- `src/de/earcfix/Soundbar.java`: client for the LG network protocol (AES-CBC, JSON)
- `src/de/earcfix/FixService.java`: background service and switching logic
- `src/de/earcfix/BootReceiver.java`: starts the service on boot
- `src/de/earcfix/MainActivity.java`: settings and log
