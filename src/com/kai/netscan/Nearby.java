package com.kai.netscan;

import android.bluetooth.*;
import android.bluetooth.le.*;
import android.content.Context;
import android.graphics.*;
import android.location.*;
import android.os.*;
import android.text.InputType;
import android.util.SparseArray;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;

/* Band tables, Bluetooth company names and the pages built on them.
 * Band data and Bluetooth company IDs come from Android Network Survey (Apache-2.0, Christian Rowlands). */

class BandDb {
  static class B { boolean nr; int band; String name,duplex; double dlLo,dlHi,ulLo,ulHi; long dcLo,dcHi,ucLo,ucHi; }
  static List<B> all; static Map<Integer,String> companies;

  static synchronized List<B> bands(){
    if(all!=null)return all;
    List<B> l=new ArrayList<B>();
    try{
      BufferedReader r=new BufferedReader(new InputStreamReader(Main.I.getAssets().open("bands.txt"),"UTF-8")); String s;
      while((s=r.readLine())!=null){
        String[] f=s.split("\\|",-1); if(f.length<12)continue; B b=new B();
        b.nr=f[0].equals("N"); b.band=Integer.parseInt(f[1]); b.name=f[2]; b.duplex=f[3];
        b.dlLo=d(f[4]); b.dlHi=d(f[5]); b.ulLo=d(f[6]); b.ulHi=d(f[7]);
        b.dcLo=(long)d(f[8]); b.dcHi=(long)d(f[9]); b.ucLo=(long)d(f[10]); b.ucHi=(long)d(f[11]); l.add(b);
      }
      r.close();
    }catch(Exception e){}
    all=l; return l;
  }
  static double d(String s){ try{ return s.length()==0?Double.NaN:Double.parseDouble(s); }catch(Exception e){ return Double.NaN; } }

  static String lteBand(int earfcn){
    for(B b:bands())if(!b.nr&&earfcn>=b.dcLo&&earfcn<=b.dcHi)return "B"+b.band;
    return "";
  }
  /** NR-ARFCN to MHz (3GPP 38.104 global raster). */
  static double nrFreq(long n){
    if(n<600000)return n*0.005;
    if(n<2016667)return 3000+(n-600000)*0.015;
    return 24250.08+(n-2016667)*0.06;
  }
  static String company(int id){
    if(companies==null){
      Map<Integer,String> c=new HashMap<Integer,String>();
      try{
        BufferedReader r=new BufferedReader(new InputStreamReader(Main.I.getAssets().open("btcompanies.txt"),"UTF-8")); String s;
        while((s=r.readLine())!=null){ int i=s.indexOf('|'); if(i>0)c.put(Integer.valueOf(Integer.parseInt(s.substring(0,i))),s.substring(i+1)); }
        r.close();
      }catch(Exception e){}
      companies=c;
    }
    String n=companies.get(Integer.valueOf(id)); return n==null?"":n;
  }
}

