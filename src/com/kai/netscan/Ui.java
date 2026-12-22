package com.kai.netscan;
/*
 * KaiNetScan - navigation tabs, dashboard Home, tool grid and the drawn icon set.
 */
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import java.util.*;

/** Small line icons drawn with Canvas, so the app does not depend on emoji fonts. */
class Ico extends View {
  static final int WIFI=0,PULSE=1,PORTS=2,GRID=3,POWER=4,CHART=5,TRACE=6,GLOBE=7,SWAP=8,GAUGE=9,SCORE=10,PIN=11,HEAT=12,QR=13,BARS=14,LIST=15,HUMPS=16,CLOCK=17,
    PHONE=18,TOWER=19,REC=20,ROUTE=21,CAM=22,SHIELD=23,MONITOR=24,GEAR=25,HOME=26,TOOLS=27,BELL=28,BT=29,SAT=30,BAND=31;
  final int kind; int color; final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG); final Path path=new Path();
  Ico(Context c,int k,int col){ super(c); kind=k; color=col; p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND); }
  void setColor(int c){ color=c; invalidate(); }
  void ln(Canvas c,float a,float b,float x,float y){ c.drawLine(a,b,x,y,p); }
  void poly(Canvas c,float... v){ path.reset(); path.moveTo(v[0],v[1]); for(int i=2;i<v.length;i+=2)path.lineTo(v[i],v[i+1]); c.drawPath(path,p); }
  void arc(Canvas c,float cx,float cy,float r,float st,float sw){ c.drawArc(new RectF(cx-r,cy-r,cx+r,cy+r),st,sw,false,p); }
  void dot(Canvas c,float x,float y,float r){ p.setStyle(Paint.Style.FILL); c.drawCircle(x,y,r,p); p.setStyle(Paint.Style.STROKE); }
  void ring(Canvas c,float x,float y,float r){ c.drawCircle(x,y,r,p); }
  void box(Canvas c,float l,float t,float r,float b,float rad){ c.drawRoundRect(new RectF(l,t,r,b),rad,rad,p); }
  protected void onDraw(Canvas c){
    float s=Math.min(getWidth(),getHeight())/24f; if(s<=0)return;
    c.save(); c.translate((getWidth()-24*s)/2f,(getHeight()-24*s)/2f); c.scale(s,s);
    p.setColor(color); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2f);
    switch(kind){
      case WIFI: arc(c,12,19,5,225,90); arc(c,12,19,9,225,90); arc(c,12,19,13,225,90); dot(c,12,19,1.5f); break;
      case PULSE: poly(c,2,12,7,12,9.5f,5,14,19,16.5f,12,22,12); break;
      case PORTS: box(c,3.5f,3.5f,20.5f,8.5f,1.5f); box(c,3.5f,9.5f,20.5f,14.5f,1.5f); box(c,3.5f,15.5f,20.5f,20.5f,1.5f); dot(c,7.5f,6,1); dot(c,7.5f,12,1); dot(c,7.5f,18,1); break;
      case GRID: ln(c,9,3,9,21); ln(c,15,3,15,21); ln(c,3,9,21,9); ln(c,3,15,21,15); break;
      case POWER: arc(c,12,13,7.5f,300,300); ln(c,12,3,12,12); break;
      case CHART: poly(c,3,3,3,21,21,21); poly(c,6.5f,16,10.5f,11,14,14,20,6); break;
      case TRACE: poly(c,5,18,10,12,15,15,19,6); dot(c,5,18,2); dot(c,10,12,1.6f); dot(c,15,15,1.6f); dot(c,19,6,2); break;
      case GLOBE: ring(c,12,12,9); c.drawOval(new RectF(8,3,16,21),p); ln(c,3,12,21,12); break;
      case SWAP: ln(c,4,8,20,8); poly(c,16,4,20,8,16,12); ln(c,20,16,4,16); poly(c,8,12,4,16,8,20); break;
      case GAUGE: arc(c,12,15,9,180,180); ln(c,12,15,17,9); dot(c,12,15,1.6f); break;
      case SCORE: ring(c,12,12,9); poly(c,8,12.5f,11,15.5f,16,9); break;
      case PIN: arc(c,12,10,7,150,240); poly(c,5.94f,13.5f,12,21,18.06f,13.5f); ring(c,12,10,2.5f); break;
      case HEAT: { float[] r={2.4f,1.4f,2f,1.6f,2.6f,1.4f,2f,1.4f,2.4f}; for(int i=0;i<9;i++)dot(c,6+(i%3)*6,6+(i/3)*6,r[i]); break; }
      case QR: box(c,3,3,10,10,1); box(c,14,3,21,10,1); box(c,3,14,10,21,1); dot(c,6.5f,6.5f,1.2f); dot(c,17.5f,6.5f,1.2f); dot(c,6.5f,17.5f,1.2f); dot(c,15,15,1); dot(c,19.5f,19.5f,1.4f); dot(c,19.5f,15,1); dot(c,15,19.5f,1); break;
      case BARS: p.setStrokeWidth(2.6f); ln(c,5,20,5,16); ln(c,10,20,10,12); ln(c,15,20,15,8); ln(c,20,20,20,4); break;
      case LIST: ln(c,9,6,21,6); ln(c,9,12,21,12); ln(c,9,18,21,18); dot(c,4.5f,6,1.3f); dot(c,4.5f,12,1.3f); dot(c,4.5f,18,1.3f); break;
      case HUMPS: path.reset(); path.moveTo(2,19); path.quadTo(8,3,14,19); c.drawPath(path,p); path.reset(); path.moveTo(10,19); path.quadTo(16,5,22,19); c.drawPath(path,p); break;
      case CLOCK: ring(c,12,12,9); poly(c,12,7,12,12,16,14); break;
      case PHONE: box(c,7,2.5f,17,21.5f,2.5f); ln(c,10.5f,18.5f,13.5f,18.5f); break;
      case TOWER: ln(c,12,11,12,21); ln(c,8.5f,21,15.5f,21); dot(c,12,9,1.6f); arc(c,12,9,5,-50,100); arc(c,12,9,9,-50,100); arc(c,12,9,5,130,100); arc(c,12,9,9,130,100); break;
      case REC: ring(c,12,12,9); dot(c,12,12,4); break;
      case ROUTE: path.reset(); path.moveTo(5,19); path.cubicTo(5,8,19,16,19,5); c.drawPath(path,p); dot(c,5,19,2); dot(c,19,5,2); break;
      case CAM: box(c,3,7,21,20,3); ring(c,12,13.5f,3.5f); poly(c,8,7,9.5f,4,14.5f,4,16,7); break;
      case SHIELD: path.reset(); path.moveTo(12,3); path.lineTo(20,6); path.lineTo(20,12); path.cubicTo(20,17,16,20,12,21.5f); path.cubicTo(8,20,4,17,4,12); path.lineTo(4,6); path.close(); c.drawPath(path,p); poly(c,8.5f,12,11,14.5f,15.5f,9.5f); break;
      case MONITOR: box(c,3,4,21,16,2); ln(c,12,16,12,20); ln(c,8,20,16,20); break;
      case GEAR: ring(c,12,12,3.5f); for(int i=0;i<8;i++){ double a=i*Math.PI/4; ln(c,12+(float)Math.cos(a)*6.5f,12+(float)Math.sin(a)*6.5f,12+(float)Math.cos(a)*9.5f,12+(float)Math.sin(a)*9.5f); } ring(c,12,12,6.5f); break;
      case HOME: poly(c,3,11.5f,12,3.5f,21,11.5f); poly(c,5.5f,10,5.5f,20,18.5f,20,18.5f,10); poly(c,10,20,10,14,14,14,14,20); break;
      case TOOLS: box(c,3,3,10,10,2); box(c,14,3,21,10,2); box(c,3,14,10,21,2); box(c,14,14,21,21,2); break;
      case BT: poly(c,7,7.5f,17,16.5f,12,21,12,3,17,7.5f,7,16.5f); break;
      case SAT: ring(c,12,12,3.5f); arc(c,12,12,7,-40,80); arc(c,12,12,10.5f,-40,80); arc(c,12,12,7,140,80); arc(c,12,12,10.5f,140,80); break;
      case BAND: ln(c,4,20,20,20); p.setStrokeWidth(2.6f); ln(c,6,20,6,13); ln(c,10,20,10,6); ln(c,14,20,14,10); ln(c,18,20,18,4); break;
      case BELL: arc(c,12,11,6,180,180); poly(c,18,11,18,16,20,18,4,18,6,16,6,11); arc(c,12,18,2.5f,0,180); break;
    }
    c.restore();
  }
}

