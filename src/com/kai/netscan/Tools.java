package com.kai.netscan;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.atomic.*;
import java.util.regex.*;

class PingPage extends Page {
  final String pre; EditText host; TextView go,summary; LinearLayout out; volatile boolean running;
  PingPage(String p){ super("Ping"); pre=p; }
  void init(){
    LinearLayout r=new LinearLayout(m); r.setGravity(Gravity.CENTER_VERTICAL);
    host=m.field("Host or IP",pre); r.addView(host,new LinearLayout.LayoutParams(0,-2,1));
    go=m.btn("Ping",true,new Runnable(){ public void run(){ toggle(); }}); LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,-2); p.leftMargin=m.dp(8); r.addView(go,p); col.addView(r);
    LinearLayout c=m.card(); add(c); c.addView(m.text("Popular targets",13,Main.SUB,false));
    Flow f=new Flow(m); c.addView(f,m.lp(-1,-2,8)); Net.Info i=Net.info();
    List<String> t=new ArrayList<String>(); if(i.gw.length()>0)t.add(i.gw); t.addAll(Arrays.asList("google.com","youtube.com","apple.com","amazon.com","cloudflare.com","1.1.1.1"));
    for(final String s:t)f.addView(m.chip(s,false,new Runnable(){ public void run(){ host.setText(s); }}));
    summary=m.text("",13,Main.SUB,false); add(summary); out=new LinearLayout(m); out.setOrientation(LinearLayout.VERTICAL); out.setLayoutTransition(m.smooth()); col.addView(out);
    if(pre.length()>0)toggle();
  }
  void close(){ if(dead)running=false; }
  void toggle(){
    if(running){ running=false; return; }
    final String h=host.getText().toString().trim(); if(h.length()==0)return;
    running=true; go.setText("Stop"); out.removeAllViews(); summary.setText("Resolving...");
    final int n=Store.pings();
    Main.POOL.execute(new Runnable(){ public void run(){
      String addr=h; try{ addr=InetAddress.getByName(h).getHostAddress(); }catch(Exception e){ final String msg="Could not resolve "+h; ui(new Runnable(){ public void run(){ summary.setText(msg); go.setText("Ping"); running=false; }}); return; }
      int sent=0,got=0; double sum=0,min=1e9,max=0; final long t0=System.currentTimeMillis();
      for(int i=1;i<=n&&running&&!dead;i++){
        final double ms=Net.ping(addr,2); sent++; if(ms>=0){ got++; sum+=ms; min=Math.min(min,ms); max=Math.max(max,ms); }
        final int idx=i; final String a=addr; final int s=sent,g=got; final double sm=sum,mn=min,mx=max;
        ui(new Runnable(){ public void run(){
          LinearLayout r=new LinearLayout(m); r.setPadding(0,m.dp(8),0,m.dp(8));
          r.addView(m.text(""+idx,12,Main.SUB,false),new LinearLayout.LayoutParams(m.dp(26),-2));
          r.addView(m.text(ms>=0?a:"Request timed out",14,ms>=0?Main.TEXT:Main.BAD,false),new LinearLayout.LayoutParams(0,-2,1));
          r.addView(m.text(ms>=0?String.format(Locale.US,"%.1f ms",ms):"-",13,Main.PRIMARY,false)); out.addView(r); out.addView(m.divider());
          summary.setText("Sent: "+s+"   Received: "+g+"   Lost: "+(s-g)+(g>0?String.format(Locale.US,"\nmin %.1f / avg %.1f / max %.1f ms",mn,sm/g,mx):""));
        }});
      }
      ui(new Runnable(){ public void run(){ running=false; go.setText("Ping"); }});
    }});
  }
}

