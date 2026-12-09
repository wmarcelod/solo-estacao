package org.soloestacao.app;

import org.junit.Test;
import static org.junit.Assert.*;
import static org.soloestacao.app.GoPro.Action.*;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.Properties;

public class GoProTest {
    final Properties vectors=new Properties();
    final Flight f=new Flight();
    final GoPro c=f.camera;
    public GoProTest()throws Exception{try(var in=getClass().getResourceAsStream("/wire.properties")){vectors.load(in);}}
    byte[] bytes(String k){return HexFormat.of().parseHex(vectors.getProperty(k));}
    void feed(String k,long t){byte[] b=bytes(k);Mav.read(b,b.length,x->f.accept(x,t));}
    void ready(){feed("v1.standby",0);feed("v1.camVideo",0);}
    void match(String fixture,long t){f.seq=0;assertArrayEquals(bytes(fixture),c.poll(f,t));}
    @Test public void photoChangesModeThenFiresOnce(){
        ready();assertFalse(f.enabled);assertTrue(c.request(PHOTO,10));match("toPhoto",11);
        feed("v1.camPhoto",12);assertNull(c.poll(f,13));feed("v1.camModeOK",14);
        match("shutter",15);assertNull(c.poll(f,16));assertFalse(c.request(PHOTO,17));
        feed("v2.camOK",18);assertEquals("Disparo aceito pela GoPro.",c.notice);
        assertFalse(c.can(PHOTO,20));assertTrue(c.can(PHOTO,720));
    }
    @Test public void waitsForModeBeforeVideoAndForRealRecordingFlag(){
        ready();feed("v1.camPhoto",1);assertTrue(c.request(START,10));match("toVideo",11);
        feed("v2.camModeOK",12);feed("v1.camPhoto",13);assertNull(c.poll(f,14));
        feed("v2.camVideo",15);match("shutter",16);feed("v1.camOK",17);
        assertFalse(c.recording);assertFalse(c.can(STOP,18));
        feed("v2.camRec",20);assertTrue(c.recording);assertFalse(c.can(START,21));assertFalse(c.can(PHOTO,21));
        assertTrue(c.request(STOP,22));match("stop",23);feed("v2.camOK",24);
        assertTrue(c.recording);feed("v1.camVideo",25);assertFalse(c.recording);assertTrue(c.can(START,26));
    }
    @Test public void failureTimeoutLossAndLateRepliesDoNotReplayShutter(){
        ready();assertTrue(c.request(START,10));match("shutter",11);feed("v1.camReject",12);
        assertTrue(c.notice.contains("recusou"));assertNull(c.poll(f,14));
        assertTrue(c.request(PHOTO,20));match("toPhoto",21);
        feed("v1.standby",2500);feed("v1.camVideo",2500);feed("v1.standby",5023);feed("v1.camPhoto",5024);
        feed("v1.camModeOK",5025);assertTrue(c.notice.contains("Sem confirmação"));assertNull(c.poll(f,5026));
        assertTrue(c.request(PHOTO,5027));feed("v1.camOff",5028);assertNull(c.poll(f,5029));assertFalse(c.available(5030));
        f.tick(8600);assertEquals(-1,c.seen);
    }
    @Test public void ignoresOtherSendersAndCorruptFrames(){
        feed("v1.camVideo",1);assertFalse(c.available(1));feed("v1.hb",2);
        byte[] b=bytes("v1.camVideo");Mav.read(b,b.length,x->{
            f.accept(new Mav.Frame(8,GoPro.GIMBAL,x.id(),x.data()),3);
            f.accept(new Mav.Frame(7,1,x.id(),x.data()),4);
        });assertFalse(c.available(4));
        b[b.length-1]^=1;Mav.read(b,b.length,x->f.accept(x,5));assertFalse(c.available(5));
        for(int n=0;n<b.length;n++)Mav.read(Arrays.copyOf(b,n),n,x->f.accept(x,6));
        assertFalse(c.can(PHOTO,6));
    }
    @Test public void missingCameraOrCompetingShutterDoesNotChangeARecording(){
        ready();feed("v1.camRec",1);assertFalse(c.request(PHOTO,2));assertFalse(c.request(START,2));
        assertTrue(c.request(STOP,3));feed("v1.camVideo",4);assertNull(c.poll(f,5));
        assertTrue(c.request(PHOTO,6));match("toPhoto",7);feed("v1.camRec",8);
        assertNull(c.poll(f,9));assertFalse(c.available(3600));assertFalse(c.request(STOP,3600));
    }
    @Test public void simulatorTakesOnePhotoAndPreservesFlightMode(){
        Demo d=new Demo(false);d.step(0);GoPro cam=d.flight.camera;
        assertTrue(cam.request(PHOTO,10));d.step(250);d.step(500);assertEquals(1,d.photos);
        assertTrue(cam.request(START,1250));d.step(1500);d.step(1750);assertTrue(d.filming);
        assertFalse(cam.request(PHOTO,1755));assertTrue(cam.request(STOP,1800));d.step(2000);assertFalse(d.filming);
        assertEquals(1,d.photos);assertFalse(d.flight.armed);assertFalse(d.flight.enabled);assertEquals(0,d.flight.mode);
    }
}
