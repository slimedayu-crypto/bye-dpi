package dev.luma;

import android.graphics.*;
import android.view.View;

/** Decorative profile motif. Its shape identifies the strategy, not live measurements. */
@android.annotation.SuppressLint("ViewConstructor")
final class Wave extends View {
    final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    final Path[] curves=new Path[9];
    Wave(Screen ui,Strategy strategy) {
        super(ui);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.35f);
        p.setColor(ui.a.accent);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        for (int i=0;i<curves.length;i++) {
            Path curve=curves[i]=new Path();
            float offset=i-4, crest=18+strategy.ordinal()*3;
            curve.moveTo(0,29+offset);
            curve.cubicTo(21,29+offset*.3f,19,29-crest-offset*2.8f,36,29-offset*2);
            curve.cubicTo(54,29+crest+offset*3,54,29+offset*3,65,29+offset);
            curve.cubicTo(81,29-offset*3,76,29-crest*.6f-offset*2,100,29-offset*.6f);
        }
    }
    @Override protected void onDraw(Canvas c) {
        c.scale(getWidth()/100f,getHeight()/58f);
        for (int i=0;i<curves.length;i++) {p.setAlpha(240-43*Math.abs(4-i));c.drawPath(curves[i],p);}
    }
}
