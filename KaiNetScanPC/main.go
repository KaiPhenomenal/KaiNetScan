// Kai NetScan for PC: a portable network toolbox. Single exe, no install.
// It runs a small web server on 127.0.0.1 and opens the UI in your browser.
package main

import (
	"bufio"
	"context"
	"crypto/rand"
	_ "embed"
	"encoding/hex"
	"encoding/json"
	"fmt"
	"net"
	"net/http"
	"os"
	"os/exec"
	"regexp"
	"runtime"
	"sort"
	"strconv"
	"strings"
	"sync"
	"sync/atomic"
	"time"
)

//go:embed web/index.html
var indexHTML string

//go:embed assets/oui.txt
var ouiTxt string

//go:embed assets/ports.txt
var portsTxt string

var (
	token     string
	listenTag string
	oui       = map[string]string{}
	portNames = map[int]string{}
)

func loadData() {
	for _, l := range strings.Split(ouiTxt, "\n") {
		i := strings.LastIndex(l, "|")
		if i > 0 {
			oui[strings.TrimSpace(l[i+1:])] = l[:i]
		}
	}
	for _, l := range strings.Split(portsTxt, "\n") {
		i := strings.Index(l, "|")
		if i > 0 {
			if p, err := strconv.Atoi(l[:i]); err == nil {
				portNames[p] = strings.TrimSpace(l[i+1:])
			}
		}
	}
}

// ---------- plumbing ----------

type stream struct {
	w  http.ResponseWriter
	f  http.Flusher
	mu sync.Mutex
}

func newStream(w http.ResponseWriter) *stream {
	w.Header().Set("Content-Type", "application/x-ndjson")
	w.Header().Set("Cache-Control", "no-store")
	f, _ := w.(http.Flusher)
	return &stream{w: w, f: f}
}

func (s *stream) send(v any) {
	s.mu.Lock()
	defer s.mu.Unlock()
	b, _ := json.Marshal(v)
	s.w.Write(append(b, '\n'))
	if s.f != nil {
		s.f.Flush()
	}
}

func writeJSON(w http.ResponseWriter, v any) {
	w.Header().Set("Content-Type", "application/json")
	w.Header().Set("Cache-Control", "no-store")
	json.NewEncoder(w).Encode(v)
}

var hostRe = regexp.MustCompile(`^[A-Za-z0-9][A-Za-z0-9.:\-]{0,253}$`)

func validHost(h string) bool { return hostRe.MatchString(h) }

func hostOK(r *http.Request) bool {
	return r.Host == listenTag || r.Host == "localhost:"+strings.Split(listenTag, ":")[1]
}

func guard(h http.HandlerFunc) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		if !hostOK(r) || r.Header.Get("X-Token") != token {
			http.Error(w, "forbidden", 403)
			return
		}
		h(w, r)
	}
}

// ---------- network helpers ----------

var rttRe = regexp.MustCompile(`(?i)time[=<]\s*([0-9.]+)\s*ms`)

func ping1(host string, timeoutMs int) (float64, bool) {
	ctx, cancel := context.WithTimeout(context.Background(), time.Duration(timeoutMs+2500)*time.Millisecond)
	defer cancel()
	var cmd *exec.Cmd
	if runtime.GOOS == "windows" {
		cmd = hide(exec.CommandContext(ctx, "ping", "-n", "1", "-w", strconv.Itoa(timeoutMs), host))
	} else {
		sec := (timeoutMs + 999) / 1000
		cmd = hide(exec.CommandContext(ctx, "ping", "-c", "1", "-W", strconv.Itoa(sec), host))
	}
	out, _ := cmd.CombinedOutput()
	m := rttRe.FindSubmatch(out)
	if m == nil {
		// Windows prints "time<1ms" which the regex catches; unreachable replies have no time=
		return 0, false
	}
	v, _ := strconv.ParseFloat(string(m[1]), 64)
	if strings.Contains(string(m[0]), "<") {
		v = 0.5
	}
	return v, true
}

type Iface struct {
	Name string `json:"name"`
	IP   string `json:"ip"`
	CIDR string `json:"cidr"`
}