class BandsPage extends Page {
  boolean nr; LinearLayout top,res,dec,list; EditText ch,cid;
  BandsPage(){ super("Bands and cell IDs"); }
  void init(){
    top=new LinearLayout(m); top.setOrientation(LinearLayout.VERTICAL); col.addView(top);
    LinearLayout c=m.card(); add(c); c.addView(m.text("Channel number to band",15,Main.TEXT,true));
    c.addView(m.text("Type an EARFCN (4G) or NR-ARFCN (5G) from the cell details page.",12,Main.SUB,false),m.lp(-2,-2,2));
    ch=m.field("Channel number",""); ch.setInputType(InputType.TYPE_CLASS_NUMBER); c.addView(ch,m.lp(-1,-2,10));
    c.addView(m.btn("Look up",true,new Runnable(){ public void run(){ lookup(); }}),m.lp(-2,-2,8));
    res=new LinearLayout(m); res.setOrientation(LinearLayout.VERTICAL); c.addView(res,m.lp(-1,-2,6));
    LinearLayout d=m.card(); add(d); d.addView(m.text("Cell ID decoder",15,Main.TEXT,true));
    d.addView(m.text("Splits a cell ID into the tower (base station) and the sector on it.",12,Main.SUB,false),m.lp(-2,-2,2));
    cid=m.field("Cell ID",""); cid.setInputType(InputType.TYPE_CLASS_NUMBER); d.addView(cid,m.lp(-1,-2,10));
    d.addView(m.btn("Decode",true,new Runnable(){ public void run(){ decode(); }}),m.lp(-2,-2,8));
    dec=new LinearLayout(m); dec.setOrientation(LinearLayout.VERTICAL); d.addView(dec,m.lp(-1,-2,6));
    col.addView(m.text("All bands",15,Main.TEXT,true),m.lp(-2,-2,16));
    list=new LinearLayout(m); list.setOrientation(LinearLayout.VERTICAL); col.addView(list,m.lp(-1,-2,6));
    render();
  }
  void render(){
    top.removeAllViews(); LinearLayout row=new LinearLayout(m);
    row.addView(m.chip("4G LTE",!nr,new Runnable(){ public void run(){ nr=false; render(); }}));
    LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,-2); p.leftMargin=m.dp(8);
    row.addView(m.chip("5G NR",nr,new Runnable(){ public void run(){ nr=true; render(); }}),p);
    top.addView(row);
    res.removeAllViews(); dec.removeAllViews(); list.removeAllViews();
    for(BandDb.B b:BandDb.bands()){
      if(b.nr!=nr)continue;
      LinearLayout r=new LinearLayout(m); r.setOrientation(LinearLayout.VERTICAL); r.setPadding(0,m.dp(8),0,m.dp(8));
      r.addView(m.text((nr?"n":"B")+b.band+"  \u00b7  "+b.name+(b.duplex.length()>0?"  \u00b7  "+b.duplex:""),14,Main.TEXT,false));
      r.addView(m.text(ranges(b),12,Main.SUB,false));
      list.addView(r); list.addView(m.divider());
    }
  }
  static String f(double v){ return v==(long)v?""+(long)v:String.format(Locale.US,"%.2f",v); }
  static String ranges(BandDb.B b){
    String s="Down "+f(b.dlLo)+"\u2013"+f(b.dlHi)+" MHz";
    if(!Double.isNaN(b.ulLo)&&b.duplex.equals("FDD"))s+="   Up "+f(b.ulLo)+"\u2013"+f(b.ulHi)+" MHz";
    return s;
  }
  void lookup(){
    res.removeAllViews(); long n;
    try{ n=Long.parseLong(ch.getText().toString().trim()); }catch(Exception e){ res.addView(m.text("Enter a number first.",13,Main.SUB,false)); return; }
    int found=0;
    if(!nr){
      for(BandDb.B b:BandDb.bands()){
        if(b.nr)continue; boolean dl=n>=b.dcLo&&n<=b.dcHi, ul=!Double.isNaN(b.ulLo)&&n>=b.ucLo&&n<=b.ucHi; if(!dl&&!ul)continue; found++;
        double fr=dl?b.dlLo+0.1*(n-b.dcLo):b.ulLo+0.1*(n-b.ucLo);
        res.addView(m.kv("Band","B"+b.band+" ("+b.name+")")); res.addView(m.kv("Direction",dl?"Downlink":"Uplink"));
        res.addView(m.kv("Frequency",String.format(Locale.US,"%.1f MHz",fr))); res.addView(m.kv("Duplex",b.duplex)); res.addView(m.kv("Range",ranges(b)));
      }
    } else {
      if(n>3279165){ res.addView(m.text("That is higher than any NR-ARFCN.",13,Main.SUB,false)); return; }
      double fr=BandDb.nrFreq(n);
      res.addView(m.kv("Frequency",String.format(Locale.US,"%.2f MHz",fr))); res.addView(m.kv("Range",fr<7125?"FR1 (below 7 GHz)":"FR2 (mmWave)"));
      String all="";
      for(BandDb.B b:BandDb.bands()){ if(!b.nr)continue; if(fr>=b.dlLo&&fr<=b.dlHi){ all+=(all.length()>0?", ":"")+"n"+b.band; found++; } }
      res.addView(m.kv("Possible bands",all.length()>0?all:"none"));
      res.addView(m.text("Some 5G bands overlap, so more than one can match.",12,Main.SUB,false));
      found=1;
    }
    if(found==0)res.addView(m.text("No band found for that number.",13,Main.SUB,false));
  }
  void decode(){
    dec.removeAllViews(); long v;
    try{ v=Long.parseLong(cid.getText().toString().trim()); }catch(Exception e){ dec.addView(m.text("Enter a number first.",13,Main.SUB,false)); return; }
    if(!nr){
      dec.addView(m.kv("Tower (eNB)",""+(v>>8))); dec.addView(m.kv("Sector",""+(v&0xFF))); dec.addView(m.kv("Hex","0x"+Long.toHexString(v).toUpperCase(Locale.US)));
    } else {
      dec.addView(m.kv("Tower (gNB)",""+(v>>14))); dec.addView(m.kv("Cell",""+(v&0x3FFF))); dec.addView(m.kv("Hex","0x"+Long.toHexString(v).toUpperCase(Locale.US)));
      dec.addView(m.text("Assumes a 22-bit tower ID. Some operators split it differently.",12,Main.SUB,false));
    }
  }
}

