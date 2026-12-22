package com.kai.netscan;
/*
 * KaiNetScan - mobile network info, event log and file export.
 * The idea of showing live cell data, an event log and exporting recordings follows NetManager
 * by DottoXD (GPL-3.0, github.com/DottoXD/NetManager). The code here is a fresh, much smaller
 * implementation on top of Android's TelephonyManager.
 */
import android.content.*;
import android.graphics.*;
import android.net.*;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.*;
import android.telephony.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.lang.reflect.Method;
import java.text.SimpleDateFormat;
import java.util.*;

class Cell {
  String tech="?",band="",plmn=""; boolean serving; long cid=-1;
  int dbm=Cells.NA,qual=Cells.NA,sinr=Cells.NA,chan=Cells.NA,pci=Cells.NA,tac=Cells.NA;
  String label(){ return tech+(band.length()>0?" "+band:"")+(pci!=Cells.NA?" PCI "+pci:"")+(cid>=0?" ID "+cid:""); }
  String shortLabel(){ return tech+(band.length()>0?" "+band:""); }
}

class Cells {
  static final int NA=Integer.MAX_VALUE;
  // Android API levels above the build SDK are reached by reflection, so the app builds with a small SDK.
  static Object call(Object o,String n){ if(o==null)return null; try{ Method m=o.getClass().getMethod(n); return m.invoke(o); }catch(Throwable e){ return null; } }
  static int gi(Object o,String n){ Object r=call(o,n); return r instanceof Integer?((Integer)r).intValue():NA; }
  static long gl(Object o,String n){ Object r=call(o,n); long v=-1; if(r instanceof Long)v=((Long)r).longValue(); else if(r instanceof Integer)v=((Integer)r).intValue(); return (v==Long.MAX_VALUE||v==Integer.MAX_VALUE)?-1:v; }
  static int sig(int v){ return (v==NA||v>=0||v<-160)?NA:v; }
  static int snr(int v){ return (v==NA||v<-30||v>60)?NA:v; }
  static int oneOk(int v){ return (v==NA||v<-60||v>0)?NA:v; }

  static final int[][] LTE={{1,0,599},{2,600,1199},{3,1200,1949},{4,1950,2399},{5,2400,2649},{6,2650,2749},{7,2750,3449},{8,3450,3799},{9,3800,4149},{10,4150,4749},{11,4750,4949},{12,5010,5179},{13,5180,5279},{14,5280,5379},{17,5730,5849},{18,5850,5999},{19,6000,6149},{20,6150,6449},{21,6450,6599},{25,8040,8689},{26,8690,9039},{27,9040,9209},{28,9210,9659},{29,9660,9769},{30,9770,9869},{32,9920,10359},{33,36000,36199},{34,36200,36349},{35,36350,36949},{36,36950,37549},{37,37550,37749},{38,37750,38249},{39,38250,38649},{40,38650,39649},{41,39650,41589},{42,41590,43589},{43,43590,45589},{48,55240,56739},{66,66436,67335},{71,68586,68935}};
  static String lteBand(int e){ if(e==NA)return ""; String q=BandDb.lteBand(e); if(q.length()>0)return q; for(int[] b:LTE)if(e>=b[1]&&e<=b[2])return "B"+b[0]; return ""; }
  static String bands(Object id,String fallback,String prefix){
    Object b=call(id,"getBands");
    if(b instanceof int[]){ int[] a=(int[])b; if(a.length>0){ StringBuilder s=new StringBuilder(); for(int i=0;i<a.length;i++){ if(i>0)s.append('/'); s.append(prefix).append(a[i]); } return s.toString(); } }
    return fallback;
  }

