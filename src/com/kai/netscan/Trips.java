package com.kai.netscan;
/*
 * KaiNetScan - trip recording with a signal-coloured route on an OpenStreetMap map, plus CSV and KML export.
 * Trip recording and KML/CSV export follow NetManager by DottoXD (GPL-3.0, github.com/DottoXD/NetManager);
 * this is a fresh, smaller implementation. Map tiles are loaded from tile.openstreetmap.org (c) OpenStreetMap contributors.
 */
import android.content.*;
import android.graphics.*;
import android.location.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.*;

class Pt {
  long t; double lat,lon; float acc,spd; int dbm=Cells.NA,qual=Cells.NA,sinr=Cells.NA,pci=Cells.NA; long cid=-1; String tech="",band="",op="";
  static final String HEAD="time_ms,lat,lon,accuracy_m,speed_mps,tech,band,pci,cell_id,rsrp_dbm,rsrq_db,sinr_db,operator";
  String csv(){
    return t+","+lat+","+lon+","+acc+","+spd+","+q(tech)+","+q(band)+","+(pci==Cells.NA?"":pci)+","+(cid<0?"":cid)+","+(dbm==Cells.NA?"":dbm)+","+(qual==Cells.NA?"":qual)+","+(sinr==Cells.NA?"":sinr)+","+q(op);
  }
  static String q(String s){ return s==null?"":s.replace(',',' ').replace('\n',' '); }
  static Pt parse(String l){
    try{
      String[] a=l.split(",",-1); if(a.length<13)return null; Pt p=new Pt();
      p.t=Long.parseLong(a[0]); p.lat=Double.parseDouble(a[1]); p.lon=Double.parseDouble(a[2]); p.acc=Float.parseFloat(a[3]); p.spd=Float.parseFloat(a[4]);
      p.tech=a[5]; p.band=a[6]; if(a[7].length()>0)p.pci=Integer.parseInt(a[7]); if(a[8].length()>0)p.cid=Long.parseLong(a[8]);
      if(a[9].length()>0)p.dbm=Integer.parseInt(a[9]); if(a[10].length()>0)p.qual=Integer.parseInt(a[10]); if(a[11].length()>0)p.sinr=Integer.parseInt(a[11]); p.op=a[12];
      return p;
    }catch(Exception e){ return null; }
  }
}

class Trips {
  static File dir(){ File d=new File(Main.I.getFilesDir(),"trips"); d.mkdirs(); return d; }
  static List<Pt> load(File f){
    List<Pt> l=new ArrayList<Pt>();
    try{ BufferedReader r=new BufferedReader(new InputStreamReader(new FileInputStream(f),"UTF-8")); String s; r.readLine(); while((s=r.readLine())!=null){ Pt p=Pt.parse(s); if(p!=null)l.add(p); } r.close(); }catch(Throwable e){}
    return l;
  }
  static double dist(List<Pt> l){ double d=0; for(int i=1;i<l.size();i++)d+=hav(l.get(i-1),l.get(i)); return d; }
  static double hav(Pt a,Pt b){
    double R=6371000,p1=Math.toRadians(a.lat),p2=Math.toRadians(b.lat),dp=p2-p1,dl=Math.toRadians(b.lon-a.lon);
    double x=Math.sin(dp/2)*Math.sin(dp/2)+Math.cos(p1)*Math.cos(p2)*Math.sin(dl/2)*Math.sin(dl/2); return 2*R*Math.atan2(Math.sqrt(x),Math.sqrt(1-x));
  }
  static String km(double m){ return m<1000?Math.round(m)+" m":String.format(Locale.US,"%.2f km",m/1000); }
  static String dur(long ms){ long s=ms/1000; return s>=3600?String.format(Locale.US,"%d:%02d:%02d",s/3600,(s%3600)/60,s%60):String.format(Locale.US,"%d:%02d",s/60,s%60); }
  static String esc(String s){ return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;"); }
  static String kmlColor(int argb){ int a=(argb>>>24)&255,r=(argb>>16)&255,g=(argb>>8)&255,b=argb&255; return String.format(Locale.US,"%02x%02x%02x%02x",a,b,g,r); }
  static String csv(List<Pt> l){ StringBuilder s=new StringBuilder(Pt.HEAD).append('\n'); for(Pt p:l)s.append(p.csv()).append('\n'); return s.toString(); }
  static String kml(String name,List<Pt> l){
    StringBuilder s=new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<kml xmlns=\"http://www.opengis.net/kml/2.2\"><Document><name>"+esc(name)+"</name>\n");
    int[] cols={0xff43a047,0xff9ccc65,0xffffca28,0xffff8a3d,0xffe53935,0xff9e9e9e};
    for(int i=0;i<6;i++)s.append("<Style id=\"s"+i+"\"><LineStyle><color>"+kmlColor(cols[i])+"</color><width>5</width></LineStyle></Style>\n");
    int i=0,n=l.size();
    while(i<n-1){
      int b=Cells.bucket(l.get(i+1).dbm); int j=i+1; double sum=0; int c=0;
      StringBuilder co=new StringBuilder(); co.append(l.get(i).lon).append(',').append(l.get(i).lat).append(",0 ");
      while(j<n&&Cells.bucket(l.get(j).dbm)==b){ Pt p=l.get(j); co.append(p.lon).append(',').append(p.lat).append(",0 "); if(p.dbm!=Cells.NA){ sum+=p.dbm; c++; } j++; }
      s.append("<Placemark><name>"+Cells.BUCKET[b]+(c>0?" (avg "+Math.round(sum/c)+" dBm)":"")+"</name><styleUrl>#s"+b+"</styleUrl><LineString><tessellate>1</tessellate><coordinates>"+co+"</coordinates></LineString></Placemark>\n");
      i=j-1;
    }
    if(n>0){ Pt a=l.get(0),z=l.get(n-1);
      s.append("<Placemark><name>Start</name><Point><coordinates>"+a.lon+","+a.lat+",0</coordinates></Point></Placemark>\n");
      s.append("<Placemark><name>End</name><Point><coordinates>"+z.lon+","+z.lat+",0</coordinates></Point></Placemark>\n"); }
    return s.append("</Document></kml>\n").toString();
  }
  static String title(File f){
    try{ String n=f.getName().replace(".csv",""); return new SimpleDateFormat("MMM d, yyyy  HH:mm",Locale.US).format(new SimpleDateFormat("yyyyMMdd_HHmmss",Locale.US).parse(n)); }catch(Exception e){ return f.getName(); }
  }
}