class BluetoothPage extends Page {
  static class Dev { String addr,name,company,details; int rssi,tx=-999,seenMs; long last; }
  final Map<String,Dev> devs=new HashMap<String,Dev>(); final Set<String> open=new HashSet<String>();
  TextView status; LinearLayout out; BluetoothLeScanner sc; ScanCallback cb; boolean scanning; Runnable tick; boolean asked;
  BluetoothPage(){ super("Bluetooth scan"); }
  void init(){
    status=m.text("Starting...",13,Main.SUB,false); add(status);
    out=new LinearLayout(m); out.setOrientation(LinearLayout.VERTICAL); col.addView(out);
  }
  boolean ok(){
    if(Build.VERSION.SDK_INT>=31)return Cells.granted(m,"android.permission.BLUETOOTH_SCAN");
    return Cells.granted(m,"android.permission.ACCESS_FINE_LOCATION");
  }
  void open(){
    if(!ok()){
      if(!asked){ asked=true; if(Build.VERSION.SDK_INT>=31)m.requestPermissions(new String[]{"android.permission.BLUETOOTH_SCAN","android.permission.BLUETOOTH_CONNECT","android.permission.ACCESS_FINE_LOCATION"},3); else m.requestPermissions(new String[]{"android.permission.ACCESS_FINE_LOCATION"},3); }
      status.setText("Allow the permission to scan for nearby Bluetooth devices."); return;
    }
    start();
  }
  void perm(){ if(ok())start(); else status.setText("Permission denied. Bluetooth scanning needs it."); }
  void start(){
    if(scanning)return;
    try{
      BluetoothManager bm=(BluetoothManager)m.getSystemService(Context.BLUETOOTH_SERVICE); BluetoothAdapter ad=bm==null?null:bm.getAdapter();
      if(ad==null){ status.setText("This phone has no Bluetooth."); return; }
      if(!ad.isEnabled()){ status.setText("Bluetooth is off. Turn it on and reopen this page."); return; }
      sc=ad.getBluetoothLeScanner(); if(sc==null){ status.setText("Bluetooth scanner not available."); return; }
      cb=new ScanCallback(){
        public void onScanResult(int type,ScanResult r){ add(r); }
        public void onBatchScanResults(List<ScanResult> l){ for(ScanResult r:l)add(r); }
        public void onScanFailed(int e){ status.setText("Scan failed (code "+e+")."); scanning=false; }
      };
      ScanSettings st=new ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build();
      sc.startScan(null,st,cb); scanning=true;
    }catch(Throwable e){ status.setText("Could not start the scan: "+e.getMessage()); return; }
    tick=new Runnable(){ public void run(){ if(!scanning||dead)return; refresh(); Mon.H.postDelayed(this,1200); }};
    Mon.H.postDelayed(tick,600);
  }
  void close(){
    if(scanning){ try{ sc.stopScan(cb); }catch(Throwable e){} scanning=false; }
    if(tick!=null)Mon.H.removeCallbacks(tick);
  }
  void add(ScanResult r){
    try{
      BluetoothDevice d=r.getDevice(); String a=d.getAddress(); Dev v; synchronized(devs){ v=devs.get(a); if(v==null){ v=new Dev(); v.addr=a; v.name=""; v.company=""; devs.put(a,v); } }
      v.rssi=r.getRssi(); v.last=System.currentTimeMillis(); ScanRecord s=r.getScanRecord();
      if(s!=null){
        if(s.getDeviceName()!=null)v.name=s.getDeviceName(); v.tx=s.getTxPowerLevel();
        SparseArray<byte[]> md=s.getManufacturerSpecificData();
        if(md!=null&&md.size()>0){ int id=md.keyAt(0); String c=BandDb.company(id); v.company=c.length()>0?c:String.format("ID 0x%04X",id); }
        StringBuilder sb=new StringBuilder();
        List<android.os.ParcelUuid> u=s.getServiceUuids(); if(u!=null&&u.size()>0){ sb.append("Services: "); for(int i=0;i<u.size()&&i<4;i++){ if(i>0)sb.append(", "); sb.append(u.get(i).toString().substring(0,8)); } sb.append('\n'); }
        if(v.tx>-999&&v.tx!=Integer.MIN_VALUE)sb.append("Tx power: ").append(v.tx).append(" dBm\n");
        v.details=sb.toString();
      }
    }catch(Throwable e){}
  }
  void refresh(){
    List<Dev> l; long now=System.currentTimeMillis();
    synchronized(devs){ Iterator<Dev> it=devs.values().iterator(); while(it.hasNext())if(now-it.next().last>30000)it.remove(); l=new ArrayList<Dev>(devs.values()); }
    Collections.sort(l,new Comparator<Dev>(){ public int compare(Dev a,Dev b){ return b.rssi-a.rssi; }});
    status.setText(l.size()+" device"+(l.size()==1?"":"s")+" nearby (Bluetooth LE only, updates live)");
    out.removeAllViews();
    for(final Dev d:l){
      LinearLayout c=m.card(); out.addView(c,m.lp(-1,-2,8)); final boolean ex=open.contains(d.addr);
      LinearLayout row=new LinearLayout(m); row.setGravity(Gravity.CENTER_VERTICAL); c.addView(row);
      LinearLayout left=new LinearLayout(m); left.setOrientation(LinearLayout.VERTICAL); row.addView(left,new LinearLayout.LayoutParams(0,-2,1));
      left.addView(m.text(d.name.length()>0?d.name:(d.company.length()>0?d.company:"Unknown device"),15,Main.TEXT,true));
      left.addView(m.text(d.addr+(d.name.length()>0&&d.company.length()>0?"  \u00b7  "+d.company:""),12,Main.SUB,false));
      TextView r=m.text(d.rssi+" dBm",15,d.rssi>-60?Main.PRIMARY:Main.SUB,true); row.addView(r);
      if(ex){
        double tx=d.tx>-999&&d.tx!=Integer.MIN_VALUE?d.tx:-59; double dist=Math.pow(10,(tx-d.rssi)/20.0);
        c.addView(m.kv("Rough distance",dist<1?"under 1 m":String.format(Locale.US,"about %.0f m",dist)));
        if(d.details!=null&&d.details.length()>0)c.addView(m.text(d.details.trim(),12,Main.SUB,false));
      }
      m.tappable(c,new Runnable(){ public void run(){ if(open.contains(d.addr))open.remove(d.addr); else open.add(d.addr); refresh(); }});
    }
  }
}