  static List<Cell> read(Context c){
    List<Cell> out=new ArrayList<Cell>();
    try{
      TelephonyManager tm=(TelephonyManager)c.getSystemService(Context.TELEPHONY_SERVICE);
      List<CellInfo> l=tm.getAllCellInfo(); if(l==null)return out;
      for(CellInfo ci:l){
        Cell x=new Cell(); x.serving=ci.isRegistered(); String cn=ci.getClass().getSimpleName();
        Object id=call(ci,"getCellIdentity"),ss=call(ci,"getCellSignalStrength");
        if(cn.equals("CellInfoLte")){
          x.tech="LTE"; x.chan=gi(id,"getEarfcn"); x.pci=gi(id,"getPci"); x.tac=gi(id,"getTac"); x.cid=gl(id,"getCi");
          x.dbm=sig(gi(ss,"getRsrp")); if(x.dbm==NA)x.dbm=sig(gi(ss,"getDbm"));
          x.qual=oneOk(gi(ss,"getRsrq")); x.sinr=snr(gi(ss,"getRssnr")); x.band=bands(id,lteBand(x.chan),"B");
        } else if(cn.equals("CellInfoNr")){
          x.tech="5G NR"; x.chan=gi(id,"getNrarfcn"); x.pci=gi(id,"getPci"); x.tac=gi(id,"getTac"); x.cid=gl(id,"getNci");
          x.dbm=sig(gi(ss,"getSsRsrp")); if(x.dbm==NA)x.dbm=sig(gi(ss,"getDbm"));
          x.qual=oneOk(gi(ss,"getSsRsrq")); x.sinr=snr(gi(ss,"getSsSinr")); x.band=bands(id,"","n");
        } else if(cn.equals("CellInfoWcdma")){
          x.tech="3G WCDMA"; x.chan=gi(id,"getUarfcn"); x.pci=gi(id,"getPsc"); x.tac=gi(id,"getLac"); x.cid=gl(id,"getCid"); x.dbm=sig(gi(ss,"getDbm"));
        } else if(cn.equals("CellInfoGsm")){
          x.tech="2G GSM"; x.chan=gi(id,"getArfcn"); x.pci=gi(id,"getBsic"); x.tac=gi(id,"getLac"); x.cid=gl(id,"getCid"); x.dbm=sig(gi(ss,"getDbm"));
        } else if(cn.equals("CellInfoCdma")){
          x.tech="CDMA"; x.cid=gl(id,"getBasestationId"); x.dbm=sig(gi(ss,"getDbm"));
        } else { x.tech=cn.replace("CellInfo",""); x.dbm=sig(gi(ss,"getDbm")); }
        Object mcc=call(id,"getMccString"),mnc=call(id,"getMncString"); if(mcc!=null&&mnc!=null)x.plmn=mcc+"-"+mnc;
        out.add(x);
      }
    }catch(Throwable e){}
    return out;
  }
  // the registered cell with the strongest signal, or the first registered one
  static Cell best(List<Cell> l){
    Cell b=null; for(Cell x:l){ if(!x.serving)continue; if(b==null||(x.dbm!=NA&&(b.dbm==NA||x.dbm>b.dbm)))b=x; } return b;
  }
  static String netName(int t){
    switch(t){ case 1:return "GPRS"; case 2:return "EDGE"; case 3:return "UMTS (3G)"; case 4:return "CDMA"; case 5:case 6:case 12:return "EV-DO"; case 7:return "1xRTT";
      case 8:return "HSDPA"; case 9:return "HSUPA"; case 10:return "HSPA"; case 11:return "iDEN"; case 13:return "LTE (4G)"; case 14:return "eHRPD"; case 15:return "HSPA+";
      case 16:return "GSM"; case 17:return "TD-SCDMA"; case 18:return "Wi-Fi calling"; case 19:return "LTE-CA"; case 20:return "5G NR"; default:return "Unknown"; }
  }
  static String quality(int dbm){ return dbm==NA?"No signal":dbm>=-80?"Excellent":dbm>=-90?"Good":dbm>=-100?"Fair":dbm>=-110?"Poor":"Very poor"; }
  static int qColor(int dbm){ return dbm==NA?Main.SUB:dbm>=-90?Main.GOOD:dbm>=-105?Main.WARN:Main.BAD; }
  static int mapColor(int dbm){ return dbm==NA?0xff9e9e9e:dbm>=-85?0xff43a047:dbm>=-95?0xff9ccc65:dbm>=-105?0xffffca28:dbm>=-115?0xffff8a3d:0xffe53935; }
  static int bucket(int dbm){ return dbm==NA?5:dbm>=-85?0:dbm>=-95?1:dbm>=-105?2:dbm>=-115?3:4; }
  static final String[] BUCKET={"Excellent (-85 or better)","Good (-85 to -95)","Fair (-95 to -105)","Poor (-105 to -115)","Very poor (below -115)","No data"};
  static TelephonyManager tm(Context c){ return (TelephonyManager)c.getSystemService(Context.TELEPHONY_SERVICE); }
  static boolean granted(Context c,String p){ return c.checkSelfPermission(p)==0; }
  static String opName(Context c){ try{ String s=tm(c).getNetworkOperatorName(); return s==null?"":s; }catch(Throwable e){ return ""; } }
  static int netType(Context c){ try{ return tm(c).getNetworkType(); }catch(Throwable e){ return 0; } }
}

