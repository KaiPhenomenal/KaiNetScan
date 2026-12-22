package com.kai.netscan;
import android.content.*;
import android.view.*;
import android.widget.*;
import java.util.*;

class SettingsPage extends Page {
  SettingsPage(){
    super("Settings"); col.addView(m.text("Settings",30,Main.TEXT,false));
    LinearLayout ap=m.card(); col.addView(ap,m.lp(-1,-2,12)); ap.addView(m.text("Appearance",15,Main.TEXT,true));
    ap.addView(m.text("Theme",12,Main.SUB,false),m.lp(-1,-2,10));
    Flow tf=new Flow(m); ap.addView(tf,m.lp(-1,-2,6)); int cur=Store.geti("theme",0);
    for(int i=0;i<4;i++){ final int k=i; tf.addView(m.chip(Theme.MODES[i],cur==i,new Runnable(){ public void run(){ if(Store.geti("theme",0)==k)return; Store.put("theme",""+k); Main.startTab=4; m.recreate(); }})); }
    ap.addView(m.text("Accent color",12,Main.SUB,false),m.lp(-1,-2,12));
    LinearLayout dots=new LinearLayout(m); ap.addView(dots,m.lp(-1,-2,8)); int ca=Store.geti("accent",0);
    for(int i=0;i<6;i++){ final int k=i; View v=new View(m); android.graphics.drawable.GradientDrawable g=m.rr(Theme.accentColor(i),22); g.setShape(android.graphics.drawable.GradientDrawable.OVAL);
      if(ca==i)g.setStroke(m.dp(3),Main.TEXT); v.setBackground(g); m.press(v);
      v.setOnClickListener(new View.OnClickListener(){ public void onClick(View x){ Store.put("accent",""+k); Main.startTab=4; m.recreate(); }});
      LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(m.dp(40),m.dp(40)); lp.rightMargin=m.dp(12); dots.addView(v,lp); }
    num("First subnet","Scanning hosts starts from this value (1-254)","first","1");
    num("Last subnet","Scanning hosts ends at this value","last","254");
    num("Socket timeout (ms)","How long to wait when connecting to a port","timeout","500");
    num("Ping count","Number of ping requests to send","pings","5");
    LinearLayout c=m.card(); col.addView(c,m.lp(-1,-2,10));
    LinearLayout r=new LinearLayout(m); r.setGravity(Gravity.CENTER_VERTICAL);
    LinearLayout t=new LinearLayout(m); t.setOrientation(LinearLayout.VERTICAL); t.addView(m.text("Run scan on app startup",15,Main.TEXT,false)); t.addView(m.text("Opens the device scan when the app starts",12,Main.SUB,false));
    Switch sw=new Switch(m); sw.setChecked(Store.auto()); sw.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener(){ public void onCheckedChanged(CompoundButton b,boolean on){ Store.p().edit().putBoolean("auto",on).apply(); }});
    r.addView(t,new LinearLayout.LayoutParams(0,-2,1)); r.addView(sw); c.addView(r);
    text("Custom subnet","Scan another range, e.g. 192.168.1 (blank = your Wi-Fi)","custom","");
    LinearLayout a=m.card(); col.addView(a,m.lp(-1,-2,10));
    a.addView(m.text("About",15,Main.TEXT,true));
    a.addView(m.text("KaiNetScan "+Main.ver(),18,Main.TEXT,true),m.lp(-1,-2,8));
    a.addView(m.text("by Phenomenal Kai  \u2022  built with AI assistance  \u2022  no ads, no trackers",12,Main.SUB,false),m.lp(-1,-2,2));
    final TextView cr=m.text("Device scan, ports, DNS, speed test, score and camera checks follow Vernet (osociety/vernet, Apache-2.0). Wi-Fi analyzer and the MAC vendor list follow WiFiAnalyzer by VREM Software Development (GPL-3.0). Mobile network, event log and trip recording follow NetManager by DottoXD (GPL-3.0). Bands, channel tables and Bluetooth company names come from Android Network Survey by Christian Rowlands (Apache-2.0). Map tiles: \u00a9 OpenStreetMap contributors. This app is a Java re-implementation, not the originals.",12,Main.SUB,false);
    cr.setVisibility(View.GONE); a.addView(cr,m.lp(-1,-2,10));
    Flow cf=new Flow(m); a.addView(cf,m.lp(-1,-2,10));
    cf.addView(m.chip("Credits and licenses",false,new Runnable(){ public void run(){ cr.setVisibility(cr.getVisibility()==View.VISIBLE?View.GONE:View.VISIBLE); }}));
  }
  void num(String title,String desc,final String key,String def){ field(title,desc,key,def,true); }
  void text(String title,String desc,String key,String def){ field(title,desc,key,def,false); }
  void field(String title,String desc,final String key,String def,boolean number){
    LinearLayout c=m.card(); col.addView(c,m.lp(-1,-2,10));
    LinearLayout r=new LinearLayout(m); r.setGravity(Gravity.CENTER_VERTICAL);
    LinearLayout t=new LinearLayout(m); t.setOrientation(LinearLayout.VERTICAL); t.addView(m.text(title,15,Main.TEXT,false)); t.addView(m.text(desc,12,Main.SUB,false));
    EditText e=m.field("",Store.p().getString(key,def)); if(number)e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER); e.setGravity(Gravity.CENTER);
    e.addTextChangedListener(new android.text.TextWatcher(){ public void beforeTextChanged(CharSequence s,int a,int b,int c){} public void afterTextChanged(android.text.Editable s){}
      public void onTextChanged(CharSequence s,int a,int b,int c){ Store.put(key,s.toString()); }});
    r.addView(t,new LinearLayout.LayoutParams(0,-2,1)); LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(m.dp(number?84:130),-2); p.leftMargin=m.dp(12); r.addView(e,p); c.addView(r);
  }
}

