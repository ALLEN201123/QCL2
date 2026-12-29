package com.qcl.launcher.localization;

import java.io.*;
import java.nio.file.Files;
import java.util.zip.GZIPInputStream;

/** Streaming format and size checks before handing a private copy to an old client.
 * No client classes, Java deserialization, object tree or unbounded arrays in Android. */
final class LevelCheck {
    static final int MAX=48*1024*1024;
    private static final int EXPANDED=96*1024*1024;
    static final class Invalid extends IOException {
        Invalid(){super("Bad level data");}
    }
    private static final class Limit extends FilterInputStream {
        int remaining=EXPANDED;
        Limit(InputStream stream){super(stream);}
        public int read()throws IOException{
            if(remaining==0)throw new Invalid();
            int b=in.read();if(b>=0)remaining--;return b;
        }
        public int read(byte[] b,int p,int n)throws IOException{
            if(remaining==0)throw new Invalid();
            int k=in.read(b,p,Math.min(remaining,n));if(k>0)remaining-=k;return k;
        }
    }
    private final DataInputStream in;
    private final byte[] scratch=new byte[16384];
    private int tags,blocks=-1,data=-1,width,height,length;
    private boolean map;
    private LevelCheck(DataInputStream in){this.in=in;}
    static void verify(File file,boolean indev)throws IOException{
        if(!file.isFile()||file.length()<24||file.length()>MAX||Files.isSymbolicLink(file.toPath()))throw new Invalid();
        try(InputStream raw=new BufferedInputStream(new FileInputStream(file));
            DataInputStream stream=new DataInputStream(new BufferedInputStream(new Limit(new GZIPInputStream(raw))))){
            LevelCheck p=new LevelCheck(stream);
            if(indev)p.indev();else p.classic();
        }catch(java.util.zip.ZipException|EOFException|UTFDataFormatException bad){throw new Invalid();}
    }
    private void classic()throws IOException{
        if(in.readInt()!=0x271bb788)throw new Invalid();
        int version=in.readUnsignedByte();
        if(version==2){
            if(in.readInt()!=0xaced0005)throw new Invalid();
        }else if(version!=1)throw new Invalid();
        int total=0;
        for(int n;(n=in.read(scratch))!=-1;)total+=n;
        if(total<32)throw new Invalid();
    }
    private void indev()throws IOException{
        if(in.readUnsignedByte()!=10||!"MinecraftLevel".equals(in.readUTF()))throw new Invalid();
        compound(0,false);
        long count=(long)width*height*length;
        if(in.read()!=-1||!map||width<1||width>2048||height<1||height>1024||length<1||length>2048||
                count>32L*1024*1024||blocks!=count||data!=count)throw new Invalid();
    }
    private void consume(int bytes)throws IOException{
        if(bytes<0||bytes>MAX)throw new Invalid();
        while(bytes>0){
            int n=Math.min(bytes,scratch.length);in.readFully(scratch,0,n);bytes-=n;
        }
    }
    private void compound(int depth,boolean terrain)throws IOException{
        if(depth>32)throw new Invalid();
        for(int kind;(kind=in.readUnsignedByte())!=0;){
            String name=in.readUTF();
            if(depth==0&&"Map".equals(name)){
                if(map||kind!=10)throw new Invalid();map=true;compound(1,true);
            }else if(terrain && ("Width".equals(name)||"Height".equals(name)||"Length".equals(name))){
                if(kind!=2)throw new Invalid();
                int n=in.readShort();if(n<1)throw new Invalid();
                if("Width".equals(name)){if(width!=0)throw new Invalid();width=n;}
                if("Height".equals(name)){if(height!=0)throw new Invalid();height=n;}
                if("Length".equals(name)){if(length!=0)throw new Invalid();length=n;}
            }else if(terrain && ("Blocks".equals(name)||"Data".equals(name))){
                if(kind!=7)throw new Invalid();
                int n=in.readInt();
                if("Blocks".equals(name)){if(blocks!=-1)throw new Invalid();blocks=n;}
                else{if(data!=-1)throw new Invalid();data=n;}
                consume(n);
            }else field(kind,depth+1);
        }
    }
    private void field(int kind,int depth)throws IOException{
        if(depth>32||++tags>650000)throw new Invalid();
        switch(kind){
            case 1:in.readByte();break;
            case 2:in.readShort();break;
            case 3:case 5:in.readInt();break;
            case 4:case 6:in.readLong();break;
            case 7:consume(in.readInt());break;
            case 8:in.readUTF();break;
            case 9:
                int type=in.readUnsignedByte(),count=in.readInt();
                if(type>10||count<0||count>131072||type==0&&count!=0)throw new Invalid();
                for(int i=0;i<count;i++)field(type,depth+1);
                break;
            case 10:compound(depth,false);break;
            default:throw new Invalid();
        }
    }
}
