package dev.luma;

import android.graphics.*;
import static dev.luma.Look.*;
import static java.lang.Math.*;

final class Vista extends Illustration {
    Vista(Look look,boolean thumb) {super(look,thumb);}
    @Override void scene() {
        switch (a.art) {
            case 12: hanami(); break;
            case 13: balloonValley(); break;
            case 14: reef(); break;
            case 15: camp(); break;
            case 16: bamboo(); break;
            case 17: dome(); break;
            case 18: glass(); break;
            case 19: train(); break;
            case 20: breakers(); break;
            case 21: desert(); break;
            case 22: dial(); break;
            case 23: bridge(); break;
        }
    }

    void water(int y,int x) {
        band(y,330-y,mix(a.haze,a.sun,.24f),a.ink);
        for (int i=0;i<265;i++) {
            float xx=noise(400),yy=noise(85);
            rect(xx,y+yy,noise(19),.35f+noise(1),alpha(abs(xx-x)<noise(54)?a.sun:a.ink,70+(int)noise(100)));
        }
    }
    void hanami() {
        glow(236,132,112,a.haze);dot(236,132,46,a.sun);
        shape(0xff8b6b93,-5,211,98,162,148,105,165,105,209,156,334,211);
        shape(0xffffebe5,108,150,148,105,165,105,194,141,172,127,177,143,159,124,144,137,145,128);
        ridge(mix(a.ridge,a.ink,.3f),4,158,187,195,190,167,149);
        water(194,233);
        birds(175,84,6,a.ink);
        canvas.save();canvas.translate(250,113);
        for (int i:new int[]{-1,1}) {
            float x=i*32;
            line(x,3,x,111,a.ridge,10);line(x+3,3,x+3,111,a.ink,2);
            rect(x-6,95,12,19,a.ink);
            rect(x-8,9,16,4,a.ink);
            rect(x-5,114,9,62,alpha(a.ink,88));
        }
        rect(-48,26,96,6,a.ridge);rect(-4,5,8,22,a.ridge);
        shape(a.ridge,-57,0,0,3,57,0,51,10,-51,10);
        shape(a.ink,-63,-6,0,-3,63,-6,57,2,0,4,-57,2);
        canvas.restore();
        shape(a.ink,0,181,30,117,100,79,48,119,92,119,43,133,0,227);
        for(int j=0;j<2;j++) for(int i=0;i<110;i++) {
            float x=noise(125), y=128-x*.47f+noise(28)-13;
            dot(j==0?x:405-x*.6f,y+40*j,2+noise(8),mix(a.ridge,a.haze,noise(1)));
        }
        for(int i=0;i<70;i++) oval(noise(400),80+noise(144),2,1,alpha(a.sun,185));
    }
    void balloon(float x,float y,float k,int tint) {
        canvas.save();canvas.translate(x,y);canvas.scale(k,k);
        line(-7,40,-4,56,a.ink,1);line(7,40,4,56,a.ink,1);
        rect(-5,54,10,7,a.ink);
        for (int i=0;i<5;i++) {
            float w=52-i*10;
            path.rewind();path.moveTo(0,-40);
            path.cubicTo(-w,-40,-w,6,-w*.15f,44);
            path.lineTo(w*.15f,44);path.cubicTo(w,6,w,-40,0,-40);
            fill(i%2==0?tint:a.sun);canvas.drawPath(path,p);
        }
        rect(-7,42,14,4,a.ink);canvas.restore();
    }
    void balloonValley() {
        glow(143,152,110,a.sun);dot(143,152,33,a.sun);
        for (int i=0;i<5;i++) {
            float y=180+i*19;
            int col=mix(a.ridge,a.ink,i*.22f);
            ridge(col,3,y-19,y-7,y+7,y+17,y,y-5,y+7,y-9);
            for(int j=0;j<36;j++) {
                float x=noise(400),h=noise(42);
                shape(col,x-13,y+22,x,y-h,x+15,y+22);
            }
        }
        if (thumb) balloons(0);
    }
    void balloons(float t) {
        float drift=8*(float)sin(t*.45);
        balloon(60+drift,130+7*(float)sin(t*.7),.52f,a.ridge);
        balloon(174-drift*.4f,96+5*(float)sin(t*.51),.23f,a.ink);
        balloon(339+drift*.7f,145-6*(float)sin(t*.62),.36f,a.ink);
        balloon(248+drift*1.4f,122-13*(float)sin(t*.66),1.15f,0xffd64239);
        balloon(113+drift*1.8f,188+12*(float)sin(t*.44),.34f,0xff803545);
    }
    void reef() {
        glow(170,2,235,alpha(a.sun,145));
        for (int i=0;i<18;i++) {
            float x=55+noise(290),y=noise(27);
            shape(alpha(a.sun,25),x,y,x+noise(28),y,x*1.8f-140,310,x*1.8f-200,300);
        }
        for(int i=0;i<130;i++) oval(noise(400),noise(36),3+noise(20),.5f+noise(2),alpha(a.sun,65));
        for (int i=0;i<95;i++) ring(noise(400),noise(253),.5f+noise(2),alpha(a.sun,89),.55f);
        for (int i=0;i<28;i++) {
            float x=88+noise(247),y=150+32*(float)sin(x*.023)+noise(36),k=3+noise(6);
            int color=i%5==0?a.sun:alpha(a.ink,173);
            oval(x,y,k,k*.43f,color);shape(color,x+k*.7f,y,x+1.45f*k,y-k*.6f,x+1.45f*k,y+k*.6f);
        }
        for (int i=0;i<45;i++) {
            float x=noise(410),y=232-abs(200-x)*.46f*noise(1);
            int col=i%8==0?0xfffa8277:mix(a.ink,a.ridge,noise(.6f));
            path.rewind();path.moveTo(x,333);path.quadTo(x+39,y+55,x,y);path.quadTo(x+21,y+80,x-23,333);
            fill(col);canvas.drawPath(path,p);
        }
        ridge(a.ink,9,195,232,250,255,240,207);
    }
    void camp() {
        dot(260,113,30,a.sun);glow(260,113,82,alpha(a.sun,102));
        ridge(a.ridge,3,109,156,120,168,179,159,167,117,144);
        for(int i=0;i<100;i++) {
            float x=noise(400);pine(x,212,noise(68),mix(a.ridge,a.ink,.42f));
        }
        water(206,260);
        ridge(a.ink,3,185,211,232,245,245,197);
        for (int i=0;i<17;i++) {
            float x=noise(100);pine(i%2==0?x:400-x,234,200-x*.9f,a.ink);
        }
        glow(187,205,90,alpha(a.accent,176));
        shape(0xffcf5430,110,232,151,164,213,174,245,236);
        shape(a.accent,108,232,151,164,192,234);
        shape(a.sun,142,231,151,178,182,234);
        line(151,164,213,174,a.sun,2);line(143,155,193,236,a.ink,2);
        line(157,155,102,236,a.ink,2);
        for (int i=0;i<42;i++) dot(80+noise(257),145+noise(91),noise(1.5f),a.sun);
    }
    void bamboo() {
        glow(186,150,145,a.sun);dot(186,150,47,a.sun);
        ridge(mix(a.haze,a.ridge,.58f),4,128,166,211,197,153,139);
        birds(149,94,6,a.ink);
        for (int i=0;i<21;i++) {
            canvas.save();canvas.translate(i%2==0?noise(125):400-noise(109),0);canvas.rotate(noise(30)-15);
            int color=mix(a.ridge,a.ink,i/20f);
            float w=4+i*.55f;
            rect(0,-40,w,445,color);
            for(float y=noise(65);y<370;y+=58+noise(22)) {
                rect(-2,y,w+4,2,mix(color,a.haze,.35f));
                canvas.save();canvas.translate(0,y);canvas.rotate(noise(180));
                for(int j=0;j<3;j++) {
                    path.rewind();path.moveTo(0,0);path.quadTo(21,-17,48,-27);
                    path.quadTo(25,-6,0,0);fill(color);canvas.drawPath(path,p);canvas.rotate(26);
                }
                canvas.restore();
            }
            canvas.restore();
        }
    }
    void dome() {
        stars(260);
        for (int i=0;i<400;i++) {
            float x=noise(400),y=234-x*.53f+noise(49)-noise(49);
            dot(x,y,noise(1.25f),alpha(a.sun,(int)noise(153)));
        }
        for (int i=0;i<3;i++) {
            float x=70+noise(210),y=75+noise(92);
            glow(x,y,26,alpha(a.sun,112));dot(x,y,1.3f,-1);
        }
        dot(101,113,28,a.sun);dot(113,106,28,mix(a.sky,a.haze,.29f));
        ridge(a.ridge,4,150,181,207,188,212,157,174);
        ridge(a.ink,3,221,235,245,218,204,194,187);
        int metal=mix(a.ridge,a.sun,.62f);
        dot(253,180,49,metal);rect(204,177,98,52,a.ink);
        rect(214,180,18,26,a.ridge);rect(235,180,36,26,mix(a.ink,a.ridge,.6f));
        line(238,174,275,138,a.ink,16);line(248,169,305,110,a.ink,12);
        line(252,168,307,114,a.haze,2);line(300,105,311,116,metal,7);
        rect(199,171,108,7,a.ink);rect(200,172,106,1,a.sun);
        for(int i=0;i<5;i++) rect(215+i*17,185,5,9,a.sun);
        for(int i=0;i<18;i++) pine(325+noise(90),206,noise(82),a.ink);
    }
    void glass() {
        band(0,330,a.sky,a.ink);
        int[] colors={a.haze,a.ridge,0xffda7659,0xff503565,0xff43afa6};
        canvas.save();canvas.translate(200,165);
        for(int i=0;i<24;i++) {
            int col=colors[i%5];
            shape(col,0,0,0,-243,62,-238);
            line(0,0,0,-254,a.ink,4);
            shape(mix(col,a.sun,.35f),0,-122,16,-157,32,-118,13,-93);
            line(0,-122,16,-157,a.sun,1.5f);line(16,-157,32,-118,a.sun,1.5f);
            canvas.rotate(15);
        }
        dot(0,0,123,a.ink);ring(0,0,120,a.sun,2);
        for(int i=0;i<16;i++) {
            path.rewind();path.moveTo(0,-19);path.cubicTo(-12,-57,-39,-96,0,-114);
            path.cubicTo(39,-96,12,-57,0,-19);
            int col=i%2==0?a.haze:a.ridge;
            fill(col);canvas.drawPath(path,p);stroke(a.sun,1.5f);canvas.drawPath(path,p);
            shape(mix(a.sun,col,.4f),0,-30,-8,-84,0,-105,8,-84);
            dot(0,-85,3,a.sun);canvas.rotate(22.5f);
        }
        dot(0,0,60,a.ink);ring(0,0,56,a.sun,2);
        for(int i=0;i<12;i++){
            shape(i%2==0?a.sun:0xffe88347,0,-52,10,-22,0,-5,-10,-22);
            canvas.rotate(30);
        }
        dot(0,0,16,a.sun);glow(0,0,41,alpha(a.sun,147));canvas.restore();
    }

