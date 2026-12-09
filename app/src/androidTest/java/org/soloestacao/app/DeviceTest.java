package org.soloestacao.app;

import android.app.Instrumentation;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ImageFormat;
import android.media.ImageReader;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.io.*;
import java.net.*;
import java.util.Properties;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class DeviceTest {
    final Instrumentation inst=InstrumentationRegistry.getInstrumentation();
    static Button find(View v,String label){
        if(v instanceof Button && label.contentEquals(((Button)v).getText()))return (Button)v;
        if(v instanceof ViewGroup){var g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){Button b=find(g.getChildAt(i),label);if(b!=null)return b;}}
        return null;
    }
    // Only the instrumented test activity is presented over the lock screen on a bench phone.
    static void awaitBenchFocus(Instrumentation inst,MainActivity a)throws Exception{
        inst.runOnMainSync(()->showBench(a));
        long end=SystemClock.elapsedRealtime()+8000,since=0;
        while(SystemClock.elapsedRealtime()<end){
            var focused=new java.util.concurrent.atomic.AtomicBoolean();
            inst.runOnMainSync(()->focused.set(a.hasWindowFocus()));
            long t=SystemClock.elapsedRealtime();if(focused.get()){if(since==0)since=t;if(t-since>=400)return;}else since=0;
            Thread.sleep(40);
        }
        fail("O Android não apresentou a atividade de teste.");
    }
    static void showBench(MainActivity a){
        if(android.os.Build.VERSION.SDK_INT>=27){a.setShowWhenLocked(true);a.setTurnScreenOn(true);}
        a.getWindow().getDecorView().setKeepScreenOn(true);
        a.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED |
            android.view.WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON | android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }
    static void preview(MainActivity a,String name,int w,int h){
        // Render only the app view and omit the device's system bars and notifications.
        View v=a.root;

        {
            v.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));
            v.layout(0,0,w,h);
        }
        var bmp=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        v.draw(new Canvas(bmp));
        try(var out=new FileOutputStream(new File(a.getCacheDir(),name+".png"))){
            bmp.compress(Bitmap.CompressFormat.PNG,100,out);
        }catch(IOException e){throw new AssertionError(e);}finally{bmp.recycle();}
    }
    static void png(MainActivity a,Bitmap b,String name){
        try(var out=new FileOutputStream(new File(a.getCacheDir(),name+".png"))){b.compress(Bitmap.CompressFormat.PNG,100,out);}
        catch(IOException error){throw new AssertionError(error);}finally{b.recycle();}
    }
    static void identity(MainActivity a){
        Bitmap icon=Bitmap.createBitmap(512,512,Bitmap.Config.ARGB_8888);var c=new Canvas(icon);
        var drawable=a.getDrawable(R.drawable.ic_solo);drawable.setBounds(0,0,512,512);drawable.draw(c);png(a,icon,"icon-512");
        Bitmap banner=Bitmap.createBitmap(1024,500,Bitmap.Config.ARGB_8888);c=new Canvas(banner);c.drawColor(FlightDial.BLACK);
        var p=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);p.setColor(FlightDial.INK);p.setTextSize(66);
        p.setTypeface(android.graphics.Typeface.create("sans-serif-medium",android.graphics.Typeface.NORMAL));c.drawText("Solo Estação",54,241,p);
        p.setTextSize(29);p.setColor(FlightDial.SECOND);c.drawText("Controle de voo para o 3DR Solo",57,305,p);
        c.save();c.translate(752,245);c.scale(2.55f,2.55f);new FlightDial(a).aircraft(c);c.restore();png(a,banner,"feature-1024");
    }
    @Test public void demoAndCancelNeverConnect(){
        Intent intent=new Intent(inst.getTargetContext(),MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        MainActivity a=(MainActivity)inst.startActivitySync(intent);
        try{inst.runOnMainSync(()->{
            preview(a,"offline",1080,1920);identity(a);
            find(a.root,"Abrir simulador").performClick();
            a.dialog.getListView().performItemClick(null,1,1);
        });inst.waitForIdleSync();inst.runOnMainSync(()->{
            assertEquals("Simulador",a.badge.getText().toString());assertEquals("Loiter",a.hero.getText().toString());
        });inst.waitForIdleSync();inst.runOnMainSync(()->{
            preview(a,"demo-panel",1080,1920);
            assertEquals("22 m",a.values[3].getText().toString());
            find(a.root,"Mais dados").performClick();assertEquals(View.VISIBLE,a.extra.getVisibility());
            assertTrue(a.detail.getText().toString().contains("14 satélites"));
            assertTrue(a.detail.getText().toString().contains("Wi-Fi do rádio —"));
            preview(a,"telemetry",1080,1920);
            find(a.root,"Menos dados").performClick();
            find(a.root,"Comandos").performClick();find(a.root,"Habilitar comandos").performClick();
            preview(a,"commands",1080,1920);find(a.root,"Pousar aqui").performClick();assertTrue(a.dialog.isShowing());
            a.dialog.getButton(android.content.DialogInterface.BUTTON_NEGATIVE).performClick();
        });inst.waitForIdleSync();inst.runOnMainSync(()->{
            assertEquals(5,a.demo.flight.mode);
            find(a.root,"Pousar aqui").performClick();a.dialog.getButton(-1).performClick();
        });inst.waitForIdleSync();inst.runOnMainSync(()->{
            assertEquals(9,a.demo.flight.mode);assertNull(a.link);assertNull(a.wifi);
        });}finally{inst.runOnMainSync(a::finish);}
    }
    @Test public void captureWithoutFlightControls()throws Exception{
        MainActivity a=(MainActivity)inst.startActivitySync(new Intent(inst.getTargetContext(),MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        try{
            awaitBenchFocus(inst,a);
            inst.runOnMainSync(()->{a.startSim(false);find(a.root,"Ver câmera").performClick();find(a.root,"Tirar foto").performClick();});
            waitCamera(a,()->a.demo.photos==1 && a.demo.flight.camera.can(GoPro.Action.START,a.now()));
            inst.runOnMainSync(()->{assertFalse(a.demo.flight.enabled);assertFalse(a.demo.flight.armed);find(a.root,"Iniciar gravação").performClick();});
            waitCamera(a,()->a.demo.filming && "Parar gravação".contentEquals(a.record.getText()));
            inst.runOnMainSync(()->{
                assertEquals("Gravando",a.camState.getText().toString());assertFalse(a.shutter.isEnabled());
                preview(a,"gopro-recording",1080,1920);
                int[] rec=new int[2],nav=new int[2];a.record.getLocationInWindow(rec);a.nav.getLocationInWindow(nav);
                assertTrue("Gravação visível sem rolar",rec[1]+a.record.getHeight()<=nav[1]);find(a.root,"Ver posição").performClick();
                assertEquals("Gravando",a.camState.getText().toString());
                find(a.root,"Parar gravação").performClick();
            });
            waitCamera(a,()->!a.demo.filming && a.demo.flight.camera.notice.contains("encerrada"));
            inst.runOnMainSync(()->{assertEquals(1,a.demo.photos);assertNull(a.link);assertNull(a.video);});
        }finally{inst.runOnMainSync(a::finish);}
    }
    void waitCamera(MainActivity a,java.util.function.BooleanSupplier condition)throws Exception{
        long end=SystemClock.elapsedRealtime()+5000;
        while(SystemClock.elapsedRealtime()<end){
            var ok=new java.util.concurrent.atomic.AtomicBoolean();
            inst.runOnMainSync(()->{a.refresh();ok.set(condition.getAsBoolean());});
            if(ok.get())return;Thread.sleep(80);
        }
        inst.runOnMainSync(()->{var cam=a.demo.flight.camera;fail("Simulação: photos="+a.demo.photos+" mode="+cam.mode+" phase="+cam.phase+" notice="+cam.notice+" state="+cam.state(a.now()));});
    }
    @Test public void landscapeAndNightPanel(){
        var intent=new Intent(inst.getTargetContext(),MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        MainActivity a=(MainActivity)inst.startActivitySync(intent);
        try{inst.runOnMainSync(()->{
            var res=a.getResources();var saved=new android.content.res.Configuration(res.getConfiguration());
            var changed=new android.content.res.Configuration(saved);
            try{
                changed.screenWidthDp=820;changed.screenHeightDp=380;changed.orientation=android.content.res.Configuration.ORIENTATION_LANDSCAPE;
                changed.uiMode=(changed.uiMode & ~android.content.res.Configuration.UI_MODE_NIGHT_MASK)|android.content.res.Configuration.UI_MODE_NIGHT_YES;
                changed.fontScale=1.20f;res.updateConfiguration(changed,res.getDisplayMetrics());
                a.startSim(true);preview(a,"landscape-night",a.dp(820),a.dp(380));
                assertTrue(a.rail);assertTrue(a.dark);assertEquals("Loiter",a.hero.getText().toString());assertTrue(a.plot.getWidth()>0);
                assertTrue(find(a.root,"Comandos").getWidth()>=a.dp(48));assertTrue(find(a.root,"Conexão").getHeight()>=a.dp(48));
                changed.screenWidthDp=390;changed.screenHeightDp=700;changed.orientation=android.content.res.Configuration.ORIENTATION_PORTRAIT;
                changed.uiMode=(changed.uiMode & ~android.content.res.Configuration.UI_MODE_NIGHT_MASK)|android.content.res.Configuration.UI_MODE_NIGHT_NO;
                changed.fontScale=1;res.updateConfiguration(changed,res.getDisplayMetrics());a.screen();preview(a,"day-panel",1080,1920);
                assertFalse(a.dark);assertFalse(a.rail);
            }finally{res.updateConfiguration(saved,res.getDisplayMetrics());}
        });}finally{inst.runOnMainSync(a::finish);}
    }
    byte[] unpack(String hex){
        byte[] bytes=new byte[hex.length()/2];
        for(int i=0;i<bytes.length;i++)bytes[i]=(byte)Integer.parseInt(hex.substring(2*i,2*i+2),16);
        return bytes;
    }
    @Test public void radioUdpRoundTrip() throws Exception {
        var v=new Properties();try(var in=inst.getContext().getAssets().open("wire.properties")){v.load(in);}
        var ip=InetAddress.getByName("127.0.0.1");var f=new Flight();
        try(var station=new DatagramSocket(0,ip);var radio=new DatagramSocket(0,ip);
            var l=new SoloLink(f,station,ip,SystemClock::elapsedRealtime)){
            var worker=new Thread(l);worker.start();
            try{
                radio.setSoTimeout(2500);
                for(String k:new String[]{"v1.hb","v1.gps"}){
                    byte[] a=unpack(v.getProperty(k));radio.send(new DatagramPacket(a,a.length,ip,station.getLocalPort()));
                }
                for(int i=0;i<100;i++){synchronized(l){if(f.fix==3)break;}SystemClock.sleep(10);}
                synchronized(l){assertEquals(3,f.fix);l.controls(true);assertTrue(l.enqueue(Flight.Action.RTL,l.epoch));}
                var d=new DatagramPacket(new byte[256],256);radio.receive(d);assertArrayEquals(unpack(v.getProperty("RTL")),Arrays.copyOf(d.getData(),d.getLength()));
                byte[] a=unpack(v.getProperty("v1.rtl"));radio.send(new DatagramPacket(a,a.length,ip,station.getLocalPort()));
                for(int i=0;i<100;i++){synchronized(l){if(f.pending==null)break;}SystemClock.sleep(10);}
                synchronized(l){assertEquals(6,f.mode);assertNull(f.pending);}
            }finally{l.close();worker.join(2000);}
        }
    }
    @Test public void hardwareDecoderRendersRtpClip() throws Exception{
        var rendered=new AtomicInteger();
        try(var imgs=ImageReader.newInstance(1280,720,ImageFormat.PRIVATE,4);
            var decoder=new VideoFeed.Decoder(imgs.getSurface());
            var raw=inst.getContext().getAssets().open("test-pattern.rtp");var in=new DataInputStream(raw)){
            imgs.setOnImageAvailableListener(r->{try(var im=r.acquireLatestImage()){if(im!=null)rendered.incrementAndGet();}},
                new android.os.Handler(android.os.Looper.getMainLooper()));
            var parser=new RtpAvc(decoder::frame);
            while(true){
                int len;try{len=in.readUnsignedShort();}catch(EOFException done){break;}
                byte[] p=new byte[len];in.readFully(p);parser.packet(p,len);decoder.drain();SystemClock.sleep(2);
            }
            for(int i=0;i<100 && rendered.get()<2;i++){decoder.drain();SystemClock.sleep(12);}
            assertTrue("Rendered frames="+rendered.get(),rendered.get()>=2);
        }
    }
}
