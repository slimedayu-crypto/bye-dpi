package dev.luma;

import android.content.Context;
import android.graphics.*;
import android.content.res.AssetManager;
import java.io.*;
import android.util.LruCache;
import android.view.View;
import java.lang.ref.WeakReference;
import java.util.concurrent.*;

/** Reuse the same illustration across state changes, including the theme picker. */
@android.annotation.SuppressLint("ViewConstructor")
final class Scape extends View {
    static final int LIMIT=7*1024*1024;
    static final class Frame {
        final Bitmap base;
        final LivingScene motion;
        Frame(Bitmap base,LivingScene motion){this.base=base;this.motion=motion;}
        int bytes(){return base.getAllocationByteCount()+(motion==null?0:motion.size);}
    }
    private static final LruCache<Integer,Frame> cache=new LruCache<Integer,Frame>(LIMIT) {
        @Override protected int sizeOf(Integer key,Frame value) {return value.bytes();}
    };
    private static final ExecutorService worker=Executors.newSingleThreadExecutor(r->new Thread(()->{
        android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
        r.run();
    },"Luma art"));
    static void trim() {cache.evictAll();}
    private volatile Look look;
    private final boolean thumb;
    private final Paint paint=new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Rect dest=new Rect();
    private int key;
    private Frame image;
    Atmosphere overlay;
    LivingScene layers(){return image==null?null:image.motion;}
    private volatile boolean requested;

    Scape(Context context,Look look,boolean thumb) {
        super(context);
        this.look=look;this.thumb=thumb;
        key=look.index()*2+(thumb?1:0);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
    void bind(Look next) {
        if (next==look) return;
        requested=false;
        look=next;key=next.index()*2+(thumb?1:0);
        image=null;invalidate();
    }
    static Frame read(AssetManager assets,Look look,boolean thumb) throws IOException {
        String dir="art/"+look.index()+"/";
        try(InputStream file=assets.open(dir+(thumb?"tile.jpg":"base.jpg"))){
            Bitmap base=BitmapFactory.decodeStream(file);
            if(base==null) throw new IOException("Undecodable scene");
            base.prepareToDraw();
            return new Frame(base,thumb?null:new LivingScene(assets,dir));
        }
    }
    private static Frame render(AssetManager assets,Look look,boolean thumb,int key) {
        Frame frame=cache.get(key);
        if(frame!=null)return frame;
        try {
            frame=read(assets,look,thumb);
        } catch(IOException e) {
            android.util.Log.w("Luma","Artwork unavailable",e);
            Bitmap solid=Bitmap.createBitmap(1,1,Bitmap.Config.ARGB_8888);
            solid.eraseColor(look.sky);
            frame=new Frame(solid,null);
        }
        cache.put(key,frame);
        return frame;
    }
    private static void schedule(WeakReference<Scape> ref,Look look,boolean thumb,int key) {
        worker.execute(()->{
            Scape view=ref.get();
            if (view==null || view.look!=look || !view.requested) return;
            Frame b=render(view.getContext().getAssets(),look,thumb,key);
            view.post(()->{
                if (view.look!=look || !view.requested || !view.isAttachedToWindow()) return;
                view.requested=false;
                view.image=b;
                if(view.overlay!=null)view.overlay.invalidate();
                view.invalidate();
                if (!thumb && view.getContext() instanceof Screen s && s.motion) {
                    view.setAlpha(.48f);
                    view.animate().alpha(1).setDuration(230).setInterpolator(Motion.EASE).start();
                }
            });
        });
    }
    @Override protected void onDetachedFromWindow() {
        requested=false;
        animate().cancel();setAlpha(1);
        image=null;
        super.onDetachedFromWindow();
    }
    @Override protected void onSizeChanged(int w,int h,int oldW,int oldH) {
        if (thumb) {
            int width=Math.max(w,Math.round(h*400/330f)),height=Math.max(h,Math.round(w*330/400f));
            dest.set((w-width)/2,(h-height)/2,(w+width)/2,(h+height)/2);
        } else dest.set(0,0,w,h);
    }
    @Override protected void onDraw(Canvas canvas) {
        if (image==null) image=cache.get(key);
        if (image==null && !canvas.isHardwareAccelerated()) image=render(getContext().getAssets(),look,thumb,key);
        if (image==null) {
            canvas.drawColor(look.sky);
            if (!requested) {
                requested=true;
                schedule(new WeakReference<>(this),look,thumb,key);
            }
        } else canvas.drawBitmap(image.base,null,dest,paint);
    }
}
