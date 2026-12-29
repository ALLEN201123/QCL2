import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import javax.imageio.ImageIO;

/** Compile the existing QCL bitmap font only, never opening a client archive or class. */
public final class GlyphCompiler {
    public static void main(String[] args) throws Exception {
        Path root=Paths.get(args[0]);
        byte[] sizes=Files.readAllBytes(root.resolve("glyph_sizes.bin"));
        if(sizes.length!=65536)throw new IOException("Bad widths");
        int count=0;
        try(DataOutputStream out=new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(Paths.get(args[1]))))){
            out.writeInt(0x51465a31);
            for(int page=0;page<256;page++){
                Path image=root.resolve(String.format("glyph_%02X.png",page));
                if(!Files.isRegularFile(image))continue;
                BufferedImage src=ImageIO.read(image.toFile());
                if(src==null||src.getWidth()!=256||src.getHeight()!=256)throw new IOException(image.toString());
                for(int lo=0;lo<256;lo++){
                    int cp=page*256+lo;
                    if(sizes[cp]==0 || Character.isISOControl(cp) || Character.isSurrogate((char)cp))continue;
                    int[] rows=new int[16];int left=16,right=-1;
                    for(int y=0;y<16;y++)for(int x=0;x<16;x++){
                        int pixel=src.getRGB((lo&15)*16+x,(lo>>>4)*16+y);
                        if((pixel>>>24)<64)continue;
                        rows[y]|=1<<x;
                        left=Math.min(left,x);right=Math.max(right,x);
                    }
                    if(left>right)continue;
                    out.writeShort(cp);
                    out.writeByte((left<<4)|right);
                    for(int row:rows)out.writeShort(row);
                    count++;
                }
            }
            out.writeShort(0);
        }
        System.out.println("Compiled "+count+" glyphs from the QCL bitmap pages");
        if(count<45000)throw new IOException("Missing font pages");
    }
}
