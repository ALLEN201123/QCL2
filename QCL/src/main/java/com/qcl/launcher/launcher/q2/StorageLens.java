package com.qcl.launcher.launcher.q2;

import java.io.*;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Read-only CE storage analysis and a bounded port of PluginActions4's region map. */
public final class StorageLens {
    static final int RADIUS=7, SIDE=2*RADIUS+1;
    private static final Pattern REGION=Pattern.compile("r\\.(-?[0-9]{1,9})\\.(-?[0-9]{1,9})\\.mc[ar]");
    public final long[] bytes=new long[6];
    public long total;
    public int skipped;
    private StorageLens(){}
    private static int bucket(Path rel) {
        int offset=rel.getNameCount()>2 && rel.getName(0).toString().equals("versions") ? 2:0;
        switch(rel.getName(offset).toString().toLowerCase(Locale.ROOT)) {
            case "saves": return 0;
            case "mods": return 1;
            case "resourcepacks":case "texturepacks":case "shaderpacks":return 2;
            case "libraries":case "assets":return 3;
            default:return offset==2?4:5;
        }
    }
    public static StorageLens read(File folder) throws IOException {
        Path root=folder.toPath();
        if (!Files.isDirectory(root,LinkOption.NOFOLLOW_LINKS))throw new IOException();
        StorageLens lens=new StorageLens();
        Files.walkFileTree(root,EnumSet.noneOf(FileVisitOption.class),60,new SimpleFileVisitor<Path>() {
            @Override public FileVisitResult visitFile(Path p,BasicFileAttributes a){
                if(Thread.currentThread().isInterrupted())return FileVisitResult.TERMINATE;
                if (!a.isRegularFile() || a.isSymbolicLink())lens.skipped++;
                else {
                    lens.total+=a.size();
                    lens.bytes[bucket(root.relativize(p))]+=a.size();
                }
                return FileVisitResult.CONTINUE;
            }
            @Override public FileVisitResult visitFileFailed(Path p,IOException e){
                lens.skipped++; return FileVisitResult.CONTINUE;
            }
        });
        return lens;
    }
    public static final class Regions {
        public int regions, unreadable;
        public long chunks;
        public final int[] grid=new int[SIDE*SIDE];
    }
    public static Regions regions(File world) throws IOException {
        Path dir=new File(world,"region").toPath();
        Regions map=new Regions();
        if(!Files.isDirectory(dir,LinkOption.NOFOLLOW_LINKS))return map;
        try(DirectoryStream<Path> stream=Files.newDirectoryStream(dir)){
            for(Path file:stream){
                if (Thread.currentThread().isInterrupted())throw new InterruptedIOException();
                Matcher m=REGION.matcher(file.getFileName().toString());
                if(!m.matches())continue;
                if (!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)){map.unreadable++;continue;}
                int x=Integer.parseInt(m.group(1)),z=Integer.parseInt(m.group(2));
                int n;
                try {n=countChunks(file.toFile());}
                catch(IOException e){map.unreadable++;continue;}
                map.regions++;map.chunks+=n;
                if(Math.abs(x)<=RADIUS && Math.abs(z)<=RADIUS)
                    map.grid[(z+RADIUS)*SIDE+x+RADIUS]=n;
            }
        }
        return map;
    }
    // CE checked only the low sector-count byte. Also validate the 3-byte sector address.
    static int countChunks(File region) throws IOException {
        try (RandomAccessFile raf=new RandomAccessFile(region,"r")) {
            long sectors=raf.length()/4096;
            if(sectors<2)throw new EOFException();
            byte[] header=new byte[4096];raf.readFully(header);
            int n=0;
            for(int off=0;off<4096;off+=4) {
                int sector=((header[off]&255)<<16)|((header[off+1]&255)<<8)|(header[off+2]&255);
                int count=header[off+3]&255;
                if(sector==0 && count==0)continue;
                if(count==0 || sector<2 || sector+count>sectors)throw new IOException("Invalid offset");
                n++;
            }
            return n;
        }
    }
}