func localIfaces() []Iface {
	var res []Iface
	ifs, _ := net.Interfaces()
	for _, it := range ifs {
		if it.Flags&net.FlagUp == 0 || it.Flags&net.FlagLoopback != 0 {
			continue
		}
		addrs, _ := it.Addrs()
		for _, a := range addrs {
			ipn, ok := a.(*net.IPNet)
			if !ok || ipn.IP.To4() == nil || ipn.IP.IsLinkLocalUnicast() {
				continue
			}
			ones, _ := ipn.Mask.Size()
			mask := ipn.Mask
			if ones < 22 {
				ones = 24
				mask = net.CIDRMask(24, 32)
			}
			netw := ipn.IP.To4().Mask(mask)
			res = append(res, Iface{it.Name, ipn.IP.String(), fmt.Sprintf("%s/%d", netw, ones)})
		}
	}
	return res
}

func ip2u(ip net.IP) uint32 {
	ip = ip.To4()
	return uint32(ip[0])<<24 | uint32(ip[1])<<16 | uint32(ip[2])<<8 | uint32(ip[3])
}
func u2ip(u uint32) net.IP { return net.IPv4(byte(u>>24), byte(u>>16), byte(u>>8), byte(u)) }

func hostsIn(cidr string) ([]string, *net.IPNet, error) {
	_, n, err := net.ParseCIDR(cidr)
	if err != nil || n.IP.To4() == nil {
		return nil, nil, fmt.Errorf("bad CIDR")
	}
	ones, bits := n.Mask.Size()
	if bits != 32 || ones < 22 {
		return nil, nil, fmt.Errorf("use a /22 to /30 network (max 1022 hosts)")
	}
	start := ip2u(n.IP)
	size := uint32(1) << uint(32-ones)
	var hs []string
	for i := uint32(1); i < size-1; i++ {
		hs = append(hs, u2ip(start+i).String())
	}
	return hs, n, nil
}

var arpRe = regexp.MustCompile(`(\d+\.\d+\.\d+\.\d+)\)?\s+(?:at\s+)?(?:\S+\s+\S+\s+)?([0-9a-fA-F]{2}(?:[-:][0-9a-fA-F]{2}){5})`)

func readARP() map[string]string {
	res := map[string]string{}
	var text string
	if runtime.GOOS == "linux" {
		if b, err := os.ReadFile("/proc/net/arp"); err == nil {
			text = string(b)
		}
	}
	if text == "" {
		out, _ := hide(exec.Command("arp", "-a")).Output()
		text = string(out)
	}
	for _, l := range strings.Split(text, "\n") {
		m := arpRe.FindStringSubmatch(l)
		if m == nil {
			continue
		}
		mac := strings.ToUpper(strings.ReplaceAll(m[2], "-", ":"))
		if mac == "00:00:00:00:00:00" || mac == "FF:FF:FF:FF:FF:FF" {
			continue
		}
		res[m[1]] = mac
	}
	return res
}

func isRandomMAC(mac string) bool {
	if len(mac) < 2 {
		return false
	}
	b, err := strconv.ParseUint(mac[:2], 16, 8)
	return err == nil && b&2 != 0
}

func vendorOf(mac string) string {
	if len(mac) < 8 || isRandomMAC(mac) {
		return ""
	}
	return oui[strings.ReplaceAll(mac[:8], ":", "")]
}

func scanPorts(ctx context.Context, host string, ports []int, timeout time.Duration, conc int, onOpen func(int), onTick func(int)) {
	sem := make(chan struct{}, conc)
	var wg sync.WaitGroup
	done := 0
	var mu sync.Mutex
	for _, p := range ports {
		if ctx.Err() != nil {
			break
		}
		wg.Add(1)
		sem <- struct{}{}
		go func(p int) {
			defer wg.Done()
			defer func() { <-sem }()
			c, err := net.DialTimeout("tcp", net.JoinHostPort(host, strconv.Itoa(p)), timeout)
			if err == nil {
				c.Close()
				if onOpen != nil {
					onOpen(p)
				}
			}
			if onTick != nil {
				mu.Lock()
				done++
				d := done
				mu.Unlock()
				onTick(d)
			}
		}(p)
	}
	wg.Wait()
}

var quickPorts = []int{21, 22, 23, 25, 53, 80, 110, 135, 139, 143, 443, 445, 515, 548, 554, 631, 993, 1883, 1900, 3306, 3389, 5000, 5357, 5900, 7547, 8000, 8008, 8080, 8443, 8888, 9100, 62078}