class WifiPage extends Page {
  final Wifi w; final int tab;
  WifiPage(int t){ super(Wifi.TABS[t]); tab=t; w=new Wifi(m,col); }
  void init(){ w.show(tab); }
  void open(){ if(inited)w.resume(); }
  void close(){ w.pause(); }
  void perm(){ try{ w.wm.startScan(); }catch(Exception e){} w.read(); }
}

class DevicesPage extends Page {
  TextView title,subT,sFound,sScan,sTime; View fill,rest; LinearLayout list; boolean scanning; final List<Dev> found=new ArrayList<Dev>(); int done,total; long t0,t1;
  DevicesPage(){
    super("Scan for devices");
    LinearLayout c=m.card(); col.addView(c);
    LinearLayout top=new LinearLayout(m); top.setGravity(Gravity.CENTER_VERTICAL); c.addView(top);
    FrameLayout circ=new FrameLayout(m); android.graphics.drawable.GradientDrawable g=new android.graphics.drawable.GradientDrawable(); g.setShape(android.graphics.drawable.GradientDrawable.OVAL); g.setColor(Main.TONAL); circ.setBackground(g);
    FrameLayout.LayoutParams ip=new FrameLayout.LayoutParams(m.dp(24),m.dp(24)); ip.gravity=Gravity.CENTER; circ.addView(new Ico(m,Ico.MONITOR,Main.ONT),ip);
    top.addView(circ,new LinearLayout.LayoutParams(m.dp(46),m.dp(46)));
    LinearLayout tt=new LinearLayout(m); tt.setOrientation(LinearLayout.VERTICAL); title=m.text("Scan for devices",18,Main.TEXT,true); subT=m.text("",12,Main.SUB,false); tt.addView(title); tt.addView(subT);
    LinearLayout.LayoutParams tp=new LinearLayout.LayoutParams(0,-2,1); tp.leftMargin=m.dp(12); top.addView(tt,tp);
    top.addView(m.btn("Rescan",false,new Runnable(){ public void run(){ scan(); }}));
    LinearLayout bar=new LinearLayout(m); bar.setBackground(m.rr(Main.FIELD,4)); fill=new View(m); rest=new View(m);
    bar.addView(fill,new LinearLayout.LayoutParams(0,-1,0)); bar.addView(rest,new LinearLayout.LayoutParams(0,-1,1)); c.addView(bar,m.lp(-1,m.dp(6),14));
    LinearLayout st=new LinearLayout(m); c.addView(st,m.lp(-1,-2,12));
    sFound=m.text("0",20,Main.TEXT,true); sScan=m.text("0/0",20,Main.TEXT,true); sTime=m.text("0s",20,Main.TEXT,true);
    st.addView(stat(sFound,"Found")); st.addView(stat(sScan,"Scanned")); st.addView(stat(sTime,"Time"));
    list=new LinearLayout(m); list.setOrientation(LinearLayout.VERTICAL); list.setLayoutTransition(m.smooth()); col.addView(list,m.lp(-1,-2,4));
  }
  View stat(TextView v,String label){
    LinearLayout l=new LinearLayout(m); l.setOrientation(LinearLayout.VERTICAL); l.addView(v); l.addView(m.text(label,11,Main.SUB,false)); l.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1)); return l;
  }
  void bar(int d,int t){
    ((LinearLayout.LayoutParams)fill.getLayoutParams()).weight=d; ((LinearLayout.LayoutParams)rest.getLayoutParams()).weight=Math.max(0.0001f,t-d);
    fill.setBackground(m.rr(d>=t&&t>0?Main.GOOD:Main.PRIMARY,4)); fill.requestLayout();
  }
  void init(){ scan(); }
  void scan(){
    if(scanning)return;
    final String base=Net.base(); if(base==null){ title.setText("No Wi-Fi connection"); subT.setText("Connect to Wi-Fi to scan"); return; }
    Net.Info in=Net.info(); final String me=in.ip, gw=in.gw; final int to=Store.timeout(), a=Store.first(), b=Store.last();
    scanning=true; found.clear(); list.removeAllViews(); done=0; total=b-a+1; t0=System.currentTimeMillis(); t1=0; subT.setText(base+a+" - "+base+b); bar(0,total); status();
    for(int i=a;i<=b;i++){
      final String ip=base+i;
      Main.POOL.execute(new Runnable(){ public void run(){
        final Dev d=dead?null:Net.probe(ip,me,gw,to);
        ui(new Runnable(){ public void run(){ done++; if(d!=null){ found.add(d); addRow(d); } status(); if(done>=total)finish(); }});
      }});
    }
  }
  void status(){
    boolean on=done<total; title.setText(on?"Scanning network...":"Scan complete");
    sFound.setText(""+found.size()); sScan.setText(done+"/"+total);
    long end=on?System.currentTimeMillis():(t1>0?t1:System.currentTimeMillis()); sTime.setText(((end-t0)/1000)+"s"); bar(done,total);
  }
  void finish(){
    Map<String,String> arp=Net.arp();
    for(Dev d:found){ String mac=arp.get(d.ip); if(mac!=null){ d.mac=mac; d.vendor=Oui.vendor(mac); } }
    t1=System.currentTimeMillis(); scanning=false; Store.scan=new ArrayList<Dev>(found); Store.scanAt=System.currentTimeMillis(); status(); list.setLayoutTransition(null); redraw(); list.setLayoutTransition(m.smooth());
  }
  void addRow(Dev d){
    int at=0; while(at<list.getChildCount()&&((Dev)list.getChildAt(at).getTag()).octet()<d.octet())at++;
    list.addView(row(d),at,m.lp(-1,-2,8));
  }
  void redraw(){
    Collections.sort(found,new Comparator<Dev>(){ public int compare(Dev x,Dev y){ return x.octet()-y.octet(); }});
    list.removeAllViews();
    for(Dev d:found)list.addView(row(d),m.lp(-1,-2,8));
  }
  View row(final Dev d){
      LinearLayout c=m.card(); c.setOrientation(LinearLayout.HORIZONTAL); c.setGravity(Gravity.CENTER_VERTICAL); c.setTag(d);
      c.addView(m.badge(d.badge(),Main.TONAL,Main.ONT));
      LinearLayout t=new LinearLayout(m); t.setOrientation(LinearLayout.VERTICAL); t.setPadding(m.dp(14),0,0,0);
      t.addView(m.text(d.name(),16,Main.TEXT,true));
      t.addView(m.text(d.ip+(d.vendor.length()>0?"  \u2022  "+d.vendor:"")+(d.ping.length()>0?"  \u2022  "+d.ping:""),12,Main.SUB,false));
      if(!d.ports.isEmpty())t.addView(m.text("Ports: "+d.ports.toString().replace("[","").replace("]",""),12,Main.PRIMARY,false));
      c.addView(t,new LinearLayout.LayoutParams(0,-2,1));
      if(Store.trusted(d))c.addView(m.text("\u2713",18,Main.GOOD,true));
      m.tappable(c,new Runnable(){ public void run(){ m.push(new DevicePage(d)); }});
      return c;
  }
}