// ---------- shared position filter (map dot and trip recording use the same smoothed position) ----------
class Pos {
  static double lat,lon,var=-1; static long t,gpsT; static String lastKey=""; static boolean lastOk; static int rejects;
  static double dist(double a,double b,double c,double d){
    double dy=(c-a)*111320.0, dx=(d-b)*111320.0*Math.cos(Math.toRadians((a+c)/2)); return Math.sqrt(dx*dx+dy*dy);
  }
  static double sd(){ return Math.sqrt(Math.max(var,0)); }
  // a rough first position (last known fix) so the map has something to show; any real fix outweighs it
  static synchronized void seed(Location k){ if(var<0){ lat=k.getLatitude(); lon=k.getLongitude(); var=Math.pow(Math.max(k.getAccuracy(),300f),2); t=System.currentTimeMillis(); } }
  static synchronized boolean feed(Location l){
    long now=System.currentTimeMillis(); String key=l.getProvider()+"/"+l.getTime();
    if(key.equals(lastKey))return lastOk; lastKey=key; lastOk=false;
    if(l.getTime()>0&&now-l.getTime()>15000)return false;                   // stale fix
    boolean gps=LocationManager.GPS_PROVIDER.equals(l.getProvider());
    if(gps)gpsT=now; else if(now-gpsT<20000)return false;                   // GPS is working: ignore vague network fixes
    double acc=Math.max(l.getAccuracy(),3f),la=l.getLatitude(),lo=l.getLongitude();
    if(var<0||now-t>30000||var>acc*acc*400){ lat=la; lon=lo; var=acc*acc; t=now; rejects=0; lastOk=true; return true; }
    double dt=Math.max(0.2,(now-t)/1000.0), d=dist(lat,lon,la,lo);
    if(d>1.5*(sd()+acc)+6*dt&&rejects<4){ rejects++; return false; }         // sudden jump (multipath): ignore a few in a row, then accept it as real
    rejects=0;
    double q=l.hasSpeed()?(l.getSpeed()<0.8f?0.3:Math.max(4.0,l.getSpeed()*l.getSpeed()*0.5)):4.0; // standing still: smooth hard
    var+=dt*q; double k=var/(var+acc*acc); lat+=k*(la-lat); lon+=k*(lo-lon); var=(1-k)*var; t=now; lastOk=true; return true;
  }
}

