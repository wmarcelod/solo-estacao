package org.soloestacao.app;

import android.content.Context;
import android.graphics.*;
import android.view.View;
import java.util.Locale;

/** North-up metric plot. No map provider, geographic tiles or handset location. */
final class TrackView extends View {
    final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    final Path path=new Path();
    final double[] ls=new double[Track.CAP],os=new double[Track.CAP];
    int n,heading=-1; boolean fix,home;
    double lat,lon,hl,ho;
    static final int BG=0xff1e2926, GRID=0xff35423d, TEXT=0xffe4ebe0, DIM=0xffbdc8be, YELLOW=0xffffc257;
    TrackView(Context c){super(c);setBackgroundColor(BG);}
    void accept(Flight f,boolean fresh){
        Track t=f.track;n=t.used;
        for(int i=0;i<n;i++){int id=t.i(i);ls[i]=t.lats[id];os[i]=t.lons[id];}
        fix=fresh && Track.valid(f.lat,f.lon);lat=f.lat;lon=f.lon;heading=fix?f.heading:-1;home=t.home;hl=t.homeLat;ho=t.homeLon;
        setContentDescription(fix?"Posição do Solo. Norte para cima. "+(home?"Origem informada pelo drone.":"Origem indisponível."):"Aguardando posição GPS");
        invalidate();
    }
    void line(Canvas c,float x,float y,float xx,float yy,int col,float sw){p.setColor(col);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(sw);c.drawLine(x,y,xx,yy,p);}
    void txt(Canvas c,String s,float x,float y,float t,int col,Paint.Align align){
        p.setColor(col);p.setTextAlign(align);p.setTypeface(Typeface.DEFAULT);p.setTextSize(t);p.setStyle(Paint.Style.FILL);c.drawText(s,x,y,p);
    }
    @Override protected void onDraw(Canvas c){
        float density=getResources().getDisplayMetrics().density;c.save();c.scale(density,density);
        float w=getWidth()/density,h=getHeight()/density;
        if(!fix){txt(c,"Aguardando posição GPS",w/2,h/2,15,TEXT,Paint.Align.CENTER);c.restore();return;}
        double a=home?hl:(n>0?ls[0]:lat),b=home?ho:(n>0?os[0]:lon);
        double x=Track.east(lat,lon,a,b),y=Track.north(lat,a);
        double minX=Math.min(0,x),maxX=Math.max(0,x),minY=Math.min(0,y),maxY=Math.max(0,y);
        for(int i=0;i<n;i++){double xx=Track.east(ls[i],os[i],a,b),yy=Track.north(ls[i],a);minX=Math.min(minX,xx);maxX=Math.max(maxX,xx);minY=Math.min(minY,yy);maxY=Math.max(maxY,yy);}
        float ppm=(float)Math.max(.00001,Math.min((w-104)/Math.max(36,maxX-minX),(h-86)/Math.max(30,maxY-minY)));
        float ox=w/2-(float)((minX+maxX)/2)*ppm,oy=h/2+(float)((minY+maxY)/2)*ppm;
        double raw=44/ppm,exp=Math.pow(10,Math.floor(Math.log10(raw))),norm=raw/exp;
        double metres=(norm<1.5?1:norm<3.5?2:norm<7.5?5:10)*exp;float cell=(float)(metres*ppm);
        for(float k=(ox%cell+cell)%cell;k<w;k+=cell)line(c,k,0,k,h,GRID,.7f);
        for(float k=(oy%cell+cell)%cell;k<h;k+=cell)line(c,0,k,w,k,GRID,.7f);
        float ax=ox+(float)x*ppm,ay=oy-(float)y*ppm;
        if(home){
            p.setPathEffect(new DashPathEffect(new float[]{3,5},0));line(c,ox,oy,ax,ay,DIM,1);p.setPathEffect(null);
            p.setStyle(Paint.Style.FILL);p.setColor(BG);c.drawCircle(ox,oy,9,p);p.setColor(TEXT);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.4f);c.drawCircle(ox,oy,9,p);
            txt(c,"H",ox,oy+3.5f,10,TEXT,Paint.Align.CENTER);
            if(Math.hypot(ox-ax,oy-ay)>34)txt(c,"Origem",ox,oy+23,11,TEXT,Paint.Align.CENTER);
        }
        path.reset();for(int i=0;i<n;i++){float xx=ox+(float)Track.east(ls[i],os[i],a,b)*ppm,yy=oy-(float)Track.north(ls[i],a)*ppm;if(i==0)path.moveTo(xx,yy);else path.lineTo(xx,yy);}
        p.setColor(0xff93c5ab);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2.4f);c.drawPath(path,p);
        c.save();c.translate(ax,ay);p.setStyle(Paint.Style.FILL);p.setColor(YELLOW);
        if(heading<0)c.drawCircle(0,0,5,p);else{c.rotate(heading);path.reset();path.moveTo(0,-12);path.lineTo(8,9);path.lineTo(0,5);path.lineTo(-8,9);path.close();c.drawPath(path,p);}
        c.restore();
        txt(c,"Posição local",12,21,13,TEXT,Paint.Align.LEFT);txt(c,"N",w-18,19,12,TEXT,Paint.Align.CENTER);
        line(c,w-18,36,w-18,24,TEXT,1);line(c,w-18,24,w-21,28,TEXT,1);line(c,w-18,24,w-15,28,TEXT,1);
        line(c,12,h-12,12+cell,h-12,TEXT,1);line(c,12,h-16,12,h-12,TEXT,1);line(c,12+cell,h-16,12+cell,h-12,TEXT,1);
        txt(c,String.format(Locale.ROOT,"%.0f m",metres),14+cell,h-9,11,DIM,Paint.Align.LEFT);
        txt(c,heading<0?"Sem rumo":String.format(Locale.ROOT,"%03d°",heading),w-12,h-10,13,TEXT,Paint.Align.RIGHT);c.restore();
    }
}