// ---------- background event logger ----------
class Mon {
  static boolean started; static Context ctx; static final Object LK=new Object(); static final Handler H=new Handler(Looper.getMainLooper());
  static String lastNet,lastCells,lastType,lastOp; static boolean weak; static int noneCount,writes;
  static final SimpleDateFormat F=new SimpleDateFormat("yyyy-MM-dd HH:mm:ss",Locale.US);
  static boolean on(){ return Store.p().getBoolean("evlog",true); }
  static File file(){ return new File(ctx.getFilesDir(),"events.log"); }

  static void start(Context c){
    ctx=c.getApplicationContext(); if(started)return; started=true;
    try{
      ConnectivityManager cm=(ConnectivityManager)ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
      cm.registerNetworkCallback(new NetworkRequest.Builder().addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).build(),new ConnectivityManager.NetworkCallback(){
        public void onAvailable(Network n){ netCheck(); } public void onLost(Network n){ netCheck(); }
      });
    }catch(Throwable e){}
    H.postDelayed(new Runnable(){ public void run(){ if(on())Main.POOL.execute(new Runnable(){ public void run(){ sample(); }}); H.postDelayed(this,3000); }},2500);
  }
  static void netCheck(){ if(on())Main.POOL.execute(new Runnable(){ public void run(){ synchronized(LK){ checkNet(); } }}); }

  static String netNow(){
    try{
      ConnectivityManager cm=(ConnectivityManager)ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
      NetworkInfo ni=cm.getActiveNetworkInfo(); if(ni==null||!ni.isConnected())return "Offline";
      if(ni.getType()==ConnectivityManager.TYPE_WIFI){
        String s=""; try{ WifiInfo wi=((WifiManager)ctx.getSystemService(Context.WIFI_SERVICE)).getConnectionInfo(); s=wi==null?"":wi.getSSID(); }catch(Throwable e){}
        if(s==null||s.contains("unknown ssid"))s=""; s=s.replace("\"","");
        return s.length()>0?"Wi-Fi ("+s+")":"Wi-Fi";
      }
      if(ni.getType()==ConnectivityManager.TYPE_MOBILE)return "Mobile data"; return ni.getTypeName();
    }catch(Throwable e){ return "Unknown"; }
  }
  static void checkNet(){
    String n=netNow(); if(lastNet==null){ lastNet=n; return; }
    if(!n.equals(lastNet)){ log("NET",lastNet+"  \u2192  "+n); lastNet=n; }
  }

  static void sample(){
    synchronized(LK){
      Context c=ctx; checkNet();
      if(!Cells.granted(c,"android.permission.ACCESS_FINE_LOCATION"))return;
      List<Cell> cs=Cells.read(c); Cell best=Cells.best(cs);
      StringBuilder sb=new StringBuilder(); for(Cell x:cs)if(x.serving){ if(sb.length()>0)sb.append(" + "); sb.append(x.label()); }
      String now=sb.length()==0?"none":sb.toString();
      if(now.equals("none")){ noneCount++; } else noneCount=0;
      if(lastCells==null){ if(!now.equals("none"))lastCells=now; }
      else if(!now.equals(lastCells)){
        if(now.equals("none")){ if(noneCount==3){ log("CELL","Lost the serving cell (no cell info)"); lastCells="none"; } }
        else { log("CELL",lastCells.equals("none")?"Found serving cell: "+now:"Serving cell changed: "+lastCells+"  \u2192  "+now); lastCells=now; }
      }
      if(Cells.granted(c,"android.permission.READ_PHONE_STATE")){
        String t=Cells.netName(Cells.netType(c)); if(lastType==null)lastType=t; else if(!t.equals(lastType)){ log("TYPE","Network type: "+lastType+"  \u2192  "+t); lastType=t; }
      }
      String op=Cells.opName(c); if(lastOp==null)lastOp=op; else if(!op.equals(lastOp)&&op.length()>0){ log("OP","Operator: "+(lastOp.length()>0?lastOp:"none")+"  \u2192  "+op); lastOp=op; }
      if(best!=null&&best.dbm!=Cells.NA){
        if(!weak&&best.dbm<=-105){ weak=true; log("SIGNAL","Weak signal: "+best.dbm+" dBm on "+best.shortLabel()); }
        else if(weak&&best.dbm>=-100){ weak=false; log("SIGNAL","Signal recovered: "+best.dbm+" dBm on "+best.shortLabel()); }
      }
    }
  }

  static void log(String type,String msg){
    try{
      synchronized(LK){
        FileOutputStream o=new FileOutputStream(file(),true);
        o.write((System.currentTimeMillis()+"|"+type+"|"+msg.replace('\n',' ')+"\n").getBytes("UTF-8")); o.close();
        if(++writes%40==0)trim();
      }
    }catch(Throwable e){}
  }
  static void trim(){
    List<String> l=lines(); if(l.size()<=700)return;
    try{ FileOutputStream o=new FileOutputStream(file(),false); for(int i=l.size()-500;i<l.size();i++)o.write((l.get(i)+"\n").getBytes("UTF-8")); o.close(); }catch(Throwable e){}
  }
  static List<String> lines(){
    List<String> l=new ArrayList<String>();
    try{ BufferedReader r=new BufferedReader(new InputStreamReader(new FileInputStream(file()),"UTF-8")); String s; while((s=r.readLine())!=null)if(s.length()>0)l.add(s); r.close(); }catch(Throwable e){}
    return l;
  }
  static void clear(){ synchronized(LK){ try{ file().delete(); }catch(Throwable e){} } }
}

