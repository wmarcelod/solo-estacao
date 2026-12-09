package org.soloestacao.app;

/** Solo gimbal capture control. All methods run under the owning SoloLink lock or on the demo UI thread. */
final class GoPro {
    static final int GIMBAL=154, VIDEO=0, PHOTO=1, CONNECTED=2, MODE=1, SHUTTER=2;
    static final long MAX_AGE=3500, TIMEOUT=5000;
    enum Action { PHOTO, START, STOP }
    enum Phase { IDLE, SEND_MODE, WAIT_MODE, SEND_SHUTTER, WAIT_SHUTTER }
    int status=-1, mode=-1;
    boolean recording, modeAck, modeSeen;
    long seen=-1, since, lastPhoto=-1;
    Action action;
    Phase phase=Phase.IDLE;
    String notice="";

    void reset(){status=mode=-1;recording=false;seen=lastPhoto=-1;finish("");}
    private void finish(String message){phase=Phase.IDLE;action=null;modeAck=modeSeen=false;notice=message;}
    boolean available(long t){return status==CONNECTED && Flight.fresh(seen,t,MAX_AGE);}
    boolean can(Action a,long t){
        if(!available(t) || phase!=Phase.IDLE || Flight.fresh(lastPhoto,t,700))return false;
        if(a==Action.STOP)return recording && mode==VIDEO;
        return !recording;
    }
    private int wanted(){return action==Action.PHOTO?PHOTO:VIDEO;}
    boolean request(Action a,long t){
        tick(t);if(!can(a,t))return false;
        action=a;since=t;modeAck=modeSeen=false;
        phase=mode==wanted()?Phase.SEND_SHUTTER:Phase.SEND_MODE;
        notice=phase==Phase.SEND_MODE?"Mudando o modo da GoPro…":"Aguardando a GoPro…";
        return true;
    }
    void tick(long t){
        if(phase==Phase.IDLE)return;
        if(!available(t) || !Flight.fresh(since,t,TIMEOUT))
            finish("Sem confirmação. Confira a GoPro antes de repetir.");
    }
    void accept(Mav.Frame f,long t){
        tick(t);
        if(f.id()==Mav.GOPRO_HEARTBEAT){
            status=Mav.u(f.data().get(0));mode=Mav.u(f.data().get(1));
            recording=(Mav.u(f.data().get(2))&1)!=0;seen=t;
            if(status!=CONNECTED){finish("A câmera ficou indisponível.");return;}
            if(action==null)return;
            if((phase==Phase.WAIT_MODE || phase==Phase.SEND_MODE) && recording){
                finish("A GoPro está ocupada.");return;
            }
            if(phase==Phase.WAIT_MODE){
                modeSeen=mode==wanted();
                if(modeAck && modeSeen){phase=Phase.SEND_SHUTTER;since=t;}
            }else if(phase==Phase.WAIT_SHUTTER && mode==VIDEO && action!=Action.PHOTO && ((action==Action.START)==recording)){
                finish(recording?"Gravação iniciada.":"Gravação encerrada.");
            }
        }else if(f.id()==Mav.GOPRO_SET_RESPONSE && action!=null){
            int cmd=Mav.u(f.data().get(0)), result=Mav.u(f.data().get(1));
            if(!(cmd==MODE && phase==Phase.WAIT_MODE || cmd==SHUTTER && phase==Phase.WAIT_SHUTTER))return;
            if(result!=0){finish("A GoPro recusou o comando.");return;}
            if(cmd==MODE){
                modeAck=true;
                if(modeSeen && mode==wanted()){phase=Phase.SEND_SHUTTER;since=t;}
            }else if(action==Action.PHOTO){lastPhoto=t;finish("Disparo aceito pela GoPro.");}
            // In video mode the heartbeat recording flag is the authoritative result.
        }
    }
    byte[] poll(Flight f,long t){
        tick(t);if(phase!=Phase.SEND_MODE && phase!=Phase.SEND_SHUTTER)return null;
        if(!f.linked(t) || !available(t)){finish("Conexão perdida.");return null;}
        if(action==Action.STOP?(!recording || mode!=VIDEO):recording){finish("O estado da GoPro mudou.");return null;}
        boolean change=phase==Phase.SEND_MODE;
        if(!change && mode!=wanted()){finish("O modo da GoPro mudou.");return null;}
        phase=change?Phase.WAIT_MODE:Phase.WAIT_SHUTTER;since=t;
        return Mav.goPro(f.seq++,f.system,change?MODE:SHUTTER,change?wanted():action==Action.STOP?0:1);
    }
    String state(long t){
        if(!Flight.fresh(seen,t,MAX_AGE))return "Sem sinal do gimbal";
        return switch(status){
            case 0 -> "Desconectada";
            case 1 -> "Câmera incompatível";
            case 3 -> "Erro na câmera";
            case CONNECTED -> recording?(mode==VIDEO?"Gravando":"Câmera ocupada"):mode==PHOTO?"Modo foto":mode==VIDEO?"Modo vídeo":"Outro modo";
            default -> "Estado desconhecido";
        };
    }
}
