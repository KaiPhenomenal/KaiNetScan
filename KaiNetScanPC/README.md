# Kai NetScan for PC

Portable network toolbox for Windows. One file, nothing to install. Double-click `KaiNetScan.exe`; it opens the app in your browser. It opens in its own app window (uses Microsoft Edge or Chrome, which is already on Windows). Close the window to quit.

Tools: device scan (names, vendor, open ports, randomized-MAC detection, nicknames, CSV export), Wi-Fi analyzer (needs the `netsh` English-language output), speed test, ping graph, traceroute, port scanner, DNS, subnet calculator, Wake on LAN.

Runs only on 127.0.0.1 with a per-launch token. Speed test uses speed.cloudflare.com, public IP uses ipwho.is.

Build (needs Go 1.24): `GOOS=windows GOARCH=amd64 go build -ldflags "-s -w -H=windowsgui" -H=windowsgui -o KaiNetScan.exe .`

License: GPL-3.0 (includes the MAC vendor list from WiFiAnalyzer). Built with AI assistance.