func kindOf(d map[string]any, open []int, me bool) string {
	has := func(p int) bool {
		for _, x := range open {
			if x == p {
				return true
			}
		}
		return false
	}
	host := strings.ToLower(fmt.Sprint(d["host"]))
	vendor := strings.ToLower(fmt.Sprint(d["vendor"]))
	switch {
	case me:
		return "This PC"
	case has(554) || strings.Contains(vendor, "hikvision") || strings.Contains(vendor, "dahua") || strings.Contains(vendor, "reolink"):
		return "IP camera (likely)"
	case has(9100) || has(631) || has(515):
		return "Printer"
	case has(62078) || strings.Contains(host, "iphone") || strings.Contains(host, "ipad"):
		return "Apple phone/tablet"
	case has(53) && (has(80) || has(443)):
		return "Router / gateway (likely)"
	case has(3389) || has(445) || has(135):
		return "Windows PC (likely)"
	case has(22):
		return "Linux / server / NAS (likely)"
	case strings.Contains(host, "android") || strings.Contains(host, "galaxy") || strings.Contains(host, "redmi") || strings.Contains(host, "xiaomi"):
		return "Android phone"
	case d["random"] == true && len(open) == 0:
		return "Phone/tablet (randomized MAC)"
	}
	return ""
}

func findings(open []int) []string {
	var f []string
	for _, p := range open {
		switch p {
		case 23:
			f = append(f, "Telnet is open (unencrypted remote login)")
		case 21:
			f = append(f, "FTP is open (unencrypted file transfer)")
		case 445, 139:
			f = append(f, "File sharing (SMB) is reachable on the LAN")
		case 3389:
			f = append(f, "Remote Desktop is open")
		case 5900:
			f = append(f, "VNC remote screen is open")
		case 554:
			f = append(f, "RTSP video stream (camera) is open")
		case 7547:
			f = append(f, "TR-069 router management port is open")
		}
	}
	return f
}

// ---------- handlers ----------

func infoH(w http.ResponseWriter, r *http.Request) {
	h, _ := os.Hostname()
	writeJSON(w, map[string]any{"hostname": h, "os": runtime.GOOS, "ifaces": localIfaces()})
}

func scanH(w http.ResponseWriter, r *http.Request) {
	q := r.URL.Query()
	hosts, ipn, err := hostsIn(q.Get("cidr"))
	s := newStream(w)
	if err != nil {
		s.send(map[string]any{"type": "error", "msg": err.Error()})
		return
	}
	deep := q.Get("ports") != "0"
	ctx := r.Context()
	me := map[string]bool{}
	for _, i := range localIfaces() {
		me[i.IP] = true
	}
	total := len(hosts)
	alive := map[string]bool{}
	rtts := map[string]float64{}
	var mu sync.Mutex
	done := 0
	sem := make(chan struct{}, 96)
	var wg sync.WaitGroup
	for _, h := range hosts {
		if ctx.Err() != nil {
			return
		}
		wg.Add(1)
		sem <- struct{}{}
		go func(h string) {
			defer wg.Done()
			defer func() { <-sem }()
			ok := false
			var rtt float64
			if v, o := ping1(h, 700); o {
				ok, rtt = true, v
			} else if c, err := net.DialTimeout("tcp", h+":80", 300*time.Millisecond); err == nil {
				c.Close()
				ok = true
			} else if strings.Contains(err.Error(), "refused") {
				ok = true
			}
			mu.Lock()
			if ok {
				alive[h] = true
				rtts[h] = rtt
			}
			done++
			d := done
			mu.Unlock()
			if d%6 == 0 || d == total {
				s.send(map[string]any{"type": "progress", "done": d, "total": total})
			}
		}(h)
	}
	wg.Wait()
	macs := readARP()
	bcast := u2ip(ip2u(ipn.IP) | ^ip2u(net.IP(ipn.Mask))).String()
	for ip := range macs {
		if p := net.ParseIP(ip); p != nil && ipn.Contains(p) && ip != bcast && ip != ipn.IP.String() {
			alive[ip] = true
		}
	}
	for ip := range me {
		if p := net.ParseIP(ip); p != nil && ipn.Contains(p) {
			alive[ip] = true
		}
	}
	var ips []string
	for ip := range alive {
		ips = append(ips, ip)
	}
	sort.Slice(ips, func(a, b int) bool { return ip2u(net.ParseIP(ips[a])) < ip2u(net.ParseIP(ips[b])) })
	s.send(map[string]any{"type": "found", "count": len(ips)})
	sem2 := make(chan struct{}, 24)
	var wg2 sync.WaitGroup
	for _, ip := range ips {
		wg2.Add(1)
		sem2 <- struct{}{}
		go func(ip string) {
			defer wg2.Done()
			defer func() { <-sem2 }()
			mac := macs[ip]
			d := map[string]any{"type": "device", "ip": ip, "mac": mac, "random": isRandomMAC(mac), "vendor": vendorOf(mac), "rtt": rtts[ip], "me": me[ip]}
			rc, cancel := context.WithTimeout(ctx, 1200*time.Millisecond)
			if names, err := net.DefaultResolver.LookupAddr(rc, ip); err == nil && len(names) > 0 {
				d["host"] = strings.TrimSuffix(names[0], ".")
			}
			cancel()
			var open []int
			if deep {
				var pm sync.Mutex
				scanPorts(ctx, ip, quickPorts, 450*time.Millisecond, 40, func(p int) { pm.Lock(); open = append(open, p); pm.Unlock() }, nil)
				sort.Ints(open)
			}
			var pl []map[string]any
			for _, p := range open {
				pl = append(pl, map[string]any{"port": p, "name": portNames[p]})
			}
			d["ports"] = pl
			d["kind"] = kindOf(d, open, me[ip])
			d["findings"] = findings(open)
			s.send(d)
		}(ip)
	}
	wg2.Wait()
	s.send(map[string]any{"type": "done"})
}

