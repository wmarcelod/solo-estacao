package org.soloestacao.app;

import java.nio.ByteBuffer;

/** Offline, deterministic aircraft model for exploring the UI. No network access. */
final class Demo {
    final Flight flight=new Flight();
    int mode=5;
    boolean armed=true, climbing=false;
    double alt=12.4;
    long prev=-1;
    void step(long now) {
        double dt=prev<0?0:Math.min(1,(now-prev)/1000.0);prev=now;
        if(mode==9 || mode==6) {alt=Math.max(0,alt-2*dt);if(alt==0)armed=false;}
        else if(climbing) {alt=Math.min(3,alt+1.3*dt);if(alt>=3)climbing=false;}
        ByteBuffer h=Mav.le(new byte[9]);h.putInt(mode).put((byte)2).put((byte)3)
            .put((byte)(armed?129:1)).put((byte)(armed?4:3)).put((byte)3);
        feed(0,h,now);
        ByteBuffer s=Mav.le(new byte[31]);s.putShort(14,(short)15720).put(30,(byte)78);feed(1,s,now);
        ByteBuffer g=Mav.le(new byte[30]);g.put(28,(byte)3).put(29,(byte)14);feed(24,g,now);
        ByteBuffer p=Mav.le(new byte[28]);p.putInt(4,-220000000).putInt(8,-480000000)
            .putInt(16,(int)(alt*1000)).putShort(26,(short)4200);feed(33,p,now);
    }
    void apply(Flight.Action a,long now) {
        if(flight.request(a,now)==null)return;
        if(a.mode>=0){mode=a.mode;climbing=false;}
        else if(a==Flight.Action.ARM)armed=true;
        else if(a==Flight.Action.TAKEOFF)climbing=true;
        step(now);
    }
    private void feed(int id,ByteBuffer b,long now) {flight.accept(new Mav.Frame(1,1,id,b),now);}
}
