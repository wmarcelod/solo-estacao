package org.soloestacao.app;

import static org.junit.Assert.*;
import org.junit.Test;
import java.util.*;
public class VideoTest{
    final List<byte[]> frames=new ArrayList<>();
    final RtpAvc decoder=new RtpAvc((au,s,p,k,t)->frames.add(au));
    void pkt(int seq,int ts,boolean marker,int...bytes){
        byte[] p=new byte[12+bytes.length];p[0]=(byte)128;p[1]=(byte)(marker?224:96);p[2]=(byte)(seq>>8);
        p[3]=(byte)seq;p[7]=(byte)ts;p[11]=1;for(int i=0;i<bytes.length;i++)p[12+i]=(byte)bytes[i];
        decoder.packet(p,p.length);
    }
    void config(){pkt(0,0,true,24,0,2,0x67,1,0,2,0x68,2);}
    @Test public void singleAndFragmentedNals(){
        config();pkt(1,1,false,0x7c,0x85,5,6);pkt(2,1,true,0x7c,0x45,7);
        assertArrayEquals(new byte[]{0,0,0,1,0x65,5,6,7},frames.get(0));
        pkt(3,2,true,0x41,11);assertEquals(2,frames.size());
    }
    @Test public void lossDropsDependentFramesUntilNextIdr(){
        config();pkt(1,1,true,0x65,0);pkt(2,2,false,0x7c,0x81,0);pkt(4,2,true,0x7c,0x41,4);
        pkt(5,3,true,0x41,2);assertEquals(1,frames.size());pkt(6,4,true,0x65,4);assertEquals(2,frames.size());
    }
    @Test public void rejectsMalformedStapAndUnknownPayload(){
        config();pkt(1,1,true,24,0,30,0x65);pkt(2,2,true,30,0x65);pkt(3,3,true,0x41,4);
        assertTrue(frames.isEmpty());
    }
}
