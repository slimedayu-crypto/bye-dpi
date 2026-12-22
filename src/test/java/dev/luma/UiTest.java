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
        capture(390,810).recycle();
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
        Bitmap contact=Bitmap.createBitmap(4*200,((Look.ALL.length+3)/4)*165,Bitmap.Config.ARGB_8888);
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

    @Test public void eachSceneMovesAndPausedFramesAreDeterministic() throws IOException {
        Bitmap frame=Bitmap.createBitmap(400,330,Bitmap.Config.ARGB_8888);
        Bitmap shifted=Bitmap.createBitmap(400,330,Bitmap.Config.ARGB_8888);
        for (Look look:Look.ALL) {
            Scape.Frame asset=Scape.read(ui.getAssets(),look,false);
            assertTrue(look.name,asset.bytes()<=Scape.LIMIT);
            assertEquals(1024,asset.base.getWidth());
            assertEquals(845,asset.base.getHeight());
            assertEquals(1024,asset.active.getWidth());
            assertEquals(845,asset.active.getHeight());
            assertFalse(look.name,asset.base.sameAs(asset.active));
            assertEquals(400,Scape.read(ui.getAssets(),look,true).base.getWidth());
            LivingScene scene=asset.motion;
            frame.eraseColor(0);
            shifted.eraseColor(0);
            scene.draw(new Canvas(frame),0,1);
            scene.draw(new Canvas(shifted),1.23f,1);
            assertFalse(look.name,frame.sameAs(shifted));
            shifted.eraseColor(0);
            scene.draw(new Canvas(shifted),24,1);
            assertTrue(look.name,frame.sameAs(shifted));
        }
        frame.recycle();shifted.recycle();
    }

    private static int changePercent(Bitmap before,Bitmap after) {
        int count=0,changed=0;
        for(int y=0;y<before.getHeight();y+=4)for(int x=0;x<before.getWidth();x+=4){
            int a=before.getPixel(x,y),b=after.getPixel(x,y);
            int delta=Math.abs(Color.red(a)-Color.red(b))+Math.abs(Color.green(a)-Color.green(b))+
                    Math.abs(Color.blue(a)-Color.blue(b));
            if(delta>=36)changed++;
            count++;
        }
        return 100*changed/count;
    }

    @Test public void allThemesRespondToServiceEvenWithAnimationsDisabled() throws IOException {
        Bitmap contact=Bitmap.createBitmap(4*240,18*198,Bitmap.Config.ARGB_8888);
        Canvas grid=new Canvas(contact);
        Paint sampling=new Paint(Paint.FILTER_BITMAP_FLAG);
        int min=100;
        for(int i=0;i<Look.ALL.length;i++) {
            Look theme=Look.ALL[i];
            ui.p.put("theme",i);
            ui.navigate(MainActivity.HOME);
            try {
                Bitmap before=capture(390,810);
                Session.update(Session.Stage.STARTING);
                Bitmap pending=capture(390,810);
                // Crop out status text, buttons, header and clock, compare only the landscape.
                Bitmap off=Bitmap.createBitmap(before,0,76,390,166);
                assertTrue(theme.name,off.sameAs(Bitmap.createBitmap(pending,0,76,390,166)));
                Session.update(Session.Stage.ON);
                Bitmap after=capture(390,810);
                Bitmap on=Bitmap.createBitmap(after,0,76,390,166);
                int delta=changePercent(off,on);
                min=Math.min(delta,min);
                assertTrue(theme.name+" changed only "+delta+"%",delta>=15);
                if(i<4)save(after,"connected"+i);
                if(i==25) {save(before,"ground");save(after,"air");}
                int x=(i%2)*480,y=(i/2)*198;
                Rect source=new Rect(0,0,390,380);
                grid.drawBitmap(before,source,new Rect(x,y,x+240,y+198),sampling);
                grid.drawBitmap(after,source,new Rect(x+240,y,x+480,y+198),sampling);
                Session.update(Session.Stage.STOPPING);
                Session.update(Session.Stage.OFF);
                Bitmap rest=capture(390,810);
                assertTrue(theme.name,off.sameAs(Bitmap.createBitmap(rest,0,76,390,166)));
                before.recycle();pending.recycle();after.recycle();rest.recycle();off.recycle();on.recycle();
            } finally {Session.update(Session.Stage.OFF);}
        }
        System.out.println("Smallest landscape change "+min+"%");
        save(contact,"states");
        contact.recycle();
    }

    @Test public void previewsAreIndependentFromConnection() {
        ui.navigate(MainActivity.THEMES);
        Bitmap initial=capture(390,810);
        assertTrue(target("При подключении").isSelected());
        target("Отключено").performClick();
        Bitmap idle=capture(390,810);
        assertEquals(Session.Stage.OFF,Session.stage);
        assertTrue(target("Отключено").isSelected());
        assertTrue(changePercent(initial,idle)>6);
        target("При подключении").performClick();
        Bitmap restored=capture(390,810);
        assertTrue(restored.sameAs(initial));
        assertEquals(Session.Stage.OFF,Session.stage);
        target("Полюс").performClick();
        assertEquals(1,ui.a.index());
        assertNotNull(target("Подключить"));
        initial.recycle();idle.recycle();restored.recycle();
    }

    @Test public void interruptedTransitionSettlesWhenHidden() {
        ui.p.put("motion",true);
        ui.render(false);
        Bitmap before=capture(390,810);
        Atmosphere view=atmosphere();
        view.onVisibilityAggregated(true);
        view.onWindowFocusChanged(true);
        assertTrue(view.isPlaying());
        try {
            Session.update(Session.Stage.ON);
            view.onWindowFocusChanged(false);
            assertFalse(view.isPlaying());
            Bitmap after=capture(390,810);
            assertTrue(changePercent(Bitmap.createBitmap(before,0,80,390,145),
                Bitmap.createBitmap(after,0,80,390,145))>15);
            view.onWindowFocusChanged(true);
            Session.update(Session.Stage.OFF);
            view.onVisibilityAggregated(false);
            assertTrue(Bitmap.createBitmap(before,0,80,390,145).sameAs(Bitmap.createBitmap(capture(390,810),0,80,390,145)));
        } finally {Session.update(Session.Stage.OFF);}
    }

    private Atmosphere atmosphere() {
        ViewGroup content=(ViewGroup)ui.scroll.getChildAt(0);
        ViewGroup frame=(ViewGroup)content.getChildAt(0);
        return (Atmosphere)frame.getChildAt(1);
    }

    @Test public void onlyVisibleHomePlaysMotion() {
        capture(390,810).recycle();
        Atmosphere scene=atmosphere();
        scene.onVisibilityAggregated(true);scene.onWindowFocusChanged(true);
        assertFalse(scene.isPlaying());
        ui.p.put("motion",true);
        ui.render(false);
        capture(390,810).recycle();
        scene=atmosphere();
        scene.onVisibilityAggregated(true);scene.onWindowFocusChanged(true);
        assertTrue(scene.isPlaying());
        scene.onWindowFocusChanged(false);
        assertFalse(scene.isPlaying());
        scene.onWindowFocusChanged(true);
        assertTrue(scene.isPlaying());
        scene.onVisibilityAggregated(false);
        assertFalse(scene.isPlaying());
        scene.onVisibilityAggregated(true);
        assertTrue(scene.isPlaying());
        ui.navigate(MainActivity.SETTINGS);
        assertFalse(scene.isPlaying());
    }

    @Test public void galleryFiltersKeepStableIndices() throws Exception {
        assertEquals(36,Look.ALL.length);
        assertEquals("Перевал",Look.ALL[0].name);
        assertEquals("Корона",Look.ALL[23].name);
        ui.navigate(MainActivity.THEMES);
        capture(390,810).recycle();
        target("Новые").performClick();
        save(capture(390,810),"newthemes");
        assertTrue(target("Новые").isSelected());
        target("Ханами").performClick();
        assertEquals(24,ui.p.number("theme",-1));
        assertEquals(MainActivity.HOME,ui.page);
        save(capture(390,810),"hanami");
        ui.navigate(MainActivity.THEMES);
        capture(320,570).recycle();
        target("Светлые").performClick();
        capture(320,570).recycle();
        assertNotNull(target("Шёлк"));
        target("Тёмные").performClick();
        capture(320,570).recycle();
        assertNotNull(target("Перевал"));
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

    @Test public void repeatedNavigationReusesTheHomeAndReflectsModeChanges() {
        View power=target("Подключить"), nav=target("Главная");
        for(int i=0;i<5;i++) {
            target("Подбор").performClick();
            assertTrue(target("Подбор").isSelected());
            target("Настройки").performClick();
            target("Главная").performClick();
            assertSame(nav,target("Главная"));
            assertSame(power,target("Подключить"));
        }
        View proxy=target("SOCKS5");
        proxy.performClick();
        assertTrue(proxy.isSelected());
        assertFalse(ui.p.vpn());
        assertSame(power,target("Подключить"));
        assertNull(find(ui.container,"TikTok"));
        target("Настройки").performClick();
        assertNotNull(target("Ограничить QUIC · SOCKS5, выключено"));
        target("Главная").performClick();
        target("VPN").performClick();
        assertTrue(target("VPN").isSelected());
    }

    @Test public void selectionAndProgressKeepTheExistingViews() {
        ui.navigate(MainActivity.LAB);
        View site=target("YouTube");
        site.performClick();
        assertSame(site,target("YouTube"));
        assertTrue(site.isSelected());
        assertTrue(ui.p.list("targets").contains("www.youtube.com"));
        site.performClick();
        assertFalse(site.isSelected());
        Trial trial=new Trial(Collections.singleton("sample.test"),false,Dns.SYSTEM,Trial.ALL,v->{},null);
        try {
            Lab.running=trial;Lab.step="Первый этап";Lab.changed();
            TextView progress=ui.progress;
            assertNotNull(progress);
            Lab.step="Второй этап";Lab.changed();
            assertSame(progress,ui.progress);
            assertEquals("Второй этап",progress.getText().toString());
        } finally {
            trial.cancel();trial.pool.shutdownNow();trial.timer.shutdownNow();Lab.done();
        }
    }

    @Test public void reusedRowTracksItsBoundAppAndDoesNotRecreateChildren() {
        ui.p.put("filter",1);
        AppPanel panel=new AppPanel(ui,new LinearLayout(ui));
        panel.count=new TextView(ui);panel.search=new EditText(ui);panel.list=new ListView(ui);
        AppPanel.Entry one=new AppPanel.Entry("test.a","First"),two=new AppPanel.Entry("test.b","Second");
        panel.apps.add(one);panel.apps.add(two);
        panel.icons.put(one.pkg,new android.graphics.drawable.ColorDrawable(Color.RED));
        panel.icons.put(two.pkg,new android.graphics.drawable.ColorDrawable(Color.BLUE));
        panel.display();
        ViewGroup row=(ViewGroup)panel.adapter.getView(0,null,panel.list);
        ImageView icon=(ImageView)row.getChildAt(0);
        assertSame(row,panel.adapter.getView(1,row,panel.list));
        assertSame(icon,row.getChildAt(0));
        assertSame(panel.icons.get(two.pkg),icon.getDrawable());
        row.performClick();
        assertSame(two,panel.shown.get(0));
        assertEquals(Collections.singleton(two.pkg),ui.p.list("apps"));
    }

    @Test public void disabledMotionAndSmallScreenLayout() throws Exception {
        assertFalse(ui.motion);
        ui.navigate(MainActivity.SETTINGS);
        assertEquals(1,ui.container.getChildAt(0).getAlpha(),0.001);
        ui.navigate(MainActivity.HOME);
        capture(320,570).recycle();
        assertTrue(target("VPN").isSelected());
        ui.p.put("motion",true);
        ui.navigate(MainActivity.LAB);
        ui.navigate(MainActivity.HOME);
        assertTrue(target("Главная").isSelected());
        assertNotNull(target("Подключить"));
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
