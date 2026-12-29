package dev.qcl2.zh;
import java.io.*;
import java.nio.*;
import java.util.*;

final class Glyphs {
    static final int SIDE=512, SLOTS=1024;
    final byte[] bounds=new byte[65536];
    private final int[] offsets=new int[65536], slots=new int[65536];
    private final char[] order=new char[65536];
    private final byte[] ink=new byte[65536*32];
    private int count;
    Glyphs(InputStream stream,String labels)throws IOException{
        try(DataInputStream in=new DataInputStream(new BufferedInputStream(stream))){
            if(in.readInt()!=0x51465a31)throw new IOException("font header");
            int before=0;
            for(int n;(n=in.readUnsignedShort())!=0;){
                if(n<=before || Character.isSurrogate((char)n))throw new IOException("font index");
                before=n;
                int size=in.readUnsignedByte();
                if((size&15)<(size>>>4))throw new IOException("font metrics");
                bounds[n]=(byte)size;
                offsets[n]=n*32;
                in.readFully(ink,n*32,32);
            }
            if(in.read()!=-1 || offsets['?']==0 || offsets['中']==0)throw new IOException("font data");
        }
        // Keep the common UI in a single 512x512 page. Extra CJK pages are uploaded on demand.
        int[] freq=new int[65536];
        for(int i=0;i<labels.length();i++)freq[labels.charAt(i)]++;
        Arrays.fill(slots,-1);
        for(int i=33;i<127;i++)assign(i);
        for(int threshold:new int[]{32,16,8,4,2,1,0})
            for(int i=32;i<65536;i++)if(freq[i]>=threshold)assign(i);
        if(count<45000)throw new IOException("incomplete font");
    }
    private void assign(int cp){
        if(offsets[cp]!=0 && slots[cp]<0){
            order[count]=(char)cp;
            slots[cp]=count++;
        }
    }
    int position(int c){return c>=0 && c<65536 && slots[c]>=0?slots[c]:slots['?'];}
    int size(int pos){return bounds[order[pos]]&255;}
    int advance(int cp){
        if(cp==' ' || cp==160)return 4;
        if(cp=='\t')return 16;
        if(cp>0xffff)return 9;
        if(Labels.cjk((char)cp))return 9;
        int size=size(position(cp));
        return ((size&15)-(size>>>4)+2)/2+1;
    }
    void bitmap(int page,ByteBuffer buf){
        buf.clear();
        int start=page*SLOTS;
        if(start<0 || start>=count || buf.capacity()!=SIDE*SIDE*4)throw new IllegalArgumentException();
        for(int y=0;y<SIDE;y++){
            int row=start+(y/16)*32;
            for(int x=0;x<32;x++){
                int index=row+x;
                int off=offsets[order[index]]+(y%16)*2;
                int bits=index<count?((ink[off]&255)<<8)|(ink[off+1]&255):0;
                for(int i=0;i<16;i++)buf.putInt((bits&(1<<i))!=0?-1:0);
            }
        }
        buf.flip();
    }
}
