package dev.luma;

import android.animation.ValueAnimator;
import android.content.*;
import android.graphics.*;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.View;

/** Only the home scene owns a clock. No callbacks for thumbnails or cached tabs. */
@android.annotation.SuppressLint("ViewConstructor")
final class Atmosphere extends View implements Runnable {
    private final Scape base;
    private final Screen ui;
    private final Rect bounds=new Rect();
    private boolean visible, focused, running;
    private long last, elapsed;
    private float power, target, from;
    private long transitionStart;
    private static final long DURATION=1150;
    void connect(boolean on, boolean animate) {
        float next=on?1:0;
        if (next==target) return;
        target=next;
        if (animate && running && Motion.enabled(ui,ui.p)) {
            from=power;
            transitionStart=SystemClock.uptimeMillis();
        } else setPower(target);
    }
    private void setPower(float value) {
        power=value;
        base.power(value);
        invalidate();
    }
    private final BroadcastReceiver saver=new BroadcastReceiver() {
        @Override public void onReceive(Context context,Intent intent) {checkVisibility();}
    };
    Atmosphere(Screen screen,Scape source) {
        super(screen);
        ui=screen;
        base=source;source.overlay=this;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        focused=hasWindowFocus();
        ui.registerReceiver(saver,new IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED));
    }
    @Override protected void onDetachedFromWindow() {
        ui.unregisterReceiver(saver);
        visible=focused=false;
        setRunning(false);
        super.onDetachedFromWindow();
    }
    @Override public void onVisibilityAggregated(boolean shown) {
        super.onVisibilityAggregated(shown);
        visible=shown;
        checkVisibility();
    }
    @Override public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        focused=focus;
        checkVisibility();
    }
    @Override protected void onSizeChanged(int w,int h,int oldW,int oldH) {checkVisibility();}
    void checkVisibility() {
        boolean shown=visible && focused && isAttachedToWindow() && getLocalVisibleRect(bounds);
        if (!shown) setRunning(false);
        else setRunning(Motion.enabled(ui,ui.p));
    }
    private void setRunning(boolean active) {
        if (active==running) return;
        running=active;
        if (active) {
            last=SystemClock.uptimeMillis();
            postOnAnimation(this);
        } else {
            removeCallbacks(this);
            if(power!=target) setPower(target);
        }
    }
    boolean isPlaying() {return running;}
    @Override public void run() {
        if (!running) return;
        if (!ValueAnimator.areAnimatorsEnabled()) {setRunning(false);return;}
        long now=SystemClock.uptimeMillis();
        elapsed+=Math.min(80,now-last);
        last=now;
        if (power!=target) {
            float u=Math.min(1,(now-transitionStart)/(float)DURATION);
            setPower(u==1?target:from+(target-from)*u*u*(3-2*u));
        } else invalidate();
        // Sample the slow scenery around 30 Hz, independent of touch and UI animations.
        if(power!=target) postOnAnimation(this); else postOnAnimationDelayed(this,24);
    }
    @Override protected void onDraw(Canvas c) {
        LivingScene scene=base.layers();
        if(scene==null)return;
        base.placeLayers(c);
        scene.draw(c,(elapsed%24000)*.001,power);
    }
}