class SkyView extends View {
  final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG); List<float[]> sats=new ArrayList<float[]>(); // az, el, snr, used, group
  SkyView(Context c){ super(c); }
  static final int[] COL={0xff6fd08c,0xff7fb2ff,0xffff9f7f,0xffe0c060,0xffd08cff,0xff9aa0a6,0xff60d0d0};
  protected void onDraw(Canvas c){
    Main m=Main.I; float w=getWidth(),h=getHeight(),cx=w/2,cy=h/2,R=Math.min(w,h)/2-m.dp(16);
    p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(m.d); p.setColor(Main.alpha(Main.TEXT,0x33));
    c.drawCircle(cx,cy,R,p); c.drawCircle(cx,cy,R*2/3,p); c.drawCircle(cx,cy,R/3,p); c.drawLine(cx-R,cy,cx+R,cy,p); c.drawLine(cx,cy-R,cx,cy+R,p);
    p.setStyle(Paint.Style.FILL); p.setTextAlign(Paint.Align.CENTER); p.setTextSize(m.dp(11)); p.setColor(Main.alpha(Main.TEXT,0x99));
    c.drawText("N",cx,cy-R-m.dp(4),p); c.drawText("S",cx,cy+R+m.dp(12),p); c.drawText("E",cx+R+m.dp(9),cy+m.dp(4),p); c.drawText("W",cx-R-m.dp(9),cy+m.dp(4),p);
    for(float[] s:sats){
      double a=Math.toRadians(s[0]); float r=R*(90-Math.max(0,Math.min(90,s[1])))/90f; float x=cx+(float)Math.sin(a)*r, y=cy-(float)Math.cos(a)*r;
      int col=COL[(int)s[4]]; boolean used=s[3]>0;
      p.setStyle(used?Paint.Style.FILL:Paint.Style.STROKE); p.setStrokeWidth(m.d*2); p.setColor(used?col:Main.alpha(col,0xcc));
      c.drawCircle(x,y,m.dp(7),p);
    }
  }
}

