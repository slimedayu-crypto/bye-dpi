package dev.luma;

import android.Manifest;
import android.animation.ValueAnimator;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.net.*;
import android.os.*;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;

import static android.view.Gravity.*;
import static dev.luma.Glyph.I;
import static dev.luma.Session.Stage.*;

public final class MainActivity extends Screen {
    static final int HOME=0,LAB=1,APPS=2,SETTINGS=3,THEMES=4;
    static final String[] NAV={"Главная","Подбор","Приложения","Настройки"};
    static final I[] SYMBOL={I.HOME,I.TEST,I.APPS,I.SETTINGS};
    int page, previous, top, bottom;
    boolean waiting, visible;
    LinearLayout container;
    TextView clock, totals, proxyStatus;
    final Runnable refresh=()->{
        if (page==HOME || page==LAB) render(false);
    };
    final Runnable ticker=new Runnable() {
        @Override public void run() {
            if (!visible) return;
            if (page==HOME && clock!=null && Session.stage==ON && Session.current!=null) {
                long s=(SystemClock.elapsedRealtime()-Session.since)/1000;
                clock.setText(String.format(Locale.ROOT,"%02d:%02d:%02d",s/3600,s/60%60,s%60));
                Relay r=Session.current.relay;
                if (r!=null && proxyStatus!=null) proxyStatus.setText(r.pump.stats.status());
                if (r!=null && totals!=null)
                    totals.setText(getString(R.string.totals,bytes(r.pump.down.get()),bytes(r.pump.up.get())));
            }
            Session.main.postDelayed(this,1000);
        }
    };
    static String bytes(long n) {
        if (n<1024) return n+" Б";
        if (n<1048576) return (n/1024)+" КБ";
        return String.format(Locale.ROOT,"%.1f МБ",n/1048576f);
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        p=new Prefs(this);
        if (state!=null) {
            page=state.getInt("page"); previous=state.getInt("from"); waiting=state.getBoolean("wait");
        }
        if (Build.VERSION.SDK_INT>=33)
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(0,this::back);
        if (Build.VERSION.SDK_INT>=30) getWindow().setDecorFitsSystemWindows(false);
        else getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
        FrameLayout frame=new FrameLayout(this);
        container=col();
        frame.addView(container,new FrameLayout.LayoutParams(Math.min(dp(560),getResources().getDisplayMetrics().widthPixels),F,CENTER_HORIZONTAL));
        setContentView(frame);
        frame.setOnApplyWindowInsetsListener((v,in)->{
            int t=in.getSystemWindowInsetTop(), b=in.getSystemWindowInsetBottom();
            if (Build.VERSION.SDK_INT>=30) {
                Insets ins=in.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());
                t=ins.top;b=ins.bottom;
                v.setPadding(ins.left,0,ins.right,0);
            }
            if (top!=t || bottom!=b) {
                top=t;bottom=b;
                container.setPadding(0,top,0,bottom);
            }
            return in;
        });
        render(false);
    }
    @Override public void onSaveInstanceState(Bundle b) {
        b.putInt("page",page);b.putInt("from",previous);b.putBoolean("wait",waiting);
        super.onSaveInstanceState(b);
    }
    @Override protected void onStart() {
        super.onStart(); visible=true;
        Session.listener=refresh;
        render(false); ticker.run();
    }
    @Override protected void onStop() {
        visible=false;
        if (Session.listener==refresh) Session.listener=null;
        Session.main.removeCallbacks(ticker);
        if (!isChangingConfigurations()) Lab.cancel();
        super.onStop();
    }
    // API 33+ uses the OnBackInvokedDispatcher registered in onCreate.
    @android.annotation.SuppressLint("GestureBackNavigation")
    @Override public void onBackPressed() { back(); }
    void back() {
        if (page==THEMES) navigate(previous);
        else if (page!=HOME) navigate(HOME);
        else moveTaskToBack(true);
    }
    void navigate(int dest) {
        if (dest==THEMES && page!=THEMES) previous=page;
        page=dest;
        render(true);
    }
    boolean mutable() {
        if (Session.stage!=OFF || waiting) { toast("Сначала отключи соединение"); return false; }
        if (Lab.running!=null) { toast("Идёт проверка профилей"); return false; }
        return true;
    }

    void render(boolean animate) {
        if (isDestroyed() || isFinishing()) return;
        a=Look.ALL[p.number("theme",0)];
        container.removeAllViews();
        ((View)container.getParent()).setBackgroundColor(a.bg);
        if (Build.VERSION.SDK_INT>=30 && getWindow().getInsetsController()!=null) {
            int flags=WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            getWindow().getInsetsController().setSystemBarsAppearance(a.light?flags:0,flags);
        } else {
            View decor=getWindow().getDecorView();
            int flags=View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            decor.setSystemUiVisibility((decor.getSystemUiVisibility()&~flags)|(a.light?flags:0));
        }
        scroll=null; clock=null; totals=null; proxyStatus=null;
        LinearLayout main=col();
        container.addView(main,new LinearLayout.LayoutParams(F,0,1));
        if (page==APPS) new AppPanel(this,main).build();
        else {
            scroll=add(main,new ScrollView(this),F,F);
            scroll.setVerticalScrollBarEnabled(false);
            LinearLayout content=col(); scroll.addView(content);
            if (page==HOME) hero(content);
            body=add(content,col());
            pad(body,19,0);
            if (page==HOME) home();
            if (page==LAB) new Lab(this).build();
            if (page==SETTINGS) settings();
            if (page==THEMES) themes();
            gap(body,22);
        }
        if (page!=THEMES) nav();
        if (animate && p.bool("motion",true) && ValueAnimator.areAnimatorsEnabled()) {
            main.setTranslationY(dp(6)); main.setAlpha(.7f);
            main.animate().translationY(0).alpha(1).setDuration(155).start();
        }
    }
    void preserve() {
        int y=scroll==null?0:scroll.getScrollY();
        render(false);
        ScrollView s=scroll;
        if (s!=null) s.post(()->s.scrollTo(0,y));
    }

    void nav() {
        add(container,new View(this),F,1).setBackgroundColor(a.line);
        LinearLayout nav=add(container,row());
        nav.setGravity(CENTER); nav.setBaselineAligned(false);pad(nav,6,6);
        for (int i=0;i<NAV.length;i++) {
            boolean selected=i==page;
            int c=selected?a.accent:a.dim;
            int dest=i;
            LinearLayout tab=flex(nav,col(),W);
            tab.setGravity(CENTER);tab.setMinimumHeight(dp(57));tab.setSelected(selected);
            tab.setContentDescription(NAV[i]);
            press(tab,0,18,0,()->{ if (dest!=page) navigate(dest); else if (scroll!=null) scroll.smoothScrollTo(0,0); });
            LinearLayout pill=add(tab,row(),47,29);
            pill.setGravity(CENTER);pill.setBackground(shape(selected?a.tint:0,16,0));
            icon(pill,SYMBOL[i],21,c);
            gap(tab,3);
            TextView text=add(tab,label(NAV[i],11.2f,c,selected));
            text.setGravity(CENTER); text.setMaxLines(2);
        }
    }

    void hero(LinearLayout root) {
        boolean on=Session.stage==ON;
        boolean pending=Session.stage==STARTING || Session.stage==STOPPING;
        int h=Math.min(376,Math.max(284,(int)(getResources().getConfiguration().screenHeightDp*.424f)));
        FrameLayout frame=add(root,new FrameLayout(this),F,h);
        frame.addView(new Scape(this,a,false),new FrameLayout.LayoutParams(F,F));
        LinearLayout layer=col();frame.addView(layer,new FrameLayout.LayoutParams(F,F));
        LinearLayout head=add(layer,row());pad(head,21,11);
        icon(head,I.BRAND,27,a.sun);gap(head,8);
        TextView brand=flex(head,label("Luma",26,-1,true),W);brand.setLetterSpacing(-.025f);
        add(head,action(I.PALETTE,"Темы",Color.WHITE,0x3821253d,()->navigate(THEMES)),46,46);
        layer.addView(new Space(this),new LinearLayout.LayoutParams(F,0,1));
        LinearLayout lower=add(layer,row()); lower.setPadding(dp(21),0,dp(12),dp(9));
        LinearLayout status=flex(lower,col(),W);
        String stage=on?(p.vpn()?"Подключено":Session.current.relay.pump.stats.status()):Session.stage==STARTING?"Запуск…":Session.stage==STOPPING?"Остановка…":"Отключено";
        LinearLayout badge=add(status,row());
        View dot=add(badge,new View(this),7,7);dot.setBackground(shape(on?0xff7eebba:0xffe3dee4,4,0));
        gap(badge,7);
        add(badge,label((p.vpn()?"VPN":"SOCKS5")+"   /   "+p.network(),12.5f,0xfff1edf0,true),W,W);
        gap(status,6);
        TextView big=add(status,label(stage,32,-1,true)); big.setTypeface(a.title);big.setLetterSpacing(-.035f);
        if (on && !p.vpn()) proxyStatus=big;
        big.setAutoSizeTextTypeUniformWithConfiguration(19,33,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        big.setMaxLines(1);big.setHeight(dp(43));
        if (on) { gap(status,4); clock=add(status,label("00:00:00",13,a.sun,true)); }
        Glyph.Power power=add(lower,new Glyph.Power(this,a,on,pending,p.bool("motion",true)),95,95);
        power.setEnabled(!pending);
        power.setOnClickListener(v->power());
        power.setFocusable(true);
    }
    void home() {
        gap(body,16);
        if (!Session.error.isEmpty()) {
            note(body,Session.error);gap(body,12);
        }
        segments(body,new String[]{"VPN","SOCKS5"},p.vpn()?0:1,i->{
            if (mutable()) { p.put("vpn",i==0); render(false); }
        });
        gap(body,13);
        LinearLayout card=panel(body);
        if (!p.vpn() && Session.stage==ON && Session.current!=null) {
            Relay active=Session.current.relay;
            item(card,I.SPEED,"Диагностика SOCKS5","Запросы, ответы и ошибки за сеанс",()->{
                String hint="";
                ConnectivityManager cm=getSystemService(ConnectivityManager.class);
                NetworkCapabilities caps=cm.getNetworkCapabilities(cm.getActiveNetwork());
                if (caps!=null && caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN))
                    hint="\n\nLuma видит другой VPN. Если он использует этот SOCKS5, исключи Luma в его настройках.";
                info("Диагностика SOCKS5",active.pump.stats.details()+hint);
            });
            separator(card);
        }
        Strategy strategy=Session.current==null?p.profile():Session.current.strategy;
        item(card,I.FLOW,"Профиль · "+strategy.title,strategy.hint,()->navigate(LAB));
        separator(card);
        if (p.vpn()) item(card,I.APPS,"Фильтр приложений",p.selection(),()->navigate(APPS));
        else item(card,I.COPY,Relay.LOOP+":"+p.port(),"SOCKS5 без пароля · скопировать",()->copy(Relay.LOOP+":"+p.port()));
        separator(card);
        item(card,I.SHIELD,"DNS · "+p.dns().title,p.ipv6()?"IPv4 и IPv6":"Только IPv4",()->navigate(SETTINGS));
        gap(body,14);
        if (Session.stage==ON) {
            totals=add(body,label("↓ 0 Б    ↑ 0 Б",15,a.accent,true));totals.setGravity(CENTER);
        } else if (Lab.running!=null) add(body,button("Идёт подбор  ·  Открыть",false,()->navigate(LAB)));
        else {
            LinearLayout shortCut=add(body,row()); pad(shortCut,16,15);
            press(shortCut,a.tint,a.radius,0,()->navigate(LAB));
            icon(shortCut,I.TEST,22,a.accent); gap(shortCut,12);
            flex(shortCut,label("Подобрать профиль",15,a.accent,true),W);
            icon(shortCut,I.NEXT,17,a.accent);
        }
    }
    void power() {
        if (Session.stage==ON && Session.current!=null) { Session.current.shutdown(""); return; }
        if (!mutable()) return;
        if (p.vpn() && p.filter()==1 && p.list("apps").isEmpty()) {
            toast("Отметь хотя бы одно приложение"); navigate(APPS); return;
        }
        String key=p.vpn()?"vpnExplained":"proxyExplained3";
        if (!p.bool(key,false)) {
            new AlertDialog.Builder(this,a.light?AlertDialog.THEME_DEVICE_DEFAULT_LIGHT:AlertDialog.THEME_DEVICE_DEFAULT_DARK)
                    .setTitle(p.vpn()?"Локальный VPN":"Локальный SOCKS5")
                    .setMessage((p.vpn()?"Android направит трафик выбранных приложений через Luma на этом устройстве. Другой VPN будет отключён.":
                    "В клиенте укажи SOCKS5, адрес 127.0.0.1 и порт "+p.port()+". Оставь логин и пароль пустыми. Включи разрешение имён через прокси. Доступ есть и у других приложений на телефоне.")+
                    "\n\nLuma меняет начало TLS-соединения. Внешнего VPN-сервера нет, IP остаётся прежним. Работа зависит от сети и сайта.")
                    .setPositiveButton("Продолжить",(d,i)->{p.put(key,true);requestStart();})
                    .setNegativeButton("Отмена",null).show();
        } else requestStart();
    }
    void requestStart() {
        if (!mutable()) return;
        waiting=true;
        if (Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED && !p.bool("asked",false)) {
            p.put("asked",true);
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},10);
        } else prepare();
    }
    @Override public void onRequestPermissionsResult(int code,String[] req,int[] result) {
        super.onRequestPermissionsResult(code,req,result);
        if (code==10 && waiting) prepare();
    }
    void prepare() {
        try {
            Intent ask=p.vpn()?VpnService.prepare(this):null;
            if (ask!=null) { startActivityForResult(ask,11); return; }
            waiting=false; Session.launch(this);
        } catch (RuntimeException ex) { waiting=false;toast("VPN недоступен на этом устройстве"); }
    }
    @Override protected void onActivityResult(int code,int result,Intent data) {
        super.onActivityResult(code,result,data);
        if (code==11) {
            waiting=false;
            if (result==RESULT_OK) Session.launch(this);
            else toast("Разрешение на VPN не выдано");
        }
    }
    void themes() {
        gap(body,12);
        LinearLayout title=add(body,row());
        add(title,action(I.BACK,"Назад",a.text,a.surface,this::back),46,46);gap(title,13);
        flex(title,label("Оформление",24,a.text,true),W);
        add(title,label("24 темы",13,a.dim,false),W,W);
        gap(body,15);
        toggle(panel(body),"Анимация","Переходы и кнопка питания",p.bool("motion",true),
            ()->{p.put("motion",!p.bool("motion",true));preserve();});
        int current=p.number("theme",0);
        for (int i=0;i<Look.ALL.length;i+=2) {
            gap(body,13);
            LinearLayout line=add(body,row());
            line.setBaselineAligned(false);
            for (int j=i;j<=i+1;j++) {
                if (j!=i) gap(line,12);
                int index=j;
                Look look=Look.ALL[j];
                boolean active=j==current;
                LinearLayout tile=flex(line,col(),W);
                tile.setSelected(active);
                tile.setContentDescription(look.name);
                press(tile,a.surface,16,active?a.accent:a.line,()->{
                    p.put("theme",index); navigate(HOME);
                });
                pad(tile,4,4);
                Scape scene=add(tile,new Scape(this,look,true),F,103);
                scene.setBackground(shape(look.sky,13,0));scene.setClipToOutline(true);
                LinearLayout meta=add(tile,row());pad(meta,8,10);
                add(meta,new View(this),10,10).setBackground(shape(look.accent,10,0));gap(meta,7);
                flex(meta,label(look.name,13.5f,a.text,true),W);
                if (active) icon(meta,I.CHECK,15,a.accent);
            }
        }
    }
    void settings() {
        gap(body,20); header(body,"Настройки",31);
        gap(body,17);
        item(panel(body),I.PALETTE,"Оформление",a.name+"   ·   24 темы",()->navigate(THEMES));
        section(body,"Подключение");
        LinearLayout group=panel(body);
        item(group,I.SHIELD,"DNS",p.dns().title+(p.dns()!=Dns.SYSTEM?"  ·  HTTPS":""),()->{
            if (mutable()) choose("Разрешение имён",new String[]{"Системный","Cloudflare · HTTPS","Google · HTTPS"},p.dns().ordinal(),
                i->{p.put("dns",i);preserve();});
        });
        separator(group);
        toggle(group,"IPv6","Разрешить адреса IPv6",p.ipv6(),()->{
            if (mutable()) {p.put("v6",!p.ipv6());preserve();}
        });
        separator(group);
        toggle(group,"Ограничить QUIC · "+(p.vpn()?"VPN":"SOCKS5"),
                "Блокировать UDP 443 для перехода на TCP. Может мешать видео.",p.quicOff(),()->{
            if (mutable()) {p.put(p.quicKey(),!p.quicOff());preserve();}
        });
        separator(group);
        item(group,I.PROXY,"Порт SOCKS5",Relay.LOOP+":"+p.port(),this::port);
        section(body,"Подбор");
        toggle(panel(body),"Автовыбор","Все сайты за 500 мс или быстрее в трёх проходах",p.bool("auto",true),()->{
            if (mutable()) { p.put("auto",!p.bool("auto",true));preserve(); }
        });
        section(body,"Luma  ·  1.0 Beta 3");
        LinearLayout about=panel(body);
        item(about,I.DOCUMENT,"Как это работает",null,()->info("Локальный обход",
            "VPN передаёт трафик выбранных приложений в локальный прокси. SOCKS5 подключается вручную в самом приложении.\n\n"+
            "Luma делит первую запись TLS на TCP 443 и не расшифровывает данные. IP-адрес не меняется. Блокировку самого IP этот метод обычно не снимает.\n\n"+
            "DNS по HTTPS отправляет запросы выбранному провайдеру. Приложения со своим DNS могут его обходить. Ограничение QUIC может мешать звонкам и играм.\n\n"+
            "Проверка делает запросы только к выбранным доменам и не проверяет все функции приложений. Результаты остаются на устройстве."));
        separator(about);
        item(about,I.DOCUMENT,"Лицензии",null,()->{
            try (InputStream in=getAssets().open("licenses.txt");Scanner scan=new Scanner(in,"UTF-8")) {
                info("Библиотеки",scan.useDelimiter("\\A").next());
            } catch (IOException e) { toast("Файл недоступен"); }
        });
    }
    void port() {
        if (!mutable()) return;
        EditText field=field("1024–65535",""+p.port());
        field.setInputType(InputType.TYPE_CLASS_NUMBER);
        AlertDialog d=new AlertDialog.Builder(this).setTitle("Порт SOCKS5").setView(field)
                .setPositiveButton("Сохранить",null).setNegativeButton("Отмена",null).show();
        d.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(v->{
            try {
                int x=Integer.parseInt(field.getText().toString());
                if (x<1024 || x>65535) throw new NumberFormatException();
                p.put("port",x); d.dismiss();preserve();
            } catch (NumberFormatException e) { field.setError("От 1024 до 65535"); }
        });
    }
}
