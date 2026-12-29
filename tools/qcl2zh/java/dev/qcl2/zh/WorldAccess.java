package dev.qcl2.zh;

import java.io.*;
import java.lang.reflect.*;
import java.nio.file.*;

/** Bind to the active instance's own menu and level IO. No class bytes, synthetic player input,
 * remote map lists or home-grown world conversion. Invoked exclusively on the game's render thread. */
final class WorldAccess {
    final boolean saving;
    private final Object screen,game,previous;
    private final Field current,level,progress,io;
    private final Constructor<?> constructor;
    private final Method show,save,read,attach;
    private final boolean inPlace;
    private static Field only(Class<?> owner,Class<?> type)throws ReflectiveOperationException {
        Field result=null;
        for(Field candidate:owner.getDeclaredFields()){
            if(candidate.getType()!=type||Modifier.isStatic(candidate.getModifiers()))continue;
            if(result!=null)throw new NoSuchFieldException("Ambiguous "+type.getName());
            result=candidate;
        }
        if(result==null)throw new NoSuchFieldException(type.getName());
        result.setAccessible(true);return result;
    }
    private static Method method(Class<?> owner,String name,Class<?>... params)throws ReflectiveOperationException{
        Method m=owner.getDeclaredMethod(name,params);m.setAccessible(true);return m;
    }
    WorldAccess(Object instance,String loadName,String saveName)throws ReflectiveOperationException{
        screen=instance;
        Class<?> actual=instance.getClass();
        saving=actual.getName().equals(saveName);
        Class<?> menu=saving?actual.getSuperclass():actual;
        if(!menu.getName().equals(loadName))throw new IllegalArgumentException("Different level menu");
        Class<?> base=menu.getSuperclass();
        boolean indev=loadName.startsWith("net.minecraft.client.");
        ClassLoader loader=menu.getClassLoader();
        Field owner=base.getDeclaredField(indev?"b":"a");owner.setAccessible(true);
        game=owner.get(screen);
        previous=only(menu,base).get(screen);
        Class<?> client=owner.getType();
        show=method(client,"a",base);
        current=only(client,base);
        Class<?> codec;
        inPlace=!indev && loadName.equals("com.mojang.minecraft.c.e");
        if(indev){
            codec=Class.forName("net.minecraft.a.a.a",false,loader);
            Class<?> impl=Class.forName("net.minecraft.client.f",false,loader);
            Class<?> status=Class.forName("a.b",false,loader);
            constructor=impl.getDeclaredConstructor(client,status);
            constructor.setAccessible(true);
            progress=client.getDeclaredField("p");progress.setAccessible(true);
            if(!status.isAssignableFrom(progress.getType())||!codec.isAssignableFrom(impl))
                throw new IllegalStateException("Different Indev level IO");
            io=null;
        }else{
            codec=Class.forName(inPlace?"com.mojang.minecraft.a.a":"com.mojang.minecraft.level.a",false,loader);
            io=only(client,codec);progress=null;constructor=null;
        }
        Class<?> world;
        if(inPlace){
            world=Class.forName("com.mojang.minecraft.a.f",false,loader);
            read=method(codec,"a",world,InputStream.class);
            if(read.getReturnType()!=boolean.class)throw new IllegalStateException("Bad Classic reader");
            attach=null;
        }else{
            read=method(codec,"a",InputStream.class);
            world=read.getReturnType();
            attach=method(client,"a",world);
        }
        level=only(client,world);save=method(codec,"a",world,OutputStream.class);
        if(save.getReturnType()!=void.class||show.getReturnType()!=void.class)
            throw new IllegalStateException("Different level IO");
    }
    boolean current()throws IllegalAccessException{return game!=null&&current.get(game)==screen;}
    private Object codec()throws ReflectiveOperationException {
        Object c=constructor==null?io.get(game):constructor.newInstance(game,progress.get(game));
        if(c==null)throw new IllegalStateException("Level IO not available");
        return c;
    }
    void close(boolean success)throws ReflectiveOperationException{
        if(current())show.invoke(game,new Object[]{success?null:previous});
    }
    void write(Path target)throws Exception {
        Object world=level.get(game);
        if(!current()||!saving||world==null)throw new IllegalStateException("Not saving");
        Object c=codec();
        try(OutputStream out=Files.newOutputStream(target,StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE)){
            if(ClassicIndex.needed(level.getType()))ClassicIndex.write(world,out);
            else save.invoke(c,world,out);
        }
        if(!current()||Files.size(target)<16)throw new IOException("Empty world");
    }
    private void inPlace(Object c,Object old,Path source)throws Exception{
        // 0.0.13a has no world setter. Verify on a detached object first and keep an undo image.
        if(old==null)throw new IOException("No active map");
        Constructor<?> ctor=level.getType().getDeclaredConstructor();ctor.setAccessible(true);
        try(InputStream in=Files.newInputStream(source)){
            if(!Boolean.TRUE.equals(read.invoke(c,ctor.newInstance(),in)))throw new IOException("Invalid Classic map");
        }
        ByteArrayOutputStream before=new ByteArrayOutputStream();
        save.invoke(c,old,before);
        if(before.size()<16)throw new IOException("No undo image");
        try(InputStream in=Files.newInputStream(source)){
            if(!Boolean.TRUE.equals(read.invoke(c,old,in)))throw new IOException("Failed to apply map");
        }catch(Exception failure){
            if(!Boolean.TRUE.equals(read.invoke(c,old,new ByteArrayInputStream(before.toByteArray()))))
                failure.addSuppressed(new IOException("Map restore failed"));
            throw failure;
        }
    }
    void load(Path source)throws Exception {
        if(!current()||saving||!Files.isRegularFile(source,LinkOption.NOFOLLOW_LINKS))throw new IOException("Not loading");
        Object c=codec(),old=level.get(game);
        if(inPlace){inPlace(c,old,source);return;}
        Object next;
        try(InputStream in=Files.newInputStream(source)){
            next=ClassicIndex.needed(level.getType())?ClassicIndex.read(level.getType(),in):read.invoke(c,in);
        }
        if(next==null||!current())throw new IOException("Invalid world");
        try{
            attach.invoke(game,next);
            if(level.get(game)!=next)throw new IOException("Level rejected");
        }catch(Exception error){
            if(old!=null&&level.get(game)!=old)attach.invoke(game,old);
            throw error;
        }
    }
}
