package org.soloestacao.app;

import android.content.pm.ActivityInfo;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaPlayer;
import android.view.*;
import android.widget.*;

/** Camera-only flight view. Its video surface is independent of the capture controls. */
final class Viewfinder extends FrameLayout implements SurfaceHolder.Callback {
    static final int WHITE=0xfff7f9f8, FAINT=0xffc1cacb, RED=0xfffc675a, GOLD=0xffffcd73,
        BLACK=0xff101518, OVER=0xe3242b2e;
    final MainActivity a;
    interface LiveFeed {VideoFeed create(Surface s,java.util.function.Consumer<String> status);}
    final LiveFeed liveFeed;
    final boolean sim;
    final SurfaceView media;
    final Grid grid; final View veil;
    final LinearLayout top,stats,deck,problem;
    final TextView source,mode,battery,height,distance,speed,recordLabel,hint,alert,problemText;
    final Tool photo,record,gridButton,fit,rotate,position;
    boolean recording,hasPoint,homePoint;
    double east,north; int heading=-1;
    MediaPlayer player; VideoFeed feed; int generation;
    boolean closed,firstFrame;
    SurfaceHolder holder;
    String signal="",feedback="";long feedbackAt,observedStart=-1; boolean knownRecord,previousRec;
    Viewfinder(MainActivity activity){
        this(activity,(s,cb)->activity.wifi==null?null:activity.wifi.video(s,cb));
    }
    Viewfinder(MainActivity activity, LiveFeed liveFeed){
        super(activity);a=activity;this.liveFeed=liveFeed;sim=a.demo!=null;setBackgroundColor(0xff0c1011);
        media=new SurfaceView(a);addView(media,lp(1,1,Gravity.CENTER));media.getHolder().addCallback(this);
        veil=new View(a);veil.setBackgroundColor(BLACK);veil.setVisibility(GONE);addView(veil,lp(-1,-1,Gravity.CENTER));
        grid=new Grid();addView(grid,lp(1,1,Gravity.CENTER));grid.setVisibility(a.viewerGrid?VISIBLE:GONE);
        top=a.row();top.setBackgroundColor(0xcd181e20);addView(top,lp(-1,48,Gravity.TOP));
        Tool back=new Tool("back","Voltar ao painel",()->a.leaveViewer());top.addView(back,d(48),d(48));
        source=label(sim?"SIMULADOR":"SOLOLINK",13,true);source.setTextColor(sim?GOLD:WHITE);top.addView(source);
        mode=label("",14,true);mode.setSingleLine(true);mode.setEllipsize(android.text.TextUtils.TruncateAt.END);a.pad(mode,6,0);a.wide(top,mode);
        battery=label("",14,true);top.addView(battery);
        gridButton=new Tool("grid","Grade de terços",()->{a.viewerGrid=!a.viewerGrid;grid.setVisibility(a.viewerGrid?VISIBLE:GONE);updateGrid();});
        top.addView(gridButton,d(48),d(48));updateGrid();
        fit=new Tool("fit","Preencher tela com corte",()->{a.viewerFill=!a.viewerFill;lastW=0;requestLayout();updateFit();});
        top.addView(fit,d(48),d(48));updateFit();
        rotate=new Tool("rotate","Girar visor",()->a.setRequestedOrientation(getWidth()>getHeight()?ActivityInfo.SCREEN_ORIENTATION_PORTRAIT:ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE));
        top.addView(rotate,d(48),d(48));

        stats=a.row();stats.setBackground(a.shape(0xe51b2223,0,5));a.pad(stats,10,5);
        height=stat("Altura");distance=stat("Origem");speed=stat("Veloc.");
        addView(stats,lp(-2,-2,Gravity.BOTTOM|Gravity.LEFT));
        position=new Tool("position","Ver posição",()->a.leaveViewer());position.setBackground(a.touch(0xea1b2925,0xff6f7d76,4));
        addView(position,lp(88,58,Gravity.LEFT|Gravity.BOTTOM));

        deck=a.col();deck.setGravity(Gravity.CENTER);a.pad(deck,4,5);deck.setBackground(a.shape(0xe224292b,0,30));
        photo=new Tool("photo","Tirar foto",()->a.capture(GoPro.Action.PHOTO));deck.addView(photo,d(48),d(48));
        record=new Tool("record","Iniciar gravação",()->a.capture(currentRecordAction()));
        deck.addView(record,d(60),d(60));recordLabel=label("Gravar",12,true);recordLabel.setGravity(Gravity.CENTER);deck.addView(recordLabel);
        addView(deck,lp(-2,-2,Gravity.RIGHT|Gravity.CENTER_VERTICAL));
        hint=label("",13,true);hint.setBackground(a.shape(0xda171d1f,0,5));a.pad(hint,8,4);hint.setGravity(Gravity.CENTER);hint.setMaxLines(2);
        addView(hint,lp(-2,-2,Gravity.BOTTOM|Gravity.RIGHT));
        alert=label("",13,true);alert.setTextColor(GOLD);alert.setBackground(a.shape(0xed211e18,0,4));a.pad(alert,8,4);alert.setVisibility(GONE);
        addView(alert,lp(-2,-2,Gravity.TOP|Gravity.LEFT));
        problem=a.col();problem.setGravity(Gravity.CENTER);a.pad(problem,14,8);problem.setBackground(a.shape(0xf5192022,0,6));
        problemText=label("",15,true);problemText.setGravity(Gravity.CENTER);problem.addView(problemText);
        Button retry=a.button("Tentar novamente",false,this::restart);retry.setTextColor(WHITE);retry.setBackground(a.touch(0xff344045,0,3));problem.addView(retry);
        addView(problem,lp(-2,-2,Gravity.CENTER));problem.setVisibility(GONE);
        status(sim?"Clipe de treino":"Abrindo vídeo…");
    }
    GoPro.Action currentRecordAction(){return (GoPro.Action)record.getTag();}
    int d(float n){return a.dp(n);}
    LayoutParams lp(int w,int h,int g){return new LayoutParams(w<0?w:d(w),h<0?h:d(h),g);}
    TextView label(String s,int size,boolean bold){return a.text(s,size,WHITE,bold);}
    TextView stat(String s){
        LinearLayout group=a.col();a.pad(group,5,0);stats.addView(group);TextView l=label(s,11,false);l.setTextColor(FAINT);group.addView(l);
        TextView v=label("—",16,true);v.setFontFeatureSettings("tnum");group.addView(v);return v;
    }
    void updateGrid(){gridButton.setSelected(a.viewerGrid);gridButton.setContentDescription(a.viewerGrid?"Ocultar grade de terços":"Mostrar grade de terços");gridButton.invalidate();}
    void updateFit(){fit.setSelected(a.viewerFill);fit.setContentDescription(a.viewerFill?"Mostrar quadro inteiro":"Preencher tela com corte");fit.invalidate();}
    void place(View v,int w,int h,int g,int x,int y){
        LayoutParams p=lp(w,h,g);if((g&Gravity.HORIZONTAL_GRAVITY_MASK)==Gravity.RIGHT)p.rightMargin=d(x);else p.leftMargin=d(x);
        if((g&Gravity.VERTICAL_GRAVITY_MASK)==Gravity.BOTTOM)p.bottomMargin=d(y);else if((g&Gravity.VERTICAL_GRAVITY_MASK)==Gravity.TOP)p.topMargin=d(y);v.setLayoutParams(p);
    }
    int lastW,lastH;
    @Override protected void onMeasure(int ws,int hs){
        int w=MeasureSpec.getSize(ws),h=MeasureSpec.getSize(hs);
        if(w>0 && h>0 && (w!=lastW || h!=lastH)){
            lastW=w;lastH=h;boolean wide=w>h;
            // The entire 16:9 camera frame stays visible. Controls occupy the letterbox in portrait.
            int vw=a.viewerFill?Math.max(w,(h*16+8)/9):Math.min(w,h*16/9),vh=(vw*9+8)/16;
            media.setLayoutParams(new LayoutParams(vw,vh,Gravity.CENTER));grid.setLayoutParams(new LayoutParams(vw,vh,Gravity.CENTER));
            int left=wide?14:8;
            place(position,wide?88:72,wide?55:50,Gravity.BOTTOM|Gravity.LEFT,left,wide?10:14);
            place(stats,-2,-2,Gravity.BOTTOM|Gravity.LEFT,wide?110:88,wide?10:14);
            deck.setOrientation(wide?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);
            if(wide)place(deck,-2,-2,Gravity.RIGHT|Gravity.CENTER_VERTICAL,12,0);
            else place(deck,-2,-2,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL,0,Math.max(78,(int)((h-vh)*.19/getResources().getDisplayMetrics().density)));
            if(wide)place(hint,-2,-2,Gravity.BOTTOM|Gravity.RIGHT,12,12);
            else place(hint,-2,-2,Gravity.TOP|Gravity.CENTER_HORIZONTAL,0,58);
            hint.setMaxWidth(wide?Math.max(d(95),w-d(315)):w-d(20));
            place(alert,-2,-2,Gravity.TOP|Gravity.LEFT,10,wide?54:95);alert.setMaxWidth(w-d(86));
            problem.setLayoutParams(lp(Math.min(219,Math.max(120,(int)(w/getResources().getDisplayMetrics().density)-145)),-2,Gravity.CENTER));
        }
        super.onMeasure(ws,hs);
    }
    void status(String s){
        signal=s;boolean bad=s.startsWith("Sem vídeo")||s.startsWith("Imagem interrompida")||s.startsWith("Vídeo indisponível")||s.equals("Falha no clipe");
        boolean waiting=s.startsWith("Abrindo")||s.startsWith("Aguardando");
        problem.setVisibility(bad?VISIBLE:GONE);
        if(bad){problemText.setText(s.startsWith("Imagem interrompida")?"Imagem interrompida":sim?"Clipe indisponível":"Sem imagem da GoPro");}
        // Never present the last decoded frame as live after a timeout.
        veil.setVisibility(bad?VISIBLE:GONE);
        if(waiting || bad)firstFrame=false;
        hint.setText(s);
    }
    void refresh(Flight f,long t){
        boolean live=f.linked(t),pos=live&&Flight.fresh(f.position,t,4000),pwr=live&&Flight.fresh(f.power,t,6000),
            gps=live&&Flight.fresh(f.gps,t,5000)&&f.fix>=3;
        mode.setText(live?Flight.modeName(f.mode):"Sem telemetria");battery.setText(pwr && f.battery>=0?a.fmt("%d%%",f.battery):"—");
        battery.setContentDescription("Bateria "+battery.getText());height.setText(pos?a.fmt("%.1f m",f.alt):"—");speed.setText(pos?a.fmt("%.1f m/s",f.speed):"—");
        hasPoint=pos&&gps&&Track.valid(f.lat,f.lon);homePoint=hasPoint&&f.track.home;heading=hasPoint?f.heading:-1;
        if(homePoint){east=Track.east(f.lat,f.lon,f.track.homeLat,f.track.homeLon);north=Track.north(f.lat,f.track.homeLat);}
        distance.setText(homePoint?a.distanceLabel(Track.distance(f.track.homeLat,f.track.homeLon,f.lat,f.lon)):"—");position.invalidate();
        GoPro c=f.camera;boolean connected=live&&c.available(t);recording=connected&&c.recording&&c.mode==GoPro.VIDEO;
        if(!connected){knownRecord=false;observedStart=-1;}else{
            if(knownRecord && recording && !previousRec)observedStart=t;
            if(!recording)observedStart=-1;knownRecord=true;previousRec=recording;
        }
        GoPro.Action action=recording?GoPro.Action.STOP:GoPro.Action.START;record.setTag(action);
        record.setContentDescription(recording?"Parar gravação":"Iniciar gravação");recordLabel.setText(recording?"Parar":"Gravar");
        enabled(photo,connected&&c.can(GoPro.Action.PHOTO,t));enabled(record,connected&&c.can(action,t));record.invalidate();
        if(!feedback.equals(c.notice)){feedback=c.notice;feedbackAt=t;}
        String src=sim?"Clipe de treino":signal;
        if(recording && (firstFrame || sim))src=observedStart>=0?a.fmt("REC  %02d:%02d",(t-observedStart)/60000,(t-observedStart)/1000%60):"REC  •  Gravando";
        if(!c.notice.isEmpty() && t-feedbackAt<2100 && (!recording || c.notice.contains("recusou")) && (sim||firstFrame))src=c.notice;
        if(!sim && !connected && firstFrame)src="Vídeo ao vivo · Sem sinal do gimbal";
        if(a.viewerFill)src+=" · Com corte";
        if(!src.contentEquals(hint.getText()))hint.setText(src);
        hint.setTextColor(recording?0xffffb7af:WHITE);
        String warning=!live?"Telemetria interrompida":f.state>=5?"Alerta do piloto automático":Flight.fresh(f.statusTime,t,8000)?f.status:"";
        alert.setText(warning);alert.setVisibility(warning.isEmpty()?GONE:VISIBLE);
    }
    void enabled(View b,boolean v){b.setEnabled(v);b.setAlpha(v?1f:.42f);}
    void restart(){if(holder!=null && !closed){stop();open();}}
    void open(){
        if(closed||holder==null||!holder.getSurface().isValid())return;
        final int id=++generation;
        if(sim){
            try{MediaPlayer m=MediaPlayer.create(a,R.raw.coast_demo);if(m==null)throw new IllegalStateException();
                player=m;m.setDisplay(holder);m.setVolume(0,0);m.setLooping(true);
                m.setOnInfoListener((mp,what,extra)->{if(id==generation && what==MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START){firstFrame=true;status("Clipe de treino");}return false;});
                m.setOnErrorListener((mp,w,e)->{if(id==generation)status("Falha no clipe");return true;});m.start();
            }catch(RuntimeException e){status("Falha no clipe");}
        }else{
            status("Abrindo vídeo…");
            feed=liveFeed.create(holder.getSurface(),s->a.runOnUiThread(()->{if(id==generation&&!closed){if(s.equals("Vídeo ao vivo"))firstFrame=true;status(s);}}));
            if(feed==null)status("Vídeo indisponível. Confira o rádio.");else new Thread(feed,"solo-video").start();
        }
    }
    void stop(){generation++;if(feed!=null){feed.close();feed=null;}if(player!=null){player.release();player=null;}firstFrame=false;}
    void close(){closed=true;stop();}
    public void surfaceCreated(SurfaceHolder h){holder=h;open();}
    public void surfaceChanged(SurfaceHolder h,int format,int w,int hgt){}
    public void surfaceDestroyed(SurfaceHolder h){stop();holder=null;}

