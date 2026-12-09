package org.soloestacao.app;

import android.app.Instrumentation;
import android.content.Intent;
import android.os.SystemClock;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.*;
import java.net.*;
import java.util.function.BooleanSupplier;
import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;

/** Explicit opt-in. The external simulator is reachable only over the ADB loopback tunnel. */
@RunWith(AndroidJUnit4.class)
public class PhoneSitlTest {
    final Instrumentation inst=InstrumentationRegistry.getInstrumentation();
    MainActivity activity; SoloLink link;
    void until(String title,int seconds,BooleanSupplier done) throws Exception {
        long end=SystemClock.elapsedRealtime()+seconds*1000L;
        while(SystemClock.elapsedRealtime()<end){
            synchronized(link){if(done.getAsBoolean()){android.util.Log.i("SoloBench",title+" | "+Flight.modeName(link.flight.mode)+" | "+link.flight.alt+" m");return;}}
            Thread.sleep(100);
        }
        synchronized(link){fail(title+" / "+link.flight.notice+" / "+link.flight.status);}
    }
    void tap(Flight.Action a)throws Exception{
        until(a.label+" disponível",25,()->link.flight.blocked(a,SystemClock.elapsedRealtime())==null);
        inst.runOnMainSync(()->{
            DeviceTest.find(activity.root,a.label).performClick();
            assertTrue("Confirmação de "+a.label,activity.dialog.isShowing());
            activity.dialog.getButton(-1).performClick();
        });
        until(a.label+" confirmado",30,()->link.flight.notice.equals(a.confirmation()));
    }
    void cameraTap(String label){
        inst.runOnMainSync(()->{
            activity.refresh();
            var b=DeviceTest.find(activity.root,label);assertNotNull(label,b);assertTrue(label,b.isEnabled());b.performClick();
        });
    }
    void testCamera()throws Exception{
        var cam=link.flight.camera;
        inst.runOnMainSync(()->activity.page(0));
        until("GoPro conectada",10,()->cam.available(SystemClock.elapsedRealtime()));
        cameraTap("Tirar foto");
        until("Disparo aceito",8,()->cam.lastPhoto>=0);
        until("Vídeo disponível",4,()->cam.can(GoPro.Action.START,SystemClock.elapsedRealtime()));
        cameraTap("Iniciar gravação");
        until("GoPro gravando",8,()->cam.recording && cam.phase==GoPro.Phase.IDLE);
        inst.runOnMainSync(()->{activity.refresh();assertFalse(activity.shutter.isEnabled());});
        cameraTap("Parar gravação");
        until("GoPro parou",8,()->!cam.recording && cam.notice.contains("encerrada"));
        inst.runOnMainSync(()->activity.page(1));
    }
    @Test public void flightUsingPhoneControls()throws Exception{
        assumeTrue("Execute com -e sitl true e o simulador no PC","true".equals(InstrumentationRegistry.getArguments().getString("sitl")));
        InetAddress loop=InetAddress.getByName("127.0.0.1");
        try(Socket usb=new Socket();DatagramSocket phone=new DatagramSocket(0,loop);DatagramSocket virtualRadio=new DatagramSocket(0,loop)){
            usb.connect(new InetSocketAddress(loop,39861),5000);usb.setTcpNoDelay(true);
            usb.setSoTimeout(90000);DataInputStream rx=new DataInputStream(usb.getInputStream());DataOutputStream tx=new DataOutputStream(usb.getOutputStream());
            link=new SoloLink(new Flight(),phone,loop,SystemClock::elapsedRealtime);Thread worker=new Thread(link);
            Thread down=new Thread(()->{try{while(!usb.isClosed()){int n=rx.readUnsignedShort();byte[] p=new byte[n];rx.readFully(p);
                virtualRadio.send(new DatagramPacket(p,p.length,loop,phone.getLocalPort()));}}catch(IOException end){}});
            Thread up=new Thread(()->{try{byte[] p=new byte[65507];while(!usb.isClosed()){DatagramPacket d=new DatagramPacket(p,p.length);
                virtualRadio.receive(d);tx.writeShort(d.getLength());tx.write(p,0,d.getLength());tx.flush();}}catch(IOException end){}});
            activity=(MainActivity)inst.startActivitySync(new Intent(inst.getTargetContext(),MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            try{
                DeviceTest.awaitBenchFocus(inst,activity);
                inst.runOnMainSync(()->{activity.link=link;activity.page(1);});
                worker.start();down.start();up.start();
                until("GPS 3D e bateria",90,()->link.flight.linked(SystemClock.elapsedRealtime()) && link.flight.fix>=3 && link.flight.battery>25);
                Thread.sleep(50000); // SITL estimator obtains its origin with the firmware's arming checks intact.
                inst.runOnMainSync(()->{activity.refresh();DeviceTest.find(activity.root,"Habilitar comandos").performClick();});
                tap(Flight.Action.GUIDED);tap(Flight.Action.ARM);tap(Flight.Action.TAKEOFF);
                until("Altitude próxima de 3 m",20,()->link.flight.alt>=2.9 && link.flight.alt<3.4);
                if("true".equals(InstrumentationRegistry.getArguments().getString("gopro")))testCamera();
                tap(Flight.Action.HOLD);tap(Flight.Action.RTL);tap(Flight.Action.LAND);
                until("Pouso e desarme",70,()->!link.flight.armed && Math.abs(link.flight.alt)<.5);
                // Drop telemetry at the relay and verify the same Android transport revokes control.
                usb.close();virtualRadio.close();
                until("Perda de sinal bloqueia os comandos",8,()->!link.flight.enabled && !link.flight.linked(SystemClock.elapsedRealtime()));
            }finally{
                link.close();usb.close();virtualRadio.close();down.join(2000);up.join(2000);worker.join(2000);
                inst.runOnMainSync(()->{activity.link=null;activity.finish();});
            }
        }
    }
}