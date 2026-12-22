package com.kai.netscan;
import android.app.Activity;
import android.animation.LayoutTransition;
import android.content.*;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.text.InputType;
import android.view.*;
import android.view.animation.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;

public class Main extends Activity {
  static int BG=0xff141218, CARD=0xff2b2930, FIELD=0xff36343b, PRIMARY=0xffd0bcff, ONP=0xff381e72, TONAL=0xff4a4458, ONT=0xffe8def8, NAV=0xff211f26,
    TEXT=0xffe6e0e9, SUB=0xffcac4d0, LINE=0xff49454f, GOOD=0xff81c995, WARN=0xffffb74d, BAD=0xffff8a80;
  static int startTab=0;
  static int alpha(int c,int a){ return (c&0x00ffffff)|(a<<24); }
  static Main I; float d; final Handler h=new Handler(Looper.getMainLooper());
  static final ExecutorService POOL=Executors.newFixedThreadPool(64,new ThreadFactory(){ public Thread newThread(Runnable r){ Thread t=new Thread(r); t.setDaemon(true); return t; }});
  final ArrayList<Page> stack=new ArrayList<Page>(); FrameLayout stage; LinearLayout bar,nav; TextView barTitle; Page homePage,settingsPage; Page[] tabs; Ico[] navIco; int tab=0;

