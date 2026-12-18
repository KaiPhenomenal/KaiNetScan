package com.kai.netscan;
import android.content.*;
import android.graphics.*;
import android.net.wifi.*;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.net.*;
import java.util.*;
import javax.net.ssl.HttpsURLConnection;
import org.json.JSONObject;

class QrView extends View {
  boolean[][] q; final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
  QrView(Context c){ super(c); }
  protected void onMeasure(int w,int h){ int s=Math.min(MeasureSpec.getSize(w),Main.I.dp(300)); setMeasuredDimension(s,s); }
  protected void onDraw(Canvas c){
    float w=getWidth(); p.setColor(0xffffffff); c.drawRoundRect(new RectF(0,0,w,w),16*Main.I.d,16*Main.I.d,p);
    if(q==null)return; int n=q.length; float cell=(w-2*20*Main.I.d)/n, o=20*Main.I.d; p.setColor(0xff111111);
    for(int y=0;y<n;y++)for(int x=0;x<n;x++)if(q[y][x])c.drawRect(o+x*cell,o+y*cell,o+(x+1)*cell+.6f,o+(y+1)*cell+.6f,p);
  }
}

class ShareWifiPage extends Page {
  EditText ssid,pass; QrView qr; TextView msg; int sec=0; boolean hidden; LinearLayout secRow;
  ShareWifiPage(){ super("Share Wi-Fi by QR"); }
  static String esc(String s){ return s.replace("\\","\\\\").replace(";","\\;").replace(",","\\,").replace(":","\\:").replace("\"","\\\""); }
  void init(){
    col.addView(m.text("Guests point their camera at the code to join. Android doesn't let apps read saved Wi-Fi passwords, so type yours below. Nothing leaves your phone.",13,Main.SUB,false));
    Net.Info i=Net.info(); ssid=m.field("Network name",i.ssid); col.addView(ssid,m.lp(-1,-2,12));
    pass=m.field("Password",""); pass.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD); col.addView(pass,m.lp(-1,-2,8));
    secRow=new LinearLayout(m); col.addView(secRow,m.lp(-1,-2,10)); drawSec();
    Switch h=new Switch(m); h.setText("Hidden network"); h.setTextColor(Main.TEXT); col.addView(h,m.lp(-1,-2,8));
    h.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener(){ public void onCheckedChanged(CompoundButton b,boolean on){ hidden=on; make(); }});
    android.text.TextWatcher tw=new android.text.TextWatcher(){ public void beforeTextChanged(CharSequence s,int a,int b,int c){} public void afterTextChanged(android.text.Editable s){}
      public void onTextChanged(CharSequence s,int a,int b,int c){ make(); }};
    ssid.addTextChangedListener(tw); pass.addTextChangedListener(tw);
    qr=new QrView(m); LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,-2); lp.gravity=Gravity.CENTER_HORIZONTAL; lp.topMargin=m.dp(16); col.addView(qr,lp);
    msg=m.text("",13,Main.SUB,false); msg.setGravity(Gravity.CENTER); col.addView(msg,m.lp(-1,-2,10)); make();
  }
  void drawSec(){
    secRow.removeAllViews(); String[] n={"WPA/WPA2","WPA3","WEP","Open"};
    for(int i=0;i<4;i++){ final int k=i; LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,-2); p.rightMargin=m.dp(8); secRow.addView(m.chip(n[i],sec==i,new Runnable(){ public void run(){ sec=k; drawSec(); make(); }}),p); }
  }
  void make(){
    if(qr==null)return; String s=ssid.getText().toString(), pw=pass.getText().toString();
    if(s.length()==0){ qr.q=null; qr.invalidate(); msg.setText("Enter the network name"); return; }
    if(sec<3&&pw.length()==0){ qr.q=null; qr.invalidate(); msg.setText("Enter the password"); return; }
    String t=sec==0?"WPA":sec==1?"SAE":sec==2?"WEP":"nopass";
    String payload="WIFI:T:"+t+";S:"+esc(s)+";"+(sec<3?"P:"+esc(pw)+";":"")+(hidden?"H:true;":"")+";";
    boolean[][] q=Qr.encode(payload); qr.q=q; qr.invalidate(); msg.setText(q==null?"Name and password are too long for the code":"Scan to join \""+s+"\"");
  }
}

