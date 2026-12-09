package org.soloestacao.app;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;
import java.util.function.Consumer;

/** MAVLink common messages used by this station. All byte offsets are wire offsets. */
final class Mav {
    static final int HEARTBEAT=0, SYS_STATUS=1, SET_MODE=11, GPS_RAW_INT=24,
        GLOBAL_POSITION_INT=33, COMMAND_LONG=76, COMMAND_ACK=77, HOME_POSITION=242, STATUSTEXT=253;
    static final int GOPRO_HEARTBEAT=215, GOPRO_SET_REQUEST=218, GOPRO_SET_RESPONSE=219;
    record Frame(int system, int component, int id, ByteBuffer data) {}
    static ByteBuffer le(byte[] bytes) { return ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN); }
    static int u(byte b) { return b & 255; }
    static int extra(int id) {
        return switch(id) {
            case 0 -> 50; case 1 -> 124; case 11 -> 89; case 24 -> 24;
            case 215 -> 101; case 218 -> 17; case 219 -> 162;
            case 33,242 -> 104; case 76 -> 152; case 77 -> 143; case 253 -> 83; default -> -1;
        };
    }
    static int base(int id) {
        return switch(id) {
            case 0 -> 9; case 1 -> 31; case 11 -> 6; case 24 -> 30;
            case 215 -> 3; case 218 -> 7; case 219 -> 2;
            case 33 -> 28; case 76 -> 33; case 77 -> 3; case 242 -> 52; case 253 -> 51; default -> 0;
        };
    }
    static int add(int crc, int b) {
        int tmp=(b ^ crc) & 255;
        tmp=(tmp ^ (tmp << 4)) & 255;
        return ((crc >>> 8) ^ (tmp << 8) ^ (tmp << 3) ^ (tmp >>> 4)) & 65535;
    }
    static int crc(byte[] a,int start,int end,int id) {
        int c=65535;
        for(int i=start;i<end;i++) c=add(c,u(a[i]));
        return add(c,extra(id));
    }
    // A Solo controller can concatenate several complete frames in one UDP datagram.
    static void read(byte[] a,int len,Consumer<Frame> receive) {
        for(int i=0;i+8<=len;) {
            int magic=u(a[i]);
            if(magic!=254 && magic!=253) {i++;continue;}
            boolean v2=magic==253;
            int header=v2?10:6;
            if(i+header+2>len) break;
            int n=u(a[i+1]), flags=v2?u(a[i+2]):0;
            int end=i+header+n, next=end+2+((flags&1)!=0?13:0);
            if(next>len) break;
            int id=v2?u(a[i+7])+(u(a[i+8])<<8)+(u(a[i+9])<<16):u(a[i+5]);
            // No signing key in this application. Never treat signed/unknown envelopes as trusted.
            if(flags==0 && extra(id)>=0 && (v2?n>0:n==base(id))
                    && crc(a,i+1,end,id)==(u(a[end])|(u(a[end+1])<<8))) {
                byte[] p=new byte[Math.max(base(id),n)];
                System.arraycopy(a,i+header,p,0,n);
                receive.accept(new Frame(u(a[i+(v2?5:3)]),u(a[i+(v2?6:4)]),id,le(p)));
            }
            i=next;
        }
    }
    static byte[] encode(int seq,int sys,int comp,int id,byte[] p) {
        byte[] a=new byte[p.length+8];
        a[0]=(byte)254; a[1]=(byte)p.length; a[2]=(byte)seq;
        a[3]=(byte)sys; a[4]=(byte)comp; a[5]=(byte)id;
        System.arraycopy(p,0,a,6,p.length);
        int c=crc(a,1,6+p.length,id);
        a[a.length-2]=(byte)c; a[a.length-1]=(byte)(c>>8);
        return a;
    }
    static byte[] action(int seq,int sys,Flight.Action action) {
        boolean mode=action.mode>=0;
        ByteBuffer p=le(new byte[mode?6:33]);
        if(mode) p.putInt(action.mode).put((byte)sys).put((byte)1);
        else {
            if(action==Flight.Action.ARM) p.putFloat(0,1);
            if(action==Flight.Action.TAKEOFF) p.putFloat(24,3);
            p.putShort(28,(short)action.command).put(30,(byte)sys).put(31,(byte)1);
        }
        return encode(seq,255,190,mode?SET_MODE:COMMAND_LONG,p.array());
    }
    static byte[] goPro(int seq,int system,int command,int value){
        return encode(seq,255,190,GOPRO_SET_REQUEST,new byte[]{(byte)system,(byte)GoPro.GIMBAL,(byte)command,(byte)value,0,0,0});
    }
    private Mav() {}
}
