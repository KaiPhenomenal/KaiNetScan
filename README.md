# Kai NetScan

A free, open-source network toolbox for Android. See who is on your Wi-Fi, test your connection, analyze nearby networks and run the usual diagnostic tools, all in one app with a clean Material-style UI. No ads, no trackers, no accounts.

Needs Android 8.0 or newer.

## Features

### Devices on your network
- **Device scan**: finds devices on your subnet and shows IP, hostname, vendor, open ports and response time
- **Device names**: looks up names via mDNS and NetBIOS, and guesses the device type from what it finds
- **Randomized MAC detection**: devices using a private Wi-Fi address are labeled "Randomized MAC (likely)" instead of a blank "Generic device"
- **Nicknames**: rename any device, and mark devices as trusted
- **Security findings**: flags risky open ports (Telnet, FTP, SMB, RDP and similar) per device
- **Camera detection**: highlights devices that look like IP cameras
- **Wake on LAN**: save machines and wake them with one tap

### Wi-Fi analyzer
- Nearby access points with signal strength, channel, band and security
- Channel graph for 2.4 GHz and 5 GHz
- Signal history over time
- **Channel rating** with a best-channel suggestion
- **Signal map**: walk around and build a heat map of strong and weak spots in your home
- **Share Wi-Fi by QR code** so guests can join by scanning

### Connection tools
- **Speed test**: download, upload and latency (Cloudflare), with history and a summary of what the connection can handle (streaming, calls, gaming)
- **Network score**: one score combining speed, latency and stability
- **Ping** with a live graph
- **Traceroute**
- **Port scanner** with service names
- **DNS lookup** and **reverse lookup**
- **Subnet calculator**
- **Public IP and ISP info**

### Look and feel
- System, light, dark and pure-black themes
- Six accent colors
- Smooth page transitions and animations

## Limits worth knowing
- Android 10 and newer hide other devices' MAC addresses from apps, so vendor names can be missing for some devices. This is an Android restriction, not a bug.
- Android requires the Location permission to list nearby Wi-Fi networks. It is only used for that and is never stored or sent anywhere.
- Some routers and devices block ping or port probes, so they may show up as partly hidden.
- Only scan networks you own or have permission to test.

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
