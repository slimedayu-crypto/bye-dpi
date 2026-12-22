package dev.luma;

import android.view.*;
import android.widget.*;
import java.util.*;
import static dev.luma.Screen.*;
import static dev.luma.Glyph.I;

/** Two reusable previews per row. Off-screen illustrations stay out of the view tree. */
final class Gallery extends BaseAdapter {
    final MainActivity ui;
    final Look palette;
    final int current;
    final List<Integer> ids=new ArrayList<>();
    final ListView list;
    ChoiceBar filters,preview;
    boolean lit=true;

    Gallery(MainActivity ui,LinearLayout parent) {
        this.ui=ui;palette=ui.a;current=ui.p.number("theme",0);
        ui.pad(parent,17,0);
        ui.gap(parent,12);
        LinearLayout title=ui.add(parent,ui.row());
        ui.add(title,ui.action(I.BACK,"Назад",palette.text,palette.surface,ui::back),46,46);ui.gap(title,12);
        ui.flex(title,ui.label("Оформление",23,palette.text,true),W);
        ui.add(title,ui.label(Look.ALL.length+" тем",13,palette.dim,false),W,W);
        ui.gap(parent,12);
        list=new ListView(ui);
        list.setVerticalScrollBarEnabled(false);
        list.setDivider(null);list.setDividerHeight(0);
        LinearLayout header=ui.col();
        ui.toggle(ui.panel(header),"Анимация","Переходы, нажатия и пейзаж","motion",true,()->true);
        ui.gap(header,12);
        filters=ui.segments(header,new String[]{"Все","Новые","Светлые","Тёмные"},0,this::filter);
        ui.gap(header,12);
        preview=ui.add(header,new ChoiceBar(ui,new String[]{"Отключено","При подключении"},null,false,1,i->{
            lit=i==1;
            preview.select(i,true);
            notifyDataSetChanged();
        }));
        ui.gap(header,12);
        list.addHeaderView(header,null,false);
        list.setAdapter(this);
        parent.addView(list,new LinearLayout.LayoutParams(F,0,1));
        filter(0);
    }
    void filter(int index) {
        filters.select(index,true);
        ids.clear();
        for (int i=0;i<Look.ALL.length;i++) {
            if (index==0 || index==1 && i>=Look.ORIGINAL ||
                    index==2 && Look.ALL[i].light || index==3 && !Look.ALL[i].light) ids.add(i);
        }
        notifyDataSetChanged();list.setSelection(0);
    }

    final class Tile {
        final LinearLayout box;
        final TextView name;
        final View swatch,check;
        final Scape scene;
        int index=-1;
        Tile(LinearLayout row) {
            box=ui.flex(row,ui.col(),W);
            ui.pad(box,4,4);
            scene=ui.add(box,new Scape(ui,palette,true),F,123);
            scene.setBackground(ui.shape(palette.sky,13,0));scene.setClipToOutline(true);
            LinearLayout meta=ui.add(box,ui.row());ui.pad(meta,8,9);
            swatch=ui.add(meta,new View(ui),10,10);ui.gap(meta,7);
            name=ui.flex(meta,ui.label("",14,palette.text,true),W);
            name.setSingleLine();name.setHeight(ui.dp(20));
            name.setAutoSizeTextTypeUniformWithConfiguration(10,14,1,android.util.TypedValue.COMPLEX_UNIT_SP);
            check=ui.icon(meta,I.CHECK,15,palette.accent);
        }
        void bind(int id) {
            box.setVisibility(id<0?View.INVISIBLE:View.VISIBLE);
            if (id<0) return;
            Look theme=Look.ALL[id];
            scene.preview(theme,lit);
            if (index==id) return;
            index=id;
            boolean active=current==id;
            box.setSelected(active);box.setContentDescription(theme.name);
            check.setVisibility(active?View.VISIBLE:View.GONE);
            name.setText(theme.name);
            swatch.setBackground(ui.shape(theme.accent,10,0));
            ui.press(box,palette.surface,16,active?palette.accent:palette.line,()->{
                ui.p.put("theme",id);ui.navigate(MainActivity.HOME);
            });
        }
    }

    @Override public int getCount() {return (ids.size()+1)/2;}
    @Override public Object getItem(int position) {return ids.get(position*2);}
    @Override public long getItemId(int position) {return position;}
    @Override public boolean areAllItemsEnabled() {return false;}
    @Override public boolean isEnabled(int position) {return false;}
    @Override public View getView(int position,View recycled,ViewGroup parent) {
        LinearLayout row=(LinearLayout)recycled;
        if (row==null) {
            row=ui.row();row.setBaselineAligned(false);
            row.setPadding(0,0,0,ui.dp(12));
            Tile first=new Tile(row);ui.gap(row,11);
            row.setTag(new Tile[]{first,new Tile(row)});
        }
        Tile[] pair=(Tile[])row.getTag();
        int i=position*2;
        pair[0].bind(ids.get(i));
        pair[1].bind(i+1<ids.size()?ids.get(i+1):-1);
        return row;
    }
}