func ping1H(w http.ResponseWriter, r *http.Request) {
	h := r.URL.Query().Get("host")
	if !validHost(h) {
		writeJSON(w, map[string]any{"error": "bad host"})
		return
	}
	ms, ok := ping1(h, 1500)
	writeJSON(w, map[string]any{"ok": ok, "ms": ms})
}

func traceH(w http.ResponseWriter, r *http.Request) {
	h := r.URL.Query().Get("host")
	s := newStream(w)
	if !validHost(h) {
		s.send(map[string]any{"line": "Bad host name"})
		return
	}
	var cmd *exec.Cmd
	if runtime.GOOS == "windows" {
		cmd = hide(exec.CommandContext(r.Context(), "tracert", "-d", "-h", "24", "-w", "900", h))
	} else {
		cmd = hide(exec.CommandContext(r.Context(), "traceroute", "-n", "-m", "24", "-w", "1", h))
	}
	out, err := cmd.StdoutPipe()
	if err != nil || cmd.Start() != nil {
		s.send(map[string]any{"line": "Could not start the traceroute command."})
		return
	}
	sc := bufio.NewScanner(out)
	for sc.Scan() {
		if t := strings.TrimRight(sc.Text(), "\r "); t != "" {
			s.send(map[string]any{"line": t})
		}
	}
	cmd.Wait()
	s.send(map[string]any{"done": true})
}

func portsH(w http.ResponseWriter, r *http.Request) {
	q := r.URL.Query()
	h := q.Get("host")
	s := newStream(w)
	if !validHost(h) {
		s.send(map[string]any{"error": "bad host"})
		return
	}
	var ports []int
	mode := q.Get("range")
	switch {
	case mode == "common":
		for p := range portNames {
			if p <= 10000 && (p < 1100 || p > 1700) {
				ports = append(ports, p)
			}
		}
		for _, p := range quickPorts {
			if _, ok := portNames[p]; !ok {
				ports = append(ports, p)
			}
		}
		sort.Ints(ports)
	default:
		a, b := 1, 1024
		if parts := strings.SplitN(mode, "-", 2); len(parts) == 2 {
			a, _ = strconv.Atoi(parts[0])
			b, _ = strconv.Atoi(parts[1])
		}
		if a < 1 || b > 65535 || a > b {
			s.send(map[string]any{"error": "range must be within 1-65535"})
			return
		}
		for p := a; p <= b; p++ {
			ports = append(ports, p)
		}
	}
	total := len(ports)
	scanPorts(r.Context(), h, ports, 600*time.Millisecond, 300,
		func(p int) { s.send(map[string]any{"port": p, "name": portNames[p]}) },
		func(d int) {
			if d%50 == 0 || d == total {
				s.send(map[string]any{"done": d, "total": total})
			}
		})
	s.send(map[string]any{"finished": true})
}