// ---------- recorder (runs while the app process is alive) ----------
class Rec {
  static volatile boolean on; static File file; static final List<Pt> pts=new CopyOnWriteArrayList<Pt>(); static long startT,lastT; static LocationListener ll; static String err="";
  static boolean start(Context c){
    if(on)return true; err="";
    if(!Cells.granted(c,"android.permission.ACCESS_FINE_LOCATION")){ err="Allow Location permission first"; return false; }
    LocationManager lm=(LocationManager)c.getSystemService(Context.LOCATION_SERVICE);
    if(!lm.isProviderEnabled(LocationManager.GPS_PROVIDER)){ err="Turn Location (GPS) on first"; return false; }
    try{
      file=new File(Trips.dir(),new SimpleDateFormat("yyyyMMdd_HHmmss",Locale.US).format(new Date())+".csv");
      FileOutputStream o=new FileOutputStream(file); o.write((Pt.HEAD+"\n").getBytes("UTF-8")); o.close();
    }catch(Throwable e){ err="Could not create the trip file"; return false; }
    pts.clear(); startT=System.currentTimeMillis(); lastT=0;
    final Context app=c.getApplicationContext();
    ll=new LocationListener(){
      public void onLocationChanged(final Location loc){
        long now=System.currentTimeMillis(); if(now-lastT<2000||loc.getAccuracy()>60)return;
        if(!Pos.feed(loc)||Pos.sd()>45)return;
        double pla,plo,psd; synchronized(Pos.class){ pla=Pos.lat; plo=Pos.lon; psd=Pos.sd(); }
        Pt lp=pts.isEmpty()?null:pts.get(pts.size()-1); boolean still=!loc.hasSpeed()||loc.getSpeed()<1f;
        if(lp!=null&&still&&Pos.dist(lp.lat,lp.lon,pla,plo)<Math.max(6.0,psd))return;   // not moving: do not draw wobble
        lastT=now; final double fla=pla,flo=plo; final float fsd=(float)psd;
        Main.POOL.execute(new Runnable(){ public void run(){
          Pt p=new Pt(); p.t=System.currentTimeMillis(); p.lat=fla; p.lon=flo; p.acc=fsd; p.spd=loc.hasSpeed()?loc.getSpeed():0;
          Cell b=Cells.best(Cells.read(app)); if(b!=null){ p.dbm=b.dbm; p.qual=b.qual; p.sinr=b.sinr; p.pci=b.pci; p.cid=b.cid; p.tech=b.tech; p.band=b.band; }
          p.op=Cells.opName(app);
          try{ synchronized(Rec.class){ if(!on)return; FileOutputStream o=new FileOutputStream(file,true); o.write((p.csv()+"\n").getBytes("UTF-8")); o.close(); pts.add(p); } }catch(Throwable e){}
        }});
      }
      public void onStatusChanged(String p,int s,Bundle b){} public void onProviderEnabled(String p){} public void onProviderDisabled(String p){}
    };
    try{ lm.requestLocationUpdates(LocationManager.GPS_PROVIDER,1000,0,ll); }catch(Throwable e){ err="Could not start GPS"; return false; }
    on=true; return true;
  }
  static void stop(Context c){
    synchronized(Rec.class){ on=false; }
    try{ if(ll!=null)((LocationManager)c.getSystemService(Context.LOCATION_SERVICE)).removeUpdates(ll); }catch(Throwable e){} ll=null;
    if(file!=null&&pts.size()<2){ file.delete(); }
  }
}

