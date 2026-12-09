package org.soloestacao.app;

import android.content.Context;
import android.graphics.*;
import android.view.View;
import java.util.Locale;

/** Top view of the aircraft. On a live link the scale is north-up and the airframe rotates. */
final class FlightDial extends View {
    static final int BLACK=0xff202725, INK=0xfff4f4ea, SECOND=0xffb7c2b8, LINE=0xff56635c, NEEDLE=0xffffbf4c;
    final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    int heading=-1; boolean waiting=true;
    FlightDial(Context c){super(c);setBackgroundColor(BLACK);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);}
    void state(boolean offline,int degrees){
        if(offline==waiting && heading==degrees && getContentDescription()!=null)return;
        waiting=offline;heading=degrees;
        setContentDescription(offline?"Vista superior do quadricóptero":degrees<0?"Rumo indisponível":"Rumo do drone, "+degrees+" graus");
        invalidate();
    }
    void stroke(Canvas c,int col,float x,float y,float a,float b,float size){
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(size);p.setColor(col);p.setStrokeCap(Paint.Cap.ROUND);c.drawLine(x,y,a,b,p);
    }
    void label(Canvas c,String s,float x,float y,float size,int color,boolean medium){
        p.setStyle(Paint.Style.FILL);p.setColor(color);p.setTextSize(size);p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(Typeface.create(medium?"sans-serif-medium":"sans-serif",Typeface.NORMAL));c.drawText(s,x,y,p);
    }
    void poly(Canvas c,int color,float...xy){
        Path path=new Path();path.moveTo(xy[0],xy[1]);for(int i=2;i<xy.length;i+=2)path.lineTo(xy[i],xy[i+1]);path.close();p.setColor(color);p.setStyle(Paint.Style.FILL);c.drawPath(path,p);
    }
    void aircraft(Canvas c){
        // Chassis, booms, motor hubs and paired propeller blades share the same coordinate system.
        for(int sx:new int[]{-1,1})for(int sy:new int[]{-1,1}){
            c.save();c.scale(sx,sy);
            poly(c,0xff8e9b95,8,10,45,34,48,40,42,42,10,24);
            stroke(c,0xffd8dfd8,12,15,44,37,1);
            c.translate(47,39);c.rotate(sx==sy?22:-32);
            poly(c,0xffc9d1ca,-1,-2,7,-5,29,-7,33,-5,18,1,3,3);
            c.rotate(180);poly(c,0xffc9d1ca,-1,-2,7,-5,29,-7,33,-5,18,1,3,3);
            p.setColor(BLACK);c.drawCircle(0,0,4,p);p.setColor(INK);c.drawCircle(0,0,2,p);c.restore();
        }
        poly(c,0xffb8c5bd,-12,-32,12,-32,20,-22,19,17,12,30,-12,30,-19,17,-20,-22);
        poly(c,0xff34413c,-11,-27,11,-27,15,-20,13,13,9,23,-9,23,-13,13,-15,-20);
        stroke(c,NEEDLE,-8,-25,8,-25,2.8f);
        stroke(c,0xff69786e,-8,18,8,18,1.3f);
    }
    @Override protected void onDraw(Canvas c){
        float w=getWidth(),h=getHeight();
        if(waiting){
            float k=Math.min(w/260,h/140);c.save();c.translate(w/2,h*.50f);c.scale(k,k);
            for(int s:new int[]{-1,1}){stroke(c,LINE,84*s,0,102*s,0,.8f);stroke(c,LINE,0,56*s,0,61*s,.8f);}
            aircraft(c);c.restore();return;
        }
        float side=Math.min(w*.57f,h*1.18f),k=side/190f;
        float cx=w*.31f,cy=h*.5f;c.save();c.translate(cx,cy);c.scale(k,k);
        p.setColor(LINE);p.setStrokeWidth(.8f);p.setStyle(Paint.Style.STROKE);c.drawCircle(0,0,67,p);
        for(int deg=0;deg<360;deg+=5){
            c.save();c.rotate(deg);boolean big=deg%30==0;
            stroke(c,big?SECOND:LINE,0,-67,0,big?-60:-64,big?1.3f:.8f);c.restore();
        }
        label(c,"N",0,-73,10,NEEDLE,true);label(c,"S",0,82,10,SECOND,false);
        label(c,"L",77,3,10,SECOND,false);label(c,"O",-77,3,10,SECOND,false);
        if(heading>=0){c.save();c.rotate(heading);poly(c,NEEDLE,0,-59,-3,-52,3,-52);
            c.scale(.49f,.49f);aircraft(c);c.restore();}
        c.restore();
        float x=w*.75f,scale=Math.min(h/150f,w/360f);
        label(c,"Rumo",x,cy-20*scale,13*scale,SECOND,false);
        String val=heading<0?"—":String.format(Locale.ROOT,"%03d°",heading);
        label(c,val,x,cy+15*scale,35*scale,INK,true);
        String[] names={"Norte","Nordeste","Leste","Sudeste","Sul","Sudoeste","Oeste","Noroeste"};
        label(c,heading<0?"Sem leitura":names[((heading+22)/45)%8],x,cy+38*scale,12*scale,SECOND,false);
    }
}