    void train() {
        glow(140,133,102,a.sun);dot(140,133,34,a.sun);
        ridge(mix(a.ridge,a.sky,.45f),3,101,162,135,165,170,103,159);
        ridge(mix(a.ink,a.haze,.55f),4,130,143,188,166,147,176,139);
        band(175,155,mix(a.haze,a.ink,.4f),a.ink);
        for (int i=0;i<7;i++) {
            float x=2+i*66;
            rect(x-5,178,10,151,a.ink);
            stroke(a.ink,11);canvas.drawArc(x,177,x+66,280,180,180,false,p);
        }
        rect(0,168,400,13,a.ink);rect(0,168,400,2,a.sun);
        for(int i=0;i<42;i++) {
            float x=143+i*3.4f,y=133-(float)sqrt(i)*7+noise(12);
            dot(x,y,i*.24f+5,alpha(a.sun,106-i*2));
        }
        for(int i=0;i<4;i++){
            float x=192+51*i;
            rect(x,145,48,19,a.ink);rect(x-1,143,50,3,a.ink);
            for(int j=0;j<5;j++) rect(x+4+8*j,149,5,8,a.sun);
        }
        rect(131,147,53,16,a.ink);rect(139,135,8,15,a.ink);
        rect(136,132,14,5,a.ink);rect(167,137,20,24,a.ink);
        rect(163,135,28,3,a.ink);rect(171,141,10,8,a.sun);
        for(int i=0;i<5;i++) dot(138+11*i,163,5,a.ink);
        dot(131,152,3,a.sun);glow(130,152,18,a.sun);
        ridge(a.ink,6,140,173,287,296,244,183,154);
        for(int i=0;i<25;i++) pine(i%2==0?noise(64):356+noise(57),197,noise(97),a.ink);
    }

