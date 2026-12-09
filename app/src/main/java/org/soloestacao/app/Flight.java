package org.soloestacao.app;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import static org.soloestacao.app.Mav.*;

/** Single-aircraft state machine. A new session starts with no authorization to transmit. */
final class Flight {
    enum Action {
        HOLD("Manter posição",5,0,"O Solo tentará frear e manter a posição por GPS."),
        RTL("Voltar para casa",6,0,"O Solo seguirá o retorno configurado no piloto automático. Confira o ponto de origem e a altura de retorno no rádio."),
        LAND("Pousar aqui",9,0,"O Solo iniciará a descida no local atual. Verifique se a área está livre."),
        GUIDED("Ativar Guided",4,0,"Habilita o modo guiado para a decolagem pelo celular."),
        ARM("Armar motores",-1,400,"As hélices podem começar a girar. Mantenha a área livre e o rádio em mãos."),
        TAKEOFF("Decolar a 3 m",-1,22,"O Solo vai subir até 3 m acima da origem. Confira o espaço acima da aeronave.");
        final String label,info; final int mode,command;
        Action(String label,int mode,int command,String info) {
            this.label=label; this.mode=mode; this.command=command; this.info=info;
        }
        String confirmation(){
            return switch(this){
                case RTL -> "Modo RTL confirmado. Acompanhe o retorno pelo rádio.";
                case LAND -> "Modo Land confirmado. Acompanhe a descida até o desarme.";
                case TAKEOFF -> "O Solo está subindo para 3 m.";
                case ARM -> "Motores armados, conforme a telemetria.";
                case HOLD -> "Modo Loiter confirmado pelo piloto automático.";
                case GUIDED -> "Modo Guided confirmado pelo piloto automático.";
            };
        }
    }
    int system=-1, mode=-1, state, fix, sats=-1, battery=-1,seq;
    long beat=-1,gps=-1,power=-1,position=-1, since, armedHere=-1,statusTime=-1;
    double alt,speed,voltage,lat,lon; int heading=-1;
    boolean armed,enabled;
    final GoPro camera=new GoPro();
    final Track track=new Track();
    long armTime=-1; int hdopRaw=65535;
    String notice="Aguardando telemetria.", status="";
    Action pending;
    static boolean fresh(long stamp,long now,long max) {return stamp>=0 && now>=stamp && now-stamp<max;}
    boolean linked(long t) {return fresh(beat,t,3500);}
    void lock() {enabled=false;pending=null;armedHere=-1;}
    void tick(long t) {
        camera.tick(t);
        if(beat>=0 && !linked(t)) {
            camera.reset();
            lock(); track.reset();armTime=-1;beat=gps=position=power=statusTime=-1; system=-1; mode=-1; armed=false; status="";
            notice="Sinal perdido. Comandos bloqueados. Use o rádio.";
        }
        if(pending!=null && !fresh(since,t,pending==Action.TAKEOFF?18000:6000)) {
            notice="Sem confirmação de "+pending.label+". Confira o rádio antes de tentar novamente.";
            pending=null; armedHere=-1;
        }
    }
    static boolean aircraft(Frame f) {
        ByteBuffer b=f.data();
        return f.id()==HEARTBEAT && f.system()>0 && f.system()<255 && f.component()==1
            && u(b.get(4))==2 && u(b.get(5))==3 && u(b.get(8))==3;
    }
    void accept(Frame f,long t) {
        tick(t);
        if(system<0) {
            if(!aircraft(f)) return;
            system=f.system(); notice="Comandos bloqueados.";
        }
        if(f.system()!=system)return;
        if(f.component()==GoPro.GIMBAL && linked(t)){
            camera.accept(f,t);return;
        }
        if(f.component()!=1)return;
        ByteBuffer b=f.data();
        switch(f.id()) {
            case HEARTBEAT -> {
                if(!aircraft(f))return;
                boolean nextArmed=(u(b.get(6))&128)!=0;
                if(beat>=0 && !armed && nextArmed)armTime=t;else if(!nextArmed)armTime=-1;
                beat=t; mode=b.getInt(0); armed=nextArmed; state=u(b.get(7));
                if(!armed || mode!=4)armedHere=-1;
                if(pending==Action.ARM && armed) {if(mode==4)armedHere=t; confirmed();}
                else if(pending!=null && pending.mode==mode && mode>=0) confirmed();
            }
            case SYS_STATUS -> {
                int mv=Short.toUnsignedInt(b.getShort(14));
                voltage=mv==65535?Double.NaN:mv/1000.; battery=b.get(30);
                if(battery>100)battery=-1; power=t;
            }
            case GPS_RAW_INT -> {fix=u(b.get(28)); sats=u(b.get(29));hdopRaw=Short.toUnsignedInt(b.getShort(20));gps=t;}
            case HOME_POSITION -> track.home(b.getInt(0)/1e7,b.getInt(4)/1e7);
            case GLOBAL_POSITION_INT -> {
                alt=b.getInt(16)/1000.; lat=b.getInt(4)/1e7;lon=b.getInt(8)/1e7;
                speed=Math.hypot(b.getShort(20),b.getShort(22))/100.;
                int h=Short.toUnsignedInt(b.getShort(26));heading=h>=36000?-1:h/100;position=t;
                if(fresh(gps,t,5000) && fix>=3)track.point(lat,lon,t);
                if(pending==Action.TAKEOFF && armed && mode==4 && alt>=2.5)confirmed();
            }
            case COMMAND_ACK -> {
                if(pending==null)return;
                int which=Short.toUnsignedInt(b.getShort(0));
                // The Solo's legacy SET_MODE handler can acknowledge with message ID 11.
                if(pending.mode>=0 ? (which!=11 && which!=176) : which!=pending.command)return;
                if(b.limit()>8 && u(b.get(8))!=0 && u(b.get(8))!=255)return;
                if(b.limit()>9 && u(b.get(9))!=0 && u(b.get(9))!=190)return;
                int r=u(b.get(2));
                if(r==0 || r==5)notice="Comando aceito. Aguardando a telemetria.";
                else {notice="Piloto automático recusou "+pending.label+" (MAV_RESULT "+r+").";pending=null;armedHere=-1;}
            }
            case STATUSTEXT -> {
                int n=0;while(n<50 && b.get(1+n)!=0)n++;
                status=new String(b.array(),1,n,StandardCharsets.UTF_8).replaceAll("\\p{Cntrl}"," ").trim();statusTime=t;
            }
            default -> {}
        }
    }
    void confirmed(){notice=pending.confirmation();pending=null;}
    String blocked(Action a,long t) {
        if(!linked(t))return "Sem sinal recente do piloto automático.";
        if(!enabled)return "Habilite os comandos nesta sessão.";
        // Allow the pilot to interrupt a pending takeoff with LAND, RTL or HOLD.
        boolean interrupt=armed && (a==Action.LAND || a==Action.RTL || a==Action.HOLD) && pending==Action.TAKEOFF;
        if(pending!=null && !interrupt)return "Aguarde a resposta ao comando anterior.";
        if(a.mode>=0 && mode==a.mode)return "Este modo já está ativo.";
        if(a==Action.LAND)return armed?null:"Motores desarmados.";
        if(!fresh(gps,t,5000) || fix<3)return "É necessário GPS 3D recente.";
        if(a==Action.HOLD || a==Action.RTL)return armed?null:"Motores desarmados.";
        if(state<3 || state>=5)return "O piloto automático não informou condição normal para decolar.";
        if(a==Action.GUIDED)return armed?"Prepare a decolagem com os motores desarmados.":null;
        if(mode!=4)return "Selecione Guided primeiro.";
        if(!fresh(power,t,6000) || battery<25)return "É necessária uma leitura recente de bateria de pelo menos 25%.";
        if(!fresh(position,t,4000) || Math.abs(alt)>1 || speed>0.8)return "Aguardando posição estável no solo.";
        if(a==Action.ARM)return armed?"Motores já armados.":state!=3?"Piloto automático fora de espera.":null;
        if(!armed || !fresh(armedHere,t,30000))return "Arme pelo aplicativo nesta sessão antes de decolar.";
        return null;
    }
    byte[] request(Action a,long t) {
        tick(t);
        String reason=blocked(a,t);
        if(reason!=null){notice=reason;return null;}
        pending=a;since=t;
        if(a==Action.TAKEOFF)armedHere=-1;
        notice="Enviado: "+a.label+". Aguardando confirmação.";
        return Mav.action(seq++,system,a);
    }
    static String modeName(int m) {
        return switch(m) {case 0->"Stabilize";case 2->"AltHold";case 3->"Auto";case 4->"Guided";
            case 5->"Loiter";case 6->"RTL";case 9->"Land";case 16->"PosHold";case 17->"Brake";
            case -1->"—";default->"Modo "+m;};
    }
}
