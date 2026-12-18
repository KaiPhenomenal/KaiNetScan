package com.kai.netscan;
import java.util.*;

/** Minimal QR Code encoder: byte mode, error correction M, versions 1-10. Algorithm follows the public QR spec (ISO 18004). */
class Qr {
  static final int[] ECC={-1,10,16,26,18,24,16,18,22,22,26}, BLOCKS={-1,1,1,1,2,2,4,4,4,5,5};
  final int size; final boolean[][] mod,fn;

  static int raw(int v){ int r=(16*v+128)*v+64; if(v>=2){ int a=v/7+2; r-=(25*a-10)*a-55; if(v>=7)r-=36; } return r; }
  static int dataCw(int v){ return raw(v)/8-ECC[v]*BLOCKS[v]; }

  static boolean[][] encode(String text){
    byte[] b; try{ b=text.getBytes("UTF-8"); }catch(Exception e){ b=text.getBytes(); }
    int v=1; while(v<=10){ int cc=v<10?8:16; if(4+cc+8*b.length<=dataCw(v)*8)break; v++; }
    if(v>10)return null;
    return new Qr(v,b).mod;
  }

  Qr(int v,byte[] text){
    size=v*4+17; mod=new boolean[size][size]; fn=new boolean[size][size];
    List<Boolean> bits=new ArrayList<Boolean>(); put(bits,4,4); put(bits,text.length,v<10?8:16); for(byte x:text)put(bits,x&255,8);
    int cap=dataCw(v)*8; for(int i=0;i<4&&bits.size()<cap;i++)bits.add(false); while(bits.size()%8!=0)bits.add(false);
    for(int pad=0xEC;bits.size()<cap;pad^=0xEC^0x11)put(bits,pad,8);
    byte[] data=new byte[bits.size()/8]; for(int i=0;i<bits.size();i++)if(bits.get(i))data[i>>3]|=1<<(7-(i&7));
    drawFunctions(v); drawCodewords(interleave(data,v)); mask(0); drawFormat(0);
  }
  static void put(List<Boolean> l,int val,int n){ for(int i=n-1;i>=0;i--)l.add(((val>>i)&1)!=0); }

  void set(int x,int y,boolean d){ mod[y][x]=d; fn[y][x]=true; }
  void drawFunctions(int v){
    for(int i=0;i<size;i++){ set(6,i,i%2==0); set(i,6,i%2==0); }
    finder(3,3); finder(size-4,3); finder(3,size-4);
    int[] al=align(v); int n=al.length;
    for(int i=0;i<n;i++)for(int j=0;j<n;j++){ if((i==0&&j==0)||(i==0&&j==n-1)||(i==n-1&&j==0))continue;
      for(int dy=-2;dy<=2;dy++)for(int dx=-2;dx<=2;dx++)set(al[i]+dx,al[j]+dy,Math.max(Math.abs(dx),Math.abs(dy))!=1); }
    drawFormat(0);
    if(v>=7){ int rem=v; for(int i=0;i<12;i++)rem=(rem<<1)^((rem>>11)*0x1F25); int bits=(v<<12)|rem;
      for(int i=0;i<18;i++){ boolean bit=((bits>>i)&1)!=0; int a=size-11+i%3,c=i/3; set(a,c,bit); set(c,a,bit); } }
  }
  void finder(int x,int y){ for(int dy=-4;dy<=4;dy++)for(int dx=-4;dx<=4;dx++){ int d=Math.max(Math.abs(dx),Math.abs(dy)),xx=x+dx,yy=y+dy; if(xx>=0&&xx<size&&yy>=0&&yy<size)set(xx,yy,d!=2&&d!=4); } }
  int[] align(int v){ if(v==1)return new int[0]; int n=v/7+2, step=(v*8+n*3+5)/(n*4-4)*2; int[] r=new int[n]; r[0]=6; for(int i=n-1,pos=size-7;i>=1;i--,pos-=step)r[i]=pos; return r; }
  void drawFormat(int mask){
    int data=(0<<3)|mask, rem=data; for(int i=0;i<10;i++)rem=(rem<<1)^((rem>>9)*0x537); int bits=((data<<10)|rem)^0x5412;
    for(int i=0;i<=5;i++)set(8,i,bit(bits,i)); set(8,7,bit(bits,6)); set(8,8,bit(bits,7)); set(7,8,bit(bits,8)); for(int i=9;i<15;i++)set(14-i,8,bit(bits,i));
    for(int i=0;i<8;i++)set(size-1-i,8,bit(bits,i)); for(int i=8;i<15;i++)set(8,size-15+i,bit(bits,i)); set(8,size-8,true);
  }
  static boolean bit(int x,int i){ return ((x>>i)&1)!=0; }

  byte[] interleave(byte[] data,int v){
    int nb=BLOCKS[v],eccLen=ECC[v],rawCw=raw(v)/8,nShort=nb-rawCw%nb,shortLen=rawCw/nb; byte[][] blocks=new byte[nb][]; byte[] div=divisor(eccLen);
    for(int i=0,k=0;i<nb;i++){ int len=shortLen-eccLen+(i<nShort?0:1); byte[] dat=Arrays.copyOfRange(data,k,k+len); k+=len;
      byte[] blk=Arrays.copyOf(dat,shortLen+1); byte[] ecc=remainder(dat,div); System.arraycopy(ecc,0,blk,blk.length-eccLen,eccLen); blocks[i]=blk; }
    byte[] res=new byte[rawCw]; int k=0;
    for(int i=0;i<blocks[0].length;i++)for(int j=0;j<nb;j++)if(i!=shortLen-eccLen||j>=nShort)res[k++]=blocks[j][i];
    return res;
  }
  void drawCodewords(byte[] d){
    int i=0;
    for(int right=size-1;right>=1;right-=2){ if(right==6)right=5;
      for(int vert=0;vert<size;vert++)for(int j=0;j<2;j++){ int x=right-j; boolean up=((right+1)&2)==0; int y=up?size-1-vert:vert;
        if(!fn[y][x]&&i<d.length*8){ mod[y][x]=bit(d[i>>>3],7-(i&7)); i++; } } }
  }
  void mask(int m){ for(int y=0;y<size;y++)for(int x=0;x<size;x++)if(!fn[y][x]&&(x+y)%2==0)mod[y][x]=!mod[y][x]; }

  static int mul(int x,int y){ int z=0; for(int i=7;i>=0;i--){ z=(z<<1)^((z>>7)*0x11D); z^=((y>>i)&1)*x; } return z; }
  static byte[] divisor(int deg){ byte[] r=new byte[deg]; r[deg-1]=1; int root=1; for(int i=0;i<deg;i++){ for(int j=0;j<deg;j++){ r[j]=(byte)mul(r[j]&255,root); if(j+1<deg)r[j]^=r[j+1]; } root=mul(root,2); } return r; }
  static byte[] remainder(byte[] data,byte[] div){ byte[] r=new byte[div.length]; for(byte b:data){ int f=(b^r[0])&255; System.arraycopy(r,1,r,0,r.length-1); r[r.length-1]=0; for(int i=0;i<r.length;i++)r[i]^=mul(div[i]&255,f); } return r; }
}