class Ui {
  static View tile(String label,int ico,final Runnable r){
    final Main m=Main.I;
    LinearLayout t=new LinearLayout(m); t.setOrientation(LinearLayout.VERTICAL); t.setGravity(Gravity.CENTER_HORIZONTAL); t.setPadding(m.dp(6),m.dp(14),m.dp(6),m.dp(12));
    t.setBackground(m.rip(m.rr(Main.CARD,18)));
    FrameLayout circ=new FrameLayout(m); GradientDrawable g=new GradientDrawable(); g.setShape(GradientDrawable.OVAL); g.setColor(Main.TONAL); circ.setBackground(g);
    FrameLayout.LayoutParams ip=new FrameLayout.LayoutParams(m.dp(24),m.dp(24)); ip.gravity=Gravity.CENTER; circ.addView(new Ico(m,ico,Main.ONT),ip);
    t.addView(circ,new LinearLayout.LayoutParams(m.dp(46),m.dp(46)));
    TextView l=m.text(label,12,Main.TEXT,true); l.setGravity(Gravity.CENTER); l.setMaxLines(2); t.addView(l,m.lp(-1,-2,8));
    t.setMinimumHeight(m.dp(96)); t.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){ r.run(); }}); m.press(t); return t;
  }
  static View grid(int cols,List<View> tiles){
    TileGrid g=new TileGrid(Main.I,cols); for(View v:tiles)g.addView(v); return g;
  }
  static TextView header(String s){
    Main m=Main.I; TextView t=m.text(s,12,Main.PRIMARY,true); t.setAllCaps(true); t.setLetterSpacing(.08f); t.setPadding(m.dp(4),0,0,0); return t;
  }
  static void sec(Page pg,String title,List<View> tiles,int cols){
    Main m=Main.I; pg.col.addView(header(title),m.lp(-1,-2,18)); pg.col.addView(grid(cols,tiles),m.lp(-1,-2,6));
  }
  static Runnable go(final Page p){ return new Runnable(){ public void run(){ Main.I.push(p); }}; }
  // strongest registered cell: {dBm text, details, dBm value}
  static Object[] mobile(){
    try{
      List<Cell> l=Cells.read(Main.I); Cell b=Cells.best(l); String op=""; try{ op=Cells.tm(Main.I).getNetworkOperatorName(); }catch(Throwable e){}
      if(b==null||b.dbm==Cells.NA)return new Object[]{"--","No signal data yet. Open Cell and signal to allow permissions.",Integer.valueOf(Cells.NA)};
      return new Object[]{b.dbm+" dBm",b.shortLabel()+"  \u2022  "+Cells.quality(b.dbm)+(op!=null&&op.length()>0?"  \u2022  "+op:""),Integer.valueOf(b.dbm)};
    }catch(Throwable e){ return new Object[]{"--","Open Cell and signal to allow permissions.",Integer.valueOf(Cells.NA)}; }
  }
}