class IpInfoPage extends Page {
  LinearLayout out; TextView status;
  IpInfoPage(){ super("Public IP and ISP"); }
  void init(){
    status=m.text("Looking up...",13,Main.SUB,false); col.addView(status);
    out=new LinearLayout(m); out.setOrientation(LinearLayout.VERTICAL); out.setLayoutTransition(m.smooth()); col.addView(out,m.lp(-1,-2,8));
    col.addView(m.btn("Refresh",false,new Runnable(){ public void run(){ load(); }}),m.lp(-2,-2,12)); load();
  }
  void load(){
    out.removeAllViews(); status.setText("Looking up...");
    Main.POOL.execute(new Runnable(){ public void run(){
      JSONObject j=null; String err="";
      try{ HttpsURLConnection c=(HttpsURLConnection)new URL("https://ipwho.is/").openConnection(); c.setConnectTimeout(6000); c.setReadTimeout(6000);
        BufferedReader r=new BufferedReader(new InputStreamReader(c.getInputStream(),"UTF-8")); StringBuilder b=new StringBuilder(); String l; while((l=r.readLine())!=null)b.append(l); r.close(); j=new JSONObject(b.toString()); }
      catch(Exception e){ err=String.valueOf(e.getMessage()); }
      final JSONObject o=j; final String er=err; String rd=""; String ipv=o!=null?o.optString("ip"):"";
      if(ipv.length()>0)try{ String n=InetAddress.getByName(ipv).getCanonicalHostName(); if(!n.equals(ipv))rd=n; }catch(Exception e){}
      final String rev=rd;
      ui(new Runnable(){ public void run(){
        if(o==null||!o.optBoolean("success",true)){ status.setText("Could not look up your public IP. Check your internet connection. "+er); return; }
        status.setText("This is how the internet sees your connection.");
        final String ip=o.optString("ip"); JSONObject cn=o.optJSONObject("connection"), tz=o.optJSONObject("timezone");
        LinearLayout c=m.card(); out.addView(c,m.lp(-1,-2,8)); c.addView(m.text("Public IP address",12,Main.SUB,false));
        TextView t=m.text(ip,24,Main.TEXT,true); t.setTextIsSelectable(true); c.addView(t); c.addView(m.text(o.optString("type")+(rev.length()>0?"  \u2022  "+rev:""),12,Main.SUB,false));
        c.addView(m.btn("Copy",false,new Runnable(){ public void run(){ m.copy(ip); }}),m.lp(-2,-2,10));
        LinearLayout d=m.card(); out.addView(d,m.lp(-1,-2,10));
        if(cn!=null){ d.addView(m.kv("Provider (ISP)",cn.optString("isp"))); d.addView(m.kv("Organization",cn.optString("org"))); d.addView(m.kv("AS number","AS"+cn.optString("asn"))); if(cn.optString("domain").length()>0)d.addView(m.kv("Domain",cn.optString("domain"))); }
        d.addView(m.kv("Location",o.optString("city")+", "+o.optString("region")+", "+o.optString("country")));
        if(tz!=null)d.addView(m.kv("Time zone",tz.optString("id")));
        d.addView(m.kv("Approx. coordinates",String.format(Locale.US,"%.2f, %.2f",o.optDouble("latitude"),o.optDouble("longitude"))));
        boolean cg=false; String[] p=ip.split("\\."); if(p.length==4)try{ int a=Integer.parseInt(p[0]),b=Integer.parseInt(p[1]); cg=a==100&&b>=64&&b<=127; }catch(Exception e){}
        LinearLayout n=m.card(); out.addView(n,m.lp(-1,-2,10)); n.addView(m.text("Behind CGNAT?",15,Main.TEXT,true));
        n.addView(m.text(cg?"Yes. Your IP is in the carrier-grade NAT range (100.64.0.0/10), so you can't host servers or forward ports.":"Compare this IP with the WAN address in your router settings. If they differ, your ISP shares one public IP between customers (CGNAT) and port forwarding won't work.",12,Main.SUB,false),m.lp(-1,-2,6));
        n.addView(m.text("Location is approximate and comes from the IP address. A VPN or mobile data will show a different result. Data source: ipwho.is",11,Main.SUB,false),m.lp(-1,-2,8));
      }});
    }});
  }
}

