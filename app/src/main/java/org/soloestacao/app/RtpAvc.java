package org.soloestacao.app;

import java.io.ByteArrayOutputStream;
import java.util.Arrays;

/** RFC 6184, non-interleaved H.264. Depacketizes one access unit at a time. */
final class RtpAvc {
    interface Sink {void frame(byte[] au,byte[] sps,byte[] pps,boolean key,long pts);}
    private static final byte[] PREFIX={0,0,0,1};
    private static final int MAX=2*1024*1024;
    final Sink sink;
    private final ByteArrayOutputStream au=new ByteArrayOutputStream(),fragment=new ByteArrayOutputStream();
    private byte[] sps,pps;
    private long stamp=-1,ssrc=-1;
    private int last=-1;
    private boolean damaged,key,vcl,fragmenting,needKey=true;
    RtpAvc(Sink sink){this.sink=sink;}
    private static int u(byte[] a,int i){return a[i]&255;}
    private static long word(byte[] a,int i){return ((long)u(a,i)<<24)|(u(a,i+1)<<16)|(u(a,i+2)<<8)|u(a,i+3);}
    private void begin(){au.reset();fragment.reset();key=vcl=damaged=fragmenting=false;}
    private void damage(){damaged=true;needKey=true;fragmenting=false;fragment.reset();}
    private void nal(byte[] a,int offset,int n){
        if(n<1 || au.size()+n+4>MAX){damage();return;}
        int type=u(a,offset)&31;
        if(type<1 || type>23){damage();return;}
        if(type==7 || type==8){
            if(n>65536){damage();return;}
            byte[] param=new byte[n+4];param[3]=1;System.arraycopy(a,offset,param,4,n);
            if(type==7)sps=param;else pps=param;
        }
        key|=type==5;vcl|=type>=1 && type<=5;
        au.write(PREFIX,0,4);au.write(a,offset,n);
    }
    void packet(byte[] a,int n){
        if(n<13 || (u(a,0)>>6)!=2 || (u(a,1)&127)!=96)return;
        int i=12+4*(u(a,0)&15);
        if((u(a,0)&16)!=0){if(i+4>n)return;i+=4+4*((u(a,i+2)<<8)|u(a,i+3));}
        if((u(a,0)&32)!=0){int padding=u(a,n-1);if(padding<1)return;n-=padding;}
        if(i>=n)return;
        int seq=u(a,2)*256+u(a,3);long ts=word(a,4),src=word(a,8);
        if(ssrc!=src){begin();sps=pps=null;needKey=true;ssrc=src;last=-1;stamp=-1;}
        if(last>=0 && seq==last)return;
        boolean gap=last>=0 && seq!=((last+1)&65535);
        last=seq;
        if(ts!=stamp){if(au.size()>0 || fragmenting)needKey=true;begin();stamp=ts;}
        if(gap)damage();
        int type=u(a,i)&31;
        if(!damaged){
            if(type==28 && i+2<n){
                int h=u(a,i+1);
                if((h&128)!=0){if(fragmenting){damage();return;}fragmenting=true;fragment.reset();fragment.write((u(a,i)&224)|(h&31));}
                if(!fragmenting || fragment.size()+n-i-2>MAX){damage();return;}
                fragment.write(a,i+2,n-i-2);
                if((h&64)!=0){byte[] v=fragment.toByteArray();fragmenting=false;nal(v,0,v.length);}
            }else if(type==24 && !fragmenting){
                int p=i+1;while(p+2<=n && !damaged){int z=(u(a,p)<<8)+u(a,p+1);p+=2;if(z<1 || z>n-p){damage();break;}nal(a,p,z);p+=z;}
                if(p!=n)damage();
            }else if(type>=1 && type<=23 && !fragmenting)nal(a,i,n-i);
            else damage();
        }
        if((u(a,1)&128)!=0){
            if(!damaged && !fragmenting && vcl && sps!=null && pps!=null && (!needKey || key)){
                sink.frame(au.toByteArray(),sps,pps,key,ts*1000/90);needKey=false;
            }else if(fragmenting)needKey=true;
            begin();
        }
    }
}
