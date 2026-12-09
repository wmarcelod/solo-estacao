package org.soloestacao.app;

import java.io.IOException;
import java.net.*;
import java.util.function.LongSupplier;

/** One socket, one controller and one identified autopilot per session. */
final class SoloLink implements Runnable, AutoCloseable {
    final Flight flight;
    private final DatagramSocket socket;
    private final InetAddress controller;
    private final LongSupplier clock;
    private InetSocketAddress peer;
    private volatile boolean closed;
    private Flight.Action queued;
    private long queuedAt;
    long epoch;

    SoloLink(Flight flight, DatagramSocket socket, InetAddress controller, LongSupplier clock) {
        this.flight=flight; this.socket=socket; this.controller=controller; this.clock=clock;
    }
    synchronized boolean enqueue(Flight.Action a,long token) {
        long now=clock.getAsLong();
        expire(now);
        if(closed || peer==null || queued!=null || token!=epoch || flight.blocked(a,now)!=null)return false;
        queued=a;queuedAt=now;return true;
    }
    synchronized boolean capture(GoPro.Action action){
        long t=clock.getAsLong();expire(t);
        return !closed && peer!=null && flight.linked(t) && flight.camera.request(action,t);
    }
    synchronized void controls(boolean on) {
        expire(clock.getAsLong()); epoch++; queued=null;
        if(on && !closed && peer!=null)flight.enabled=true;
        else flight.lock();
    }
    private void expire(long t) {
        flight.tick(t);
        if(peer!=null && !flight.linked(t)) {peer=null;epoch++;queued=null;}
    }
    public void run() {
        byte[] b=new byte[65507];
        DatagramPacket p=new DatagramPacket(b,b.length);
        try {
            socket.setSoTimeout(125);
            while(!closed) {
                boolean got=false;
                try {p.setLength(b.length);socket.receive(p);got=true;}
                catch(SocketTimeoutException timeout){ /* service clock and user request */ }
                synchronized(this) {
                    if(closed)break;
                    long t=clock.getAsLong();expire(t);
                    if(got && controller.equals(p.getAddress())) {
                        InetSocketAddress origin=(InetSocketAddress)p.getSocketAddress();
                        if(peer==null || peer.equals(origin)) Mav.read(b,p.getLength(),f->{
                            if(peer==null && Flight.aircraft(f))peer=origin;
                            if(peer!=null)flight.accept(f,t);
                        });
                    }
                    if(peer!=null){
                        byte[] capture=flight.camera.poll(flight,t);
                        if(capture!=null)socket.send(new DatagramPacket(capture,capture.length,peer));
                    }
                    if(queued!=null) {
                        Flight.Action a=queued;queued=null;
                        if(peer!=null && Flight.fresh(queuedAt,t,1200)) {
                            byte[] out=flight.request(a,t);
                            if(out!=null)socket.send(new DatagramPacket(out,out.length,peer));
                        }
                    }
                }
            }
        } catch(IOException|SecurityException e) {
            synchronized(this) {if(!closed)flight.notice="Conexão interrompida. Confira o Wi-Fi e a permissão de rede local.";}
        } finally {close();}
    }
    public synchronized void close(){
        closed=true;epoch++;queued=null;peer=null;flight.lock();flight.camera.reset();flight.beat=-1;socket.close();
    }
}
