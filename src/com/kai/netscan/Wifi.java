/*
 * KaiNetScan - Wi-Fi features ported to Java (modified, Dec 2026) from
 * WiFiAnalyzer, Copyright (C) 2015-2026 VREM Software Development.
 * Licensed under the GNU General Public License v3 or later. No warranty. See LICENSE.
 */
package com.kai.netscan;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.location.LocationManager;
import android.net.wifi.*;
import android.os.*;
import android.provider.Settings;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;

class Wifi {
  static final String[] TABS={"Networks","Channels","Signal history","Channel rating"};
  static final String[] BANDS={"2.4 GHz","5 GHz","6 GHz"};

  static class AP {
    String ssid,bssid,caps,security,vendor; int level,freq,center,width,band; boolean connected;
    int channel(){ return chan(freq); }
    int strength(){ return level<=-100?0:level>=-55?4:(level+100)*4/45; }
    double distance(){ return Math.pow(10,(27.55-20*Math.log10(freq)+Math.abs(level))/20); }
  }
  static int chan(int f){ return f==2484?14:f<2484?(f-2407)/5:f==5935?2:f<5925?(f-5000)/5:(f-5950)/5; }

  final Main m; final LinearLayout page; final WifiManager wm; final Handler handler=new Handler();
  final List<AP> aps=new ArrayList<AP>(); static final Map<String,List<Integer>> history=new HashMap<String,List<Integer>>();
    int tab=0,band=-1,security=0,minStrength=0; String query=""; boolean paused,active,registered; long stamp; String open="";
  LinearLayout body; TextView info;

  final BroadcastReceiver receiver=new BroadcastReceiver(){ public void onReceive(Context c,Intent i){ if(!paused)read(); }};
  final Runnable tick=new Runnable(){ public void run(){
    if(!active)return;
    if(!paused){ try{ wm.startScan(); }catch(Exception e){} read(); }
    handler.postDelayed(this,30000);
  }};

  Wifi(Main main,LinearLayout p){
    m=main; page=p; wm=(WifiManager)m.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
  }