    final class Grid extends View{
        final Paint p=new Paint();Grid(){super(a);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
        protected void onDraw(Canvas c){float w=getWidth(),h=getHeight();for(int i=1;i<=2;i++){
            p.setColor(0x66000000);p.setStrokeWidth(d(2));c.drawLine(w*i/3,0,w*i/3,h,p);c.drawLine(0,h*i/3,w,h*i/3,p);
            p.setColor(0x99ffffff);p.setStrokeWidth(d(1));c.drawLine(w*i/3,0,w*i/3,h,p);c.drawLine(0,h*i/3,w,h*i/3,p);}}
    }
    final class Tool extends Button{
        final String type;final Paint p=new Paint(1);final Path path=new Path();
        Tool(String type,String desc,Runnable click){super(a);this.type=type;setContentDescription(desc);setTooltipText(desc);setStateListAnimator(null);
            setPadding(0,0,0,0);setMinWidth(0);setMinimumWidth(0);setMinHeight(0);setMinimumHeight(0);setBackground(a.touch(0,0,24));setOnClickListener(v->click.run());}
        void stroke(int c,float w){p.setColor(c);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(w);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);}
        void fill(int c){p.setColor(c);p.setStyle(Paint.Style.FILL);}
        void line(Canvas c,float x,float y,float X,float Y){c.drawLine(x,y,X,Y,p);}
        protected void onDraw(Canvas c){float ds=getResources().getDisplayMetrics().density;c.save();c.translate(getWidth()/2f,getHeight()/2f);c.scale(ds,ds);
            stroke(WHITE,1.8f);
            switch(type){
                case "back"->{line(c,-8,0,7,0);line(c,-8,0,-1,-7);line(c,-8,0,-1,7);}
                case "grid"->{stroke(isSelected()?GOLD:WHITE,1.5f);for(int i=-4;i<=4;i+=8){line(c,i,-9,i,9);line(c,-9,i,9,i);}}
                case "fit"->{stroke(isSelected()?GOLD:WHITE,1.8f);
                    for(int x=-1;x<=1;x+=2)for(int y=-1;y<=1;y+=2){line(c,x*9,y*8,x*4,y*8);line(c,x*9,y*8,x*9,y*3);}}
                case "rotate"->{c.save();c.rotate(-27);c.drawRoundRect(-6,-9,6,9,1.8f,1.8f,p);c.restore();c.drawArc(-13,-12,13,12,-54,62,false,p);line(c,13,2,10,0);}
                case "photo"->{c.drawRoundRect(-11,-6,11,8,2,2,p);line(c,-5,-6,-3,-9);line(c,-3,-9,3,-9);line(c,3,-9,5,-6);c.drawCircle(0,1,4,p);}
                case "record"->{stroke(WHITE,2);c.drawCircle(0,0,24,p);fill(RED);if(recording)c.drawRoundRect(-9,-9,9,9,2,2,p);else c.drawCircle(0,0,18,p);}
                case "position"->{float w=getWidth()/ds,h=getHeight()/ds;c.clipRect(-w/2+2,-h/2+2,w/2-2,h/2-2);
                    stroke(0xff35483e,.8f);for(int i=-48;i<48;i+=12){line(c,i,-h/2,i,h/2);line(c,-w/2,i,w/2,i);}
                    if(hasPoint){float cx=homePoint?(float)(13*east/Math.max(1,Math.hypot(east,north))):0,cy=homePoint?(float)(-9*north/Math.max(1,Math.hypot(east,north))):0;
                        if(homePoint){stroke(WHITE,1);c.drawCircle(-cx,-cy-5,2.8f,p);line(c,-cx,-cy-5,cx,cy-5);}
                        c.save();c.translate(cx,cy-5);fill(GOLD);if(heading>=0){c.rotate(heading);path.reset();path.moveTo(0,-6);path.lineTo(4,5);path.lineTo(0,3);path.lineTo(-4,5);path.close();c.drawPath(path,p);}else c.drawCircle(0,0,3,p);c.restore();}
                    fill(0xec19241e);c.drawRect(-w/2,h/2-17,w/2,h/2,p);fill(WHITE);p.setTextSize(11);p.setTextAlign(Paint.Align.CENTER);c.drawText("Posição",0,h/2-5,p);}
            }c.restore();}
    }
}