class HeatView extends View {
  interface Cb { void tap(float x,float y); void hold(int index); }
  final List<float[]> pts=new ArrayList<float[]>(); final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG); Cb cb; final GestureDetector gd;
  HeatView(Context c){ super(c);
    gd=new GestureDetector(c,new GestureDetector.SimpleOnGestureListener(){
      public boolean onDown(MotionEvent e){ return true; }
      public boolean onSingleTapUp(MotionEvent e){ if(cb!=null)cb.tap(e.getX()/getWidth(),e.getY()/getHeight()); return true; }
      public void onLongPress(MotionEvent e){ int best=-1; float bd=Main.I.dp(40); for(int i=0;i<pts.size();i++){ float dx=pts.get(i)[0]*getWidth()-e.getX(),dy=pts.get(i)[1]*getHeight()-e.getY(); float d=(float)Math.sqrt(dx*dx+dy*dy); if(d<bd){ bd=d; best=i; } } if(best>=0&&cb!=null)cb.hold(best); }
    });
  }
  static int color(float r){ return r>=-55?0xff43a047:r>=-67?0xff9ccc65:r>=-75?0xffffca28:r>=-85?0xffff8a3d:0xffe53935; }
  static String label(float r){ return r>=-55?"Excellent":r>=-67?"Good":r>=-75?"Fair":r>=-85?"Weak":"Dead zone"; }
  public boolean onTouchEvent(MotionEvent e){ return gd.onTouchEvent(e); }
  protected void onMeasure(int w,int h){ setMeasuredDimension(MeasureSpec.getSize(w),Main.I.dp(320)); }
  protected void onDraw(Canvas c){
    float d=Main.I.d,w=getWidth(),h=getHeight(); p.setStyle(Paint.Style.FILL); p.setColor(Main.FIELD); c.drawRoundRect(new RectF(0,0,w,h),20*d,20*d,p);
    p.setColor(Main.alpha(Main.TEXT,0x18)); for(int x=1;x<10;x++)for(int y=1;y<8;y++)c.drawCircle(w*x/10,h*y/8,1.6f*d,p);
    if(pts.isEmpty()){ p.setColor(Main.alpha(Main.TEXT,0x99)); p.setTextAlign(Paint.Align.CENTER); p.setTextSize(14*d); c.drawText("Walk to a spot, then tap here",w/2,h/2-4*d,p); c.drawText("to record its signal",w/2,h/2+16*d,p); return; }
    for(float[] q:pts){ int col=color(q[2]); p.setShader(new RadialGradient(q[0]*w,q[1]*h,110*d,Main.alpha(col,0xa0),Main.alpha(col,0),Shader.TileMode.CLAMP)); c.drawCircle(q[0]*w,q[1]*h,110*d,p); }
    p.setShader(null); p.setTextAlign(Paint.Align.CENTER);
    int i=1; for(float[] q:pts){ p.setColor(color(q[2])); c.drawCircle(q[0]*w,q[1]*h,9*d,p); p.setColor(0xffffffff); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2*d); c.drawCircle(q[0]*w,q[1]*h,9*d,p); p.setStyle(Paint.Style.FILL);
      p.setColor(Main.TEXT); p.setTextSize(11*d); c.drawText(i+"  "+Math.round(q[2])+" dBm",q[0]*w,q[1]*h-16*d,p); i++; }
  }
}