// ---------- map ----------
class MapView extends View {
  double lat=23.8103,lon=90.4125,meLat=Double.NaN,meLon,meAcc; float zoom=12; final List<Pt> route=new ArrayList<Pt>(); boolean follow,fabOn; int hdp=360; final RectF fab=new RectF(); android.animation.ValueAnimator anim;
  final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG); final Paint bp=new Paint(Paint.FILTER_BITMAP_FLAG);
  static final android.util.LruCache<String,Bitmap> CACHE=new android.util.LruCache<String,Bitmap>(90);
  static final Set<String> LOADING=Collections.synchronizedSet(new HashSet<String>()); static final Map<String,Long> FAILED=new ConcurrentHashMap<String,Long>();
  static final ExecutorService TILES=Executors.newFixedThreadPool(4,new ThreadFactory(){ public Thread newThread(Runnable r){ Thread t=new Thread(r); t.setDaemon(true); return t; }});
  final GestureDetector gd; final ScaleGestureDetector sg; float ts;

  MapView(Context c){
    super(c); ts=Math.max(1f,Main.I.d*0.6f);
    gd=new GestureDetector(c,new GestureDetector.SimpleOnGestureListener(){
      public boolean onScroll(MotionEvent a,MotionEvent b,float dx,float dy){
        follow=false; int z=zi(); double T=256*ts*Math.pow(2,zoom-z);
        double cx=tx(lon,z)+dx/T,cy=ty(lat,z)+dy/T; lon=lonOf(cx,z); lat=Math.max(-84,Math.min(84,latOf(cy,z))); invalidate(); return true; }
      public boolean onDoubleTap(MotionEvent e){ zoom=Math.min(20,zoom+1); invalidate(); return true; }
      public boolean onSingleTapUp(MotionEvent e){ if(fabOn&&fab.contains(e.getX(),e.getY())){ locate(); return true; } return false; }
    });
    sg=new ScaleGestureDetector(c,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
      public boolean onScale(ScaleGestureDetector d){ zoom=(float)Math.max(3,Math.min(20,zoom+Math.log(d.getScaleFactor())/Math.log(2))); invalidate(); return true; }
    });
  }
  protected void onMeasure(int w,int h){ setMeasuredDimension(MeasureSpec.getSize(w),Main.I.dp(hdp)); }
  int zi(){ return Math.max(2,Math.min(19,Math.round(zoom))); }
  static double tx(double lon,int z){ return (lon+180)/360*(1<<z); }
  static double ty(double lat,int z){ double r=Math.toRadians(lat); return (1-Math.log(Math.tan(r)+1/Math.cos(r))/Math.PI)/2*(1<<z); }
  static double lonOf(double x,int z){ return x/(1<<z)*360-180; }
  static double latOf(double y,int z){ double n=Math.PI-2*Math.PI*y/(1<<z); return Math.toDegrees(Math.atan(Math.sinh(n))); }
  public boolean onTouchEvent(MotionEvent e){
    if(e.getActionMasked()==MotionEvent.ACTION_DOWN&&getParent()!=null)getParent().requestDisallowInterceptTouchEvent(true);
    sg.onTouchEvent(e); if(!sg.isInProgress())gd.onTouchEvent(e); return true;
  }
  // Google-style "my location": centre on the blue dot and zoom in close, smoothly.
  void locate(){
    if(Double.isNaN(meLat)){ Main.I.toast("Waiting for your location..."); return; }
    follow=true; final double la0=lat,lo0=lon; final float z0=zoom; final double la1=meLat,lo1=meLon; final float z1=Math.max(19.5f,zoom);
    if(anim!=null)anim.cancel(); anim=android.animation.ValueAnimator.ofFloat(0f,1f); anim.setDuration(900); anim.setInterpolator(new android.view.animation.DecelerateInterpolator(2f));
    anim.addUpdateListener(new android.animation.ValueAnimator.AnimatorUpdateListener(){ public void onAnimationUpdate(android.animation.ValueAnimator a){
      float f=((Float)a.getAnimatedValue()).floatValue(); lat=la0+(la1-la0)*f; lon=lo0+(lo1-lo0)*f; zoom=z0+(z1-z0)*f; invalidate(); }});
    anim.start();
  }
  void zoomBy(float d){ zoom=Math.max(3,Math.min(20,zoom+d)); invalidate(); }
  void center(double la,double lo){ lat=la; lon=lo; invalidate(); }
  void fit(){
    if(route.isEmpty()||getWidth()==0){ return; }
    double a=90,b=-90,c=180,d=-180; for(Pt q:route){ a=Math.min(a,q.lat); b=Math.max(b,q.lat); c=Math.min(c,q.lon); d=Math.max(d,q.lon); }
    lat=(a+b)/2; lon=(c+d)/2;
    double dx=tx(d,0)-tx(c,0),dy=Math.abs(ty(a,0)-ty(b,0)); double zx=dx<=0?18:Math.log(0.8*getWidth()/(dx*256*ts))/Math.log(2),zy=dy<=0?18:Math.log(0.8*getHeight()/(dy*256*ts))/Math.log(2);
    zoom=(float)Math.max(3,Math.min(18,Math.min(zx,zy))); invalidate();
  }
  float[] sp(double la,double lo){
    int z=zi(); double T=256*ts*Math.pow(2,zoom-z); return new float[]{(float)(getWidth()/2.0+(tx(lo,z)-tx(lon,z))*T),(float)(getHeight()/2.0+(ty(la,z)-ty(lat,z))*T)};
  }
  Bitmap tile(final int z,final int x,final int y){
    final String key=z+"/"+x+"/"+y; Bitmap b=CACHE.get(key); if(b!=null)return b;
    Long f=FAILED.get(key); if(f!=null&&System.currentTimeMillis()-f<15000)return null;
    if(!LOADING.add(key))return null;
    TILES.execute(new Runnable(){ public void run(){
      Bitmap bm=null;
      try{
        File fl=new File(Main.I.getCacheDir(),"tiles/"+z+"/"+x+"/"+y+".png");
        if(fl.exists())bm=BitmapFactory.decodeFile(fl.getPath());
        if(bm==null){
          java.net.HttpURLConnection h=(java.net.HttpURLConnection)new java.net.URL("https://tile.openstreetmap.org/"+z+"/"+x+"/"+y+".png").openConnection();
          h.setRequestProperty("User-Agent","KaiNetScan/7.0 (+https://github.com/KaiPhenomenal/KaiNetScan)"); h.setConnectTimeout(8000); h.setReadTimeout(8000);
          if(h.getResponseCode()==200){
            InputStream in=h.getInputStream(); ByteArrayOutputStream bo=new ByteArrayOutputStream(); byte[] buf=new byte[8192]; int n; while((n=in.read(buf))>0)bo.write(buf,0,n); in.close();
            byte[] d=bo.toByteArray(); bm=BitmapFactory.decodeByteArray(d,0,d.length);
            if(bm!=null){ fl.getParentFile().mkdirs(); FileOutputStream o=new FileOutputStream(fl); o.write(d); o.close(); }
          }
          h.disconnect();
        }
      }catch(Throwable e){}
      if(bm!=null){ CACHE.put(key,bm); FAILED.remove(key); } else FAILED.put(key,System.currentTimeMillis());
      LOADING.remove(key); postInvalidate();
    }});
    return null;
  }
  protected void onDraw(Canvas c){
    float d=Main.I.d,w=getWidth(),h=getHeight(); c.drawColor(0xffe6e2da);
    int z=zi(); double T=256*ts*Math.pow(2,zoom-z); double cx=tx(lon,z),cy=ty(lat,z); int n=1<<z;
    int i0=(int)Math.floor(cx-w/2/T),i1=(int)Math.floor(cx+w/2/T),j0=(int)Math.floor(cy-h/2/T),j1=(int)Math.floor(cy+h/2/T);
    for(int j=j0;j<=j1;j++){ if(j<0||j>=n)continue; for(int i=i0;i<=i1;i++){
      float x=(float)(w/2+(i-cx)*T),y=(float)(h/2+(j-cy)*T); int iw=((i%n)+n)%n; Bitmap b=tile(z,iw,j);
      if(b!=null)c.drawBitmap(b,null,new RectF(x,y,(float)(x+T+1),(float)(y+T+1)),bp);
    }}
    // route coloured by signal
    p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeWidth(5*d);
    List<Pt> r=route; float[] prev=null; Pt pp=null;
    for(int k=0;k<r.size();k++){ Pt q=r.get(k); float[] s=sp(q.lat,q.lon); if(prev!=null){ p.setColor(Cells.mapColor(q.dbm)); c.drawLine(prev[0],prev[1],s[0],s[1],p); } prev=s; pp=q; }
    p.setStyle(Paint.Style.FILL);
    if(!r.isEmpty()){ float[] s0=sp(r.get(0).lat,r.get(0).lon); p.setColor(0xffffffff); c.drawCircle(s0[0],s0[1],8*d,p); p.setColor(0xff1b5e20); c.drawCircle(s0[0],s0[1],5*d,p);
      if(pp!=null){ float[] s1=sp(pp.lat,pp.lon); p.setColor(0xffffffff); c.drawCircle(s1[0],s1[1],9*d,p); p.setColor(0xff1565c0); c.drawCircle(s1[0],s1[1],6*d,p); } }
    if(!Double.isNaN(meLat)){
      float[] m0=sp(meLat,meLon); double mpp=40075016.686*Math.cos(Math.toRadians(meLat))/(256*ts*Math.pow(2,zoom)); float rad=(float)(meAcc/mpp);
      if(rad>10*d){ p.setColor(0x221565c0); c.drawCircle(m0[0],m0[1],rad,p); }
      p.setColor(0xffffffff); c.drawCircle(m0[0],m0[1],10*d,p); p.setColor(0xff1976d2); c.drawCircle(m0[0],m0[1],7*d,p);
    }
    if(fabOn){
      float fx=w-32*d,fy=h-70*d,fr=22*d; fab.set(fx-fr,fy-fr,fx+fr,fy+fr);
      p.setStyle(Paint.Style.FILL); p.setColor(0x33000000); c.drawCircle(fx,fy+2*d,fr+1*d,p); p.setColor(0xffffffff); c.drawCircle(fx,fy,fr,p);
      int ic=follow?0xff1976d2:0xff555555; p.setColor(ic); c.drawCircle(fx,fy,3.5f*d,p);
      p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2*d); p.setStrokeCap(Paint.Cap.ROUND); c.drawCircle(fx,fy,8*d,p);
      c.drawLine(fx,fy-13*d,fx,fy-9.5f*d,p); c.drawLine(fx,fy+9.5f*d,fx,fy+13*d,p); c.drawLine(fx-13*d,fy,fx-9.5f*d,fy,p); c.drawLine(fx+9.5f*d,fy,fx+13*d,fy,p);
      p.setStyle(Paint.Style.FILL);
    }
    p.setTextSize(10*d); p.setTextAlign(Paint.Align.RIGHT); String at="\u00a9 OpenStreetMap contributors"; float tw=p.measureText(at);
    p.setColor(0xccffffff); c.drawRect(w-tw-10*d,h-17*d,w,h,p); p.setColor(0xff333333); c.drawText(at,w-4*d,h-5*d,p);
  }
  static void clearCache(){ CACHE.evictAll(); del(new File(Main.I.getCacheDir(),"tiles")); }
  static void del(File f){ if(f.isDirectory()){ File[] l=f.listFiles(); if(l!=null)for(File x:l)del(x); } f.delete(); }
}

