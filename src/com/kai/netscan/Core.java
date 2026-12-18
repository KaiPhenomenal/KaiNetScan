package com.kai.netscan;
import android.content.*;
import android.net.*;
import android.net.wifi.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.net.*;
import java.util.*;

abstract class Page {
  final Main m=Main.I; final String title; final ScrollView sv; final LinearLayout col;
  boolean inited,dead;
  Page(String t){
    title=t; sv=new ScrollView(m); sv.setBackgroundColor(Main.BG); sv.setFillViewport(true);
    col=new LinearLayout(m); col.setOrientation(LinearLayout.VERTICAL); col.setPadding(m.dp(16),m.dp(8),m.dp(16),m.dp(24)); sv.addView(col);
  }
  void init(){} void open(){} void close(){} void perm(){}
  void add(View v){ col.addView(v,m.lp(-1,-2,12)); }
  void ui(final Runnable r){ m.h.post(new Runnable(){ public void run(){ if(!dead)r.run(); }}); }
}

class Flow extends ViewGroup {
  final int gap=Main.I.dp(8);
  Flow(Context c){ super(c); }
  protected void onMeasure(int wm,int hm){
    int w=MeasureSpec.getSize(wm),x=0,y=0,lh=0;
    for(int i=0;i<getChildCount();i++){ View v=getChildAt(i); if(v.getVisibility()==GONE)continue;
      v.measure(MeasureSpec.makeMeasureSpec(w,MeasureSpec.AT_MOST),MeasureSpec.UNSPECIFIED);
      int cw=v.getMeasuredWidth(),ch=v.getMeasuredHeight();
      if(x>0&&x+cw>w){ x=0; y+=lh+gap; lh=0; } x+=cw+gap; lh=Math.max(lh,ch); }
    setMeasuredDimension(w,y+lh);
  }
  protected void onLayout(boolean c,int l,int t,int r,int b){
    int w=r-l,x=0,y=0,lh=0;
    for(int i=0;i<getChildCount();i++){ View v=getChildAt(i); if(v.getVisibility()==GONE)continue;
      int cw=v.getMeasuredWidth(),ch=v.getMeasuredHeight();
      if(x>0&&x+cw>w){ x=0; y+=lh+gap; lh=0; } v.layout(x,y,x+cw,y+ch); x+=cw+gap; lh=Math.max(lh,ch); }
  }
}

class Dev {
  String ip,host="",mac,vendor="",ping=""; List<Integer> ports=new ArrayList<Integer>(); boolean me,gw;
  int octet(){ try{ return Integer.parseInt(ip.substring(ip.lastIndexOf('.')+1)); }catch(Exception e){ return 0; } }
  String kind(){
    String v=vendor.toLowerCase(Locale.US), h=host.toLowerCase(Locale.US);
    if(me)return "This device"; if(gw)return "Router/Gateway";
    if(ports.contains(9100))return "Printer";
    if(ports.contains(554)||ports.contains(8554)||ports.contains(37777))return "Camera / recorder";
    if(h.contains("iphone")||h.contains("ipad")||h.contains("macbook")||h.contains("imac")||ports.contains(62078)||v.contains("apple"))return "Apple device";
    for(String k:new String[]{"android","galaxy","redmi","xiaomi","pixel","oneplus","oppo","vivo","realme","huawei","poco","honor"})if(h.contains(k))return "Android phone";
    if(h.startsWith("desktop-")||h.startsWith("laptop-")||ports.contains(3389)||ports.contains(445)||ports.contains(139))return "Computer";
    if(ports.contains(5555))return "Android device";
    if(v.contains("randomized"))return "Randomized MAC device";
    if(vendor.length()==0&&ports.isEmpty()&&host.length()==0)return "Randomized MAC (likely)";
    return "Generic device";
  }
  boolean randomized(){ return kind().startsWith("Randomized"); }
  String name(){ String n=Store.nick(this); if(n.length()>0)return n; return host.length()>0?host:kind(); }
  String badge(){ String k=kind(); return me?"ME":gw?"R":k.startsWith("Printer")?"PR":k.startsWith("Camera")?"CAM":k.startsWith("Computer")?"PC":k.startsWith("Apple")?"A":k.startsWith("Android")?"AND":k.startsWith("Randomized")?"RM":"?"; }
}