class PortPage extends Page {
  final String pre; EditText host,from,to,single; int mode=0; LinearLayout modes,rangeRow,out; TextView go,status; volatile boolean running;
  PortPage(String p){ super("Open ports scanner"); pre=p; }
  void init(){
    host=m.field("Host or IP",pre); col.addView(host);
    modes=new LinearLayout(m); col.addView(modes,m.lp(-1,-2,10)); drawModes();
    rangeRow=new LinearLayout(m); from=m.field("From","1"); to=m.field("To","1024"); single=m.field("Port","80");
    from.setInputType(InputType.TYPE_CLASS_NUMBER); to.setInputType(InputType.TYPE_CLASS_NUMBER); single.setInputType(InputType.TYPE_CLASS_NUMBER);
    col.addView(rangeRow,m.lp(-1,-2,8)); drawRange();
    LinearLayout c=m.card(); add(c); c.addView(m.text("Popular targets",13,Main.SUB,false)); Flow f=new Flow(m); c.addView(f,m.lp(-1,-2,8));
    Net.Info i=Net.info(); List<String> t=new ArrayList<String>(); if(i.gw.length()>0)t.add(i.gw); t.addAll(Arrays.asList("google.com","scanme.nmap.org"));
    for(final String s:t)f.addView(m.chip(s,false,new Runnable(){ public void run(){ host.setText(s); }}));
    go=m.btn("Scan",true,new Runnable(){ public void run(){ toggle(); }}); col.addView(go,m.lp(-1,-2,12));
    status=m.text("",13,Main.SUB,false); add(status); out=new LinearLayout(m); out.setOrientation(LinearLayout.VERTICAL); out.setLayoutTransition(m.smooth()); col.addView(out);
    if(pre.length()>0)toggle();
  }
  void close(){ if(dead)running=false; }
  void drawModes(){
    modes.removeAllViews(); String[] n={"Top ports","Range","Single"};
    for(int i=0;i<3;i++){ final int k=i; LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,-2); p.rightMargin=m.dp(8);
      modes.addView(m.chip(n[i],mode==i,new Runnable(){ public void run(){ mode=k; drawModes(); drawRange(); }}),p); }
  }
  void drawRange(){
    rangeRow.removeAllViews();
    if(mode==1){ rangeRow.addView(from,new LinearLayout.LayoutParams(0,-2,1)); LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1); p.leftMargin=m.dp(8); rangeRow.addView(to,p); }
    if(mode==2)rangeRow.addView(single,new LinearLayout.LayoutParams(-1,-2));
  }
  int num(EditText e,int d){ try{ return Integer.parseInt(e.getText().toString().trim()); }catch(Exception x){ return d; } }
  void toggle(){
    if(running){ running=false; return; }
    final String h=host.getText().toString().trim(); if(h.length()==0)return;
    int[] list;
    if(mode==0)list=Ports.TOP;
    else if(mode==1){ int a=Math.max(1,num(from,1)),b=Math.min(65535,num(to,1024)); if(b<a){ status.setText("Range is empty"); return; } list=new int[b-a+1]; for(int i=0;i<list.length;i++)list[i]=a+i; }
    else{ int p=num(single,80); if(p<1||p>65535){ status.setText("Port must be 1-65535"); return; } list=new int[]{p}; }
    final int[] ports=list; running=true; go.setText("Stop"); out.removeAllViews(); status.setText("Resolving...");
    final int tmo=Store.timeout(); final AtomicInteger done=new AtomicInteger(),open=new AtomicInteger();
    Main.POOL.execute(new Runnable(){ public void run(){
      String a; try{ a=InetAddress.getByName(h).getHostAddress(); }catch(Exception e){ ui(new Runnable(){ public void run(){ status.setText("Could not resolve "+h); go.setText("Scan"); running=false; }}); return; }
      final String addr=a;
      for(final int p:ports){
        Main.POOL.execute(new Runnable(){ public void run(){
          int r=(!running||dead)?-1:Net.tcp(addr,p,tmo); final int d=done.incrementAndGet(); final boolean isOpen=r==1;
          if(isOpen)open.incrementAndGet();
          if(isOpen||d%64==0||d==ports.length)ui(new Runnable(){ public void run(){
            if(isOpen)addRow(p);
            status.setText((d<ports.length&&running?"Scanning "+(d*100/ports.length)+"%":"Done")+"  \u2022  "+open.get()+" open of "+ports.length+" ports");
            if(d==ports.length||(!running&&d==ports.length)){ running=false; go.setText("Scan"); }
          }});
        }});
      }
    }});
  }
  void addRow(int p){
    LinearLayout r=new LinearLayout(m); r.setPadding(0,m.dp(10),0,m.dp(10)); r.setGravity(Gravity.CENTER_VERTICAL);
    LinearLayout t=new LinearLayout(m); t.setOrientation(LinearLayout.VERTICAL);
    t.addView(m.text(Ports.name(p),14,Main.TEXT,false)); t.addView(m.text("TCP  \u2022  open",12,Main.GOOD,false));
    r.addView(t,new LinearLayout.LayoutParams(0,-2,1)); r.addView(m.text(""+p,16,Main.PRIMARY,true));
    int at=0; while(at<out.getChildCount()){ View v=out.getChildAt(at); Object tg=v.getTag(); if(tg!=null&&(Integer)tg>p)break; at+=2; }
    r.setTag(p); out.addView(r,at); out.addView(m.divider(),at+1);
  }
}

