package com.kai.netscan;
import android.content.res.Configuration;
import android.graphics.Color;

class Theme {
  static final String[] ACCENTS={"Purple","Blue","Teal","Green","Orange","Pink"};
  static final float[] HUE={265,212,175,125,28,332};
  static final String[] MODES={"System","Dark","Light","Black"};
  static boolean light;

  static int hsl(float h,float s,float l){
    float c=(1-Math.abs(2*l-1))*s, x=c*(1-Math.abs((h/60f)%2-1)), mm=l-c/2, r=0,g=0,b=0;
    if(h<60){r=c;g=x;}else if(h<120){r=x;g=c;}else if(h<180){g=c;b=x;}else if(h<240){g=x;b=c;}else if(h<300){r=x;b=c;}else{r=c;b=x;}
    return Color.rgb(Math.round((r+mm)*255),Math.round((g+mm)*255),Math.round((b+mm)*255));
  }
  static int accentColor(int i){ return hsl(HUE[i%6],.85f,.62f); }
  static void apply(){
    int mode=Store.geti("theme",0), ac=Math.max(0,Store.geti("accent",0))%6; float h=HUE[ac];
    int night=Main.I.getResources().getConfiguration().uiMode&Configuration.UI_MODE_NIGHT_MASK;
    boolean dark=mode==1||mode==3||(mode==0&&night==Configuration.UI_MODE_NIGHT_YES);
    light=!dark;
    if(dark){
      boolean black=mode==3;
      Main.BG=black?0xff000000:0xff141218; Main.CARD=black?0xff1b191e:0xff2b2930; Main.FIELD=black?0xff29262c:0xff36343b; Main.NAV=black?0xff0c0b0d:0xff211f26;
      Main.TEXT=0xffe6e0e9; Main.SUB=0xffcac4d0; Main.LINE=0xff49454f; Main.GOOD=0xff81c995; Main.WARN=0xffffb74d; Main.BAD=0xffff8a80;
      Main.PRIMARY=hsl(h,.85f,.82f); Main.ONP=hsl(h,.6f,.2f); Main.TONAL=hsl(h,.16f,.27f); Main.ONT=hsl(h,.5f,.9f);
    }else{
      Main.BG=0xfffef7ff; Main.CARD=0xfff3edf7; Main.FIELD=0xffe7e0ec; Main.NAV=0xffeee8f2;
      Main.TEXT=0xff1d1b20; Main.SUB=0xff49454f; Main.LINE=0xffcac4d0; Main.GOOD=0xff2e7d32; Main.WARN=0xffc25e00; Main.BAD=0xffb3261e;
      Main.PRIMARY=hsl(h,.5f,.4f); Main.ONP=0xffffffff; Main.TONAL=hsl(h,.55f,.9f); Main.ONT=hsl(h,.55f,.16f);
    }
  }
}