class DevicePage extends Page {
  final Dev d; TextView trust;
  void rename(){
    final EditText e=m.field("Nickname, e.g. Dad's phone",Store.nick(d)); LinearLayout w=new LinearLayout(m); w.setPadding(m.dp(20),m.dp(8),m.dp(20),0); w.addView(e,new LinearLayout.LayoutParams(-1,-2));
    new android.app.AlertDialog.Builder(m).setTitle("Name this device").setView(w).setNegativeButton("Cancel",null)
      .setPositiveButton("Save",new android.content.DialogInterface.OnClickListener(){ public void onClick(android.content.DialogInterface x,int i){
        Store.setNick(d,e.getText().toString()); m.barTitle.setText(d.name()); m.toast("Saved. Shown in the device list next scan."); }}).show();
  }
  DevicePage(Dev dev){
    super(dev.name()); d=dev;
    LinearLayout c=m.card(); add(c);
    c.addView(m.kv("IP address",d.ip)); if(d.host.length()>0)c.addView(m.kv("Host name",d.host));
    c.addView(m.kv("Type",d.kind()));
    if(d.kind().startsWith("Randomized")&&d.mac==null)c.addView(m.text("Android hides MAC addresses from apps, so this is a guess: the device answers but shows no name or services, which is typical of phones using a private Wi-Fi address.",12,Main.SUB,false));
    if(d.mac!=null)c.addView(m.kv("MAC address",d.mac)); else c.addView(m.kv("MAC address","Hidden by Android"));
    if(d.vendor.length()>0)c.addView(m.kv("Vendor",d.vendor));
    if(d.ping.length()>0)c.addView(m.kv("Ping",d.ping));
    c.addView(m.kv("Open ports",d.ports.isEmpty()?"none found":d.ports.toString().replace("[","").replace("]","")));
    Flow f=new Flow(m); add(f);
    f.addView(m.btn("Ping",false,new Runnable(){ public void run(){ m.push(new PingPage(d.ip)); }}));
    f.addView(m.btn("Scan ports",false,new Runnable(){ public void run(){ m.push(new PortPage(d.ip)); }}));
    f.addView(m.btn("Ping graph",false,new Runnable(){ public void run(){ m.push(new MonitorPage(d.ip)); }}));
    f.addView(m.btn("Traceroute",false,new Runnable(){ public void run(){ m.push(new TracePage(d.ip)); }}));
    f.addView(m.btn("Rename",false,new Runnable(){ public void run(){ rename(); }}));
    if(d.mac!=null)f.addView(m.btn("Wake on LAN",false,new Runnable(){ public void run(){ m.push(new WolPage(d.mac)); }}));
    trust=m.btn(Store.trusted(d)?"Untrust":"Mark as trusted",true,new Runnable(){ public void run(){
      Store.trust(d,!Store.trusted(d)); trust.setText(Store.trusted(d)?"Untrust":"Mark as trusted"); }});
    f.addView(trust);
    List<Risk> rs=Risk.of(d.ports);
    LinearLayout fc=m.card(); add(fc); fc.addView(m.text("Security findings",16,Main.TEXT,true));
    if(rs.isEmpty())fc.addView(m.text("No risky open ports found among the ports that were checked.",13,Main.SUB,false),m.lp(-1,-2,6));
    for(Risk r:rs){
      int col=r.sev==2?Main.BAD:r.sev==1?Main.WARN:Main.SUB;
      fc.addView(m.text((r.sev==2?"Critical":r.sev==1?"Warning":"Info")+"  \u2022  "+r.name+" (port "+r.port+")",14,col,true),m.lp(-1,-2,10));
      fc.addView(m.text(r.tip,12,Main.SUB,false));
    }
  }
}