class DnsPage extends Page {
  EditText host; LinearLayout out;
  DnsPage(){ super("DNS lookup"); }
  void init(){
    LinearLayout r=new LinearLayout(m); r.setGravity(Gravity.CENTER_VERTICAL); host=m.field("Domain name","youtube.com"); r.addView(host,new LinearLayout.LayoutParams(0,-2,1));
    LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,-2); p.leftMargin=m.dp(8); r.addView(m.btn("Lookup",true,new Runnable(){ public void run(){ go(); }}),p); col.addView(r);
    LinearLayout c=m.card(); add(c); c.addView(m.text("Popular targets",13,Main.SUB,false)); Flow f=new Flow(m); c.addView(f,m.lp(-1,-2,8));
    for(final String s:new String[]{"google.com","youtube.com","apple.com","amazon.com","cloudflare.com"})f.addView(m.chip(s,false,new Runnable(){ public void run(){ host.setText(s); go(); }}));
    out=new LinearLayout(m); out.setOrientation(LinearLayout.VERTICAL); out.setLayoutTransition(m.smooth()); col.addView(out);
  }
  void go(){
    final String h=host.getText().toString().trim(); if(h.length()==0)return; out.removeAllViews(); out.addView(m.text("Looking up...",13,Main.SUB,false));
    Main.POOL.execute(new Runnable(){ public void run(){
      InetAddress[] a=null; try{ a=InetAddress.getAllByName(h); }catch(Exception e){}
      final InetAddress[] r=a;
      ui(new Runnable(){ public void run(){
        out.removeAllViews(); if(r==null){ out.addView(m.text("No address found for "+h,14,Main.BAD,false)); return; }
        for(InetAddress x:r){ LinearLayout c=m.card(); out.addView(c,m.lp(-1,-2,8));
          c.addView(m.text(x.getHostAddress(),16,Main.TEXT,true));
          c.addView(m.text("Type: "+(x instanceof Inet6Address?"IPv6":"IPv4")+"   Local link: "+x.isLinkLocalAddress()+"   Loopback: "+x.isLoopbackAddress()+"   Multicast: "+x.isMulticastAddress(),12,Main.SUB,false)); }
      }});
    }});
  }
}

class ReversePage extends Page {
  EditText ip; LinearLayout out;
  ReversePage(){ super("Reverse DNS lookup"); }
  void init(){
    LinearLayout r=new LinearLayout(m); r.setGravity(Gravity.CENTER_VERTICAL); Net.Info i=Net.info(); ip=m.field("IP address",i.gw); r.addView(ip,new LinearLayout.LayoutParams(0,-2,1));
    LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,-2); p.leftMargin=m.dp(8); r.addView(m.btn("Lookup",true,new Runnable(){ public void run(){ go(); }}),p); col.addView(r);
    out=new LinearLayout(m); out.setOrientation(LinearLayout.VERTICAL); col.addView(out);
  }
  void go(){
    final String s=ip.getText().toString().trim(); if(s.length()==0)return; out.removeAllViews(); out.addView(m.text("Looking up...",13,Main.SUB,false),m.lp(-1,-2,12));
    Main.POOL.execute(new Runnable(){ public void run(){
      String n=null; try{ n=InetAddress.getByName(s).getCanonicalHostName(); if(n.equals(s))n=null; }catch(Exception e){}
      final String r=n; ui(new Runnable(){ public void run(){ out.removeAllViews(); LinearLayout c=m.card(); out.addView(c,m.lp(-1,-2,12));
        c.addView(m.text(r!=null?r:"No host name found",16,r!=null?Main.TEXT:Main.SUB,true)); c.addView(m.text(s,12,Main.SUB,false)); }});
    }});
  }
}

