package dev.luma;

import android.Manifest;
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
    private LinearLayout main;
    private Home dashboard;
    private ChoiceBar navigation;
    // Only lightweight top-level pages are retained. The gallery and app list are transient.
    private static final class Tab {
        final LinearLayout root,body;
        final ScrollView scroll;
        final Home home;
        final String network;
        Tab(MainActivity ui) {
            root=ui.main;body=ui.body;scroll=ui.scroll;home=ui.dashboard;network=ui.renderNetwork;
        }
    }
    private final Map<Integer,Tab> tabs=new HashMap<>();
    private String renderNetwork;
    private final SharedPreferences.OnSharedPreferenceChangeListener preferencesChanged=(data,key)->tabs.clear();
    TextView progress;
    final Runnable refresh=()->{
        if (!visible) return;
        if (Lab.running==null) tabs.clear();
        if (page==HOME && dashboard!=null) dashboard.update();
        if (page==LAB) {
            if (Lab.running!=null && progress!=null) progress.setText(Lab.step);
            else render(false);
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
        p.p.registerOnSharedPreferenceChangeListener(preferencesChanged);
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
    }
    @Override public void onSaveInstanceState(Bundle b) {
        b.putInt("page",page);b.putInt("from",previous);b.putBoolean("wait",waiting);
        super.onSaveInstanceState(b);
    }
    @Override protected void onStart() {
        super.onStart(); visible=true;
        Session.listener=refresh;
        if (dashboard!=null && motion==Motion.enabled(this,p)) dashboard.update();
        else render(false);
    }
    @Override protected void onDestroy() {
        p.p.unregisterOnSharedPreferenceChangeListener(preferencesChanged);
        super.onDestroy();
    }
    @Override protected void onStop() {
        tabs.clear();
        visible=false;
        if (Session.listener==refresh) Session.listener=null;
        if (dashboard!=null) dashboard.stop();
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
        if (dest!=page && page!=APPS && page!=THEMES && main!=null &&
                Lab.running==null && Session.stage!=STARTING && Session.stage!=STOPPING && progress==null) {
            tabs.put(page,new Tab(this));
        }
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
        Look theme=Look.ALL[p.number("theme",0)];
        boolean enabled=Motion.enabled(this,p);
        if (theme!=a || enabled!=motion) tabs.clear();
        if (dashboard!=null) dashboard.stop();
        dashboard=null;progress=null;
        if (main!=null) {main.animate().cancel();container.removeView(main);}
        if (navigation!=null && (theme!=a || enabled!=motion || page==THEMES)) {
            container.removeView(navigation);navigation=null;
        }
        a=theme;motion=enabled;
        ((View)container.getParent()).setBackgroundColor(a.bg);
        if (Build.VERSION.SDK_INT>=30 && getWindow().getInsetsController()!=null) {
            int flags=WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            getWindow().getInsetsController().setSystemBarsAppearance(a.light?flags:0,flags);
        } else {
            View decor=getWindow().getDecorView();
            int flags=View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            decor.setSystemUiVisibility((decor.getSystemUiVisibility()&~flags)|(a.light?flags:0));
        }
        renderNetwork=p.network();
        Tab saved=tabs.remove(page);
        if (saved!=null && animate && renderNetwork.equals(saved.network)) {
            main=saved.root;body=saved.body;scroll=saved.scroll;dashboard=saved.home;
            main.setAlpha(1);main.setTranslationY(0);
            container.addView(main,0);
            if (dashboard!=null) dashboard.resume();
        } else {
            scroll=null;body=null;
            main=col();
            container.addView(main,0,new LinearLayout.LayoutParams(F,0,1));
            if (page==APPS) new AppPanel(this,main).build();
            else {
                scroll=add(main,new ScrollView(this),F,F);
                scroll.setVerticalScrollBarEnabled(false);
                LinearLayout content=col(); scroll.addView(content);
                if (page==HOME) dashboard=new Home(this,content);
                else {
                    body=add(content,col());
                    pad(body,19,0);
                    if (page==LAB) new Lab(this).build();
                    if (page==SETTINGS) settings();
                    if (page==THEMES) themes();
                    gap(body,22);
                }
            }
        }
        if (page!=THEMES) {
            if (navigation==null) navigation=add(container,new ChoiceBar(this,NAV,SYMBOL,true,page,dest->{
                if (dest!=page) navigate(dest);
                else if (scroll!=null) scroll.smoothScrollTo(0,0);
            }));
            else navigation.select(page,animate);
        }
        if (animate && motion) Motion.enter(main,dp(9));
    }
    @Override public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        if (level>=TRIM_MEMORY_UI_HIDDEN || level==TRIM_MEMORY_RUNNING_CRITICAL) {tabs.clear();Scape.trim();}
    }
    void preserve() {
        int y=scroll==null?0:scroll.getScrollY();
        render(false);
        ScrollView s=scroll;
        if (s!=null) s.post(()->s.scrollTo(0,y));
    }

    void diagnostics() {
        if (Session.current==null || Session.current.relay==null) return;
        String hint="";
        ConnectivityManager cm=getSystemService(ConnectivityManager.class);
        NetworkCapabilities caps=cm.getNetworkCapabilities(cm.getActiveNetwork());
        if (caps!=null && caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN))
            hint="\n\nLuma видит другой VPN. Если он использует этот SOCKS5, исключи Luma в его настройках.";
        info("Диагностика SOCKS5",Session.current.relay.pump.stats.details()+hint);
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
        toggle(panel(body),"Анимация","Переходы, нажатия и пейзаж","motion",true,()->true);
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
        LinearLayout appearance=panel(body);
        LinearLayout banner=add(appearance,row());
        pad(banner,12,12);
        Scape tile=add(banner,new Scape(this,a,true),84,57);
        tile.setBackground(shape(a.sky,13,0));tile.setClipToOutline(true);
        gap(banner,13);
        LinearLayout copy=flex(banner,col(),W);
        add(copy,label("Оформление",17,a.text,true));
        gap(copy,4); add(copy,label(a.name+"   ·   24 темы",13,a.dim,false));
        icon(banner,I.NEXT,17,a.dim);
        press(banner,0,a.radius,0,()->navigate(THEMES));
        section(body,"Подключение");
        LinearLayout group=panel(body);
        item(group,I.SHIELD,"DNS",p.dns().title+(p.dns()!=Dns.SYSTEM?"  ·  HTTPS":""),()->{
            if (mutable()) choose("Разрешение имён",new String[]{"Системный","Cloudflare · HTTPS","Google · HTTPS"},p.dns().ordinal(),
                i->{p.put("dns",i);preserve();});
        });
        separator(group);
        toggle(group,"IPv6","Разрешить адреса IPv6","v6",false,this::mutable);
        separator(group);
        toggle(group,"Ограничить QUIC · "+(p.vpn()?"VPN":"SOCKS5"),
                "Блокировать UDP 443 для перехода на TCP. Может мешать видео.",p.quicKey(),p.vpn(),this::mutable);
        separator(group);
        item(group,I.PROXY,"Порт SOCKS5",Relay.LOOP+":"+p.port(),this::port);
        section(body,"Подбор");
        toggle(panel(body),"Автовыбор","Все сайты за 500 мс или быстрее в трёх проходах","auto",true,this::mutable);
        section(body,"Luma  ·  1.0 Beta 4");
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