    void breakers() {
        glow(290,126,95,a.sun);dot(290,126,36,a.sun);
        shape(0xff62557c,170,203,270,148,280,148,380,203);
        shape(a.sun,244,162,270,147,280,147,310,164,281,157,267,160,260,156);
        birds(188,92,5,a.ink);
        band(195,135,a.ridge,a.ink);
        for (int i=0;i<10;i++) {
            float x=i*8,y=i*8;
            path.rewind();path.moveTo(0,86+y);
            path.cubicTo(70+x,74+y,163+x,59+y,213+x,142+y);
            path.cubicTo(126+x,79+y,108+x,222+y,279+x,209+y);
            path.lineTo(400,177+y);path.lineTo(400,338);path.lineTo(0,338);path.close();
            fill(mix(a.ridge,a.ink,.2f+i*.08f));canvas.drawPath(path,p);
            stroke(alpha(a.sun,208-i*12),i==0?5:1);canvas.drawPath(path,p);
        }
        for(int i=0;i<165;i++) {
            float x=noise(205),y=84+50*(float)pow(x/204,5)+noise(13)-noise(11);
            dot(x,y,1+noise(5),mix(a.sun,0xffffffff,noise(.95f)));
        }
        for (int i=0;i<133;i++) dot(147+noise(119),91+noise(125),noise(2.4f),a.sun);
    }

