# KaiNetScan

A small open-source network toolbox for Android: device scan, ping, traceroute, port scanner, DNS tools, Wake on LAN, speed test, Wi-Fi analyzer, signal map, QR Wi-Fi sharing, public IP info and network score. No ads, no trackers. Needs Android 8.0+.

## Install
Download the APK from [Releases](../../releases), or add this app through IzzyOnDroid / Droid-ify once listed.

## Permissions
- Internet and network state: scanning, ping, speed test, IP lookup
- Wi-Fi state and precise location: Android requires location to list nearby Wi-Fi networks and show the Wi-Fi name. Location is not stored or sent anywhere.

## Build
Debian/Ubuntu:

    sudo apt install default-jdk aapt dalvik-exchange apksigner zipalign android-sdk-platform-23
    keytool -genkeypair -keystore release.jks -alias release -keyalg RSA -keysize 2048 -validity 10000
    KS=release.jks KS_PASS='your password' sh build.sh

The signed APK is written to `KaiNetScan.apk`. Keep your keystore private and backed up: updates must be signed with the same key.

## Credits and license
GPL-3.0-or-later (see `LICENSE`).
- Wi-Fi analyzer features and the MAC vendor list are ported from [WiFiAnalyzer](https://github.com/VREMSoftwareDevelopment/WiFiAnalyzer) by VREM Software Development (GPL-3.0).
- Tool selection and ideas follow [Vernet](https://github.com/osociety/vernet) (Apache-2.0, `LICENSE-Vernet-Apache-2.0`).
- Speed test uses Cloudflare's speed.cloudflare.com; public IP info uses ipwho.is.
