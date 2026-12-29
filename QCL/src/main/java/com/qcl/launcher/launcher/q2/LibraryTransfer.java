package com.qcl.launcher.launcher.q2;

import java.io.*;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.MessageDigest;
import java.util.*;

/**
 * QCL 2 copy-only importer. The old launcher is never opened for writing. A world
 * or version is published as a unit, not merged file by file with an existing save.
 * Unlike CE's settings export, launcher settings, credentials and logs are not input.
 */
public final class LibraryTransfer {
    public static final int WORLDS=1, GAME=2, EXTRAS=4;
    private static final int MAX_DEPTH=56, MAX_ENTRIES=350000;
    private static final long RESERVE=32L*1024*1024;
    private static final Set<String> ADDONS = new HashSet<>(Arrays.asList(
            "mods","resourcepacks","shaderpacks","screenshots","texturepacks","schematics",
            "options.txt","optionsof.txt","optionsshaders.txt","servers.dat"));
    private static final Set<String> PRIVATE = new HashSet<>(Arrays.asList(
            "logs","crash-reports","launcher_profiles.json","launcher_accounts.json","accounts.json",
            "public_game_setting.json","private_game_setting.json","launcher_setting.json","qcl.cfg",
            "session.lock","usercache.json","usernamecache.json","access_tokens.json","authlib-injector.json",
            "webcache","cache","config","backups","natives","downloads","debug","accounts","auth","tokens"));
    private static final LinkOption[] NOFOLLOW = {LinkOption.NOFOLLOW_LINKS};
    private LibraryTransfer() {}