class Risk {
  final int port,sev; final String name,tip;
  Risk(int p,String n,int s,String t){ port=p; name=n; sev=s; tip=t; }
  static final Risk[] ALL={
    new Risk(23,"Telnet",2,"Telnet sends everything unencrypted. Turn it off or use SSH."),
    new Risk(5555,"Android Debug Bridge",2,"ADB open over the network lets anyone on Wi-Fi control the device. Turn off wireless debugging."),
    new Risk(21,"FTP",1,"FTP is unencrypted. Prefer SFTP, or turn it off."),
    new Risk(69,"TFTP",1,"TFTP has no login. Turn it off if you don't need it."),
    new Risk(139,"NetBIOS",1,"Old Windows file sharing. Disable it if unused."),
    new Risk(445,"SMB file sharing",1,"Make sure shares need a password and SMBv1 is off."),
    new Risk(3389,"Remote Desktop",1,"Use a strong password and don't expose it to the internet."),
    new Risk(5900,"VNC",1,"Remote screen access. Needs a strong password."),
    new Risk(3306,"MySQL",1,"Databases shouldn't be reachable from the whole network."),
    new Risk(5432,"PostgreSQL",1,"Databases shouldn't be reachable from the whole network."),
    new Risk(6379,"Redis",1,"Redis often has no password. Limit it to localhost."),
    new Risk(27017,"MongoDB",1,"Databases shouldn't be reachable from the whole network."),
    new Risk(161,"SNMP",0,"SNMP can leak device info. Change default community strings."),
    new Risk(80,"HTTP (unencrypted)",0,"Admin page without HTTPS. Avoid logging in on it over public networks.")};
  static List<Risk> of(List<Integer> ports){ List<Risk> r=new ArrayList<Risk>(); for(Risk k:ALL)if(ports.contains(k.port))r.add(k); return r; }
}

class Oui {
  static Map<String,String> map;
  static synchronized String vendor(String mac){
    if(mac==null)return "";
    String k=mac.replace(":","").replace("-","").toUpperCase(Locale.US); if(k.length()<6)return "";
    int b=Integer.parseInt(k.substring(1,2),16);
    if((b&2)!=0)return "Private (randomized) address";
    if(map==null){ map=new HashMap<String,String>();
      try{ BufferedReader r=new BufferedReader(new InputStreamReader(Main.I.getAssets().open("oui.txt"),"UTF-8")); String l;
        while((l=r.readLine())!=null){ int i=l.indexOf('|'); if(i<0)continue; for(int j=i+1;j+6<=l.length();j+=6)map.put(l.substring(j,j+6),l.substring(0,i)); }
        r.close(); }catch(IOException e){} }
    String v=map.get(k.substring(0,6)); return v==null?"":v;
  }
}

class Ports {
  static Map<Integer,String> names;
  static synchronized String name(int p){
    if(names==null){ names=new HashMap<Integer,String>();
      try{ BufferedReader r=new BufferedReader(new InputStreamReader(Main.I.getAssets().open("ports.txt"),"UTF-8")); String l;
        while((l=r.readLine())!=null){ int i=l.indexOf('|'); if(i>0)try{ names.put(Integer.parseInt(l.substring(0,i)),l.substring(i+1)); }catch(Exception e){} }
        r.close(); }catch(IOException e){} }
    String n=names.get(p); return n==null?"Unknown service":n;
  }
  static final int[] TOP={20,21,22,23,25,53,67,69,80,81,88,110,111,119,123,135,137,139,143,161,179,389,427,443,445,465,497,500,515,543,544,548,554,587,631,636,873,990,993,995,1025,1080,1194,1433,1521,1701,1723,1883,1900,2049,2082,2083,2222,2375,3000,3128,3306,3389,3478,4443,4444,5000,5001,5060,5222,5357,5432,5555,5631,5900,5985,6000,6379,6667,7070,8000,8008,8080,8081,8443,8554,8883,8888,9000,9090,9100,9200,10000,27017,32400,37777,49152,62078};
}

