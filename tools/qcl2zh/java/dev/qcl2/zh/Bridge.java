package dev.qcl2.zh;
import java.io.*;
import java.nio.charset.StandardCharsets;

/** Loaded once by Agent_OnLoad. The only arguments from the game are the text, position, color and shade. */
public final class Bridge {
    private static final ThreadLocal<Ink> INK=new ThreadLocal<>();
    private static volatile Bridge active;
    private static volatile WorldPicker picker;
    public static synchronized boolean worlds(String menu,String saving,String folder){
        if(picker!=null)return false;
        try{
            picker=new WorldPicker(menu,saving,folder);
            System.err.println("[QCL2-SAVES] local picker ready");
            return true;
        }catch(Exception|LinkageError unavailable){
            System.err.println("[QCL2-SAVES] inactive: "+unavailable.getClass().getSimpleName());
            return false;
        }
    }
    /** Only reached for the SHA-pinned Classic 0.24 survival test, with the picker enabled. */
    public static void pause24(Object screen,boolean armed){
        if(picker==null||screen==null)return;
        try{ClassicIndex.pause(screen,armed);}
        catch(ReflectiveOperationException|RuntimeException|LinkageError mismatch){
            System.err.println("[QCL2-SAVES] Original pause menu: "+mismatch.getClass().getSimpleName());
        }
    }
    public static boolean frame(Object screen){
        WorldPicker p=picker;
        return p!=null && p.frame(screen);
    }
    private final Labels words;
    private final Glyphs font;
    private Bridge(Labels words,Glyphs font){this.words=words;this.font=font;}
    /** The launcher installs the text assets beside the bridge JAR, so the agent path locates them. */
    private static InputStream sibling(String jar,String name)throws IOException{
        File f=new File(new File(jar).getParentFile(),name);
        long size=f.length();
        if(size<1||size>2500000)throw new IOException("Bad text asset");
        return new FileInputStream(f);
    }
    public static synchronized boolean setup(String file,int mode){
        if(active!=null || mode<0 || mode>7)return false;
        try{
            byte[] buffer=new byte[65536];
            ByteArrayOutputStream raw=new ByteArrayOutputStream();
            try(InputStream in=sibling(file,"book.tsv")){
                for(int n;(n=in.read(buffer))>0;){
                    if(n+raw.size()>196608)throw new IOException("Label limit");
                    raw.write(buffer,0,n);
                }
            }
            byte[] bytes=raw.toByteArray();
            Labels words=new Labels(new ByteArrayInputStream(bytes),mode);
            Glyphs font=new Glyphs(sibling(file,"glyphs.qf"),new String(bytes,StandardCharsets.UTF_8));
            active=new Bridge(words,font);
            System.err.println("[QCL2-ZH] font data ready; mode="+mode);
            return true;
        } catch(Exception|LinkageError unavailable){
            System.err.println("[QCL2-ZH] inactive: "+unavailable.getClass().getSimpleName());
            return false;
        }
    }
    public static int measure(String source){
        Bridge p=active;
        if(p==null)return -1;
        String text=p.words.resolve(source);
        if(text==null)return -1;
        int total=0;
        for(int i=0;i<text.length();){
            if(p.words.color(text,i)>=0){i+=2;continue;}
            int c=text.codePointAt(i);
            total+=p.font.advance(c);
            i+=Character.charCount(c);
        }
        return total;
    }
    public static boolean resources(Object worker,int profile){
        return LocalAudio.register(worker,profile);
    }
    public static String resolve(String source){
        Bridge p=active;
        return p==null?null:p.words.resolve(source);
    }
    public static boolean paint(Object renderer,String source,int x,int y,int color,boolean shade){
        return paintResolved(renderer,resolve(source),x,y,color,shade);
    }
    public static boolean paintResolved(Object renderer,String text,int x,int y,int color,boolean shade){
        Bridge p=active;
        if(p==null || renderer==null || text==null)return false;
        try{
            ClassLoader loader=renderer.getClass().getClassLoader();
            Ink ink=INK.get();
            if(ink==null || ink.owner!=loader){ink=new Ink(loader);INK.set(ink);}
            ink.draw(p.words,p.font,text,x,y,color,shade);
            return true;
        }catch(Throwable unavailable){
            if(active==p){
                active=null;
                System.err.println("[QCL2-ZH] draw unavailable, using original font: "+unavailable.getClass().getName());
            }
            INK.remove();
            return false;
        }
    }
}