    public interface Progress {
        boolean cancelled();
        void update(long copied, long total, int published);
    }
    public static final class Cancelled extends InterruptedIOException {
        public final int published;
        Cancelled(int n) {super("Cancelled");published=n;}
    }
    public static final class Changed extends IOException {
        Changed(Path path) {super("Files changed: "+path.getFileName());}
    }
    private static final class Entry {
        final Path path;
        final long length,modified;
        final boolean directory;
        Entry(Path p, BasicFileAttributes a) {
            path=p; directory=a.isDirectory();length=directory?0:a.size();modified=a.lastModifiedTime().toMillis();
        }
        void verify() throws IOException {
            BasicFileAttributes a=attrs(path);
            if (a.isDirectory()!=directory || (!directory && a.size()!=length)
                    || a.lastModifiedTime().toMillis()!=modified) throw new Changed(path);
        }
    }
    private static final class Unit {
        final Path source, target;
        final List<Entry> entries=new ArrayList<>();
        Unit(Path source,Path target){this.source=source;this.target=target;}
    }
    public static final class Plan {
        public final Path source,destination;
        public final int mask;
        private final List<Unit> units=new ArrayList<>();
        private int visited;
        public int files, skipped, published, relocated;
        public long bytes;
        private boolean started;
        private Plan(Path source,Path destination,int mask) {
            this.source=source;this.destination=destination;this.mask=mask;
        }
        public int count(){return units.size();}
        public List<String> preview(int max) {
            List<String> names=new ArrayList<>();
            for(Unit u:units){
                if(names.size()>=max)break;
                names.add(destination.relativize(u.target).toString());
            }
            return Collections.unmodifiableList(names);
        }
        public boolean enoughSpace(){
            long available=destination.toFile().getUsableSpace();
            return available>RESERVE && available-RESERVE>=bytes;
        }
        private boolean enabled(int type){return (mask&type)!=0;}
        private void visit() throws IOException{
            if (++visited>MAX_ENTRIES) throw new IOException("Library too large for one pass");
            if (Thread.currentThread().isInterrupted()) throw new Cancelled(published);
        }
        private void add(Path src,Path dst,boolean version) throws IOException {
            add(src,dst,version,false);
        }
        private void add(Path src,Path dst,boolean version,boolean world) throws IOException {
            checkTarget(destination,dst);
            if (Files.exists(dst,NOFOLLOW)) {skipped++;return;}
            Unit unit=new Unit(src,dst);
            int before=files;
            collect(unit,src,0,version,world);
            if (files>before) units.add(unit); else skipped++;
        }
        private void collect(Unit unit,Path path,int depth,boolean version,boolean world) throws IOException {
            visit();
            if (depth>MAX_DEPTH) throw new IOException("Nesting limit");
            String name=key(path);
            if (omit(name,world)) {skipped++;return;}
            if (world && omit(name)) {
                int level=version?depth-2:depth;
                boolean saved=level==0 && (Files.isRegularFile(path.resolve("level.dat"),NOFOLLOW)
                        || Files.isRegularFile(path.resolve("level.dat_old"),NOFOLLOW));
                boolean namespace=false;
                if(level>=2) {
                    String first=unit.source.relativize(path).getName(version?2:0).toString();
                    namespace=first.equals("data") || first.equals("datapacks") || first.equals("dimensions");
                }
                if(!saved && !namespace){skipped++;return;}
            }
            if(version && depth==1) {
                // A version directory is not a bag of launcher code. Only take the game pair,
                // explicitly selected worlds, and explicitly selected game extras.
                String id=key(unit.source);
                boolean game=name.equals(id+".json") || name.equals(id+".jar");
                if(!game && !(enabled(WORLDS) && "saves".equals(name))
                        && !(enabled(EXTRAS) && ADDONS.contains(name))) {skipped++;return;}
            }
            Entry e=new Entry(path,attrs(path));
            unit.entries.add(e);
            if (e.directory) {
                try (DirectoryStream<Path> stream=Files.newDirectoryStream(path)) {
                    for (Path child:stream) {
                        boolean inWorld=world || (version && depth==1 && name.equals("saves"));
                        collect(unit,child,depth+1,version,inWorld);
                    }
                }
            } else {
                files++;bytes=Math.addExact(bytes,e.length);
            }
        }
        // Merge shared content-addressed caches only at missing leaves/subtrees.
        private void cache(Path src,Path dst,int depth) throws IOException {
            visit();
            if (depth>MAX_DEPTH) throw new IOException("Nesting limit");
            if (!Files.exists(src,NOFOLLOW)) return;
            if (omit(key(src))) {skipped++;return;}
            BasicFileAttributes a=attrs(src);
            checkTarget(destination,dst);
            if (!Files.exists(dst,NOFOLLOW)) {add(src,dst,false);return;}
            if (!a.isDirectory() || !attrs(dst).isDirectory()) {skipped++;return;}
            try(DirectoryStream<Path> children=Files.newDirectoryStream(src)) {
                for(Path c:children) cache(c,dst.resolve(c.getFileName()),depth+1);
            }
        }
        private void worlds(Path root,Path out,String suffix) throws IOException {
            if (!enabled(WORLDS)) return;
            Path saves=root.resolve("saves");
            if (!Files.exists(saves,NOFOLLOW) || !attrs(saves).isDirectory()) return;
            try(DirectoryStream<Path> children=Files.newDirectoryStream(saves)) {
                for(Path w:children){
                    if (omit(key(w),true)) {skipped++;continue;}
                    boolean dir=attrs(w).isDirectory();
                    if (!dir && !key(w).endsWith(".mclevel")) {skipped++;continue;}
                    String name=w.getFileName().toString();
                    if (!suffix.isEmpty()) name=dir?name+suffix:name.substring(0,name.length()-8)+suffix+".mclevel";
                    int prev=count();add(w,out.resolve("saves").resolve(name),false,true);
                    if (count()>prev && !suffix.isEmpty()) relocated++;
                }
            }
        }
        private void extras(Path root, Path out) throws IOException {
            if (!enabled(EXTRAS)) return;
            for (String name:ADDONS) {
                Path p=root.resolve(name);
                if (!Files.exists(p,NOFOLLOW)) continue;
                if (!attrs(p).isDirectory()) {add(p,out.resolve(name),false);continue;}
                try(DirectoryStream<Path> children=Files.newDirectoryStream(p)) {
                    for (Path f:children)add(f,out.resolve(name).resolve(f.getFileName()),false);
                }
            }
        }
    }