class DevicePageHelper {}

class TrustedPage extends Page {
  TrustedPage(){ super("Trusted devices"); }
  void init(){ draw(); }
  void open(){ if(inited)draw(); }
  void draw(){
    col.removeAllViews();
    col.addView(m.text("Trusted devices don't count against your network score. Devices are matched by MAC, or by IP when Android hides the MAC.",13,Main.SUB,false));
    for(final String[] a:Store.list("trusted")){
      LinearLayout c=m.card(); c.setOrientation(LinearLayout.HORIZONTAL); c.setGravity(Gravity.CENTER_VERTICAL);
      LinearLayout t=new LinearLayout(m); t.setOrientation(LinearLayout.VERTICAL); t.addView(m.text(a[1],15,Main.TEXT,true)); t.addView(m.text(a[0],12,Main.SUB,false));
      c.addView(t,new LinearLayout.LayoutParams(0,-2,1));
      c.addView(m.btn("Remove",false,new Runnable(){ public void run(){ List<String[]> l=Store.list("trusted"); for(int i=l.size()-1;i>=0;i--)if(l.get(i)[0].equals(a[0]))l.remove(i); Store.saveList("trusted",l); draw(); }}));
      col.addView(c,m.lp(-1,-2,8));
    }
    if(Store.scan.isEmpty())col.addView(m.text("Run a device scan to trust devices from the list.",13,Main.SUB,false),m.lp(-1,-2,12));
    else{
      col.addView(m.text("Not trusted (last scan)",14,Main.PRIMARY,true),m.lp(-1,-2,16));
      for(final Dev d:Store.scan){
        if(Store.trusted(d)||d.me)continue;
        LinearLayout c=m.card(); c.setOrientation(LinearLayout.HORIZONTAL); c.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout t=new LinearLayout(m); t.setOrientation(LinearLayout.VERTICAL); t.addView(m.text(d.name(),15,Main.TEXT,true)); t.addView(m.text(d.ip,12,Main.SUB,false));
        c.addView(t,new LinearLayout.LayoutParams(0,-2,1));
        c.addView(m.btn("Trust",true,new Runnable(){ public void run(){ Store.trust(d,true); draw(); }}));
        col.addView(c,m.lp(-1,-2,8));
      }
    }
  }
}