// ---------- pages ----------
class MapPage extends Page {
  MapView map; TextView stats,state; TextView go; Runnable tick; boolean centered; LocationListener ml;
  MapPage(){ super("Map"); }
  void init(){
    col.addView(m.text("Map",30,Main.TEXT,false));
    map=new MapView(m); map.fabOn=true; map.hdp=400; col.addView(map,m.lp(-1,-2,10));
    LinearLayout r=new LinearLayout(m); col.addView(r,m.lp(-1,-2,6));
    r.addView(m.btn("+",false,new Runnable(){ public void run(){ map.zoomBy(1); }})); r.addView(m.btn("\u2212",false,new Runnable(){ public void run(){ map.zoomBy(-1); }}));
    r.addView(m.btn("Follow me",false,new Runnable(){ public void run(){ map.locate(); }}));
    r.addView(m.btn("Fit route",false,new Runnable(){ public void run(){ map.follow=false; map.fit(); }}));
    LinearLayout leg=new LinearLayout(m); col.addView(leg,m.lp(-1,-2,8)); int[] lv={-80,-90,-100,-110,-120}; String[] ln={"Excellent","Good","Fair","Poor","Very poor"};
    for(int i=0;i<5;i++){ LinearLayout it=new LinearLayout(m); it.setGravity(Gravity.CENTER_VERTICAL); View dot=new View(m); dot.setBackground(m.rr(Cells.mapColor(lv[i]),10));
      it.addView(dot,new LinearLayout.LayoutParams(m.dp(10),m.dp(10))); TextView t=m.text(ln[i],11,Main.SUB,false); t.setPadding(m.dp(4),0,0,0); it.addView(t); leg.addView(it,new LinearLayout.LayoutParams(0,-2,1)); }
    LinearLayout c=m.card(); col.addView(c,m.lp(-1,-2,12));
    LinearLayout hd=new LinearLayout(m); hd.setGravity(Gravity.CENTER_VERTICAL); c.addView(hd);
    hd.addView(new Ico(m,Ico.REC,Main.PRIMARY),new LinearLayout.LayoutParams(m.dp(22),m.dp(22)));
    TextView ht=m.text("Record a trip",16,Main.TEXT,true); ht.setPadding(m.dp(10),0,0,0); hd.addView(ht);
    c.addView(m.text("Logs your GPS position and mobile signal every couple of seconds and colours the route by signal strength. Keep the app open and the screen on while recording.",12,Main.SUB,false),m.lp(-1,-2,6));
    state=m.text("",15,Main.TEXT,true); stats=m.text("",13,Main.SUB,false); c.addView(state,m.lp(-1,-2,10)); c.addView(stats,m.lp(-1,-2,4));
    Flow f=new Flow(m); c.addView(f,m.lp(-1,-2,12));
    go=m.btn(Rec.on?"Stop recording":"Start recording",true,new Runnable(){ public void run(){ toggle(); }}); f.addView(go);
    f.addView(m.btn("Saved trips",false,new Runnable(){ public void run(){ m.push(new TripsPage()); }}));
    Flow f2=new Flow(m); col.addView(f2,m.lp(-1,-2,10));
    f2.addView(m.btn("Clear map cache",false,new Runnable(){ public void run(){ MapView.clearCache(); m.toast("Map cache cleared"); }}));
    col.addView(m.text("Map tiles come from OpenStreetMap over the internet and are cached on the phone. Offline you still get the coloured route, just no map behind it. Two fingers zoom, one finger moves the map.",11,Main.SUB,false),m.lp(-1,-2,10));
  }
  Pt last(){ return Rec.pts.isEmpty()?null:Rec.pts.get(Rec.pts.size()-1); }
  void toggle(){
    if(Rec.on){ int n=Rec.pts.size(); Rec.stop(m); go.setText("Start recording"); m.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); m.toast(n>=2?"Trip saved ("+n+" points)":"Trip too short, not saved"); }
    else if(Rec.start(m)){ go.setText("Stop recording"); map.follow=true; m.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); }
    else m.toast(Rec.err);
    refresh();
  }
  void open(){
    if(Rec.on)m.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    startLoc();
    if(tick==null)tick=new Runnable(){ public void run(){ if(dead||!inited)return; refresh(); m.h.postDelayed(this,1500); }};
    m.h.removeCallbacks(tick); m.h.post(tick);
  }
  void close(){ if(tick!=null)m.h.removeCallbacks(tick); m.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); stopLoc(); }
  void perm(){ startLoc(); refresh(); }
  // shows your own position on the map even when not recording
  void startLoc(){
    if(ml!=null||!Cells.granted(m,"android.permission.ACCESS_FINE_LOCATION"))return;
    LocationManager lm=(LocationManager)m.getSystemService(Context.LOCATION_SERVICE);
    ml=new LocationListener(){
      public void onLocationChanged(Location l){ pick(l); }
      public void onStatusChanged(String p,int s,Bundle b){} public void onProviderEnabled(String p){} public void onProviderDisabled(String p){}
    };
    try{
      for(String pv:new String[]{LocationManager.NETWORK_PROVIDER,LocationManager.GPS_PROVIDER}){
        if(!lm.isProviderEnabled(pv))continue; Location k=lm.getLastKnownLocation(pv); if(k!=null&&!centered){ Pos.seed(k); setMe(k); }
        lm.requestLocationUpdates(pv,1000,0,ml);
      }
    }catch(Throwable e){}
  }
  void stopLoc(){ try{ if(ml!=null)((LocationManager)m.getSystemService(Context.LOCATION_SERVICE)).removeUpdates(ml); }catch(Throwable e){} ml=null; }
  // Network fixes are coarse and jump around (hundreds of metres). Once GPS is working, ignore them,
  // and ignore any fix that is clearly less accurate than the one we already show.
  long gpsT,okT,fT; double fLat,fLon,fVar=-1;
  void pick(Location l){ if(Pos.feed(l))setMe(l); }
  void setMe(Location l){
    if(map==null)return;
    // Kalman-style smoothing: a fix counts in proportion to its accuracy, so a vague network fix cannot drag a good GPS position around.
    synchronized(Pos.class){ map.meLat=Pos.lat; map.meLon=Pos.lon; map.meAcc=(float)Pos.sd(); }
    if(!centered){ centered=true; map.lat=map.meLat; map.lon=map.meLon; map.zoom=16; map.follow=true; map.invalidate(); return; }
    if(map.follow&&(map.anim==null||!map.anim.isRunning())){ map.lat=map.meLat; map.lon=map.meLon; }
    map.invalidate();
  }
  void refresh(){
    List<Pt> l=Rec.on?new ArrayList<Pt>(Rec.pts):new ArrayList<Pt>(); map.route.clear(); map.route.addAll(l); Pt q=last();
    map.invalidate();
    go.setText(Rec.on?"Stop recording":"Start recording");
    if(Rec.on){ state.setText("Recording  \u2022  "+Trips.dur(System.currentTimeMillis()-Rec.startT)); state.setTextColor(Main.BAD); }
    else { state.setText("Not recording"); state.setTextColor(Main.TEXT); }
    stats.setText(l.isEmpty()?(Rec.on?"Waiting for a GPS fix. Go outside or near a window.":Double.isNaN(map.meLat)?"Finding your location... Turn Location on and allow it for this app.":"The blue dot is you. Press Start to record a trip."):
      l.size()+" points  \u2022  "+Trips.km(Trips.dist(l))+"\nNow: "+(q.dbm==Cells.NA?"no signal data":q.dbm+" dBm  \u2022  "+q.tech+" "+q.band)+(q.op.length()>0?"  \u2022  "+q.op:""));
  }
}

