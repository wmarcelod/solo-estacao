package org.soloestacao.app;

import android.content.Context;
import android.net.*;
import android.os.SystemClock;
import java.io.IOException;
import java.net.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** Bind only the Solo socket to a connected Wi-Fi network, even if mobile data is the default. */
final class WifiSession implements AutoCloseable {
    static final String HOST="10.1.1.1";
    interface Events { void changed(WifiSession s,SoloLink link,String message); }
    private final ConnectivityManager manager;
    private final Events events;
    private Network selected;
    private InetAddress localAddress;
    private SoloLink link;
    private boolean closed,registered;
    volatile int rssi=Integer.MIN_VALUE;
    private final ConnectivityManager.NetworkCallback cb=new ConnectivityManager.NetworkCallback() {
        @Override public void onCapabilitiesChanged(Network n,NetworkCapabilities c){
            synchronized(WifiSession.this){if(n.equals(selected))rememberSignal(c);}
        }
        @Override public void onLinkPropertiesChanged(Network n,LinkProperties lp){consider(n,lp);}
        @Override public void onLost(Network n){synchronized(WifiSession.this){if(n.equals(selected))lost();}}
    };
    private void rememberSignal(NetworkCapabilities c){
        int v=android.os.Build.VERSION.SDK_INT>=29 && c!=null?c.getSignalStrength():Integer.MIN_VALUE;
        rssi=v>=-126 && v<0?v:Integer.MIN_VALUE;
    }
    WifiSession(Context ctx,Events events){
        manager=(ConnectivityManager)ctx.getSystemService(Context.CONNECTIVITY_SERVICE);this.events=events;
    }
    synchronized void start(){
        try {
            NetworkRequest req=new NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build();
            manager.registerNetworkCallback(req,cb);registered=true;
        } catch(RuntimeException e){events.changed(this,null,"Não foi possível observar o Wi-Fi. Verifique as permissões.");}
    }
    private synchronized void consider(Network n,LinkProperties lp) {
        if(closed)return;
        InetAddress local=null;
        for(LinkAddress l:lp.getLinkAddresses()) {
            InetAddress a=l.getAddress();
            if(a instanceof Inet4Address && a.getHostAddress().startsWith("10.1.1.") &&
               !HOST.equals(a.getHostAddress())){local=a;break;}
        }
        if(local==null){if(n.equals(selected))lost();return;}
        if(selected!=null && !selected.equals(n))return;
        if(link!=null && n.equals(selected))return;
        DatagramSocket socket=null;
        try {
            socket=new DatagramSocket(null);
            n.bindSocket(socket);
            socket.bind(new InetSocketAddress(local,14550));
            link=new SoloLink(new Flight(),socket,InetAddress.getByName(HOST),SystemClock::elapsedRealtime);
            selected=n;localAddress=local;rememberSignal(manager.getNetworkCapabilities(n));
            events.changed(this,link,"Escutando o controle em UDP 14550.");
            new Thread(link,"solo-telemetria").start();
        } catch(IOException|SecurityException e) {
            if(socket!=null)socket.close();
            events.changed(this,null,e instanceof BindException?"Porta 14550 ocupada. Feche outro app de voo e reconecte.":"Falha ao abrir a rede local. Confira a permissão e reconecte.");
        }
    }
    synchronized VideoFeed video(android.view.Surface surface,java.util.function.Consumer<String> status) {
        if(closed || selected==null || link==null)return null;
        try{return new VideoFeed(selected,localAddress,InetAddress.getByName(HOST),surface,status);}
        catch(UnknownHostException e){throw new IllegalStateException(e);}
    }
    private void lost(){
        if(link!=null)link.close();link=null;selected=null;rssi=Integer.MIN_VALUE;
        events.changed(this,null,"Wi-Fi do controle desconectado. Use o rádio.");
    }
    public synchronized void close(){
        closed=true;
        if(registered){manager.unregisterNetworkCallback(cb);registered=false;}
        if(link!=null)link.close();link=null;selected=null;
    }
}
