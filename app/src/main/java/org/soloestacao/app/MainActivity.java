package org.soloestacao.app;

import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.EnumMap;
import java.util.Locale;

public final class MainActivity extends Activity {
    static final int BG=0xff10191e, PANEL=0xff19292e, EDGE=0xff345057, INK=0xffedf5f2,
        MUTED=0xffb1c4c4, MINT=0xff83e8c6, GOLD=0xffffc386;
    static final String LAN="android.permission.ACCESS_LOCAL_NETWORK";
    final Handler handler=new Handler(Looper.getMainLooper());
    final Flight empty=new Flight();
    WifiSession wifi; SoloLink link; Demo demo;
    String networkInfo="Conecte o celular ao Wi-Fi SoloLink do rádio.";
    int tab;
    LinearLayout root,body,nav;
    TextView badge,hero,sub,feedback,report,airframe;
    TextView[] values=new TextView[6];
    final EnumMap<Flight.Action,Button> actions=new EnumMap<>(Flight.Action.class);
    Button enable;
    Trend chart;
    AlertDialog dialog;
    VideoFeed video;
    boolean showCamera;
    int videoGeneration;
    long lastSample=-1;
    final float[] history=new float[60];
    int cursor;
    final Locale pt=Locale.forLanguageTag("pt-BR");
    final Runnable draw=new Runnable(){public void run(){refresh();handler.postDelayed(this,250);}};

    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        if(state!=null)tab=state.getInt("tab",0);
        clearHistory();screen();
    }
    @Override protected void onSaveInstanceState(Bundle out){super.onSaveInstanceState(out);out.putInt("tab",tab);}
    @Override protected void onStart(){super.onStart();handler.post(draw);}
    @Override protected void onStop(){
        handler.removeCallbacks(draw);disconnect();dismiss();
        if(demo!=null)demo.flight.lock();
        screen();
        super.onStop();
    }
    void dismiss(){if(dialog!=null){dialog.dismiss();dialog=null;}}
    int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    long now(){return SystemClock.elapsedRealtime();}
    void clearHistory(){java.util.Arrays.fill(history,Float.NaN);cursor=0;lastSample=-1;}
    GradientDrawable shape(int col,int border,int rad){
        GradientDrawable d=new GradientDrawable();d.setColor(col);d.setCornerRadius(dp(rad));
        if(border!=0)d.setStroke(dp(1),border);return d;
    }
    void pad(View v,int x,int y){v.setPadding(dp(x),dp(y),dp(x),dp(y));}
    LinearLayout col(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    TextView text(String s,int size,int color,boolean bold){
        TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(color);
        if(bold)v.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));return v;
    }
    void key(LinearLayout l,String name){TextView v=text(name,11,MINT,true);v.setLetterSpacing(.12f);l.addView(v);}
    void gap(LinearLayout l,int h){View v=new View(this);l.addView(v,1,dp(h));}
    void wide(LinearLayout l,View v){l.addView(v,new LinearLayout.LayoutParams(0,-2,1));}
    void spacer(LinearLayout l){l.addView(new View(this),dp(8),1);}
    LinearLayout box(LinearLayout parent){
        LinearLayout b=col();b.setBackground(shape(PANEL,EDGE,14));pad(b,16,14);parent.addView(b);return b;
    }
    Button button(String label,boolean accent,Runnable click){
        Button b=new Button(this);b.setText(label);b.setTextSize(14);b.setAllCaps(false);b.setMinWidth(0);
        b.setMinHeight(dp(48));b.setTextColor(accent?BG:INK);b.setBackground(shape(accent?MINT:PANEL,accent?0:EDGE,10));pad(b,10,6);
        b.setOnClickListener(v->click.run());return b;
    }
    void page(int i){showCamera=false;tab=i;screen();}
    void screen(){
        stopVideo();
        actions.clear();enable=null;feedback=report=airframe=hero=sub=null;chart=null;
        java.util.Arrays.fill(values,null);
        root=col();root.setBackgroundColor(BG);setContentView(root);
        root.setOnApplyWindowInsetsListener((v,in)->{
            if(Build.VERSION.SDK_INT>=30){
                android.graphics.Insets s=in.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
                v.setPadding(s.left,s.top,s.right,s.bottom);
            }else v.setPadding(in.getSystemWindowInsetLeft(),in.getSystemWindowInsetTop(),in.getSystemWindowInsetRight(),in.getSystemWindowInsetBottom());
            return in;
        });
        if(Build.VERSION.SDK_INT<30)getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        else getWindow().setDecorFitsSystemWindows(false);
        LinearLayout head=row();pad(head,18,12);root.addView(head);
        ImageView icon=new ImageView(this);icon.setImageResource(org.soloestacao.app.R.drawable.ic_solo);head.addView(icon,dp(34),dp(34));spacer(head);
        wide(head,text("Solo Estação",21,INK,true));
        badge=text("",11,MINT,true);pad(badge,10,6);head.addView(badge);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(false);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        body=col();pad(body,18,8);scroll.addView(body);
        if(tab==0)panel();else if(tab==1)controls();else connection();
        gap(body,18);
        nav=row();pad(nav,12,8);nav.setBackgroundColor(BG);root.addView(nav);
        String[] tabs={"Painel","Comandos","Conexão"};
        for(int i=0;i<3;i++){final int k=i;if(i>0)spacer(nav);wide(nav,button(tabs[i],tab==i,()->page(k)));}
        refresh();
    }
    void title(String small,String big){key(body,small);gap(body,3);body.addView(text(big,29,INK,true));gap(body,14);}
    void panel(){
        title("ESTAÇÃO DE SOLO  /  01","Painel de voo");
        LinearLayout h=box(body);key(h,"MODO DO PILOTO AUTOMÁTICO");
        hero=text("—",35,INK,true);h.addView(hero);sub=text("",14,MUTED,false);h.addView(sub);
        gap(h,12);chart=new Trend();h.addView(chart,-1,dp(54));h.addView(text("Altitude relativa  ·  últimos 60 segundos",12,MUTED,false));
        gap(body,8);
        body.addView(button(showCamera?"Fechar câmera":"Abrir câmera do Solo",false,()->{
            if(!showCamera && (demo!=null || link==null)){toast("Conecte ao Wi-Fi do rádio para abrir o vídeo.");return;}
            showCamera=!showCamera;screen();
        }));
        if(showCamera)camera();
        String[] names={"Altitude relativa","Velocidade no solo","Bateria","GPS","Rumo","Tensão"};
        for(int i=0;i<6;i+=2){
            gap(body,8);LinearLayout r=row();body.addView(r);
            for(int j=i;j<i+2;j++){
                if(j>i)spacer(r);
                LinearLayout c=col();pad(c,14,12);c.setBackground(shape(PANEL,0,12));wide(r,c);
                c.addView(text(names[j],13,MUTED,false));values[j]=text("—",22,INK,true);c.addView(values[j]);
            }
        }
        gap(body,10);feedback=text("",14,GOLD,false);body.addView(feedback);
        gap(body,8);body.addView(button("Abrir conexão",false,()->page(2)));
    }
    void controls(){
        title("ESTAÇÃO DE SOLO  /  02","Comandos de voo");
        enable=button("",true,this::toggle);body.addView(enable);gap(body,8);
        feedback=text("",15,GOLD,false);body.addView(feedback);gap(body,16);
        key(body,"DURANTE O VOO");gap(body,7);
        action(Flight.Action.HOLD);action(Flight.Action.RTL);action(Flight.Action.LAND);
        gap(body,12);key(body,"PREPARAR DECOLAGEM");gap(body,7);
        action(Flight.Action.GUIDED);action(Flight.Action.ARM);action(Flight.Action.TAKEOFF);
        gap(body,8);body.addView(text("Toque em um comando indisponível para ver o motivo. A pilotagem pelos sticks continua no rádio.",13,MUTED,false));
    }
    void action(Flight.Action a){
        Button b=button(a.label,false,()->confirm(a));body.addView(b);gap(body,6);actions.put(a,b);
    }
    void connection(){
        title("ESTAÇÃO DE SOLO  /  03","Conexão");
        LinearLayout c=box(body);key(c,"RÁDIO  /  SOLOLINK");gap(c,8);
        report=text("",16,INK,false);c.addView(report);gap(c,8);
        airframe=text("",13,MUTED,false);c.addView(airframe);
        gap(body,12);body.addView(button(wifi==null?"Conectar ao Solo":"Encerrar conexão",true,()->{
            if(wifi!=null){disconnect();screen();}else askLan();
        }));
        gap(body,8);body.addView(button("Abrir ajustes de Wi-Fi",false,()->startActivity(new Intent(Settings.ACTION_WIFI_SETTINGS))));
        gap(body,18);key(body,"MODO DE DEMONSTRAÇÃO");gap(body,8);
        body.addView(text("Explore o painel e experimente os comandos com uma aeronave simulada. Funciona sem rádio e sem internet.",15,MUTED,false));
        gap(body,10);body.addView(button(demo==null?"Iniciar demonstração":"Sair da demonstração",false,()->{
            disconnect();if(demo==null){demo=new Demo();demo.step(now());page(0);}else{demo=null;screen();}
        }));
    }
    void askLan(){
        if(Build.VERSION.SDK_INT>=37 && checkSelfPermission(LAN)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{LAN},7);return;}
        startLink();
    }
    @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] result){
        super.onRequestPermissionsResult(code,permissions,result);
        if(code==7 && result.length>0 && result[0]==PackageManager.PERMISSION_GRANTED)startLink();
        else if(code==7){networkInfo="Permita dispositivos próximos / rede local nos ajustes do aplicativo para conectar.";screen();}
    }
    void startLink(){
        disconnect();demo=null;networkInfo="Aguardando o Wi-Fi SoloLink do rádio. Mantenha a rede mesmo sem internet.";
        wifi=new WifiSession(this,(s,l,msg)->runOnUiThread(()->{
            if(wifi!=s)return;
            boolean rebuild=link!=l && showCamera;
            if(link!=l){dismiss();clearHistory();showCamera=false;}link=l;networkInfo=msg;
            if(rebuild)screen();else refresh();
        }));
        wifi.start();screen();
    }
    void disconnect(){
        WifiSession s=wifi;wifi=null;link=null;if(s!=null)s.close();
        showCamera=false;stopVideo();
        networkInfo="Conecte o celular ao Wi-Fi SoloLink do rádio.";clearHistory();
    }
    void stopVideo(){videoGeneration++;if(video!=null){video.close();video=null;}}
    void camera(){
        gap(body,8);LinearLayout c=box(body);key(c,"CÂMERA  /  H.264");gap(c,8);
        SurfaceView preview=new SurfaceView(this);
        int width=getResources().getDisplayMetrics().widthPixels-dp(70);
        c.addView(preview,-1,Math.min(dp(360),Math.max(dp(100),width*9/16)));
        TextView status=text("Abrindo vídeo…",13,MUTED,false);c.addView(status);
        final int generation=videoGeneration;
        preview.getHolder().addCallback(new SurfaceHolder.Callback(){
            @Override public void surfaceCreated(SurfaceHolder h){
                if(generation!=videoGeneration || wifi==null)return;
                video=wifi.video(h.getSurface(),s->runOnUiThread(()->{if(generation==videoGeneration)status.setText(s);}));
                if(video!=null)new Thread(video,"solo-video").start();
            }
            @Override public void surfaceChanged(SurfaceHolder h,int format,int w,int height){}
            @Override public void surfaceDestroyed(SurfaceHolder h){if(generation==videoGeneration)stopVideo();}
        });
    }
    Flight f(){return demo!=null?demo.flight:link!=null?link.flight:empty;}
    Object guard(){return link!=null?link:this;}
    void toggle(){
        synchronized(guard()){
            Flight f=f();if(!f.linked(now())){toast("Conecte o Solo ou inicie a demonstração.");return;}
            if(link!=null)link.controls(!f.enabled);else if(f.enabled)f.lock();else f.enabled=true;
            f.notice=f.enabled?"Comandos habilitados. Cada ação pede confirmação.":"Comandos bloqueados.";
        }refresh();
    }
    void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    void confirm(Flight.Action a){
        final Flight target=f();final SoloLink selected=link; final Demo simulation=demo;final long epoch;
        synchronized(guard()){
            String reason=target.blocked(a,now());if(reason!=null){toast(reason);return;}
            epoch=selected==null?0:selected.epoch;
        }
        long opened=now();
        dialog=new AlertDialog.Builder(this).setTitle(a.label+"?").setMessage((simulation!=null?"Demonstração offline. ":"")+a.info)
            .setNegativeButton("Cancelar",null).setPositiveButton("Confirmar",(d,w)->{
                if(!Flight.fresh(opened,now(),12000) || target!=f()){toast("A confirmação expirou. Confira a telemetria.");return;}
                if(simulation!=null && simulation==demo)demo.apply(a,now());
                else if(selected==null || selected!=link || !selected.enqueue(a,epoch))toast("As condições mudaram. Confira a telemetria.");
                refresh();
            }).show();
    }
    String fmt(String format,Object...args){return String.format(pt,format,args);}
    void refresh(){
        long t=now();if(demo!=null)demo.step(t);
        synchronized(guard()){
            Flight f=f();boolean live=f.linked(t);
            boolean pos=live && Flight.fresh(f.position,t,4000),pwr=live && Flight.fresh(f.power,t,6000),gps=live && Flight.fresh(f.gps,t,5000);
            String mark=demo!=null?"DEMO":live?"AO VIVO":wifi!=null?"BUSCANDO":"OFFLINE";
            badge.setText(mark);badge.setTextColor(demo!=null?GOLD:live?MINT:MUTED);badge.setBackground(shape(PANEL,EDGE,18));
            if(lastSample<0 || t-lastSample>=1000){
                history[cursor]=pos?(float)f.alt:Float.NaN;cursor=(cursor+1)%history.length;lastSample=t;
                if(chart!=null)chart.invalidate();
            }
            if(hero!=null){
                hero.setText(live?Flight.modeName(f.mode):"Sem sinal");
                String motors=f.armed?"Motores armados":"Motores desarmados";
                String aircraft=demo!=null?"Aeronave simulada":"Solo #"+f.system;
                String summary=f.state>=5?"Alerta do piloto automático · "+motors:motors+"  ·  "+aircraft;
                sub.setText(live?summary:wifi==null?"Conecte o rádio ou abra a demonstração.":networkInfo);
                values[0].setText(pos?fmt("%.1f m",f.alt):"—");values[1].setText(pos?fmt("%.1f m/s",f.speed):"—");
                values[2].setText(pwr && f.battery>=0?f.battery+"%":"—");
                values[3].setText(gps?(f.fix>=3?"3D":"Sem fix 3D")+(f.sats<255?" · "+f.sats+" sat":""):"—");
                values[4].setText(pos && f.heading>=0?f.heading+"°":"—");
                values[5].setText(pwr && !Double.isNaN(f.voltage)?fmt("%.1f V",f.voltage):"—");
            }
            if(feedback!=null)feedback.setText((Flight.fresh(f.statusTime,t,8000) && !f.status.isEmpty()?f.status+"\n":"")+
                (link!=null || demo!=null?f.notice:networkInfo));
            if(enable!=null){
                enable.setText(f.enabled?"Bloquear comandos":"Habilitar comandos");
                for(var e:actions.entrySet())e.getValue().setTextColor(f.blocked(e.getKey(),t)==null?MINT:MUTED);
            }
            if(report!=null)report.setText(demo!=null?"Demonstração offline ativa.":networkInfo);
            if(airframe!=null)airframe.setText(pos?fmt("Posição  %.5f°, %.5f°",f.lat,f.lon):"Controle 10.1.1.1   ·   UDP local 14550");
        }
        if(wifi!=null)getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }
    final class Trend extends View{
        final Paint paint=new Paint(1);Trend(){super(MainActivity.this);setContentDescription("Histórico da altitude relativa");}
        @Override protected void onDraw(Canvas c){
            int w=getWidth(),h=getHeight();paint.setStrokeWidth(dp(1));paint.setColor(EDGE);
            for(int i=0;i<3;i++){float y=dp(4)+(h-dp(8))*i/2f;c.drawLine(0,y,w,y,paint);}
            float lo=Float.POSITIVE_INFINITY,hi=Float.NEGATIVE_INFINITY;
            for(float v:history)if(Float.isFinite(v)){lo=Math.min(lo,v);hi=Math.max(hi,v);}
            if(lo>hi)return;if(hi-lo<2){float m=(hi+lo)/2;lo=m-1;hi=m+1;}
            float px=0,py=0;boolean prev=false;paint.setColor(MINT);paint.setStrokeWidth(dp(2));
            for(int i=0;i<60;i++){float v=history[(cursor+i)%60];if(!Float.isFinite(v)){prev=false;continue;}
                float x=(w-2)*i/59f+1,y=h-dp(4)-(h-dp(8))*(v-lo)/(hi-lo);
                if(prev)c.drawLine(px,py,x,y,paint);else c.drawCircle(x,y,dp(2),paint);
                prev=true;px=x;py=y;}
        }
    }
}