func dnsH(w http.ResponseWriter, r *http.Request) {
	name := r.URL.Query().Get("name")
	typ := strings.ToUpper(r.URL.Query().Get("type"))
	if !validHost(name) {
		writeJSON(w, map[string]any{"error": "bad name"})
		return
	}
	ctx, cancel := context.WithTimeout(r.Context(), 5*time.Second)
	defer cancel()
	res := net.DefaultResolver
	var out []string
	var err error
	switch typ {
	case "A", "AAAA":
		var ips []string
		ips, err = res.LookupHost(ctx, name)
		for _, ip := range ips {
			if (typ == "A") == (net.ParseIP(ip).To4() != nil) {
				out = append(out, ip)
			}
		}
	case "MX":
		var mx []*net.MX
		mx, err = res.LookupMX(ctx, name)
		for _, m := range mx {
			out = append(out, fmt.Sprintf("%d  %s", m.Pref, m.Host))
		}
	case "NS":
		var ns []*net.NS
		ns, err = res.LookupNS(ctx, name)
		for _, n := range ns {
			out = append(out, n.Host)
		}
	case "TXT":
		out, err = res.LookupTXT(ctx, name)
	case "CNAME":
		var c string
		c, err = res.LookupCNAME(ctx, name)
		out = []string{c}
	case "PTR":
		out, err = res.LookupAddr(ctx, name)
	default:
		err = fmt.Errorf("unsupported type")
	}
	if err != nil && len(out) == 0 {
		writeJSON(w, map[string]any{"error": err.Error()})
		return
	}
	writeJSON(w, map[string]any{"records": out})
}

func wolH(w http.ResponseWriter, r *http.Request) {
	var body struct{ MAC string }
	json.NewDecoder(r.Body).Decode(&body)
	m := strings.NewReplacer(":", "", "-", "", ".", "", " ", "").Replace(body.MAC)
	hw, err := hex.DecodeString(m)
	if err != nil || len(hw) != 6 {
		writeJSON(w, map[string]any{"error": "MAC must be 6 bytes, like AA:BB:CC:DD:EE:FF"})
		return
	}
	pkt := make([]byte, 0, 102)
	for i := 0; i < 6; i++ {
		pkt = append(pkt, 0xFF)
	}
	for i := 0; i < 16; i++ {
		pkt = append(pkt, hw...)
	}
	targets := []string{"255.255.255.255:9"}
	for _, i := range localIfaces() {
		if _, n, err := net.ParseCIDR(i.CIDR); err == nil {
			b := u2ip(ip2u(n.IP) | ^ip2u(net.IP(n.Mask)))
			targets = append(targets, b.String()+":9")
		}
	}
	sent := 0
	for _, t := range targets {
		if c, err := net.Dial("udp", t); err == nil {
			if _, err := c.Write(pkt); err == nil {
				sent++
			}
			c.Close()
		}
	}
	writeJSON(w, map[string]any{"sent": sent})
}

var (
	ssidRe = regexp.MustCompile(`^SSID\s+\d+\s*:\s*(.*)$`)
)

func wifiH(w http.ResponseWriter, r *http.Request) {
	if runtime.GOOS != "windows" {
		writeJSON(w, map[string]any{"error": "Wi-Fi scanning is only available on Windows."})
		return
	}
	ctx, cancel := context.WithTimeout(r.Context(), 20*time.Second)
	defer cancel()
	out, err := hide(exec.CommandContext(ctx, "netsh", "wlan", "show", "networks", "mode=bssid")).CombinedOutput()
	if err != nil && len(out) == 0 {
		writeJSON(w, map[string]any{"error": "netsh failed: " + err.Error()})
		return
	}
	var list []map[string]any
	var ssid, auth, enc string
	var cur map[string]any
	for _, line := range strings.Split(string(out), "\n") {
		line = strings.TrimRight(line, "\r")
		t := strings.TrimSpace(line)
		if m := ssidRe.FindStringSubmatch(t); m != nil {
			ssid, auth, enc, cur = m[1], "", "", nil
			continue
		}
		i := strings.Index(t, ":")
		if i < 0 {
			continue
		}
		k, v := strings.TrimSpace(t[:i]), strings.TrimSpace(t[i+1:])
		switch {
		case strings.HasPrefix(k, "Authentication"):
			auth = v
		case strings.HasPrefix(k, "Encryption"):
			enc = v
		case strings.HasPrefix(k, "BSSID"):
			cur = map[string]any{"ssid": ssid, "auth": auth, "enc": enc, "bssid": strings.ToUpper(v)}
			list = append(list, cur)
		case cur != nil && strings.HasPrefix(k, "Signal"):
			n, _ := strconv.Atoi(strings.TrimSuffix(v, "%"))
			cur["signal"] = n
		case cur != nil && strings.HasPrefix(k, "Radio"):
			cur["radio"] = v
		case cur != nil && strings.HasPrefix(k, "Band"):
			cur["band"] = v
		case cur != nil && strings.HasPrefix(k, "Channel"):
			n, _ := strconv.Atoi(v)
			cur["channel"] = n
			if _, ok := cur["band"]; !ok {
				if n <= 14 {
					cur["band"] = "2.4 GHz"
				} else {
					cur["band"] = "5 GHz"
				}
			}
		}
	}
	for _, n := range list {
		n["vendor"] = vendorOf(fmt.Sprint(n["bssid"]))
	}
	writeJSON(w, map[string]any{"networks": list})
}