    private static String key(Path p){return p.getFileName().toString().toLowerCase(Locale.ROOT);}
    private static boolean omit(String s) {return omit(s,false);}
    private static boolean omit(String s,boolean world) {
        // A world can itself be called "Control", and data packs may have a namespace
        // such as "config". These directories are world content, not launcher code.
        if(world) {
            if (s.equals("control") || s.equals("config") || s.equals("cache") || s.equals("debug")
                    || s.equals("backups") || s.equals("renderers") || s.equals("keymaps")
                    || s.equals("controllers"))return false;
            if (s.endsWith(".jar") || s.endsWith(".so") || s.endsWith(".apk") || s.endsWith(".dex")
                    || s.endsWith(".dll") || s.endsWith(".exe"))return true;
        }
        if (s.equals("control") || s.equals("controllers") || s.equals("keymaps") || s.equals("renderers")
                || s.equals("inputbridge") || s.equals("qclce") || s.equals("qcl-ce")
                || s.startsWith("touchinjector") || s.startsWith("qclce-") || s.startsWith("qcl-ce-")
                || s.equals("libpojavexec.so") || s.equals("libgl4es.so") || s.equals("libmobileglues.so"))return true;
        return s.startsWith(".") || s.contains("/") || s.contains("\\") || PRIVATE.contains(s)
                || s.endsWith(".part") || s.endsWith(".tmp") || s.endsWith(".lock")
                || s.endsWith(".jks") || s.endsWith(".keystore") || s.endsWith(".pem")
                || s.endsWith(".key") || s.endsWith(".p12") || s.endsWith(".token");
    }
    private static BasicFileAttributes attrs(Path p) throws IOException {
        BasicFileAttributes a=Files.readAttributes(p,BasicFileAttributes.class,NOFOLLOW);
        if (a.isSymbolicLink() || a.isOther() || !(a.isDirectory()||a.isRegularFile()))
            throw new IOException("Unsupported entry: "+p.getFileName());
        return a;
    }
    private static Path folder(File f) throws IOException {
        Path p=f.toPath().toAbsolutePath().normalize();
        if (!attrs(p).isDirectory()) throw new IOException("Not a directory");
        return p.toRealPath();
    }
    private static void disjoint(Path a,Path b) throws IOException {
        if (a.startsWith(b) || b.startsWith(a) || Files.isSameFile(a,b))
            throw new IOException("Overlapping folders");
    }
    private static void checkTarget(Path root,Path target) throws IOException {
        if (root.equals(target) || !target.normalize().equals(target) || !target.startsWith(root))
            throw new IOException("Invalid target");
        Path p=root;
        for (Path child:root.relativize(target)) {
            p=p.resolve(child);
            if (!Files.exists(p,NOFOLLOW)) break;
            BasicFileAttributes a=attrs(p);
            if (!p.toRealPath().startsWith(root) || (!p.equals(target) && !a.isDirectory()))
                throw new IOException("Invalid destination parent");
        }
    }
    public static Plan scan(File source,File destination,int mask) throws IOException {
        Path from=folder(source),to=folder(destination);disjoint(from,to);
        Plan plan=new Plan(from,to,mask);
        plan.worlds(from,to,"");plan.extras(from,to);
        if (plan.enabled(GAME)) {
            for (String name:Arrays.asList("assets","libraries"))
                plan.cache(from.resolve(name),to.resolve(name),0);
        }
        Path versions=from.resolve("versions");
        if (Files.exists(versions,NOFOLLOW) && attrs(versions).isDirectory()) {
            try(DirectoryStream<Path> dirs=Files.newDirectoryStream(versions)) {
                for(Path v:dirs) {
                    plan.visit();
                    if (omit(key(v)) || !attrs(v).isDirectory()) {plan.skipped++;continue;}
                    String id=v.getFileName().toString();
                    Path target=to.resolve("versions").resolve(id);
                    checkTarget(to,target);
                    boolean exists=Files.exists(target,NOFOLLOW);
                    boolean valid=Files.isRegularFile(v.resolve(id+".json"),NOFOLLOW)
                            && Files.isRegularFile(v.resolve(id+".jar"),NOFOLLOW);
                    if (plan.enabled(GAME) && !exists && valid) {
                        plan.add(v,target,true);
                    } else {
                        if (plan.enabled(GAME)) plan.skipped++;
                        boolean installed=exists && Files.isRegularFile(target.resolve(id+".json"),NOFOLLOW);
                        plan.worlds(v,installed?target:to,installed?"":" ("+id+")");
                        if (installed) plan.extras(v,target);
                    }
                }
            }
        }
        return plan;
    }
    /** Snapshot/restore is also copy-to-new; never replace an existing world. */
    public static Plan snapshot(File source,File destination,String name) throws IOException {
        Path from=folder(source),to=folder(destination);disjoint(from,to);
        if (name==null || name.trim().isEmpty() || omit(name.toLowerCase(Locale.ROOT),true) || name.indexOf(':')!=-1)
            throw new IOException("Invalid snapshot name");
        Plan p=new Plan(from,to,WORLDS);
        p.add(from,to.resolve(name),false,true);
        return p;
    }

