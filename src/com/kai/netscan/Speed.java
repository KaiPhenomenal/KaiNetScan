package com.kai.netscan;
import android.animation.*;
import android.content.*;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.atomic.*;
import javax.net.ssl.HttpsURLConnection;

class Gauge extends View {
  static final float[] T={0,5,10,50,100,250,500,750};
  float target,shown; long last; String label="0 Mbps",sub=""; final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
  Gauge(Context c){ super(c); }
  float frac(float v){ for(int i=0;i<T.length-1;i++)if(v<=T[i+1])return (i+(v-T[i])/(T[i+1]-T[i]))/(T.length-1); return 1f; }
  void set(float mbps,String l,String s){ target=frac(mbps); label=l; sub=s; invalidate(); }
  protected void onMeasure(int w,int h){ int x=MeasureSpec.getSize(w); setMeasuredDimension(x,(int)(x*0.82f)); }
  protected void onDraw(Canvas c){
    float d=Main.I.d,w=getWidth(),cx=w/2,cy=w*0.46f,r=w*0.36f; RectF o=new RectF(cx-r,cy-r,cx+r,cy+r);
    long now=System.nanoTime(); float dt=last==0?0.016f:Math.min(0.05f,(now-last)/1e9f); last=now;
    shown+=(target-shown)*(1f-(float)Math.exp(-dt/0.16f)); boolean more=Math.abs(target-shown)>0.0015f; if(!more)last=0;
    p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeWidth(14*d);
    p.setShader(null); p.setColor(Main.FIELD); c.drawArc(o,135,270,false,p);
    p.setShader(new SweepGradient(cx,cy,new int[]{0xff4fc3f7,0xff66bb6a,0xffb388ff,0xffff6f91,0xff4fc3f7},new float[]{0,.25f,.5f,.75f,1}));
    c.save(); c.rotate(0,cx,cy); c.drawArc(o,135,Math.max(1,270*shown),false,p); c.restore(); p.setShader(null);
    p.setStyle(Paint.Style.FILL); p.setTextAlign(Paint.Align.CENTER); p.setTextSize(11*d);
    for(int i=0;i<T.length;i++){ double a=Math.toRadians(135+270.0*i/(T.length-1)); p.setColor(Main.SUB);
      c.drawText(""+(int)T[i],(float)(cx+(r-26*d)*Math.cos(a)),(float)(cy+(r-26*d)*Math.sin(a))+4*d,p); }
    double a=Math.toRadians(135+270*shown); p.setColor(Main.TEXT); p.setStrokeWidth(4*d); p.setStyle(Paint.Style.STROKE);
    c.drawLine(cx,cy,(float)(cx+(r-48*d)*Math.cos(a)),(float)(cy+(r-48*d)*Math.sin(a)),p);
    p.setStyle(Paint.Style.FILL); c.drawCircle(cx,cy,8*d,p);
    p.setTextSize(26*d); p.setColor(Main.TEXT); c.drawText(label,cx,cy+r*0.78f,p);
    p.setTextSize(13*d); p.setColor(Main.SUB); c.drawText(sub,cx,cy+r*0.78f+22*d,p);
    if(more)postInvalidateOnAnimation();
  }
}

