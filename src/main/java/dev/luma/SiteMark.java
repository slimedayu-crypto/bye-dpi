package dev.luma;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/** Small, self-contained service pictograms for the target picker. */
@android.annotation.SuppressLint("ViewConstructor")
final class SiteMark extends View {
    private static final int[] COLORS={0xff15151b,0xffec3249,0xff239ad9,0xffde4870,
            0xff6368ed,0xff16b972,0xff9457ef,0xfff4612e};
    private final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path=new Path();
    private final int id;
    private final Shader gradient;
    SiteMark(Context c,int id) {
        super(c);this.id=id;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        pen.setStrokeCap(Paint.Cap.ROUND);pen.setStrokeJoin(Paint.Join.ROUND);
        gradient=id==3?new LinearGradient(7,27,21,0,0xfffa913f,0xff9828d4,Shader.TileMode.CLAMP):null;
    }
    @Override protected void onDraw(Canvas c) {
        c.scale(getWidth()/28f,getHeight()/28f);
        pen.setStyle(Paint.Style.FILL);pen.setColor(COLORS[id]);pen.setShader(gradient);
        c.drawRoundRect(0,0,28,28,9,9,pen);
        pen.setShader(null);pen.setColor(Color.WHITE);pen.setStrokeWidth(2);
        path.rewind();
        switch (id) {
            case 0:
                pen.setStrokeWidth(3);
                for(int i=0;i<3;i++){
                    c.save();
                    if(i==0) c.translate(-1,-.7f);
                    if(i==1) c.translate(1,.7f);
                    pen.setColor(i==0?0xff40e0e3:i==1?0xffff3864:Color.WHITE);
                    c.drawCircle(11,18,3.4f,pen);c.drawLine(13,18,13,7,pen);
                    c.drawLine(13,7,19,10,pen);c.restore();
                }
                break;
            case 1:
                path.moveTo(11,8);path.lineTo(20,14);path.lineTo(11,20);path.close();c.drawPath(path,pen);break;
            case 2:
                path.moveTo(5,14);path.lineTo(22,7);path.lineTo(19,21);
                path.lineTo(12,16);path.lineTo(18,11);path.lineTo(10,16);path.close();c.drawPath(path,pen);break;
            case 3:
                pen.setStyle(Paint.Style.STROKE);
                c.drawRoundRect(6,6,22,22,5,5,pen);c.drawCircle(14,14,3.6f,pen);
                pen.setStyle(Paint.Style.FILL);c.drawCircle(19,9.5f,1,pen);break;
            case 4:
                c.drawRoundRect(5,9,23,20,6,6,pen);
                pen.setColor(COLORS[id]);c.drawCircle(11,14,1.5f,pen);c.drawCircle(17,14,1.5f,pen);break;
            case 5:
                pen.setStyle(Paint.Style.STROKE);c.drawCircle(14,13.5f,8,pen);
                c.drawLine(7,18,6,22,pen);c.drawLine(6,22,11,21,pen);
                c.drawArc(11,7,21,17,92,85,false,pen);break;
            case 6:
                pen.setStyle(Paint.Style.STROKE);
                path.moveTo(7,6);path.lineTo(22,6);path.lineTo(22,16);path.lineTo(18,20);
                path.lineTo(13,20);path.lineTo(10,23);path.lineTo(10,20);path.lineTo(7,20);path.close();
                c.drawPath(path,pen);c.drawLine(13,11,13,15,pen);c.drawLine(17,11,17,15,pen);break;
            default:
                c.drawOval(5,10,23,22,pen);c.drawLine(14,11,16,6,pen);
                c.drawLine(16,6,20,7,pen);c.drawCircle(20,7,1.6f,pen);
                pen.setColor(COLORS[id]);c.drawCircle(11,15,1.6f,pen);c.drawCircle(17,15,1.6f,pen);
        }
    }
}
