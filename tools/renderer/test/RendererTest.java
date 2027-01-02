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
 * No game or graphics driver. Stub JNI initialization/dlopen and emulate Android rename(2) on the host filesystem. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=34, application=Application.class, shadows={RendererTest.Loader.class, RendererTest.Posix.class},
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

    // Robolectric 4.12 has no Os.rename; Java File.renameTo cannot replace a file on Windows.
    @Implements(android.system.Os.class)
    public static final class Posix {
        static boolean reject;
        @Implementation public static void rename(String source, String target)
                throws android.system.ErrnoException {
            if (reject) throw new android.system.ErrnoException("rename", 13);
            try {
                Files.move(Paths.get(source), Paths.get(target),
                        StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (java.io.IOException failed) {
                throw new android.system.ErrnoException("rename", 5, failed);
            }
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

    private static void await(java.util.function.BooleanSupplier done) throws Exception {
        long until = System.nanoTime() + 15_000_000_000L;
        do {
            org.robolectric.shadows.ShadowLooper.idleMainLooper();
            if (done.getAsBoolean()) return;
            Thread.sleep(12);
        } while (System.nanoTime() < until);
        fail("Picker did not reach its expected state");
    }

    private View open(boolean local,int width,int height,AtomicInteger writes) throws Exception {
        layout(a.getWindow().getDecorView(),width,height);
        RendererPanel.show(a,global,local ? version : null,local,writes::incrementAndGet);
        return ready(width,height);
    }

    private View ready(int width, int height) throws Exception {
        Dialog dialog=ShadowDialog.getLatestDialog();
        assertNotNull(dialog);
        assertTrue(dialog.isShowing());
        View root=dialog.getWindow().getDecorView();
        await(() -> root.findViewWithTag("renderer_footer") != null
                && (root.findViewWithTag("renderer_apply") != null ||
                root.findViewWithTag("renderer_close_fixed") != null ||
                root.findViewWithTag("renderer_retry") != null));
        int w=dialog.getWindow().getAttributes().width,h=dialog.getWindow().getAttributes().height;
        assertTrue("Picker width "+w+" / "+width,w>0 && w<=width);
        assertTrue("Picker height "+h+" / "+height,h>0 && h<=height);
        layout(root,w,h);
        View footer=root.findViewWithTag("renderer_footer");
        assertTrue(footer.getHeight()>0 && footer.getBottom()<=h);
        assertNotNull(root.findViewWithTag("renderer_close"));
        return root;
    }

    private static void tap(View root,String id) {
        View item=root.findViewWithTag(id);
        assertNotNull("missing "+id+" in "+text(root),item);
        assertTrue("not enabled "+id,item.isEnabled());
        if (item instanceof CheckBox) {
            // CompoundButton toggles before delegating to View; no OnClickListener is required.
            boolean before=((CheckBox)item).isChecked();
            assertTrue(item.isClickable());
            item.performClick();
            assertEquals(!before,((CheckBox)item).isChecked());
        } else {
            assertTrue("not clickable "+id,item.performClick());
        }
        layout(root,root.getWidth(),root.getHeight());
    }

    private static void disabled(View root) {
        View apply=root.findViewWithTag("renderer_apply");
        assertNotNull(apply);
        assertFalse(apply.isEnabled());
    }

    @Test public void landscapePicker() throws Exception {
        AtomicInteger writes=new AtomicInteger();
        View root=open(true,1136,640,writes);
        Dialog d=ShadowDialog.getLatestDialog();
        View holy=root.findViewWithTag(HOLY);
        assertNotNull(holy);
        assertTrue(text(root).contains(a.getString(R.string.q2_renderer_color)));
        assertTrue(text(root).contains("rd-161348"));
        ScrollView list=root.findViewWithTag("renderer_list");
        assertTrue(list.getHeight()>0);
        if (Build.VERSION.SDK_INT<26) {
            assertTrue(text(root).contains(a.getString(R.string.q2_renderer_nougat)));
            assertTrue(text(holy).contains(a.getString(R.string.q2_renderer_current)));
            assertFalse(holy.isClickable());
            assertNull(root.findViewWithTag(NG));
            assertNull(root.findViewWithTag("renderer_advanced"));
            assertNull(root.findViewWithTag("renderer_apply"));
            assertEquals(0,writes.get());
            tap(root,"renderer_close_fixed");
        } else {
            for (RendererCompat.Info i:RendererCompat.ALL) assertNotNull(root.findViewWithTag(i.id));
            assertTrue(text(root.findViewWithTag(NG)).contains(a.getString(R.string.q2_renderer_current)));
            assertTrue(list.canScrollVertically(1));
            list.scrollTo(0,list.getChildAt(0).getHeight());
            assertTrue(list.getScrollY()>0);
            assertFalse(list.canScrollVertically(1));
            tap(root,"mg");
            assertFalse(text(root).contains(a.getString(R.string.q2_renderer_color)));
            tap(root,HOLY);
            assertTrue(text(root).contains(a.getString(R.string.q2_renderer_color)));
            assertEquals(0,writes.get());
            assertFalse(Files.exists(Paths.get(version,"qcl.cfg")));
            tap(root,"renderer_apply");
            assertTrue(text(root).contains(a.getString(R.string.q2_renderer_isolate)));
            assertTrue(d.isShowing()); assertEquals(0,writes.get());
            tap(root,"renderer_apply");
            await(() -> !d.isShowing());
            assertEquals(1,writes.get());
            assertEquals(NG,global.pojavLauncherSetting.renderer);
            assertEquals(HOLY,RendererSelection.current(global,version));
            View next=open(false,1136,640,writes);
            disabled(next);
            tap(next,HOLY);
            assertEquals(1,writes.get());
            tap(next,"renderer_apply");
            await(() -> writes.get()==2);
            assertEquals(HOLY,global.pojavLauncherSetting.renderer);
            assertEquals(HOLY,JSON.fromJson(new String(Files.readAllBytes(settings),UTF_8),
                    PrivateGameSetting.class).pojavLauncherSetting.renderer);
            assertTrue(global.pojavLauncherSetting.vulkanDriverSystem);
        }
        System.out.println("GL_UI 568x320 SDK="+Build.VERSION.SDK_INT+" writes="+writes+" scrollHeight="+list.getHeight());
    }

    @Test public void metadataWinsOverFolder() throws Exception {
        RendererCompat.Info zink=RendererCompat.find("zink"), mg=RendererCompat.find("mg");
        for (String bad:new String[]{"Better-QCL","Alpha pack","custom 1.17","BetaMax","infinite",
                "26w02a","999999999999999999999.1","1.2.9999999",null,""}) {
            assertFalse(bad,RendererVersion.parse(bad).known());
            assertTrue(RendererPanel.supports(zink,bad));
        }
        for (String id:new String[]{"b1.7.3","a1.2.6","c0.30","in-20100223","inf-20100618",
                "pc-161148","rd-161348","1.0","1.7.10"}) {
            assertFalse(id,RendererPanel.supports(zink,id));
            assertTrue(id,RendererPanel.supports(mg,id));
        }
        assertTrue(RendererPanel.supports(zink,"1.8"));
        assertTrue(RendererPanel.supports(mg,"26.4-snapshot-2"));
        assertFalse(RendererPanel.supports(mg,"26.5"));
        assertFalse(RendererPanel.supports(RendererCompat.find(NG),"26.3"));
        assertTrue(RendererPanel.supports(RendererCompat.find(HOLY),"1.21.4"));
        assertFalse(RendererPanel.supports(RendererCompat.find(HOLY),"1.21.5"));
        File dir=new File(version).toPath().resolveSibling("Better-QCL").toFile();
        assertTrue(dir.mkdir());
        Path meta=dir.toPath().resolve("Better-QCL.json");
        for (String shape:new String[]{"\"minecraftVersion\":\"1.20.1\"","\"inheritsFrom\":\"1.20.1\"",
                "\"clientVersion\":\"1.20.1\"","\"patches\":[{\"id\":\"game\",\"version\":\"1.20.1\"}]",
                "\"id\":\"1.20.1-forge-47.3.1\""}) {
            Files.write(meta,("{"+shape+"}").getBytes(UTF_8));
            RendererVersion v=RendererVersion.inspect(dir);
            assertEquals("1.20.1",v.name);assertTrue(v.supports(zink));
        }
        Files.write(meta,"{\"type\":\"old_beta\"}".getBytes(UTF_8));
        assertFalse(RendererVersion.inspect(dir).supports(zink));
        Files.write(meta,"{".getBytes(UTF_8));assertFalse(RendererVersion.inspect(dir).known());
        Files.write(meta,new byte[2*1024*1024+1]);assertFalse(RendererVersion.inspect(dir).known());
        System.out.println("GL_METADATA legacy, numeric bounds, custom folders, aliases, metadata and invalid input");
    }

    @Test public void optionsAreStagedAndCancelIsReadOnly() throws Exception {
        AtomicInteger writes=new AtomicInteger();
        byte[] before=Files.readAllBytes(settings);
        View root=open(true,1136,640,writes);
        Dialog first=ShadowDialog.getLatestDialog();
        RendererPanel.show(a,global,null,false,writes::incrementAndGet);
        assertSame(first,ShadowDialog.getLatestDialog());
        if (Build.VERSION.SDK_INT>=26) {
            boolean old=SfpewLayer.isRelaxedContextEnabled(a);
            boolean plugin=SfpewLayer.isPluginLayerEnabled(a);
            tap(root,HOLY);
            tap(root,"renderer_advanced");
            String draft=text(root.findViewWithTag("renderer_footer"));
            assertTrue(draft.contains(a.getString(R.string.q2_renderer_draft)));
            assertTrue(draft.contains(RendererCompat.find(HOLY).name));
            assertFalse(draft.contains(RendererCompat.find(NG).name));
            assertEquals(2,views(root,CheckBox.class).size());
            tap(root,"renderer_plugins");
            tap(root,"renderer_relaxed");
            assertEquals(old,SfpewLayer.isRelaxedContextEnabled(a));
            assertEquals(plugin,SfpewLayer.isPluginLayerEnabled(a));
            tap(root,"renderer_back");
            assertTrue(root.findViewWithTag(HOLY).isSelected());
            tap(root,"renderer_cancel");
            assertEquals(old,SfpewLayer.isRelaxedContextEnabled(a));
            assertEquals(plugin,SfpewLayer.isPluginLayerEnabled(a));
            assertFalse(first.isShowing());
            // A settings refresh elsewhere must also invalidate an options-only commit.
            RendererCatalog stale=new RendererCatalog(a,global,version,null);
            Path file=Paths.get(version,"qcl.cfg");
            assertFalse(Files.exists(file));
            Files.write(file,before);
            assertFalse(stale.apply(a,global,stale.saved,!plugin,old));
            assertEquals(plugin,SfpewLayer.isPluginLayerEnabled(a));
            assertArrayEquals(before,Files.readAllBytes(file));
            Files.delete(file);
            View again=open(true,1136,640,writes);
            Dialog second=ShadowDialog.getLatestDialog();
            tap(again,"renderer_advanced");
            disabled(again);
            tap(again,"renderer_plugins");
            tap(again,"renderer_apply");
            assertTrue(text(again).contains(a.getString(R.string.q2_renderer_global_change)));
            tap(again,"renderer_apply");
            await(() -> !second.isShowing());
            assertEquals(!plugin,SfpewLayer.isPluginLayerEnabled(a));
            assertEquals(old,SfpewLayer.isRelaxedContextEnabled(a));
            SfpewLayer.setPluginLayerEnabled(a,plugin);
        } else {
            tap(root,"renderer_close");
        }
        assertFalse(Files.exists(Paths.get(version,"qcl.cfg")));
        assertArrayEquals(before,Files.readAllBytes(settings));
        assertEquals(0,writes.get());
        System.out.println("GL_DRAFT toggles, Cancel, global confirmation and duplicate opens");
    }

    @Test public void noSettingLoss()throws Exception {
        byte[] base=Files.readAllBytes(settings);
        Path cfg=Paths.get(version,"qcl.cfg");
        String snapshot=JSON.toJson(global);
        for(byte[] content:new byte[][]{"null".getBytes(UTF_8), "[]".getBytes(UTF_8),
                "{".getBytes(UTF_8),"{\"ramSetting\":null}".getBytes(UTF_8), new byte[1024*1024+1]}){
            Files.write(cfg,content);
            assertFalse(RendererSelection.save(global,version,HOLY));
            assertArrayEquals(content,Files.readAllBytes(cfg));
            Files.write(settings,content);
            assertFalse(RendererSelection.save(global,null,HOLY));
            assertArrayEquals(content,Files.readAllBytes(settings));
            assertEquals(snapshot,JSON.toJson(global));
        }
        Files.write(settings,base);
        Files.write(cfg,base);
        assertFalse(RendererSelection.save(global,"relative_root",HOLY));
        assertFalse(RendererSelection.save(global,settings.toString(),HOLY));
        assertFalse(RendererSelection.save(null,null,HOLY));
        assertArrayEquals(base,Files.readAllBytes(settings));
        assertArrayEquals(base,Files.readAllBytes(cfg));
        assertEquals(snapshot,JSON.toJson(global));
        for(File dir:new File[]{new File(version),settings.getParent().toFile()})
            assertEquals(0,dir.list((parent,name)->name.startsWith(".qcl-renderer-")).length);
        System.out.println("EDGE_STORAGE malformed/empty/oversize, unsupported and relative paths preserve data");
    }

    @Test public void independentSettingsAndStaleWrites() throws Exception {
        byte[] initial=Files.readAllBytes(settings);
        Path cfg=Paths.get(version,"qcl.cfg");
        assertTrue(RendererSelection.setVersionEnabled(global,version,true));
        PrivateGameSetting created=RendererSelection.version(version);
        assertTrue(created.enable); assertFalse(created.forceEnable);
        byte[] beforeFailure=Files.readAllBytes(cfg);
        try {
            Posix.reject=true;
            assertFalse(RendererSelection.setVersionEnabled(global,version,false));
            assertArrayEquals(beforeFailure,Files.readAllBytes(cfg));
            assertEquals(0,new File(version).list((dir,name)->name.startsWith(".qcl-renderer-")).length);
        } finally {
            Posix.reject=false;
        }
        assertTrue(RendererSelection.setVersionEnabled(global,version,false));
        assertFalse(RendererSelection.active(RendererSelection.version(version)));
        com.google.gson.JsonObject base=JSON.toJsonTree(created).getAsJsonObject();
        base.addProperty("unrecognized","do not remove");
        base.addProperty("forceEnable",true);
        base.addProperty("enable",false);
        base.addProperty("server","do.not.connect");
        base.getAsJsonObject("ramSetting").addProperty("maxRam",1541);
        base.getAsJsonObject("pojavLauncherSetting").addProperty("renderer",HOLY);
        Files.write(cfg,base.toString().getBytes(UTF_8));
        assertFalse(RendererSelection.setVersionEnabled(global,version,false));
        assertEquals(HOLY,RendererSelection.current(global,version));
        RendererSelection.Profile original=new RendererSelection.Profile(version,global);
        byte[] changed=(base.toString()+"\n").getBytes(UTF_8);
        Files.write(cfg,changed);
        assertFalse(RendererSelection.commit(original,NG,false));
        assertArrayEquals(changed,Files.readAllBytes(cfg));
        if (Build.VERSION.SDK_INT>=26) {
            AtomicInteger writes=new AtomicInteger();
            View root=open(true,1136,640,writes);
            disabled(root);
            tap(root,"renderer_inherit");
            assertTrue(text(root).contains(a.getString(R.string.q2_renderer_inherit_hint)));
            assertArrayEquals(changed,Files.readAllBytes(cfg));
            tap(root,"renderer_apply");
            await(() -> writes.get()==1);
            assertEquals(NG,RendererSelection.current(global,version));
            base.getAsJsonObject("pojavLauncherSetting").addProperty("renderer","");
            assertEquals(base,com.google.gson.JsonParser.parseString(new String(Files.readAllBytes(cfg),UTF_8)));
            assertEquals(1541,RendererSelection.version(version).ramSetting.maxRam);
            assertTrue(RendererSelection.version(version).forceEnable);
            View stale=open(true,1136,640,writes);
            tap(stale,HOLY);
            Files.write(cfg,changed);
            tap(stale,"renderer_apply");
            await(() -> stale.findViewWithTag("renderer_retry")!=null);
            assertArrayEquals(changed,Files.readAllBytes(cfg));
            assertEquals(1,writes.get());
            tap(stale,"renderer_cancel");
        }
        assertArrayEquals(initial,Files.readAllBytes(settings));
        System.out.println("GL_INHERIT force/enable, unknown fields, RAM and conflict detection");
    }

    @Test public void missingAndRisky() throws Exception {
        AtomicInteger writes=new AtomicInteger();
        byte[] initial=Files.readAllBytes(settings);
        Path cfg=Paths.get(version,"qcl.cfg");
        Path none=Files.createDirectory(settings.getParent().resolve("missing"));
        Files.write(none.resolve("libgl4es_114.so"),new byte[0]);
        a.getApplicationInfo().nativeLibraryDir=none.toString();
        View root=open(true,1136,640,writes);
        if (Build.VERSION.SDK_INT>=26) {
            tap(root,HOLY);
            disabled(root);
            assertTrue(text(root).contains("libgl4es_114.so"));
            assertFalse(text(root).contains(a.getString(R.string.q2_renderer_color)));
            tap(root,"renderer_advanced");
            assertTrue(text(root).contains(SfpewLayer.LIB_NAME));
            assertTrue(views(root,CheckBox.class).isEmpty());
        } else {
            assertTrue(text(root).contains("libgl4es_114.so"));
        }
        tap(root,"renderer_close");
        assertEquals(0,writes.get());
        assertFalse(Files.exists(cfg));
        a.getApplicationInfo().nativeLibraryDir=folder.toString();
        if (Build.VERSION.SDK_INT>=26) {
            View actual=open(true,1136,640,writes);
            Dialog d=ShadowDialog.getLatestDialog();
            String freedreno="opengles3_virgl_osmesa8";
            if (!new File(folder,RendererCompat.find(freedreno).glName).exists()) {
                tap(actual,freedreno);
                disabled(actual);
                assertTrue(text(actual).contains("libOSMesa_8.so"));
            }
            tap(actual,"zink");
            assertTrue(text(actual).contains(a.getString(R.string.q2_renderer_warning,"rd-161348")));
            tap(actual,"renderer_apply");
            assertSame(d,ShadowDialog.getLatestDialog());
            tap(actual,"renderer_back");
            assertFalse(Files.exists(cfg));
            tap(actual,"renderer_apply");
            tap(actual,"renderer_apply");
            await(() -> !d.isShowing());
            assertEquals(1,writes.get());
            assertEquals("zink",RendererSelection.current(global,version));
        }
        assertArrayEquals(initial,Files.readAllBytes(settings));
        System.out.println("EDGE_GUARD absent, empty, incompatible, explicit consent and current ABI");
    }

    @Test public void wrongVersionAndReadError() throws Exception {
        AtomicInteger writes=new AtomicInteger();
        Path cfg=Paths.get(version,"qcl.cfg");
        Files.write(cfg,"{".getBytes(UTF_8));
        if (Build.VERSION.SDK_INT>=26) {
            View bad=open(true,1136,640,writes);
            assertNotNull(bad.findViewWithTag("renderer_retry"));
            assertNull(bad.findViewWithTag("renderer_apply"));
            assertEquals("{",new String(Files.readAllBytes(cfg),UTF_8));
            Files.write(cfg,"null".getBytes(UTF_8));
            tap(bad,"renderer_retry");
            await(() -> bad.findViewWithTag(HOLY)!=null);
            tap(bad,HOLY);
            tap(bad,"renderer_apply");
            assertEquals("null",new String(Files.readAllBytes(cfg),UTF_8));
            tap(bad,"renderer_apply");
            await(() -> writes.get()==1);
            assertEquals(HOLY,RendererSelection.current(global,version));
        }
        int prev=writes.get();
        byte[] before=Files.readAllBytes(cfg);
        String lib=new File(version).getParentFile().getParent();
        layout(a.getWindow().getDecorView(),1136,640);
        RendererPanel.fromPlay(a,global,version,lib,() -> true,writes::incrementAndGet);
        View wrong=ready(1136,640);
        assertNotNull(wrong.findViewWithTag("renderer_retry"));
        tap(wrong,"renderer_close");
        Files.write(Paths.get(version,"rd-161348.json"),"{}".getBytes(UTF_8));
        Files.write(Paths.get(version,"rd-161348.jar"),new byte[0]);
        RendererPanel.fromPlay(a,global,version,lib,() -> false,writes::incrementAndGet);
        View stale=ready(1136,640);
        if (Build.VERSION.SDK_INT>=26) {
            tap(stale,NG);
            tap(stale,"renderer_apply");
            assertNotNull(stale.findViewWithTag("renderer_retry"));
        }
        tap(stale,"renderer_close");
        assertEquals(prev,writes.get());
        assertArrayEquals(before,Files.readAllBytes(cfg));
        System.out.println("GL_SAFETY missing installation, stale target, bad JSON and exact null recovery");
    }

    @Test public void numericEditingNeverOverflows() {
        android.widget.EditText field=new android.widget.EditText(a);
        for(String value:new String[]{"-1","101","9999999999999999999999"," ","24","a",""}) {
            field.setText(value); assertEquals(-1,SettingInput.number(field,25,100));
        }
        field.setText("25");assertEquals(25,SettingInput.number(field,25,100));
        field.setText("100");assertEquals(100,SettingInput.number(field,25,100));
        field.setText("2048");assertEquals(2048,SettingInput.number(field,0,4096));
        field.setText("8000");assertEquals(-1,SettingInput.number(field,0,4096));
    }

    private void localized(String title,int width,int height) throws Exception {
        assertEquals(title,a.getString(R.string.q2_renderer_title));
        AtomicInteger writes=new AtomicInteger();
        View root=open(false,width,height,writes);
        assertTrue(text(root).contains(title));
        assertNotNull(root.findViewWithTag("renderer_footer"));
        if(Build.VERSION.SDK_INT>=26) {
            ScrollView list=root.findViewWithTag("renderer_list");
            assertTrue(list.getHeight()>0);
            tap(root,HOLY);
            ScrollView detail=root.findViewWithTag("renderer_detail");
            assertNotNull(detail);
            assertTrue(detail.getHeight()>0);
            assertTrue(text(detail).contains(a.getString(R.string.q2_renderer_global)));
            assertTrue(text(detail).contains(a.getString(R.string.q2_renderer_color)));
            View apply=root.findViewWithTag("renderer_apply");
            assertTrue(apply.getHeight()>0 && apply.isEnabled());
            if (root.findViewWithTag("renderer_back")!=null) tap(root,"renderer_back");
            tap(root,"renderer_advanced");
            ScrollView options=root.findViewWithTag("renderer_options");
            assertNotNull(options);
            options.scrollTo(0,options.getChildAt(0).getHeight());
            assertFalse(options.canScrollVertically(1));
            assertEquals(2,views(options,CheckBox.class).size());
        }
        tap(root,"renderer_close");
        assertEquals(0,writes.get());
        System.out.println("EDGE_LOCALE "+title+" "+width+"x"+height);
    }
    @Test @Config(qualifiers="zh-rCN-sw270dp-w480dp-h270dp-land-notnight-xhdpi",fontScale=1.30f)
    public void localizedSmall()throws Exception{localized("选择渲染器",960,540);}
    @Test @Config(qualifiers="zh-rTW-sw320dp-w320dp-h568dp-port-night-xhdpi",fontScale=1.50f)
    public void localizedPortrait()throws Exception{localized("選擇算繪器",640,1136);}
    @Test @Config(qualifiers="en-rUS-sw320dp-w568dp-h320dp-land-night-xhdpi",fontScale=1.10f)
    public void localizedLandscape()throws Exception{localized("Choose renderer",1136,640);}

    private com.qcl.launcher.launcher.MainActivity settingsOwner(int layout) {
        com.qcl.launcher.launcher.MainActivity m =
                Robolectric.buildActivity(com.qcl.launcher.launcher.MainActivity.class).get();
        m.setTheme(R.style.Theme_HelloMinecraftLauncherPocketEdition);
        m.launcherSetting=JSON.fromJson("{}",com.qcl.launcher.launcher.setting.launcher.LauncherSetting.class);
        m.launcherSetting.gameFileDirectory=settings.getParent().toString();
        m.publicGameSetting=JSON.fromJson("{}",com.qcl.launcher.launcher.setting.game.PublicGameSetting.class);
        m.publicGameSetting.currentVersion=version;
        m.privateGameSetting=global;
        m.setContentView(layout);
        layout(m.getWindow().getDecorView(),1136,640);
        return m;
    }

    @Test public void versionBindingDoesNotOverwriteAnyProfile() throws Exception {
        Path versions=settings.getParent().resolve("versions");
        Path first=versions.resolve("rd-161348/qcl.cfg");
        Path second=Files.createDirectory(versions.resolve("Better-QCL")).resolve("qcl.cfg");
        Path third=Files.createDirectory(versions.resolve("Empty")).resolve("qcl.cfg");
        com.google.gson.JsonObject data=JSON.toJsonTree(global).getAsJsonObject();
        data.addProperty("controlLayout","First control");
        data.addProperty("extraJavaFlags","-Xss1m");
        data.addProperty("extraMinecraftFlags","keep");
        data.addProperty("extension",123);
        data.getAsJsonObject("ramSetting").addProperty("minRam",300);
        data.getAsJsonObject("ramSetting").addProperty("maxRam",888);
        data.getAsJsonObject("pojavLauncherSetting").addProperty("renderer",HOLY);
        byte[] one=(data.toString()+"\n").getBytes(UTF_8);
        data.addProperty("controlLayout","Second control");
        data.addProperty("enable",false);
        data.addProperty("forceEnable",false);
        byte[] two=(data.toString()+"\n").getBytes(UTF_8);
        Files.write(first,one);Files.write(second,two);
        byte[] shared=Files.readAllBytes(settings);
        com.qcl.launcher.launcher.MainActivity m=settingsOwner(R.layout.ui_game_manager_game);
        com.qcl.launcher.launcher.uis.game.manager.right.VersionSettingUI page =
                new com.qcl.launcher.launcher.uis.game.manager.right.VersionSettingUI(m,m);
        page.onCreate();
        CheckBox isolation=m.findViewById(R.id.check_isolated_setting);
        TextView renderer=m.findViewById(R.id.current_pojav_renderer_isolate);
        for(int i=0;i<3;i++) {
            page.refresh("rd-161348");
            assertTrue(isolation.isChecked()); assertFalse(isolation.isEnabled());
            assertEquals(RendererCompat.find(HOLY).name,renderer.getText().toString());
            page.refresh("Better-QCL");
            assertFalse(isolation.isChecked());assertTrue(isolation.isEnabled());
            page.refresh("Empty");
            assertFalse(isolation.isChecked());
        }
        assertArrayEquals(one,Files.readAllBytes(first));
        assertArrayEquals(two,Files.readAllBytes(second));
        assertFalse(Files.exists(third));
        page.refresh("Better-QCL");
        page.rendererChanged(version);
        assertFalse(isolation.isChecked());
        if (Build.VERSION.SDK_INT>=26) {
            assertTrue(RendererSelection.save(global,second.getParent().toString(),HOLY));
            byte[] change=Files.readAllBytes(second);
            page.rendererChanged(second.getParent().toString());
            assertTrue(isolation.isChecked());
            assertEquals(RendererCompat.find(HOLY).name,renderer.getText().toString());
            assertArrayEquals(change,Files.readAllBytes(second));
        } else {
            isolation.performClick(); assertTrue(isolation.isChecked());
        }
        isolation.performClick(); assertFalse(isolation.isChecked());
        assertFalse(RendererSelection.version(second.getParent().toString()).enable);
        assertTrue(new String(Files.readAllBytes(second),UTF_8).contains("\"extension\":123"));
        assertFalse(Files.exists(third));
        assertArrayEquals(shared,Files.readAllBytes(settings));
        assertArrayEquals(one,Files.readAllBytes(first));
        m.finish();
        System.out.println("GL_BIND version/force, inactive, missing, pending update and cross-version isolation");
    }

    @Test public void globalBindingIsAlsoReadOnly() throws Exception {
        global.ramSetting.minRam=250;
        global.ramSetting.maxRam=1024;
        global.scaleFactor=.839f;
        global.extraJavaFlags="-Xss1m";
        byte[] original=(JSON.toJson(global)+"\n").getBytes(UTF_8);
        Files.write(settings,original);
        com.qcl.launcher.launcher.MainActivity m=settingsOwner(R.layout.ui_setting_global_game);
        com.qcl.launcher.launcher.uis.universal.setting.right.UniversalGameSettingUI page =
                new com.qcl.launcher.launcher.uis.universal.setting.right.UniversalGameSettingUI(m,m);
        page.onCreate();
        Method init=page.getClass().getDeclaredMethod("init");init.setAccessible(true);
        for(int i=0;i<3;i++)init.invoke(page);
        assertEquals(1024,global.ramSetting.maxRam);
        assertEquals(.839f,global.scaleFactor,.000001f);
        assertArrayEquals(original,Files.readAllBytes(settings));
        TextView renderer=m.findViewById(R.id.current_pojav_renderer);
        assertEquals(RendererSelection.label(global,null),renderer.getText().toString());
        for(int id:new int[]{R.id.edit_ram,R.id.edit_scale_factor_text}) {
            android.widget.EditText v=m.findViewById(id);
            v.setFilters(new android.text.InputFilter[0]);
            v.setText("8888888888888888888888");
            assertNotNull(v.getError());v.setText("");
        }
        assertArrayEquals(original,Files.readAllBytes(settings));
        m.finish();
        System.out.println("GL_BIND global settings, overflow, preserved memory, fractional scale");
    }
}