class SpeedPage extends Page {
  Gauge g; TextView go,res,conn; LinearLayout box; volatile boolean running; volatile String lastErr; final AtomicLong used=new AtomicLong();
  static final String HOST="https://speed.cloudflare.com/";
  SpeedPage(){ super("Speed test"); }
  void init(){
    g=new Gauge(m); col.addView(g);
    go=m.btn("Start",true,new Runnable(){ public void run(){ if(running)running=false; else start(); }}); col.addView(go,m.lp(-1,-2,4));
    res=m.text("",13,Main.SUB,false); res.setGravity(Gravity.CENTER); col.addView(res,m.lp(-1,-2,12));
    box=new LinearLayout(m); box.setOrientation(LinearLayout.VERTICAL); box.setLayoutTransition(m.smooth()); col.addView(box);
    float dl=Store.p().getFloat("dl",-1); if(dl>=0){ g.set(dl,String.format(Locale.US,"%.1f Mbps",dl),"Last download"); results(dl,Store.p().getFloat("ul",0),Store.p().getFloat("lat",0),Store.p().getFloat("jit",0),0); }
    else res.setText("Tap Start to measure your connection");
    Main.POOL.execute(new Runnable(){ public void run(){
      String ip="",colo="",loc="";
      try{ HttpsURLConnection c=(HttpsURLConnection)new URL("https://www.cloudflare.com/cdn-cgi/trace").openConnection(); c.setConnectTimeout(4000); c.setReadTimeout(4000);
        BufferedReader r=new BufferedReader(new InputStreamReader(c.getInputStream())); String l; while((l=r.readLine())!=null){ if(l.startsWith("ip="))ip=l.substring(3); if(l.startsWith("colo="))colo=l.substring(5); if(l.startsWith("loc="))loc=l.substring(4); } r.close(); }catch(Exception e){}
      final String t=ip.length()==0?"":"Public IP "+ip+(loc.length()>0?"  \u2022  "+loc:"")+(colo.length()>0?"  \u2022  Cloudflare "+colo:"");
      ui(new Runnable(){ public void run(){ if(t.length()>0){ conn=m.text(t,12,Main.SUB,false); conn.setGravity(Gravity.CENTER); col.addView(conn,2,m.lp(-1,-2,8)); } }});
    }});
  }
  void close(){ if(dead)running=false; }
  void show(final float v,final String label,final String sub){ ui(new Runnable(){ public void run(){ g.set(v,label,sub); }}); }
  View tile(String label,String value,String unit){
    LinearLayout c=m.card(); c.setGravity(Gravity.CENTER); c.addView(m.text(label,12,Main.SUB,false)); c.addView(m.text(value,24,Main.TEXT,true)); c.addView(m.text(unit,11,Main.SUB,false)); return c;
  }
  void results(float dl,float ul,float lat,float jit,long bytes){
    box.removeAllViews();
    LinearLayout r1=new LinearLayout(m),r2=new LinearLayout(m);
    String[] l={"Download","Upload","Latency","Jitter"}; String[] v={String.format(Locale.US,"%.1f",dl),ul>0?String.format(Locale.US,"%.1f",ul):"--",String.format(Locale.US,"%.0f",lat),String.format(Locale.US,"%.1f",jit)}; String[] u={"Mbps","Mbps","ms","ms"};
    for(int i=0;i<4;i++){ LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1); p.setMargins(m.dp(i%2==1?4:0),0,m.dp(i%2==0?4:0),0); (i<2?r1:r2).addView(tile(l[i],v[i],u[i]),p); }
    box.addView(r1,m.lp(-1,-2,4)); box.addView(r2,m.lp(-1,-2,8));
    if(ul<=0&&lastErr!=null)box.addView(m.text("Upload test failed: "+lastErr,12,Main.WARN,false),m.lp(-1,-2,8));
    LinearLayout c=m.card(); box.addView(c,m.lp(-1,-2,12)); c.addView(m.text("What this connection can handle",15,Main.TEXT,true));
    String[][] need={{"HD video (1080p)","8"},{"4K streaming","25"},{"Video calls","5"},{"Cloud gaming","35"},{"Large downloads (1 GB in ~"+(dl>0?Math.max(1,Math.round(8000/dl/60)):0)+" min)","0"}};
    for(int i=0;i<4;i++){ boolean ok=dl>=Float.parseFloat(need[i][1]); LinearLayout row=new LinearLayout(m); row.setPadding(0,m.dp(7),0,0);
      row.addView(m.text(need[i][0],13,Main.SUB,false),new LinearLayout.LayoutParams(0,-2,1)); row.addView(m.text(ok?"\u2713 smooth":"\u2717 may struggle",13,ok?Main.GOOD:Main.WARN,true)); c.addView(row); }
    boolean g1=lat<50&&jit<15; LinearLayout row=new LinearLayout(m); row.setPadding(0,m.dp(7),0,0);
    row.addView(m.text("Online gaming (latency "+Math.round(lat)+" ms)",13,Main.SUB,false),new LinearLayout.LayoutParams(0,-2,1)); row.addView(m.text(lat<50&&jit<15?"\u2713 smooth":"\u2717 laggy",13,g1?Main.GOOD:Main.WARN,true)); c.addView(row);
    c.addView(m.text("Downloading 1 GB would take about "+(dl>0?Math.max(1,Math.round(8000/dl/60)):0)+" min at this speed.",12,Main.SUB,false),m.lp(-1,-2,10));
    if(bytes>0)c.addView(m.text(String.format(Locale.US,"Data used by this test: %.0f MB",bytes/1e6),12,Main.SUB,false),m.lp(-1,-2,4));
    List<String[]> h=Store.list("speedhist");
    if(!h.isEmpty()){
      LinearLayout hc=m.card(); box.addView(hc,m.lp(-1,-2,12)); LinearLayout t=new LinearLayout(m); t.setGravity(Gravity.CENTER_VERTICAL);
      t.addView(m.text("History",15,Main.TEXT,true),new LinearLayout.LayoutParams(0,-2,1));
      t.addView(m.btn("Clear",false,new Runnable(){ public void run(){ Store.saveList("speedhist",new ArrayList<String[]>()); float d=Store.p().getFloat("dl",0); results(d,Store.p().getFloat("ul",0),Store.p().getFloat("lat",0),Store.p().getFloat("jit",0),0); }})); hc.addView(t);
      for(int i=h.size()-1;i>=Math.max(0,h.size()-8);i--){ String[] x=h.get(i); String[] v2=x[1].split("\\|");
        LinearLayout rr=new LinearLayout(m); rr.setPadding(0,m.dp(8),0,0);
        rr.addView(m.text(android.text.format.DateFormat.format("d MMM, h:mm a",Long.parseLong(x[0])).toString(),12,Main.SUB,false),new LinearLayout.LayoutParams(0,-2,1));
        rr.addView(m.text("\u2193 "+v2[0]+"   \u2191 "+v2[1]+"   "+v2[2]+" ms",12,Main.TEXT,false)); hc.addView(rr); }
    }
  }
  void start(){
    running=true; used.set(0); lastErr=null; go.setText("Stop"); res.setText("Measuring latency...");
    Main.POOL.execute(new Runnable(){ public void run(){
      try{
        show(0,"0 Mbps","Latency");
        List<Double> lat=new ArrayList<Double>();
        for(int i=0;i<7&&running;i++){ long t=System.nanoTime(); HttpsURLConnection c=(HttpsURLConnection)new URL(HOST+"__down?bytes=0").openConnection(); c.setConnectTimeout(5000); c.setReadTimeout(5000); c.getResponseCode(); c.getInputStream().close(); if(i>0)lat.add((System.nanoTime()-t)/1e6); }
        Collections.sort(lat); final double latency=lat.isEmpty()?0:lat.get(lat.size()/2); double jit=0; for(int i=1;i<lat.size();i++)jit+=Math.abs(lat.get(i)-lat.get(i-1)); final double jitter=lat.size()>1?jit/(lat.size()-1):0;
        ui(new Runnable(){ public void run(){ res.setText(String.format(Locale.US,"Latency %.0f ms  \u2022  jitter %.1f ms\nTesting download...",latency,jitter)); }});
        final double dl=SpeedPage.this.measure(true);
        ui(new Runnable(){ public void run(){ res.setText("Testing upload..."); }});
        final double ul=running?SpeedPage.this.measure(false):0;
        Store.p().edit().putFloat("dl",(float)dl).putFloat("ul",(float)ul).putFloat("lat",(float)latency).putFloat("jit",(float)jitter).apply();
        List<String[]> h=Store.list("speedhist"); h.add(new String[]{""+System.currentTimeMillis(),String.format(Locale.US,"%.1f|%.1f|%.0f",dl,ul,latency)}); while(h.size()>20)h.remove(0); Store.saveList("speedhist",h);
        show((float)dl,String.format(Locale.US,"%.1f Mbps",dl),"Download");
        ui(new Runnable(){ public void run(){ res.setText("Test complete"); results((float)dl,(float)ul,(float)latency,(float)jitter,used.get()); }});
      }catch(Exception e){ final String er=String.valueOf(e.getMessage()); ui(new Runnable(){ public void run(){ res.setText("Could not reach the speed test server. Check your internet connection.\n("+er+")"); }}); }
      running=false; ui(new Runnable(){ public void run(){ go.setText("Start again"); }});
    }});
  }
  double measure(final boolean down) throws Exception {
    final AtomicLong bytes=new AtomicLong(); final long end=System.nanoTime()+8_000_000_000L; final int N=down?4:3;
    for(int i=0;i<N;i++)Main.POOL.execute(new Runnable(){ public void run(){
      byte[] buf=new byte[65536]; new Random().nextBytes(buf); boolean chunked=false;
      while(running&&System.nanoTime()<end)try{
        if(down){ HttpsURLConnection c=(HttpsURLConnection)new URL(HOST+"__down?bytes=25000000").openConnection(); c.setConnectTimeout(5000); c.setReadTimeout(8000);
          InputStream in=c.getInputStream(); int n; while(running&&System.nanoTime()<end&&(n=in.read(buf))>0){ bytes.addAndGet(n); used.addAndGet(n); } in.close(); c.disconnect(); }
        else{ HttpsURLConnection c=(HttpsURLConnection)new URL(HOST+"__up").openConnection(); c.setConnectTimeout(5000); c.setReadTimeout(10000); c.setRequestMethod("POST"); c.setDoOutput(true);
          c.setRequestProperty("Content-Type","application/octet-stream"); if(chunked)c.setChunkedStreamingMode(65536); else c.setFixedLengthStreamingMode(1_000_000);
          OutputStream o=c.getOutputStream(); int sent=0; while(running&&System.nanoTime()<end&&sent<1_000_000){ int n=Math.min(buf.length,1_000_000-sent); o.write(buf,0,n); o.flush(); sent+=n; bytes.addAndGet(n); used.addAndGet(n); }
          if(sent<1_000_000){ c.disconnect(); break; } o.close(); InputStream in=c.getInputStream(); while(in.read(buf)>0){} in.close(); c.disconnect(); }
      }catch(Exception e){ lastErr=String.valueOf(e.getMessage()); if(chunked||down)break; chunked=true; }
    }});
    long t0=System.nanoTime(),lastT=t0,lastB=0,warmB=-1,warmT=0; double smooth=0;
    while(running&&System.nanoTime()<end){
      Thread.sleep(200); long now=System.nanoTime(),b=bytes.get();
      double inst=(b-lastB)*8.0/((now-lastT)/1e9)/1e6; smooth=smooth==0?inst:smooth*0.6+inst*0.4; lastB=b; lastT=now;
      if(warmB<0&&now-t0>1_000_000_000L){ warmB=b; warmT=now; }
      final float s=(float)smooth; show(s,String.format(Locale.US,"%.1f Mbps",s),down?"Download":"Upload");
    }
    long fin=System.nanoTime(),b=bytes.get(); if(warmB<0){ warmB=0; warmT=t0; }
    double secs=(fin-warmT)/1e9; return secs>0.3?(b-warmB)*8.0/secs/1e6:0;
  }
}

