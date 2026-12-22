# KaiNetScan

Created by Phenomenal Kai (built with AI assistance).

A free, open-source network toolbox for Android. See who is on your Wi-Fi, test your connection, analyze nearby networks, track your mobile signal on a map, and scan for Bluetooth devices and GPS satellites, all in one app with a clean Material-style UI. No ads, no trackers, no accounts.

Needs Android 8.0 or newer. Built for Android 16.

## What's new in 7.0
The biggest update yet, with a fully redesigned interface:
- Five bottom tabs: **Home, Tools, Map, Mobile, Settings**
- A dashboard Home with your Wi-Fi at a glance and quick actions
- Every tool in a clean grid with hand-drawn icons
- A new app icon, a redesigned device scan, and a new Channels graph
- A full **Map** tab with a smoothed live position and trip recording
- New tools: **Bands and cell IDs**, **Bluetooth scan**, **GPS satellites**
- Back button fixed for Android 16

## Features

### Devices on your network
- **Device scan**: finds devices on your subnet and shows IP, hostname, vendor, open ports and response time, with a live progress bar
- **Device names**: looks up names via mDNS and NetBIOS, and guesses the device type from what it finds
- **Randomized MAC detection**: devices using a private Wi-Fi address are labeled "Randomized MAC (likely)"
- **Nicknames**: rename any device, and mark devices as trusted
- **Security findings**: flags risky open ports (Telnet, FTP, SMB, RDP and similar) per device
- **Camera detection**: highlights devices that look like IP cameras
- **Wake on LAN**: save machines and wake them with one tap

### Wi-Fi analyzer
- Nearby access points with signal strength, channel, band and security
- **Channels graph** for 2.4, 5 and 6 GHz: smooth coloured curves, your connected network highlighted, axis fitted to the networks around you
- Signal history over time
- **Channel rating** with a best-channel suggestion
- **Signal map**: walk around and build a heat map of strong and weak spots in your home
- **Share Wi-Fi by QR code** so guests can join by scanning

### Map and trips
- Live position on an OpenStreetMap map, smoothed so the dot does not jump around
- My-location button with a smooth zoom in
- **Record a trip** with the route coloured by signal strength
- Saved trips, exportable as KML or CSV

### Mobile network
- Live cell and signal info (LTE, 5G NR, 3G, 2G)
- **Network events** log: Wi-Fi/mobile switches, cell and network-type changes, weak signal
- **Bands and cell IDs**: turn an EARFCN or NR-ARFCN into its band and frequency, decode cell IDs into tower and sector, and browse every 4G and 5G band

### Nearby
- **Bluetooth scan**: live list of nearby Bluetooth LE devices with names, manufacturer, signal strength and a rough distance
- **GPS satellites**: sky plot, satellites used and seen per constellation (GPS, GLONASS, BeiDou, Galileo and more) and signal bars

### Connection tools
- **Speed test**: download, upload and latency (Cloudflare), with history and a summary of what the connection can handle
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
- Android requires the Location permission to list nearby Wi-Fi networks and scan Bluetooth. It is only used for that and for the map, and is never stored or sent anywhere.
- Trip recording and the event log only work while the app is open on screen.
- On phones with two SIMs, mobile info comes from the main SIM.
- Map tiles get blurry past the highest zoom level.
- Bluetooth scan finds Bluetooth LE devices only, not classic Bluetooth.
- Some routers and devices block ping or port probes, so they may show up as partly hidden.
- Only scan networks you own or have permission to test.

## Install
Download the APK from [Releases](../../releases). If Android refuses to update from an old version, uninstall the old one first.

## Permissions
- Internet and network state: scanning, ping, speed test, IP lookup, map tiles
- Wi-Fi state and precise location: Android requires location to list nearby Wi-Fi networks, show the Wi-Fi name, scan Bluetooth on older Android versions and place you on the map
- Phone state: read the mobile signal and cell info
- Bluetooth (scan and connect): find nearby Bluetooth devices on Android 12 and newer

## Build
Debian/Ubuntu:

    sudo apt install default-jdk aapt dalvik-exchange apksigner zipalign android-sdk-platform-23
    keytool -genkeypair -keystore release.jks -alias release -keyalg RSA -keysize 2048 -validity 10000
    KS=release.jks KS_PASS='your password' sh build.sh

The signed APK is written to `KaiNetScan.apk`. Keep your keystore private and backed up: updates must be signed with the same key.

## Credits and license
GPL-3.0-or-later (see `LICENSE`).
- Wi-Fi analyzer features and the MAC vendor list are ported from [WiFiAnalyzer](https://github.com/VREMSoftwareDevelopment/WiFiAnalyzer) by VREM Software Development (GPL-3.0).
- Mobile network page, event log and trip recording follow ideas from [NetManager](https://github.com/DottoXD/NetManager) by DottoXD (GPL-3.0). Map data (c) OpenStreetMap contributors.
- Tool selection and ideas follow [Vernet](https://github.com/osociety/vernet) (Apache-2.0, `LICENSE-Vernet-Apache-2.0`).
- Band tables and the Bluetooth company list come from [Android Network Survey](https://github.com/christianrowlands/android-network-survey) by Christian Rowlands (Apache-2.0, `LICENSE-NetworkSurvey-Apache-2.0`).
- Speed test uses Cloudflare's speed.cloudflare.com; public IP info uses ipwho.is.