  boolean permitted(){ return m.checkSelfPermission("android.permission.ACCESS_FINE_LOCATION")==0; }
  void show(int which){
    tab=which; active=true; build();
    if(!permitted())m.requestPermissions(new String[]{"android.permission.ACCESS_FINE_LOCATION","android.permission.ACCESS_COARSE_LOCATION"},1);
    resume();
  }
  void resume(){
    if(!active)return;
    if(!registered){ m.registerReceiver(receiver,new IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION)); registered=true; }
    handler.removeCallbacks(tick); handler.post(tick);
  }
  void pause(){ handler.removeCallbacks(tick); if(registered){ m.unregisterReceiver(receiver); registered=false; } }

  void read(){
    if(!permitted()){ render(); return; }
    List<ScanResult> list;
    try{ list=wm.getScanResults(); }catch(SecurityException e){ return; }
    WifiInfo me=wm.getConnectionInfo(); String mine=me==null?null:me.getBSSID();
    aps.clear(); long newest=0;
    for(ScanResult s:list){
      AP a=new AP(); a.ssid=s.SSID==null||s.SSID.length()==0?"(hidden)":s.SSID; a.bssid=s.BSSID; a.caps=s.capabilities;
      a.level=s.level; a.freq=s.frequency; newest=Math.max(newest,s.timestamp);
      int w=s.channelWidth; a.width=w==1?40:w==2||w==4?80:w==3?160:w==5?320:20;
      int c0=s.centerFreq0,c1=s.centerFreq1;
      a.center=w==0?a.freq:w==1?(Math.abs(a.freq-c0)>=20?(a.freq+c0)/2:c0):w==2?c0:(c1>0?c1:c0);
      if(a.center<=0)a.center=a.freq;
      a.band=a.freq<3000?0:a.freq<5925?1:2;
      String x=a.caps.toUpperCase(Locale.US);
      a.security=x.contains("SAE")||x.contains("WPA3")||x.contains("OWE")||x.contains("SUITE_B")?"WPA3":x.contains("WPA2")||x.contains("RSN")?"WPA2":x.contains("WPA")?"WPA":x.contains("WEP")?"WEP":"Open";
      String key=a.bssid.replace(":","").toUpperCase(Locale.US);
      a.vendor=Oui.vendor(a.bssid);
      a.connected=a.bssid.equals(mine);
      aps.add(a);
    }
    Collections.sort(aps,new Comparator<AP>(){ public int compare(AP a,AP b){ return b.level-a.level; }});
    if(newest!=stamp){
      stamp=newest; Set<String> seen=new HashSet<String>();
      for(AP a:aps){ seen.add(a.bssid); if(!history.containsKey(a.bssid))history.put(a.bssid,new ArrayList<Integer>()); }
      for(Map.Entry<String,List<Integer>> e:history.entrySet()){
        int level=-100; if(seen.contains(e.getKey()))for(AP a:aps)if(a.bssid.equals(e.getKey()))level=a.level;
        e.getValue().add(level); if(e.getValue().size()>60)e.getValue().remove(0);
      }
    }
    render();
  }

  List<AP> filtered(){
    List<AP> out=new ArrayList<AP>(); String[] sec={"","Open","WEP","WPA","WPA2","WPA3"};
    for(AP a:aps){
      if(band>=0&&a.band!=band)continue;
      if(security>0&&!a.security.equals(sec[security]))continue;
      if(a.strength()<minStrength)continue;
      if(query.length()>0&&!a.ssid.toLowerCase().contains(query.toLowerCase()))continue;
      out.add(a);
    }
    return out;
  }

  TextView chip(String s,boolean on,final Runnable click){
    return m.chip(s,on,click);
  }
  void add(LinearLayout row,View v){ LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,-2); p.rightMargin=m.dp(8); row.addView(v,p); }
  LinearLayout row(){
    HorizontalScrollView h=new HorizontalScrollView(m); h.setHorizontalScrollBarEnabled(false);
    LinearLayout r=new LinearLayout(m); h.addView(r); page.addView(h,m.lp(-1,-2,12)); return r;
  }

  void build(){
    page.removeAllViews();
    info=m.text("",13,Main.SUB,false); page.addView(info);
    LinearLayout actions=row();
    add(actions,chip(paused?"Resume":"Pause",paused,new Runnable(){ public void run(){ paused=!paused; build(); if(!paused)resume(); }}));
    add(actions,chip("Export",false,new Runnable(){ public void run(){ export(); }}));
    LinearLayout bands=row();
    if(tab==1||tab==3){ if(band<0)band=0; }
    for(int i=(tab==1||tab==3)?0:-1;i<3;i++){
      final int b=i; add(bands,chip(i<0?"All bands":BANDS[i],band==i,new Runnable(){ public void run(){ band=b; build(); }}));
    }
    if(tab==0){
      LinearLayout f=row();
      final String[] sec={"Any security","Open","WEP","WPA","WPA2","WPA3"};
      add(f,chip(sec[security],security>0,new Runnable(){ public void run(){ security=(security+1)%6; build(); }}));
      add(f,chip(minStrength==0?"Any signal":"Signal "+minStrength+"+ of 4",minStrength>0,new Runnable(){ public void run(){ minStrength=(minStrength+1)%5; build(); }}));
      EditText e=m.field("Search name",query);
      e.addTextChangedListener(new TextWatcher(){
        public void beforeTextChanged(CharSequence s,int a,int b,int c){}
        public void onTextChanged(CharSequence s,int a,int b,int c){ query=s.toString(); render(); }
        public void afterTextChanged(Editable s){} });
      page.addView(e,m.lp(-1,-2,4));
    }
    body=new LinearLayout(m); body.setOrientation(LinearLayout.VERTICAL); page.addView(body,m.lp(-1,-2,4));
    render();
  }

  LinearLayout card(){ LinearLayout c=m.card(); body.addView(c,m.lp(-1,-2,10)); return c; }
  void note(String s){ card().addView(m.text(s,14,Main.SUB,false)); }

  void render(){
    if(body==null)return;
    body.removeAllViews();
    if(!permitted()){ note("Allow precise location so Android lets the app list nearby Wi-Fi. Tap here to open app settings.");
      body.getChildAt(0).setOnClickListener(new View.OnClickListener(){ public void onClick(View v){
        m.startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.parse("package:"+m.getPackageName()))); }}); return; }
    LocationManager l=(LocationManager)m.getSystemService(Context.LOCATION_SERVICE);
    if(!l.isProviderEnabled(LocationManager.GPS_PROVIDER)&&!l.isProviderEnabled(LocationManager.NETWORK_PROVIDER))note("Turn on Location, or Android returns no networks.");
    final List<AP> list=filtered();
    info.setText(list.size()+" access points"+(paused?" \u2022 paused":" \u2022 refreshes every 30s"));
    if(tab==0){
      for(final AP a:list){
        LinearLayout c=card();
        c.addView(m.text(a.ssid+(a.connected?"  \u2022  connected":""),16,Main.TEXT,true));
        c.addView(m.text(a.level+" dBm  \u2022  CH "+a.channel()+"  \u2022  "+a.security+"  \u2022  ~"+String.format(Locale.US,"%.1f m",a.distance()),13,Main.SUB,false));
        if(a.bssid.equals(open))c.addView(m.text(a.bssid+"\n"+(a.vendor==null?"Unknown vendor":a.vendor)+"\n"+a.freq+" MHz, "+a.width+" MHz wide, center CH "+chan(a.center)+"\n"+a.caps,13,Main.SUB,false));
        c.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){ open=a.bssid.equals(open)?"":a.bssid; render(); }});
      }
    }else if(tab==1){
      card().addView(new Channels(list),m.lp(-1,m.dp(430),0));
    }else if(tab==2){
      for(AP a:list){
        LinearLayout c=card();
        c.addView(m.text(a.ssid+"   "+a.level+" dBm",15,Main.TEXT,true));
        c.addView(new Spark(history.get(a.bssid)),m.lp(-1,m.dp(64),8));
      }
    }else rating();
  }

  void rating(){
    List<Integer> ch=new ArrayList<Integer>();
    if(band==0)for(int i=1;i<=13;i++)ch.add(i);
    else if(band==1){ for(int i=36;i<=64;i+=4)ch.add(i); for(int i=100;i<=144;i+=4)ch.add(i); for(int i=149;i<=165;i+=4)ch.add(i); }
    else for(int i=1;i<=93;i+=4)ch.add(i);
    Map<String,AP> unique=new LinkedHashMap<String,AP>();
    for(AP a:aps)if(a.band==band){ String k=a.bssid.substring(3,14)+a.freq; if(!unique.containsKey(k))unique.put(k,a); }
    final List<int[]> rows=new ArrayList<int[]>();
    for(int c:ch){
      int f=band==0?2407+c*5:band==1?5000+c*5:5950+c*5, count=0, worst=0;
      for(AP a:unique.values())if(Math.abs(f-a.center)<=a.width/2){ count++; if(!a.connected)worst=Math.max(worst,a.strength()); }
      rows.add(new int[]{c,worst,count});
    }
    Collections.sort(rows,new Comparator<int[]>(){ public int compare(int[] a,int[] b){ return a[1]!=b[1]?a[1]-b[1]:a[2]!=b[2]?a[2]-b[2]:a[0]-b[0]; }});
    int[] best=null; for(int[] r:rows){ if(band==0&&!(r[0]==1||r[0]==6||r[0]==11))continue; best=r; break; }
    int mine=-1; for(AP a:unique.values())if(a.connected)mine=a.channel();
    int[] mineRow=null; if(mine>=0)for(int[] r:rows)if(r[0]==mine)mineRow=r;
    if(best!=null){
      LinearLayout b=card(); b.addView(m.text("Best channel: "+best[0],18,Main.TEXT,true));
      String t;
      if(mineRow==null)t=best[2]==0?"No other networks overlap channel "+best[0]+". Set your router to it for the cleanest signal.":"Channel "+best[0]+" is the least crowded ("+best[2]+" overlapping network"+(best[2]==1?"":"s")+").";
      else if(mineRow[0]==best[0])t="Your Wi-Fi is already on the best channel here.";
      else{ int others=Math.max(0,mineRow[2]-1);
        t=mineRow[1]>best[1]||others>best[2]?"Your Wi-Fi is on channel "+mine+" with "+others+" overlapping network"+(others==1?"":"s")+". Switching your router to channel "+best[0]+" ("+best[2]+" overlapping) should cut interference.":"Your channel "+mine+" is about as clear as channel "+best[0]+". No change needed."; }
      b.addView(m.text(t,13,Main.SUB,false),m.lp(-1,-2,6));
      if(band==0)b.addView(m.text("On 2.4 GHz only channels 1, 6 and 11 don't overlap each other.",11,Main.SUB,false),m.lp(-1,-2,6));
    }
    for(int[] r:rows){
      LinearLayout c=card(); String stars="";
      for(int i=0;i<5;i++)stars+=i<5-r[1]?"\u2605":"\u2606";
      c.addView(m.text("Channel "+r[0]+"   "+stars,16,Main.TEXT,true));
      c.addView(m.text(r[2]+" overlapping access points",13,Main.SUB,false));
    }
  }

  void export(){
    StringBuilder s=new StringBuilder("SSID|BSSID|Strength|Channel|Frequency|Center|Width|Distance|Security|Vendor\n");
    for(AP a:filtered())s.append(a.ssid+"|"+a.bssid+"|"+a.level+"dBm|"+a.channel()+"|"+a.freq+"MHz|"+a.center+"MHz|"+a.width+"MHz|"+String.format(Locale.US,"%.1fm",a.distance())+"|"+a.caps+"|"+(a.vendor==null?"":a.vendor)+"\n");
    m.startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,s.toString()),"Export"));
  }

  class Channels extends View {
    final List<AP> list; final Paint p=new Paint(1); float grow=0f; android.animation.ValueAnimator an;
    Channels(List<AP> l){ super(m); list=l; }
    protected void onAttachedToWindow(){
      super.onAttachedToWindow(); grow=0f; an=android.animation.ValueAnimator.ofFloat(0f,1f); an.setDuration(800); an.setInterpolator(new android.view.animation.DecelerateInterpolator(2f));
      an.addUpdateListener(new android.animation.ValueAnimator.AnimatorUpdateListener(){ public void onAnimationUpdate(android.animation.ValueAnimator v){ grow=((Float)v.getAnimatedValue()).floatValue(); invalidate(); }}); an.start();
    }
    protected void onDetachedFromWindow(){ if(an!=null)an.cancel(); super.onDetachedFromWindow(); }
    int color(AP a){ if(a.connected)return Main.PRIMARY; int hh=Math.abs((a.bssid==null?a.ssid:a.bssid).hashCode())%360; return Theme.hsl(hh,.7f,Theme.light?.42f:.62f); }
    Path hump(float x1,float x2,float h,float y){
      float cx=(x1+x2)/2,hw=cx-x1; Path s=new Path(); s.moveTo(x1,h);
      s.cubicTo(x1+hw*.55f,h,cx-hw*.45f,y,cx,y); s.cubicTo(cx+hw*.45f,y,x2-hw*.55f,h,x2,h); s.close(); return s;
    }
    protected void onDraw(Canvas c){
      float w=getWidth(),h=getHeight()-m.dp(22),left=m.dp(2),top=m.dp(8),ph=h-top;
      int blo=band==0?2397:band==1?5150:5925, bhi=band==0?2487:band==1?5895:7125, lo=blo, hi=bhi;
      if(list.size()>0){
        int mn=99999,mx=0; for(AP a:list){ mn=Math.min(mn,a.center-a.width/2); mx=Math.max(mx,a.center+a.width/2); }
        lo=Math.max(blo-4,mn-1); hi=Math.min(bhi+4,mx+2);
        int span=band==0?70:80; if(hi-lo<span){ int mid=(lo+hi)/2; lo=mid-span/2; hi=mid+span/2; if(lo<blo){ hi+=blo-lo; lo=blo; } if(hi>bhi){ lo-=hi-bhi; hi=bhi; } lo=Math.max(blo,lo); }
      }
      int best=-100; for(AP a:list)best=Math.max(best,a.level); final int tp=Math.min(-30,(int)Math.ceil(best/10.0)*10+10), span=tp+100;
      p.setTextSize(m.dp(10)); p.setStrokeWidth(m.d); p.setStyle(Paint.Style.STROKE); p.setTextAlign(Paint.Align.LEFT);
      p.setPathEffect(new DashPathEffect(new float[]{m.dp(3),m.dp(5)},0));
      for(int db=-40;db>=-80;db-=20){ if(db>=tp)continue; float y=top+ph*(tp-db)/span; p.setColor(Main.alpha(Main.TEXT,0x26)); c.drawLine(left,y,w,y,p); }
      p.setPathEffect(null); p.setStyle(Paint.Style.FILL);
      for(int db=-40;db>=-80;db-=20){ if(db>=tp)continue; float y=top+ph*(tp-db)/span; p.setColor(Main.alpha(Main.TEXT,0x88)); c.drawText(""+db,m.dp(2),y-m.dp(3),p); }
      p.setTextAlign(Paint.Align.CENTER); p.setColor(Main.alpha(Main.TEXT,0xaa)); float lastX=-999;
      for(int ch=1;ch<=233;ch++){
        int f=band==0?2407+ch*5:band==1?5000+ch*5:5950+ch*5;
        if(band==0&&ch>13)break;
        if(band==1&&!((ch>=36&&ch<=64&&ch%4==0)||(ch>=100&&ch<=144&&ch%4==0)||(ch>=149&&ch<=165&&(ch-1)%4==0)))continue;
        if(band==2&&(ch-1)%4!=0)continue;
        if(f<lo||f>hi)continue; float x=left+(w-left)*(f-lo)/(hi-lo);
        if(x-lastX<m.dp(band==0?18:30))continue; lastX=x; c.drawText(""+ch,x,h+m.dp(16),p);
      }
      p.setStyle(Paint.Style.STROKE); p.setColor(Main.alpha(Main.TEXT,0x44)); c.drawLine(left,h,w,h,p);
      // weakest first so the strong networks sit in front; the connected one is last
      List<AP> order=new ArrayList<AP>(list);
      Collections.sort(order,new Comparator<AP>(){ public int compare(AP x,AP y){ if(x.connected!=y.connected)return x.connected?1:-1; return x.level-y.level; }});
      c.save(); c.clipRect(left,0,w,h+m.d*2);
      float k=(w-left)/(hi-lo); List<float[]> labels=new ArrayList<float[]>(); List<Object[]> todo=new ArrayList<Object[]>();
      for(AP a:order){
        float x1=left+(a.center-a.width/2f-lo)*k, x2=left+(a.center+a.width/2f-lo)*k;
        float y=top+ph*Math.min(span,Math.max(0,tp-a.level))/(float)span; y=h-(h-y)*grow;
        int col=color(a); Path s=hump(x1,x2,h,y);
        p.setStyle(Paint.Style.FILL); p.setShader(new LinearGradient(0,y,0,h,Main.alpha(col,a.connected?0xcc:0x80),Main.alpha(col,0x06),Shader.TileMode.CLAMP)); c.drawPath(s,p); p.setShader(null);
        p.setStyle(Paint.Style.STROKE); p.setStrokeJoin(Paint.Join.ROUND);
        if(a.connected){ p.setStrokeWidth(m.d*6); p.setColor(Main.alpha(col,0x33)); c.drawPath(s,p); }
        p.setStrokeWidth(m.d*(a.connected?2.5f:1.5f)); p.setColor(Main.alpha(col,a.connected?0xff:0xdd)); c.drawPath(s,p);
        todo.add(new Object[]{a,Float.valueOf((x1+x2)/2),Float.valueOf(y),Integer.valueOf(col)});
      }
      c.restore();
      // labels: strongest first, skip any that would sit on top of one already drawn
      Collections.sort(todo,new Comparator<Object[]>(){ public int compare(Object[] x,Object[] y){ AP a=(AP)x[0],b=(AP)y[0]; if(a.connected!=b.connected)return a.connected?-1:1; return b.level-a.level; }});
      p.setStyle(Paint.Style.FILL); p.setTextAlign(Paint.Align.CENTER); p.setTextSize(m.dp(10.5f)); int shown=0;
      for(Object[] t:todo){
        AP a=(AP)t[0]; float cx=((Float)t[1]).floatValue(), y=((Float)t[2]).floatValue(); if(grow<.6f||shown>=8)break;
        String name=a.ssid.length()>14?a.ssid.substring(0,13)+"\u2026":a.ssid; float tw=p.measureText(name)+m.dp(8), ly=y-m.dp(5);
        float[] r={cx-tw/2,ly-m.dp(12),cx+tw/2,ly+m.dp(3)}; boolean hit=cx-tw/2<left||cx+tw/2>w;
        for(float[] o:labels)if(r[0]<o[2]&&r[2]>o[0]&&r[1]<o[3]&&r[3]>o[1]){ hit=true; break; }
        if(hit)continue; labels.add(r); shown++;
        p.setShadowLayer(m.dp(3),0,0,Main.BG); p.setColor(a.connected?Main.TEXT:Main.alpha(Main.TEXT,0xe0)); c.drawText(name,cx,ly,p); p.clearShadowLayer();
      }
      p.setTextAlign(Paint.Align.LEFT);
    }
  }

  class Spark extends View {
    final List<Integer> v; final Paint p=new Paint(1);
    Spark(List<Integer> values){ super(m); v=values; }
    protected void onDraw(Canvas c){
      if(v==null)return;
      p.setColor(Main.alpha(Main.TEXT,0x22)); p.setStrokeWidth(m.d); c.drawLine(0,getHeight()-1,getWidth(),getHeight()-1,p);
      p.setColor(Main.TEXT); p.setStrokeWidth(2*m.d);
      float px=0,py=0;
      for(int i=0;i<v.size();i++){
        float x=m.d*4+i*(getWidth()-m.d*8)/Math.max(19,v.size()-1), y=4*m.d+(getHeight()-8*m.d)*Math.min(80,Math.max(0,-20-v.get(i)))/80f;
        if(i>0)c.drawLine(px,py,x,y,p); c.drawCircle(x,y,2*m.d,p); px=x; py=y;
      }
    }
  }
}
