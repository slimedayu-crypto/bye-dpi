package dev.luma;

import java.io.*;
import static java.lang.Math.*;

/** Shared by the JavaFX timeline and the Android compositor. Coordinates are in a 400x330 stage. */
final class Track {
    static final int SWAY=0, PASS=1, ORBIT=2, TWIRL=3, PULSE=4, GLIDE=5;
    // Each sprite has its own response to the connection, independent of its phase.
    static final int AMBIENT=0, LIFT=1, IGNITE=2, UNFOLD=3, DEPART=4, SURFACE=5, SWELL=6;
    private final int type, response;
    private final float x,y,dx,dy,angle,phase,turns,alpha;
    float cx,cy,rotation,opacity,scale;
    Track(int type,int response,float x,float y,float dx,float dy,float angle,float phase,float turns,float alpha) {
        this.type=type;this.response=response;this.x=x;this.y=y;this.dx=dx;this.dy=dy;
        this.angle=angle;this.phase=phase;this.turns=turns;this.alpha=alpha;
    }
    Track(DataInput in) throws IOException {
        this(in.readUnsignedByte(),in.readUnsignedByte(),in.readFloat(),in.readFloat(),in.readFloat(),in.readFloat(),
                in.readFloat(),in.readFloat(),in.readFloat(),in.readFloat());
    }
    void write(DataOutput out) throws IOException {
        out.writeByte(type);out.writeByte(response);out.writeFloat(x);out.writeFloat(y);out.writeFloat(dx);out.writeFloat(dy);
        out.writeFloat(angle);out.writeFloat(phase);out.writeFloat(turns);out.writeFloat(alpha);
    }
    void seek(double seconds,float power) {
        double t=seconds*turns/24+phase;
        float u=(float)(t-floor(t));
        float s=(float)sin(t*2*PI),c=(float)cos(t*2*PI);
        opacity=alpha;scale=1;
        switch (type) {
            case PASS,GLIDE -> {
                cx=x+dx*u+(type==PASS?6*s:0); cy=y+dy*u+(type==PASS?3*c:0);
                rotation=angle*s;
                opacity*=min(1,min(u,1-u)*6);
            }
            case ORBIT,TWIRL -> {
                cx=x+dx*c; cy=y+dy*s;
                rotation=type==TWIRL?angle*u:angle*s;
            }
            case PULSE -> {
                cx=x+dx*s;cy=y+dy*c;rotation=0;
                opacity*=.56f+.44f*s;scale=1+angle*s;
            }
            default -> {cx=x+dx*s;cy=y+dy*c;rotation=angle*s;}
        }
        float rest=1-power;
        switch(response) {
            case LIFT -> {cy+=rest*(48+y*.23f); scale*=1-.26f*rest;}
            case IGNITE -> opacity*=power;
            case UNFOLD -> {scale*=.55f+.45f*power;rotation-=rest*42;opacity*=.62f+.38f*power;}
            case DEPART -> {cx-=rest*115; opacity*=power;}
            case SWELL -> cy+=rest*101;
            case SURFACE -> {cy+=rest*36;opacity*=.36f+.64f*power;}
            default -> opacity*=.53f+.47f*power;
        }
    }
}
