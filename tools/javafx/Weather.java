package dev.luma;

import javafx.scene.image.*;
import javafx.scene.paint.Color;
import java.util.Random;
import static java.lang.Math.*;

/** Bake directional cloud light, star dust and water into the two backgrounds in Studio. */
final class Weather {
    private final float[] field=new float[256*256];
    private final int id;
    Weather(int id) {
        this.id=id;
        Random r=new Random(349*id+330);
        for(int i=0;i<field.length;i++) field[i]=r.nextFloat();
    }
    static double clamp(double x) {return max(0,min(1,x));}
    private static double ease(double t) {return t*t*(3-2*t);}
    static double lerp(double a,double b,double t){return a+(b-a)*t;}
    double noise(double x,double y) {
        int i=(int)floor(x),j=(int)floor(y);
        double u=ease(x-i),v=ease(y-j);
        int l=i&255,r=(i+1)&255,t=(j&255)<<8,b=((j+1)&255)<<8;
        return lerp(lerp(field[t+l],field[t+r],u),lerp(field[b+l],field[b+r],u),v);
    }
    double fbm(double x,double y,int n) {
        double f=0,amplitude=.52;
        for(int i=0;i<n;i++) {
            f+=amplitude*noise(x,y);
            double nx=1.94*x+.71*y+4;
            y=1.94*y-.71*x+27;
            x=nx; amplitude*=.49;
        }
        return f;
    }
    static int rgb(Color c) {
        return 0xff000000|((int)(c.getRed()*255)<<16)|((int)(c.getGreen()*255)<<8)|(int)(c.getBlue()*255);
    }
    static int mix(int a,int b,double u){
        int t=(int)(256*clamp(u)),v=256-t;
        return 0xff000000|((((a&0xff00ff)*v+(b&0xff00ff)*t)>>>8)&0xff00ff)
                |((((a&0xff00)*v+(b&0xff00)*t)>>>8)&0xff00);
    }
    void sky(Artwork art,boolean space) {
        final int w=Studio.WIDTH,h=Studio.HEIGHT;
        int[] pixels=new int[w*h];
        int top=rgb(art.sky),mid=rgb(art.haze),sun=rgb(art.sun),ink=rgb(art.ink);
        int violet=mix(top,0xff835ab5,art.on?.48:.37);
        int light=mix(sun,mid,.24);
        boolean north=id==1||id==13;
        int horizon=art.on?mix(mid,sun,.75):mix(mid,0xff9096ed,.33);
        if(north) horizon=mix(horizon,0xff35e0cd,.28);
        boolean galaxy=space||north||id==27||id==29||!art.on;
        for(int j=0;j<h;j++){
            double y=j*330./h;
            int c=space?mix(top,ink,y/330):
                y<100?mix(top,mix(mid,violet,art.on?.49:.59),y/100):
                    y<167?mix(mix(mid,violet,art.on?.49:.59),mid,(y-100)/67):mix(mid,horizon,(y-167)/42);
            for(int i=0;i<w;i++){
                double x=i*400./w;
                double f=fbm(x*.018,y*.045,6);
                double ribbon=y-146+(x-200)*(id%2==0?.32:-.37)+48*(f-.5);
                int color=c;
                if(galaxy) {
                    double veil=fbm(x*.032+12,ribbon*.036+23,6);
                    double mass=exp(-abs(ribbon)/31)*(veil*.88+f*.27);
                    color=mix(color,art.on?mid:violet,mass*.86);
                    color=mix(color,sun,mass*mass*1.5);
                    if(noise(i*1.37,j*4.7)>.946)
                        color=mix(color,0xfff8ffff,.08+mass*1.21);
                }
                if(!space && y<213) {
                    double band=fbm(x*.009+56,y*.055+f*.7,6);
                    double d=band*.78+f*.39-.596+sin(y*.137+x*.019)*.048;
                    double contour=clamp(d*12);
                    double opacity=clamp((213-y)/63)*(north?.25:art.on?.82:.64);
                    double rim=exp(-abs(d)*39);
                    int cloud=mix(mix(mid,top,.44+f*.54),light,
                            clamp(.09+rim*.8+max(0,y-78)*.005-d*1.58));
                    color=mix(color,cloud,opacity*contour);
                    color=mix(color,light,opacity*rim*.25);
                }
                double grain=noise(i*5.78,j*3.12)-.5;
                pixels[i+j*w]=mix(color,grain>0?-1:0xff000000,abs(grain)*.036);
            }
        }
        WritableImage image=new WritableImage(w,h);
        image.getPixelWriter().setPixels(0,0,w,h,PixelFormat.getIntArgbInstance(),pixels,0,w);
        art.g.drawImage(image,0,0,400,330);
    }

    // Warp only the reflected terrain along the direction of the waves.
    void mirror(Artwork art,double horizon,double source) {
        int w=Studio.WIDTH,top=(int)(horizon*Studio.HEIGHT/330),h=Studio.HEIGHT-top;
        PixelReader original=art.g.getCanvas().snapshot(null,null).getPixelReader();
        int[] pixels=new int[w*h];
        int dark=rgb(art.ink),tint=rgb(art.ridge),flare=rgb(art.sun);
        for(int j=0;j<h;j++) {
            double d=j/(double)h;
            for(int i=0;i<w;i++) {
                double ripples=fbm(i*.026,j*.64,4)-.44;
                int x=(int)max(0,min(w-1,i+ripples*(19+139*d)));
                int y=(int)max(0,min(top-1,top-1-j*.95+ripples*(29+163*d)));
                int col=mix(original.getArgb(x,y),tint,.26);
                double distance=abs(i-w*source/400.)/(14+d*160);
                double specular=clamp((ripples-.04)*7)*exp(-distance);
                col=mix(col,flare,specular*(art.on?1:.66));
                pixels[j*w+i]=mix(col,dark,d*.84+.08);
            }
        }
        WritableImage image=new WritableImage(w,h);
        image.getPixelWriter().setPixels(0,0,w,h,PixelFormat.getIntArgbInstance(),pixels,0,w);
        art.g.drawImage(image,0,horizon,400,331-horizon);
    }
}
