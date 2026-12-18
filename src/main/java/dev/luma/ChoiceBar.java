package dev.luma;

import android.animation.ValueAnimator;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import java.util.function.IntConsumer;

/** The selected tab changes immediately, only its highlight is interpolated. */
@android.annotation.SuppressLint("ViewConstructor")
final class ChoiceBar extends LinearLayout {
    private final Screen ui;
    private final boolean nav;
    private final Look look;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextView[] titles;
    private final Glyph[] icons;
    private final ValueAnimator slide=new ValueAnimator();
    private float position;
    private int index=-1;
    ChoiceBar(Screen ui,String[] labels,Glyph.I[] symbols,boolean nav,int selected,IntConsumer tap) {
        super(ui);
        this.ui=ui;this.nav=nav;look=ui.a;
        setWillNotDraw(false);setBaselineAligned(false);setGravity(Gravity.CENTER_VERTICAL);
        ui.pad(this,nav?5:4,nav?7:4);
        setBackground(nav?ui.shape(look.bg,0,0):ui.shape(look.surface,look.radius,look.line));
        titles=new TextView[labels.length];
        icons=new Glyph[labels.length];
        for (int i=0;i<labels.length;i++) {
            int j=i;
            LinearLayout tab=ui.flex(this,nav?ui.col():ui.row(),Screen.W);
            tab.setMinimumHeight(ui.dp(nav?54:45));tab.setGravity(Gravity.CENTER);
            tab.setContentDescription(labels[i]);
            if (symbols!=null) {
                icons[i]=ui.icon(tab,symbols[i],nav?22:19,look.dim);
                ui.gap(tab,7);
            }
            TextView t=titles[i]=ui.add(tab,ui.label(labels[i],nav?11.5f:labels.length==2?15:13,look.dim,true),Screen.W,Screen.W);
            t.setGravity(Gravity.CENTER);
            if (!nav && labels.length>3) {
                t.setSingleLine();
                t.setAutoSizeTextTypeUniformWithConfiguration(10,13,1,android.util.TypedValue.COMPLEX_UNIT_SP);
                t.setHeight(ui.dp(34));
                t.setLayoutParams(ui.lp(Screen.F,34));
            }
            if (nav) {t.setMaxLines(2);t.setLetterSpacing(-.01f);}
            else ui.pad(t,2,6);
            ui.press(tab,0,look.radius,0,()->tap.accept(j));
        }
        slide.setDuration(245);slide.setInterpolator(Motion.EASE);
        slide.addUpdateListener(anim->{position=(float)anim.getAnimatedValue();invalidate();});
        select(selected,false);
    }
    void select(int next,boolean animated) {
        if (next==index) return;
        slide.cancel();
        boolean move=animated && ui.motion && index>=0 && isAttachedToWindow();
        index=next;
        for (int i=0;i<titles.length;i++) {
            boolean on=i==next;
            View tab=getChildAt(i);tab.setSelected(on);
            int ink=on?(nav?look.accent:look.onAccent):look.dim;
            titles[i].setTextColor(ink);
            if (icons[i]!=null) icons[i].tint(ink);
        }
        if (move) {slide.setFloatValues(position,next);slide.start();}
        else {position=next;invalidate();}
    }
    @Override protected void onDetachedFromWindow() {
        slide.cancel();position=index;
        super.onDetachedFromWindow();
    }
    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        float width=(getWidth()-getPaddingLeft()-getPaddingRight())/(float)titles.length;
        float x=getPaddingLeft()+width*(.5f+(getLayoutDirection()==LAYOUT_DIRECTION_RTL?titles.length-1-position:position));
        if (nav) {
            paint.setColor(look.line);c.drawRect(0,0,getWidth(),1,paint);
            paint.setColor(look.tint);
            float y=getChildAt(index).getTop()+icons[index].getTop()+icons[index].getHeight()*.5f;
            c.drawRoundRect(x-ui.dp(27),y-ui.dp(15),x+ui.dp(27),y+ui.dp(15),ui.dp(16),ui.dp(16),paint);
        } else {
            paint.setColor(look.accent);
            int r=ui.dp(Math.max(4,look.radius-4));
            c.drawRoundRect(x-width*.5f,getPaddingTop(),x+width*.5f,getHeight()-getPaddingBottom(),r,r,paint);
        }
    }
}