    void desert() {
        glow(220,151,136,a.sun);dot(220,151,52,a.sun);
        for (int i=0;i<40;i++) rect(noise(400),86+noise(94),noise(106),noise(2),alpha(a.haze,115));
        for(int i=0;i<2;i++) {
            canvas.save();
            if (i==1) {canvas.translate(400,47);canvas.scale(-.66f,.74f);}
            shape(a.ridge,0,159,45,145,58,98,63,94,67,84,135,84,143,150,159,159,166,194,267,221,0,255);
            shape(mix(a.ridge,a.ink,.7f),0,167,58,103,68,94,101,90,91,162,127,197,193,224,0,237);
            for(int j=0;j<12;j++) rect(63+noise(62),103+noise(53),20,1,alpha(a.sun,67));
            canvas.restore();
        }
        ridge(mix(a.ink,a.ridge,.46f),2,168,220,228,196,215,186);
        ridge(a.ink,3,214,244,256,229,210);
        for(int i=0;i<3;i++){
            canvas.save();canvas.translate(new int[]{54,316,354}[i],245);
            float k=i==0?.8f:i==1?1:.52f;canvas.scale(k,k);
            p.setStrokeCap(Paint.Cap.ROUND);
            line(0,0,0,-129,a.ink,11);
            for(int d=-1;d<=1;d+=2){
                line(0,-53+d*11,21*d,-53+d*11,a.ink,8);line(21*d,-53+d*11,21*d,-87+d*11,a.ink,8);
            }
            canvas.restore();
        }
        birds(191,100,6,a.ink);
    }

    void dial() {
        band(0,330,a.sky,a.ink);stars(300);
        glow(200,153,163,alpha(a.haze,147));
        canvas.save();canvas.translate(200,158);
        for(int i=0;i<6;i++) {
            float r=i*17+49;
            ring(0,0,r,alpha(a.sun,i%2==0?117:189),.6f);
        }
        for(int i=0;i<120;i++){
            line(0,-133,0,i%10==0?-119:-128,a.sun,i%5==0?1.25f:.52f);
            canvas.rotate(3);
        }
        for(int i=0;i<12;i++) {
            dot(0,-104,9,a.sun);
            if (i!=0) dot(8*(float)sin(i*PI/6),-104,(float)(5-4*cos(i*PI/6)),a.sky);
            canvas.rotate(30);
        }
        canvas.rotate(29);
        for(int i=0;i<6;i++){
            stroke(alpha(a.sun,175),.76f);
            canvas.drawOval(-39,-88,39,88,p);canvas.rotate(30);
        }
        for(int i=0;i<32;i++) {
            shape(a.sun,-2,-35,0,i%4==0?-68:-48,2,-35);canvas.rotate(11.25f);
        }
        glow(0,0,57,a.sun);dot(0,0,30,a.sun);ring(0,0,33,a.sun,1);
        canvas.restore();
    }

    void bridge() {
        glow(286,128,94,a.sun);dot(286,128,41,a.sun);
        ridge(mix(a.sky,a.haze,.44f),2,176,139,180,190,131,184,142);
        water(196,286);
        for (int i=0;i<47;i++) rect(noise(400),174+noise(20),noise(111),1,alpha(a.sun,105));
        for(int i=0;i<=100;i++) {
            float x=i*4,t=(x-101)/199;
            float y=64+325*t*(1-t)+t*45;
            if (x<101) y=64+(101-x)*1.46f;
            if (x>300) y=109+(x-300)*.88f;
            float deck=199-x*.075f;
            if (i%2==0) line(x,y,x,deck,a.ridge,.68f);
            dot(x,deck,1.6f,a.sun);
        }
        line(0,213,101,64,a.ridge,3);line(300,109,400,197,a.ridge,3);
        path.rewind();path.moveTo(101,64);path.quadTo(200,249,300,109);
        stroke(a.ridge,3);canvas.drawPath(path,p);
        for(int i=0;i<2;i++){
            float x=i==0?101:300, y=i==0?62:108,w=i==0?13:9;
            for (int d=-1;d<=1;d+=2) {
                rect(x+d*w-4,y,8,232-y,a.ridge);rect(x+d*w-4,y,3,232-y,a.ink);
                dot(x+d*w,y,2,a.sun);
            }
            for(float yy=y+11;yy<222;yy+=22) rect(x-w,yy,w*2,6,a.ridge);
            rect(x-w-7,220,2*w+14,10,a.ink);
        }
        line(0,205,400,175,a.ink,9);line(0,199,400,169,a.ridge,3);
        ridge(a.ink,3,199,240,258,260,226,213);
    }
}
