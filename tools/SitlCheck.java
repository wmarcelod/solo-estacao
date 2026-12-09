package org.soloestacao.app;

import java.net.*;
import java.nio.file.*;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

/** Launches a separate local SITL process. Both ends of the test link are bound to loopback. */
public class SitlCheck {
    static long time(){return System.nanoTime()/1000000;}
    static SoloLink link;
    static Flight f;
    static void until(String name,int seconds,BooleanSupplier pred) throws Exception {
        long end=time()+seconds*1000L, next=0;
        while(time()<end){
            synchronized(link){
                if(pred.getAsBoolean()){System.out.println("OK  "+name+"   mode="+Flight.modeName(f.mode)+" alt="+f.alt);return;}
                if(time()>next){
                    System.out.println("... "+name+"  "+Flight.modeName(f.mode)+" armed="+f.armed+" GPS="+f.fix+
                        " batt="+f.battery+" alt="+f.alt+" state="+f.state+" "+f.notice+" / "+f.status);
                    next=time()+5000;
                }
            }
            Thread.sleep(80);
        }
        throw new AssertionError(name);
    }
    static void send(Flight.Action a)throws Exception{
        until(a.label+" disponível",60,()->f.blocked(a,time())==null);
        synchronized(link){if(!link.enqueue(a,link.epoch))throw new AssertionError(a);}
        until(a.label+" confirmado",30,()->f.notice.equals(a.confirmation()));
    }
    public static void main(String[] args)throws Exception {
        if(args.length!=2)throw new IllegalArgumentException("SITL executable, copter.parm");
        Path bin=Path.of(args[0]).toRealPath(), params=Path.of(args[1]).toRealPath();
        Path dir=Files.createTempDirectory("solo-sitl-");
        Path defaults=dir.resolve("test.parm");
        Files.writeString(defaults,Files.readString(params)+"\nMAV1_EXT_STAT 4\nMAV1_POSITION 5\nSR0_EXT_STAT 4\nSR0_POSITION 5\nSERIAL0_PROTOCOL 1\n");
        InetAddress loop=InetAddress.getByName("127.0.0.1");
        try(DatagramSocket socket=new DatagramSocket(new InetSocketAddress(loop,0))){
            link=new SoloLink(new Flight(),socket,loop,SitlCheck::time);f=link.flight;
            Thread worker=new Thread(link);worker.start();
            var proc=new ProcessBuilder(bin.toString(),"-M","quad","--defaults",defaults.toString(),
                "--sim-address","127.0.0.1","--base-port","35760","--serial0","udpclient:127.0.0.1:"+socket.getLocalPort(),
                "--serial1","none","--serial2","none").directory(dir.toFile()).redirectErrorStream(true)
                .redirectOutput(dir.resolve("sitl.log").toFile()).start();
            System.out.println("SITL logs: "+dir);
            try {
                until("GPS e telemetria",90,()->f.linked(time()) && f.fix>=3 && f.battery>25 && f.position>=0);
                synchronized(link){link.controls(true);}
                // Give the simulated estimator time to establish its origin before requesting Guided.
                Thread.sleep(50000);
                send(Flight.Action.GUIDED);send(Flight.Action.ARM);send(Flight.Action.TAKEOFF);
                until("altitude de aproximadamente 3 m",15,()->f.alt>=2.9 && f.alt<3.4);
                send(Flight.Action.HOLD);send(Flight.Action.RTL);send(Flight.Action.LAND);
                until("pouso e desarme",70,()->!f.armed && Math.abs(f.alt)<0.5);
            } finally {link.close();worker.join(2000);proc.destroy();if(!proc.waitFor(3,TimeUnit.SECONDS))proc.destroyForcibly();}
        }
    }
}
