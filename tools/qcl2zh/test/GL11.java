package org.lwjgl.opengl;

import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;
import java.io.File;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;

/** Desktop test double only. Checks call order and snapshots the actual uploaded bitmap and UVs. */
public final class GL11 {
    public static int binding=98, pushes, pops, vertices, quads, uploads, deleted, colors, lastColor;
    public static boolean failUpload;
    private static boolean inside, pushed;
    private static int handle=100, tint;
    private static final Map<Integer,byte[]> textures=new HashMap<>();
    private static float u,v,firstU,firstV,x,y;
    private static BufferedImage panel;
    public static void check(boolean b){if(!b)throw new AssertionError("bad GL sequence: "+vertices+" vertices");}
    public static void balanced(){
        check(!pushed && !inside && binding==98 && pushes==pops && vertices==quads*4);
        check(textures.size()<=4);
    }
    public static void glPushAttrib(int mask){check(!inside&&!pushed&&mask>0);pushed=true;pushes++;}
    public static void glPopAttrib(){check(!inside&&pushed);pushed=false;pops++;}
    public static int glGetInteger(int flag){check(!inside&&flag==32873);return binding;}
    public static void glBegin(int kind){check(!inside&&pushed&&kind==7&&textures.containsKey(binding));inside=true;}
    public static void glEnd(){check(inside&&vertices%4==0);inside=false;}
    public static void glBindTexture(int target,int id){check(!inside&&target==3553);binding=id;}
    public static void glEnable(int mode){check(!inside&&pushed&&(mode==3553||mode==3042));}
    public static void glBlendFunc(int a,int b){check(!inside&&a==770&&b==771);}
    public static void glColor4f(float r,float g,float b,float a){
        check(pushed&&Math.max(a,Math.max(r,Math.max(g,b)))<=1f&&Math.min(a,Math.min(r,Math.min(g,b)))>=0);
        colors++;tint=(Math.round(a*255)<<24)|(Math.round(r*255)<<16)|(Math.round(g*255)<<8)|Math.round(b*255);
    }
    public static void glTexCoord2f(float cu,float cv){
        check(inside&&cu>=0&&cu<=1&&cv>=0&&cv<=1);u=cu*512;v=cv*512;
    }
    public static void glVertex3f(float px,float py,float z){
        check(inside&&z==0);
        switch(vertices++%4){
        case 0:firstU=u;firstV=v;x=px;y=py;break;
        case 1:check(firstU==u&&firstV+16==v&&x==px&&y+8==py);break;
        case 2:check(u>firstU&&u<=firstU+16&&firstV+16==v&&px>x&&px<=x+8);break;
        case 3:
            check(firstV==v&&py==y&&(px-x)*2==u-firstU);quads++;lastColor=tint;
            if(panel!=null){
                byte[] alpha=textures.get(binding);
                for(int iy=0;iy<16;iy++)for(int ix=0;ix<u-firstU;ix++)
                    if(alpha[((int)firstV+iy)*512+(int)firstU+ix]!=0){
                        int cx=(int)(x*4)+ix*2,cy=(int)(y*4)+iy*2;
                        check(cx>=0&&cy>=0&&cx+1<panel.getWidth()&&cy+1<panel.getHeight());
                        for(int i=0;i<2;i++)for(int j=0;j<2;j++)panel.setRGB(cx+i,cy+j,tint);
                    }
            }
            break;
        }
    }
    public static int glGenTextures(){check(!inside&&pushed);return handle++;}
    public static void glDeleteTextures(int id){check(!inside);textures.remove(id);deleted++;}
    public static void glTexImage2D(int target,int level,int internal,int w,int h,int border,int format,int type,ByteBuffer src){
        check(!inside&&pushed&&target==3553&&level==0&&internal==6408&&w==512&&h==512&&border==0&&format==6408&&type==5121);
        check(src.isDirect()&&src.remaining()==1048576);
        if(failUpload)throw new IllegalStateException("test upload failure");
        byte[] row=new byte[w*h];ByteBuffer buf=src.duplicate();int ink=0;
        for(int i=0;i<row.length;i++){
            int mask=buf.getInt();check(mask==0||mask==-1);
            row[i]=(byte)mask;if(mask!=0)ink++;
        }
        check(ink>0&&ink<row.length);
        uploads++;textures.put(binding,row);
    }
    public static void glTexParameteri(int target,int p,int value){
        check(!inside&&pushed&&target==3553);
        check((p==10240||p==10241)?value==9728:(p==10242||p==10243)&&value==33071);
    }
    public static void startPanel(int w,int h){
        panel=new BufferedImage(w*4,h*4,BufferedImage.TYPE_INT_RGB);
        for(int yy=0;yy<h*4;yy++)for(int xx=0;xx<w*4;xx++)
            panel.setRGB(xx,yy,(yy/64%2==0?0x152335:0x1b2d42));
    }
    public static void savePanel(String file)throws Exception{
        check(panel!=null&&ImageIO.write(panel,"png",new File(file)));panel=null;
    }
}
