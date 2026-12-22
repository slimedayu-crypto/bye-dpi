package dev.luma;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.os.*;
import android.view.View;
import android.widget.Button;

import static dev.luma.Look.*;

// Constructed programmatically with a required symbol and color.
@android.annotation.SuppressLint("ViewConstructor")
class Glyph extends View {
    enum I { HOME, APPS, TEST, SETTINGS, PALETTE, BACK, NEXT, SHIELD, PROXY, CHECK, COPY, PLUS, CLOSE, DOCUMENT, TUNE, SPEED, POWER, BRAND, DOWN, UP, WIFI, SEARCH, FLOW }
    final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    final Path path=new Path();
    final I icon;
    private int color;
    void tint(int value) {if (color!=value) {color=value;invalidate();}}
    Glyph(Context c,I i,int color) {
        super(c); icon=i; this.color=color;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
    void circle(float x,float y,float r) { canvas.drawCircle(x,y,r,p); }
    void line(float... v) {
        path.reset(); path.moveTo(v[0],v[1]);
        for (int i=2;i<v.length;i+=2) path.lineTo(v[i],v[i+1]);
        canvas.drawPath(path,p);
    }
    void arc(float x,float y,float r,float start,float sweep) { canvas.drawArc(x-r,y-r,x+r,y+r,start,sweep,false,p); }
    void box(int x,int y,int w,int h,int r) { canvas.drawRoundRect(x,y,x+w,y+h,r,r,p); }
    Canvas canvas;
    @Override public void onDraw(Canvas c) {
        canvas=c;
        c.scale(getWidth()/24f,getHeight()/24f);
        p.setColor(color); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.8f);
        p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND);
        switch (icon) {
            case HOME: line(3,10,12,3,21,10,21,20,15,20,15,14,9,14,9,20,3,20,3,10); break;
            case APPS: for (int i=0;i<4;i++) box(3+i%2*10,3+i/2*10,7,7,2); break;
            case TEST: line(2,13,6,13,9,5,14,20,17,11,19,13,22,13); break;
            case SETTINGS:
                for (int i=0;i<8;i++) { line(12,2,12,4); c.rotate(45,12,12); }
                circle(12,12,8); circle(12,12,3); break;
            case PALETTE:
                path.reset(); path.moveTo(15,21); path.cubicTo(1,24,-3,3,12,3);
                path.cubicTo(24,3,24,17,18,15); path.cubicTo(11,13,20,20,15,21);
                c.drawPath(path,p);
                p.setStyle(Paint.Style.FILL); circle(7,14,1.35f); circle(7.5f,9,1.35f); circle(12,6.9f,1.35f); circle(16.7f,9,1.35f);
                break;
            case BACK: line(11,5,4,12,11,19); line(4,12,21,12); break;
            case NEXT: line(9,6,15,12,9,18);break;
            case SHIELD: path.reset(); path.moveTo(12,2); path.lineTo(20,5);
                path.cubicTo(21,14,18,19,12,22); path.cubicTo(6,19,3,14,4,5); path.close(); c.drawPath(path,p);
                line(9,12,11,14,15,10); break;
            case PROXY: line(8,12,16,12);circle(5,12,3);circle(19,12,3);break;
            case CHECK: line(4,13,10,18,20,6);break;
            case COPY: box(8,8,12,13,3); line(4,16,4,3,15,3); break;
            case PLUS: line(4,12,20,12); line(12,4,12,20); break;
            case CLOSE: line(5,5,19,19);line(19,5,5,19); break;
            case DOCUMENT: box(4,2,16,20,3);line(8,8,16,8);line(8,12,16,12);line(8,16,13,16);break;
            case TUNE: line(3,7,6,7);circle(9,7,3);line(12,7,21,7);line(3,17,12,17);circle(15,17,3);line(18,17,21,17);break;
            case SPEED: arc(12,14,9,153,234);line(12,14,17,10);circle(12,14,1);break;
            case POWER: arc(12,13,8,217,106);line(12,2,12,12);break;
            case BRAND:
                p.setStyle(Paint.Style.FILL); path.reset();path.moveTo(1,20);path.lineTo(10,4);
                path.quadTo(12,0,14,4);path.lineTo(23,20);path.quadTo(12,10,1,20); c.drawPath(path,p);
                path.reset();path.moveTo(5,22);path.quadTo(12,15,19,22);c.drawPath(path,p);break;
            case DOWN: line(12,3,12,21);line(5,14,12,21,19,14);break;
            case UP: line(12,3,12,21);line(5,10,12,3,19,10);break;
            case WIFI: for(int i=0;i<3;i++) arc(12,19,4+i*5,225,90);circle(12,19,.65f);break;
            case SEARCH: circle(10,10,7);line(15,15,21,21);break;
            case FLOW: for(int j=0;j<3;j++){path.reset(); path.moveTo(3,8+j*5);path.cubicTo(8,1+j*5,15,11+j*5,21,5+j*5);c.drawPath(path,p);}break;
        }
        canvas=null;
    }

    @android.annotation.SuppressLint("ViewConstructor")
    static final class Power extends View {
        private boolean running, pending;
        final int tint,ink;
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final ValueAnimator transition=new ValueAnimator();
        private final Shader halo;
        private float state;
        Power(Screen c,Look look) {
            super(c);
            tint=look.light?look.sun:look.accent;
            ink=Color.luminance(tint)>.3f?look.ink:-1;
            halo=new RadialGradient(50,50,50,new int[]{tint,alpha(tint,152),alpha(tint,0)},
                    new float[]{0,.57f,1},Shader.TileMode.CLAMP);
            transition.setDuration(410);
            transition.setInterpolator(Motion.EASE);
            transition.addUpdateListener(v->{state=(float)v.getAnimatedValue();invalidate();});
            setFocusable(true);
            if (c.motion) setOnTouchListener(Motion.PRESS);
        }
        void bind(boolean on,boolean busy,boolean animate) {
            pending=busy;
            setEnabled(!busy);
            setContentDescription(busy?"Подождите":on?"Отключить":"Подключить");
            if (on!=running || !animate) {
                transition.cancel();
                if (animate) {transition.setFloatValues(state,on?1:0);transition.start();}
                else state=on?1:0;
            }
            running=on;invalidate();
        }
        @Override public CharSequence getAccessibilityClassName() { return Button.class.getName(); }
        @Override protected void onDetachedFromWindow() {
            transition.cancel();state=running?1:0;
            super.onDetachedFromWindow();
        }
        @Override public void onDraw(Canvas c) {
            c.scale(getWidth()/100f,getHeight()/100f);
            boolean spin=pending && ((Screen)getContext()).motion && isShown() && getWindowVisibility()==VISIBLE;
            float angle=spin?(SystemClock.uptimeMillis()%960L)*.375f:-90;
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(halo);
            paint.setAlpha(42+(int)(213*state));c.drawCircle(50,50,50,paint);
            paint.setShader(null);
            paint.setColor(alpha(tint,16+(int)(30*state)));c.drawCircle(50,50,44,paint);
            paint.setStyle(Paint.Style.STROKE);paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeWidth(1f);paint.setColor(alpha(tint,125));c.drawCircle(50,50,44,paint);
            paint.setColor(tint);paint.setStrokeWidth(2.25f);
            c.drawArc(6,6,94,94,angle,pending?105:state*360,false,paint);
            paint.setStyle(Paint.Style.FILL);
            int glass=0xff192439;
            paint.setColor(alpha(mix(glass,tint,state),174+(int)(81*state)));
            c.drawCircle(50,50,36-2*state,paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(alpha(tint,175));paint.setStrokeWidth(1.25f);
            c.drawCircle(50,50,36-2*state,paint);
            paint.setColor(mix(tint,ink,state));paint.setStrokeWidth(3.2f);
            c.drawArc(36,37,64,65,-53,286,false,paint);c.drawLine(50,33,50,49,paint);
            if (spin) postInvalidateOnAnimation();
        }
    }
}
