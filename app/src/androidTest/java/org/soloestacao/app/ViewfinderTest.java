package org.soloestacao.app;

import android.app.Instrumentation;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.graphics.Bitmap;
import android.os.*;
import android.view.*;
import android.widget.*;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class ViewfinderTest {
    final Instrumentation inst=InstrumentationRegistry.getInstrumentation();
    MainActivity a;
    void start()throws Exception{
        a=(MainActivity)inst.startActivitySync(new Intent(inst.getTargetContext(),MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        DeviceTest.awaitBenchFocus(inst,a);
    }
    void until(String name,BooleanSupplier predicate)throws Exception{
        long end=SystemClock.elapsedRealtime()+10000;
        while(SystemClock.elapsedRealtime()<end){
            AtomicBoolean ok=new AtomicBoolean();inst.runOnMainSync(()->ok.set(predicate.getAsBoolean()));
            if(ok.get())return;Thread.sleep(65);
        }
        fail(name);
    }
    Bitmap pixels() throws Exception{
        Bitmap b=Bitmap.createBitmap(120,68,Bitmap.Config.ARGB_8888);
        CountDownLatch done=new CountDownLatch(1);int[] rc={-1};
        inst.runOnMainSync(()->PixelCopy.request(a.viewer.media,b,r->{rc[0]=r;done.countDown();},new Handler(Looper.getMainLooper())));
        assertTrue(done.await(4,TimeUnit.SECONDS));assertEquals(PixelCopy.SUCCESS,rc[0]);return b;
    }
    void image(String name)throws Exception{
        // Only store the app region. Called in the immersive viewer with synthetic inputs.
        int[] xy=new int[2],sz=new int[2];
        inst.runOnMainSync(()->{a.viewer.getLocationOnScreen(xy);sz[0]=a.viewer.getWidth();sz[1]=a.viewer.getHeight();});
        // Wait for WindowManager's rotation animation and the old orientation snapshot to disappear.
        Thread.sleep(900);
        Bitmap screen=inst.getUiAutomation().takeScreenshot();assertNotNull(screen);
        Bitmap crop=Bitmap.createBitmap(screen,xy[0],xy[1],sz[0],sz[1]);
        try(var out=new FileOutputStream(new File(a.getCacheDir(),name+".png"))){assertTrue(crop.compress(Bitmap.CompressFormat.PNG,100,out));}
        if(crop!=screen)crop.recycle();screen.recycle();
    }
    @Test public void simulatorShowsMovingFramesAndRotatesWithoutLosingCapture()throws Exception{
        start();
        try{
            inst.runOnMainSync(()->{a.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);a.startSim(true);a.enterViewer();});
            until("phone opens landscape",()->a.viewer!=null && a.viewer.getWidth()>a.viewer.getHeight() && a.viewer.firstFrame);
            inst.runOnMainSync(()->a.viewer.rotate.performClick());
            until("portrait and playback",()->a.viewer!=null && a.viewer.firstFrame && a.viewer.getHeight()>a.viewer.getWidth());
            final Viewfinder original=a.viewer;Bitmap b1=pixels();Thread.sleep(850);Bitmap b2=pixels();
            assertFalse("moving camera feed",b1.sameAs(b2));b1.recycle();b2.recycle();
            inst.runOnMainSync(()->a.viewer.fit.performClick());
            until("portrait crop fills frame",()->a.viewer.media.getHeight()>=a.viewer.getHeight() && a.viewer.hint.getText().toString().contains("Com corte"));
            image("viewfinder-portrait");
            inst.runOnMainSync(()->a.viewer.fit.performClick());
            inst.runOnMainSync(()->{assertFalse(a.demo.flight.enabled);a.viewer.gridButton.performClick();assertEquals(View.VISIBLE,a.viewer.grid.getVisibility());
                a.viewer.record.performClick();});
            until("record confirmed",()->a.viewer.recording);
            inst.runOnMainSync(()->{a.viewer.gridButton.performClick();a.viewer.rotate.performClick();});
            until("landscape and camera",()->a.viewer==original && a.viewer.getWidth()>a.viewer.getHeight() && a.viewer.firstFrame && a.viewer.recording);
            assertTrue(Math.abs(a.viewer.media.getWidth()*9-a.viewer.media.getHeight()*16)<18);
            assertTrue(a.viewer.media.getWidth()>.68*a.viewer.getWidth());
            image("viewfinder-landscape");
            inst.runOnMainSync(()->{assertFalse(a.viewer.photo.isEnabled());a.viewer.record.performClick();});
            until("stop confirmed",()->!a.viewer.recording && a.demo.flight.camera.notice.contains("encerrada"));
            inst.runOnMainSync(()->a.viewer.position.performClick());
            until("returned to panel",()->a.viewer==null && a.plot!=null);
        }finally{inst.runOnMainSync(a::finish);}
    }
    static List<byte[]> frames(InputStream file)throws IOException{
        List<byte[]> packets=new ArrayList<>();try(DataInputStream data=new DataInputStream(file)){
            while(data.available()>0){byte[] p=new byte[data.readUnsignedShort()];data.readFully(p);packets.add(p);}
        }return packets;
    }
    @Test public void liveUdpShowsFramesLossAndRecoveryInSameView()throws Exception{
        start();InetAddress loop=InetAddress.getByName("127.0.0.1");var packets=frames(inst.getContext().getAssets().open("test-pattern.rtp"));
        try(ServerSocket server=new ServerSocket(5502,1,loop);DatagramSocket udp=new DatagramSocket(0,loop)){
            server.setSoTimeout(5000);
            inst.runOnMainSync(()->{
                a.showCamera=true;a.previousRotation=a.getRequestedOrientation();a.viewerBars();a.root.removeAllViews();
                a.viewer=new Viewfinder(a,(s,cb)->new VideoFeed(null,loop,loop,s,cb));a.root.addView(a.viewer,-1,-1);
            });
            final Viewfinder original=a.viewer;
            try(Socket control=server.accept()){
                for(byte[] p:packets){udp.send(new DatagramPacket(p,p.length,loop,5600));Thread.sleep(3);}
                until("synthetic RTP decoded",()->original.firstFrame && "Vídeo ao vivo".equals(original.signal));
                Bitmap frame=pixels();assertNotEquals(frame.getPixel(15,10),frame.getPixel(100,10));frame.recycle();
                until("frozen frame masked",()->original==a.viewer && original.problem.getVisibility()==View.VISIBLE && original.veil.getVisibility()==View.VISIBLE && !original.firstFrame);
                for(byte[] p:packets){udp.send(new DatagramPacket(p,p.length,loop,5600));Thread.sleep(3);}
                until("live image recovered",()->a.viewer==original && original.firstFrame && original.veil.getVisibility()==View.GONE);
            }
        }finally{inst.runOnMainSync(a::finish);}
    }
}