class Ring extends View {
  int score; float shown; long last; String label="..."; final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
  Ring(Context c){ super(c); }
  protected void onMeasure(int w,int h){ setMeasuredDimension(Main.I.dp(170),Main.I.dp(170)); }
  void settle(int sc,String l){ score=sc; label=l; last=0; invalidate(); }
  protected void onDraw(Canvas c){
    float d=Main.I.d,w=getWidth(),r=w/2-12*d; RectF o=new RectF(w/2-r,w/2-r,w/2+r,w/2+r);
    p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(12*d); p.setStrokeCap(Paint.Cap.ROUND); p.setColor(Main.FIELD); c.drawArc(o,135,270,false,p);
    long now=System.nanoTime(); float dt=last==0?0.016f:Math.min(0.05f,(now-last)/1e9f); last=now; boolean more=Math.abs(score-shown)>0.2f; if(more)shown+=(score-shown)*(1f-(float)Math.exp(-dt/0.35f)); else{ shown=score; last=0; }
    int col=shown>=85?Main.GOOD:shown>=60?Main.WARN:Main.BAD; p.setColor(col); c.drawArc(o,135,Math.max(1,270*shown/100f),false,p);
    p.setStyle(Paint.Style.FILL); p.setTextAlign(Paint.Align.CENTER); p.setColor(Main.TEXT); p.setTextSize(44*d); c.drawText(label.equals("...")?"...":""+Math.round(shown),w/2,w/2+10*d,p);
    p.setTextSize(13*d); p.setColor(Main.SUB); c.drawText(label.equals("...")?"scoring":label,w/2,w/2+34*d,p);
    if(more)postInvalidateOnAnimation();
  }
}

