package dev.luma;

import android.graphics.*;
import android.view.*;
import android.widget.*;
import java.util.Locale;

import static android.view.Gravity.*;
import static dev.luma.Screen.*;
import static dev.luma.Glyph.I;
import static dev.luma.Session.Stage.*;

/** Retain the hero, controls and mode selector through connection changes. */
final class Home {
    private final MainActivity ui;
    private final Prefs prefs;
    private final Look a;
    private final TextView status, network, clock;
    private final View dot;
    private final Glyph.Power power;
    private final Atmosphere atmosphere;
    private final ChoiceBar modes;
    private final LinearLayout details;
    private TextView totals;
    private Session.Stage stage;
    private boolean vpn,checking;
    private final Runnable ticker=this::tick;

    Home(MainActivity ui,LinearLayout content) {
        this.ui=ui;prefs=ui.p;a=ui.a;
        var screen=ui.getResources().getConfiguration();
        int h=Math.min(Math.min(432,screen.screenWidthDp),Math.max(258,Math.round(screen.screenHeightDp*.464f)));
        FrameLayout frame=ui.add(content,new FrameLayout(ui),F,h);
        Scape background=new Scape(ui,a,false);
        frame.addView(background,new FrameLayout.LayoutParams(F,F));
        atmosphere=new Atmosphere(ui,background);
        frame.addView(atmosphere,new FrameLayout.LayoutParams(F,F));
        int shade=a.light?a.ink:a.bg;
        View fade=new View(ui);
        fade.setBackground(new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Look.alpha(shade,0),Look.alpha(shade,166),shade}));
        frame.addView(fade,new FrameLayout.LayoutParams(F,ui.dp(105),BOTTOM));
        ui.scroll.setOnScrollChangeListener((v,x,y,oldX,oldY)->{ if ((y>=frame.getHeight())!=(oldY>=frame.getHeight())) atmosphere.checkVisibility(); });
        LinearLayout layer=ui.col();frame.addView(layer,new FrameLayout.LayoutParams(F,F));
        LinearLayout header=ui.add(layer,ui.row());ui.pad(header,20,12);
        ui.icon(header,I.BRAND,23,a.sun);ui.gap(header,8);
        TextView brand=ui.flex(header,ui.label("Luma FX",22,-1,true),W);brand.setLetterSpacing(-.035f);
        LinearLayout palette=ui.add(header,ui.row(),W,44);
        ui.pad(palette,14,0);palette.setContentDescription("Темы");
        ui.press(palette,0x68121828,24,0x38ffffff,()->ui.navigate(MainActivity.THEMES));
        ui.icon(palette,I.PALETTE,19,a.sun);ui.gap(palette,7);
        TextView name=ui.add(palette,ui.label(a.name,13,-1,true),W,W);
        name.setSingleLine();name.setMaxWidth(ui.dp(122));name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        layer.addView(new Space(ui),new LinearLayout.LayoutParams(F,0,1));
        LinearLayout lower=ui.add(layer,ui.row());
        lower.setPadding(ui.dp(21),0,ui.dp(14),ui.dp(10));
        LinearLayout text=ui.flex(lower,ui.col(),W);
        LinearLayout caption=ui.add(text,ui.row(),W,W);
        dot=ui.add(caption,new View(ui),7,7);ui.gap(caption,8);
        network=ui.add(caption,ui.label("",12,-1,true),W,W);
        network.setLetterSpacing(.055f);
        ui.gap(text,4);
        status=ui.add(text,ui.label("",32,-1,true));
        status.setShadowLayer(ui.dp(8),0,ui.dp(1),0x6b060a17);
        status.setTypeface(a.title);status.setLetterSpacing(-.04f);
        status.setAutoSizeTextTypeUniformWithConfiguration(17,34,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        status.setMaxLines(1);status.setHeight(ui.dp(43));
        clock=ui.add(text,ui.label("",14,a.sun,true));
        clock.setTypeface(Typeface.MONOSPACE);
        power=ui.add(lower,new Glyph.Power(ui,a),97,97);
        power.setOnClickListener(v->ui.power());
        LinearLayout body=ui.body=ui.add(content,ui.col());
        ui.pad(body,18,0);ui.gap(body,a.light?16:5);
        modes=ui.segments(body,new String[]{"VPN","SOCKS5"},prefs.vpn()?0:1,i->{
            if (vpn!=(i==0) && ui.mutable()) {prefs.put("vpn",i==0);update();}
        });
        details=ui.add(body,ui.col());
        ui.gap(body,18);
        update();
    }

    void resume() {
        if (stage!=Session.stage || vpn!=prefs.vpn()) update();
        else if (stage==ON) tick();
    }
    void stop() {
        Session.main.removeCallbacks(ticker);
    }

    void update() {
        if (checking && Lab.running!=null && stage==Session.stage) return;
        checking=Lab.running!=null;
        boolean on=Session.stage==ON;
        boolean changed=stage!=null && (stage!=Session.stage || vpn!=prefs.vpn());
        boolean modeChanged=stage!=null && vpn!=prefs.vpn();
        stage=Session.stage;vpn=prefs.vpn();
        boolean busy=stage==STARTING || stage==STOPPING;
        modes.select(vpn?0:1,true);
        dot.setBackground(ui.shape(on?0xff84efc1:busy?a.sun:0xffe1dfed,5,0));
        network.setText(ui.getString(R.string.network_badge,vpn?"VPN":"SOCKS5",prefs.network()));
        String value=on?(vpn?"Подключено":Session.current.relay.pump.stats.status()):
                stage==STARTING?"Запуск…":stage==STOPPING?"Остановка…":"Отключено";
        status.setText(value);
        if (changed && ui.motion) Motion.enter(status,ui.dp(4));
        // Permission prompts and unsuccessful startups must never light the landscape.
        atmosphere.connect(on,changed && ui.motion);
        power.bind(on,busy,ui.motion && changed);
        clock.setVisibility(on?View.VISIBLE:View.GONE);
        Session.main.removeCallbacks(ticker);
        // Keep the dashboard still during short starting/stopping transitions.
        if (!busy || details.getChildCount()==0) {
            details.removeAllViews();totals=null;
            fillDetails(on);
            if (modeChanged && ui.motion) Motion.enter(details,ui.dp(5));
        }
        if (on) tick();
    }

    private void tick() {
        if (!ui.visible || Session.stage!=ON || Session.current==null) return;
        long seconds=(android.os.SystemClock.elapsedRealtime()-Session.since)/1000;
        clock.setText(String.format(Locale.ROOT,"%02d:%02d:%02d",seconds/3600,seconds/60%60,seconds%60));
        Relay r=Session.current.relay;
        if (r!=null) {
            if (!vpn) {
                String current=r.pump.stats.status();
                if (!current.contentEquals(status.getText())) status.setText(current);
            }
            if (totals!=null) {
                String value=ui.getString(R.string.totals,MainActivity.bytes(r.pump.down.get()),MainActivity.bytes(r.pump.up.get()));
                if (!value.contentEquals(totals.getText())) totals.setText(value);
            }
        }
        Session.main.postDelayed(ticker,1000);
    }

    private void fillDetails(boolean on) {
        ui.gap(details,14);
        if (!Session.error.isEmpty()) {ui.note(details,Session.error);ui.gap(details,14);}
        Strategy strategy=Session.current==null?prefs.profile():Session.current.strategy;
        LinearLayout panel=ui.panel(details);
        LinearLayout row=ui.add(panel,ui.row());
        ui.pad(row,18,14);
        ui.press(row,0,a.radius,0,()->ui.navigate(MainActivity.LAB));
        LinearLayout left=ui.flex(row,ui.col(),W);
        TextView title=ui.add(left,ui.label("ПРОФИЛЬ",11,a.dim,true));title.setLetterSpacing(.12f);
        ui.gap(left,4);
        TextView profile=ui.add(left,ui.label(strategy.title,23,a.text,true));profile.setLetterSpacing(-.025f);
        ui.add(row,new Wave(ui,strategy),ui.getResources().getConfiguration().screenWidthDp<350?68:96,49);
        ui.gap(row,14);ui.icon(row,I.NEXT,16,a.dim);

        ui.separator(panel);
        LinearLayout cards=ui.add(panel,ui.row());
        cards.setBaselineAligned(false);
        String address=Relay.LOOP+":"+prefs.port();
        if (vpn) tile(cards,I.APPS,"Приложения",prefs.selection(),()->ui.navigate(MainActivity.APPS));
        else tile(cards,I.COPY,"Адрес SOCKS5",address,()->ui.copy(address));
        ui.add(cards,new View(ui),1,38).setBackgroundColor(a.line);
        tile(cards,I.SHIELD,"DNS",prefs.dns().title,()->ui.navigate(MainActivity.SETTINGS));
        ui.gap(details,15);
        if (on) {
            if (!vpn) {
                ui.item(ui.panel(details),I.SPEED,"Диагностика SOCKS5","Запросы, ответы и ошибки",ui::diagnostics);
                ui.gap(details,14);
            }
            totals=ui.add(details,ui.label("",15,a.accent,true));
            totals.setGravity(CENTER);
        } else {
            LinearLayout action=ui.add(details,ui.row());ui.pad(action,18,17);
            ui.press(action,a.accent,a.radius,0,()->ui.navigate(MainActivity.LAB));
            ui.icon(action,I.TEST,23,a.onAccent);ui.gap(action,10);
            ui.flex(action,ui.label(Lab.running==null?"Подобрать профиль":"Идёт подбор",16,a.onAccent,true),W);
            ui.icon(action,I.NEXT,18,a.onAccent);
        }
    }
    private void tile(LinearLayout row,I symbol,String title,String value,Runnable action) {
        LinearLayout tile=ui.flex(row,ui.col(),W);
        ui.pad(tile,17,14);
        ui.press(tile,0,a.radius,0,action);
        LinearLayout head=ui.add(tile,ui.row());ui.icon(head,symbol,17,a.accent);ui.gap(head,6);
        TextView caption=ui.flex(head,ui.label(title,13,a.dim,false),W);
        caption.setMaxLines(1);caption.setEllipsize(android.text.TextUtils.TruncateAt.END);
        ui.gap(tile,6);
        TextView t=ui.add(tile,ui.label(value,16,a.text,true));
        t.setSingleLine(true);t.setAutoSizeTextTypeUniformWithConfiguration(11,17,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        t.setHeight(ui.dp(24));
        tile.setContentDescription(title+", "+value);
    }
}
