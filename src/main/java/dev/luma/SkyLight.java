package dev.luma;

import android.animation.ValueAnimator;
import android.graphics.*;
import android.view.View;
import android.view.animation.LinearInterpolator;

/** A short pass across the sky. The landscape underneath is never invalidated. */
@android.annotation.SuppressLint("ViewConstructor")
final class SkyLight extends View {
    private final Paint brush=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final ValueAnimator pass=ValueAnimator.ofFloat(0,1);
    private final int light;
    private float phase=1;
    SkyLight(Screen ui) {
        super(ui);
        light=ui.a.sun;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        pass.setInterpolator(new LinearInterpolator());
        pass.setDuration(1450);
        pass.addUpdateListener(v->{phase=(float)v.getAnimatedValue();invalidate();});
    }
    void play() {
        if (((Screen)getContext()).motion) {pass.cancel();pass.start();}
    }
    void stop() {pass.cancel();phase=1;invalidate();}
    @Override protected void onDetachedFromWindow() {stop();super.onDetachedFromWindow();}
    @Override protected void onDraw(Canvas c) {
        if (phase>=1) return;
        c.scale(getWidth()/400f,getHeight()/135f);
        float t=Math.min(1,phase*1.35f);
        float x=350-245*t,y=28+86*t;
        float brightness=(float)Math.sin(t*Math.PI);
        brush.setStrokeCap(Paint.Cap.ROUND);
        for (int i=0;i<12;i++) {
            brush.setColor(Look.alpha(light,(int)(brightness*(12-i)*17)));
            brush.setStrokeWidth(1.6f-i*.105f);
            c.drawLine(x+i*5,y-i*1.75f,x+i*5+5,y-i*1.75f-1.75f,brush);
        }
        brush.setColor(Look.alpha(-1,(int)(brightness*248)));
        c.drawCircle(x,y,1.6f,brush);
        for (int i=0;i<5;i++) {
            float flash=Math.max(0,1-Math.abs(phase-.19f-i*.155f)*5);
            float xx=84+i*57,yy=71+(i*37%48);
            brush.setColor(Look.alpha(light,(int)(190*flash)));
            brush.setStrokeWidth(.85f);
            c.drawLine(xx-3*flash,yy,xx+3*flash,yy,brush);
            c.drawLine(xx,yy-4*flash,xx,yy+4*flash,brush);
        }
    }
}
