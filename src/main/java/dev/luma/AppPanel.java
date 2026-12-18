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
        final String pkg, title, keywords;
        Entry(String pkg,String title) { this.pkg=pkg; this.title=title; keywords=(title+" "+pkg).toLowerCase(Locale.ROOT); }
    }
    final MainActivity ui;
    final LinearLayout panel;
    final Prefs p;
    final Look look;
    final List<Entry> apps=new ArrayList<>(), shown=new ArrayList<>();
    final Set<String> selected;
    final android.util.LruCache<String,Drawable> icons=new android.util.LruCache<>(36);
    final Adapter adapter=new Adapter();
    volatile boolean detached;
    ChoiceBar modes;
    String lastPicked;
    final List<Entry> others=new ArrayList<>();
    TextView count;
    EditText search;
    ListView list;

    AppPanel(MainActivity ui,LinearLayout panel) {
        this.ui=ui; this.panel=panel; this.p=ui.p; this.look=ui.a;selected=p.list("apps");
    }
    void build() {
        ui.pad(panel,19,0);
        ui.gap(panel,20);ui.header(panel,"Приложения",30);ui.gap(panel,15);
        modes=ui.segments(panel,new String[]{"Все","Только эти","Кроме этих"},p.filter(),i->{
            if (p.filter()!=i && ui.mutable()) { p.put("filter",i);modes.select(i,true);display(); }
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
        panel.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
            public void onViewAttachedToWindow(View v) {detached=false;}
            public void onViewDetachedFromWindow(View v) {detached=true;}
        });
        Set<String> retained=new HashSet<>(selected);
        loader.execute(()->{
            PackageManager pm=ui.getPackageManager();
            Map<String,Entry> result=new HashMap<>();
            for (ResolveInfo info:pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0)) {
                if (detached) return;
                String name=info.activityInfo.packageName;
                if (!name.equals(ui.getPackageName()) && !result.containsKey(name))
                    result.put(name,new Entry(name,info.loadLabel(pm).toString()));
            }
            for (String pkg:retained) result.putIfAbsent(pkg,new Entry(pkg,pkg));
            List<Entry> ordered=new ArrayList<>(result.values());
            ordered.sort(Comparator.comparing((Entry e)->e.title,String.CASE_INSENSITIVE_ORDER).thenComparing(e->e.pkg));
            ui.runOnUiThread(()->{
                if (panel.getParent()==null || ui.isDestroyed()) return;
                apps.addAll(ordered); display();
            });
        });
    }

    void display() {
        String q=search.getText().toString().trim().toLowerCase(Locale.ROOT);
        shown.clear();others.clear();
        boolean filtering=p.filter()!=0;
        for (Entry e:apps) {
            if (!e.keywords.contains(q)) continue;
            if (filtering && selected.contains(e.pkg)) shown.add(e);
            else others.add(e);
        }
        shown.addAll(others);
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
            p.put("filter",1);
            if (modes!=null) modes.select(1,true);
        } else if (!selected.add(e.pkg)) selected.remove(e.pkg);
        lastPicked=e.pkg;
        p.save("apps",selected);display();
    }

    // Bind live data to reusable rows. A late icon load may never paint a different app.
    final class Row {
        final LinearLayout root=ui.row();
        final ImageView image;
        final TextView title,pkg;
        final LinearLayout badge;
        final View check;
        Entry item;
        boolean marked;
        Row() {
            root.setTag(this);ui.pad(root,10,11);
            image=ui.add(root,new ImageView(ui),39,39);
            image.setBackground(ui.shape(look.tint,12,0));
            ui.gap(root,12);
            LinearLayout txt=ui.flex(root,ui.col(),W);
            title=ui.add(txt,ui.label("",16,look.text,true));
            title.setMaxLines(2);title.setEllipsize(TextUtils.TruncateAt.END);
            ui.gap(txt,3);
            pkg=ui.add(txt,ui.label("",12,look.dim,false));
            pkg.setSingleLine(true);pkg.setEllipsize(TextUtils.TruncateAt.END);
            ui.gap(root,10);
            badge=ui.add(root,ui.row(),24,24);
            badge.setGravity(Gravity.CENTER);
            check=ui.icon(badge,I.CHECK,17,look.onAccent);
        }
        void bind(Entry e) {
            boolean on=p.filter()!=0 && selected.contains(e.pkg);
            if (item==e && marked==on) return;
            if (item==null || marked!=on) {
                badge.setBackground(ui.shape(on?look.accent:0,16,on?0:look.dim));
                check.setVisibility(on?View.VISIBLE:View.INVISIBLE);
                ui.press(root,on?look.tint:0,look.radius,0,()->mark(item));
                root.setSelected(on);
            }
            marked=on;
            root.setContentDescription(e.title+(on?", выбрано":""));
            badge.animate().cancel();
            badge.setScaleX(1);badge.setScaleY(1);
            if (e.pkg.equals(lastPicked) && ui.motion) {
                lastPicked=null;
                badge.setScaleX(.62f);badge.setScaleY(.62f);
                badge.animate().scaleX(1).scaleY(1).setDuration(210).setInterpolator(Motion.EASE).start();
            }
            if (item==e) return;
            item=e;
            title.setText(e.title);pkg.setText(e.pkg);
            Drawable icon=icons.get(e.pkg);
            image.setImageDrawable(icon);
            if (icon==null) loader.execute(()->{
                if (detached) return;
                try {
                    Drawable value=icons.get(e.pkg);
                    if (value==null) {
                        value=ui.getPackageManager().getApplicationIcon(e.pkg);
                        icons.put(e.pkg,value);
                    }
                    Drawable loaded=value;
                    ui.runOnUiThread(()->{if (item==e && panel.getParent()!=null) image.setImageDrawable(loaded);});
                } catch (PackageManager.NameNotFoundException ignored) {}
            });
        }
    }

    final class Adapter extends BaseAdapter {
        public int getCount() { return shown.size(); }
        public Entry getItem(int index) { return shown.get(index); }
        public long getItemId(int index) { return index; }
        public View getView(int i,View recycled,ViewGroup parent) {
            Row holder=recycled==null?new Row():(Row)recycled.getTag();
            holder.bind(getItem(i));
            return holder.root;
        }
    }
}