class SignalMapPage extends Page {
  HeatView hv; TextView live,sum; LinearLayout legend; boolean measuring; Runnable tick;
  SignalMapPage(){ super("Signal map"); }
  static int rssi(){ try{ WifiInfo w=Net.wm().getConnectionInfo(); return w==null?-127:w.getRssi(); }catch(Exception e){ return -127; } }
  void init(){
    col.addView(m.text("Walk around your home. Stand in a spot, tap it on the sketch below and the app records your Wi-Fi strength there. Long-press a point to delete it. Keep the phone still for a couple of seconds.",13,Main.SUB,false));
    live=m.text("--",34,Main.TEXT,false); live.setGravity(Gravity.CENTER); col.addView(live,m.lp(-1,-2,12));
    hv=new HeatView(m); col.addView(hv,m.lp(-1,-2,8)); load();
    hv.cb=new HeatView.Cb(){
      public void tap(final float x,final float y){ if(measuring)return; measuring=true; m.toast("Measuring...");
        Main.POOL.execute(new Runnable(){ public void run(){ int s=0,n=0; for(int i=0;i<5;i++){ int r=rssi(); if(r>-127&&r<0){ s+=r; n++; } try{ Thread.sleep(350); }catch(Exception e){} }
          final float avg=n>0?(float)s/n:-127; ui(new Runnable(){ public void run(){ measuring=false; if(avg<=-127){ m.toast("Not connected to Wi-Fi"); return; } hv.pts.add(new float[]{x,y,avg}); save(); redraw(); }}); }}); }
      public void hold(final int i){ new android.app.AlertDialog.Builder(m).setTitle("Delete point "+(i+1)+"?").setNegativeButton("Cancel",null)
        .setPositiveButton("Delete",new DialogInterface.OnClickListener(){ public void onClick(DialogInterface d,int w){ hv.pts.remove(i); save(); redraw(); }}).show(); }
    };
    legend=new LinearLayout(m); col.addView(legend,m.lp(-1,-2,10));
    String[] ln={"Excellent","Good","Fair","Weak","Dead"}; float[] lv={-50,-60,-70,-80,-90};
    for(int i=0;i<5;i++){ LinearLayout it=new LinearLayout(m); it.setGravity(Gravity.CENTER_VERTICAL); View dot=new View(m); android.graphics.drawable.GradientDrawable g=m.rr(HeatView.color(lv[i]),10); g.setShape(android.graphics.drawable.GradientDrawable.OVAL); dot.setBackground(g);
      it.addView(dot,new LinearLayout.LayoutParams(m.dp(10),m.dp(10))); TextView t=m.text(ln[i],11,Main.SUB,false); t.setPadding(m.dp(4),0,0,0); it.addView(t); legend.addView(it,new LinearLayout.LayoutParams(0,-2,1)); }
    sum=m.text("",13,Main.SUB,false); add(sum);
    Flow f=new Flow(m); col.addView(f,m.lp(-1,-2,4));
    f.addView(m.btn("Undo last",false,new Runnable(){ public void run(){ if(!hv.pts.isEmpty()){ hv.pts.remove(hv.pts.size()-1); save(); redraw(); } }}));
    f.addView(m.btn("Clear all",false,new Runnable(){ public void run(){ hv.pts.clear(); save(); redraw(); }}));
    redraw();
  }
  void open(){ if(tick==null){ tick=new Runnable(){ public void run(){ if(dead||!inited)return; int r=rssi(); live.setText(r<=-127||r>=0?"Not connected":r+" dBm  \u2022  "+HeatView.label(r)); live.setTextColor(r<=-127||r>=0?Main.SUB:HeatView.color(r)); m.h.postDelayed(this,1000); }}; }
    m.h.removeCallbacks(tick); m.h.post(tick); }
  void close(){ if(tick!=null)m.h.removeCallbacks(tick); }
  void load(){ hv.pts.clear(); for(String[] a:Store.list("zones"))try{ String[] b=a[1].split("\\|"); hv.pts.add(new float[]{Float.parseFloat(a[0]),Float.parseFloat(b[0]),Float.parseFloat(b[1])}); }catch(Exception e){} }
  void save(){ List<String[]> l=new ArrayList<String[]>(); for(float[] q:hv.pts)l.add(new String[]{""+q[0],q[1]+"|"+q[2]}); Store.saveList("zones",l); }
  void redraw(){
    hv.invalidate(); if(hv.pts.isEmpty()){ sum.setText(""); return; }
    float min=0,avg=0; int worst=0,dead=0,i=0; min=1; for(float[] q:hv.pts){ i++; avg+=q[2]; if(min>0||q[2]<min){ min=q[2]; worst=i; } if(q[2]<-80)dead++; } avg/=hv.pts.size();
    sum.setText(hv.pts.size()+" points  \u2022  average "+Math.round(avg)+" dBm\nWeakest: point "+worst+" ("+Math.round(min)+" dBm, "+HeatView.label(min)+")\n"+(dead>0?dead+" weak spot(s) below -80 dBm. A router move or extender could help there.":"No dead zones found among these points."));
  }
}
