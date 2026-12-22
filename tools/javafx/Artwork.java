package dev.luma;

import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.*;
import javafx.scene.shape.StrokeLineCap;
import java.util.Random;
import static java.lang.Math.*;
import static dev.luma.Track.*;

/** Hand-drawn JavaFX scenes. Small moving elements stay independent from the stage. */
final class Artwork {
    final Studio.Board board;
    final int id;
    final Random rnd;
    final Color accent,sky,haze,sun,ridge,ink,white=Color.WHITE;
    GraphicsContext g;
    Artwork(Studio.Board board,int id,String[] palette) {
        this.board=board;this.id=id;rnd=new Random(451+id);
        accent=Color.web(palette[3]);sky=Color.web(palette[4]);haze=Color.web(palette[5]);
        sun=Color.web(palette[6]);ridge=Color.web(palette[7]);ink=Color.web(palette[8]);
        g=context(board.backdrop);
    }
    GraphicsContext context(Canvas c){
        GraphicsContext ctx=c.getGraphicsContext2D();
        ctx.scale(2,2);ctx.setLineCap(StrokeLineCap.ROUND);return ctx;
    }
    static Color a(Color c,double k){return c.deriveColor(0,1,1,max(0,min(1,k)));}
    static Color mix(Color a,Color b,double t){return a.interpolate(b,t);}
    static LinearGradient grad(double y,double yy,Color x,Color z) {
        return new LinearGradient(0,y,0,yy,false,CycleMethod.NO_CYCLE,new Stop(0,x),new Stop(1,z));
    }
    double n(double scale){return rnd.nextDouble()*scale;}
    void box(double x,double y,double w,double h,Paint color){g.setFill(color);g.fillRect(x,y,w,h);}
    void dot(double x,double y,double r,Paint color){oval(x,y,r,r,color);}
    void oval(double x,double y,double rx,double ry,Paint color){g.setFill(color);g.fillOval(x-rx,y-ry,2*rx,2*ry);}
    void line(double x,double y,double xx,double yy,Paint color,double w){g.setLineWidth(w);g.setStroke(color);g.strokeLine(x,y,xx,yy);}
    void glow(double x,double y,double r,Color color){
        dot(x,y,r,new RadialGradient(0,0,x,y,r,false,CycleMethod.NO_CYCLE,new Stop(0,color),new Stop(.42,a(color,.41)),new Stop(1,a(color,0))));
    }
    void ring(double x,double y,double r,Paint col,double w){
        g.setLineWidth(w);g.setStroke(col);g.strokeOval(x-r,y-r,2*r,2*r);
    }
    void shape(Paint col,double... points){
        g.beginPath();g.moveTo(points[0],points[1]);
        for(int i=2;i<points.length;i+=2)g.lineTo(points[i],points[i+1]);
        g.closePath();g.setFill(col);g.fill();
    }
    void sprite(int w,int h,int mode,double x,double y,double dx,double dy,double rot,double phase,double cycles,double alpha,Runnable draw){
        Canvas layer=new Canvas(w*2,h*2);
        GraphicsContext save=g;g=context(layer);g.translate(w*.5,h*.5);
        draw.run();g=save;
        board.add(layer,new Track(mode,(float)x,(float)y,(float)dx,(float)dy,(float)rot,(float)phase,(float)cycles,(float)alpha));
    }
    void twinkle(double x,double y,double size,double opacity){
        sprite(18,18,PULSE,x,y,0,0,.43,n(1),3+rnd.nextInt(4),opacity,()->{
            glow(0,0,7,a(sun,.72));line(-size,0,size,0,white,.7);line(0,-size,0,size,white,.7);dot(0,0,.98,white);
        });
    }
    void stars(int count) {
        for(int k=0;k<count;k++)dot(n(400),n(182),.18+n(.59),a(white,.23+n(.69)));
    }
    void solar(double x,double y,double r) {
        glow(x,y,r*3.3,a(sun,.72));glow(x,y,r*1.36,a(sun,.84));
        dot(x,y,r,grad(y-r,y+r,white,sun));
    }
    void mountains(Color col,double rough,double... heights){
        double step=400./(heights.length-1);
        g.beginPath();g.moveTo(-1,331);
        for(int k=0;k<heights.length-1;k++){
            for(double t=0;t<step;t+=1.5) g.lineTo(k*step+t,heights[k]+(heights[k+1]-heights[k])*t/step+rough*(n(.7)+sin(t*.21)*.24+sin(t*.53)*.15));
        }
        g.lineTo(401,heights[heights.length-1]);g.lineTo(401,331);g.closePath();
        g.setFill(grad(118,265,col,mix(col,ink,.36)));g.fill();
    }
    void pine(double x,double y,double h,Color col){
        line(x,y,x,y-h,col,h*.025);
        for(int i=1;i<=17;i++){
            double width=(.35+n(.7))*h*i*.0085,top=y-h+i*h*.052;
            shape(col,x,top-h*.19,x+width,top,x,top-h*.027,x-width,top);
        }
    }
    void lake(double y,double x) {
        box(0,y,400,331-y,grad(y,270,mix(haze,sun,.24),ink));
        for(int i=0;i<600;i++) {
            double xx=n(400),yy=y+n(85);
            box(xx,yy,n(23),n(.92)+.27,a(abs(xx-x)<n(55)?sun:ridge,.12+n(.56)));
        }
        for(int i=0;i<10;i++){
            double w=5+n(23);
            sprite(36,4,PULSE,x-26+n(52),y+2+n(30),7,1,.15,n(1),5+rnd.nextInt(4),.86,()->box(-w/2,-.51,w,1,sun));
        }
    }
    void birds(){
        for(int i=0;i<5;i++) {
            double k=i-2;
            sprite(12,8,PASS,61-abs(k)*12,95+k*6,260,-23,11,.24+i*.012,1,.79,()->{
                g.setLineWidth(1.1);g.setStroke(ink);g.beginPath();g.moveTo(-4,0);
                g.quadraticCurveTo(-2,-1.4,0,1.6);g.quadraticCurveTo(2,-1.4,4,-.5);g.stroke();
            });
        }
    }
    void rain(){
        for(int i=0;i<33;i++){
            sprite(8,18,GLIDE,24+n(449),38,-74,203,0,n(1),8+rnd.nextInt(5),.55,()->line(2,-6,-2,6,grad(-6,6,a(sun,0),sun),.83));
        }
    }
    void paint() {
        box(0,0,400,330,grad(4,210,sky,haze));
        stars(92);
        switch(id) {
            case 0,1,12,13 -> alpine();
            case 2,14,11,23 -> space();
            case 3,15,35 -> city();
            case 4,16,33 -> sand();
            case 5,17,8,20,9,21 -> signal();
            case 6,18 -> pixel();
            case 7,19,30,34 -> jewel();
            case 10,22,32 -> coast();
            case 24,28 -> garden();
            case 25 -> balloons();
            case 26 -> reef();
            case 27,29 -> midnight();
            case 31 -> railway();
            default -> throw new IllegalArgumentException();
        }
        box(0,0,400,95,grad(0,95,a(ink,.76),a(ink,0)));
        box(0,187,400,144,grad(187,313,a(ink,0),ink));
        box(0,218,400,113,grad(218,287,a(ink,0),a(ink,.63)));
    }
    void alpine(){
        boolean north=id==1 || id==13;
        if(north){
            stars(170);
            for(int i=0;i<3;i++){
                int row=i;
                sprite(510,158,SWAY,200,89+row*11,26-row*6,6+row*2,2,.25*row,1+row,.87,()->{
                    for(int k=-255;k<=255;k++){
                        double y=21*sin(k*.024+row*.56)+sin(k*.065)*6+9;
                        Color tint=mix(sun,accent,.19+row*.32);
                        box(k,-78,1.3,78+y,grad(-70,y,a(tint,0),a(tint,.15+.13*cos(k*.044+row))));
                        box(k,y,1.3,12,grad(y,y+12,a(tint,.16+.12*cos(k*.044+row)),a(tint,0)));
                    }
                });
            }
        }
        double x=north?242:233;
        solar(x,north?119:144,north?18:36);
        mountains(mix(haze,ridge,.45),5,154,184,154,184,162,132,177,169,180,152,186);
        mountains(ridge,4,145,164,124,168,153,184,192,177,147,129,162,149,115);
        shape(a(sun,.69),43,147,67,124,85,149,70,136,64,142,62,137);
        shape(a(sun,.59),278,144,301,129,318,147,308,142,298,147,297,138);
        mountains(mix(ridge,ink,.48),2,138,161,185,190,203,198,179,167,149);
        for(int i=0;i<260;i++){
            double u=n(400);pine(u,210-abs(u-191)*.23,4+n(11),mix(ridge,ink,.6));
        }
        lake(208,x);
        for(int d=0;d<2;d++){
            g.save();if(d==1){g.translate(400,0);g.scale(-1,1);}
            for(int row=0;row<=1;row++){
                double w=159-row*46;
                Color col=mix(ink,ridge,.27-row*.23);
                shape(col,0,189+row*20,w,221+row*26,0,266+row*30);
                for(int i=0;i<w;i+=2){
                    double h=7+(1-i/w)*(25+n(64));
                    pine(i,200+i*.15+row*28,h,col);
                }
            }
            g.restore();
        }
        if(id==0 || id==13){
            box(125,199,26,14,ink);shape(ink,121,201,137,187,156,201);
            box(131,203,5,6,sun);box(141,203,5,6,sun);
            sprite(52,52,PULSE,137,207,0,0,.25,.15,6,.77,()->glow(0,0,25,sun));
        }
        if(id==12 || id==13) {
            for(int i=0;i<24;i++)
                sprite(6,6,PASS,n(380),54,20,177,0,n(1),2+rnd.nextInt(3),.75,()->dot(0,0,.65+n(1.1),white));
        } else if(north) for(int i=0;i<8;i++)twinkle(30+n(330),59+n(50),2.6,.9);
        else birds();
    }
    void space(){
        box(0,0,400,330,grad(0,302,sky,ink));stars(450);
        for(int i=0;i<12;i++)twinkle(10+n(380),51+n(72),2.6,.95);
        glow(200,153,154,haze);
        if(id==11 || id==23){
            glow(199,155,126,sun);
            for(int k=0;k<340;k++){
                double q=k*.037,r=85+n(37);
                line(200+cos(q)*68,155+sin(q)*68,200+r*cos(q),155+r*sin(q),a(sun,n(.32)),.8);
            }
            dot(200,155,72,sun);dot(201,154,70,ink);
            for(int k=0;k<3;k++) ring(200,155,86+16*k,a(sun,.27-k*.06),.68);
            for(int i=0;i<2;i++) sprite(76,76,ORBIT,200,155,71,71,0,i*.5,1,1,()->{
                glow(0,0,37,a(sun,.76));glow(0,0,14,white);dot(0,0,2,white);
            });
        }else{
            g.save();g.translate(200,155);g.rotate(id==14?17:-19);
            for(int pass=0;pass<2;pass++){
                for(int i=0;i<62;i++){
                    double r=111+i*1.09;
                    g.setLineWidth(.8);g.setStroke(a(i%3==0?haze:sun,i>30&&i<36?.04:.28+n(.6)));
                    g.strokeArc(-r,-r*.22,r*2,r*.44,pass*180,180,javafx.scene.shape.ArcType.OPEN);
                }
                if(pass==0){
                    dot(0,0,71,new RadialGradient(0,0,-44,-54,132,false,CycleMethod.NO_CYCLE,new Stop(0,sun),new Stop(.33,haze),new Stop(.61,ridge),new Stop(1,sky)));
                    for(int i=0;i<36;i++){
                        double y=n(130)-65,w=sqrt(71*71-y*y);
                        line(-w,y,w,y,a(sun,.083),n(3));
                    }
                }
            }
            g.restore();
            for(int k=0;k<3;k++){
                int r=11-3*k;
                sprite(42,42,SWAY,k==1?317:67+k*13,k==0?91:k==1?80:119,4,9,0,.22*k,2,.99,()->{
                    glow(0,0,r*1.8,a(sun,.69));dot(0,0,r,sun);dot(2,1,r-1,ridge);
                });
            }
        }
    }
    void city(){
        solar(id==35?268:208,135,id==35?41:47);
        for(int i=0;i<9;i++)box(158,136+6*i,100,1+i*.4,a(haze,.85));
        if(id==35){
            mountains(mix(sky,haze,.5),3,152,174,138,178,159,181,153);
            lake(188,264);
            {
                double last=0;
                for(int k=0;k<=100;k++){
                    double x=4*k,t=(x-100)/208,y=64+322*t*(1-t)+39*t;
                    if(x<100)y=64+(100-x)*1.4;
                    if(x>308)y=103+(x-308)*.87;
                    if(k%2==0)line(x,y,x,197-x*.07,ridge,.84);
                    if(k>0)line(x-4,last,x,y,ridge,2);
                    last=y;
                }
            }
            for(int j=0;j<2;j++){
                double x=j==0?100:308,y=62+38*j;
                for(int d=-1;d<=1;d+=2){
                    box(x+11*d-4,y,8,228-y,ridge);box(x+11*d-4,y,3,228-y,ink);
                    twinkle(x+11*d,y,3,.84);
                }
                for(double yy=y+11;yy<218;yy+=21)box(x-11,yy,22,5,ridge);
            }
            line(0,202,400,174,ink,9);line(0,197,400,169,ridge,4);
            for(int i=0;i<9;i++)sprite(14,14,GLIDE,0,196,400,-28,0,n(1),2+i%3,1,()->{
                glow(0,0,7,sun);dot(0,0,1.5,white);
            });
            return;
        }
        for(int row=0;row<3;row++)for(double x=-4;x<400;){
            double w=11+n(20),y=181+29*row-n(34)-abs(200-x)*(.22+n(.33));
            Color col=mix(ridge,ink,row*.42);
            box(x,y,w,332-y,col);
            line(x,y,x+w,y,a(sun,.7),.85);
            if(n(1)<.33) {line(x+4,y,x+4,y-21,col,1.5);twinkle(x+4,y-21,1.7,.96);}
            for(double xx=x+3;xx<x+w-2;xx+=4)for(double yy=y+6;yy<265;yy+=6)
                if(n(1)>.68)box(xx,yy,2,3,a(n(1)>.59?sun:haze,.5+n(.5)));
            x+=w+n(3);
        }
        if(id==15)rain();
        else{
            line(0,210,400,174,ink,7);line(0,206,400,170,haze,2);
            sprite(150,34,GLIDE,-66,207,536,-48,0,.33,2,1,()->{
                g.rotate(-5.1);
                for(int i=0;i<5;i++){
                    int x=-70+28*i;box(x,-6,26,12,ink);box(x+2,-3,22,4,sun);
                    for(int k=0;k<4;k++)box(x+6+5*k,-3,1,4,ink);
                }
                glow(68,0,7,sun);
            });
        }
    }
    void sand(){
        solar(id==33?203:146,132,49);
        if(id==33){
            for(int i=0;i<2;i++) {
                g.save();if(i==1){g.translate(400,42);g.scale(-.72,.75);}
                shape(ridge,0,166,46,146,63,86,83,76,136,76,144,145,185,196,269,242,0,270);
                shape(mix(ridge,ink,.61),0,184,66,95,105,81,96,153,152,217,0,266);
                for(int j=0;j<26;j++)box(69+n(54),89+n(52),n(20),1,a(sun,.19));
                g.restore();
            }
            mountains(ink,3,203,226,204,237,197);
            for(int i=0;i<3;i++){
                double x=i==0?59:314+i*16,y=244,h=i==1?101:72;
                line(x,y,x,y-h,ink,9);
                for(int d=-1;d<=1;d+=2){line(x,y-42+d*8,x+17*d,y-42+d*8,ink,7);line(x+17*d,y-42+d*8,x+17*d,y-62+d*8,ink,7);}
            }
            birds();
        }else{
            for(int i=0;i<6;i++){
                double y=145+22*i;
                g.save();if(i%2==1){g.translate(400,0);g.scale(-1,1);}
                g.beginPath();g.moveTo(-2,y);g.bezierCurveTo(155,y+76,251,y-85,404,y+9);
                g.lineTo(404,332);g.lineTo(-2,332);g.closePath();
                g.setFill(grad(y-27,y+46,mix(sun,ridge,.42+i*.09),mix(ridge,ink,.32+i*.13)));g.fill();
                g.setLineWidth(.87);g.setStroke(a(sun,.81));g.stroke();g.restore();
            }
            if(id==16)for(int i=0;i<3;i++){
                double x=221+29*i,y=129-i*2;oval(x,y,8,4,ink);dot(x-2,y-3,3,ink);
                line(x+6,y,x+10,y-8,ink,2);oval(x+11,y-8,3,1.6,ink);
                line(x-5,y,x-6,y+9,ink,1.24);line(x+5,y,x+4,y+9,ink,1.24);
            }
        }
        for(int i=0;i<16;i++)sprite(68,4,GLIDE,-30,72+n(121),460,3,0,n(1),1+i%3,.48,()->box(-29,0,58,.5+n(.92),sun));
    }
    void signal(){
        box(0,0,400,330,grad(0,318,sky,ink));glow(201,163,185,a(haze,.91));
        if(id==5 || id==17){
            for(int i=0;i<5;i++)ring(200,163,24+i*19,a(sun,.17),.8);
            for(int i=1;i<80;i++){
                double x=5*i,h=4+pow(abs(sin(i*.124)),2)*(8+n(75));
                Color col=mix(haze,sun,h/91);
                box(x,162-h,2.5,h,col);box(x,166,2.5,h*.68,a(col,.41));
            }
            for(int i=0;i<4;i++){
                int wave=i;
                sprite(458,126,SWAY,200,164,20,6,0,i*.21,3,.87-i*.16,()->{
                    g.beginPath();
                    for(int k=-226;k<=226;k++){
                        double y=(id==17?sin(k*.105)*54*exp(-pow(k/86.,2)):cos(k*.04)*sin(k*.066+wave*.8)*33);
                        if(k==-226)g.moveTo(k,y);else g.lineTo(k,y);
                    }
                    g.setLineWidth(1.5);g.setStroke(sun);g.stroke();
                });
            }
        } else if(id==8 || id==20){
            for(int i=0;i<34;i++){
                g.beginPath();
                for(int k=0;k<=145;k++){
                    double t=k*PI/72,h=i*6+14+9*sin(t*3+i*.1)+sin(5*t+i*.18)*i*.65;
                    double x=200+h*cos(t)*1.42,y=158+h*sin(t);
                    if(k==0)g.moveTo(x,y);else g.lineTo(x,y);
                }
                g.setLineWidth(i%5==0?1.19:.6);g.setStroke(a(sun,i%5==0?.75:.39));g.stroke();
            }
            for(int i=0;i<10;i++)line(i*40,0,i*40,330,a(sun,.11),1);
            for(int j=0;j<8;j++)line(0,j*40,400,j*40,a(sun,.11),1);
            for(int i=0;i<4;i++)sprite(116,116,TWIRL,200,158,0,0,360,i*.25,2,.8,()->{
                line(0,0,49,0,sun,1);dot(49,0,3,sun);glow(49,0,9,sun);
            });
            ring(200,158,49,sun,.73);glow(200,158,36,sun);
        }else{
            for(int j=0;j<3;j++){
                int row=j;
                sprite(494,184,SWAY,200,116+j*37,35,9,2,j*.29,1+j,.92,()->{
                    for(int i=0;i<28;i++){
                        g.beginPath();
                        for(int k=-245;k<=245;k+=2){
                            double y=i*.89+sin(k*.018+row*.85+i*.054)*34+cos(k*.021+row*.68-i*.055)*28;
                            if(k==-245)g.moveTo(k,y);else g.lineTo(k,y);
                        }
                        g.setLineWidth(.92);g.setStroke(a(mix(haze,sun,i/28.),.47+i*.017));g.stroke();
                    }
                });
            }
        }
        for(int i=0;i<12;i++)twinkle(n(380),63+n(139),2.1,.93);
    }
    void pixel(){
        for(int i=0;i<110;i+=5){
            int r=5*(int)(sqrt(55*55-(55-i)*(55-i))/5);
            box(212-r,81+i,2*r,i>60?3:5,sun);
        }
        for(int j=0;j<3;j++)for(int x=0;x<400;x+=8){
            double y=8*(int)(20+4*j+3*sin(x*.031+j)+n(1.82));
            box(x,y,8,334-y,mix(ridge,ink,j*.44));
        }
        for(int j=0;j<3;j++){
            int x=(id==18?91:249)+j*21,y=j==1?132:148;
            box(x,y,19,72,ink);for(int k=0;k<3;k++)box(x+k*7,y-6,5,6,ink);
            box(x+8,y+7,4,9,sun);box(x+8,y-22,2,19,ink);
            box(x+10,y-22,13,7,haze);
        }
        for(int i=0;i<7;i++)sprite(59,24,GLIDE,-28,59+n(60),456,0,0,i/7.,1+i%2,.72,()->{
            box(-23,0,46,5,sun);box(-13,-5,26,5,sun);box(-8,-10,11,6,sun);
        });
    }
    void jewel(){
        box(0,0,400,330,grad(0,330,sky,ink));glow(200,154,164,haze);
        if(id==34){
            stars(234);
            for(int j=0;j<6;j++)ring(200,156,48+j*17,a(sun,j%2==0?.51:.78),.75);
            for(int i=0;i<120;i++){
                double t=i*PI/60,r=i%10==0?117:128;
                line(200+cos(t)*133,156+sin(t)*133,200+r*cos(t),156+r*sin(t),sun,i%5==0?1.5:.55);
            }
            for(int i=0;i<12;i++){
                double t=i*PI/6,x=200+102*sin(t),y=156-102*cos(t);
                dot(x,y,9,sun);if(i!=0) dot(x+7*sin(t),y,5-4*cos(t),sky);
            }
        } else if(id==30){
            g.save();g.translate(200,156);
            Color[] colors={haze,ridge,Color.CORAL,Color.DARKSLATEBLUE,Color.TEAL};
            for(int i=0;i<24;i++){
                shape(colors[i%5],0,0,0,-280,74,-277);line(0,0,0,-280,ink,3);
                shape(a(sun,.52),0,-125,16,-157,32,-119,13,-94);g.rotate(15);
            }
            g.restore();dot(200,156,121,ink);ring(200,156,118,sun,2);
        }else stars(169);
        for(int j=0;j<3;j++){
            int r=(id==34?85:111)-j*25,row=j;
            sprite(2*r+8,2*r+8,TWIRL,200,156,0,0,j%2==0?360:-360,j*.13,1,1,()->{
                for(int i=0;i<16;i++){
                    if(id==34) shape(i%2==0?sun:haze,0,-r,-4,-12,0,-8,4,-12);
                    else {
                        g.beginPath();g.moveTo(0,0);g.quadraticCurveTo(-r*.41,r*.64,0,r);g.quadraticCurveTo(r*.41,r*.64,0,0);
                        Color color=id==30 && i%2==0?ridge:mix(haze,sun,row*.21);
                        g.setFill(grad(0,r,ink,color));g.fill();
                        g.setStroke(a(sun,.75));g.setLineWidth(1.1);g.stroke();dot(0,r*.82,2,sun);
                    }
                    g.rotate(22.5);
                }
            });
        }
        sprite(86,86,PULSE,200,156,0,0,.08,.18,3,.94,()->{glow(0,0,41,sun);dot(0,0,15,sun);ring(0,0,20,sun,1);});
    }
    void coast(){
        solar(id==32?281:117,134,39);
        mountains(ridge,3,158,183,164,183,165,137,174,187);
        lake(185,id==32?281:117);
        if(id==32){
            // Three moving bands share the crests and foam instead of eight full-width bitmaps.
            for(int i=0;i<3;i++){
                int band=i;
                sprite(464,210,SWAY,200,184+18*i,12,4,0,i*.18,3,1,()->{
                    for(int j=0;j<3;j++){
                    int row=band*3+j;
                    g.beginPath();g.moveTo(-245,-91);
                    g.bezierCurveTo(-139,-97,8,-107,22,-25);
                    g.bezierCurveTo(-63,-102,-135,32,14,25);
                    g.lineTo(245,5);g.lineTo(245,106);g.lineTo(-245,106);g.closePath();
                    g.setFill(mix(ridge,ink,row*.117));g.fill();g.setLineWidth(row==0?4:1);g.setStroke(a(sun,.88-row*.088));g.stroke();
                    g.translate(0,6);
                    }
                });
            }
            for(int i=0;i<26;i++)sprite(8,8,PASS,112+n(100),80+n(33),55,62,0,n(1),8,.93,()->dot(0,0,1+n(2),sun));
        }else{
            mountains(ink,5,270,282,259,240,214,197,179,169);
            shape(ink,282,101,296,101,304,204,274,204);
            for(int i=0;i<3;i++)box(287,118+i*22,5,8,sun);
            box(277,101,25,5,ink);box(280,84,19,17,ink);box(277,83,24,4,ink);
            box(288,70,3,13,ink);box(283,87,13,13,sun);glow(289,94,31,sun);
            sprite(316,108,SWAY,134,101,0,16,-6,.15,3,.57,()->shape(a(sun,.46),155,-7,-158,-36,-158,35));
            for(int k=0;k<19;k++)pine(316+n(95),203,32+n(59),ink);
            if(id==22)rain();else {
                birds();
                sprite(45,43,SWAY,141,201,9,2,4,.13,3,1,()->{
                    shape(ink,-20,10,20,10,13,17,-14,17);
                    shape(sun,-16,7,-2,-19,-2,7);shape(ink,1,-17,1,7,14,7);
                });
            }
        }
    }
    void garden(){
        solar(231,130,43);
        mountains(mix(ridge,sky,.72),2,193,170,104,104,159,192,184,203,198);
        shape(a(sun,.85),113,146,134,104,150,104,190,146,166,133,168,145,148,123,139,138,128,133);
        mountains(mix(ridge,ink,.43),4,156,179,193,169,178,157);
        lake(190,236);
        if(id==24){
            for(int i=0;i<2;i++){
                int x=211+i*64;
                box(x,118,10,105,ridge);box(x+8,118,2,105,ink);
                box(x-2,206,14,17,ink);box(x,223,11,40,a(ink,.39));
            }
            box(197,141,102,7,ridge);box(244,119,8,24,ridge);
            shape(ridge,185,112,248,116,311,112,300,124,196,124);
            shape(ink,179,106,248,110,317,106,310,114,248,117,186,114);
            shape(ink,0,161,40,112,111,81,60,116,106,111,36,136,0,214);
            for(int j=0;j<2;j++)for(int i=0;i<230;i++){
                double x=n(139),y=128-x*.41+n(32)-17;
                dot(j==0?x:411-x*.65,y+j*36,1+n(6.8),mix(ridge,sun,n(.81)));
            }
        }else {
            for(int i=0;i<22;i++){
                double x=i%2==0?n(120):400-n(115),tilt=n(42)-21;
                Color col=mix(ink,ridge,n(.91));
                g.save();g.translate(x,0);g.rotate(tilt);
                for(int j=0;j<7;j++){box(0,j*43,9,42,col);box(2,j*43,1.5,41,a(sun,.25));}
                for(int j=0;j<12;j++){
                    double y=n(186),w=n(44)-22;
                    shape(col,1,y,w,y-17,w*1.6,y-29,w*.95,y-11);
                }
                g.restore();
            }
        }
        for(int i=0;i<18;i++)sprite(14,11,PASS,n(360),51,52,193,106,n(1),2+i%2,.82,()->{
            Color col=id==24?Color.web("#ffd2d6"):mix(ridge,sun,n(.64));
            oval(0,0,2+n(3),1+n(1.5),col);
        });
    }
    void balloons(){
        solar(139,144,36);
        for(int i=0;i<5;i++){
            double y=165+i*21;
            Color col=mix(ridge,ink,.22*i);
            mountains(col,4,y-11,y+3,y+9,y+12,y-7,y+8,y,y-9);
            for(int j=0;j<35;j++){
                double x=n(403),h=n(41);
                shape(col,x-12,y+22,x,y-h,x+14,y+24);
            }
        }
        balloon(66,125,.58,ridge,.1);balloon(163,98,.24,ink,.27);
        balloon(342,144,.39,ink,.61);balloon(248,123,1.12,Color.web("#ce3940"),.79);
        balloon(115,180,.33,Color.web("#883e51"),.9);
    }
    void balloon(double x,double y,double k,Color col,double phase){
        sprite(108,150,SWAY,x,y,9,11,3,phase,2,1,()->{
            g.scale(k,k);
            line(-7,40,-4,56,ink,1);line(7,40,4,56,ink,1);box(-5,54,10,7,ink);
            for(int i=0;i<5;i++){
                double w=52-i*10;
                g.beginPath();g.moveTo(0,-40);g.bezierCurveTo(-w,-40,-w,6,-w*.15,44);
                g.lineTo(w*.15,44);g.bezierCurveTo(w,6,w,-40,0,-40);
                g.setFill(i%2==0?grad(-40,46,col,mix(col,ink,.39)):grad(-40,43,white,sun));g.fill();
            }
            box(-7,42,14,4,ink);
        });
    }
    void reef(){
        glow(180,0,247,a(sun,.49));
        for(int i=0;i<24;i++){
            double x=n(390);
            shape(a(sun,.09),x,0,x+12,0,x*1.5-40,313,x*1.5-124,313);
        }
        for(int i=0;i<168;i++)oval(n(400),n(34),n(17),n(2),a(white,.21));
        for(int i=0;i<2;i++){
            int j=i;
            sprite(270,86,SWAY,182+40*i,132+34*i,31,9,-4,.21+i*.33,1,.86,()->{
                for(int k=0;k<16;k++){
                    double x=n(236)-118,y=18*sin(x*.032+j)+n(19)-9,r=3+n(5);
                    Color col=k%6==0?sun:ink;
                    oval(x,y,r,r*.46,col);shape(col,x+r*.71,y,x+r*1.61,y-r*.72,x+r*1.61,y+r*.72);
                }
            });
        }
        mountains(ink,6,137,194,232,214,232,167,150);
        for(int i=0;i<53;i++){
            double x=n(416),y=253-abs(x-200)*.37;
            for(int j=0;j<5;j++)line(x,y,x+n(24)-12,y-n(42),mix(ink,ridge,n(.74)),2+n(3));
        }
        for(int i=0;i<15;i++)sprite(12,12,PASS,n(362),224,6,-171,0,n(1),2+i%3,.54,()->{
            ring(0,0,n(3.1)+1,white,.67);dot(-1,-1,.79,white);
        });
    }
    void midnight(){
        stars(318);
        for(int i=0;i<400;i++){
            double x=n(400);
            dot(x,238-x*.51+n(46)-n(46),n(1.2),a(sun,n(.73)));
        }
        for(int i=0;i<10;i++)twinkle(n(375),53+n(104),3,.96);
        solar(id==27?270:101,105,25);
        mountains(ridge,4,151,184,202,184,210,156,177);
        mountains(ink,3,219,235,245,218,184,194,187);
        if(id==27){
            for(int j=0;j<28;j++){double w=n(112);pine(j%2==0?w:400-w,240,179-w*.87,ink);}
            glow(178,201,91,a(accent,.64));
            shape(Color.ORANGERED,111,229,151,154,213,164,245,230);
            shape(accent,108,229,151,154,192,232);shape(sun,142,233,151,167,182,231);
            line(151,154,213,164,sun,2);line(143,145,193,231,ink,2);
            line(157,145,102,231,ink,2);
            for(int j=0;j<11;j++)sprite(27,27,PULSE,71+n(245),133+n(87),14,9,.3,n(1),3+j%4,1,()->{
                glow(0,0,11,a(sun,.64));dot(0,0,1.73,sun);
            });
        }else{
            dot(112,96,26,mix(sky,haze,.43));
            dot(253,177,49,mix(ridge,sun,.69));box(204,173,98,52,ink);
            line(238,170,275,134,ink,16);line(248,165,305,106,ink,12);
            line(252,164,307,110,haze,2);line(300,101,311,112,sun,7);
            box(199,167,108,7,ink);box(200,168,106,1,sun);
            for(int i=0;i<5;i++)box(215+i*17,181,5,9,sun);
            for(int i=0;i<21;i++)pine(327+n(86),226,n(98),ink);
            sprite(80,38,GLIDE,362,56,-211,73,0,.53,3,.97,()->{
                for(int i=0;i<14;i++)line(-29+i*4,10-i*1.4,-25+i*4,8.6-i*1.4,a(sun,1-i/14.),1.4-i*.07);
                dot(-29,10,1.75,white);
            });
        }
    }
    void railway(){
        solar(145,129,34);mountains(mix(sky,haze,.43),3,103,158,133,165,154,117,165);
        mountains(mix(ink,ridge,.41),4,130,175,202,187,159,197,162);
        for(int i=0;i<7;i++){
            int x=i*66;
            box(x,174,11,164,ink);g.setStroke(ink);g.setLineWidth(11);
            g.strokeArc(x+5,179,66,108,0,180,javafx.scene.shape.ArcType.OPEN);
        }
        box(0,168,400,13,ink);box(0,168,400,2,sun);
        sprite(274,92,SWAY,219,124,67,0,0,.19,1,1,()->{
            for(int i=0;i<30;i++)dot(-112+i*3,-5-sqrt(i)*5+n(6),5+i*.21,a(sun,.35-i*.01));
            for(int i=0;i<4;i++){
                int x=-64+i*49;
                box(x,19,46,21,ink);box(x-1,17,48,3,ink);
                for(int j=0;j<5;j++)box(x+4+j*8,24,5,8,sun);
            }
            box(-124,24,56,16,ink);box(-116,9,8,16,ink);box(-120,7,16,5,ink);
            box(-88,12,19,26,ink);box(-92,10,28,3,ink);box(-84,16,10,8,sun);
            for(int i=0;i<5;i++)dot(-118+11*i,39,5,ink);
            dot(-124,28,3,sun);glow(-124,28,12,sun);
        });
        for(int i=0;i<31;i++){double x=n(56);pine(i%2==0?x:400-x,234,42+n(87),ink);}
        birds();
    }
}
