package dev.luma;

import android.graphics.*;
import static dev.luma.Look.alpha;
import static java.lang.Math.*;

/** Positions are in the same 400 x 330 coordinate space as the cached landscape.
 * Time is in seconds, so the motion does not depend on a device's refresh rate. */
final class LivingScene {
    private final Look a;
    private final Landscape landscape;
    private final Vista vista;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RadialGradient halo;

    LivingScene(Look look) {
        a=look;
        landscape=a.art==3 || a.art==10?new Landscape(look,false):null;
        vista=a.art==13?new Vista(look,false):null;
        halo=new RadialGradient(0,0,1,alpha(a.sun,184),alpha(a.sun,0),Shader.TileMode.CLAMP);
    }
    private static float sinf(double x) {return (float)sin(x);}
    private static float cosf(double x) {return (float)cos(x);}
    private static float cycle(float x) {return x-(float)floor(x);}
    private static int fade(float u,int peak) {return (int)(min(1,min(u,1-u)*5)*peak);}
    private void glow(Canvas c,float x,float y,float r) {
        c.save();c.translate(x,y);c.scale(r,r);
        p.setColor(-1);p.setShader(halo);c.drawCircle(0,0,1,p);p.setShader(null);
        c.restore();
    }
    private void light(Canvas c,float x,float y,float size) {
        glow(c,x,y,size*4.8f);
        p.setColor(a.sun);c.drawCircle(x,y,size,p);
    }
    private void sparkle(Canvas c,float x,float y,float r) {
        glow(c,x,y,r*2);
        p.setColor(-1);p.setStrokeWidth(.82f);
        c.drawLine(x-r,y,x+r,y,p);c.drawLine(x,y-r,x,y+r,p);
    }
    private void stars(Canvas c,float t) {
        for (int i=0;i<11;i++) {
            float r=sinf(t*1.42+i*4.6);
            if (r>.1f) sparkle(c,25+i*113%350,55+i*41%83,r*3.5f);
        }
    }
    private void ripples(Canvas c,float t,float x,float y) {
        for (int i=0;i<16;i++) {
            float u=cycle(t*.32f+i*.618f);
            float xx=x-36+(i*29%64)+5*sinf(t*1.7+i),yy=y+u*27;
            p.setColor(alpha(a.sun,fade(u,203)));
            c.drawRect(xx,yy,xx+6+u*14,yy+.9f,p);
        }
    }
    private void rain(Canvas c,float t) {
        p.setStrokeWidth(.8f);
        for (int i=0;i<37;i++) {
            float u=cycle(i*.38f+t*(.52f+i%5*.061f));
            float x=i*131%485-u*87,y=42+u*198;
            p.setColor(alpha(a.sun,fade(u,131)));
            c.drawLine(x,y,x-5,y+11,p);
        }
    }
    private void petals(Canvas c,float t,boolean leaves) {
        for (int i=0;i<18;i++) {
            float u=cycle(i*.537f+t*(.091f+i%4*.014f));
            float x=(i*117%420)-38+u*78+sinf(t*1.71+i)*17;
            float y=44+u*198+5*sinf(t+i);
            float r=2.3f+i%4*.65f;
            p.setColor(alpha(i%3==0?a.ridge:leaves?a.sun:0xffffddd9,fade(u,229)));
            c.save();c.translate(x,y);c.rotate(59*sinf(i+t*1.4));
            float h=r*(.18f+.38f*abs(sinf(i+t*2)));
            c.drawOval(-r,-h,r,h,p);
            c.restore();
        }
    }
    private void bubbles(Canvas c,float t) {
        p.setStrokeWidth(.76f);
        for(int i=0;i<21;i++) {
            float u=cycle(i*.618f+t*(.108f+i%4*.025f));
            float x=21+i*79%358+8*sinf(i+t*1.8),y=234-u*192;
            float r=(1.6f+i%4*.6f)*(.6f+.7f*u);
            p.setColor(alpha(-1,fade(u,168)));
            p.setStyle(Paint.Style.STROKE);c.drawCircle(x,y,r,p);
            p.setStyle(Paint.Style.FILL);c.drawCircle(x-r*.39f,y-r*.42f,r*.22f,p);
        }
    }
    private void wind(Canvas c,float t) {
        for (int i=0;i<21;i++) {
            float u=cycle(i*.61f+t*(.063f+.013f*(i%5)));
            float x=432*u-32,y=80+i*53%119+sinf(i+t)*4;
            p.setColor(alpha(a.sun,fade(u,i%2==0?133:75)));
            c.drawRect(x,y,x+6+i%5*4,y+.9f,p);
        }
    }
    private void flock(Canvas c,float t) {
        p.setColor(alpha(a.ink,213));p.setStrokeWidth(1.25f);
        for (int i=0;i<5;i++) {
            float x=(t*21+116)%500-74-abs(i-2)*14;
            float y=101+8*(i-2)+sinf(t*1.3+i)*4+9*sinf(t*.48);
            float wing=3*sinf(t*5+i*.8)-1;
            c.drawLine(x-4,y+wing,x,y,p);c.drawLine(x,y,x+4,y+wing,p);
        }
    }
    private void dial(Canvas c,float t,float x,float y,float radius,int n) {
        for(int i=0;i<n;i++) {
            float angle=t*.48f+i*(float)(2*PI/n);
            sparkle(c,x+radius*cosf(angle),y+radius*sinf(angle),3.8f);
        }
    }
    void draw(Canvas c,float t) {
        switch (a.art) {
            case 0 -> {
                ripples(c,t,228,217);
                if (a.light) {
                    for(int i=0;i<36;i++) {
                        float u=cycle(i*.383f+t*(.084f+i%4*.02f));
                        p.setColor(alpha(-1,fade(u,212)));
                        c.drawCircle(i*71%400+11*sinf(t+i),49+u*182,1+i%3*.45f,p);
                    }
                } else flock(c,t);
            }
            case 1 -> {
                // Individual light curtains track the two ridgelines of the aurora.
                for(int i=0;i<65;i++) {
                    float x=i*6.3f,y=106+32*sinf(x*.017)+10*sinf(x*.036);
                    float h=24+17*sinf(x*.04+t)+7*sinf(t*2-x*.08);
                    p.setColor(alpha(a.sun,(int)(42+36*sinf(x*.06+t))));
                    c.drawOval(x-4,y-h-14,x+4,y+2,p);
                }
                ripples(c,t,269,217);
            }
            case 2 -> {
                stars(c,t);
                c.save();c.translate(202,161);c.rotate(a==Look.ALL[14]?16:-22);
                for(int i=0;i<3;i++) {
                    float angle=t*(.39f+.09f*i)+i*2.1f;
                    float x=(119+i*26)*cosf(angle),y=(119+i*26)*.23f*sinf(angle);
                    if (y>=0 || x*x+y*y>80*80) light(c,x,y,2.35f);
                }
                c.restore();
            }
            case 3 -> {
                if (landscape.alternate()) rain(c,t);
                else {landscape.canvas=c;landscape.metro(t);landscape.canvas=null;}
            }
            case 4,21 -> wind(c,t);
            case 5 -> {
                for(int i=0;i<3;i++) {
                    float u=cycle(t*.49f+i/3f);
                    p.setStrokeWidth(1.4f);p.setStyle(Paint.Style.STROKE);
                    p.setColor(alpha(a.sun,fade(u,130)));
                    c.drawCircle(200,172,8+u*85,p);p.setStyle(Paint.Style.FILL);
                }
                light(c,200,172,4+1.6f*sinf(t*4));
            }
            case 6 -> {
                for(int i=0;i<10;i++) {
                    float x=4*(int)((t*(3+i%3)+i*27)%104)-8,y=64+i*47%74;
                    p.setColor(alpha(a.sun,200));
                    c.drawRect(x,y,x+4,y+4,p);c.drawRect(x+8,y-4,x+12,y,p);
                }
            }
            case 7 -> {dial(c,t,204,172,81,5);dial(c,-t,204,172,46,3);}
            case 8 -> {
                float x=31+339*cycle(t*.11f);
                light(c,x,169+34*sinf((x-200)*.042),4);
            }
            case 9 -> {
                for (int i=0;i<14;i++) {
                    int j=i%3,k=i*11%42;
                    float x=400*cycle(t*.076f+.618f*i);
                    float y=120+j*39+k*1.07f+sinf(x*.017+j*.85+k*.04)*38+cosf(x*.021+j*.68-k*.045)*30;
                    light(c,a.light?400-x:x,y,1.75f);
                }
            }
            case 10 -> {
                landscape.canvas=c;landscape.beam(t);landscape.canvas=null;
                if (landscape.alternate()) rain(c,t);
                ripples(c,t,81,198);
            }
            case 11 -> {stars(c,t);dial(c,t*.56f,200,166,78,2);}
            case 12 -> {petals(c,t,false);ripples(c,t,228,197);}
            case 13 -> {vista.canvas=c;vista.balloons(t);vista.canvas=null;}
            case 14 -> bubbles(c,t);
            case 15 -> {
                for (int i=0;i<15;i++) {
                    float r=1.5f+1.28f*sinf(i*2.2+t*2.5);
                    light(c,64+i*67%260+7*sinf(t+i),160+i*73%68+11*cosf(t*1.3+i),r);
                }
            }
            case 16 -> petals(c,t,true);
            case 17 -> {stars(c,t);sparkle(c,308,109,2.1f+1.7f*sinf(t*1.86));}
            case 18 -> {dial(c,t,200,165,85,4);dial(c,-t,200,165,120,3);}
            case 19 -> {
                for (int i=0;i<12;i++) {
                    float u=cycle(t*.28f+i/12f);
                    p.setColor(alpha(a.sun,fade(u,77)));
                    c.drawCircle(143+132*u,130-44*(float)sqrt(u)+4*sinf(t+i),4+u*10,p);
                }
            }
            case 20 -> {
                for (int i=0;i<30;i++) {
                    float u=cycle(t*(.37f+i%4*.08f)+i*.618f);
                    float x=110+i*47%91+u*58;
                    p.setColor(alpha(-1,fade(u,241)));
                    c.drawCircle(x,93+i%8*3+u*(u*181-100),1.1f+i%3*.69f,p);
                }
            }
            case 22 -> {dial(c,t,200,158,66,2);dial(c,-t*.72f,200,158,120,1);}
            case 23 -> {
                for (int i=0;i<9;i++) {
                    float x=400*cycle(t*(i%2==0?.12f:-.093f)+i*.61f);
                    light(c,x,197-x*.075f+i%2*6,1.8f);
                }
                ripples(c,t,275,196);
            }
        }
    }
}
