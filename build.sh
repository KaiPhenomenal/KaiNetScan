#!/bin/sh
# Build and sign KaiNetScan. Needs: default-jdk aapt dalvik-exchange apksigner zipalign android-sdk-platform-23
# Usage: KS=/path/to/release.jks KS_PASS='your password' sh build.sh
set -e
: "${KS:?set KS to your keystore path}"; : "${KS_PASS:?set KS_PASS to the keystore password}"
J=/usr/lib/android-sdk/platforms/android-23/android.jar
rm -rf obj out stubcls KaiNetScan.apk; mkdir obj out
# compile-only stub: android-23 lacks GnssStatus, the phone has the real one
mkdir -p stubcls; javac -nowarn --release 8 -cp $J -d stubcls stubs/android/location/GnssStatus.java
javac -nowarn --release 8 -cp $J:stubcls -d obj src/com/kai/netscan/*.java
dalvik-exchange --dex --min-sdk-version=26 --output=out/classes.dex obj
aapt package -f -0 arsc -M AndroidManifest.xml -S res -A assets -I $J -F out/u.apk
(cd out && aapt add u.apk classes.dex >/dev/null)
zipalign -f -p 4 out/u.apk out/a.apk
apksigner sign --ks "$KS" --ks-pass env:KS_PASS --out KaiNetScan.apk out/a.apk
apksigner verify KaiNetScan.apk
aapt dump badging KaiNetScan.apk | grep -E "version|icon"
