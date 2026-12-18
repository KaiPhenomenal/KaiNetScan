package com.kai.netscan;
import android.content.*;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import java.net.*;
import java.util.*;

class Graph extends View {
  final List<Float> v=new ArrayList<Float>(); final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG); static final int MAX=90;
  Graph(Context c){ super(c); }
  protected void onMeasure(int w,int h){ setMeasuredDimension(MeasureSpec.getSize(w),Main.I.dp(190)); }
  void add(float x){ v.add(x); while(v.size()>MAX)v.remove(0); invalidate(); }
  protected void onDraw(Canvas c){
    float d=Main.I.d,w=getWidth(),h=getHeight()-18*d,left=34*d; float max=40;
    for(float x:v)max=Math.max(max,x); max=(float)(Math.ceil(max*1.25/20)*20);
    p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(d); p.setTextSize(10*d); p.setTextAlign(Paint.Align.LEFT);
    for(int i=0;i<=4;i++){ float y=h*i/4f; p.setColor(Main.alpha(Main.TEXT,0x22)); c.drawLine(left,y,w,y,p); p.setColor(Main.alpha(Main.TEXT,0x99)); p.setStyle(Paint.Style.FILL); c.drawText(""+Math.round(max*(4-i)/4f),0,y+(i==0?10*d:3*d),p); p.setStyle(Paint.Style.STROKE); }
    if(v.isEmpty())return; float step=(w-left)/(MAX-1); Path line=new Path(),fill=new Path(); boolean open=false; float lx=0;
    for(int i=0;i<v.size();i++){ float x=left+(MAX-v.size()+i)*step, s=v.get(i);
      if(s<0){ p.setColor(Main.BAD); p.setStrokeWidth(2*d); c.drawLine(x,h-14*d,x,h,p); if(open){ fill.lineTo(lx,h); fill.close(); open=false; } continue; }
      float y=h-h*Math.min(s,max)/max;
      if(!open){ line.moveTo(x,y); fill.moveTo(x,h); fill.lineTo(x,y); open=true; } else { line.lineTo(x,y); fill.lineTo(x,y); } lx=x; }
    if(open){ fill.lineTo(lx,h); fill.close(); }
    p.setStyle(Paint.Style.FILL); p.setColor(Main.alpha(Main.PRIMARY,0x30)); c.drawPath(fill,p);
    p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2.5f*d); p.setStrokeJoin(Paint.Join.ROUND); p.setColor(Main.PRIMARY); c.drawPath(line,p);
    p.setStyle(Paint.Style.FILL); p.setColor(Main.alpha(Main.TEXT,0x99)); p.setTextAlign(Paint.Align.RIGHT); c.drawText("ms  (last "+v.size()+"s)",w,h+14*d,p);
  }
}

class MonitorPage extends Page {
  final String pre; EditText host; TextView go,stats,now; Graph g; volatile boolean running;
  MonitorPage(String p){ super("Ping graph"); pre=p; }
  void init(){
    LinearLayout r=new LinearLayout(m); r.setGravity(Gravity.CENTER_VERTICAL); Net.Info i=Net.info();
    host=m.field("Host or IP",pre.length()>0?pre:"1.1.1.1"); r.addView(host,new LinearLayout.LayoutParams(0,-2,1));
    go=m.btn("Start",true,new Runnable(){ public void run(){ toggle(); }}); LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,-2); lp.leftMargin=m.dp(8); r.addView(go,lp); col.addView(r);
    Flow f=new Flow(m); col.addView(f,m.lp(-1,-2,10));
    List<String> t=new ArrayList<String>(); if(i.gw.length()>0)t.add(i.gw); t.addAll(Arrays.asList("1.1.1.1","8.8.8.8","google.com"));
    for(final String s:t)f.addView(m.chip(s,false,new Runnable(){ public void run(){ host.setText(s); }}));
    now=m.text("--",34,Main.TEXT,false); now.setGravity(Gravity.CENTER); col.addView(now,m.lp(-1,-2,14));
    LinearLayout c=m.card(); add(c); g=new Graph(m); c.addView(g);
    stats=m.text("Tap Start. Red marks are lost packets.",13,Main.SUB,false); add(stats);
    if(pre.length()>0)toggle();
  }
  void close(){ running=false; if(go!=null)go.setText("Start"); }
  void toggle(){
    if(running){ running=false; return; }
    final String h=host.getText().toString().trim(); if(h.length()==0)return;
    running=true; go.setText("Stop"); g.v.clear(); g.invalidate(); stats.setText("Resolving...");
    Main.POOL.execute(new Runnable(){ public void run(){
      String a=h; try{ a=InetAddress.getByName(h).getHostAddress(); }catch(Exception e){ ui(new Runnable(){ public void run(){ stats.setText("Could not resolve "+h); go.setText("Start"); running=false; }}); return; }
      int sent=0,lost=0; double sum=0,min=1e9,max=0,jit=0,prev=-1;
      while(running&&!dead){
        long t0=System.currentTimeMillis(); final double ms=Net.ping(a,1); sent++;
        if(ms<0)lost++; else{ sum+=ms; min=Math.min(min,ms); max=Math.max(max,ms); if(prev>=0)jit+=Math.abs(ms-prev); prev=ms; }
        final int s=sent,l=lost,ok=sent-lost; final double avg=ok>0?sum/ok:0,mn=min,mx=max,j=ok>1?jit/(ok-1):0;
        ui(new Runnable(){ public void run(){
          g.add(ms<0?-1f:(float)ms); now.setText(ms<0?"timeout":String.format(Locale.US,"%.1f ms",ms)); now.setTextColor(ms<0?Main.BAD:Main.TEXT);
          stats.setText(String.format(Locale.US,"Sent %d   Lost %d (%.1f%%)\\nMin %.1f   Avg %.1f   Max %.1f ms   Jitter %.1f ms",s,l,100.0*l/s,ok>0?mn:0,avg,mx,j)); }});
        long wait=1000-(System.currentTimeMillis()-t0); if(wait>0)try{ Thread.sleep(wait); }catch(Exception e){}
      }
      ui(new Runnable(){ public void run(){ go.setText("Start"); }});
    }});
  }
}