class TripsPage extends Page {
  LinearLayout list;
  TripsPage(){ super("Saved trips"); }
  void init(){ list=new LinearLayout(m); list.setOrientation(LinearLayout.VERTICAL); col.addView(list); }
  void open(){ load(); }
  void load(){
    list.removeAllViews(); list.addView(m.text("Loading...",13,Main.SUB,false));
    Main.POOL.execute(new Runnable(){ public void run(){
      File[] fs=Trips.dir().listFiles(); final List<Object[]> rows=new ArrayList<Object[]>();
      if(fs!=null){ Arrays.sort(fs,new Comparator<File>(){ public int compare(File a,File b){ return b.getName().compareTo(a.getName()); }});
        for(File f:fs){ if(!f.getName().endsWith(".csv"))continue; List<Pt> l=Trips.load(f); rows.add(new Object[]{f,l}); } }
      ui(new Runnable(){ public void run(){
        list.removeAllViews(); if(rows.isEmpty()){ list.addView(m.text("No saved trips yet. Open the Map and press Start recording.",14,Main.SUB,false)); return; }
        for(Object[] o:rows){ @SuppressWarnings("unchecked") final List<Pt> l=(List<Pt>)o[1]; final File f=(File)o[0];
          LinearLayout c=m.card(); list.addView(c,m.lp(-1,-2,10)); c.addView(m.text(Trips.title(f),16,Main.TEXT,true));
          double avg=0; int n=0; for(Pt p:l)if(p.dbm!=Cells.NA){ avg+=p.dbm; n++; }
          long dur=l.size()>1?l.get(l.size()-1).t-l.get(0).t:0;
          c.addView(m.text(l.size()+" points  \u2022  "+Trips.km(Trips.dist(l))+"  \u2022  "+Trips.dur(dur)+(n>0?"  \u2022  avg "+Math.round(avg/n)+" dBm":""),13,Main.SUB,false),m.lp(-1,-2,4));
          m.tappable(c,new Runnable(){ public void run(){ m.push(new TripViewPage(f)); }}); }
      }});
    }});
  }
}

