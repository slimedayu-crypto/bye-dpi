package dev.luma;

import android.graphics.*;
import java.util.Random;
import static dev.luma.Look.*;
import static java.lang.Math.*;

/** Rasterized on the scene worker. No View or Context references. */
abstract class Illustration {
    final Look a;
    final boolean thumb;
    final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    final Path path=new Path();
    final Random rng=new Random();
    final Shader.TileMode clamp=Shader.TileMode.CLAMP;

    Illustration(Look look,boolean thumb) {a=look;this.thumb=thumb;}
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
    Canvas canvas;
    void paint(Canvas c) {
        canvas=c; rng.setSeed(736+a.art+(a.name.hashCode()&255));
        c.save();
        if (thumb) {
            float k=Math.max(c.getWidth()/400f,c.getHeight()/330f);
            c.translate((c.getWidth()-k*400)/2,(c.getHeight()-k*330)/2);
            c.scale(k,k);
        } else c.scale(c.getWidth()/400f,c.getHeight()/330f);
        band(0,214,a.sky,a.haze);
        rect(0,214,400,140,a.haze);
        stars(a.art==0?58:125);
        scene();
        if (!thumb) {
            band(0,96,alpha(mix(a.sky,a.ink,.62f),173),alpha(a.sky,0));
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
        for (int d=1;d>=-1;d-=2) {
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

    abstract void scene();
    void shape(int color,float... coords) {
        path.rewind();path.moveTo(coords[0],coords[1]);
        for (int i=2;i<coords.length;i+=2) path.lineTo(coords[i],coords[i+1]);
        path.close();fill(color);canvas.drawPath(path,p);
    }
    void oval(float x,float y,float w,float h,int color) {
        fill(color);canvas.drawOval(x-w,y-h,x+w,y+h,p);
    }
    void birds(float x,float y,int count,int color) {
        for (int i=0;i<count;i++) {
            float bx=x+noise(80),by=y+noise(26),s=1+noise(3);
            line(bx-s,by-1,bx,by+1,color,.9f);line(bx,by+1,bx+s,by-1,color,.9f);
        }
    }
    void ring(float x,float y,float r,int color,float width) {
        stroke(color,width);canvas.drawCircle(x,y,r,p);
    }
}
