package dev.luma;

import static org.junit.Assert.*;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.android.controller.ActivityController;
import static org.robolectric.Shadows.shadowOf;
import android.os.Looper;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=33,qualifiers="w390dp-h844dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class UiTest {
    private MainActivity ui;
    private ActivityController<MainActivity> controller;

    @Before public void setup() {
        controller=Robolectric.buildActivity(MainActivity.class).setup();
        ui=controller.get();
        ui.p.p.edit().clear().putBoolean("motion",false).commit();
        ui.render(false);
    }

    @After public void cleanup() { controller.pause().stop().destroy(); }
    View find(View v,String description) {
        if (description.contentEquals(v.getContentDescription()==null?"":v.getContentDescription())) return v;
        if (v instanceof ViewGroup g) for (int i=0;i<g.getChildCount();i++) {
            View found=find(g.getChildAt(i),description);
            if (found!=null) return found;
        }
        return null;
    }
    View target(String description) {
        View t=find(ui.container,description);
        assertNotNull(description,t);
        return t;
    }

    @Test public void navigationAndThemeStayInSync() {
        target("Настройки").performClick();
        assertTrue(target("Настройки").isSelected());
        target("Главная").performClick();
        assertEquals(MainActivity.HOME,ui.page);
        assertTrue(target("Главная").isSelected());
        assertFalse(target("Настройки").isSelected());
        target("Темы").performClick();
        target("Полюс").performClick();
        assertEquals(1,ui.p.number("theme",-1));
        assertSame(Look.ALL[1],ui.a);
        assertTrue(target("Главная").isSelected());
        ui.navigate(MainActivity.SETTINGS);
        ui.navigate(MainActivity.THEMES);
        ui.back();
        assertTrue(target("Настройки").isSelected());
        ui.back();
        assertTrue(target("Главная").isSelected());
    }

    static void save(Bitmap b,String name) throws IOException {
        File out=new File("build/previews");
        out.mkdirs();
        try (FileOutputStream stream=new FileOutputStream(new File(out,name+".png"))) {
            b.compress(Bitmap.CompressFormat.PNG,100,stream);
        }
    }

    Bitmap capture(int w,int h) {
        shadowOf(Looper.getMainLooper()).idle();
        View v=ui.container;
        v.setPadding(0,0,0,0);
        v.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));
        v.layout(0,0,w,h);
        Bitmap b=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        b.eraseColor(ui.a.bg);
        v.draw(new Canvas(b));
        return b;
    }

    @Test public void drawAllScenesAndPages() throws Exception {
        Bitmap contact=Bitmap.createBitmap(4*200,6*165,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(contact);
        Set<String> names=new HashSet<>();
        for (int i=0;i<Look.ALL.length;i++) {
            Look look=Look.ALL[i];
            assertTrue(names.add(look.name));
            ui.p.put("theme",i); ui.navigate(MainActivity.HOME);
            Bitmap b=capture(390,810);
            if (i<5) save(b,"home"+i);
            c.drawBitmap(b,new Rect(0,0,390,357),new Rect(i%4*200,i/4*165,i%4*200+200,i/4*165+165),new Paint(Paint.FILTER_BITMAP_FLAG));
            b.recycle();
        }
        save(contact,"gallery");
        ui.p.put("theme",0);
        for (int j:new int[]{1,3,4}) {
            ui.navigate(j);save(capture(390,810),"page"+j);
            capture(320,570).recycle();
        }
    }

    @Test public void proxyAndVpnHaveIndependentQuicSettings() throws Exception {
        ui.p.put("vpn",false);
        assertFalse(ui.p.quicOff());
        ui.navigate(MainActivity.HOME);
        save(capture(390,810),"proxy");
        ui.p.put(ui.p.quicKey(),true);
        ui.p.put("vpn",true);
        assertTrue(ui.p.quicOff());
        ui.p.put(ui.p.quicKey(),false);
        ui.p.put("vpn",false);
        assertTrue(ui.p.quicOff());
        ui.p.put("vpn",true);
        assertFalse(ui.p.quicOff());
    }

    @Test public void checkedSelectionMovesBeforeOtherApps() {
        LinearLayout parent=new LinearLayout(ui);
        ui.p.put("filter",1);
        AppPanel filter=new AppPanel(ui,parent);
        filter.count=new TextView(ui);
        filter.search=new EditText(ui);
        filter.list=new ListView(ui);
        AppPanel.Entry alpha=new AppPanel.Entry("test.alpha","Alpha");
        AppPanel.Entry zulu=new AppPanel.Entry("test.zulu","Zulu");
        filter.apps.add(alpha);filter.apps.add(zulu);
        filter.mark(zulu);
        assertSame(zulu,filter.shown.get(0));
        assertTrue(ui.p.list("apps").contains(zulu.pkg));
        filter.search.setText("alpha");filter.display();
        assertEquals(Collections.singletonList(alpha),filter.shown);
        filter.search.setText("");filter.mark(zulu);
        assertSame(alpha,filter.shown.get(0));
        assertTrue(ui.p.list("apps").isEmpty());
    }

    @Test public void unsuccessfulRunNeverReplacesSelection() {
        ui.p.save("targets",Collections.singleton("one.test"));
        ui.navigate(MainActivity.LAB);
        String key=ui.p.profileKey();
        ui.p.put(key,Strategy.DOUBLE.ordinal());
        Lab lab=new Lab(ui);
        Trial.Score unsteady=new Trial.Score(Strategy.EARLY);
        unsteady.attempts=unsteady.rounds=3;
        unsteady.samples.addAll(Arrays.asList(110,145));
        lab.store(Collections.singletonList(unsteady),ui.p.network(),key,"");
        assertSame(Strategy.DOUBLE,ui.p.profile());
        unsteady.samples.add(501);
        lab.store(Collections.singletonList(unsteady),ui.p.network(),key,"");
        assertSame(Strategy.DOUBLE,ui.p.profile());
        assertTrue(ui.p.text("report","").contains("501 мс"));
        unsteady.samples.set(2,157);
        lab.store(Collections.singletonList(unsteady),ui.p.network(),key,"");
        assertSame(Strategy.EARLY,ui.p.profile());
        ui.render(false);
        assertNotNull(ui.body.findViewWithTag("scores"));
        Lab.notice="";
    }
}
