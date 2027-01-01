package dev.qcl2.zh;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.jar.*;

/** Text domain entry. Loaded once by Agent_OnLoad. The only arguments from the game are the
 *  text, position, color and shade. Reads its own book.tsv and glyphs.qf from this JAR. */
public final class TextBridge {
    private static final String DIR="dev/qcl2/zh/";
    private static final ThreadLocal<Ink> INK=new ThreadLocal<>();
    private static volatile TextBridge active;
    private final Labels words;
    private final Glyphs font;
    private TextBridge(Labels words,Glyphs font){this.words=words;this.font=font;}
    private static InputStream entry(JarFile f,String name)throws IOException{
        JarEntry e=f.getJarEntry(DIR+name);
        if(e==null || e.getSize()<1 || e.getSize()>2500000)throw new IOException("Bad text asset");
        return f.getInputStream(e);
    }
    public static synchronized boolean setup(String file,int mode){
        if(active!=null || mode<0 || mode>7)return false;
        try(JarFile jar=new JarFile(file)){
            byte[] buffer=new byte[65536];
            ByteArrayOutputStream raw=new ByteArrayOutputStream();
            try(InputStream in=entry(jar,"book.tsv")){
                for(int n;(n=in.read(buffer))>0;){
                    if(n+raw.size()>196608)throw new IOException("Label limit");
                    raw.write(buffer,0,n);
                }
            }
            byte[] bytes=raw.toByteArray();
            Labels words=new Labels(new ByteArrayInputStream(bytes),mode);
            Glyphs font=new Glyphs(entry(jar,"glyphs.qf"),new String(bytes,StandardCharsets.UTF_8));
            active=new TextBridge(words,font);
            System.err.println("[QCL2-ZH] font data ready; mode="+mode);
            return true;
        } catch(Exception|LinkageError unavailable){
            System.err.println("[QCL2-ZH] inactive: "+unavailable.getClass().getSimpleName());
            return false;
        }
    }
    public static int measure(String source){
        TextBridge p=active;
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
    public static String resolve(String source){
        TextBridge p=active;
        return p==null?null:p.words.resolve(source);
    }
    public static boolean paint(Object renderer,String source,int x,int y,int color,boolean shade){
        return paintResolved(renderer,resolve(source),x,y,color,shade);
    }
    public static boolean paintResolved(Object renderer,String text,int x,int y,int color,boolean shade){
        TextBridge p=active;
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
