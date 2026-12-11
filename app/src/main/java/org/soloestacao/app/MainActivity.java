package org.soloestacao.app;

import android.app.*;
import android.content.*;
import android.content.pm.PackageInfo;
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
    int BG, PANEL, EDGE, INK, MUTED, ACCENT, GOLD;
    boolean dark,panelActive,rail;
    FlightDial dial;
    TrackView plot; boolean expanded;
    LinearLayout extra;
    Viewfinder viewer; boolean viewerGrid,viewerFill; int previousRotation;
    private android.window.OnBackInvokedCallback viewerBack;
    LinearLayout navShell;
    TextView detail,camState,camMessage;
    Button shutter,record;
    static final String OFF="Conecte o celular à rede SoloLink do rádio.";
    static final String LAN="android.permission.ACCESS_LOCAL_NETWORK";
    final Handler handler=new Handler(Looper.getMainLooper());
    final Flight empty=new Flight();
    WifiSession wifi; SoloLink link; Demo demo;
    String networkInfo=OFF;
    int tab;
    LinearLayout root,body,nav;
    TextView badge,hero,sub,feedback,report,airframe;
    TextView[] values=new TextView[6];
    final EnumMap<Flight.Action,Button> actions=new EnumMap<>(Flight.Action.class);
    Button enable;
    Trend chart;
    AlertDialog dialog;

    boolean showCamera;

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
        if(demo!=null){demo.flight.lock();demo.flight.camera.reset();}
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
    void gap(LinearLayout l,int h){View v=new View(this);l.addView(v,1,dp(h));}
    void wide(LinearLayout l,View v){l.addView(v,new LinearLayout.LayoutParams(0,-2,1));}
    void spacer(LinearLayout l){l.addView(new View(this),dp(12),1);}
    void rule(LinearLayout l){View v=new View(this);v.setBackgroundColor(EDGE);l.addView(v,-1,dp(1));}
    void heading(LinearLayout l,String s){TextView v=text(s,25,INK,true);l.addView(v);gap(l,10);}
    void section(LinearLayout l,String s){gap(l,18);l.addView(text(s,17,INK,true));gap(l,6);rule(l);}
    LinearLayout box(LinearLayout parent){LinearLayout c=col();parent.addView(c);return c;}
    android.graphics.drawable.Drawable touch(int base,int stroke,int radius){
        return new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(dark?0x48ffffff:0x28000000),shape(base,stroke,radius),null);
    }
    Button button(String label,boolean primary,Runnable click){
        Button b=new Button(this);b.setText(label);b.setTextSize(15);b.setAllCaps(false);b.setMinWidth(0);
        b.setMinHeight(dp(48));b.setTextColor(primary?(dark?0xff18201b:0xffffffff):INK);
        b.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));b.setStateListAnimator(null);
        b.setBackground(touch(primary?INK:BG,primary?0:EDGE,5));pad(b,12,6);b.setOnClickListener(v->click.run());return b;
    }
    Button lineButton(String s,Runnable run){
        Button b=button(s,false,run);b.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);b.setBackground(touch(BG,0,0));pad(b,2,6);return b;
    }
    void page(int i){if(i!=tab)showCamera=false;tab=i;screen();}
    void colors(){
        dark=(getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)==android.content.res.Configuration.UI_MODE_NIGHT_YES;
        BG=dark?0xff171c1a:0xfff6f5ef;PANEL=dark?0xff262d28:0xffebece4;EDGE=dark?0xff424b43:0xffcccfc3;
        INK=dark?0xfff4f4e9:0xff202722;MUTED=dark?0xffbbc2b8:0xff516055;ACCENT=dark?0xffbdd7b7:0xff36533b;
        GOLD=dark?0xfff2bb53:0xff775017;
    }
    void screen(){
        colors();stopVideo();camState=camMessage=null;shutter=record=null;actions.clear();enable=null;feedback=report=airframe=hero=sub=detail=null;chart=null;dial=null;plot=null;extra=null;
        java.util.Arrays.fill(values,null);root=col();root.setBackgroundColor(BG);setContentView(root);
        root.setOnApplyWindowInsetsListener((v,in)->{
            if(Build.VERSION.SDK_INT>=30){
                android.graphics.Insets s=in.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
                v.setPadding(s.left,s.top,s.right,s.bottom);
            }else v.setPadding(in.getSystemWindowInsetLeft(),in.getSystemWindowInsetTop(),in.getSystemWindowInsetRight(),in.getSystemWindowInsetBottom());
            return in;
        });
        if(Build.VERSION.SDK_INT<30)getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION|(dark?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR));
        else {getWindow().setDecorFitsSystemWindows(false);WindowInsetsController ctl=getWindow().getInsetsController();
            if(ctl!=null){int flag=WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;ctl.setSystemBarsAppearance(dark?0:flag,flag);}}
        viewerBars();
        if(showCamera && tab==0){
            viewer=new Viewfinder(this);viewer.setKeepScreenOn(true);root.addView(viewer,-1,-1);refresh();return;
        }
        LinearLayout head=row();pad(head,18,8);root.addView(head);
        ImageView icon=new ImageView(this);icon.setImageResource(R.drawable.ic_solo);head.addView(icon,dp(30),dp(30));spacer(head);
        wide(head,text("Solo Estação",19,INK,true));badge=text("",13,MUTED,true);head.addView(badge);rule(root);
        rail=getResources().getConfiguration().screenWidthDp>=600;
        LinearLayout shell=row();shell.setGravity(Gravity.TOP);root.addView(shell,new LinearLayout.LayoutParams(-1,0,1));
        if(rail){nav=col();pad(nav,8,10);shell.addView(nav,dp(128),-1);navigation();View div=new View(this);div.setBackgroundColor(EDGE);shell.addView(div,dp(1),-1);}
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(false);shell.addView(scroll,new LinearLayout.LayoutParams(0,-1,1));
        body=col();pad(body,rail?30:20,16);scroll.addView(body);
        synchronized(guard()){panelActive=f().linked(now()) || demo!=null;}
        if(tab==0){if(panelActive)panel();else firstUse();}else if(tab==1)controls();else connection();
        gap(body,18);
        if(!rail){rule(root);nav=row();pad(nav,10,3);root.addView(nav);navigation();}
        refresh();
    }
    void navigation(){
        String[] tabs={"Voo","Comandos","Conexão"};
        for(int i=0;i<3;i++){final int k=i;LinearLayout slot=col();slot.setGravity(Gravity.CENTER);
            if(rail){nav.addView(slot,-1,-2);gap(nav,8);}else wide(nav,slot);
            Button b=button(tabs[i],false,()->page(k));b.setTextSize(14);if(rail)pad(b,3,6);b.setSelected(tab==i);
            b.setBackground(touch(tab==i?PANEL:BG,0,5));b.setTextColor(tab==i?INK:MUTED);slot.addView(b,-1,-2);
            View bar=new View(this);bar.setBackgroundColor(tab==i?ACCENT:BG);slot.addView(bar,dp(25),dp(2));
        }
    }
    void firstUse(){
        heading(body,"Seu 3DR Solo");dial=new FlightDial(this);dial.state(true,-1);body.addView(dial,-1,dp(156));gap(body,18);
        hero=text(wifi!=null?"Procurando o Solo":"Rádio desconectado",23,INK,true);body.addView(hero);gap(body,5);
        feedback=text("",15,MUTED,false);body.addView(feedback);gap(body,14);
        body.addView(button(wifi==null?"Conectar ao rádio":"Ver conexão",true,()->{if(wifi==null)askLan();else page(2);}));
        section(body,"Sem o drone por perto");body.addView(lineButton("Abrir simulador",this::chooseSim));rule(body);
    }
    void panel(){
        LinearLayout strip=row();strip.setBaselineAligned(false);body.addView(strip);
        int[] ix={3,0,4,2};String[] labels={"Origem","Altura","Modo","Bateria"};
        for(int j=0;j<ix.length;j++){int i=ix[j];LinearLayout v=col();
            strip.addView(v,new LinearLayout.LayoutParams(0,-2,i==4?1.27f:1f));v.addView(text(labels[j],12,MUTED,false));
            values[i]=text("—",20,INK,true);values[i].setFontFeatureSettings("tnum");values[i].setSingleLine(true);
            values[i].setAutoSizeTextTypeUniformWithConfiguration(12,20,1,android.util.TypedValue.COMPLEX_UNIT_SP);
            v.addView(values[i],-1,dp(32));}
        hero=values[4];gap(body,8);rule(body);
        LinearLayout info=row();body.addView(info);sub=text("",13,MUTED,true);wide(info,sub);
        Button more=lineButton(expanded?"Menos dados":"Mais dados",()->{expanded=!expanded;extra.setVisibility(expanded?View.VISIBLE:View.GONE);
            ((Button)info.getChildAt(1)).setText(expanded?"Menos dados":"Mais dados");});
        more.setGravity(Gravity.CENTER);info.addView(more);
        Button open=button("Ver câmera",true,this::enterViewer);body.addView(open);gap(body,8);
        if(!rail)capturePanel(body,false);
        extra=col();body.addView(extra);extra.setVisibility(expanded?View.VISIBLE:View.GONE);
        detail=text("",14,MUTED,false);extra.addView(detail);gap(extra,6);
        chart=new Trend();extra.addView(chart,-1,dp(48));extra.addView(text("Altura nos últimos 60 s",12,MUTED,false));gap(extra,8);
        LinearLayout stage=body,side=null;
        if(rail){
            LinearLayout pair=row();pair.setGravity(Gravity.TOP);body.addView(pair);
            stage=col();pair.addView(stage,new LinearLayout.LayoutParams(0,-2,1.9f));
            spacer(pair);side=col();pair.addView(side,new LinearLayout.LayoutParams(0,-2,1f));
        }
        plot=new TrackView(this);stage.addView(plot,-1,dp(rail?177:248));
        if(side!=null)capturePanel(side,true);
        body.addView(lineButton("Comandos de voo",()->page(1)));rule(body);
        gap(body,9);feedback=text("",14,MUTED,false);body.addView(feedback);
    }
    void capturePanel(LinearLayout parent,boolean side){
        LinearLayout title=side?col():row();parent.addView(title);
        TextView name=text(demo!=null?"GoPro simulada":"GoPro",16,INK,true);
        if(side)title.addView(name);else wide(title,name);
        camState=text("",14,MUTED,true);title.addView(camState);
        gap(parent,6);LinearLayout buttons=side?col():row();parent.addView(buttons);
        shutter=button("Tirar foto",false,()->capture(GoPro.Action.PHOTO));
        if(side)buttons.addView(shutter,-1,-2);else wide(buttons,shutter);
        if(side)gap(buttons,5);else spacer(buttons);
        record=button("Iniciar gravação",true,()->capture((GoPro.Action)record.getTag()));
        if(side)buttons.addView(record,-1,-2);else wide(buttons,record);
        camMessage=text("",13,MUTED,false);camMessage.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        gap(parent,5);parent.addView(camMessage);gap(parent,8);rule(parent);
    }
    void capture(GoPro.Action a){
        boolean accepted=false;long t=now();
        synchronized(guard()){
            if(demo!=null)accepted=demo.flight.camera.request(a,t);
            else if(link!=null)accepted=link.capture(a);
        }
        if(!accepted)toast("Confira o estado da GoPro.");
        refresh();
    }
    void cameraStatus(GoPro c,long t){
        if(camState==null)return;
        camState.setText(c.state(t));
        boolean rec=c.available(t) && c.recording && c.mode==GoPro.VIDEO;
        camState.setTextColor(rec?(dark?0xffffa596:0xffa93024):MUTED);
        record.setTag(rec?GoPro.Action.STOP:GoPro.Action.START);
        String label=rec?"Parar gravação":"Iniciar gravação";
        if(!label.contentEquals(record.getText()))record.setText(label);
        boolean photo=c.can(GoPro.Action.PHOTO,t), movie=c.can(rec?GoPro.Action.STOP:GoPro.Action.START,t);
        shutter.setEnabled(photo);shutter.setAlpha(photo?1f:.5f);
        record.setEnabled(movie);record.setAlpha(movie?1f:.5f);
        String note=c.notice;
        if(demo!=null)note=(note.isEmpty()?"":note+"  ")+fmt("Fotos simuladas: %d",demo.photos);
        else if(note.isEmpty() && !c.available(t))note="Os controles precisam de uma GoPro ligada no gimbal do Solo.";
        if(!note.contentEquals(camMessage.getText()))camMessage.setText(note);
        camMessage.setVisibility(note.isEmpty()?View.GONE:View.VISIBLE);
    }
    void controls(){
        heading(body,"Comandos");feedback=text("",15,MUTED,false);body.addView(feedback);gap(body,12);
        enable=button("",true,this::toggle);body.addView(enable);
        section(body,"Em voo");action(Flight.Action.HOLD);action(Flight.Action.RTL);action(Flight.Action.LAND);
        section(body,"Decolagem");action(Flight.Action.GUIDED);action(Flight.Action.ARM);action(Flight.Action.TAKEOFF);
    }
    void action(Flight.Action a){
        Button b=lineButton(a.label,()->confirm(a));body.addView(b);rule(body);actions.put(a,b);
    }
    void chooseSim(){
        dialog=new AlertDialog.Builder(this).setTitle("Simular o Solo").setItems(new String[]{"Começar no solo","Começar em voo"},(d,id)->startSim(id==1)).setNegativeButton("Cancelar",null).show();
    }
    void startSim(boolean flying){disconnect();demo=new Demo(flying);demo.step(now());page(0);}
    void connection(){
        heading(body,"Conexão");section(body,"Rádio SoloLink");report=text("",16,INK,false);pad(report,0,9);body.addView(report);
        airframe=text("",13,MUTED,false);body.addView(airframe);gap(body,14);
        body.addView(button(wifi==null?"Conectar ao rádio":"Desconectar",true,()->{if(wifi!=null){disconnect();screen();}else askLan();}));
        gap(body,5);body.addView(lineButton("Abrir Wi-Fi do Android",()->startActivity(new Intent(Settings.ACTION_WIFI_SETTINGS))));
        section(body,"Simulador");gap(body,8);body.addView(text("Treine uma decolagem ou comece com o Solo já em voo. O rádio fica desligado do app.",15,MUTED,false));
        gap(body,10);body.addView(button(demo==null?"Abrir simulador":"Encerrar simulação",false,()->{if(demo==null)chooseSim();else{demo=null;disconnect();screen();}}));
        section(body,"Aplicativo");body.addView(lineButton("Privacidade",()->{dialog=new AlertDialog.Builder(this).setTitle("Privacidade").setMessage("A posição, a bateria e o vídeo vêm do rádio pela rede local. O app usa esses dados na tela. Fotos e vídeos comandados pelo app ficam no cartão da GoPro. O app não salva voos ou mídia no celular, não usa a localização do telefone e não envia esses dados para servidores.").setPositiveButton("Fechar",null).show();}));
        rule(body);body.addView(lineButton("Sobre",this::about));
    }
    static final String REPO="https://github.com/wmarcelod/solo-estacao";
    String version(){
        try{PackageInfo p=getPackageManager().getPackageInfo(getPackageName(),0);long code=Build.VERSION.SDK_INT>=28?p.getLongVersionCode():p.versionCode;return p.versionName+" ("+code+")";}
        catch(PackageManager.NameNotFoundException e){return "?";}
    }
    void about(){
        dialog=new AlertDialog.Builder(this).setTitle("Solo Estação").setMessage("Versão "+version()+"\n\nCódigo aberto sob a licença MIT. O código, os problemas conhecidos e as contribuições ficam no GitHub:\n"+REPO)
            .setPositiveButton("Abrir no GitHub",(d,w)->{try{startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse(REPO)));}catch(ActivityNotFoundException e){Toast.makeText(this,REPO,Toast.LENGTH_LONG).show();}})
            .setNegativeButton("Fechar",null).show();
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
            if(link!=l){dismiss();clearHistory();}link=l;networkInfo=msg;
            if(rebuild)screen();else refresh();
        }));
        wifi.start();screen();
    }
    void disconnect(){
        WifiSession s=wifi;wifi=null;link=null;if(s!=null)s.close();
        if(showCamera)restoreRotation();showCamera=false;stopVideo();
        networkInfo=OFF;clearHistory();
    }
    void stopVideo(){if(viewer!=null){viewer.close();viewer=null;}}
    void enterViewer(){
        previousRotation=getRequestedOrientation();viewerFill=false;showCamera=true;screen();
        var config=getResources().getConfiguration();
        if(config.smallestScreenWidthDp<600 && config.orientation==android.content.res.Configuration.ORIENTATION_PORTRAIT)
            setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
    }
    void leaveViewer(){if(!showCamera)return;showCamera=false;restoreRotation();screen();}
    void restoreRotation(){if(getRequestedOrientation()!=previousRotation)setRequestedOrientation(previousRotation);}
    @Override public void onConfigurationChanged(android.content.res.Configuration config){
        super.onConfigurationChanged(config);
        if(viewer==null)screen();else{viewer.requestLayout();root.requestApplyInsets();}
    }
    // API 33+ uses the registered OnBackInvokedCallback. This override serves Android 8–12.
    @android.annotation.SuppressLint("GestureBackNavigation")
    @Override public void onBackPressed(){if(showCamera)leaveViewer();else super.onBackPressed();}
    void viewerBars(){
        if(Build.VERSION.SDK_INT>=33){
            if(showCamera && viewerBack==null){
                viewerBack=this::leaveViewer;
                getOnBackInvokedDispatcher().registerOnBackInvokedCallback(android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT,viewerBack);
            }else if(!showCamera && viewerBack!=null){getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(viewerBack);viewerBack=null;}
        }
        if(Build.VERSION.SDK_INT>=30){
            var ctl=getWindow().getInsetsController();if(ctl==null)return;
            if(showCamera){ctl.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);ctl.hide(WindowInsets.Type.systemBars());}
            else ctl.show(WindowInsets.Type.systemBars());
        }else if(showCamera)getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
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
    String distanceLabel(double m){return m>=1000?fmt("%.1f km",m/1000):fmt("%.0f m",m);}
    String fmt(String format,Object...args){return String.format(pt,format,args);}
    void refresh(){
        long t=now();if(demo!=null)demo.step(t);
        synchronized(guard()){
            Flight f=f();boolean live=f.linked(t);
            boolean pos=live && Flight.fresh(f.position,t,4000),pwr=live && Flight.fresh(f.power,t,6000),gps=live && Flight.fresh(f.gps,t,5000);
            if(viewer!=null && showCamera){viewer.refresh(f,t);return;}
            boolean active=live||demo!=null;
            if(tab==0 && panelActive!=active){screen();return;}
            String mark=demo!=null?"Simulador":live?"Conectado":wifi!=null?"Buscando rádio":"Sem conexão";
            badge.setText(mark);badge.setTextColor(demo!=null?GOLD:live?ACCENT:MUTED);
            if(lastSample<0 || t-lastSample>=1000){
                history[cursor]=pos?(float)f.alt:Float.NaN;cursor=(cursor+1)%history.length;lastSample=t;
                if(chart!=null)chart.invalidate();
            }
            if(hero!=null && panelActive && tab==0){
                cameraStatus(f.camera,t);
                hero.setText(Flight.modeName(f.mode));sub.setText(f.state>=5?"Alerta do piloto":f.armed?"Motores armados":"Motores desarmados");
                boolean valid=pos&&gps&&f.fix>=3&&Track.valid(f.lat,f.lon);
                if(plot!=null)plot.accept(f,valid);
                values[0].setText(pos?fmt("%.1f m",f.alt):"—");
                values[2].setText(pwr && f.battery>=0?fmt("%d%%",f.battery):"—");
                values[3].setText(valid&&f.track.home?distanceLabel(Track.distance(f.track.homeLat,f.track.homeLon,f.lat,f.lon)):"—");
                String gpsInfo=gps?(f.fix>=3?"GPS 3D":"Sem GPS 3D")+(f.sats<255?fmt(" · %d satélites",f.sats):""):"Sem leitura de GPS";
                long sec=f.armTime<0?-1:(t-f.armTime)/1000;
                String dur=sec<0?"—":fmt("%02d min %02d s",sec/60,sec%60);
                String speed=pos?fmt("%.1f m/s",f.speed):"—";
                String volts=pwr && !Double.isNaN(f.voltage)?fmt("%.1f V",f.voltage):"—";
                String hdop=gps&&f.hdopRaw>0&&f.hdopRaw<65535?fmt("%.2f",f.hdopRaw/100.):"—";
                String signal=wifi!=null && wifi.rssi!=Integer.MIN_VALUE?fmt("%d dBm",wifi.rssi):"—";
                detail.setText(gpsInfo+fmt("    HDOP %s",hdop)+"\nVelocidade "+speed+"    Bateria "+volts+"\nWi-Fi do rádio "+signal+"\nMotores armados há "+dur+
                    (demo==null?fmt("\nÚltima telemetria há %.1f s",(t-f.beat)/1000.):""));
            }
            String msg=link!=null || demo!=null?f.notice:networkInfo;
            if(feedback!=null)feedback.setText((Flight.fresh(f.statusTime,t,8000) && !f.status.isEmpty()?f.status+"\n":"")+msg);
            if(enable!=null){
                enable.setText(f.enabled?"Bloquear comandos":"Habilitar comandos");enable.setEnabled(live);enable.setAlpha(live?1f:.55f);
                for(var e:actions.entrySet()){boolean ok=f.blocked(e.getKey(),t)==null;e.getValue().setTextColor(ok?INK:MUTED);}
            }
            if(report!=null)report.setText(demo!=null?"Demonstração offline ativa.":networkInfo);
        if(airframe!=null)airframe.setText(pos?fmt("Posição  %.5f°, %.5f°",f.lat,f.lon):"Rádio 10.1.1.1   ·   UDP 14550");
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
            float px=0,py=0;boolean prev=false;paint.setColor(ACCENT);paint.setStrokeWidth(dp(2));
            for(int i=0;i<60;i++){float v=history[(cursor+i)%60];if(!Float.isFinite(v)){prev=false;continue;}
                float x=(w-2)*i/59f+1,y=h-dp(4)-(h-dp(8))*(v-lo)/(hi-lo);
                if(prev)c.drawLine(px,py,x,y,paint);else c.drawCircle(x,y,dp(2),paint);
                prev=true;px=x;py=y;}
        }
    }
}