class HomePage extends Page {
  TextView ssid,sub,mdbm,minfo; LinearLayout lines; volatile boolean busy;
  HomePage(){
    super("KaiNetScan");
    col.addView(m.text("KaiNetScan",30,Main.TEXT,false));
    LinearLayout c=m.card(); col.addView(c,m.lp(-1,-2,12));
    LinearLayout top=new LinearLayout(m); top.setGravity(Gravity.CENTER_VERTICAL);
    LinearLayout t=new LinearLayout(m); t.setOrientation(LinearLayout.VERTICAL);
    ssid=m.text("Wi-Fi",20,Main.TEXT,true); sub=m.text("",13,Main.SUB,false); t.addView(ssid); t.addView(sub);
    top.addView(new Ico(m,Ico.WIFI,Main.PRIMARY),new LinearLayout.LayoutParams(m.dp(28),m.dp(28))); LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1); lp.leftMargin=m.dp(14); top.addView(t,lp);
    TextView r=m.text("\u21BB",26,Main.PRIMARY,false); r.setPadding(m.dp(10),0,m.dp(10),0); r.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){ refresh(); }}); top.addView(r);
    c.addView(top); lines=new LinearLayout(m); lines.setOrientation(LinearLayout.VERTICAL); c.addView(lines,m.lp(-1,-2,8));
    Flow f=new Flow(m); f.addView(m.btn("Scan for devices",true,new Runnable(){ public void run(){ m.push(new DevicesPage()); }})); c.addView(f,m.lp(-1,-2,10));

    ArrayList<View> q=new ArrayList<View>();
    q.add(Ui.tile("Devices",Ico.MONITOR,new Runnable(){ public void run(){ m.push(new DevicesPage()); }}));
    q.add(Ui.tile("Speed test",Ico.GAUGE,new Runnable(){ public void run(){ m.push(new SpeedPage()); }}));
    q.add(Ui.tile("Channels",Ico.HUMPS,new Runnable(){ public void run(){ m.push(new WifiPage(1)); }}));
    q.add(Ui.tile("Wi-Fi scan",Ico.WIFI,new Runnable(){ public void run(){ m.push(new WifiPage(0)); }}));
    Ui.sec(this,"Quick actions",q,4);

    col.addView(Ui.header("Mobile network"),m.lp(-1,-2,18));
    LinearLayout mc=m.card(); col.addView(mc,m.lp(-1,-2,6));
    m.tappable(mc,new Runnable(){ public void run(){ m.selectTab(3); }});
    LinearLayout row=new LinearLayout(m); row.setGravity(Gravity.CENTER_VERTICAL);
    row.addView(new Ico(m,Ico.TOWER,Main.PRIMARY),new LinearLayout.LayoutParams(m.dp(28),m.dp(28)));
    LinearLayout mt=new LinearLayout(m); mt.setOrientation(LinearLayout.VERTICAL); mdbm=m.text("--",22,Main.TEXT,true); minfo=m.text("Reading...",13,Main.SUB,false); mt.addView(mdbm); mt.addView(minfo);
    LinearLayout.LayoutParams l2=new LinearLayout.LayoutParams(0,-2,1); l2.leftMargin=m.dp(14); row.addView(mt,l2);
    row.addView(m.text("\u203A",26,Main.SUB,false)); mc.addView(row);
  }
  boolean shown;
  void open(){
    refresh(); mobile();
    if(shown)return; shown=true;
    for(int i=0;i<col.getChildCount();i++){ View v=col.getChildAt(i); v.setAlpha(0f); v.setTranslationY(m.dp(28));
      v.animate().alpha(1f).translationY(0).setStartDelay(60+i*55).setDuration(380).setInterpolator(new android.view.animation.DecelerateInterpolator(2.2f)).withLayer(); }
  }
  void perm(){ refresh(); mobile(); }
  void mobile(){
    if(busy)return; busy=true;
    Main.POOL.execute(new Runnable(){ public void run(){
      final Object[] o=Ui.mobile(); busy=false;
      ui(new Runnable(){ public void run(){ mdbm.setText((String)o[0]); mdbm.setTextColor(Cells.qColor(((Integer)o[2]).intValue())); minfo.setText((String)o[1]); }}); }});
  }
  void refresh(){
    Net.Info i=Net.info(); lines.removeAllViews();
    if(!i.on){ ssid.setText("Not connected to Wi-Fi"); sub.setText("Connect to a network to scan it"); return; }
    ssid.setText(i.ssid.length()>0?i.ssid:"Wi-Fi");
    sub.setText(i.bssid.length()>0?"Connected to "+i.bssid:"Turn on Location and allow it to show the Wi-Fi name");
    lines.addView(m.kv("Local address",i.ip)); if(i.gw.length()>0)lines.addView(m.kv("Gateway",i.gw));
    if(i.mask.length()>0)lines.addView(m.kv("Subnet","/"+Net.prefix(i.mask)+"  ("+i.mask+")"));
    lines.addView(m.kv("Signal",i.rssi+" dBm  \u2022  link "+i.link+" Mbps"));
  }
}

