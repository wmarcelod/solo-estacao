package org.soloestacao.app;

import android.media.*;
import android.net.Network;
import android.os.SystemClock;
import android.view.Surface;
import java.net.*;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.function.Consumer;

/** Stock Solo video: the TCP connection announces the app, then UDP carries RTP/H.264. */
final class VideoFeed implements Runnable, AutoCloseable {
    final Network network; final InetAddress local,radio; final Surface surface; final Consumer<String> status;
    private volatile boolean closed;
    private DatagramSocket udp; private Socket control;
    private long lastRender;
    VideoFeed(Network network,InetAddress local,InetAddress radio,Surface surface,Consumer<String> status){
        this.network=network;this.local=local;this.radio=radio;this.surface=surface;this.status=status;
    }
    public void run(){
        try(Decoder decode=new Decoder(surface)){
            DatagramSocket receive;Socket announce;
            synchronized(this){
                if(closed)return;
                udp=new DatagramSocket(null);control=new Socket();receive=udp;announce=control;
                if(network!=null){network.bindSocket(receive);network.bindSocket(announce);}
                else if(!local.isLoopbackAddress() || !radio.isLoopbackAddress())throw new SocketException("Wi-Fi binding required");
                receive.setReceiveBufferSize(1024*1024);
                receive.bind(new InetSocketAddress(local,5600));receive.setSoTimeout(150);
            }
            announce.connect(new InetSocketAddress(radio,5502),2200);
            status.accept("Aguardando imagem da câmera…");
            RtpAvc parser=new RtpAvc(decode::frame);
            byte[] a=new byte[65507];DatagramPacket packet=new DatagramPacket(a,a.length);
            long start=SystemClock.elapsedRealtime();String previous="";
            while(!closed){
                try{
                    packet.setLength(a.length);receive.receive(packet);
                    if(radio.equals(packet.getAddress()))parser.packet(a,packet.getLength());
                }catch(SocketTimeoutException timeout){ /* also drain the codec while idle */ }
                long t=SystemClock.elapsedRealtime();
                if(decode.drain())lastRender=t;
                String next=lastRender==0?(t-start>4500?"Sem vídeo. Confira a GoPro, o cabo HDMI e outros apps.":"Aguardando imagem da câmera…"):
                    t-lastRender>2000?"Imagem interrompida":"Vídeo ao vivo";
                if(!next.equals(previous)){status.accept(next);previous=next;}
            }
        }catch(Exception e){if(!closed)status.accept("Vídeo indisponível. Confira a câmera e se outro app está usando o rádio.");}
        finally{close();}
    }
    public synchronized void close(){
        closed=true;if(udp!=null)udp.close();
        try{if(control!=null)control.close();}catch(java.io.IOException ignored){}
    }
    static final class Decoder implements AutoCloseable {
        private final Surface target;private MediaCodec codec;private final MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();
        private byte[] sps,pps;private boolean waitKey=true;
        Decoder(Surface surface){target=surface;}
        void frame(byte[] au,byte[] s,byte[] p,boolean key,long pts){
            if(codec==null || !Arrays.equals(s,sps) || !Arrays.equals(p,pps)){
                if(!key)return;close();
                try {
                    MediaFormat fmt=MediaFormat.createVideoFormat("video/avc",1280,720);
                    fmt.setByteBuffer("csd-0",ByteBuffer.wrap(s));fmt.setByteBuffer("csd-1",ByteBuffer.wrap(p));
                    fmt.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE,2*1024*1024);
                    codec=MediaCodec.createDecoderByType("video/avc");codec.configure(fmt,target,null,0);codec.start();
                    sps=s;pps=p;
                }catch(java.io.IOException e){throw new IllegalStateException(e);}
            }
            if(waitKey && !key)return;
            int n=codec.dequeueInputBuffer(5000);
            if(n<0){waitKey=true;return;}
            ByteBuffer b=codec.getInputBuffer(n);b.clear();
            if(b.remaining()<au.length){codec.queueInputBuffer(n,0,0,pts,0);waitKey=true;return;}
            b.put(au);codec.queueInputBuffer(n,0,au.length,pts,0);waitKey=false;
        }
        boolean drain(){
            boolean rendered=false;if(codec==null)return false;
            while(true){int n=codec.dequeueOutputBuffer(info,0);
                if(n==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED || n==MediaCodec.INFO_OUTPUT_BUFFERS_CHANGED)continue;
                if(n<0)return rendered;boolean show=info.size>0;codec.releaseOutputBuffer(n,show);rendered|=show;
            }
        }
        public void close(){if(codec!=null){try{codec.release();}finally{codec=null;waitKey=true;}}}
    }
}
