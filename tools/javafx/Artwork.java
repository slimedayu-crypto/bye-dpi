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
    final boolean on;
    final Weather weather;
    final Random rnd;
    final Color accent,sky,haze,sun,ridge,ink,white=Color.WHITE;
    GraphicsContext g;
    Artwork(Studio.Board board,int id,String[] palette,boolean on) {
        this.board=board;this.id=id;rnd=new Random(451+id);
        this.on=on;
        weather=new Weather(id);
        Color blue=Color.web("#172657"), moon=Color.web("#99c5ff");
        accent=Color.web(palette[3]);
        sky=on?Color.web(palette[4]):mix(Color.web("#060d28"),Color.web(palette[4]),.21);
        haze=on?Color.web(palette[5]):mix(blue,Color.web(palette[5]),.45);
        sun=on?Color.web(palette[6]):mix(moon,Color.web(palette[6]),.19);
        ridge=on?Color.web(palette[7]):mix(blue,Color.web(palette[7]),.41);
        ink=on?Color.web(palette[8]):mix(Color.web("#080f22"),Color.web(palette[8]),.35);
        g=context(on?board.active:board.backdrop);
    }
    GraphicsContext context(Canvas c){
        GraphicsContext ctx=c.getGraphicsContext2D();
        if(c==board.active || c==board.backdrop)ctx.scale(Studio.WIDTH/400.,Studio.HEIGHT/330.); else ctx.scale(2,2);ctx.setLineCap(StrokeLineCap.ROUND);return ctx;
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
        if(!on)return;
        int response=switch(id) {
            case 25 -> LIFT;
            case 1,13 -> w>400?IGNITE:AMBIENT;
            case 3,31 -> w>100?DEPART:IGNITE;
            case 2,14 -> w==42?SURFACE:AMBIENT;
            case 6,18 -> DEPART;
            case 7,19,30,34 -> mode==TWIRL?UNFOLD:IGNITE;
            case 5,17,8,20,9,21,26 -> w>100?SURFACE:AMBIENT;
            case 32 -> w>100?SWELL:IGNITE;
            case 10,22 -> w>100?IGNITE:AMBIENT;
            case 0,12,24,28 -> mode==PULSE?IGNITE:AMBIENT;
            case 35,27,11,23,29 -> IGNITE;
            default -> AMBIENT;
        };
        board.add(layer,new Track(mode,response,(float)x,(float)y,(float)dx,(float)dy,(float)rot,(float)phase,(float)cycles,(float)alpha));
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
        if(!on){
            double m=min(19,r*.56);
            glow(x,y,m*5,a(sun,.39));glow(x,y,m*2,a(sun,.49));
            // Two curved edges of a crescent leave a clear window on the moving sky.
            g.save();g.translate(x,y);g.rotate(-28);
            g.beginPath();g.moveTo(0,-m);
            g.bezierCurveTo(-1.49*m,-.64*m,-1.18*m,1.14*m,.26*m,.93*m);
            g.bezierCurveTo(-.65*m,.57*m,-.71*m,-.38*m,0,-m);
            g.closePath();g.setFill(grad(-m,m,white,sun));g.fill();g.restore();
            return;
        }
        glow(x,y,r*3.3,a(sun,.69));glow(x,y,r*1.36,a(sun,.85));
        dot(x,y,r,grad(y-r,y+r,white,sun));
    }
    void mountains(Color col,double rough,double... heights){
        // Build a silvery ridgeline and rock striations from one height field.
        int w=Studio.WIDTH,h=Studio.HEIGHT;
        int[] data=new int[w*h];
        double step=400./(heights.length-1);
        boolean alpine=id==0||id==1||id==12||id==13||id==24||id==28||id==31;
        int shade=Weather.rgb(mix(col,ink,.52)), stone=Weather.rgb(col);
        int snow=Weather.rgb(mix(sun,white,.32)),mist=Weather.rgb(mix(haze,sun,.12));
        double seed=heights[0]*.166;
        for(int i=0;i<w;i++){
            double x=i*400./w;
            int k=(int)(x/step);
            double slope=(heights[k+1]-heights[k])/step;
            double ridgeY=heights[k]+slope*(x-k*step)+rough*(weather.fbm(x*.071,seed,6)-.5)*6.4;
            double local=x-k*step;
            double before=k==0?slope:(heights[k]-heights[k-1])/step;
            double after=k+2==heights.length?slope:(heights[k+2]-heights[k+1])/step;
            double normal=slope+(before-slope)*max(0,.5-local/step)
                         +(after-slope)*max(0,local/step-.5);
            double sunward=tanh((220-x)*.04)*normal;
            for(int j=max(0,(int)(ridgeY*h/330));j<h;j++){
                double y=j*330./h,dist=y-ridgeY;
                if(dist>92){data[i+j*w]=shade;continue;}
                double xt=x+dist*.43*normal+(weather.noise(x*.12,y*.13)-.5)*2.8;
                double cracks=weather.fbm(xt*.19,y*.047+seed,6);
                double strata=weather.fbm(x*.125+seed+cracks*.61,y*.081+cracks*.89,5);
                double light=Weather.clamp((strata-.45)*3+(cracks-.42)*2.45+sunward*.43);
                light*=.78+.22*weather.noise(xt*1.12,y*.46);
                double frost=alpine?Weather.clamp((139+19*(cracks-.5)-y-dist*.1)*.14):0;
                int color=Weather.mix(shade,stone,.28+light*.82);
                color=Weather.mix(color,snow,(.1+frost*.74)*light+max(0,1-dist*.45)*.39);
                data[i+j*w]=Weather.mix(color,mist,Weather.clamp(dist/66)*.37);
            }
        }
        var image=new javafx.scene.image.WritableImage(w,h);
        image.getPixelWriter().setPixels(0,0,w,h,javafx.scene.image.PixelFormat.getIntArgbInstance(),data,0,w);
        g.drawImage(image,0,0,400,330);
    }
    void pine(double x,double y,double h,Color col){
        line(x,y,x,y-h,col,h*.019);
        int count=h<25?9:30;
        for(int i=1;i<=count;i++){
            double u=(double)i/count;
            double width=h*(.02+.14*u)*(.4+n(.75)),top=y-h+u*h*.94;
            shape(col,x,top-h*.14,x+width,top,x,top-h*.032,x-width*.89,top+h*.018);
            if(h<25) continue;
            for(int side=-1;side<=1;side+=2) {
                double end=x+side*width*(.73+n(.57)),tip=top+n(h*.042);
                line(x,top-.064*h,end,tip,col,.74);
                for(int j=0;j<5;j++) {
                    double t=j*.17,xx=x+(end-x)*t,yy=top-.062*h+(tip-top+.062*h)*t;
                    line(xx,yy,xx+side*h*.029,yy+n(h*.054),col,.79);
                }
            }
        }
    }
    void lake(double y,double x) {
        weather.mirror(this,y,x);
        for(int i=0;i<770;i++) {
            double xx=n(400),yy=y+n(85);
            box(xx,yy,n(14),n(.57)+.17,a(abs(xx-x)<n(55)?sun:ridge,.09+n(.38)));
        }
        for(int i=0;i<12;i++){
            double w=4+n(20);
            sprite(36,4,PULSE,x-26+n(52),y+2+n(30),7,1,.15,n(1),5+rnd.nextInt(4),.76,()->box(-w/2,-.39,w,.78,sun));
        }
    }
    void finishing() {
        // Side light, distant fireflies and a vignette preserve the space for controls.
        g.setFill(new RadialGradient(0,0,200,148,248,false,CycleMethod.NO_CYCLE,
            new Stop(0,a(ink,0)),new Stop(.61,a(ink,0)),new Stop(1,a(ink,.51))));
        g.fillRect(0,0,400,330);
        if(id==6||id==18)return;
        for(int i=0;i<104;i++) {
            double x=n(400),y=70+n(174),size=.19+n(.7);
            if(i%13==0)glow(x,y,4.3,a(sun,.26));
            dot(x,y,size,a(sun,.12+n(.55)));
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
        weather.sky(this,false);
        stars(145);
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
        finishing();
        box(0,0,400,88,grad(0,88,a(ink,.85),a(ink,0)));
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
                        box(k,-78,1.3,78+y,grad(-70,y,a(tint,0),a(tint,.37+.28*cos(k*.044+row)+.1*sin(k*.37))));
                        box(k,y,1.3,12,grad(y,y+12,a(tint,.41+.22*cos(k*.044+row)),a(tint,0)));
                    }
                });
            }
        }
        double x=north?242:233;
        solar(x,north?115:137,north?17:31);
        mountains(mix(haze,ridge,.45),5,154,184,154,184,162,132,177,169,180,152,186);
        mountains(ridge,5,145,141,106,145,122,161,168,179,159,139,103,132,115);
        mountains(mix(ridge,ink,.48),2,138,161,185,190,203,198,179,167,149);
        for(int i=0;i<260;i++){
            double u=n(400);pine(u,207-abs(u-191)*.19,5+n(13),mix(ridge,ink,.6));
        }
        for(int k=0;k<155;k++) {
            double xx=n(400),y=183+n(25);
            oval(xx,y,11+n(33),1+n(6),a(haze,.046));
        }
        lake(202,x);
        for(int d=0;d<2;d++){
            g.save();if(d==1){g.translate(400,0);g.scale(-1,1);}
            for(int row=0;row<=1;row++){
                double w=159-row*46;
                Color col=mix(ink,ridge,.27-row*.23);
                double bank=221+row*26;
                shape(col,0,190+row*21,w,bank,0,255+row*30);
                for(int k=0;k<170;k++){
                    double t=n(1),xx=w*t,yy=bank+(1-t)*32;
                    oval(xx,yy-n(4),2+n(9),.8+n(3),col);
                    box(xx,yy+n(5),n(14),.4,a(col,.82));
                }
                for(int i=0;i<w;i+=4){
                    double h=6+pow(1-i/w,2)*(41+n(79));
                    pine(i,200+i*.15+row*28,h,col);
                }
            }
            g.restore();
        }
        if(id==0 || id==13){
            shape(ink,75,208,165,213,172,216,140,218,75,224);
            for(int k=0;k<45;k++)oval(94+n(64),213+n(3),3+n(6),n(3),ink);
            box(119,198,38,16,ink);
            for(int k=0;k<7;k++)line(119,200+k*2,157,200+k*2,a(haze,.15),.45);
            shape(mix(ridge,ink,.72),115,202,132,184,152,185,163,201);
            shape(ink,115,202,132,184,147,202);
            box(146,183,4,9,ink);
            line(115,202,132,184,sun,.9);line(132,184,152,185,sun,.8);
            for(int i=0;i<5;i++) {
                int xx=122+i*7;
                box(xx,203,4,6,on?sun:mix(ridge,ink,.48));box(xx+2,203,.6,6,ink);
                if(on)glow(xx+2,206,7,a(sun,.49));
            }
            for(int i=0;i<37;i++){
                double yy=215+n(26);
                box(131+n(21),yy,n(7),.5,a(sun,on?.71:.12));
            }
            sprite(52,52,PULSE,137,207,0,0,.25,.15,6,.77,()->glow(0,0,25,sun));
        }
        if(id==12 || id==13) {
            for(int i=0;i<24;i++)
                sprite(6,6,PASS,n(380),54,20,177,0,n(1),2+rnd.nextInt(3),.75,()->dot(0,0,.65+n(1.1),white));
        } else if(north) for(int i=0;i<8;i++)twinkle(30+n(330),59+n(50),2.6,.9);
        else birds();
    }
    void space(){
        weather.sky(this,true);stars(750);
        for(int i=0;i<12;i++)twinkle(10+n(380),51+n(72),2.6,.95);
        glow(200,153,154,haze);
        if(id==11 || id==23){
            glow(199,155,126,sun);
            for(int k=0;k<(on?1220:106);k++){
                double q=k*.037,r=85+n(37);
                line(200+cos(q)*68,155+sin(q)*68,200+r*cos(q),155+r*sin(q),a(sun,n(.32)),.8);
            }
            dot(200,155,72,sun);dot(on?201:219,on?154:143,70,ink);
            if(on) {
                for(int k=0;k<420;k++){
                    double r=72+n(4),t=n(2*PI);
                    dot(200+cos(t)*r,155+sin(t)*r,n(1.1),a(sun,.86));
                }
                glow(251,104,29,a(sun,.92));glow(251,104,9,white);
            }
            for(int k=0;k<3;k++) ring(200,155,86+16*k,a(sun,.27-k*.06),.68);
            for(int i=0;i<2;i++) sprite(76,76,ORBIT,200,155,71,71,0,i*.5,1,1,()->{
                glow(0,0,37,a(sun,.76));glow(0,0,14,white);dot(0,0,2,white);
            });
        }else{
            g.save();g.translate(200,155);g.rotate(id==14?17:-19);
            for(int pass=0;pass<2;pass++){
                for(int i=0;i<62;i++){
                    double r=111+i*1.09;
                    g.setLineWidth(.8);g.setStroke(a(i%3==0?haze:sun,(on?1:.22)*(i>30&&i<36?.04:.28+n(.6))));
                    g.strokeArc(-r,-r*.22,r*2,r*.44,pass*180,180,javafx.scene.shape.ArcType.OPEN);
                }
                if(pass==0){
                    dot(0,0,71,new RadialGradient(0,0,-44,-54,132,false,CycleMethod.NO_CYCLE,new Stop(0,sun),new Stop(.33,haze),new Stop(.61,ridge),new Stop(1,sky)));
                    for(int i=0;i<225;i++){
                        double y=n(140)-70,w=sqrt(71*71-y*y);
                        g.setLineWidth(.15+n(1.2));
                        g.setStroke(a(i%3==0?sky:sun,.033+n(.116)));
                        g.beginPath();g.moveTo(-w,y);g.quadraticCurveTo(0,y+(71-abs(y))*.19,w,y);g.stroke();
                    }
                    dot(0,0,71,new RadialGradient(0,0,-48,-49,118,false,CycleMethod.NO_CYCLE,
                        new Stop(0,a(ink,0)),new Stop(.59,a(ink,.07)),new Stop(1,a(ink,on?.68:.97))));
                    ring(0,0,71,a(sun,on?.53:.2),.71);
                    if(on)glow(-43,-56,17,a(sun,.45));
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
        if(on && id!=35)for(int i=0;i<8;i++){
            double half=sqrt(47*47-i*i*36);
            box(208-half,136+6*i,2*half,1+i*.31,a(haze,.85));
        }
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
            Color wall=mix(col,sky,.41);
            box(x,y,w,332-y,grad(y,270,col,ink));
            box(x<200?x:x+w*.72,y,w*.28,332-y,wall);
            for(int k=0;k<4;k++)box(x+w*k*.25,y,1,242-y,a(ink,.29));
            line(x,y,x+w,y,a(sun,on?.78:.29),.85);
            if((int)x%3==0) {
                box(x+2,y-4,w*.45,4,wall);
                if(on) {
                    double sign=x+(x<200?w-5:2);
                    box(sign,y+9,4,17,haze);
                    glow(sign+2,y+16,18,a(haze,.68));
                    for(int k=0;k<4;k++)box(sign+.8,y+10+4*k,2.4,2,sun);
                }
            }
            if(n(1)<.33) {line(x+4,y,x+4,y-21,col,1.5);twinkle(x+4,y-21,1.7,.96);}
            for(double xx=x+3;xx<x+w-2;xx+=4)for(double yy=y+6;yy<265;yy+=6)
                if(n(1)>.68)box(xx,yy,1.58,2.4,a(n(1)>.59?sun:haze,(on?.54:.09)+n(on?.46:.21)));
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
                g.setLineWidth(.87);g.setStroke(a(sun,.81));g.stroke();
                for(int k=0;k<31;k++){
                    double yy=y+k*.91;
                    g.beginPath();g.moveTo(-2,yy);
                    g.bezierCurveTo(155,yy+76,251,yy-85,404,yy+9);
                    g.setLineWidth(.39);g.setStroke(a(sun,.26-k*.008));g.stroke();
                }
                g.restore();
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
        weather.sky(this,true);glow(201,163,185,a(haze,.59));
        if(id==5 || id==17){
            for(int i=0;i<5;i++)ring(200,163,24+i*19,a(sun,.17),.8);
            for(int i=1;i<80;i++){
                double x=5*i,h=4+pow(abs(sin(i*.124)),2)*(8+n(75))*(on?1:.086);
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
            ring(200,158,49,sun,.73);
            if(on) {
                glow(200,158,36,sun);
                for(int k=0;k<6;k++){
                    double x=48+n(304),y=79+n(124);
                    line(200,158,x,y,a(sun,.59),.61);
                    ring(x,y,3.3,sun,.85);dot(x,y,1.4,sun);glow(x,y,9,a(sun,.68));
                }
            }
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
            if(on) box(212-r,81+i,2*r,i>60?3:5,sun);
            else if(i<85)box(212-r*.58,81+i,4+abs(i-41)*.28,5,sun);
        }
        for(int j=0;j<3;j++)for(int x=0;x<400;x+=8){
            double y=8*(int)(20+4*j+3*sin(x*.031+j)+n(1.82));
            box(x,y,8,334-y,mix(ridge,ink,j*.44));
        }
        for(int j=0;j<3;j++){
            int x=(id==18?91:249)+j*21,y=j==1?132:148;
            box(x,y,19,72,ink);for(int k=0;k<3;k++)box(x+k*7,y-6,5,6,ink);
            for(int k=0;k<6;k++) {
                box(x+4+10*(k%2),y+6+11*(k/2),3,6,on?sun:ridge);
                box(x+1,y+13+11*(k/2),16,2,mix(ridge,ink,.55));
            }
            box(x+8,y-22,2,19,ink);
            box(x+10,y-22,13,7,haze);
        }
        if(on)for(int k=0;k<6;k++) {
            double x=29+n(335),y=67+n(85);
            sprite(53,48,PULSE,x,y,3,5,.37,n(1),2,1,()->{
                for(int i=0;i<13;i++){
                    double t=2*i*PI/13;
                    box(17*cos(t),17*sin(t),3,3,sun);
                    box(11*cos(t),11*sin(t),2,2,accent);
                }
            });
        }
        for(int i=0;i<7;i++)sprite(59,24,GLIDE,-28,59+n(60),456,0,0,i/7.,1+i%2,.72,()->{
            box(-23,0,46,5,sun);box(-13,-5,26,5,sun);box(-8,-10,11,6,sun);
        });
    }
    void jewel(){
        weather.sky(this,true);glow(200,154,164,a(haze,.67));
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
                    if(row==0) {
                        for(int k=0;k<1500;k++){
                            double t=n(1),u=1-t;
                            double x=-245*u*u*u-3*139*u*u*t+24*u*t*t+22*t*t*t;
                            double y=-91*u*u*u-291*u*u*t-321*u*t*t-25*t*t*t;
                            double r=1+n(10);
                            dot(x+n(14)-7,y+n(r*2)-r,n(2.3),a(sun,.38+n(.61)));
                        }
                    }
                    if(row%3==1)for(int k=0;k<135;k++){
                        double t=n(1);
                        oval(12+221*t,22-17*t+n(4),n(5),.47,a(sun,n(.81)));
                    }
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
            box(288,70,3,13,ink);box(283,87,13,13,on?sun:sky);
            if(on)glow(289,94,31,sun);
            for(int i=0;i<5;i++)line(279,104+i*17,298,104+i*17,a(haze,.55),1);
            for(int i=0;i<7;i++)line(276+4*i,98,276+4*i,103,ink,.84);
            line(275,97,304,97,ink,1.2);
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
                double xx=j==0?x:411-x*.65;
                Color pink=mix(ridge,sun,n(.81));
                for(int k=0;k<12;k++)dot(xx+n(13)-6,y+j*36+n(12)-6,.6+n(2.2),mix(pink,white,n(.36)));
                if(i%8==0)glow(xx,y+j*36,7,a(sun,.24));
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
        if(on)for(int i=0;i<6;i++){
            double x=45+i*62,y=133+19*sin(x*.029);
            sprite(38,46,SWAY,x,y,2,5,6,i*.14,2,.88,()->{
                glow(0,0,18,a(sun,.92));oval(0,0,4.5,6,sun);
                box(-3,-7,6,1,ink);box(-3,6,6,1,ink);line(0,6,0,11,haze,1);
            });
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
                double r=3+n(7);
                Color face=mix(col,sun,.21);
                shape(col,x-14,y+22,x-6,y-h+11,x-r*.47,y-h,x+r*.47,y-h,x+6,y-h+14,x+15,y+24);
                shape(a(face,.8),x-14,y+22,x-6,y-h+11,x-r*.47,y-h,x-3,y-h+12,x-5,y+18);
                oval(x,y-h,r,r*.32,mix(ink,col,.5));
                for(int k=0;k<7;k++)line(x-5+n(7),y-h+9+n(14),x+n(12)-7,y+15,a(ink,.12),.42);
                if(j%4==1)for(int k=0;k<3;k++)box(x-3+k*2,y+5,1,1.4,on?sun:ink);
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
            for(int i=-4;i<=4;i++){
                double width=i*9.7;
                g.beginPath();g.moveTo(0,-40);
                g.bezierCurveTo(width,-40,width,6,width*.15,44);
                g.setLineWidth(.59);g.setStroke(a(ink,.48));g.stroke();
            }
            for(int i=-1;i<=1;i+=2)line(i*13,36,i*5,55,ink,.76);
            for(int i=0;i<3;i++)line(-5,56+i*2,5,56+i*2,a(sun,.67),.44);
            glow(-12,-16,23,a(sun,.4));box(-7,42,14,4,ink);
            glow(0,40,12,a(Color.ORANGE,.96));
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
            shape(on?Color.ORANGERED:ridge,111,229,151,154,213,164,245,230);
            shape(on?accent:haze,108,229,151,154,192,232);shape(on?sun:ink,142,233,151,167,182,231);
            for(int i=0;i<6;i++)line(154+10*i,157+i*1.49,194+i*9,230,a(ink,.23),.76);
            if(on)glow(165,202,56,a(sun,.64));
            line(151,154,213,164,sun,2);line(143,145,193,231,ink,2);
            line(157,145,102,231,ink,2);
            for(int j=0;j<11;j++)sprite(27,27,PULSE,71+n(245),133+n(87),14,9,.3,n(1),3+j%4,1,()->{
                glow(0,0,11,a(sun,.64));dot(0,0,1.73,sun);
            });
        }else{
            if(on) {
                dot(112,96,26,mix(sky,haze,.43));
                for(int i=0;i<9;i++) {
                    double x=77+n(169),y=73+n(65);
                    twinkle(x,y,2.7,.93);
                    if(i>0)line(x,y,164,125,a(sun,.53),.61);
                }
                shape(a(sun,.21),298,105,338,15,397,28,309,113);
            }
            dot(253,177,49,mix(ridge,sun,.69));box(204,173,98,52,ink);
            line(238,170,275,134,ink,16);line(248,165,305,106,ink,12);
            line(252,164,307,110,haze,2);line(300,101,311,112,sun,7);
            box(199,167,108,7,ink);box(200,168,106,1,sun);
            for(int i=0;i<5;i++)box(215+i*17,181,5,9,on?sun:ridge);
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