class GpsPage extends Page {
  static final String[] NAMES={"GPS","SBAS","GLONASS","QZSS","BeiDou","Galileo","NavIC"};
  LocationManager lm; LocationListener ll; GnssStatus.Callback gc; SkyView sky; TextView head; LinearLayout list; boolean on,asked;
  GpsPage(){ super("GPS satellites"); }
  static int group(int prn){
    if(prn>=1&&prn<=32)return 0; if(prn>=33&&prn<=64)return 1; if(prn>=65&&prn<=96)return 2; if(prn>=193&&prn<=200)return 3;
    if(prn>=201&&prn<=237)return 4; if(prn>=301&&prn<=336)return 5; return 0;
  }
  void init(){
    head=m.text("Waiting for satellites...",14,Main.TEXT,false); LinearLayout c=m.card(); add(c); c.addView(head);
    sky=new SkyView(m); c.addView(sky,m.lp(-1,m.dp(300),10));
    LinearLayout leg=new LinearLayout(m); c.addView(leg,m.lp(-1,-2,6));
    for(int i=0;i<NAMES.length;i++){ TextView t=m.text("\u25cf "+NAMES[i]+"  ",11,SkyView.COL[i],false); leg.addView(t); }
    c.addView(m.text("Filled dot = used for your position. Ring = seen only. Go outside for the best view.",12,Main.SUB,false),m.lp(-2,-2,4));
    list=new LinearLayout(m); list.setOrientation(LinearLayout.VERTICAL); col.addView(list);
  }
  void open(){
    if(!Cells.granted(m,"android.permission.ACCESS_FINE_LOCATION")){
      if(!asked){ asked=true; m.requestPermissions(new String[]{"android.permission.ACCESS_FINE_LOCATION"},4); }
      head.setText("Allow location to see satellites."); return;
    }
    start();
  }
  void perm(){ if(Cells.granted(m,"android.permission.ACCESS_FINE_LOCATION"))start(); else head.setText("Permission denied. Satellites need location access."); }
  void start(){
    if(on)return;
    try{
      lm=(LocationManager)m.getSystemService(Context.LOCATION_SERVICE);
      if(!lm.isProviderEnabled(LocationManager.GPS_PROVIDER)){ head.setText("GPS is off. Turn on location in your phone settings."); return; }
      ll=new LocationListener(){ public void onLocationChanged(Location l){} public void onStatusChanged(String s,int i,Bundle b){} public void onProviderEnabled(String s){} public void onProviderDisabled(String s){} };
      lm.requestLocationUpdates(LocationManager.GPS_PROVIDER,1000,0,ll);
      gc=new GnssStatus.Callback(){ public void onSatelliteStatusChanged(GnssStatus st){ update(st); }};
      lm.getClass().getMethod("registerGnssStatusCallback",GnssStatus.Callback.class,Handler.class).invoke(lm,gc,Mon.H); on=true;
    }catch(Throwable e){ head.setText("Could not read satellites: "+e.getMessage()); }
  }
  void close(){
    if(on){ try{ lm.getClass().getMethod("unregisterGnssStatusCallback",GnssStatus.Callback.class).invoke(lm,gc); lm.removeUpdates(ll); }catch(Throwable e){} on=false; }
  }
  static final int[] TYPE={0,0,1,2,3,4,5,6};
  void update(GnssStatus st){
    try{
      List<float[]> l=new ArrayList<float[]>(); int[] seen=new int[7],used=new int[7]; int u=0;
      for(int i=0;i<st.getSatelliteCount();i++){
        int t=st.getConstellationType(i); int g=t>=0&&t<TYPE.length?TYPE[t]:0; boolean uf=st.usedInFix(i); seen[g]++; if(uf){ used[g]++; u++; }
        l.add(new float[]{st.getAzimuthDegrees(i),st.getElevationDegrees(i),st.getCn0DbHz(i),uf?1:0,g,st.getSvid(i)});
      }
      sky.sats=l; sky.invalidate();
      StringBuilder sb=new StringBuilder(); for(int i=0;i<7;i++)if(seen[i]>0){ if(sb.length()>0)sb.append("  \u00b7  "); sb.append(NAMES[i]).append(' ').append(used[i]).append('/').append(seen[i]); }
      head.setText(u+" used of "+l.size()+" visible"+(sb.length()>0?"\n"+sb:""));
      Collections.sort(l,new Comparator<float[]>(){ public int compare(float[] a,float[] b){ return Float.compare(b[2],a[2]); }});
      list.removeAllViews();
      for(float[] s:l){
        LinearLayout r=new LinearLayout(m); r.setGravity(Gravity.CENTER_VERTICAL); r.setPadding(0,m.dp(5),0,m.dp(5));
        TextView n=m.text(NAMES[(int)s[4]].substring(0,Math.min(3,NAMES[(int)s[4]].length()))+" "+(int)s[5],13,SkyView.COL[(int)s[4]],true); r.addView(n,new LinearLayout.LayoutParams(m.dp(70),-2));
        final float snr=s[2]; View bar=new View(m){ final Paint q=new Paint(Paint.ANTI_ALIAS_FLAG); protected void onDraw(Canvas c){ float w=getWidth()*Math.min(1f,snr/50f); q.setColor(Main.alpha(Main.PRIMARY,0x33)); c.drawRoundRect(0,0,getWidth(),getHeight(),getHeight()/2,getHeight()/2,q); q.setColor(Main.PRIMARY); c.drawRoundRect(0,0,Math.max(w,getHeight()),getHeight(),getHeight()/2,getHeight()/2,q); }};
        r.addView(bar,new LinearLayout.LayoutParams(0,m.dp(8),1));
        TextView v=m.text(String.format(Locale.US,"%.0f dB-Hz  %s",s[2],s[3]>0?"used":""),12,Main.SUB,false); v.setGravity(Gravity.END); r.addView(v,new LinearLayout.LayoutParams(m.dp(110),-2));
        list.addView(r);
      }
    }catch(Throwable e){}
  }
}
