package dev.luma;

import android.content.Context;
import android.graphics.*;
import android.view.View;
import java.util.Random;
import static dev.luma.Look.*;
import static java.lang.Math.*;

/** The scene is a static display list. Only the separate connection control animates. */
// Constructed programmatically with a required theme.
@android.annotation.SuppressLint("ViewConstructor")
final class Scape extends View {
    final Look a;
    final boolean thumb;
    final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    final Path path=new Path();
    final Random rng=new Random();
    final Shader.TileMode clamp=Shader.TileMode.CLAMP;

    Scape(Context c,Look look,boolean thumb) {
        super(c); a=look; this.thumb=thumb;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
    void fill(int color) { p.setStyle(Paint.Style.FILL); p.setShader(null); p.setColor(color); }
    void stroke(int color,float w) { fill(color); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(w); }
    void rect(float x,float y,float w,float h,int col) { fill(col); canvas.drawRect(x,y,x+w,y+h,p); }
    void dot(float x,float y,float r,int col) { fill(col); canvas.drawCircle(x,y,r,p); }
    float noise(float f) { return rng.nextFloat()*f; }
    void line(float x,float y,float X,float Y,int col,float w) { stroke(col,w); canvas.drawLine(x,y,X,Y,p); }
    void glow(float x,float y,float r,int color) {
        fill(Color.WHITE); p.setShader(new RadialGradient(x,y,r,color,alpha(color,0),clamp));
        canvas.drawCircle(x,y,r,p);
    }
    void band(float y,float h,int top,int bottom) {
        fill(-1); p.setShader(new LinearGradient(0,y,0,y+h,top,bottom,clamp));
        canvas.drawRect(0,y,400,y+h,p);
    }
    private Canvas canvas;
    @Override public void onDraw(Canvas c) {
        canvas=c; rng.setSeed(736+a.art);
        c.save();
        if (thumb) {
            float k=Math.max(getWidth()/400f,getHeight()/330f);
            c.translate((getWidth()-k*400)/2,(getHeight()-k*330)/2);
            c.scale(k,k);
        } else c.scale(getWidth()/400f,getHeight()/330f);
        band(0,214,a.sky,a.haze);
        rect(0,214,400,140,a.haze);
        stars(a.art==0?58:125);
        switch (a.art) {
            case 0: summits(false); break;
            case 1: summits(true); break;
            case 2: saturn(); break;
            case 3: city(); break;
            case 4: dunes(); break;
            case 5: sound(); break;
            case 6: game(); break;
            case 7: flower(); break;
            case 8: atlas(); break;
            case 9: silk(); break;
            case 10: coast(); break;
            default: eclipse();
        }
        if (!thumb) {
            band(0,96,alpha(a.sky,145),alpha(a.sky,0));
            band(190,140,alpha(a.ink,0),a.ink);
            band(233,97,alpha(a.ink,0),alpha(a.ink,200));
        }
        c.restore();
        canvas=null;
    }

    void stars(int n) {
        for (int i=0;i<n;i++) {
            float x=noise(400),y=noise(164);
            int col=alpha(-1,70+(int)noise(155));
            if (i%23==0) {
                line(x-2,y,x+2,y,col,.6f); line(x,y-2,x,y+2,col,.6f);
            } else dot(x,y,.25f+noise(.65f),col);
        }
    }
    void pine(float x,float y,float h,int color) {
        path.reset(); path.moveTo(x,y-h);
        for (int d:new int[]{1,-1}) {
            path.moveTo(x,y-h);
            for (int k=2;k<=10;k++) {
                float w=d*(k+noise(3))*h*.013f;
                path.lineTo(x+w,y-h*(1-k/11f));
                path.lineTo(x+w*.46f,y-h*(1-k/11f)-h*.045f);
            }
            path.lineTo(x,y); path.close();
        }
        fill(color); canvas.drawPath(path,p);
    }
    void ridge(int color,float rough,float... points) {
        path.reset(); path.moveTo(-1,334);
        for (int i=0;i<points.length-1;i++) {
            float w=400f/(points.length-1);
            for (int k=0;k<w;k+=2) {
                float y=points[i]+(points[i+1]-points[i])*k/w;
                path.lineTo(w*i+k,y+noise(rough));
            }
        }
        path.lineTo(402,points[points.length-1]); path.lineTo(402,332); path.close();
        fill(color); canvas.drawPath(path,p);
    }

    void summits(boolean polar) {
        if (polar) {
            for (int i=0;i<400;i+=2) {
                float y=(float)(106+32*sin(i*.017)+10*sin(i*.036));
                fill(-1);
                p.setShader(new LinearGradient(i,y-94,i,y+16,
                        new int[]{alpha(a.sun,0),alpha(a.sun,40),alpha(a.sun,115+(int)noise(55)),alpha(a.sun,0)},
                        new float[]{0,.58f,.86f,1},clamp));
                canvas.drawRect(i,y-94,i+2.1f,y+16,p);
            }
        }
        float x=polar?276:238, y=polar?136:151;
        glow(x,y,132,alpha(a.sun,186)); dot(x,y,polar?20:42,a.sun);
        if (!polar) {
            for (int i=0;i<28;i++) {
                float xx=noise(460)-45,yy=114+noise(68);
                line(xx,yy,xx+noise(74),yy-noise(3),alpha(a.sun,(int)noise(100)),.25f+noise(1.4f));
            }
        }
        ridge(mix(a.ridge,a.haze,.46f),4,151,170,153,182,160,178,189,165,179,148,163,144,149);
        ridge(a.ridge,4,170,151,125,155,169,182,194,177,168,132,160,131,112);
        ridge(mix(a.ridge,a.ink,.37f),3,144,172,164,181,188,200,210,193,185,169,158);
        for (int i=0;i<220;i++) {
            float xx=noise(407),yy=218-abs(xx-210)*.232f;
            pine(xx,yy,5+noise(14),mix(a.ridge,a.ink,.65f));
        }
        ridge(mix(a.ridge,a.ink,.65f),2,169,187,197,207,218,208,193,183,168);
        band(216,114,mix(a.haze,a.sun,.24f),a.ink);
        for (int i=0;i<340;i++) {
            float xx=noise(400),yy=216+noise(109);
            line(xx,yy,xx+noise(22),yy,alpha(abs(xx-x)<noise(46)?a.sun:a.ridge,50+(int)noise(155)),.4f+noise(1.4f));
        }
        for (int d:new int[]{-1,1}) {
            canvas.save();
            if (d<0) { canvas.translate(400,0); canvas.scale(-1,1); }
            for (int j=0;j<2;j++) {
                int color=mix(a.ink,a.ridge,.2f-j*.19f);
                float w=161-j*44;
                for (float xx=0;xx<w;xx+=1.8f) {
                    float yy=214+xx*.14f+j*22;
                    // A tapered shoreline leaves the reflection visible in the centre.
                    float length=(w-xx)*.58f;
                    rect(xx,yy,3,length,color);
                    pine(xx,yy+3,(20+noise(74))*(1-xx/w)+6,color);
                }
            }
            canvas.restore();
        }
        if (!polar) for (int i=0;i<5;i++) {
            float bx=122+noise(45), by=120+noise(23), s=1+noise(2);
            line(bx-s,by-1,bx,by+1,a.ink,.95f); line(bx,by+1,bx+s,by-1,a.ink,.95f);
        }
    }
    void saturn() {
        band(0,330,a.sky,a.ink); stars(250);
        glow(212,161,174,alpha(a.haze,205));
        canvas.save(); canvas.translate(202,161); canvas.rotate(-22);
        for (int pass=0;pass<2;pass++) {
            for (int i=0;i<50;i++) {
                float r=114+i*1.28f;
                stroke(alpha(i%3==0?a.haze:a.sun,i>24&&i<30?12:40+(int)noise(150)),1f);
                canvas.drawArc(-r,-r*.23f,r,r*.23f,pass==0?180:0,180,false,p);
            }
            if (pass==0) {
                fill(-1); p.setShader(new RadialGradient(-33,-60,139,
                        new int[]{a.sun,a.haze,a.ridge,a.sky},new float[]{0,.35f,.68f,.97f},clamp));
                canvas.drawCircle(0,0,78,p);
                for (int i=0;i<30;i++) {
                    float yy=noise(135)-66, w=(float)sqrt(78*78-yy*yy);
                    line(-w,yy,w,yy,alpha(a.sun,25),noise(3));
                }
            }
        }
        canvas.restore();
        glow(328,95,22,alpha(a.sun,97)); dot(328,95,6,a.sun);
    }
    void city() {
        glow(209,150,126,alpha(a.sun,147)); dot(209,150,51,a.sun);
        for (int i=0;i<8;i++) rect(155,151+i*6,106,1+i*.46f,a.haze);
        for (int j=0;j<3;j++) {
            for (float x=-5;x<400;) {
                float w=10+noise(24), y=202+25*j-noise(42)-abs(200-x)*(.18f+noise(.4f));
                int col=mix(a.ridge,a.ink,j*.4f);
                rect(x,y,w,330-y,col);
                if (noise(1)<.25) line(x+5,y,x+5,y-24,col,1.5f);
                for (float xx=x+4;xx<x+w-2;xx+=4) for (float yy=y+5;yy<270;yy+=6)
                    if (noise(1)>.66) rect(xx,yy,2,3,alpha(noise(1)>.6?a.sun:a.haze,120+(int)noise(120)));
                line(x,y,x+w,y,a.sun,.7f);
                x+=w+noise(3);
            }
        }
        band(242,88,a.ridge,a.ink);
        for (int i=-14;i<=14;i++) line(200+i*5,242,200+i*42,330,a.haze,1);
        for (int j=0;j<9;j++) line(0,242+j*j,400,242+j*j,a.haze,.85f);
    }

    void dunes() {
        glow(147,147,125,alpha(a.sun,195)); dot(147,147,48,a.sun);
        for (int j=0;j<6;j++) {
            float y=160+j*24;
            path.reset(); path.moveTo(-5,345); path.lineTo(-5,y);
            path.cubicTo(158,y+81,246,y-105,405,y+14);
            path.lineTo(405,345); path.close();
            fill(-1);
            p.setShader(new LinearGradient(0,y-10,345,y+24,mix(a.ridge,a.ink,j*.18f),mix(a.sun,a.ridge,.36f+j*.12f),clamp));
            canvas.drawPath(path,p);
            stroke(alpha(a.sun,190),1); canvas.drawPath(path,p);
            canvas.translate(400,0); canvas.scale(-1,1);
        }
    }
    void sound() {
        band(0,330,a.sky,a.ink);
        glow(200,166,180,alpha(a.haze,130));
        for (int i=0;i<79;i++) {
            float x=i*5+5, h=4+(float)(pow(abs(sin(i*.122)),3)*(12+noise(78)));
            int col=mix(a.haze,a.sun,h/95f);
            rect(x,170-h,2.6f,h,col); rect(x,174,2.6f,h*.72f,alpha(col,119));
        }
        line(0,172,400,172,a.sun,1);
    }
    void game() {
        for (int y=0;y<110;y+=6) {
            float r=6*(int)(sqrt(55*55-(55-y)*(55-y))/6);
            rect(212-r,99+y,2*r,y>60?4:6,a.sun);
        }
        for (int j=0;j<3;j++) for (int x=0;x<400;x+=8) {
            float y=8*(int)(21+j*4+3*sin(x*.031+j)+noise(1.95f));
            rect(x,y,8,340-y,mix(a.ridge,a.ink,j*.45f));
        }
        for (int x:new int[]{23,72,302,360}) {
            float y=144+noise(62);
            for (int i=0;i<12;i++) {
                int n=i%4+i/3;
                rect(x-n*4,y+8*i,8+n*8,8,a.ink);
            }
            rect(x,y+96,8,78,a.ink);
        }
    }
    void flower() {
        canvas.save(); canvas.translate(204,172);
        for (int j=0;j<5;j++) {
            for (int i=0;i<16;i++) {
                fill(-1); p.setShader(new LinearGradient(-18,0,20,108,mix(a.ridge,a.ink,.42f),mix(a.haze,a.sun,j*.17f),clamp));
                path.reset(); path.moveTo(0,0); path.quadTo(-48,48,0,106); path.quadTo(45,48,0,0);
                canvas.drawPath(path,p); stroke(alpha(a.sun,115),1); canvas.drawPath(path,p);
                canvas.rotate(22.5f);
            }
            canvas.scale(.76f,.76f); canvas.rotate(11.25f);
        }
        canvas.restore(); glow(204,172,26,a.sun);
    }
    void atlas() {
        band(0,330,a.sky,a.ink);
        for (int i=0;i<38;i++) {
            path.reset();
            for (int n=0;n<=144;n++) {
                double t=n*PI/72, h=i*6+16+10*sin(t*3+i*.1)+sin(5*t+i*.18)*i*.65;
                float x=200+(float)(h*cos(t)*1.42), y=169+(float)(h*sin(t));
                if (n==0) path.moveTo(x,y); else path.lineTo(x,y);
            }
            stroke(alpha(a.sun,i%5==0?200:95),i%5==0?1.1f:.65f); canvas.drawPath(path,p);
        }
        dot(200,169,6,a.sun); glow(200,169,34,a.sun);
    }
    void silk() {
        band(0,330,a.sky,a.ink);
        for (int j=0;j<3;j++) for (int i=0;i<42;i++) {
            path.reset();
            for (int x=0;x<=400;x+=2) {
                float y=(float)(120+j*39+i*1.07+sin(x*.017+j*.85+i*.04)*38+cos(x*.021+j*.68-i*.045)*30);
                if (x==0) path.moveTo(x,y); else path.lineTo(x,y);
            }
            stroke(alpha(mix(a.haze,a.sun,i/42f),88+i*3),.86f); canvas.drawPath(path,p);
        }
    }
    void coast() {
        glow(106,159,110,a.sun); dot(106,159,35,a.sun);
        ridge(a.ridge,2,180,192,202,185,167,172,163,201,178);
        band(197,133,a.haze,a.ink);
        for (int i=0;i<260;i++) {
            float x=noise(400), y=198+noise(89);
            rect(x,y,noise(32),1,alpha(x<150?a.sun:a.ink,95));
        }
        ridge(a.ink,6,279,276,270,248,224,215,181,193,168);
        path.reset(); path.moveTo(283,107); path.lineTo(296,107); path.lineTo(303,201); path.lineTo(274,201);
        fill(a.ink); canvas.drawPath(path,p);
        rect(277,104,25,6,a.ink); rect(280,87,19,17,a.ink); rect(278,86,23,4,a.ink);
        rect(288,74,3,12,a.ink); rect(283,90,13,12,a.sun); glow(289,96,37,a.sun);
        path.reset(); path.moveTo(288,93); path.lineTo(-2,75); path.lineTo(0,137);
        fill(alpha(a.sun,56)); canvas.drawPath(path,p);
        for (int x=312;x<408;x+=8) pine(x,202,20+noise(65),a.ink);
    }
    void eclipse() {
        band(0,330,a.sky,a.ink); stars(210);
        glow(200,166,153,a.haze); glow(200,166,119,a.sun);
        for (int i=0;i<340;i++) {
            double t=i*.13;
            float x=(float)cos(t),y=(float)sin(t),r=81+noise(42);
            line(200+x*73,166+y*73,200+x*r,166+y*r,alpha(a.sun,(int)noise(74)),noise(2));
        }
        dot(200,166,79,a.sun); dot(201,165,77,a.ink);
        glow(146,224,35,a.sun); dot(146,224,3,-1);
    }
}
