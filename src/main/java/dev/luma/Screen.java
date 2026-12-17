package dev.luma;

import android.app.*;
import android.content.*;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.function.*;

import static android.view.Gravity.*;
import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
import static dev.luma.Glyph.I;
import static dev.luma.Look.*;

abstract class Screen extends Activity {
    static final int F=MATCH_PARENT,W=WRAP_CONTENT;
    Look a;
    Prefs p;
    LinearLayout body;
    ScrollView scroll;
    int dp(float x) { return Math.round(x*getResources().getDisplayMetrics().density); }
    void pad(View v,int x,int y) { v.setPadding(dp(x),dp(y),dp(x),dp(y)); }
    LinearLayout box(boolean horizontal) {
        LinearLayout b=new LinearLayout(this);
        b.setOrientation(horizontal?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
        b.setGravity(horizontal?CENTER_VERTICAL:START);
        return b;
    }
    LinearLayout row() { return box(true); }
    LinearLayout col() { return box(false); }
    LinearLayout.LayoutParams lp(int w,int h) {
        return new LinearLayout.LayoutParams(w>0?dp(w):w,h>0?dp(h):h);
    }
    <T extends View> T add(LinearLayout parent,T child,int w,int h) {
        parent.addView(child,lp(w,h));
        return child;
    }
    <T extends View> T add(LinearLayout parent,T child) { return add(parent,child,F,W); }
    <T extends View> T flex(LinearLayout parent,T child,int height) {
        LinearLayout.LayoutParams l=lp(0,height);
        l.weight=1; parent.addView(child,l); return child;
    }
    void gap(LinearLayout parent,int size) { add(parent,new Space(this),size,size); }
    GradientDrawable shape(int color,int radius,int border) {
        GradientDrawable d=new GradientDrawable();
        d.setColor(color); d.setCornerRadius(dp(radius));
        if (border!=0) d.setStroke(Math.max(1,dp(.85f)),border);
        return d;
    }
    void press(View v,int color,int radius,int border,Runnable run) {
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(alpha(a.text,45)),
                shape(color,radius,border),shape(-1,radius,0)));
        v.setOnClickListener(x->run.run());
        v.setFocusable(true);
    }
    TextView label(String s,float size,int color,boolean bold) {
        TextView t=new TextView(this);
        t.setText(s); t.setTextSize(size); t.setTextColor(color);
        t.setTypeface(Typeface.create(bold?"sans-serif-medium":"sans-serif",Typeface.NORMAL));
        t.setIncludeFontPadding(false); t.setLineSpacing(0,1.09f);
        t.setGravity(CENTER_VERTICAL); return t;
    }
    TextView header(LinearLayout parent,String s,int size) {
        TextView t=add(parent,label(s,size,a.text,true));
        t.setTypeface(a.title); t.setLetterSpacing(-.025f);
        return t;
    }
    TextView note(LinearLayout parent,String message) {
        TextView t=add(parent,label(message,14,a.dim,false));
        t.setLineSpacing(dp(3),1.02f); return t;
    }
    void section(LinearLayout parent,String text) {
        gap(parent,21);
        TextView t=add(parent,label(text.toUpperCase(Locale.ROOT),11.5f,a.dim,true));
        t.setLetterSpacing(.12f); gap(parent,10);
    }
    LinearLayout panel(LinearLayout parent) {
        LinearLayout card=add(parent,col());
        card.setBackground(shape(a.surface,a.radius,0)); return card;
    }
    Glyph icon(LinearLayout parent,I icon,int size,int color) {
        return add(parent,new Glyph(this,icon,color),size,size);
    }
    LinearLayout action(I glyph,String description,int fg,int bg,Runnable action) {
        LinearLayout l=row(); l.setGravity(CENTER);
        l.setContentDescription(description); press(l,bg,24,0,action);
        icon(l,glyph,23,fg); return l;
    }
    TextView button(String text,boolean primary,Runnable run) {
        TextView b=label(text,16,primary?a.onAccent:a.accent,true);
        b.setGravity(CENTER); b.setMinHeight(dp(54)); pad(b,12,13);
        press(b,primary?a.accent:a.tint,a.radius,0,run);return b;
    }
    void separator(LinearLayout parent) {
        View line=new View(this); line.setBackgroundColor(a.line);
        LinearLayout.LayoutParams l=lp(F,1); l.height=Math.max(1,dp(.55f)); l.leftMargin=dp(16); l.rightMargin=dp(16);
        parent.addView(line,l);
    }
    LinearLayout item(LinearLayout parent,I symbol,String title,String subtitle,Runnable action) {
        LinearLayout r=add(parent,row()); pad(r,15,14); r.setMinimumHeight(dp(64));
        if (symbol!=null) {
            LinearLayout chip=add(r,row(),40,40); chip.setGravity(CENTER);
            chip.setBackground(shape(a.tint,Math.min(a.radius,14),0)); icon(chip,symbol,22,a.accent);
            gap(r,13);
        }
        LinearLayout copy=flex(r,col(),W);
        add(copy,label(title,16,a.text,true));
        if (subtitle!=null) {
            gap(copy,4);
            add(copy,label(subtitle,13,a.dim,false));
        }
        if (action!=null) {
            gap(r,7); icon(r,I.NEXT,17,a.dim);
            press(r,0,a.radius,0,action);
        }
        return r;
    }
    void toggle(LinearLayout parent,String title,String hint,boolean enabled,Runnable onClick) {
        LinearLayout r=item(parent,null,title,hint,null);
        gap(r,12);
        LinearLayout track=add(r,row(),46,28);
        track.setGravity((enabled?END:START)|CENTER_VERTICAL);pad(track,4,0);
        track.setBackground(shape(enabled?a.accent:a.line,20,0));
        View knob=add(track,new View(this),20,20);
        knob.setBackground(shape(enabled?a.onAccent:a.dim,14,0));
        r.setContentDescription(title+(enabled?", включено":", выключено"));
        r.setSelected(enabled);
        press(r,0,a.radius,0,onClick);
    }
    void segments(LinearLayout parent,String[] labels,int selected,IntConsumer run) {
        LinearLayout strip=add(parent,row()); pad(strip,5,5);
        strip.setBackground(shape(a.surface,a.radius,0));
        strip.setBaselineAligned(false);
        for (int i=0;i<labels.length;i++) {
            int index=i;
            boolean active=i==selected;
            LinearLayout option=flex(strip,row(),W);
            option.setMinimumHeight(dp(46));option.setGravity(CENTER); option.setSelected(active);
            int color=active?a.onAccent:a.dim;
            if (labels.length==2 && labels[0].equals("VPN")) {
                icon(option,i==0?I.SHIELD:I.PROXY,20,color); gap(option,7);
            }
            TextView t=add(option,label(labels[i],labels.length==2?15:13,color,true),W,W);
            t.setGravity(CENTER); pad(t,2,6);
            press(option,active?a.accent:0,Math.max(4,a.radius-4),0,()->run.accept(index));
        }
    }
    EditText field(String hint,String initial) {
        EditText e=new EditText(this);
        e.setText(initial); e.setTextSize(16);e.setSingleLine(true);
        e.setHint(hint); e.setTextColor(a.text); e.setHintTextColor(a.dim);
        e.setBackground(shape(a.surface,a.radius,a.line));
        e.setMinimumHeight(dp(52)); pad(e,16,10);
        return e;
    }
    void toast(String message) { Toast.makeText(this,message,Toast.LENGTH_SHORT).show(); }
    void copy(String str) {
        getSystemService(android.content.ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Luma",str));
        if (Build.VERSION.SDK_INT<33) toast("Скопировано");
    }
    void info(String title,String details) {
        new AlertDialog.Builder(this,a.light?AlertDialog.THEME_DEVICE_DEFAULT_LIGHT:AlertDialog.THEME_DEVICE_DEFAULT_DARK)
                .setTitle(title).setMessage(details).setPositiveButton("Закрыть",null).show();
    }
    void choose(String title,String[] items,int selected,IntConsumer run) {
        new AlertDialog.Builder(this,a.light?AlertDialog.THEME_DEVICE_DEFAULT_LIGHT:AlertDialog.THEME_DEVICE_DEFAULT_DARK)
                .setTitle(title).setSingleChoiceItems(items,selected,(dialog,index)->{
                    dialog.dismiss(); run.accept(index);
                }).setNegativeButton("Отмена",null).show();
    }
}
