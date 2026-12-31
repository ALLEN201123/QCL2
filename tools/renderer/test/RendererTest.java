package com.qcl.launcher.launcher.q2;

import android.app.Activity;
import android.app.Application;
import android.app.Dialog;
import android.os.Build;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.ScrollView;
import android.widget.TextView;

import com.google.gson.Gson;
import com.qcl.launcher.R;
import com.qcl.launcher.launcher.launch.RendererCompat;
import com.qcl.launcher.launcher.launch.SfpewLayer;
import com.qcl.launcher.launcher.launch.check.LaunchPreflightChecks;
import com.qcl.launcher.launcher.setting.game.GameLaunchSetting;
import com.qcl.launcher.launcher.setting.game.PrivateGameSetting;
import com.qcl.launcher.manifest.AppManifest;

import net.kdt.pojavlaunch.utils.JREUtils;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.*;
import org.robolectric.shadows.ShadowDialog;

import java.io.File;
import java.lang.reflect.Method;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.*;
import static java.nio.charset.StandardCharsets.UTF_8;

/** Robolectric 4.12.2: use -Dqcl.fixture=<private test directory containing native/ from one ABI>.
 * No game or graphics driver. Intercept only JNI initialization/dlopen, not the Java selectors. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=34, application=Application.class, shadows=RendererTest.Loader.class,
        instrumentedPackages={"net.kdt.pojavlaunch.utils"},
        qualifiers="zh-rCN-sw320dp-w568dp-h320dp-land-night-xhdpi")
public class RendererTest {
    @Implements(value=JREUtils.class, isInAndroidSdk=false)
    public static final class Loader {
        static final List<String> opened = new ArrayList<>();
        @Implementation public static void __staticInitializer__() {}
        @Implementation public static boolean dlopen(String name) {
            opened.add(name);
            return true;
        }
    }

    private Activity a;
    private File folder;
    private String version;
    private PrivateGameSetting global;
    private Path settings;
    private static final Gson JSON = new Gson();
    private static final String HOLY="opengles2", NG="ng_gl4es";

    @Before public void before() throws Exception {
        Path root=Paths.get(System.getProperty("qcl.fixture")).toRealPath();
        folder=root.resolve("native").toFile();
        assertTrue(new File(folder,"libgl4es_114.so").isFile());
        assertTrue(new File(folder,"libng_gl4es.so").isFile());
        Path work=Files.createTempDirectory(root,"cases-");
        AppManifest.SETTING_DIR=work.toString();
        version=Files.createDirectories(work.resolve("versions/rd-161348")).toString();
        settings=work.resolve("private_game_setting.json");
        a=Robolectric.buildActivity(Activity.class).setup().get();
        a.getApplicationInfo().nativeLibraryDir=folder.toString();
        global=JSON.fromJson("{\"enable\":true,\"forceEnable\":true,\"javaSetting\":{},"
                +"\"ramSetting\":{},\"gameDirSetting\":{},\"boatLauncherSetting\":{},"
                +"\"pojavLauncherSetting\":{\"renderer\":\"ng_gl4es\",\"enable\":true,\"vulkanDriverSystem\":true},"
                +"\"scaleFactor\":1,\"controlLayout\":\"untouched\"}",PrivateGameSetting.class);
        Files.write(settings,JSON.toJson(global).getBytes(UTF_8));
    }
    @After public void after() {
        if(a!=null)a.finish();
    }

    private static GameLaunchSetting launched(String choice) {
        return new GameLaunchSetting(null,"home","rd-161348","java","","","game","boat",choice,
                false,1f,"root",128,256,"cfg","",false,false);
    }

    @Test public void runtimeLibrary() throws Exception {
        for (String choice:new String[]{HOLY,NG}) {
            String id=launched(choice).pojavRenderer;
            String so=HOLY.equals(id)?"libgl4es_114.so":"libng_gl4es.so";
            assertEquals(Build.VERSION.SDK_INT<26?HOLY:choice,id);
            assertEquals(so,RendererCompat.find(id).glName);
            assertEquals(folder.getAbsolutePath(),RendererCompat.resolveRendererLibDir(a,id,version,null));
            assertFalse(SfpewLayer.isLayerEnabled(a,id));
            assertEquals(so,JREUtils.getGraphicsLibrary(id));
            Loader.opened.clear();
            assertEquals(so,JREUtils.loadGraphicsLibrary(id));
            assertEquals(java.util.Collections.singletonList(so),Loader.opened);
            System.out.println("GL_ROUTE SDK="+Build.VERSION.SDK_INT+" "+choice+" => "+id+" => "+so);
        }
    }

    @Test public void versionScope() throws Exception {
        Path cfg=Paths.get(version,"qcl.cfg");
        byte[] before=Files.readAllBytes(settings);
        String snapshot=JSON.toJson(global);
        assertFalse(RendererSelection.save(global,version+"/absent",HOLY));
        assertFalse(RendererSelection.save(global,"",HOLY));
        assertFalse(RendererSelection.save(global,version,"unsupported"));
        assertFalse(Files.exists(cfg));
        assertEquals(launched(NG).pojavRenderer, RendererSelection.current(global,version));
        if(Build.VERSION.SDK_INT<26) {
            assertFalse(RendererSelection.save(global,version,NG));
            assertFalse(RendererSelection.save(global,null,HOLY));
            assertFalse(Files.exists(cfg));
        } else {
            assertTrue(RendererSelection.save(global,version,HOLY));
            PrivateGameSetting local=RendererSelection.version(version);
            assertTrue(local.enable);assertFalse(local.forceEnable);
            assertTrue(local.pojavLauncherSetting.vulkanDriverSystem);
            assertEquals("untouched",local.controlLayout);
            assertEquals(HOLY,RendererSelection.current(global,version));
            assertEquals(NG,RendererSelection.current(global,null));
            com.google.gson.JsonObject extra=JSON.toJsonTree(local).getAsJsonObject();
            extra.addProperty("unknown", "keep");
            extra.add("emptyField", com.google.gson.JsonNull.INSTANCE);
            Files.write(cfg, extra.toString().getBytes(UTF_8));
            assertTrue(RendererSelection.save(global,version,"mg"));
            com.google.gson.JsonObject edited=com.google.gson.JsonParser.parseString(
                    new String(Files.readAllBytes(cfg),UTF_8)).getAsJsonObject();
            assertEquals("keep",edited.get("unknown").getAsString());
            assertTrue(edited.get("emptyField").isJsonNull());
            assertEquals("mg",RendererSelection.current(global,version));
            local.enable=false;
            Files.write(cfg,JSON.toJson(local).getBytes(UTF_8));
            assertEquals(NG,RendererSelection.current(global,version));
            local.forceEnable=true;
            assertEquals(HOLY,RendererSelection.effective(global,local));
            local.pojavLauncherSetting.renderer=" ";
            assertEquals(NG,RendererSelection.effective(global,local));
            assertEquals(NG,RendererSelection.effective(null,null));
            Files.write(cfg,"{".getBytes(UTF_8));
            assertFalse(RendererSelection.save(global,version,HOLY));
            assertEquals("{",new String(Files.readAllBytes(cfg),UTF_8));
        }
        assertEquals(snapshot,JSON.toJson(global));
        assertArrayEquals(before,Files.readAllBytes(settings));
        System.out.println("GL_PROFILE scope, disabled, forced, absent and non-write cases passed");
    }

    @Test public void compatibility() throws Exception {
        Method issue=LaunchPreflightChecks.class.getDeclaredMethod("knownModIssue",android.content.Context.class,
                File.class,String.class,String.class);
        issue.setAccessible(true);
        for (String id:new String[]{HOLY,NG,"mg","zink","opengles3_vgpu",null}) {
            for(String mod:new String[]{"sodium","embeddium"}) {
                Object note=issue.invoke(null,a,new File("local-mod.jar"),mod,id);
                assertEquals(HOLY.equals(id)||NG.equals(id),note!=null);
            }
        }
        assertTrue(RendererPanel.supports(RendererCompat.find(HOLY),"rd-161348"));
        assertTrue(RendererPanel.supports(RendererCompat.find(NG),"pc-161148"));
        assertFalse(RendererPanel.supports(RendererCompat.find("zink"),"rd-161348"));
        assertFalse(RendererPanel.supports(RendererCompat.find("zink"),"pc-161148"));
        assertTrue(RendererPanel.supports(RendererCompat.find("zink"),"1.20.1"));
        System.out.println("GL_PREFLIGHT both GL4ES ids and 4 non-GL controls passed");
    }

    static <T extends View> void collect(View v,Class<T> t,List<T> values) {
        if(t.isInstance(v)) values.add(t.cast(v));
        if(v instanceof ViewGroup) {
            ViewGroup g=(ViewGroup)v;
            for(int i=0;i<g.getChildCount();i++)collect(g.getChildAt(i),t,values);
        }
    }
    static <T extends View> List<T> views(View v,Class<T> t) {
        List<T> items=new ArrayList<>();collect(v,t,items);return items;
    }
    static String text(View v){
        StringBuilder sb=new StringBuilder();
        for(TextView t:views(v,TextView.class)) sb.append(t.getText()).append('\n');
        return sb.toString();
    }
    static void layout(View v,int w,int h) {
        v.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));
        v.layout(0,0,w,h);
    }

    @Test public void landscapePicker() throws Exception {
        AtomicInteger writes = new AtomicInteger();
        layout(a.getWindow().getDecorView(),1136,640);
        RendererPanel.show(a,global,version,writes::incrementAndGet);
        Dialog d=ShadowDialog.getLatestDialog();
        assertNotNull(d);assertTrue(d.isShowing());
        View root=d.getWindow().getDecorView();
        layout(root,d.getWindow().getAttributes().width,d.getWindow().getAttributes().height);
        View holy=root.findViewWithTag(HOLY);
        assertNotNull(holy);
        assertTrue(text(holy),text(holy).contains(a.getString(R.string.q2_renderer_color)));
        assertTrue(text(root).contains("rd-161348"));
        ScrollView scroll=views(root,ScrollView.class).get(0);
        assertTrue(scroll.getHeight()>0);
        if(Build.VERSION.SDK_INT<26){
            assertTrue(text(root).contains(a.getString(R.string.q2_renderer_nougat)));
            assertTrue(text(holy).contains(a.getString(R.string.q2_renderer_current)));
            assertFalse(holy.isClickable());
            assertNull(root.findViewWithTag(NG));
            assertEquals(0,writes.get());
            d.dismiss();
        }else{
            for(RendererCompat.Info i:RendererCompat.ALL)assertNotNull(root.findViewWithTag(i.id));
            assertTrue(text(root.findViewWithTag(NG)).contains(a.getString(R.string.q2_renderer_current)));
            assertTrue(text(root.findViewWithTag(NG)).contains(a.getString(R.string.q2_renderer_color)));
            assertFalse(text(root.findViewWithTag("mg")).contains(a.getString(R.string.q2_renderer_color)));
            assertTrue(scroll.canScrollVertically(1));
            scroll.scrollTo(0,scroll.getChildAt(0).getHeight());
            assertTrue(scroll.getScrollY()>0);
            assertFalse(scroll.canScrollVertically(1));
            List<CheckBox> boxes=views(scroll,CheckBox.class);
            assertEquals(2,boxes.size());
            assertTrue(boxes.get(1).getBottom() <= scroll.getScrollY()+scroll.getHeight());
            boxes.get(1).performClick();
            assertEquals(boxes.get(1).isChecked(),SfpewLayer.isRelaxedContextEnabled(a));
            boxes.get(1).performClick();
            scroll.scrollTo(0,0);
            assertTrue(holy.performClick());
            assertEquals(1,writes.get()); assertFalse(d.isShowing());
            assertEquals(NG,global.pojavLauncherSetting.renderer);
            assertEquals(HOLY,RendererSelection.current(global,version));
            RendererPanel.show(a,global,null,false,writes::incrementAndGet);
            d=ShadowDialog.getLatestDialog();
            View next=d.getWindow().getDecorView();
            assertTrue(next.findViewWithTag(HOLY).performClick());
            assertEquals(2,writes.get());
            assertEquals(HOLY,global.pojavLauncherSetting.renderer);
            assertEquals(HOLY,JSON.fromJson(new String(Files.readAllBytes(settings),UTF_8),
                    PrivateGameSetting.class).pojavLauncherSetting.renderer);
            assertTrue(global.pojavLauncherSetting.vulkanDriverSystem);
        }
        System.out.println("GL_UI 568x320 SDK="+Build.VERSION.SDK_INT+" writes="+writes+" scrollHeight="+scroll.getHeight());
    }
}