class TripViewPage extends Page {
  final File f; List<Pt> l=new ArrayList<Pt>(); MapView map; LinearLayout sum;
  TripViewPage(File f){ super("Trip"); this.f=f; }
  void init(){
    col.addView(m.text(Trips.title(f),20,Main.TEXT,false));
    map=new MapView(m); col.addView(map,m.lp(-1,-2,10));
    sum=m.card(); col.addView(sum,m.lp(-1,-2,10));
    Flow b=new Flow(m); col.addView(b,m.lp(-1,-2,10));
    b.addView(m.btn("Save KML",true,new Runnable(){ public void run(){ save("kml"); }}));
    b.addView(m.btn("Save CSV",false,new Runnable(){ public void run(){ save("csv"); }}));
    b.addView(m.btn("Delete",false,new Runnable(){ public void run(){
      new android.app.AlertDialog.Builder(m).setTitle("Delete this trip?").setNegativeButton("Cancel",null).setPositiveButton("Delete",new DialogInterface.OnClickListener(){ public void onClick(DialogInterface d,int w){ f.delete(); m.pop(); }}).show(); }}));
    col.addView(m.text("KML opens in Google Earth. Each coloured stretch is its own line, so the route keeps its signal colours there too. CSV opens in Excel or Sheets.",11,Main.SUB,false),m.lp(-1,-2,10));
    Main.POOL.execute(new Runnable(){ public void run(){ final List<Pt> x=Trips.load(f); ui(new Runnable(){ public void run(){ l=x; map.route.addAll(x); summary(); map.post(new Runnable(){ public void run(){ map.fit(); }}); }}); }});
  }
  void summary(){
    sum.removeAllViews(); if(l.size()<2){ sum.addView(m.text("This trip has too few points.",14,Main.SUB,false)); return; }
    double d=Trips.dist(l); long dur=l.get(l.size()-1).t-l.get(0).t; int mn=0,mx=-999,n=0; double avg=0; int[] bk=new int[6]; Map<String,Integer> tech=new TreeMap<String,Integer>();
    mn=0; for(Pt p:l){ bk[Cells.bucket(p.dbm)]++; if(p.dbm!=Cells.NA){ n++; avg+=p.dbm; mn=Math.min(mn,p.dbm); mx=Math.max(mx,p.dbm); } String k=p.tech.length()>0?p.tech+(p.band.length()>0?" "+p.band:""):"unknown"; Integer c=tech.get(k); tech.put(k,c==null?1:c+1); }
    sum.addView(m.text("Summary",15,Main.TEXT,true));
    sum.addView(m.kv("Distance",Trips.km(d))); sum.addView(m.kv("Duration",Trips.dur(dur))); if(dur>0)sum.addView(m.kv("Average speed",String.format(Locale.US,"%.1f km/h",d/(dur/1000.0)*3.6)));
    if(n>0){ sum.addView(m.kv("Signal average",Math.round(avg/n)+" dBm")); sum.addView(m.kv("Best / worst",mx+" / "+mn+" dBm")); }
    sum.addView(m.text("Time at each signal level",12,Main.SUB,false),m.lp(-1,-2,8));
    for(int i=0;i<6;i++)if(bk[i]>0)sum.addView(m.kv(Cells.BUCKET[i],Math.round(bk[i]*100f/l.size())+"%"));
    sum.addView(m.text("Network used",12,Main.SUB,false),m.lp(-1,-2,8));
    for(Map.Entry<String,Integer> e:tech.entrySet())sum.addView(m.kv(e.getKey(),Math.round(e.getValue()*100f/l.size())+"%"));
  }
  void save(String kind){
    if(l.size()<2){ m.toast("Nothing to save"); return; }
    String base="KaiNetScan-trip-"+f.getName().replace(".csv","");
    String p=kind.equals("kml")?Exp.save(m,base+".kml","application/vnd.google-earth.kml+xml",Trips.kml("KaiNetScan trip "+Trips.title(f),l)):Exp.save(m,base+".csv","text/csv",Trips.csv(l));
    m.toast(p!=null?"Saved to "+p:"Could not save the file");
  }
}
