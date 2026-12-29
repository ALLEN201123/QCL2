package dev.qcl2.zh;

import java.io.*;
import java.util.*;
import java.util.zip.*;
import java.lang.reflect.*;

/**
 * 0.24_st_03 stores a non-serializable spatial index on both the level and its entities.
 * Keep the level and the entity list in one object graph and let the game rebuild the index.
 * This variant only accepts private, previously recorded copies from the same client.
 */
final class ClassicIndex {
    private static final int MAGIC=0x271bb788;
    private static final int INDEX=0x51493234;
    static boolean needed(Class<?> type){
        if(!type.getName().equals("com.mojang.minecraft.level.Level"))return false;
        try{
            Class<?> block=type.getField("blockMap").getType();
            return block.getName().equals("com.mojang.minecraft.level.b")&&!Serializable.class.isAssignableFrom(block);
        }catch(NoSuchFieldException earlier){return false;}
    }
    private static Field member(Class<?> owner,String name)throws NoSuchFieldException{
        Field f=owner.getDeclaredField(name);
        f.setAccessible(true);return f;
    }
    /** 0.24_st_03 alone unconditionally disables both existing buttons at init.
     * Change only this screen's two enabled properties. Never alter the client, session, network
     * state, coordinates or click code. Other versions and online worlds retain their original UI. */
    static void pause(Object screen,boolean armed)throws ReflectiveOperationException{
        Class<?> pause=screen.getClass(),base=pause.getSuperclass();
        if(!pause.getName().equals("com.mojang.minecraft.c.m")||
                !base.getName().equals("com.mojang.minecraft.c.n"))return;
        if(!armed){
            // Both list classes must be prepared before the native callback can confirm its hooks.
            ClassLoader cl=pause.getClassLoader();
            Class.forName("com.mojang.minecraft.c.o",true,cl);
            Class.forName("com.mojang.minecraft.c.j",true,cl);
            return;
        }
        Field parent=member(base,"a");
        Class<?> client=parent.getType();
        if(!client.getName().equals("com.mojang.minecraft.k"))return;
        Object game=parent.get(screen);
        if(game==null||member(client,"o").get(game)!=screen||member(client,"h").get(game)==null||
                member(client,"y").get(game)!=null)return;
        Object world=member(client,"d").get(game);
        if(world==null||!needed(world.getClass()))return;
        List<?> buttons=(List<?>)member(base,"d").get(screen);
        if(buttons==null||buttons.size()!=5)return;
        Object save=buttons.get(2),load=buttons.get(3);
        Class<?> type=save.getClass();
        if(type!=load.getClass()||!type.getName().equals("com.mojang.minecraft.c.d"))return;
        Field id=member(type,"f"),text=member(type,"e"),enabled=member(type,"g");
        if(id.getInt(save)!=2||id.getInt(load)!=3||!"Save level..".equals(text.get(save))||
                !"Load level..".equals(text.get(load))||enabled.getBoolean(save)||enabled.getBoolean(load))return;
        enabled.setBoolean(save,true);
        try{enabled.setBoolean(load,true);}
        catch(IllegalAccessException|RuntimeException e){enabled.setBoolean(save,false);throw e;}
    }
    private static final class Writer extends ObjectOutputStream {
        private final Class<?> type;
        Writer(OutputStream stream,Class<?> type)throws IOException{
            super(stream);this.type=type;enableReplaceObject(true);
        }
        @Override protected Object replaceObject(Object o){return type.isInstance(o)?null:o;}
    }
    private static final class Reader extends ObjectInputStream {
        private final ClassLoader loader;
        Reader(InputStream stream,ClassLoader loader)throws IOException{super(stream);this.loader=loader;}
        @Override protected Class<?> resolveClass(ObjectStreamClass desc)throws IOException,ClassNotFoundException{
            String n=desc.getName(),t=n;
            while(t.startsWith("["))t=t.substring(1);
            if(t.startsWith("L")&&t.endsWith(";"))t=t.substring(1,t.length()-1);
            if(!(t.startsWith("com.mojang.minecraft.")||t.matches("[BCDFIJSZ]")||
                 t.matches("java\\.lang\\.(String|Number|Float|Integer|Double|Long|Boolean|Byte|Short|Object)")||
                 t.matches("java\\.util\\.(ArrayList|Random|HashMap|LinkedList|HashSet)")))
                throw new InvalidClassException(n);
            return Class.forName(n,false,loader);
        }
        @Override protected Class<?> resolveProxyClass(String[] names)throws IOException{
            throw new InvalidClassException("Proxy");
        }
    }
    static void write(Object world,OutputStream out)throws Exception{
        Class<?> type=world.getClass();
        if(!needed(type))throw new IOException("Different Classic map type");
        Field index=type.getField("blockMap");
        Object map=index.get(world);
        List<?> entities=(List<?>)index.getType().getField("g").get(map);
        try(DataOutputStream header=new DataOutputStream(new GZIPOutputStream(out))){
            header.writeInt(MAGIC);header.writeByte(2);
            try(Writer w=new Writer(header,index.getType())){
                w.writeObject(world);
                w.writeInt(INDEX);
                w.writeObject(new ArrayList<Object>(entities));
            }
        }
    }
    static Object read(Class<?> type,InputStream stream)throws Exception{
        if(!needed(type))throw new IOException("Different Classic map type");
        ClassLoader loader=type.getClassLoader();
        try(DataInputStream header=new DataInputStream(new GZIPInputStream(stream))){
            if(header.readInt()!=MAGIC||header.readUnsignedByte()!=2)throw new IOException("Not a Classic map");
            try(Reader in=new Reader(header,loader)){
                Object value=type.cast(in.readObject());
                if(in.readInt()!=INDEX)throw new IOException("Missing context");
                List<?> entities=(List<?>)in.readObject();
                type.getMethod("initTransient").invoke(value);
                Class<?> entity=Class.forName("com.mojang.minecraft.Entity",false,loader);
                Method attach=type.getMethod("addEntity",entity);
                for(Object e:entities)attach.invoke(value,entity.cast(e));
                return value;
            }
        }
    }
}