class ScorePage extends Page {
  Ring ring; TextView status; LinearLayout out; boolean busy;
  ScorePage(){ super("Network score"); }
  void init(){
    ring=new Ring(m); LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,-2); p.gravity=Gravity.CENTER_HORIZONTAL; col.addView(ring,p);
    status=m.text("",13,Main.SUB,false); status.setGravity(Gravity.CENTER); col.addView(status,m.lp(-1,-2,8));
    col.addView(m.btn("Measure again",false,new Runnable(){ public void run(){ measureAll(); }}),m.lp(-1,-2,10));
    out=new LinearLayout(m); out.setOrientation(LinearLayout.VERTICAL); col.addView(out); measureAll();
  }
  static class Dim { String name; int weight; double score=-1; List<String> notes=new ArrayList<String>(); Dim(String n,int w){ name=n; weight=w; } }
  void measureAll(){
    if(busy)return; busy=true; out.removeAllViews(); ring.score=0; ring.label="..."; ring.shown=0; ring.invalidate(); status.setText("Checking your network (about 15 seconds)...");
    Main.POOL.execute(new Runnable(){ public void run(){
      final Dim sec=new Dim("Security",25),health=new Dim("Connection health",25),rel=new Dim("Reliability",25),spd=new Dim("Speed",15),vul=new Dim("Exposed services",10);
      // security + vulnerabilities from last scan
      if(Store.scan.isEmpty()){ sec.score=60; sec.notes.add("No device scan yet. Scan for devices to check this."); vul.score=70; vul.notes.add("No device scan yet."); }
      else{
        double s=100,v=100; int untrusted=0;
        for(Dev d:Store.scan){
          if(!d.me&&!Store.trusted(d))untrusted++;
          for(Risk r:Risk.of(d.ports)){ if(r.sev==2){ s-=20; v-=25; sec.notes.add(d.name()+": "+r.name+" is open."); vul.notes.add(d.ip+" has "+r.name+" (port "+r.port+") open"); }
            else if(r.sev==1){ s-=6; v-=10; vul.notes.add(d.ip+" has "+r.name+" (port "+r.port+") open"); } }
        }
        int pen=Math.min(30,untrusted*3); s-=pen; if(untrusted>0)sec.notes.add(untrusted+" device(s) are not marked trusted. Review them in Trusted devices.");
        if(sec.notes.isEmpty())sec.notes.add("No serious issues in the last scan."); if(vul.notes.isEmpty())vul.notes.add("No risky open ports found.");
        sec.score=Math.max(0,s); vul.score=Math.max(0,v);
      }
      // health
      Net.Info i=Net.info();
      if(!i.on){ health.score=0; health.notes.add("Not connected to Wi-Fi."); }
      else{
        double sig=Math.max(0,Math.min(100,(i.rssi+100)*2.0)); health.notes.add("Signal "+i.rssi+" dBm"+(sig<50?" is weak. Move closer to the router.":"."));
        double gw=70; if(i.gw.length()>0){ int ok=0; double sum=0; for(int k=0;k<4;k++){ double ms=Net.ping(i.gw,1); if(ms>=0){ ok++; sum+=ms; } }
          if(ok==0){ gw=20; health.notes.add("Router did not answer ping."); } else { double avg=sum/ok; gw=(avg<10?100:avg<30?85:avg<80?60:30)*ok/4.0; health.notes.add(String.format(Locale.US,"Router ping %.0f ms, %d of 4 replies.",avg,ok)); } }
        double net=Net.ping("1.1.1.1",2)>=0||Net.ping("8.8.8.8",2)>=0?100:0; if(net==0)health.notes.add("Internet is not reachable.");
        health.score=sig*0.4+gw*0.4+net*0.2;
      }
      // reliability
      int ok=0,tot=0; List<Double> ms=new ArrayList<Double>();
      for(String h:new String[]{"1.1.1.1","8.8.8.8","9.9.9.9"})for(int k=0;k<3;k++){ tot++; double x=Net.ping(h,2); if(x>=0){ ok++; ms.add(x); } }
      double jit=0; for(int k=1;k<ms.size();k++)jit+=Math.abs(ms.get(k)-ms.get(k-1)); jit=ms.size()>1?jit/(ms.size()-1):0;
      rel.score=Math.max(0,100.0*ok/tot-(jit>30?25:jit>15?10:0)); rel.notes.add(ok+" of "+tot+" internet pings answered"+(ms.isEmpty()?".":String.format(Locale.US,", jitter %.0f ms.",jit)));
      // speed
      float dl=Store.p().getFloat("dl",-1);
      if(dl<0){ spd.score=50; spd.notes.add("No speed test yet. Run one for a better score."); }
      else{ spd.score=Math.min(100,100*Math.log10(1+dl)/Math.log10(101)); spd.notes.add(String.format(Locale.US,"Last download %.1f Mbps.",dl)); }
      final Dim[] all={sec,health,rel,spd,vul}; double total=0; for(Dim d:all)total+=d.score*d.weight/100.0; final int score=(int)Math.round(total);
      ui(new Runnable(){ public void run(){
        busy=false; ring.settle(score,score>=85?"Excellent":score>=70?"Good":score>=50?"Fair":"Poor"); status.setText("Based on live checks and your last device scan");
        for(Dim d:all){ LinearLayout c=m.card(); out.addView(c,m.lp(-1,-2,10));
          LinearLayout r=new LinearLayout(m); r.addView(m.text(d.name,15,Main.TEXT,true),new LinearLayout.LayoutParams(0,-2,1)); int sc=(int)Math.round(d.score);
          r.addView(m.text(""+sc,15,sc>=85?Main.GOOD:sc>=60?Main.WARN:Main.BAD,true)); c.addView(r);
          FrameLayout bar=new FrameLayout(m); bar.setBackground(m.rr(Main.FIELD,4)); View fill=new View(m); fill.setBackground(m.rr(sc>=85?Main.GOOD:sc>=60?Main.WARN:Main.BAD,4));
          bar.addView(fill,new FrameLayout.LayoutParams(-1,-1)); c.addView(bar,m.lp(-1,m.dp(6),8)); final int pct=sc;
          fill.setPivotX(0); fill.setScaleX(0f); fill.animate().scaleX(pct/100f).setStartDelay(200).setDuration(700).setInterpolator(new android.view.animation.DecelerateInterpolator(2f));
          c.setAlpha(0f); c.setTranslationY(m.dp(20)); c.animate().alpha(1f).translationY(0).setStartDelay(60L*out.getChildCount()).setDuration(350);
          for(String n:d.notes)c.addView(m.text(n,12,Main.SUB,false),m.lp(-1,-2,6)); }
      }});
    }});
  }
}
