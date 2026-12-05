# eARC Fix

Kleine Android-TV-App, die eine LG-Soundbar (getestet: S95QR) nach dem Einschalten des
Fernsehers automatisch zurück auf **Optical/HDMI ARC (eARC)** schaltet, wenn sie
fälschlicherweise auf einem HDMI-Eingang startet. Getestet mit TCL 75Q7D Pro (Google TV).

## Warum

Der TCL-Fernseher schickt beim Einschalten per HDMI-CEC offenbar ein falsches Signal, sodass die
LG-Soundbar auf HDMI 1 statt auf eARC startet. HDMI-CEC ist auf dem TCL für Apps und die
ADB-Shell gesperrt. Die App umgeht das, indem sie die Soundbar **über WLAN** steuert, über
dasselbe Protokoll wie die LG-App (Port 9741, siehe
[temescal](https://pypi.org/project/temescal/)).

## Funktionsweise

- Ein Vordergrunddienst wartet auf „Bildschirm an“ (TV eingeschaltet) und auf den Systemstart.
- Danach fragt er 45 Sekunden lang alle 3 Sekunden den Eingang der Soundbar ab.
- Steht sie auf einem „falschen“ Eingang (Standard: 6, 10, 11 = HDMI 1–3), schaltet er auf den
  Ziel-Eingang um (Standard: 15 = Optical/HDMI ARC). Pro Einschalten versucht er das höchstens 3-mal.
- Andere Eingänge (Bluetooth, WLAN usw.) bleiben unangetastet.

## Einrichtung

1. Die Soundbar ins WLAN bringen und ihr im Router eine feste IP geben.
2. `adb install -r eARC-Fix.apk`
3. Die App auf dem TV öffnen, die IP eintragen und „Speichern & starten“ drücken.
4. „Jetzt prüfen“ testet die Umschaltung sofort.

## Bauen

Ohne Gradle, mit den Debian/Ubuntu-Paketen (siehe `build.sh`). Einmalig einen Signaturschlüssel
anlegen:

```
keytool -genkeypair -keystore key.jks -storepass earcfix -keypass earcfix \
  -alias earcfix -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=eARC Fix"
./build.sh
```

Updates lassen sich nur mit demselben Schlüssel über eine installierte Version installieren.
`key.jks` gehört deshalb nicht ins Repository (siehe `.gitignore`).

## Dateien

- `src/de/earcfix/Soundbar.java`: Client für das LG-Netzwerkprotokoll (AES-CBC, JSON)
- `src/de/earcfix/FixService.java`: Hintergrunddienst und Umschaltlogik
- `src/de/earcfix/BootReceiver.java`: Start beim Hochfahren
- `src/de/earcfix/MainActivity.java`: Einstellungen und Protokoll
