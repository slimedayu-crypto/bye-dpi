package dev.luma;

import android.content.*;
import android.content.pm.*;
import android.graphics.drawable.Drawable;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;

import static dev.luma.Glyph.I;
import static dev.luma.Screen.*;

final class AppPanel {
    static final ExecutorService loader=Executors.newSingleThreadExecutor();
    static final class Entry {
        final String pkg, title;
        Entry(String pkg,String title) { this.pkg=pkg; this.title=title; }
    }
    final MainActivity ui;
    final LinearLayout panel;
    final Prefs p;
    final Look look;
    final List<Entry> apps=new ArrayList<>(), shown=new ArrayList<>();
    final Set<String> selected;
    final android.util.LruCache<String,Drawable> icons=new android.util.LruCache<>(36);
    final Adapter adapter=new Adapter();
    TextView count;
    EditText search;
    ListView list;

    AppPanel(MainActivity ui,LinearLayout panel) {
        this.ui=ui; this.panel=panel; this.p=ui.p; this.look=ui.a;selected=p.list("apps");
    }
    void build() {
        ui.pad(panel,19,0);
        ui.gap(panel,20);ui.header(panel,"Приложения",30);ui.gap(panel,15);
        ui.segments(panel,new String[]{"Все","Только эти","Кроме этих"},p.filter(),i->{
            if (ui.mutable()) { p.put("filter",i);ui.render(false); }
        });
        ui.gap(panel,13);
        count=ui.note(panel,"Читаю список приложений…");ui.gap(panel,12);
        search=ui.add(panel,ui.field("Поиск приложений",""));
        ui.gap(panel,8);
        list=new ListView(ui);
        list.setDivider(null); list.setVerticalScrollBarEnabled(false);
        list.setAdapter(adapter);
        panel.addView(list,new LinearLayout.LayoutParams(F,0,1));
        search.addTextChangedListener(new TextWatcher() {
            public void afterTextChanged(Editable s) { display(); }
            public void beforeTextChanged(CharSequence s,int a,int b,int c) {}
            public void onTextChanged(CharSequence s,int a,int b,int c) {}
        });
        Set<String> retained=new HashSet<>(selected);
        loader.execute(()->{
            PackageManager pm=ui.getPackageManager();
            Map<String,Entry> result=new HashMap<>();
            for (ResolveInfo info:pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0)) {
                String name=info.activityInfo.packageName;
                if (!name.equals(ui.getPackageName()) && !result.containsKey(name))
                    result.put(name,new Entry(name,info.loadLabel(pm).toString()));
            }
            for (String pkg:retained) result.putIfAbsent(pkg,new Entry(pkg,pkg));
            ui.runOnUiThread(()->{
                if (panel.getParent()==null || ui.isDestroyed()) return;
                apps.addAll(result.values()); display();
            });
        });
    }

    void display() {
        String q=search.getText().toString().trim().toLowerCase(Locale.ROOT);
        shown.clear();
        for (Entry e:apps) if ((e.title+" "+e.pkg).toLowerCase(Locale.ROOT).contains(q)) shown.add(e);
        shown.sort(Comparator.comparingInt((Entry e)->selected.contains(e.pkg)?0:1)
            .thenComparing(e->e.title,String.CASE_INSENSITIVE_ORDER).thenComparing(e->e.pkg));
        count.setText(!p.vpn()?"Фильтр действует только в режиме VPN":
            shown.isEmpty()?"Приложения не найдены":p.filter()==0?"VPN для всех. Выбор включит режим «Только эти»":
            (p.filter()==1?"Через VPN   ·   ":"Напрямую   ·   ")+selected.size()+"    /    "+apps.size());
        adapter.notifyDataSetChanged();
        list.setSelection(0);
    }

    void mark(Entry e) {
        if (!ui.mutable()) return;
        if (p.filter()==0) {
            selected.clear(); selected.add(e.pkg);
            p.save("apps",selected); p.put("filter",1);ui.render(false);
        } else {
            if (!selected.add(e.pkg)) selected.remove(e.pkg);
            p.save("apps",selected);display();
        }
    }

    final class Adapter extends BaseAdapter {
        public int getCount() { return shown.size(); }
        public Entry getItem(int index) { return shown.get(index); }
        public long getItemId(int index) { return index; }
        public View getView(int i,View recycled,ViewGroup parent) {
            Entry e=getItem(i); boolean on=p.filter()!=0 && selected.contains(e.pkg);
            LinearLayout row=recycled==null?ui.row():(LinearLayout)recycled;
            row.removeAllViews();ui.pad(row,10,11);
            ImageView image=ui.add(row,new ImageView(ui),39,39);
            image.setBackground(ui.shape(look.tint,12,0));
            image.setImageDrawable(icons.get(e.pkg));ui.gap(row,12);
            if (image.getDrawable()==null) loader.execute(()->{
                try {
                    Drawable d=ui.getPackageManager().getApplicationIcon(e.pkg);
                    icons.put(e.pkg,d);
                    ui.runOnUiThread(()->{ if (image.getParent()!=null) image.setImageDrawable(d); });
                } catch (PackageManager.NameNotFoundException ignored) {}
            });
            LinearLayout txt=ui.flex(row,ui.col(),W);
            TextView title=ui.add(txt,ui.label(e.title,16,look.text,true));
            title.setMaxLines(2); title.setEllipsize(TextUtils.TruncateAt.END);
            ui.gap(txt,3);
            TextView pkg=ui.add(txt,ui.label(e.pkg,12,look.dim,false));
            pkg.setSingleLine(true);pkg.setEllipsize(TextUtils.TruncateAt.END);
            ui.gap(row,10);
            LinearLayout badge=ui.add(row,ui.row(),24,24);
            badge.setGravity(Gravity.CENTER);
            badge.setBackground(ui.shape(on?look.accent:0,16,on?0:look.dim));
            if (on) ui.icon(badge,I.CHECK,17,look.onAccent);
            row.setContentDescription(e.title+(on?", выбрано":""));
            ui.press(row,on?look.tint:0,look.radius,0,()->mark(e));
            return row;
        }
    }
}
