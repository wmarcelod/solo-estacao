package org.soloestacao.app;

import java.nio.ByteBuffer;

/** Offline, deterministic aircraft model for exploring the UI. No network access. */
final class Demo {
    final Flight flight=new Flight();
    int cameraMode=GoPro.VIDEO, photos;
    boolean filming;
    private long lastCamStep=-1;
    int mode=5;
    boolean armed=true, climbing=false;
    double alt=12.4, north, east, vn, ve, heading=42;
    long prev=-1;
    Demo(){this(true);}
    Demo(boolean flying){armed=flying;alt=flying?12.4:0;mode=flying?5:0;north=flying?18:0;east=flying?12:0;}
    void step(long now) {
        double dt=prev<0?0:Math.min(1,(now-prev)/1000.0);prev=now;
        double distance=Math.hypot(north,east);vn=ve=0;
        if(mode==6 && distance>.05 && dt>0){
            double step=Math.min(distance,4*dt);
            vn=-north/distance*step/dt;ve=-east/distance*step/dt;north+=vn*dt;east+=ve*dt;
            heading=(Math.toDegrees(Math.atan2(ve,vn))+360)%360;
        }else if(mode==9 || (mode==6 && distance<=.05)) {alt=Math.max(0,alt-2*dt);if(alt==0)armed=false;}
        else if(climbing) {alt=Math.min(3,alt+1.3*dt);if(alt>=3)climbing=false;}
        ByteBuffer h=Mav.le(new byte[9]);h.putInt(mode).put((byte)2).put((byte)3)
            .put((byte)(armed?129:1)).put((byte)(armed?4:3)).put((byte)3);
        feed(0,h,now);
        ByteBuffer s=Mav.le(new byte[31]);s.putShort(14,(short)15720).put(30,(byte)78);feed(1,s,now);
        ByteBuffer g=Mav.le(new byte[30]);g.putShort(20,(short)85).put(28,(byte)3).put(29,(byte)14);feed(24,g,now);
        ByteBuffer home=Mav.le(new byte[52]);home.putInt(0,-220000000).putInt(4,-480000000);feed(242,home,now);
        ByteBuffer p=Mav.le(new byte[28]);p.putInt(4,-220000000+(int)(north*1e7/111320))
            .putInt(8,-480000000+(int)(east*1e7/(111320*Math.cos(Math.toRadians(22)))))
            .putInt(16,(int)(alt*1000)).putShort(20,(short)Math.round(vn*100)).putShort(22,(short)Math.round(ve*100))
            .putShort(26,(short)Math.round(heading*100));feed(33,p,now);
        if(lastCamStep<0 || now-lastCamStep>=160){
            lastCamStep=now;cameraBeat(now);
            byte[] command=flight.camera.poll(flight,now);
            if(command!=null)Mav.read(command,command.length,f->{
                int cmd=Mav.u(f.data().get(2)),v=Mav.u(f.data().get(3));
                if(cmd==GoPro.MODE)cameraMode=v;
                else if(cameraMode==GoPro.PHOTO && v==1)photos++;
                else if(cameraMode==GoPro.VIDEO)filming=v==1;
                flight.accept(new Mav.Frame(1,GoPro.GIMBAL,Mav.GOPRO_SET_RESPONSE,Mav.le(new byte[]{(byte)cmd,0})),now);
                cameraBeat(now);
            });
        }
    }
    private void cameraBeat(long t){
        flight.accept(new Mav.Frame(1,GoPro.GIMBAL,Mav.GOPRO_HEARTBEAT,
            Mav.le(new byte[]{GoPro.CONNECTED,(byte)cameraMode,(byte)(filming?1:0)})),t);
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
