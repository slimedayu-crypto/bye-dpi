package dev.luma;

import android.content.Context;
import android.graphics.*;
import android.os.*;
import android.util.LruCache;
import android.view.View;
import java.lang.ref.WeakReference;
import java.util.concurrent.*;

/** Reuse the same illustration across state changes, including the theme picker. */
@android.annotation.SuppressLint("ViewConstructor")
final class Scape extends View {
    static final int LIMIT=7*1024*1024;
    private static final LruCache<Integer,Bitmap> cache=new LruCache<Integer,Bitmap>(LIMIT) {
        @Override protected int sizeOf(Integer key,Bitmap value) {return value.getAllocationByteCount();}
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
    private Bitmap image;
    private volatile boolean requested;

    Scape(Context context,Look look,boolean thumb) {
        super(context);
        this.look=look;this.thumb=thumb;
        key=look.name.hashCode()*2+(thumb?1:0);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
    void bind(Look next) {
        if (next==look) return;
        requested=false;
        look=next;key=next.name.hashCode()*2+(thumb?1:0);
        image=null;invalidate();
    }
    private static Bitmap render(Look look,boolean thumb,int key) {
        Bitmap b=cache.get(key);
        if (b==null) {
            b=Bitmap.createBitmap(thumb?240:880,thumb?198:726,Bitmap.Config.ARGB_8888);
            Illustration art=look.art<12?new Landscape(look,thumb):new Vista(look,thumb);
            art.paint(new Canvas(b));
            b.prepareToDraw();
            cache.put(key,b);
        }
        return b;
    }
    private static void schedule(WeakReference<Scape> ref,Look look,boolean thumb,int key) {
        worker.execute(()->{
            Scape view=ref.get();
            if (view==null || view.look!=look || !view.requested) return;
            Bitmap b=render(look,thumb,key);
            view.post(()->{
                if (view.look!=look || !view.requested || !view.isAttachedToWindow()) return;
                view.requested=false;
                view.image=b;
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
        if (image==null && !canvas.isHardwareAccelerated()) image=render(look,thumb,key);
        if (image==null) {
            canvas.drawColor(look.sky);
            if (!requested) {
                requested=true;
                schedule(new WeakReference<>(this),look,thumb,key);
            }
        } else canvas.drawBitmap(image,null,dest,paint);
    }
}
