package dev.luma;

import android.graphics.*;
import android.view.View;

/** One drawing surface even when all eight sites complete three rounds. */
@android.annotation.SuppressLint("ViewConstructor")
final class Meter extends View {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int gap;
    private final int[] colors;
    Meter(Screen ui,String series) {
        super(ui);
        gap=ui.dp(3);
        colors=new int[series.length()];
        for (int i=0;i<colors.length;i++) {
            char state=series.charAt(i);
            colors[i]=state=='+'?ui.a.accent:state=='~'?Look.alpha(ui.a.accent,134):state=='!'?0xffed6357:ui.a.line;
        }
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
    @Override protected void onDraw(Canvas c) {
        if (colors.length==0) return;
        float step=(getWidth()+gap)/(float)colors.length;
        for (int i=0;i<colors.length;i++) {
            paint.setColor(colors[i]);
            c.drawRoundRect(i*step,0,(i+1)*step-gap,getHeight(),gap,gap,paint);
        }
    }
}