  int dp(float v){ return (int)(v*d+.5f); }
  GradientDrawable rr(int color,float r){ GradientDrawable g=new GradientDrawable(); g.setColor(color); g.setCornerRadius(dp(r)); return g; }
  Drawable rip(Drawable x){ return new RippleDrawable(ColorStateList.valueOf(Theme.light?0x22000000:0x33ffffff),x,null); }
  TextView text(String s,float size,int color,boolean bold){
    TextView t=new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color);
    if(bold)t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL)); return t;
  }
  LinearLayout.LayoutParams lp(int w,int hh,int top){ LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(w,hh); p.topMargin=dp(top); return p; }
  LinearLayout card(){ LinearLayout c=new LinearLayout(this); c.setOrientation(LinearLayout.VERTICAL); c.setPadding(dp(16),dp(14),dp(16),dp(14)); c.setBackground(rr(CARD,20)); return c; }
  LinearLayout tappable(final LinearLayout c,final Runnable r){ c.setBackground(rip(rr(CARD,20))); c.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){ r.run(); }}); press(c); return c; }
  TextView btn(String s,boolean filled,final Runnable r){
    TextView t=text(s,14,filled?ONP:ONT,true); t.setGravity(Gravity.CENTER); t.setPadding(dp(18),dp(10),dp(18),dp(10));
    t.setBackground(rip(rr(filled?PRIMARY:TONAL,20)));
    t.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){ r.run(); }}); press(t); return t;
  }
  TextView chip(String s,boolean on,final Runnable r){
    TextView t=text(s,13,on?ONT:SUB,false); t.setPadding(dp(12),dp(7),dp(12),dp(7));
    GradientDrawable g=rr(on?TONAL:0,10); g.setStroke(dp(1),LINE); t.setBackground(rip(g));
    t.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){ r.run(); }}); press(t); return t;
  }
  EditText field(String hint,String val){
    EditText e=new EditText(this); e.setHint(hint); e.setText(val); e.setSingleLine(); e.setTextColor(TEXT); e.setHintTextColor(alpha(SUB,0x99));
    e.setTextSize(15); e.setPadding(dp(14),dp(12),dp(14),dp(12)); e.setBackground(rr(FIELD,12)); return e;
  }
  View kv(String k,String v){
    LinearLayout r=new LinearLayout(this); r.setPadding(0,dp(6),0,dp(6));
    TextView a=text(k,13,SUB,false); TextView b=text(v,14,TEXT,false); b.setGravity(Gravity.END); b.setTextIsSelectable(true);
    r.addView(a,new LinearLayout.LayoutParams(0,-2,1)); r.addView(b,new LinearLayout.LayoutParams(0,-2,2)); return r;
  }
  LayoutTransition smooth(){
    LayoutTransition t=new LayoutTransition(); t.enableTransitionType(LayoutTransition.CHANGING); t.setDuration(260);
    t.setInterpolator(LayoutTransition.APPEARING,new DecelerateInterpolator(2f)); t.setInterpolator(LayoutTransition.CHANGE_APPEARING,new DecelerateInterpolator(2f)); t.setInterpolator(LayoutTransition.CHANGING,new DecelerateInterpolator(2f));
    t.setStartDelay(LayoutTransition.APPEARING,0); t.setStartDelay(LayoutTransition.CHANGE_APPEARING,0); t.setStartDelay(LayoutTransition.CHANGING,0); t.setStartDelay(LayoutTransition.DISAPPEARING,0); t.setStartDelay(LayoutTransition.CHANGE_DISAPPEARING,0);
    return t;
  }
  View divider(){ View v=new View(this); v.setBackgroundColor(LINE); v.setLayoutParams(new LinearLayout.LayoutParams(-1,1)); return v; }
  TextView badge(String s,int bg,int fg){
    TextView b=text(s,s.length()>2?11:14,fg,true); b.setGravity(Gravity.CENTER); b.setBackground(rr(bg,22)); b.setLayoutParams(new LinearLayout.LayoutParams(dp(44),dp(44))); return b;
  }
  void press(View v){
    v.setOnTouchListener(new View.OnTouchListener(){ public boolean onTouch(View x,MotionEvent e){
      int a=e.getActionMasked();
      if(a==MotionEvent.ACTION_DOWN)x.animate().scaleX(.96f).scaleY(.96f).setDuration(90).setInterpolator(new DecelerateInterpolator());
      else if(a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_CANCEL)x.animate().scaleX(1f).scaleY(1f).setDuration(220).setInterpolator(new OvershootInterpolator(2f));
      return false; }});
  }
  void toast(String s){ Toast.makeText(this,s,Toast.LENGTH_SHORT).show(); }
  void copy(String s){ ((ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("t",s)); toast("Copied"); }

  public void onCreate(Bundle b){
    super.onCreate(b); I=this; d=getResources().getDisplayMetrics().density;
    Theme.apply(); setTheme(Theme.light?android.R.style.Theme_Material_Light_NoActionBar:android.R.style.Theme_Material_NoActionBar);
    getWindow().setStatusBarColor(BG); getWindow().setNavigationBarColor(NAV);
    int ui=Theme.light?(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|(Build.VERSION.SDK_INT>=26?0x10:0)):0;
    getWindow().getDecorView().setSystemUiVisibility(ui);
    LinearLayout root=new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setBackgroundColor(BG);
    bar=new LinearLayout(this); bar.setGravity(Gravity.CENTER_VERTICAL); bar.setPadding(dp(4),dp(6),dp(16),dp(6));
    TextView back=text("\u2190",26,TEXT,false); back.setPadding(dp(14),dp(6),dp(14),dp(6)); back.setBackground(rip(rr(0,24)));
    back.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){ pop(); }});
    barTitle=text("",20,TEXT,false); bar.addView(back); bar.addView(barTitle);
    stage=new FrameLayout(this);
    nav=new LinearLayout(this); nav.setBackgroundColor(NAV); nav.setPadding(dp(8),dp(8),dp(8),dp(10));
    root.addView(bar); root.addView(stage,new LinearLayout.LayoutParams(-1,0,1)); root.addView(nav);
    rootView=root;
    root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener(){ public WindowInsets onApplyWindowInsets(View v,WindowInsets in){
      inL=in.getSystemWindowInsetLeft(); inT=in.getSystemWindowInsetTop(); inR=in.getSystemWindowInsetRight(); inB=in.getSystemWindowInsetBottom();
      applyInsets(); return in; }});
    setContentView(root);
    homePage=new HomePage(); settingsPage=new SettingsPage(); tabs=new Page[]{homePage,new ToolsPage(),new MapPage(),new MobileTab(),settingsPage};
    String[] names={"Home","Tools","Map","Mobile","Settings"}; int[] icos={Ico.HOME,Ico.TOOLS,Ico.PIN,Ico.TOWER,Ico.GEAR}; navIco=new Ico[5];
    for(int i=0;i<5;i++){ final int n=i; LinearLayout t=new LinearLayout(this); t.setOrientation(LinearLayout.VERTICAL); t.setGravity(Gravity.CENTER); t.setPadding(0,dp(8),0,dp(8));
      navIco[i]=new Ico(this,icos[i],SUB); t.addView(navIco[i],new LinearLayout.LayoutParams(dp(24),dp(24)));
      TextView l=text(names[i],10.5f,SUB,true); l.setGravity(Gravity.CENTER); l.setMaxLines(1); t.addView(l,lp(-2,-2,2));
      t.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){ selectTab(n); }});
      LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1); p.leftMargin=dp(2); p.rightMargin=dp(2); nav.addView(t,p); }
    backCallback();
    if(checkSelfPermission("android.permission.ACCESS_FINE_LOCATION")!=0)requestPermissions(new String[]{"android.permission.ACCESS_FINE_LOCATION"},1);
    Mon.start(this);
    selectTab(startTab); boolean fresh=startTab==0; startTab=0;
    if(fresh&&Store.auto()&&b==null)push(new DevicesPage());
  }
  // Android 15+ draws apps edge-to-edge when targetSdk >= 35, so keep content clear of the system bars.
  LinearLayout rootView; int inL,inT,inR,inB;
  void applyInsets(){
    if(rootView==null)return; boolean navOn=nav.getVisibility()==View.VISIBLE;
    rootView.setPadding(inL,inT,inR,navOn?0:inB);
    nav.setPadding(dp(8),dp(8),dp(8),dp(10)+inB);
  }
  static String ver(){ try{ return I.getPackageManager().getPackageInfo(I.getPackageName(),0).versionName; }catch(Exception e){ return ""; } }
  Page top(){ return stack.get(stack.size()-1); }
  void present(Page p){ present(p,0); }
  void present(Page p,int dir){
    stage.removeAllViews(); stage.addView(p.sv); boolean sub=stack.size()>1;
    bar.setVisibility(sub?View.VISIBLE:View.GONE); nav.setVisibility(sub?View.GONE:View.VISIBLE); barTitle.setText(p.title); applyInsets();
    if(!sub)for(int i=0;i<5;i++){ LinearLayout t=(LinearLayout)nav.getChildAt(i); boolean on=i==tab; t.setBackground(rr(on?TONAL:0,20)); navIco[i].setColor(on?ONT:SUB); ((TextView)t.getChildAt(1)).setTextColor(on?ONT:SUB); }
    if(!p.inited){ p.inited=true; p.init(); } p.open();
    p.sv.animate().cancel(); p.sv.setAlpha(0f); p.sv.setTranslationX(dir*dp(48));
    p.sv.animate().alpha(1f).translationX(0).setDuration(240).setInterpolator(new DecelerateInterpolator(2f)).withLayer();
  }
  void push(Page p){ if(!stack.isEmpty())top().close(); stack.add(p); present(p,1); }
  void pop(){ if(stack.size()<=1)return; Page p=stack.remove(stack.size()-1); p.dead=true; p.close(); present(top(),-1); }
  void selectTab(int n){
    while(!stack.isEmpty()){ Page p=stack.remove(stack.size()-1); p.close(); if(!isTab(p))p.dead=true; }
    tab=n; stack.add(tabs[n]); present(top());
  }
  boolean isTab(Page p){ for(Page t:tabs)if(t==p)return true; return false; }
  // Back: close the open tool, then return to Home, then leave the app.
  void handleBack(){ if(stack.size()>1)pop(); else if(tab!=0)selectTab(0); else finish(); }
  public void onBackPressed(){ handleBack(); }
  // Apps targeting Android 13+ with predictive back never get onBackPressed(), so register a callback (via reflection: the build SDK is older).
  void backCallback(){
    if(Build.VERSION.SDK_INT<33)return;
    try{
      Class<?> cb=Class.forName("android.window.OnBackInvokedCallback"), disp=Class.forName("android.window.OnBackInvokedDispatcher");
      Object proxy=java.lang.reflect.Proxy.newProxyInstance(cb.getClassLoader(),new Class<?>[]{cb},new java.lang.reflect.InvocationHandler(){
        public Object invoke(Object p,java.lang.reflect.Method me,Object[] a){
          String n=me.getName(); if(n.equals("onBackInvoked"))handleBack(); else if(n.equals("hashCode"))return Integer.valueOf(System.identityHashCode(p)); else if(n.equals("equals"))return Boolean.valueOf(p==a[0]); else if(n.equals("toString"))return "KaiBack"; return null; }});
      Object d2=Activity.class.getMethod("getOnBackInvokedDispatcher").invoke(this);
      disp.getMethod("registerOnBackInvokedCallback",int.class,cb).invoke(d2,Integer.valueOf(0),proxy);
    }catch(Throwable e){}
  }
  protected void onResume(){ super.onResume(); if(!stack.isEmpty())top().open(); }
  protected void onPause(){ if(!stack.isEmpty())top().close(); super.onPause(); }
  public void onRequestPermissionsResult(int c,String[] p,int[] r){ if(!stack.isEmpty())top().perm(); }
}
