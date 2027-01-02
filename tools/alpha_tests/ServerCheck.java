package com.qcl.launcher.launcher.server;
import java.io.*;
import java.nio.file.*;
import java.util.*;

public final class ServerCheck {
    public static void main(String[] args)throws Exception {
        Path root=Paths.get(args[0]);
        for(boolean mode:new boolean[]{true,false}){
            Path dir=Files.createDirectory(root.resolve(mode?"verified":"local"));
            // Synthetic non-executable bytes, not a real Minecraft installation.
            Files.write(dir.resolve("server.jar"),new byte[]{1,2,3});
            ServerInstallTask task=new ServerInstallTask(dir.toString(),"server.jar")
                    .setOnlineMode(mode).setMcVersion("1.16.5").setCoreId("vanilla").setPort(25585)
                    .setGenerateStartScript(false).prepareOnly();
            boolean result=task.run(null);
            boolean exists=Files.isRegularFile(dir.resolve("server.properties"));
            boolean spill=Files.isRegularFile(Paths.get(dir+".qcl-tmp"));
            System.out.println("Prepared server online="+mode+" result="+result+" properties="+exists+" sibling_temp="+spill);
            if(ServerInstallTask.hasAccepted(dir.toFile()))throw new AssertionError("unexpected consent");
            if(!Files.isRegularFile(dir.resolve("eula.txt")))throw new AssertionError("missing pending consent");
            if(!exists || spill || !result)throw new AssertionError("creation");
            Map<String,String> kv=ServerInstallTask.readSnapshot(dir.toString());
            if(!Boolean.toString(mode).equals(kv.get("online-mode"))||
               !Boolean.toString(mode).equals(kv.get("enforce-secure-profile"))||
               !"25585".equals(kv.get("server-port")))throw new AssertionError("settings");
            Files.write(dir.resolve("server.properties"),"\ncustom-plugin-key=keep\n".getBytes("UTF-8"),StandardOpenOption.APPEND);
            if(!task.run(null)||!"keep".equals(ServerInstallTask.readSnapshot(dir.toString()).get("custom-plugin-key")))
                throw new AssertionError("lost setting");
        }
        System.out.println("OK");
    }
}
