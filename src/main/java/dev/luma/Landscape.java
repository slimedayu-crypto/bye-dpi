package dev.luma;

import android.graphics.*;
import static dev.luma.Look.*;
import static java.lang.Math.*;

final class Landscape extends Illustration {
    Landscape(Look look,boolean thumb) {super(look,thumb);}
    @Override void scene() {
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
    }
    // The companion palettes share motifs but use different foregrounds.
    boolean alternate() {return a==Look.ALL[a.art+12];}

    void summits(boolean polar) {
        if (polar) {
            for (int i=0;i<400;i+=2) {
                float curtain=(float)(89+25*sin(i*.024)+9*cos(i*.073));
                line(i,curtain-9,i,curtain+14,alpha(a.accent,58),1.6f);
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
        int snow=alpha(a.sun,alternate()?174:94);
        shape(snow,44,143,67,126,84,142,72,137,66,141,63,135);
        shape(snow,285,151,300,133,318,148,307,144,301,147,298,141);
        if (polar && alternate()) {
            for(int i=0;i<105;i++) dot(noise(400),65+noise(143),noise(1.7f),alpha(a.sun,133));
        }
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
        for (int i=0;i<39;i++) {
            float yy=218+noise(52);
            rect(x+noise(30)-15,yy,3+noise(12),.7f,alpha(a.sun,180));
        }
        if (alternate()) {
            shape(a.ink,187,234,197,216,197,234);line(198,216,198,237,a.ink,1);
            shape(a.ink,185,236,209,236,204,239,190,239);
        } else {
            rect(132,205,22,12,a.ink);shape(a.ink,128,206,142,195,158,206);
            rect(136,208,4,5,a.sun);rect(145,208,4,5,a.sun);glow(142,210,17,alpha(a.sun,119));
        }
        if (!polar) for (int i=0;i<5;i++) {
            float bx=122+noise(45), by=120+noise(23), s=1+noise(2);
            line(bx-s,by-1,bx,by+1,a.ink,.95f); line(bx,by+1,bx+s,by-1,a.ink,.95f);
        }
    }
    void saturn() {
        band(0,330,a.sky,a.ink); stars(250);
        glow(212,161,174,alpha(a.haze,205));
        canvas.save(); canvas.translate(202,161); canvas.rotate(alternate()?16:-22);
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
        for(int i=0;i<3;i++) {
            float xx=i==0?70:i==1?328:84,yy=i==0?105:i==1?95:129,r=i==0?12:i==1?7:4;
            glow(xx,yy,2*r,alpha(a.sun,97));dot(xx,yy,r,a.sun);dot(xx+2,yy+1,r-1,a.ridge);
        }
        if (alternate()) for (int i=0;i<104;i++) dot(noise(90)+270,140+noise(96),noise(1.7f),alpha(a.sun,113));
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
        if (alternate()) {
            for (int i=0;i<108;i++) {
                float x=noise(400),y=45+noise(186);
                line(x,y,x-4,y+9,alpha(a.sun,85),.65f);
            }
        } else {
            line(0,197,400,174,a.ink,5);line(0,194,400,171,a.haze,2);
            if (thumb) metro(0);
        }
        band(242,88,a.ridge,a.ink);
        for (int i=-14;i<=14;i++) line(200+i*5,242,200+i*42,330,a.haze,1);
        for (int j=0;j<9;j++) line(0,242+j*j,400,242+j*j,a.haze,.85f);
    }

    void metro(float t) {
        float head=(205+t*32)%540-140;
        for (int i=0;i<5;i++) {
            float x=head+i*28,y=183-x*.058f;
            rect(x,y,26,10,a.ink);rect(x+2,y+3,21,3,a.sun);
            if (i==4) dot(x+25,y+6,1.65f,-1);
        }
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
        if (alternate()) {
            for (int j=0;j<3;j++) {
                canvas.save();canvas.translate(220+30*j,141+j*2);
                oval(0,0,8,4,a.ink);dot(-2,-3,3,a.ink);
                line(6,0,10,-8,a.ink,2);oval(11,-8,3,1.5f,a.ink);
                line(-5,1,-6,9,a.ink,1.2f);line(5,1,4,9,a.ink,1.2f);canvas.restore();
            }
        } else for(int j=0;j<13;j++) {
            path.rewind();path.moveTo(0,180+j*3);
            path.cubicTo(110,212+j*3,215,140+j*3,400,213+j*3);
            stroke(alpha(a.sun,95),.6f);canvas.drawPath(path,p);
        }
    }
    void sound() {
        band(0,330,a.sky,a.ink);
        glow(200,166,180,alpha(a.haze,130));
        for (int j=0;j<4;j++) ring(200,172,36+17*j,alpha(a.haze,130-j*14),.8f);
        for (int i=0;i<79;i++) {
            float x=i*5+5, h=4+(float)(pow(abs(sin(i*.122)),3)*(12+noise(78)));
            int col=mix(a.haze,a.sun,h/95f);
            rect(x,170-h,2.6f,h,col); rect(x,174,2.6f,h*.72f,alpha(col,119));
        }
        line(0,172,400,172,a.sun,1);
        path.rewind();
        for (int i=0;i<400;i++) {
            float y=alternate()?(float)(172-(54*sin(i*.105)*exp(-pow((i-200)/86.,2)))) :
                    (float)(172-29*cos(i*.04)*sin(i*.072));
            if (i==0) path.moveTo(i,y); else path.lineTo(i,y);
        }
        stroke(alpha(a.sun,179),1.55f);canvas.drawPath(path,p);
        glow(200,172,22,alpha(a.sun,161));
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
        for(int i=0;i<6;i++) {
            float x=noise(340),y=73+noise(58);
            rect(x,y,43,4,alpha(a.sun,160));rect(x+7,y-4,20,4,alpha(a.sun,160));
        }
        for(int j=0;j<3;j++){
            int x=(alternate()?92:240)+j*21,y=j==1?144:157;
            rect(x,y,19,72,a.ink);
            for(int k=0;k<3;k++) rect(x+k*7,y-5,5,5,a.ink);
            rect(x+8,y+7,4,9,a.sun);rect(x+8,y-22,2,19,a.ink);
            rect(x+10,y-22,9,5,a.accent);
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
        for(int i=0;i<46;i++) {
            float x=noise(400),y=noise(230)+24;
            if (abs(x-204)>78) {
                canvas.save();canvas.translate(x,y);canvas.rotate(noise(180));
                oval(0,0,2+noise(3),6+noise(7),alpha(a.sun,(int)noise(154)));
                canvas.restore();
            }
        }
        canvas.save(); canvas.translate(204,172);
        if (alternate()) canvas.rotate(13);
        for (int j=0;j<5;j++) {
            for (int i=0;i<16;i++) {
                fill(-1); p.setShader(new LinearGradient(-18,0,20,108,mix(a.ridge,a.ink,.42f),mix(a.haze,a.sun,j*.17f),clamp));
                path.reset(); path.moveTo(0,0); path.quadTo(-48,48,0,106); path.quadTo(45,48,0,0);
                canvas.drawPath(path,p); stroke(alpha(a.sun,115),1); canvas.drawPath(path,p);
                canvas.rotate(22.5f);
            }
            canvas.scale(.76f,.76f); canvas.rotate(11.25f);
        }
        canvas.restore();glow(204,172,29,a.sun);
        for(int i=0;i<40;i++) dot(204+16*(float)cos(i*PI/20),172+16*(float)sin(i*PI/20),1.3f,a.sun);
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
        for(int i=0;i<11;i++) line(i*40,0,i*40,330,alpha(a.sun,29),1);
        for(int i=0;i<8;i++) line(0,i*40,400,i*40,alpha(a.sun,29),1);
        for(int i=0;i<75;i++) {
            float x=31+i*4.6f,y=169+34*(float)sin((x-200)*.042);
            if(i%15==0) ring(x,y,5,a.sun,1.6f);
            else dot(x,y,1.45f,a.sun);
        }
        ring(200,169,15,a.sun,1.5f);dot(200,169,6,a.sun);glow(200,169,34,a.sun);
    }
    void silk() {
        band(0,330,a.sky,a.ink);
        for(int i=0;i<65;i++) {
            float x=noise(400),y=noise(180)+63;
            ring(x,y,noise(5),alpha(a.sun,139),.67f);
            if (i%6==0) glow(x,y,13,alpha(a.haze,137));
        }
        if(alternate()) {canvas.translate(400,0);canvas.scale(-1,1);}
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
        birds(139,103,7,a.ink);
        if (!alternate()) {
            shape(a.ink,125,219,161,219,154,225,132,225);
            shape(a.sun,128,216,143,186,143,216);shape(a.ink,146,189,146,216,157,216);
        } else {
            for (int i=0;i<160;i++) {
                float x=noise(400),y=noise(211);
                line(x,y,x-6,y+12,alpha(a.sun,66),.75f);
            }
        }
        ridge(a.ink,6,279,276,270,248,224,215,181,193,168);
        path.reset(); path.moveTo(283,107); path.lineTo(296,107); path.lineTo(303,201); path.lineTo(274,201);
        fill(a.ink); canvas.drawPath(path,p);
        for(int j=0;j<3;j++) rect(287,121+j*21,4,7,a.sun);
        rect(277,104,25,6,a.ink); rect(280,87,19,17,a.ink); rect(278,86,23,4,a.ink);
        rect(288,74,3,12,a.ink); rect(283,90,13,12,a.sun); glow(289,96,37,a.sun);
        if (thumb) beam(0);
        for (int x=312;x<408;x+=8) pine(x,202,20+noise(65),a.ink);
    }
    void beam(float t) {
        float shift=48*(float)sin(t*.85);
        path.rewind(); path.moveTo(288,94); path.lineTo(-2,75+shift); path.lineTo(-2,137+shift);
        fill(alpha(a.sun,56)); canvas.drawPath(path,p);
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
        for(int j=0;j<3;j++) ring(200,166,92+j*17,alpha(a.sun,86-j*14),.85f);
        glow(146,224,35,a.sun); dot(146,224,3,-1);
        if (alternate()) {
            canvas.save();canvas.rotate(-26,200,166);
            stroke(alpha(a.sun,162),1);canvas.drawOval(27,140,373,192,p);
            dot(368,171,8,a.sun);glow(368,171,25,a.sun);canvas.restore();
        } else {
            for(int j=0;j<8;j++) oval(146+j*10,224-j*10,1+j*1.3f,1+j*1.3f,alpha(a.sun,33-j*3));
        }
    }
}
