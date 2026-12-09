package org.soloestacao.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.View;

/** Synthetic reference chart shown only in the offline simulator. No camera or storage access. */
final class CameraChart extends View {
    private static final int[] BARS={0xffc1c4bd,0xffb9ad62,0xff7ba9a6,0xff769376,0xffa47f9f,0xffa67368,0xff687b9d};
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    CameraChart(Context c){super(c);setContentDescription("Mira de teste da câmera simulada");}
    @Override protected void onDraw(Canvas c){
        float w=getWidth(),h=getHeight(),d=getResources().getDisplayMetrics().density;
        c.drawColor(0xff202522);
        for(int i=0;i<BARS.length;i++){p.setColor(BARS[i]);c.drawRect(w*i/7,0,w*(i+1)/7,h*.66f,p);}
        for(int i=0;i<7;i++){int gray=30+i*32;p.setColor(Color.rgb(gray,gray,gray));c.drawRect(w*i/7,h*.66f,w*(i+1)/7,h*.77f,p);}
        p.setColor(0xfff2f4ed);p.setTextSize(14*d);c.drawText("Sinal de teste",12*d,h*.91f,p);
    }
}