class TracePage extends Page {
  final String pre; EditText host; TextView go,status; LinearLayout out; volatile boolean running;
  TracePage(String p){ super("Traceroute"); pre=p; }
  void init(){
    LinearLayout r=new LinearLayout(m); r.setGravity(Gravity.CENTER_VERTICAL); host=m.field("Host or IP",pre.length()>0?pre:"google.com"); r.addView(host,new LinearLayout.LayoutParams(0,-2,1));
    go=m.btn("Trace",true,new Runnable(){ public void run(){ toggle(); }}); LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,-2); lp.leftMargin=m.dp(8); r.addView(go,lp); col.addView(r);
    status=m.text("Shows each router between you and the target. Times are approximate.",13,Main.SUB,false); add(status);
    out=new LinearLayout(m); out.setOrientation(LinearLayout.VERTICAL); out.setLayoutTransition(m.smooth()); col.addView(out);
    if(pre.length()>0)toggle();
  }
  void close(){ if(dead)running=false; }
  static long overhead(){ long best=Long.MAX_VALUE; for(int i=0;i<2;i++){ long t=System.nanoTime(); Net.ping("127.0.0.1",1); best=Math.min(best,System.nanoTime()-t); } return best; }
  void toggle(){
    if(running){ running=false; return; }
    final String h=host.getText().toString().trim(); if(h.length()==0)return;
    running=true; go.setText("Stop"); out.removeAllViews(); status.setText("Resolving...");
    final String gw=Net.info().gw;
    Main.POOL.execute(new Runnable(){ public void run(){
      String a; try{ a=InetAddress.getByName(h).getHostAddress(); }catch(Exception e){ ui(new Runnable(){ public void run(){ status.setText("Could not resolve "+h); go.setText("Trace"); running=false; }}); return; }
      final String addr=a; ui(new Runnable(){ public void run(){ status.setText("Tracing route to "+addr+" (max 30 hops)"); }});
      long base=overhead(); int silent=0; boolean reached=false;
      for(int ttl=1;ttl<=30&&running&&!dead&&!reached;ttl++){
        String ip=null; double ms=-1;
        for(int attempt=0;attempt<2&&ip==null&&running;attempt++){
          try{
            long t=System.nanoTime(); java.lang.Process pr=new ProcessBuilder("/system/bin/ping","-c","1","-t",""+ttl,"-W","1",addr).redirectErrorStream(true).start();
            java.io.BufferedReader br=new java.io.BufferedReader(new java.io.InputStreamReader(pr.getInputStream())); String l; double rt=-1;
            while((l=br.readLine())!=null){
              java.util.regex.Matcher mt=java.util.regex.Pattern.compile("(?i)(?:bytes from|from)\\\\s+([0-9]{1,3}(?:\\\\.[0-9]{1,3}){3})").matcher(l);
              if(mt.find()){ ip=mt.group(1); if(l.toLowerCase(Locale.US).contains("bytes from")){ reached=true; int k=l.indexOf("time="); if(k>=0)try{ String x=l.substring(k+5).trim(); rt=Double.parseDouble(x.substring(0,x.indexOf(' '))); }catch(Exception e){} } }
            }
            br.close(); pr.waitFor(); ms=rt>=0?rt:Math.max(1,(System.nanoTime()-t-base)/1e6);
          }catch(Exception e){}
        }
        silent=ip==null?silent+1:0; final int hop=ttl; final String hip=ip; final double hms=ms; final boolean last=reached;
        final String note=ip==null?"":ip.equals(gw)?"your router":ip.startsWith("10.")||ip.startsWith("192.168.")||ip.matches("172\\\\.(1[6-9]|2[0-9]|3[01])\\\\..*")?"local network":ip.startsWith("100.")?"ISP (CGNAT range)":"";
        ui(new Runnable(){ public void run(){
          LinearLayout row=new LinearLayout(m); row.setPadding(0,m.dp(9),0,m.dp(9)); row.setGravity(Gravity.CENTER_VERTICAL);
          row.addView(m.text(""+hop,13,Main.SUB,false),new LinearLayout.LayoutParams(m.dp(28),-2));
          LinearLayout t=new LinearLayout(m); t.setOrientation(LinearLayout.VERTICAL);
          t.addView(m.text(hip==null?"* no reply":hip,14,hip==null?Main.SUB:last?Main.GOOD:Main.TEXT,false)); if(note.length()>0)t.addView(m.text(note,11,Main.SUB,false));
          row.addView(t,new LinearLayout.LayoutParams(0,-2,1)); if(hip!=null)row.addView(m.text(String.format(Locale.US,"%s%.0f ms",last?"":"~",hms),13,Main.PRIMARY,false));
          out.addView(row); out.addView(m.divider()); }});
        if(silent>=6)break;
      }
      final boolean ok=reached; ui(new Runnable(){ public void run(){ running=false; go.setText("Trace"); status.setText(ok?"Reached "+addr:"Stopped. Some routers don't answer, so later hops may be hidden."); }});
    }});
  }
}