class Store {
  static SharedPreferences p(){ return Main.I.getSharedPreferences("s",0); }
  static int geti(String k,int d){ try{ return Integer.parseInt(p().getString(k,""+d).trim()); }catch(Exception e){ return d; } }
  static int first(){ return Math.max(1,Math.min(254,geti("first",1))); }
  static int last(){ return Math.max(first(),Math.min(254,geti("last",254))); }
  static int timeout(){ return Math.max(50,Math.min(5000,geti("timeout",500))); }
  static int pings(){ return Math.max(1,Math.min(30,geti("pings",5))); }
  static boolean auto(){ return p().getBoolean("auto",false); }
  static String custom(){ return p().getString("custom",""); }
  static void put(String k,String v){ p().edit().putString(k,v).apply(); }
  static List<Dev> scan=new ArrayList<Dev>(); static long scanAt;

  static List<String[]> list(String k){
    List<String[]> out=new ArrayList<String[]>();
    for(String l:p().getString(k,"").split("\n")){ if(l.trim().length()==0)continue; String[] a=l.split("\\|",2); out.add(new String[]{a[0],a.length>1?a[1]:""}); }
    return out;
  }
  static void saveList(String k,List<String[]> l){ StringBuilder s=new StringBuilder(); for(String[] a:l)s.append(a[0]).append('|').append(a[1]).append('\n'); put(k,s.toString()); }
  static String key(Dev d){ return d.mac!=null&&d.mac.length()>0?d.mac:d.ip; }
  static boolean trusted(Dev d){ for(String[] a:list("trusted"))if(a[0].equals(key(d)))return true; return false; }
  static void trust(Dev d,boolean on){
    List<String[]> l=list("trusted"); for(int i=l.size()-1;i>=0;i--)if(l.get(i)[0].equals(key(d)))l.remove(i);
    if(on)l.add(new String[]{key(d),d.name()}); saveList("trusted",l);
  }
  static float down(){ return p().getFloat("dl",-1); }
  static Map<String,String> nickMap;
  static synchronized Map<String,String> nicks(){ if(nickMap==null){ nickMap=new HashMap<String,String>(); for(String[] a:list("nick"))nickMap.put(a[0],a[1]); } return nickMap; }
  static String nick(Dev d){ String n=nicks().get(key(d)); if(n==null&&d.ip!=null)n=nicks().get(d.ip); return n==null?"":n; }
  static synchronized void setNick(Dev d,String n){
    nicks(); n=n.trim().replace("|","/").replace("\n"," "); if(n.length()==0){ nickMap.remove(key(d)); if(d.ip!=null)nickMap.remove(d.ip); } else nickMap.put(key(d),n);
    List<String[]> l=new ArrayList<String[]>(); for(Map.Entry<String,String> e:nickMap.entrySet())l.add(new String[]{e.getKey(),e.getValue()}); saveList("nick",l);
  }
}