class SubnetPage extends Page {
  EditText in; LinearLayout out;
  SubnetPage(){ super("Subnet calculator"); }
  void init(){
    Net.Info i=Net.info(); String pre=i.on&&i.mask.length()>0?i.ip+"/"+Net.prefix(i.mask):"192.168.1.10/24";
    LinearLayout r=new LinearLayout(m); r.setGravity(Gravity.CENTER_VERTICAL); in=m.field("e.g. 192.168.1.10/24",pre); r.addView(in,new LinearLayout.LayoutParams(0,-2,1));
    LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,-2); p.leftMargin=m.dp(8); r.addView(m.btn("Calculate",true,new Runnable(){ public void run(){ calc(); }}),p); col.addView(r);
    out=new LinearLayout(m); out.setOrientation(LinearLayout.VERTICAL); col.addView(out); calc();
  }
  static long toLong(String s){ String[] p=s.trim().split("\\."); if(p.length!=4)throw new NumberFormatException(); long v=0; for(String o:p){ int x=Integer.parseInt(o); if(x<0||x>255)throw new NumberFormatException(); v=v*256+x; } return v; }
  static String str(long v){ return ((v>>24)&255)+"."+((v>>16)&255)+"."+((v>>8)&255)+"."+(v&255); }
  void calc(){
    out.removeAllViews();
    try{
      String[] p=in.getText().toString().trim().split("[/ ]+"); long ip=toLong(p[0]); int pre;
      if(p.length<2)throw new NumberFormatException();
      pre=p[1].contains(".")?Net.prefix(p[1]):Integer.parseInt(p[1]); if(pre<0||pre>32)throw new NumberFormatException();
      long mask=pre==0?0:(0xFFFFFFFFL<<(32-pre))&0xFFFFFFFFL, net=ip&mask, bc=net|(~mask&0xFFFFFFFFL);
      long hosts=pre>=31?(pre==32?1:2):(1L<<(32-pre))-2;
      LinearLayout c=m.card(); out.addView(c,m.lp(-1,-2,12));
      c.addView(m.kv("Network",str(net)+"/"+pre)); c.addView(m.kv("Subnet mask",str(mask))); c.addView(m.kv("Wildcard",str(~mask&0xFFFFFFFFL)));
      c.addView(m.kv("Broadcast",str(bc))); c.addView(m.kv("First host",str(pre>=31?net:net+1))); c.addView(m.kv("Last host",str(pre>=31?bc:bc-1)));
      c.addView(m.kv("Usable hosts",""+hosts));
      long f=ip>>24; c.addView(m.kv("Address type",(ip>>24)==10||(ip>>20)==0xAC1||(ip>>16)==0xC0A8?"Private":(ip>>24)==127?"Loopback":(ip>>16)==0xA9FE?"Link-local":"Public"));
    }catch(Exception e){ out.addView(m.text("Enter an address with a prefix, like 192.168.1.10/24 or 10.0.0.5 255.255.255.0",13,Main.BAD,false),m.lp(-1,-2,12)); }
  }
}