// appWindow opens the UI in a standalone app-style window (Edge or Chrome in --app mode,
// no tabs or address bar). It returns the process so main can exit when the window closes.
func appWindow(url string) *exec.Cmd {
	if runtime.GOOS == "windows" {
		var cands []string
		for _, base := range []string{os.Getenv("ProgramFiles(x86)"), os.Getenv("ProgramFiles"), os.Getenv("LOCALAPPDATA")} {
			if base == "" {
				continue
			}
			cands = append(cands,
				base+`\Microsoft\Edge\Application\msedge.exe`,
				base+`\Google\Chrome\Application\chrome.exe`,
				base+`\BraveSoftware\Brave-Browser\Application\brave.exe`)
		}
		profile := os.TempDir() + `\KaiNetScan-window`
		for _, c := range cands {
			if _, err := os.Stat(c); err != nil {
				continue
			}
			cmd := exec.Command(c, "--app="+url, "--user-data-dir="+profile, "--window-size=1320,860", "--no-first-run", "--no-default-browser-check", "--disable-extensions")
			if cmd.Start() == nil {
				return cmd
			}
		}
		exec.Command("rundll32", "url.dll,FileProtocolHandler", url).Start()
		return nil
	}
	var cmd *exec.Cmd
	if runtime.GOOS == "darwin" {
		cmd = exec.Command("open", url)
	} else {
		cmd = exec.Command("xdg-open", url)
	}
	cmd.Start()
	return nil
}

var lastBeat int64

func main() {
	loadData()
	tb := make([]byte, 16)
	rand.Read(tb)
	token = hex.EncodeToString(tb)

	ln, err := net.Listen("tcp", "127.0.0.1:0")
	if err != nil {
		fmt.Println("Could not start:", err)
		os.Exit(1)
	}
	listenTag = ln.Addr().String()

	mux := http.NewServeMux()
	mux.HandleFunc("/", func(w http.ResponseWriter, r *http.Request) {
		if r.URL.Path != "/" || !hostOK(r) {
			http.NotFound(w, r)
			return
		}
		w.Header().Set("Content-Type", "text/html; charset=utf-8")
		w.Header().Set("Cache-Control", "no-store")
		w.Header().Set("X-Frame-Options", "DENY")
		fmt.Fprint(w, strings.Replace(indexHTML, "__TOKEN__", token, 1))
	})
	mux.HandleFunc("/api/hb", guard(func(w http.ResponseWriter, r *http.Request) {
		atomic.StoreInt64(&lastBeat, time.Now().Unix())
		w.Write([]byte("ok"))
	}))
	mux.HandleFunc("/api/info", guard(infoH))
	mux.HandleFunc("/api/scan", guard(scanH))
	mux.HandleFunc("/api/ping", guard(ping1H))
	mux.HandleFunc("/api/trace", guard(traceH))
	mux.HandleFunc("/api/ports", guard(portsH))
	mux.HandleFunc("/api/dns", guard(dnsH))
	mux.HandleFunc("/api/wol", guard(wolH))
	mux.HandleFunc("/api/wifi", guard(wifiH))

	url := "http://" + listenTag + "/"
	fmt.Println("Kai NetScan is running at", url)
	if len(os.Args) < 2 || os.Args[1] != "--no-window" {
		go func() {
			time.Sleep(300 * time.Millisecond)
			start := time.Now()
			cmd := appWindow(url)
			if cmd != nil {
				cmd.Wait()
				// If the window process lived a while, the user closed the app: quit.
				if time.Since(start) > 4*time.Second {
					os.Exit(0)
				}
			}
		}()
		// Fallback: quit when the page stops sending heartbeats.
		go func() {
			for {
				time.Sleep(5 * time.Second)
				lb := atomic.LoadInt64(&lastBeat)
				if lb != 0 && time.Now().Unix()-lb > 150 {
					os.Exit(0)
				}
			}
		}()
	}
	http.Serve(ln, mux)
}