class ToolsPage extends Page {
  ToolsPage(){
    super("Tools"); col.addView(m.text("Tools",30,Main.TEXT,false));
    ArrayList<View> a=new ArrayList<View>();
    a.add(Ui.tile("Ping",Ico.PULSE,new Runnable(){ public void run(){ m.push(new PingPage("")); }}));
    a.add(Ui.tile("Port scan",Ico.PORTS,new Runnable(){ public void run(){ m.push(new PortPage("")); }}));
    a.add(Ui.tile("Subnet calculator",Ico.GRID,new Runnable(){ public void run(){ m.push(new SubnetPage()); }}));
    a.add(Ui.tile("Wake on LAN",Ico.POWER,new Runnable(){ public void run(){ m.push(new WolPage("")); }}));
    a.add(Ui.tile("Ping graph",Ico.CHART,new Runnable(){ public void run(){ m.push(new MonitorPage("")); }}));
    a.add(Ui.tile("Traceroute",Ico.TRACE,new Runnable(){ public void run(){ m.push(new TracePage("")); }}));
    Ui.sec(this,"Troubleshoot",a,3);
    ArrayList<View> b=new ArrayList<View>();
    b.add(Ui.tile("DNS lookup",Ico.GLOBE,new Runnable(){ public void run(){ m.push(new DnsPage()); }}));
    b.add(Ui.tile("Reverse lookup",Ico.SWAP,new Runnable(){ public void run(){ m.push(new ReversePage()); }}));
    b.add(Ui.tile("Speed test",Ico.GAUGE,new Runnable(){ public void run(){ m.push(new SpeedPage()); }}));
    b.add(Ui.tile("Network score",Ico.SCORE,new Runnable(){ public void run(){ m.push(new ScorePage()); }}));
    b.add(Ui.tile("Public IP and ISP",Ico.PIN,new Runnable(){ public void run(){ m.push(new IpInfoPage()); }}));
    Ui.sec(this,"DNS and internet",b,3);
    ArrayList<View> w=new ArrayList<View>();
    int[] wi={Ico.LIST,Ico.HUMPS,Ico.CHART,Ico.BARS};
    for(int i=0;i<4;i++){ final int n=i; w.add(Ui.tile(Wifi.TABS[i],wi[i],new Runnable(){ public void run(){ m.push(new WifiPage(n)); }})); }
    w.add(Ui.tile("Signal map",Ico.HEAT,new Runnable(){ public void run(){ m.push(new SignalMapPage()); }}));
    w.add(Ui.tile("Share by QR",Ico.QR,new Runnable(){ public void run(){ m.push(new ShareWifiPage()); }}));
    Ui.sec(this,"Wi-Fi analyzer",w,3);
    ArrayList<View> z=new ArrayList<View>();
    z.add(Ui.tile("Camera detection",Ico.CAM,new Runnable(){ public void run(){ m.push(new CameraPage()); }}));
    z.add(Ui.tile("Trusted devices",Ico.SHIELD,new Runnable(){ public void run(){ m.push(new TrustedPage()); }}));
    Ui.sec(this,"Security",z,3);
    ArrayList<View> nb=new ArrayList<View>();
    nb.add(Ui.tile("Bluetooth scan",Ico.BT,new Runnable(){ public void run(){ m.push(new BluetoothPage()); }}));
    nb.add(Ui.tile("GPS satellites",Ico.SAT,new Runnable(){ public void run(){ m.push(new GpsPage()); }}));
    Ui.sec(this,"Nearby",nb,3);
  }
}