class Net {
  static class Info { String ssid="",bssid="",ip="",gw="",mask=""; int rssi,link; boolean on; }
  static String ip(int v){ return (v&255)+"."+((v>>8)&255)+"."+((v>>16)&255)+"."+((v>>24)&255); }
  static WifiManager wm(){ return (WifiManager)Main.I.getApplicationContext().getSystemService(Context.WIFI_SERVICE); }
  static Info info(){
    Info i=new Info();
    try{
      WifiManager wm=wm(); WifiInfo w=wm.getConnectionInfo(); if(w==null)return i;
      String ipv=w.getIpAddress()==0?wifiIp():ip(w.getIpAddress());
      if(ipv==null)return i;
      i.on=true; i.ip=ipv;
      String s=w.getSSID(); if(s!=null&&!s.contains("unknown ssid"))i.ssid=s.replace("\"","");
      String b=w.getBSSID(); if(b!=null&&!b.equals("02:00:00:00:00:00"))i.bssid=b;
      DhcpInfo di=wm.getDhcpInfo(); if(di!=null){ if(di.gateway!=0)i.gw=ip(di.gateway); if(di.netmask!=0)i.mask=ip(di.netmask); }
      i.rssi=w.getRssi(); i.link=w.getLinkSpeed();
    }catch(Exception e){}
    return i;
  }
  static String wifiIp(){
    ConnectivityManager cm=(ConnectivityManager)Main.I.getSystemService(Context.CONNECTIVITY_SERVICE);
    for(Network n:cm.getAllNetworks()){
      NetworkCapabilities c=cm.getNetworkCapabilities(n);
      if(c==null||!c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)||c.hasTransport(NetworkCapabilities.TRANSPORT_VPN))continue;
      LinkProperties lp=cm.getLinkProperties(n); if(lp==null)continue;
      for(LinkAddress a:lp.getLinkAddresses())if(a.getAddress() instanceof Inet4Address)return a.getAddress().getHostAddress();
    }
    return null;
  }
  static int prefix(String mask){ int n=0; for(String o:mask.split("\\."))try{ n+=Integer.bitCount(Integer.parseInt(o)); }catch(Exception e){} return n; }
  static String base(){
    String c=Store.custom().trim(); String[] p=c.split("\\.");
    if(p.length>=3&&c.matches("[0-9.]+"))return p[0]+"."+p[1]+"."+p[2]+".";
    Info i=info(); if(!i.on)return null; return i.ip.substring(0,i.ip.lastIndexOf('.')+1);
  }
  static double ping(String host,int sec){
    try{
      java.lang.Process pr=new ProcessBuilder("/system/bin/ping","-c","1","-W",""+sec,host).redirectErrorStream(true).start();
      BufferedReader r=new BufferedReader(new InputStreamReader(pr.getInputStream())); String l; double ms=-1;
      while((l=r.readLine())!=null){ int k=l.indexOf("time="); if(k>=0){ String s=l.substring(k+5).trim(); int e=s.indexOf(' '); if(e>0)s=s.substring(0,e); try{ ms=Double.parseDouble(s); }catch(Exception x){} } }
      r.close(); pr.waitFor(); return ms;
    }catch(Exception e){ return -1; }
  }
  static int tcp(String ip,int port,int to){
    Socket s=new Socket();
    try{ s.connect(new InetSocketAddress(ip,port),to); return 1; }
    catch(ConnectException e){ String m=String.valueOf(e.getMessage()); return m.contains("ECONNREFUSED")||m.contains("refused")?0:-1; }
    catch(Exception e){ return -1; }
    finally{ try{ s.close(); }catch(Exception e){} }
  }
  static final int[] FULL={21,22,23,53,80,139,161,443,445,554,1935,3306,3389,5555,5900,8000,8080,8554,8899,9100,10554,34567,37777,62078};
  static final int[] QUICK={80,443,445,22,8080,62078};
  static boolean quick(int p){ for(int q:QUICK)if(q==p)return true; return false; }
  static Dev probe(String ip,String me,String gw,int to){
    boolean isMe=ip.equals(me); double ms=isMe?0:ping(ip,1); boolean pingOk=isMe||ms>=0, alive=pingOk;
    List<Integer> open=new ArrayList<Integer>();
    int[] list=alive?FULL:QUICK;
    for(int p:list){ int r=tcp(ip,p,alive&&list==FULL?to:Math.min(to,300)); if(r==1){ open.add(p); alive=true; } else if(r==0)alive=true; }
    if(!alive)return null;
    if(!pingOk)for(int p:FULL)if(!quick(p)&&tcp(ip,p,to)==1)open.add(p);
    Dev d=new Dev(); d.ip=ip; d.me=isMe; d.gw=ip.equals(gw); d.ports=open; Collections.sort(open);
    if(ms>0)d.ping=String.format(Locale.US,"%.1f ms",ms);
    try{ String n=InetAddress.getByName(ip).getCanonicalHostName(); if(!n.equals(ip))d.host=n; }catch(Exception e){}
    if(d.host.length()==0&&!isMe){ String n=mdns(ip); if(n!=null)d.host=n; }
    if(!isMe){ String[] nb=nbns(ip); if(nb!=null){ if(d.host.length()==0&&nb[0]!=null)d.host=nb[0]; if(nb[1]!=null){ d.mac=nb[1]; d.vendor=Oui.vendor(nb[1]); } } }
    return d;
  }
  static String dnsName(byte[] b,int pos){
    StringBuilder s=new StringBuilder(); int guard=0;
    while(pos<b.length&&guard++<40){ int l=b[pos]&255; if(l==0)break;
      if((l&0xC0)==0xC0){ pos=((l&0x3F)<<8)|(b[pos+1]&255); continue; }
      if(s.length()>0)s.append('.'); s.append(new String(b,pos+1,Math.min(l,b.length-pos-1))); pos+=l+1; }
    return s.toString();
  }
  static int skipName(byte[] b,int pos){ while(pos<b.length){ int l=b[pos]&255; if(l==0)return pos+1; if((l&0xC0)==0xC0)return pos+2; pos+=l+1; } return pos; }
  static String mdns(String ip){
    DatagramSocket s=null;
    try{
      String[] o=ip.split("\\."); ByteArrayOutputStream q=new ByteArrayOutputStream();
      q.write(new byte[]{0,0,0,0,0,1,0,0,0,0,0,0});
      for(int i=3;i>=0;i--){ q.write(o[i].length()); q.write(o[i].getBytes()); }
      q.write(7); q.write("in-addr".getBytes()); q.write(4); q.write("arpa".getBytes()); q.write(0); q.write(new byte[]{0,12,(byte)0x80,1});
      byte[] data=q.toByteArray(); s=new DatagramSocket(); s.setSoTimeout(450);
      s.send(new DatagramPacket(data,data.length,InetAddress.getByName(ip),5353));
      byte[] buf=new byte[1500]; DatagramPacket r=new DatagramPacket(buf,buf.length); s.receive(r);
      byte[] b=Arrays.copyOf(buf,r.getLength()); int an=((b[6]&255)<<8)|(b[7]&255); if(an==0)return null;
      int pos=12; int qd=((b[4]&255)<<8)|(b[5]&255); for(int i=0;i<qd;i++)pos=skipName(b,pos)+4;
      pos=skipName(b,pos); int type=((b[pos]&255)<<8)|(b[pos+1]&255); pos+=10;
      if(type!=12)return null; String n=dnsName(b,pos); return n.length()>0?n.replaceAll("\\.local$",""):null;
    }catch(Exception e){ return null; }
    finally{ if(s!=null)s.close(); }
  }
  static String[] nbns(String ip){
    DatagramSocket s=null;
    try{
      ByteArrayOutputStream q=new ByteArrayOutputStream(); q.write(new byte[]{0x13,0x37,0,0,0,1,0,0,0,0,0,0}); q.write(0x20);
      q.write("CKAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA".getBytes()); q.write(0); q.write(new byte[]{0,0x21,0,1});
      byte[] data=q.toByteArray(); s=new DatagramSocket(); s.setSoTimeout(350);
      s.send(new DatagramPacket(data,data.length,InetAddress.getByName(ip),137));
      byte[] buf=new byte[1024]; DatagramPacket r=new DatagramPacket(buf,buf.length); s.receive(r);
      byte[] b=Arrays.copyOf(buf,r.getLength()); int pos=skipName(b,12)+10; int n=b[pos]&255; pos++;
      String name=null; for(int i=0;i<n;i++){ int at=pos+i*18; if(name==null&&(b[at+15]&255)==0)name=new String(b,at,15).trim(); }
      pos+=n*18; String mac=null;
      if(pos+6<=b.length){ StringBuilder m=new StringBuilder(); for(int i=0;i<6;i++){ if(i>0)m.append(':'); m.append(String.format("%02x",b[pos+i]&255)); } if(!m.toString().equals("00:00:00:00:00:00"))mac=m.toString(); }
      return new String[]{name,mac};
    }catch(Exception e){ return null; }
    finally{ if(s!=null)s.close(); }
  }
  static Map<String,String> arp(){
    Map<String,String> m=new HashMap<String,String>();
    try{ BufferedReader r=new BufferedReader(new FileReader("/proc/net/arp")); String l; r.readLine();
      while((l=r.readLine())!=null){ String[] a=l.trim().split("\\s+"); if(a.length>=4&&a[3].matches("([0-9a-f]{2}:){5}[0-9a-f]{2}")&&!a[3].equals("00:00:00:00:00:00"))m.put(a[0],a[3]); }
      r.close(); }catch(Exception e){}
    if(m.isEmpty())try{
      java.lang.Process pr=new ProcessBuilder("ip","neigh").redirectErrorStream(true).start();
      BufferedReader r=new BufferedReader(new InputStreamReader(pr.getInputStream())); String l;
      while((l=r.readLine())!=null){ String[] a=l.split("\\s+"); for(int i=0;i<a.length-1;i++)if(a[i].equals("lladdr")&&a[i+1].matches("([0-9a-f]{2}:){5}[0-9a-f]{2}"))m.put(a[0],a[i+1]); }
      r.close(); }catch(Exception e){}
    return m;
  }
}