    private static MessageDigest digest(){
        try{return MessageDigest.getInstance("SHA-256");}
        catch(Exception impossible){throw new AssertionError(impossible);}
    }
    private static void guard(Progress progress,int done) throws Cancelled {
        if (Thread.currentThread().isInterrupted() || progress.cancelled()) throw new Cancelled(done);
    }
    private static void cleanup(Path dir) throws IOException {
        if (!Files.exists(dir,NOFOLLOW))return;
        // Only the temporary subtree created by this invocation is ever cleaned.
        Files.walkFileTree(dir,new SimpleFileVisitor<Path>(){
            @Override public FileVisitResult visitFile(Path p,BasicFileAttributes a) throws IOException {
                Files.delete(p);return FileVisitResult.CONTINUE;
            }
            @Override public FileVisitResult postVisitDirectory(Path p,IOException e) throws IOException {
                if(e!=null)throw e;Files.delete(p);return FileVisitResult.CONTINUE;
            }
        });
    }
    public static synchronized void execute(Plan p,Progress progress) throws IOException {
        if (p.started) throw new IllegalStateException("Rescan before retrying");
        p.started=true;
        if (p.units.isEmpty())return;
        guard(progress,0);
        if (!p.enoughSpace())throw new IOException("Not enough free space");
        if (!folder(p.destination.toFile()).equals(p.destination) || !folder(p.source.toFile()).equals(p.source))
            throw new IOException("Root changed");
        byte[] buffer=new byte[128*1024];long total=0;
        for(Unit unit:p.units){
            guard(progress,p.published);
            checkTarget(p.destination,unit.target);
            if (Files.exists(unit.target,NOFOLLOW)) {p.skipped++;continue;}
            Path parent=unit.target.getParent();
            Files.createDirectories(parent);
            checkTarget(p.destination,unit.target);
            Path tmp=Files.createTempDirectory(parent,".q2-copy-");
            try {
                Path ready=tmp.resolve("data");
                for (Entry e:unit.entries) {
                    guard(progress,p.published);
                    e.verify();
                    Path dest=ready.resolve(unit.source.relativize(e.path));
                    if (e.directory) {Files.createDirectory(dest);continue;}
                    if (!e.path.toRealPath().startsWith(p.source)) throw new Changed(e.path);
                    MessageDigest a=digest(),b=digest();long length=0;
                    try(InputStream in=Files.newInputStream(e.path);
                            OutputStream out=Files.newOutputStream(dest,StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE)){
                        int r;
                        while ((r=in.read(buffer))!=-1) {
                            guard(progress,p.published);
                            length+=r;
                            if (length>e.length) throw new Changed(e.path);
                            out.write(buffer,0,r);a.update(buffer,0,r);total+=r;
                            progress.update(total,p.bytes,p.published);
                        }
                    }
                    if (length!=e.length) throw new Changed(e.path);
                    try(InputStream verify=Files.newInputStream(dest)){
                        int r;while ((r=verify.read(buffer))!=-1){
                            guard(progress,p.published);b.update(buffer,0,r);
                        }
                    }
                    if(!MessageDigest.isEqual(a.digest(),b.digest()))throw new IOException("Copy verification failed");
                    dest.toFile().setLastModified(e.modified);
                }
                for (Entry e:unit.entries) e.verify();
                guard(progress,p.published);
                checkTarget(p.destination,unit.target);
                // Same filesystem; deliberately omit REPLACE_EXISTING and ATOMIC_MOVE (which can replace targets).
                try { Files.move(ready,unit.target); p.published++; }
                catch (FileAlreadyExistsException conflict) {p.skipped++;}
            } finally {cleanup(tmp);}
        }
        progress.update(p.bytes,p.bytes,p.published);
    }
}