class WolPage extends Page {
  final String pre; EditText mac,bc,name; LinearLayout saved;
  WolPage(String p){ super("Wake on LAN"); pre=p==null?"":p; }
  void init(){
    col.addView(m.text("Sends a magic packet to wake a sleeping PC. The target needs Wake-on-LAN turned on in its BIOS and network settings.",13,Main.SUB,false));
    mac=m.field("MAC address, AA:BB:CC:DD:EE:FF",pre); col.addView(mac,m.lp(-1,-2,12));
    Net.Info i=Net.info(); String b="255.255.255.255";
    if(i.on&&i.mask.length()>0)try{ long ip=SubnetPage.toLong(i.ip),mk=SubnetPage.toLong(i.mask); b=SubnetPage.str(ip|(~mk&0xFFFFFFFFL)); }catch(Exception e){}
    bc=m.field("Broadcast address",b); col.addView(bc,m.lp(-1,-2,8));
    name=m.field("Name (to save)",""); col.addView(name,m.lp(-1,-2,8));
    Flow f=new Flow(m); f.addView(m.btn("Wake",true,new Runnable(){ public void run(){ send(mac.getText().toString(),bc.getText().toString()); }}));
    f.addView(m.btn("Save",false,new Runnable(){ public void run(){ save(); }})); col.addView(f,m.lp(-1,-2,12));
    saved=new LinearLayout(m); saved.setOrientation(LinearLayout.VERTICAL); col.addView(saved,m.lp(-1,-2,12)); draw();
  }
  static boolean valid(String s){ return s.trim().matches("([0-9A-Fa-f]{2}[:-]){5}[0-9A-Fa-f]{2}"); }
  void save(){
    String s=mac.getText().toString().trim(); if(!valid(s)){ m.toast("Invalid MAC address"); return; }
    List<String[]> l=Store.list("wol"); String n=name.getText().toString().trim(); l.add(new String[]{n.length()>0?n:s,s}); Store.saveList("wol",l); draw();
  }
  void draw(){
    saved.removeAllViews(); List<String[]> l=Store.list("wol"); if(l.isEmpty())return;
    saved.addView(m.text("Saved targets",14,Main.PRIMARY,true));
    for(final String[] a:l){
      LinearLayout c=m.card(); c.setOrientation(LinearLayout.HORIZONTAL); c.setGravity(Gravity.CENTER_VERTICAL);
      LinearLayout t=new LinearLayout(m); t.setOrientation(LinearLayout.VERTICAL); t.addView(m.text(a[0],15,Main.TEXT,true)); t.addView(m.text(a[1],12,Main.SUB,false));
      c.addView(t,new LinearLayout.LayoutParams(0,-2,1));
      c.addView(m.btn("Wake",false,new Runnable(){ public void run(){ send(a[1],bc.getText().toString()); }}));
      TextView x=m.text("\u2715",18,Main.SUB,false); x.setPadding(m.dp(14),0,m.dp(6),0);
      x.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){ List<String[]> k=Store.list("wol"); for(int i=k.size()-1;i>=0;i--)if(k.get(i)[1].equals(a[1])&&k.get(i)[0].equals(a[0]))k.remove(i); Store.saveList("wol",k); draw(); }});
      c.addView(x); saved.addView(c,m.lp(-1,-2,8));
    }
  }
  void send(final String macStr,final String bcast){
    if(!valid(macStr)){ m.toast("Invalid MAC address"); return; }
    Main.POOL.execute(new Runnable(){ public void run(){
      String err=null;
      try{
        String[] p=macStr.trim().split("[:-]"); byte[] mb=new byte[6]; for(int i=0;i<6;i++)mb[i]=(byte)Integer.parseInt(p[i],16);
        byte[] pk=new byte[102]; for(int i=0;i<6;i++)pk[i]=(byte)0xFF; for(int i=0;i<16;i++)System.arraycopy(mb,0,pk,6+i*6,6);
        DatagramSocket s=new DatagramSocket(); s.setBroadcast(true); InetAddress a=InetAddress.getByName(bcast.trim());
        for(int port:new int[]{9,7})s.send(new DatagramPacket(pk,pk.length,a,port)); s.close();
      }catch(Exception e){ err=String.valueOf(e.getMessage()); }
      final String er=err; ui(new Runnable(){ public void run(){ m.toast(er==null?"Magic packet sent":"Failed: "+er); }});
    }});
  }
}
