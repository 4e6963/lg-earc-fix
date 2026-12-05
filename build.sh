#!/bin/sh
# Builds eARC-Fix.apk without Gradle (Ubuntu/Debian):
#   sudo apt install android-sdk-platform-23 aapt dalvik-exchange apksigner zipalign default-jdk
# Signing key: key.jks (create once, see README). Keep it to be able to install updates.
set -e
AJ=/usr/lib/android-sdk/platforms/android-23/android.jar
mkdir -p gen build/classes
aapt package -f -m -J gen -M AndroidManifest.xml -S res -I "$AJ" -F build/res.apk
javac -nowarn -source 8 -target 8 -bootclasspath "$AJ" -classpath "$AJ" \
      -d build/classes $(find src gen -name "*.java")
dalvik-exchange --dex --output=build/classes.dex build/classes
cp build/res.apk build/unsigned.apk
(cd build && aapt add unsigned.apk classes.dex >/dev/null)
zipalign -f 4 build/unsigned.apk build/aligned.apk
apksigner sign --ks key.jks --ks-pass pass:earcfix --out eARC-Fix.apk build/aligned.apk
echo "Fertig: eARC-Fix.apk"
