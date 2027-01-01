package com.qcl.launcher.localization;

import java.io.*;
import java.util.*;

/** Desktop JVM test of the actual launcher installer. No game JAR or Android account. */
public final class DomainRoutes {
    static final String[] KEYS={"bridge-text.jar","bridge-saves.jar","bridge-audio.jar","bridge-motion.jar"};
    static final String[] ARCH={"arm","arm64","x86","x86_64"};
    static final LegacyFont[] PROFILES={
        Catalog.lookup("7318cdd2f29584a7e1f2258b2368501264a18cad7aae326655351f236cbe203e"),
        Catalog.lookup("c147b2527781fcc244403bb6ad7f4de846db5c52079603e2220870303f9a53c4"),
        Catalog.lookup("507cecfad21caa2e137a00c57d63ac6ebc299cb1191e703f1c49274d53e7fef3"),
        LegacyFont.RD_HUMAN};
    static File assets, temp;
    static int cases,pickerOnly,guard;
    static void require(boolean b,String msg) { if(!b)throw new AssertionError(msg); }
    static File child(File p,String s)throws IOException{return AgentFiles.child(p,s);}
    static String ready(File root,String key)throws IOException{
        File p=new File(new File(root,Payload.sha(key)),new File(key).getName());
        require(p.isFile(),"not installed "+key);
        return p.getCanonicalPath();
    }
    static AgentFiles.Assets faulty(final int reject, final boolean corrupt,final int requested){
        return path->{
            require(path.startsWith("qcl2zh/"),path);
            String key=path.substring(7);
            int bit=16;
            for(int n=0;n<4;n++)if(KEYS[n].equals(key))bit=1<<n;
            require((requested&bit)!=0,"unrequested read: "+path);
            if((reject&bit)!=0){
                if(corrupt)return new ByteArrayInputStream(new byte[]{0,1,2,3,4});
                throw new FileNotFoundException("test fixture");
            }
            return new FileInputStream(new File(assets,key));
        };
    }
    static void route(File root,String arch,LegacyFont p,int style,boolean picker,boolean audio,int bad,boolean corrupt)throws Exception{
        boolean motion=p==LegacyFont.RD_HUMAN;
        File session=picker?child(root,"play-0"):null;
        int mode=motion||style==2?8:p.mode+style*4;
        int request=motion?8:(style<2?1:0)|(picker?2:0)|(audio?4:0);
        int ok=request&~bad;
        AgentFiles.Assets src=faulty(bad,corrupt,request|(request==0?0:16));
        AgentFiles.Prepared plan=AgentFiles.prepare(root,src,arch,p,style,session,audio);
        String want="";
        if(ok!=0){
            want="-agentpath:"+ready(root,AgentFiles.abi(arch)+"/libqcl2zh.so")+"="+mode+","+p.font;
            for(int k=0;k<4;k++)want+=","+((ok&(1<<k))!=0?ready(root,KEYS[k]):"-");
            if(motion)want+=",human1";
            if((ok&4)!=0)want+=",audio"+p.audioPlan;
            if((ok&2)!=0)want+=","+p.load+","+p.save+","+("c0.24_st_03".equals(p.id)?"local24,":"")+session.getCanonicalPath();
        }
        cases++;
        if(mode==8&&ok==2)pickerOnly++;
        String id=p.id+":"+arch+":"+style+":"+bad+":"+corrupt;
        require(want.equals(plan.option),"unexpected route "+id);
        require(plan.text==((ok&1)!=0)&&plan.picker==((ok&2)!=0)&&plan.audio==((ok&4)!=0),"state mismatch "+id);
    }
    interface Reject {void run()throws Exception;}
    static void refuse(Reject work)throws Exception{
        try{work.run();throw new AssertionError("did not reject invalid request");}catch(IOException expected){guard++;}
    }
    public static void main(String[] args)throws Exception{
        temp=new File(args[0]);assets=new File(args[1]);
        require(PROFILES[0].worlds()&&PROFILES[1].worlds()&&!PROFILES[2].worlds(),"fixture profiles");
        for(String arch:ARCH){
            File one=child(temp,arch);
            for(LegacyFont p:PROFILES){
                boolean motion=p==LegacyFont.RD_HUMAN;
                for(int style=0;style<3;style++)for(int pick=0;pick<=(p.worlds()?1:0);pick++)for(int sound=0;sound<=(motion?0:1);sound++){
                    int requested=motion?8:(style<2?1:0)|(pick*2)|(sound*4);
                    for(int reject=0;reject<16;reject++)if((reject&~requested)==0){
                        for(int corrupt=0;corrupt<=(reject==0?0:1);corrupt++){
                            File root=child(one,"mask-"+reject+"-"+corrupt);
                            route(root,arch,p,style,pick==1,sound==1,reject,corrupt!=0);
                        }
                    }
                }
            }
            File root=child(one,"guards");
            AgentFiles.Assets all=faulty(0,false,31);
            refuse(()->AgentFiles.option(root,all,arch,PROFILES[2],0,child(root,"too-late"),false));
            refuse(()->AgentFiles.option(root,all,arch,PROFILES[3],2,null,true));
            refuse(()->AgentFiles.option(root,all,arch,PROFILES[1],3,null,true));
            refuse(()->AgentFiles.option(root,all,arch,PROFILES[1],0,one,false));
            for(int k=0;k<2;k++){
                File trial=child(one,"bad-native-"+k);
                AgentFiles.Assets reject=faulty(16,k==1,31);
                refuse(()->AgentFiles.option(trial,reject,arch,PROFILES[1],0,null,true));
            }
            // Intact digest-pinned cache is independent from a subsequent source read failure.
            File cache=child(one,"cache");
            File session=child(cache,"s");
            String path=AgentFiles.option(cache,all,arch,PROFILES[1],0,session,true);
            require(path.equals(AgentFiles.option(cache,faulty(31,true,0),arch,PROFILES[1],0,session,true)),"cache");
            guard++;
        }
        System.out.printf(Locale.ROOT,"Domain routes: %d, including %d picker-only; %d guards%n",cases,pickerOnly,guard);
        require(cases==756&&pickerOnly==24&&guard==28,"coverage");
    }
}
