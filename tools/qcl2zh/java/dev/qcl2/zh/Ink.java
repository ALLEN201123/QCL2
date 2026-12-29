package dev.qcl2.zh;
import java.lang.invoke.*;
import java.nio.*;
import java.util.Arrays;

/** Fixed-function GL11 in the calling game's class loader and on its render thread.
 * No window, input, rendering backend or context switch. */
final class Ink {
    private static final int TEX=3553,BIND=32873,RGBA=6408,UNSIGNED_BYTE=5121;
    private final Class<?> gl;
    final ClassLoader owner;
    private final MethodHandle push,pop,get,begin,end,bind,enable,blend,uv,vertex,color,gen,remove,image,param;
    private final int[] pages=new int[4],textures=new int[4];
    private int next=1;
    private final ByteBuffer scratch=ByteBuffer.allocateDirect(Glyphs.SIDE*Glyphs.SIDE*4);
    private void tint(int value,boolean shade) throws Throwable {
        int alpha=value>>>24;
        if(shade)value=(value&0xfcfcfc)>>>2;
        color.invokeExact(((value>>>16)&255)/255f,((value>>>8)&255)/255f,(value&255)/255f,(alpha==0?255:alpha)/255f);
    }
    private static int palette(int i,int base){
        if(i==16)return base;
        int light=i>=8?85:0;
        int r=((i>>2)&1)*170+light, g=((i>>1)&1)*170+light,b=(i&1)*170+light;
        if(i==6)r+=85;
        return (base&0xff000000)|(r<<16)|(g<<8)|b;
    }
    private MethodHandle fn(String name,Class<?> ret,Class<?>... args)throws ReflectiveOperationException{
        return MethodHandles.publicLookup().findStatic(gl,"gl"+name,MethodType.methodType(ret,args));
    }
    Ink(ClassLoader loader)throws ReflectiveOperationException {
        owner=loader;
        gl=Class.forName("org.lwjgl.opengl.GL11",true,loader);
        Class<?> v=void.class,i=int.class,f=float.class;
        push=fn("PushAttrib",v,i);pop=fn("PopAttrib",v);
        get=fn("GetInteger",i,i);
        begin=fn("Begin",v,i);end=fn("End",v);
        bind=fn("BindTexture",v,i,i);
        enable=fn("Enable",v,i);blend=fn("BlendFunc",v,i,i);
        color=fn("Color4f",v,f,f,f,f);uv=fn("TexCoord2f",v,f,f);
        vertex=fn("Vertex3f",v,f,f,f);
        gen=fn("GenTextures",i);remove=fn("DeleteTextures",v,i);
        image=fn("TexImage2D",v,i,i,i,i,i,i,i,i,ByteBuffer.class);
        param=fn("TexParameteri",v,i,i,i);
        Arrays.fill(pages,-1);
    }
    private void texture(int page,Glyphs table)throws Throwable{
        for(int i=0;i<pages.length;i++)if(pages[i]==page){
            bind.invokeExact(TEX,textures[i]);return;
        }
        int slot=page==0?0:next++;
        if(next>=pages.length)next=1;
        table.bitmap(page,scratch);
        int id=(int)gen.invokeExact();
        if(id<=0)throw new IllegalStateException("No font texture");
        try {
            bind.invokeExact(TEX,id);
            param.invokeExact(TEX,10240,9728);
            param.invokeExact(TEX,10241,9728);
            param.invokeExact(TEX,10242,33071);
            param.invokeExact(TEX,10243,33071);
            image.invokeExact(TEX,0,RGBA,Glyphs.SIDE,Glyphs.SIDE,0,RGBA,UNSIGNED_BYTE,scratch);
            if(textures[slot]!=0)remove.invokeExact(textures[slot]);
            textures[slot]=id;
            pages[slot]=page;
        }catch(Throwable error){
            remove.invokeExact(id);
            throw error;
        }
    }
    private void point(float u,float v,float x,float y)throws Throwable {
        uv.invokeExact(u/Glyphs.SIDE,v/Glyphs.SIDE);vertex.invokeExact(x,y,0f);
    }
    void draw(Labels words,Glyphs font,String s,int origin,int top,int argb,boolean shade)throws Throwable {
        int previous=(int)get.invokeExact(BIND);
        push.invokeExact(0x00000001|0x00002000|0x00004000|0x00040000);
        boolean opened=false;
        try{
            enable.invokeExact(TEX);enable.invokeExact(3042);blend.invokeExact(770,771);
            int last=-1;
            float x=origin,y=top;
            tint(argb,shade);
            for(int i=0;i<s.length();){
                int style=words.color(s,i);
                if(style>=0){tint(palette(style,argb),shade);i+=2;continue;}
                int c=s.codePointAt(i);i+=Character.charCount(c);
                if(c!=' ' && c!=160 && c!='\t'){
                    int index=font.position(c);
                    int page=index/Glyphs.SLOTS;
                    if(page!=last) {
                        if(opened){opened=false;end.invokeExact();}
                        texture(page,font);
                        begin.invokeExact(7);opened=true;last=page;
                    }
                    int pos=index%Glyphs.SLOTS;
                    int size=font.size(index),left=size>>>4,right=(size&15)+1;
                    if(c<=0xffff && Labels.cjk((char)c)){left=0;right=16;}
                    float u=pos%32*16+left, v=pos/32*16, r=u+right-left, edge=x+(right-left)*.5f;
                    point(u,v,x,y);point(u,v+16,x,y+8);
                    point(r,v+16,edge,y+8);point(r,v,edge,y);
                }
                x+=font.advance(c);
            }
        } finally {
            try{if(opened)end.invokeExact();}
            finally{
                try{pop.invokeExact();}
                finally{bind.invokeExact(TEX,previous);}
            }
        }
    }
}
