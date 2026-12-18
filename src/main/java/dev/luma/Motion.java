package dev.luma;

import android.animation.ValueAnimator;
import android.content.Context;
import android.os.PowerManager;
import android.view.*;
import android.view.animation.*;

final class Motion {
    static final Interpolator EASE=new PathInterpolator(.2f,0f,0f,1f);
    static boolean enabled(Context c,Prefs prefs) {
        return prefs.bool("motion",true) && ValueAnimator.areAnimatorsEnabled() &&
                !c.getSystemService(PowerManager.class).isPowerSaveMode();
    }

    // Leave clicks, accessibility and scroll interception with the platform.
    @android.annotation.SuppressLint("ClickableViewAccessibility")
    static final View.OnTouchListener PRESS=(v,event)->{
        int action=event.getActionMasked();
        if (v.getContext() instanceof Screen s && !s.motion) return false;
        if (action==MotionEvent.ACTION_DOWN || action==MotionEvent.ACTION_UP || action==MotionEvent.ACTION_CANCEL) {
            boolean down=action==MotionEvent.ACTION_DOWN;
            float factor=down?(v.getWidth()>v.getHeight()*2?.983f:.945f):1;
            v.animate().scaleX(factor).scaleY(factor).setDuration(down?85:180).setInterpolator(EASE).start();
        }
        return false;
    };

    static void enter(View v,float offset) {
        v.setTranslationY(offset);
        v.setAlpha(.65f);
        v.animate().translationY(0).alpha(1).setDuration(225).setInterpolator(EASE).start();
    }
    private Motion() {}
}
