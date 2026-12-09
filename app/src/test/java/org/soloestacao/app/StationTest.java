package org.soloestacao.app;

import org.junit.Test;
import static org.junit.Assert.*;
import static org.soloestacao.app.Flight.Action.*;
import java.util.*;
import java.net.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

public class StationTest {
    static final Properties vectors=new Properties();
    static { try(var in=StationTest.class.getResourceAsStream("/wire.properties")){vectors.load(in);}catch(Exception e){throw new AssertionError(e);} }
    byte[] b(String name){return HexFormat.of().parseHex(vectors.getProperty(name));}
    void feed(Flight f,long t,String... names){for(String name:names){byte[] a=b(name);Mav.read(a,a.length,x->f.accept(x,t));}}
    Flight ready(long t){Flight f=new Flight();feed(f,t,"v1.standby","v1.gps","v1.power","v1.ground");f.enabled=true;return f;}
    @Test public void allCommandsMatchIndependentEncoder(){for(var a:Flight.Action.values())assertArrayEquals(b(a.name()),Mav.action(0,7,a));}
    @Test public void authoritativeHomeOnlyAndLossClearsTrack(){for(String v:List.of("v1.","v2.")){
        Flight f=new Flight();feed(f,0,v+"hb",v+"gps",v+"pos");assertFalse(f.track.home);assertEquals(1,f.track.used);
        feed(f,1,v+"home");assertTrue(f.track.home);assertEquals(-22.0001,f.track.homeLat,.000001);
        assertEquals(15.2,Track.distance(f.lat,f.lon,f.track.homeLat,f.track.homeLon),.3);
        f.tick(3500);assertFalse(f.track.home);assertEquals(0,f.track.used);}}
    @Test public void noFalseFlightTimerForMidairReconnect(){Flight f=new Flight();feed(f,0,"v1.hb");assertEquals(-1,f.armTime);
        feed(f,1,"v1.standby");feed(f,1001,"v1.armed");assertEquals(1001,f.armTime);feed(f,2000,"v1.standby");assertEquals(-1,f.armTime);}
    @Test public void trackUsesShortDistanceAcrossDateline(){assertEquals(222.4,Track.distance(0,179.999,0,-179.999),.5);
        assertEquals(222.4,Track.east(0,-179.999,0,179.999),.5);}
    @Test public void parsesBothDialectsAndUnits(){
        for(String v:List.of("v1.","v2.")){Flight f=new Flight();feed(f,5,v+"hb",v+"gps",v+"power",v+"pos");
            assertEquals(7,f.system);assertEquals(5,f.mode);assertTrue(f.armed);assertEquals(3,f.fix);assertEquals(15,f.sats);
            assertEquals(12.34,f.alt,.00001);assertEquals(5,f.speed,.00001);assertEquals(42,f.heading);
            assertEquals(-22,f.lat,0);assertEquals(-48,f.lon,0);assertEquals(15.7,f.voltage,.001);assertEquals(87,f.battery);
        }
    }
    @Test public void partialCorruptSignedAndGcsCannotLock(){Flight f=new Flight();byte[] a=b("v1.hb");a[12]^=1;
        Mav.read(a,a.length,x->f.accept(x,0));for(int i=0;i<a.length;i++)Mav.read(b("v1.hb"),i,x->f.accept(x,0));
        feed(f,0,"v1.gcs","v2.signed");assertEquals(-1,f.system);}
    @Test public void bundledFrames(){byte[] a=b("v1.hb"),s=b("v1.power"),both=Arrays.copyOf(a,a.length+s.length);
        System.arraycopy(s,0,both,a.length,s.length);Flight f=new Flight();Mav.read(both,both.length,x->f.accept(x,1));assertEquals(87,f.battery);}
    @Test public void ignoresOtherSystemsAndComponents(){Flight f=new Flight();feed(f,0,"v1.hb");byte[] a=b("v1.rtl");
        Mav.read(a,a.length,x->{f.accept(new Mav.Frame(8,1,0,x.data()),10);f.accept(new Mav.Frame(7,2,0,x.data()),11);});assertEquals(5,f.mode);assertEquals(0,f.beat);}
    @Test public void staleHeartbeatRevokesControl(){Flight f=ready(0);f.tick(3500);assertFalse(f.enabled);assertEquals(-1,f.system);feed(f,3600,"v1.standby");assertNull(f.request(ARM,3600));}
    @Test public void unknownBatteryBlocksArming(){Flight f=ready(0);feed(f,0,"v2.unknownPower");assertNull(f.request(ARM,1));assertTrue(Double.isNaN(f.voltage));}
    @Test public void staleGpsBlocksReturnButAllowsLand(){Flight f=ready(0);feed(f,2000,"v1.hb");feed(f,4000,"v1.hb");feed(f,6000,"v1.hb");
        assertNull(f.request(RTL,6000));assertNotNull(f.request(LAND,6000));}
    @Test public void rejectedArmDoesNotUnlockTakeoff(){Flight f=ready(0);assertNotNull(f.request(ARM,1));feed(f,2,"v1.refused","v1.armed");
        assertNull(f.pending);assertNull(f.request(TAKEOFF,3));}
    @Test public void legacySetModeRejection(){Flight f=ready(0);feed(f,0,"v1.hb");assertNotNull(f.request(RTL,1));
        f.accept(new Mav.Frame(7,1,77,Mav.le(new byte[]{11,0,4})),2);assertNull(f.pending);assertEquals(5,f.mode);assertTrue(f.notice.contains("recusou"));}
    @Test public void criticalStateBlocksLaunchButNotLanding(){Flight f=ready(0);f.request(ARM,1);feed(f,2,"v1.armed");
        f.state=5;assertNull(f.request(TAKEOFF,3));assertNotNull(f.request(LAND,4));}
    @Test public void ackAloneDoesNotProveActuation(){Flight f=ready(0);f.request(ARM,1);feed(f,2,"v2.otherAck","v2.ok");
        assertEquals(ARM,f.pending);assertFalse(f.armed);feed(f,3,"v1.armed");assertNull(f.pending);assertEquals(3,f.armedHere);}
    @Test public void takeoffNeedsFreshArmingAndAltitude(){Flight f=ready(0);f.request(ARM,1);feed(f,2,"v1.armed");
        assertNotNull(f.request(TAKEOFF,3));assertEquals(TAKEOFF,f.pending);feed(f,4,"v1.pos");assertNull(f.pending);assertEquals(-1,f.armedHere);}
    @Test public void modeChangeWaitsForHeartbeat(){Flight f=ready(0);feed(f,1,"v1.hb");assertNotNull(f.request(RTL,1));assertEquals(5,f.mode);
        feed(f,2,"v1.rtl");assertNull(f.pending);assertEquals(6,f.mode);}
    @Test public void pendingActionExpiresWithoutRetry(){Flight f=ready(0);f.request(ARM,1);feed(f,3000,"v1.standby");feed(f,6000,"v1.standby");f.tick(6002);assertNull(f.pending);assertEquals(1,f.seq);}
    @Test public void landingInterruptsPendingClimb(){Flight f=ready(0);f.request(ARM,1);feed(f,2,"v1.armed");f.request(TAKEOFF,3);assertNotNull(f.request(LAND,4));}
    @Test public void demoRunsOffline(){Demo d=new Demo();d.step(0);d.flight.enabled=true;d.apply(LAND,1);for(int i=1;i<10;i++)d.step(1000*i);
        assertFalse(d.flight.armed);assertEquals(0,d.flight.alt,0);}
    @Test public void groundedSimulatorCanLaunchAndLand(){Demo d=new Demo(false);d.step(0);d.flight.enabled=true;
        d.apply(GUIDED,1);d.apply(ARM,2);d.apply(TAKEOFF,3);for(int i=1;i<=4;i++)d.step(i*1000);
        assertTrue(d.flight.armed);assertEquals(3,d.flight.alt,.01);d.apply(LAND,4100);d.step(5100);d.step(6100);
        assertFalse(d.flight.armed);}
    @Test public void demoReturnTravelsBeforeDescending(){Demo d=new Demo(true);d.step(0);d.flight.enabled=true;
        d.apply(RTL,1);d.step(1001);assertEquals(12.4,d.flight.alt,.01);assertTrue(d.flight.speed>3.9);
        for(int i=2;i<20;i++)d.step(i*1000L+1);assertEquals(0,d.east,.06);assertEquals(0,d.north,.06);assertFalse(d.flight.armed);}
    @Test public void udpRepliesToLearnedSourceAndRelocks()throws Exception{
        InetAddress ip=InetAddress.getByName("127.0.0.1");AtomicLong t=new AtomicLong(1);
        try(var station=new DatagramSocket(0,ip);var radio=new DatagramSocket(0,ip);var other=new DatagramSocket(0,ip)){
            Flight f=new Flight();SoloLink l=new SoloLink(f,station,ip,t::get);Thread worker=new Thread(l);worker.start();
            try {
                radio.setSoTimeout(2000);int port=station.getLocalPort();
                for(String id:List.of("v1.hb","v1.gps")){byte[] a=b(id);radio.send(new DatagramPacket(a,a.length,ip,port));}
                for(int i=0;i<100;i++){synchronized(l){if(f.fix==3)break;}Thread.sleep(10);}
                synchronized(l){assertEquals(3,f.fix);assertFalse(l.enqueue(RTL,l.epoch));l.controls(true);assertTrue(l.enqueue(RTL,l.epoch));}
                byte[] rx=new byte[128];var d=new DatagramPacket(rx,rx.length);radio.receive(d);assertArrayEquals(b("RTL"),Arrays.copyOf(rx,d.getLength()));
                byte[] a=b("v1.rtl");other.send(new DatagramPacket(a,a.length,ip,port));Thread.sleep(160);
                synchronized(l){assertEquals(RTL,f.pending);}
                radio.send(new DatagramPacket(a,a.length,ip,port));Thread.sleep(160);
                synchronized(l){assertNull(f.pending);assertEquals(6,f.mode);}
                t.set(4000);Thread.sleep(250);synchronized(l){assertFalse(f.enabled);assertFalse(l.enqueue(LAND,l.epoch));}
            }finally{l.close();worker.join(2000);}
        }
    }
}