class MobileTab extends Page {
  TextView big,sub; Runnable tick; volatile boolean busy;
  MobileTab(){
    super("Mobile"); col.addView(m.text("Mobile",30,Main.TEXT,false));
    LinearLayout c=m.card(); col.addView(c,m.lp(-1,-2,12)); m.tappable(c,new Runnable(){ public void run(){ m.push(new MobilePage()); }});
    big=m.text("--",40,Main.TEXT,false); big.setGravity(Gravity.CENTER); c.addView(big);
    sub=m.text("Reading...",14,Main.SUB,false); sub.setGravity(Gravity.CENTER); c.addView(sub);
    TextView more=m.text("Tap for full cell details",12,Main.PRIMARY,false); more.setGravity(Gravity.CENTER); c.addView(more,m.lp(-1,-2,8));
    ArrayList<View> a=new ArrayList<View>();
    a.add(Ui.tile("Cell and signal",Ico.TOWER,new Runnable(){ public void run(){ m.push(new MobilePage()); }}));
    a.add(Ui.tile("Network events",Ico.BELL,new Runnable(){ public void run(){ m.push(new EventsPage()); }}));
    a.add(Ui.tile("Saved trips",Ico.ROUTE,new Runnable(){ public void run(){ m.push(new TripsPage()); }}));
    a.add(Ui.tile("Bands and cell IDs",Ico.BAND,new Runnable(){ public void run(){ m.push(new BandsPage()); }}));
    a.add(Ui.tile("GPS satellites",Ico.SAT,new Runnable(){ public void run(){ m.push(new GpsPage()); }}));
    Ui.sec(this,"Tools",a,2);
    tick=new Runnable(){ public void run(){
      if(!busy){ busy=true; Main.POOL.execute(new Runnable(){ public void run(){ final Object[] o=Ui.mobile(); busy=false;
        ui(new Runnable(){ public void run(){ big.setText((String)o[0]); big.setTextColor(Cells.qColor(((Integer)o[2]).intValue())); sub.setText((String)o[1]); }}); }}); }
      m.h.postDelayed(this,3000); }};
  }
  void open(){ m.h.removeCallbacks(tick); m.h.post(tick); }
  void close(){ m.h.removeCallbacks(tick); }
  void perm(){ open(); }
}

