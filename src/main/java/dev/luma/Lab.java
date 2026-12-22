package dev.luma;

import android.app.*;
import android.content.*;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.*;

import static dev.luma.Screen.*;
import static dev.luma.Glyph.I;

final class Lab {
    static Trial running;
    static String step="", notice="";
    final MainActivity ui;
    final Prefs p;
    final Look look;
    final LinearLayout body;
    final Set<String> hosts;
    final Map<String,Runnable> chips=new HashMap<>();
    TextView count;
    LinearLayout extra;
    Lab(MainActivity ui) {
        this.ui=ui;p=ui.p;look=ui.a;body=ui.body;hosts=p.list("targets");
    }
    static void cancel() { if (running!=null) running.cancel(); }
    static void changed() { if (Session.listener!=null) Session.listener.run(); }

    void build() {
        ui.gap(body,20);ui.header(body,"Подбор",31);
        ui.gap(body,7);
        ui.note(body,"Цель 200 мс   ·   Предел автовыбора 500 мс");
        ui.gap(body,16);
        Strategy profile=p.profile();
        ui.item(ui.panel(body),I.TUNE,profile.title+"  ·  "+p.network(),"Выбрать профиль вручную",()->{
            if (!ui.mutable()) return;
            String[] labels=new String[Strategy.values().length];
            for (Strategy s:Strategy.values()) labels[s.ordinal()]=s.title+"  ·  "+s.hint;
            ui.choose("Профиль для этой сети",labels,profile.ordinal(),i->{
                p.put(p.profileKey(),i);ui.render(false);
            });
        });
        if (running!=null) {
            ui.section(body,"Проверка");
            LinearLayout progress=ui.panel(body);
            LinearLayout line=ui.add(progress,ui.row());ui.pad(line,16,17);
            if (ui.motion) {
                ProgressBar spinner=ui.add(line,new ProgressBar(ui),25,25);
                spinner.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(look.accent));
            } else ui.icon(line,I.TEST,25,look.accent);
            ui.gap(line,14);
            ui.progress=ui.flex(line,ui.label(step,17,look.text,true),W);
            ui.gap(body,15);
            ui.add(body,ui.button("Остановить",false,Lab::cancel));
            ui.gap(body,10);
            ui.note(body,"Проверяю только выбранные сайты. При сворачивании приложения подбор остановится.");
            return;
        }
        String report=p.text("report","");
        String summary=notice.isEmpty()?p.text("last",""):notice;
        if (!summary.isEmpty()) {
            ui.gap(body,13);
            LinearLayout banner=ui.panel(body);
            banner.setBackground(ui.shape(look.tint,look.radius,0));
            ui.item(banner,I.TEST,summary,report.isEmpty()?null:"Перейти к результатам",report.isEmpty()?null:()->{
                View results=body.findViewWithTag("scores");
                if (results!=null) ui.scroll.smoothScrollTo(0,results.getTop());
            });
        }
        ui.gap(body,18);
        LinearLayout targets=ui.add(body,ui.row());
        ui.flex(targets,ui.label("Сайты для проверки",18,look.text,true),W);
        count=ui.add(targets,ui.label("",13,look.accent,true),W,W);
        ui.gap(body,5);
        ui.note(body,"Проверяется главная страница сайта.");
        ui.gap(body,13);
        for (int i=0;i<Trial.APPS.length;i+=2) {
            LinearLayout line=ui.add(body,ui.row());
            line.setBaselineAligned(false);
            for (int j=i;j<=i+1;j++) {
                if (j!=i) ui.gap(line,10);
                String[] item=Trial.APPS[j];
                LinearLayout chip=ui.flex(line,ui.row(),W);
                ui.pad(chip,10,11);chip.setMinimumHeight(ui.dp(52));
                ui.add(chip,new SiteMark(ui,j),27,27);ui.gap(chip,8);
                TextView title=ui.flex(chip,ui.label(item[0],14,look.text,true),W);
                title.setSingleLine();title.setHeight(ui.dp(22));
                title.setAutoSizeTextTypeUniformWithConfiguration(10,14,1,android.util.TypedValue.COMPLEX_UNIT_SP);
                LinearLayout mark=ui.add(chip,ui.row(),19,19);
                mark.setGravity(android.view.Gravity.CENTER);
                Glyph tick=ui.icon(mark,I.CHECK,15,look.onAccent);
                Runnable bind=()->{
                    boolean on=hosts.contains(item[1]);
                    title.setTextColor(on?look.accent:look.text);
                    tick.setVisibility(on?View.VISIBLE:View.INVISIBLE);
                    mark.setBackground(ui.shape(on?look.accent:0,12,on?0:Look.mix(look.surface,look.dim,.6f)));
                    chip.setSelected(on);
                    chip.setContentDescription(item[0]);
                    ui.press(chip,on?look.tint:look.surface,look.radius,on?look.accent:look.line,()->toggle(item[1]));
                    if (on && ui.motion && chip.isAttachedToWindow()) {
                        mark.setScaleX(.55f);mark.setScaleY(.55f);
                        mark.animate().scaleX(1).scaleY(1).setDuration(200).setInterpolator(Motion.EASE).start();
                    }
                };
                chips.put(item[1],bind);bind.run();
            }
            ui.gap(body,9);
        }
        extra=ui.add(body,ui.col());updateTargets();
        ui.add(body,ui.button("Добавить сайт",false,this::addSite));
        if (!p.list("apps").isEmpty()) {
            ui.gap(body,8);
            ui.add(body,ui.button("Из выбранных приложений",false,this::fromApps));
        }
        ui.gap(body,9);
        int count=Integer.bitCount(p.number("enabled",Trial.ALL) & Trial.ALL);
        ui.item(ui.panel(body),I.TUNE,"Профили для проверки","Выбрано "+count+" из "+Strategy.values().length,this::pick);
        ui.gap(body,11);
        ui.add(body,ui.button("Проверить профили",true,this::start));
        ui.gap(body,10);
        ui.note(body,"Автовыбор требует трёх проходов с HTTP 2xx за 500 мс или быстрее на каждом сайте. Таймауты и медленные ответы остаются в отчёте.");
        if (!report.isEmpty()) {
            ui.section(body,"Последняя проверка");
            body.getChildAt(body.getChildCount()-2).setTag("scores");
            ui.note(body,p.text("summary",""));
            String addresses=p.text("addresses","");
            if (!addresses.isEmpty()) {
                ui.gap(body,12);
                ui.item(ui.panel(body),I.SPEED,"Сравнение адресов","HTTPS к двум IP, если доступны",
                        ()->ui.info("Сравнение адресов",addresses+"\n✓ Предпочтительный адрес для SOCKS5 по имени на 5 минут, пока он есть в DNS. VPN сохраняет IP, выбранный приложением."));
                ui.gap(body,12);
                ui.note(body,"Красная полоска — ответ дольше 500 мс, серая — нет 2xx. Нажми на профиль для разбивки времени.");
            }
            String ranking=p.text("ranking","");
            for (String entry:ranking.split(",")) {
                if (entry.isEmpty()) continue;
                int index=Integer.parseInt(entry);
                Strategy strategy=Strategy.values()[index];
                ui.gap(body,9);
                LinearLayout scoreCard=ui.panel(body);
                ui.item(scoreCard,strategy==profile?I.CHECK:I.SPEED,strategy.title,
                    p.text("stat"+index,""),()->ui.info(strategy.title,p.text("detail"+index,"")));
                LinearLayout meter=ui.add(scoreCard,ui.row());
                meter.setPadding(ui.dp(16),0,ui.dp(16),ui.dp(14));
                ui.add(meter,new Meter(ui,p.text("series"+index,"")),F,7);
            }
            ui.gap(body,12);ui.add(body,ui.button("Скопировать отчёт",false,()->ui.copy(report)));
        }
    }
    void pick() {
        boolean[] checks=new boolean[Strategy.values().length];
        String[] titles=new String[checks.length];
        for (Strategy s:Strategy.values()) {
            titles[s.ordinal()]=s.title+"  ·  "+s.hint;
            checks[s.ordinal()]=(p.number("enabled",Trial.ALL)&(1<<s.ordinal()))!=0;
        }
        AlertDialog d=new AlertDialog.Builder(ui,look.light?AlertDialog.THEME_DEVICE_DEFAULT_LIGHT:AlertDialog.THEME_DEVICE_DEFAULT_DARK)
            .setTitle("Проверять профили").setMultiChoiceItems(titles,checks,(dialog,i,on)->checks[i]=on)
            .setPositiveButton("Применить",null).setNegativeButton("Отмена",null).show();
        d.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(v->{
            int mask=0;
            for (int i=0;i<checks.length;i++) if (checks[i]) mask|=1<<i;
            if (mask==0) {ui.toast("Отметь хотя бы один профиль");return;}
            p.put("enabled",mask);d.dismiss();ui.preserve();
        });
    }
    void updateTargets() {
        count.setText(ui.getString(R.string.site_count,hosts.size(),Trial.LIMIT));
        extra.removeAllViews();
        for (String host:hosts) if (!chips.containsKey(host)) {
            LinearLayout row=ui.add(extra,ui.row());
            ui.flex(row,ui.label(host,14,look.dim,false),W);
            ui.add(row,ui.action(I.CLOSE,"Убрать "+host,look.dim,0,()->toggle(host)),44,44);
        }
    }
    void toggle(String host) {
        if (!hosts.remove(host)) {
            if (hosts.size()>=Trial.LIMIT) {ui.toast("Можно выбрать до 8 сайтов");return;}
            hosts.add(host);
        }
        notice="";p.save("targets",hosts);
        Runnable change=chips.get(host);
        if (change!=null) change.run();
        updateTargets();
    }
    void addSite() {
        EditText field=ui.field("example.org","");
        field.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI);
        AlertDialog d=new AlertDialog.Builder(ui).setTitle("Домен сайта").setMessage("Будет проверена главная страница по HTTPS.")
            .setView(field).setPositiveButton("Добавить",null).setNegativeButton("Отмена",null).show();
        d.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(v->{
            try {
                String host=Trial.domain(field.getText().toString());
                if (hosts.contains(host)) {field.setError("Уже добавлен");return;}
                toggle(host);d.dismiss();
            } catch (IllegalArgumentException e) {field.setError("Введи имя сайта");}
        });
    }
    void fromApps() {
        Set<String> apps=p.list("apps");
        List<String> found=new ArrayList<>();
        for (String[] entry:Trial.APPS) for (int i=2;i<entry.length;i++) {
            if (apps.contains(entry[i])) {found.add(entry[1]);break;}
        }
        if (found.isEmpty()) {ui.toast("Для этих приложений добавь сайты вручную");return;}
        ui.choose("Какой сайт добавить?",found.toArray(new String[0]),-1,i->{
            String host=found.get(i);
            if (!hosts.contains(host)) toggle(host);
        });
    }
    void start() {
        if (!ui.mutable()) return;
        if (hosts.isEmpty()) {ui.toast("Сначала выбери сайт");return;}
        step="Подготовка…"; notice="";
        String network=p.network(), key=p.profileKey();
        android.net.ConnectivityManager cm=ui.getSystemService(android.net.ConnectivityManager.class);
        android.net.Network initial=cm.getActiveNetwork();
        if (initial==null) {ui.toast("Нет сети");return;}
        Trial trial=new Trial(hosts,p.ipv6(),p.dns(),p.number("enabled",Trial.ALL),value->Session.main.post(()->{
            step=value;
            if (running!=null) changed();
        }),null);
        running=trial;changed();
        new Thread(()->{
            try {
                List<Trial.Score> scores=trial.run();
                Session.main.post(()->{
                    if (trial.cancelled) notice="Проверка остановлена";
                    else if (!network.equals(p.network()) || !initial.equals(cm.getActiveNetwork())) notice="Сеть изменилась. Повтори проверку.";
                    else {
                        trial.routes.remember(initial,trial.dns,trial.ipv6);
                        store(scores,network,key,trial.comparison);
                    }
                    done();
                });
            } catch (Exception e) {
                Session.main.post(()->{
                    notice=trial.cancelled?"Проверка остановлена":"Не удалось запустить проверку";
                    done();
                });
            }
        },"Luma benchmark").start();
    }
    static void done() { running=null; changed(); }
    void store(List<Trial.Score> scores,String network,String key,String addresses) {
        String time=android.text.format.DateFormat.format("dd.MM HH:mm",System.currentTimeMillis()).toString();
        String summary=time+"  ·  "+network+"  ·  "+p.dns().title+"  ·  "+(p.ipv6()?"IPv4 + IPv6":"IPv4")+
            "\n"+String.join(", ",hosts);
        StringBuilder report=new StringBuilder("Luma FX 1.0 Beta 6\n"+summary+
            "\nЦель 200 мс · предел 500 мс на каждую попытку\n\n"+addresses);
        List<String> ranking=new ArrayList<>();
        SharedPreferences.Editor save=p.p.edit();
        save.putString("addresses",addresses);
        Trial.Score best=null;
        boolean tooSlow=false;
        for (Trial.Score s:scores) {
            int id=s.strategy.ordinal();
            ranking.add(""+id);
            boolean over=s.successes()>0 && s.worst()>Trial.MAX_MS;
            if (over && s.strategy!=Strategy.PLAIN) tooSlow=true;
            String stat=s.summary()+(s.confirmed()?"\nПодтверждён":over?"\nПревышен предел 500 мс":"");
            save.putString("series"+id,s.series.toString()).putString("stat"+id,stat).putString("detail"+id,s.sites()+"\n"+s.log);
            report.append("\n").append(s.strategy.title).append("  ·  ").append(stat).append("\n").append(s.sites()).append(s.log);
            if (best==null && s.confirmed() && s.strategy!=Strategy.PLAIN) best=s;
        }
        if (best==null) notice=tooSlow
                ?"Нет профиля с тремя проходами до 500 мс на всех сайтах. Выбор не изменён."
                :"Нет трёх успешных проходов на всех сайтах. Выбор не изменён.";
        else {
            boolean auto=p.bool("auto",true);
            if (auto) save.putInt(key,best.strategy.ordinal());
            notice=(auto?"Применён профиль «":"Лучший профиль «")+best.strategy.title+"»  ·  макс. "+best.worst()+" мс"+
                (best.worst()>Trial.GOAL?". В пределах 500 мс.":". Цель 200 мс достигнута.");
        }
        save.putString("last",notice).putString("ranking",String.join(",",ranking)).putString("summary",summary)
            .putString("report",report.append("\n").append(notice).toString()).apply();
    }
}