// ---------- save text files into Downloads ----------
class Exp {
  // Android 10+: Downloads/KaiNetScan via MediaStore (no permission). Older: the app's own external folder.
  static String save(Context c,String name,String mime,String text){
    try{
      byte[] data=text.getBytes("UTF-8");
      if(Build.VERSION.SDK_INT>=29){
        ContentValues v=new ContentValues(); v.put("_display_name",name); v.put("mime_type",mime); v.put("relative_path","Download/KaiNetScan");
        Uri u=c.getContentResolver().insert(Uri.parse("content://media/external/downloads"),v); if(u==null)return null;
        OutputStream o=c.getContentResolver().openOutputStream(u); o.write(data); o.close(); return "Downloads/KaiNetScan/"+name;
      }
      File d=c.getExternalFilesDir(null); if(d==null)d=c.getFilesDir(); File f=new File(d,name);
      FileOutputStream o=new FileOutputStream(f); o.write(data); o.close(); return f.getPath();
    }catch(Throwable e){ return null; }
  }
}

// ---------- dBm graph ----------
class SigGraph extends View {
  final List<Float> v=new ArrayList<Float>(); final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG); static final int MAX=60;
  SigGraph(Context c){ super(c); }
  protected void onMeasure(int w,int h){ setMeasuredDimension(MeasureSpec.getSize(w),Main.I.dp(150)); }
  void add(float x){ v.add(x); while(v.size()>MAX)v.remove(0); invalidate(); }
  protected void onDraw(Canvas c){
    float d=Main.I.d,w=getWidth(),h=getHeight()-14*d,left=36*d,lo=-130,hi=-60;
    p.setTextSize(10*d); p.setStrokeWidth(d);
    for(int i=0;i<=3;i++){ float y=h*i/3f; p.setStyle(Paint.Style.STROKE); p.setColor(Main.alpha(Main.TEXT,0x22)); c.drawLine(left,y,w,y,p);
      p.setStyle(Paint.Style.FILL); p.setColor(Main.alpha(Main.TEXT,0x99)); p.setTextAlign(Paint.Align.LEFT); c.drawText(""+Math.round(hi+(lo-hi)*i/3f),0,y+(i==0?10*d:3*d),p); }
    if(v.size()<2)return; float step=(w-left)/(MAX-1); Path line=new Path(); boolean open=false;
    for(int i=0;i<v.size();i++){ float s=v.get(i); if(Float.isNaN(s)){ open=false; continue; }
      float x=left+(MAX-v.size()+i)*step,y=h*(hi-Math.max(lo,Math.min(hi,s)))/(hi-lo); if(!open){ line.moveTo(x,y); open=true; } else line.lineTo(x,y); }
    p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2.5f*d); p.setStrokeJoin(Paint.Join.ROUND); p.setColor(Main.PRIMARY); c.drawPath(line,p);
    p.setStyle(Paint.Style.FILL); p.setStrokeWidth(d); p.setColor(Main.alpha(Main.TEXT,0x99)); p.setTextAlign(Paint.Align.RIGHT); c.drawText("dBm  (last "+v.size()*2+"s)",w,h+12*d,p);
  }
}

