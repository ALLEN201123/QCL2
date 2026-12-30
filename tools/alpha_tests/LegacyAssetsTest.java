package com.qcl.launcher.launcher.launch.check;
import java.io.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;

/** Fake bytes only. No game data, network, audio decoder or account needed. */
public final class LegacyAssetsTest {
    static String hash(byte[] b)throws Exception{
        StringBuilder hex=new StringBuilder();
        for(byte v:MessageDigest.getInstance("SHA-1").digest(b))hex.append(String.format(Locale.ROOT,"%02x",v&255));
        return hex.toString();
    }
    public static void main(String[] args)throws Exception{
        Path root=Paths.get(args[0]).resolve("files with spaces");
        Path game=root.resolve("versions/隔离 1.0"), assets=root.resolve("assets");
        byte[] sample="QCL2 non-audio fixture".getBytes("UTF-8");
        String key=hash(sample);
        Path object=assets.resolve("objects/"+key.substring(0,2)+"/"+key);
        Files.createDirectories(object.getParent());
        Files.write(object,sample);
        assert !LegacyAssets.validIndex(null)&&!LegacyAssets.validIndex("..")&&!LegacyAssets.validIndex("/legacy");
        assert LegacyAssets.validIndex("pre-1.6")&&LegacyAssets.validIndex("legacy")&&LegacyAssets.validIndex("1.7.10");
        for(String bad:new String[]{"","../bad","a/../../bad","a//bad","a\\bad","C:/bad","./bad","/bad"})
            assert !LegacyAssets.valid(bad,key):bad;
        assert !LegacyAssets.valid("valid",null)&&!LegacyAssets.valid("sound/test.ogg","ab");
        LegacyAssets pre=new LegacyAssets(root.toFile(),game.toFile(),"pre-1.6",true);
        String click="newsound/random/click.ogg",music="music/calm1.ogg";
        pre.project(click,key,sample.length);
        pre.project(music,key,sample.length);
        assert pre.hasMusic && pre.hasClick && pre.copied==4 && pre.failed==0;
        assert Files.notExists(root.resolve("resources/"+click));
        Path local=game.resolve("resources/"+click),named=assets.resolve("virtual/pre-1.6/"+click);
        assert Arrays.equals(sample,Files.readAllBytes(local));
        Files.write(local,new byte[]{7});Files.write(named,new byte[]{5});
        pre.project(click,key,sample.length);
        assert pre.overrides==1 && Arrays.equals(new byte[]{7},Files.readAllBytes(local));
        assert Arrays.equals(sample,Files.readAllBytes(named));
        Files.delete(object);
        assert pre.recover(click,key,sample.length);
        assert Arrays.equals(sample,Files.readAllBytes(object));
        Files.write(object,new byte[]{9});
        pre.project(music,key,sample.length);
        assert pre.missing==1 && pre.recover(music,key,sample.length);
        assert !pre.recover("../bad",key,sample.length);
        LegacyAssets legacy=new LegacyAssets(root.toFile(),game.toFile(),"legacy",false);
        legacy.project("sound/random/click.ogg",key,sample.length);
        legacy.project("sounds/music/game/calm1.ogg",key,sample.length);
        assert legacy.hasMusic && legacy.hasClick && legacy.copied==2 && legacy.failed==0;
        assert Files.notExists(game.resolve("resources/sound/random/click.ogg"));
        assert Files.isRegularFile(assets.resolve("virtual/legacy/sound/random/click.ogg"));
        Files.delete(object);
        assert legacy.recover("sound/random/click.ogg",key,sample.length);
        legacy.project("../bad",key,sample.length);
        assert legacy.failed==1 && Files.notExists(assets.resolve("virtual/bad"));
        // A blocked destination must never count as a successful registration.
        Path broken=root.resolve("blocked");
        Files.createDirectories(broken.resolve("assets/objects/"+key.substring(0,2)));
        Files.write(broken.resolve("assets/objects/"+key.substring(0,2)+"/"+key),sample);
        Files.write(broken.resolve("assets/virtual"),new byte[]{1});
        LegacyAssets denied=new LegacyAssets(broken.toFile(),game.toFile(),"legacy",false);
        denied.project("sound/random/click.ogg",key,sample.length);
        assert denied.failed==1&&!denied.hasClick;
        System.out.println("PASS legacy & pre-1.6 mapping, overrides, corruption, offline recovery, path guards");
    }
}
