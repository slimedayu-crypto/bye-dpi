package dev.luma;

import android.content.res.AssetManager;
import android.graphics.*;
import java.io.*;

/** Native playback of layers created by the JavaFX artboard, without frame sequences. */
final class LivingScene {
    private final Bitmap[] sprites;
    private final Track[] tracks;
    private final Paint brush=new Paint(Paint.FILTER_BITMAP_FLAG|Paint.ANTI_ALIAS_FLAG);
    final int size;

    LivingScene(AssetManager assets,String folder) throws IOException {
        int memory=0;
        try (DataInputStream in=new DataInputStream(new BufferedInputStream(assets.open(folder+"scene.bin")))) {
            if (in.readInt()!=0x4c465802) throw new IOException("Unsupported scene");
            int count=in.readUnsignedShort();
            if (count<1 || count>128) throw new IOException("Invalid layer count");
            sprites=new Bitmap[count];tracks=new Track[count];
            for (int i=0;i<count;i++) {
                tracks[i]=new Track(in);
                int n=in.readInt();
                if (n<1 || n>1048576) throw new IOException("Invalid layer size");
                byte[] png=new byte[n];
                in.readFully(png);
                Bitmap b=BitmapFactory.decodeByteArray(png,0,n);
                if (b==null) throw new IOException("Undecodable layer");
                b.prepareToDraw();
                sprites[i]=b;memory+=b.getAllocationByteCount();
            }
        }
        size=memory;
    }

    void draw(Canvas c,double seconds,float power) {
        for(int i=0;i<tracks.length;i++){
            Track t=tracks[i];t.seek(seconds,power);
            if(t.opacity<.004f) continue;
            Bitmap b=sprites[i];
            c.save();
            c.translate(t.cx,t.cy);
            if(t.rotation!=0)c.rotate(t.rotation);
            c.scale(.5f*t.scale,.5f*t.scale);
            brush.setAlpha(Math.round(t.opacity*255));
            c.drawBitmap(b,-b.getWidth()*.5f,-b.getHeight()*.5f,brush);
            c.restore();
        }
    }
}