// ---------- pages ----------
class MobilePage extends Page {
  TextView big,sub; LinearLayout info,cells; SigGraph g; Runnable tick; volatile boolean busy; boolean asked;
  MobilePage(){ super("Mobile network"); }
  void init(){
    col.addView(m.text("Live cell and signal data from your SIM. Needs the Phone permission and Location switched on.",13,Main.SUB,false));
    LinearLayout c=m.card(); col.addView(c,m.lp(-1,-2,10));
    big=m.text("--",40,Main.TEXT,false); big.setGravity(Gravity.CENTER); c.addView(big);
    sub=m.text("Reading...",14,Main.SUB,false); sub.setGravity(Gravity.CENTER); c.addView(sub);
    g=new SigGraph(m); c.addView(g,m.lp(-1,-2,10));
    info=m.card(); col.addView(info,m.lp(-1,-2,10));
    cells=new LinearLayout(m); cells.setOrientation(LinearLayout.VERTICAL); col.addView(cells,m.lp(-1,-2,0));
    Flow f=new Flow(m); col.addView(f,m.lp(-1,-2,12));
    f.addView(m.btn("Network events",false,new Runnable(){ public void run(){ m.push(new EventsPage()); }}));
    f.addView(m.btn("Map",false,new Runnable(){ public void run(){ m.selectTab(2); }}));
    col.addView(m.text("Only the cell your phone reports is shown. Android hides some values on some phones, so a few fields may stay empty. Bands shown with a letter and number come from the phone or are worked out from the channel number.",11,Main.SUB,false),m.lp(-1,-2,10));
  }
  void open(){
    if(!Cells.granted(m,"android.permission.READ_PHONE_STATE")&&!asked){ asked=true; m.requestPermissions(new String[]{"android.permission.READ_PHONE_STATE"},2); }
    if(tick==null)tick=new Runnable(){ public void run(){ if(dead||!inited)return; refresh(); m.h.postDelayed(this,2000); }};
    m.h.removeCallbacks(tick); m.h.post(tick);
  }
  void close(){ if(tick!=null)m.h.removeCallbacks(tick); }
  void perm(){ refresh(); }
  void refresh(){
    if(busy)return; busy=true;
    Main.POOL.execute(new Runnable(){ public void run(){
      final List<Cell> l=Cells.read(m); final Cell best=Cells.best(l);
      final String op=Cells.opName(m); final int nt=Cells.netType(m);
      final boolean phone=Cells.granted(m,"android.permission.READ_PHONE_STATE"),loc=Cells.granted(m,"android.permission.ACCESS_FINE_LOCATION");
      String roam="",data=""; try{ TelephonyManager t=Cells.tm(m); roam=t.isNetworkRoaming()?"Yes":"No"; int ds=t.getDataState(); data=ds==2?"Connected":ds==1?"Connecting":ds==3?"Suspended":"Disconnected"; }catch(Throwable e){}
      final String roamF=roam,dataF=data;
      ui(new Runnable(){ public void run(){ busy=false; show(l,best,op,nt,phone,loc,roamF,dataF); }});
    }});
  }
  void show(List<Cell> l,Cell best,String op,int nt,boolean phone,boolean loc,String roam,String data){
    if(best!=null&&best.dbm!=Cells.NA){
      big.setText(best.dbm+" dBm"); big.setTextColor(Cells.qColor(best.dbm));
      sub.setText(best.shortLabel()+"  \u2022  "+Cells.quality(best.dbm)+(op.length()>0?"  \u2022  "+op:"")); g.add(best.dbm);
    } else {
      big.setText("--"); big.setTextColor(Main.SUB); g.add(Float.NaN);
      sub.setText(!loc?"Allow Location permission":!phone?"Allow the Phone permission":l.isEmpty()?"No cell info. Turn Location on, and check SIM and airplane mode.":"No registered cell reported");
    }
    info.removeAllViews(); info.addView(m.text("Network",15,Main.TEXT,true));
    info.addView(m.kv("Operator",op.length()>0?op:"--"));
    info.addView(m.kv("Network type",phone?Cells.netName(nt):"Needs Phone permission"));
    if(roam.length()>0)info.addView(m.kv("Roaming",roam));
    if(data.length()>0)info.addView(m.kv("Mobile data",data));
    info.addView(m.kv("Cells reported",""+l.size()));
    cells.removeAllViews(); int shown=0;
    for(int pass=0;pass<2;pass++)for(Cell x:l){
      if((pass==0)!=x.serving)continue; if(++shown>14)break;
      LinearLayout c=m.card(); cells.addView(c,m.lp(-1,-2,10));
      LinearLayout h=new LinearLayout(m); h.setGravity(Gravity.CENTER_VERTICAL);
      TextView t=m.text(x.shortLabel()+(x.serving?"   \u2022 serving":"   \u2022 neighbour"),15,x.serving?Main.PRIMARY:Main.TEXT,true); h.addView(t,new LinearLayout.LayoutParams(0,-2,1));
      h.addView(m.text(x.dbm==Cells.NA?"--":x.dbm+" dBm",15,Cells.qColor(x.dbm),true)); c.addView(h);
      if(x.pci!=Cells.NA)c.addView(m.kv(x.tech.startsWith("3G")?"Scrambling code":x.tech.startsWith("2G")?"BSIC":"PCI",""+x.pci));
      if(x.cid>=0)c.addView(m.kv("Cell ID",""+x.cid));
      if(x.tac!=Cells.NA)c.addView(m.kv(x.tech.startsWith("5G")||x.tech.equals("LTE")?"TAC":"LAC",""+x.tac));
      if(x.chan!=Cells.NA)c.addView(m.kv(x.tech.equals("LTE")?"EARFCN":x.tech.startsWith("5G")?"NR-ARFCN":"Channel",""+x.chan));
      if(x.qual!=Cells.NA)c.addView(m.kv("RSRQ",x.qual+" dB"));
      if(x.sinr!=Cells.NA)c.addView(m.kv("SINR",x.sinr+" dB"));
      if(x.plmn.length()>0)c.addView(m.kv("MCC-MNC",x.plmn));
    }
  }
}