class CameraPage extends Page {
  static final String[] BRANDS={"hikvision","dahua","axis communications","amcrest","arlo","nest labs","wyze","ring llc","reolink","ezviz","uniview","vivotek","hanwha","samsung techwin","bosch security","pelco","foscam","lorex","swann","annke","tp-link","imou","xiongmai","hangzhou"};
  static final String[] NAMES={"camera","ipcam","netcam","webcam","hikvision","dahua","reolink","ezviz","imou","amcrest","foscam","onvif","rtsp","tapo","cctv","doorbell","ptz","v380","yoosee"};
  CameraPage(){ super("Camera detection"); }
  void init(){
    col.addView(m.text("Looks for likely IP cameras and recorders in your last device scan using vendor, name and open ports. It is a hint, not proof.",13,Main.SUB,false));
    if(Store.scan.isEmpty()){ col.addView(m.text("No scan yet.",14,Main.TEXT,false),m.lp(-1,-2,16)); col.addView(m.btn("Scan for devices",true,new Runnable(){ public void run(){ m.push(new DevicesPage()); }}),m.lp(-2,-2,10)); return; }
    int n=0;
    for(Dev d:Store.scan){
      int score=0; List<String> why=new ArrayList<String>(); String v=d.vendor.toLowerCase(Locale.US), h=d.host.toLowerCase(Locale.US);
      for(String b:BRANDS)if(v.contains(b)){ score+=3; why.add("vendor "+d.vendor); break; }
      for(String b:NAMES)if(h.contains(b)){ score+=2; why.add("name \""+d.host+"\""); break; }
      for(int p:new int[]{554,8554,10554})if(d.ports.contains(p)){ score+=3; why.add("video stream port "+p); break; }
      for(int p:new int[]{1935,8000,37777,34567,8899})if(d.ports.contains(p)){ score+=2; why.add("camera service port "+p); break; }
      if(score<2)continue;
      n++; String conf=score>=5?"High":score>=3?"Medium":"Low";
      LinearLayout c=m.card(); add(c);
      c.addView(m.text(d.name()+"  \u2022  "+conf+" confidence",15,score>=5?Main.BAD:Main.WARN,true));
      c.addView(m.text(d.ip,13,Main.SUB,false)); c.addView(m.text("Why: "+android.text.TextUtils.join(", ",why),12,Main.SUB,false),m.lp(-1,-2,4));
    }
    if(n==0)col.addView(m.text("No likely cameras found in the "+Store.scan.size()+" devices scanned.",14,Main.GOOD,false),m.lp(-1,-2,16));
  }
}
