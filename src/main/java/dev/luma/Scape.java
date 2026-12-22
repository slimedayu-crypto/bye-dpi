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
    static final int LIMIT=12*1024*1024;
    static final class Frame {
        final Bitmap base,active;
        final LivingScene motion;
        Frame(Bitmap base,Bitmap active,LivingScene motion){this.base=base;this.active=active;this.motion=motion;}
        int bytes(){return base.getAllocationByteCount()+(active==null?0:active.getAllocationByteCount())+(motion==null?0:motion.size);}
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
    private volatile int key;
    private Frame image;
    private float power;
    void power(float amount) {
        if(power==amount) return;
        power=amount;
        invalidate();
    }
    Atmosphere overlay;
    LivingScene layers(){return image==null?null:image.motion;}
    private volatile boolean requested;

    Scape(Context context,Look look,boolean thumb) {
        super(context);
        this.look=look;this.thumb=thumb;
        key=look.index()*3+(thumb?1:0);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
    void preview(Look next,boolean connected) {
        int nextKey=next.index()*3+(connected?1:2);
        if(key==nextKey) return;
        requested=false;
        look=next;key=nextKey;
        image=null;invalidate();
    }
    static Frame read(AssetManager assets,Look look,boolean thumb) throws IOException {
        return read(assets,look,thumb,true);
    }
    static Frame read(AssetManager assets,Look look,boolean thumb,boolean connected) throws IOException {
        String dir="art/"+look.index()+"/";
        if(thumb) return new Frame(decode(assets,dir+(connected?"tile.jpg":"idle.jpg")),null,null);
        return new Frame(decode(assets,dir+"base.jpg"),decode(assets,dir+"active.jpg"),new LivingScene(assets,dir));
    }
    private static Bitmap decode(AssetManager assets,String path) throws IOException {
        try(InputStream file=assets.open(path)){
            Bitmap base=BitmapFactory.decodeStream(file);
            if(base==null) throw new IOException("Undecodable scene");
            base.prepareToDraw();
            return base;
        }
    }
    private static Frame render(AssetManager assets,Look look,boolean thumb,int key) {
        Frame frame=cache.get(key);
        if(frame!=null)return frame;
        try {
            frame=read(assets,look,thumb,key%3!=2);
        } catch(IOException e) {
            android.util.Log.w("Luma","Artwork unavailable",e);
            Bitmap solid=Bitmap.createBitmap(1,1,Bitmap.Config.ARGB_8888);
            solid.eraseColor(look.sky);
            frame=new Frame(solid,null,null);
        }
        cache.put(key,frame);
        return frame;
    }
    private static void schedule(WeakReference<Scape> ref,Look look,boolean thumb,int key) {
        worker.execute(()->{
            Scape view=ref.get();
            if (view==null || view.key!=key || !view.requested) return;
            Frame b=render(view.getContext().getAssets(),look,thumb,key);
            view.post(()->{
                if (view.key!=key || !view.requested || !view.isAttachedToWindow()) return;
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
        // Crop both layers to exactly the same viewport. Circles stay round on tall phones.
        float scale=Math.max(w/400f,h/330f);
        int width=Math.round(scale*400),height=Math.round(scale*330);
        int x=(w-width)/2,y=(h-height)/2;
        dest.set(x,y,x+width,y+height);
    }
    void placeLayers(Canvas canvas) {
        canvas.translate(dest.left,dest.top);
        canvas.scale(dest.width()/400f,dest.height()/330f);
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
        } else {
            if (image.active==null || power<1) canvas.drawBitmap(image.base,null,dest,paint);
            if (image.active!=null && power>0) {
                paint.setAlpha(Math.round(255*power));
                canvas.drawBitmap(image.active,null,dest,paint);
                paint.setAlpha(255);
            }
        }
    }
}