class EventsPage extends Page {
  LinearLayout list; TextView count; Runnable tick; int lastN=-1;
  static final SimpleDateFormat F=new SimpleDateFormat("MMM d  HH:mm:ss",Locale.US);
  EventsPage(){ super("Network events"); }
  void init(){
    col.addView(m.text("Switches between Wi-Fi and mobile data, cell changes, network type changes and weak signal. Logged while the app is open or still in memory. A phone that has closed the app will not log.",13,Main.SUB,false));
    LinearLayout r=new LinearLayout(m); r.setGravity(Gravity.CENTER_VERTICAL); LinearLayout c=m.card(); c.addView(r); col.addView(c,m.lp(-1,-2,10));
    TextView t=m.text("Log events",15,Main.TEXT,false); r.addView(t,new LinearLayout.LayoutParams(0,-2,1));
    Switch sw=new Switch(m); sw.setChecked(Mon.on()); sw.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener(){ public void onCheckedChanged(CompoundButton b,boolean on){ Store.p().edit().putBoolean("evlog",on).apply(); }}); r.addView(sw);
    Flow f=new Flow(m); col.addView(f,m.lp(-1,-2,10));
    f.addView(m.btn("Save as text file",false,new Runnable(){ public void run(){ export(); }}));
    f.addView(m.btn("Clear",false,new Runnable(){ public void run(){ Mon.clear(); lastN=-1; render(); }}));
    count=m.text("",12,Main.SUB,false); col.addView(count,m.lp(-1,-2,8));
    list=new LinearLayout(m); list.setOrientation(LinearLayout.VERTICAL); col.addView(list,m.lp(-1,-2,4));
  }
  void open(){
    if(tick==null)tick=new Runnable(){ public void run(){ if(dead||!inited)return; render(); m.h.postDelayed(this,3000); }};
    m.h.removeCallbacks(tick); m.h.post(tick);
  }
  void close(){ if(tick!=null)m.h.removeCallbacks(tick); }
  void render(){
    List<String> l=Mon.lines(); if(l.size()==lastN)return; lastN=l.size();
    list.removeAllViews(); count.setText(l.isEmpty()?"No events yet. They appear when your connection or cell changes.":l.size()+" events (newest first)");
    int shown=0;
    for(int i=l.size()-1;i>=0&&shown<250;i--,shown++){
      String[] a=l.get(i).split("\\|",3); if(a.length<3)continue;
      LinearLayout r=m.card(); r.setPadding(m.dp(14),m.dp(10),m.dp(14),m.dp(10)); list.addView(r,m.lp(-1,-2,6));
      String ts; try{ ts=F.format(new Date(Long.parseLong(a[0]))); }catch(Exception e){ ts=a[0]; }
      int col2=a[1].equals("SIGNAL")?Main.WARN:a[1].equals("NET")?Main.PRIMARY:Main.TEXT;
      r.addView(m.text(a[1]+"   \u2022   "+ts,11,col2,true)); r.addView(m.text(a[2],14,Main.TEXT,false));
    }
  }
  void export(){
    List<String> l=Mon.lines(); if(l.isEmpty()){ m.toast("Nothing to save"); return; }
    SimpleDateFormat fm=new SimpleDateFormat("yyyy-MM-dd HH:mm:ss",Locale.US); StringBuilder s=new StringBuilder("KaiNetScan network events\n\n");
    for(String x:l){ String[] a=x.split("\\|",3); if(a.length<3)continue; String ts; try{ ts=fm.format(new Date(Long.parseLong(a[0]))); }catch(Exception e){ ts=a[0]; } s.append(ts).append("  [").append(a[1]).append("]  ").append(a[2]).append('\n'); }
    String p=Exp.save(m,"KaiNetScan-events-"+new SimpleDateFormat("yyyyMMdd-HHmmss",Locale.US).format(new Date())+".txt","text/plain",s.toString());
    m.toast(p!=null?"Saved to "+p:"Could not save the file");
  }
}