/** Equal-width tile grid; every tile in a row gets the height of the tallest one. */
class TileGrid extends ViewGroup {
  final int cols,gap;
  TileGrid(Context c,int cols){ super(c); this.cols=cols; gap=Main.I.dp(8); }
  protected void onMeasure(int wm,int hm){
    int w=MeasureSpec.getSize(wm),cw=(w-(cols-1)*gap)/cols,n=getChildCount(),y=0;
    for(int i=0;i<n;i+=cols){
      int e=Math.min(n,i+cols),rh=0;
      for(int j=i;j<e;j++){ View v=getChildAt(j); v.measure(MeasureSpec.makeMeasureSpec(cw,MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(0,MeasureSpec.UNSPECIFIED)); rh=Math.max(rh,v.getMeasuredHeight()); }
      for(int j=i;j<e;j++)getChildAt(j).measure(MeasureSpec.makeMeasureSpec(cw,MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(rh,MeasureSpec.EXACTLY));
      y+=rh+(e<n?gap:0);
    }
    setMeasuredDimension(w,y);
  }
  protected void onLayout(boolean ch,int l,int t,int r,int b){
    int w=r-l,cw=(w-(cols-1)*gap)/cols,n=getChildCount(),y=0;
    for(int i=0;i<n;i+=cols){
      int e=Math.min(n,i+cols),rh=getChildAt(i).getMeasuredHeight();
      for(int j=i;j<e;j++){ int x=(j-i)*(cw+gap); getChildAt(j).layout(x,y,x+cw,y+rh); }
      y+=rh+gap;
    }
  }
}
