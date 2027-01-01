"""Reproducible offline build. JDK 17 and NDK r27 required. Does not read or open a game JAR.
Domain targets: --text/--saves/--audio/--motion each rebuild only that domain JAR plus the payload
table without the NDK, --native rebuilds the four agent libraries, --all (default) runs the full chain."""
import argparse, hashlib, json, os, pathlib, shutil, subprocess, sys, tempfile, zipfile
from pathlib import Path
HERE=Path(__file__).resolve().parent
OUT=HERE.parents[1]/"QCL/src/main/assets/qcl2zh"
ABIS={"arm64-v8a":"aarch64","armeabi-v7a":"armv7a","x86_64":"x86_64","x86":"i686"}
JARS={"text":"bridge-text.jar","saves":"bridge-saves.jar","audio":"bridge-audio.jar","motion":"bridge-motion.jar"}
OWNER={"TextBridge":"text","Labels":"text","Ink":"text","Glyphs":"text",
       "SavesBridge":"saves","WorldPicker":"saves","WorldAccess":"saves","ClassicIndex":"saves",
       "AudioBridge":"audio","LocalAudio":"audio","HumanMotion":"motion"}
def digest(b):return hashlib.sha256(b).hexdigest()
def run(args,where):
    print('>',subprocess.list2cmdline(list(map(str,args))),flush=True)
    subprocess.run(args,cwd=where,check=True)
def pack(path,files):
    with zipfile.ZipFile(path,'w',allowZip64=False) as jar:
        for name,data in sorted(files.items()):
            item=zipfile.ZipInfo(name,(2000,1,1,0,0,0))
            item.create_system=3;item.external_attr=0o100644<<16
            jar.writestr(item,data,compress_type=zipfile.ZIP_DEFLATED,compresslevel=9)
    with zipfile.ZipFile(path) as jar:
        assert sorted(files)==jar.namelist() and jar.testzip() is None
        for n,v in files.items(): assert jar.read(n)==v
def write_or_check(path,data,check):
    if not check:
        path.parent.mkdir(exist_ok=True,parents=True)
        path.write_bytes(data)
    assert path.read_bytes()==data,path
    print(path.name,len(data),digest(data))
TARGETS=tuple(JARS)+('native',)
def pin(path):
    return '            case "'+path+'": return "'+digest((OUT/path).read_bytes())+'";'
def build(jdk,ndk,temp,check=False,host=None,domains=frozenset({'all'})):
    windows=sys.platform.startswith('win')
    platform='windows-x86_64' if windows else 'darwin-x86_64' if sys.platform=='darwin' else 'linux-x86_64'
    exe='.exe' if windows else ''
    full='all' in domains
    native=full or 'native' in domains
    selected=set(JARS) if full else set(JARS)&set(domains)
    entries=[JARS[name] for name in JARS]+[abi+'/libqcl2zh.so' for abi in ABIS]
    payload=OUT.parents[1]/'java/com/qcl/launcher/localization/Payload.java'
    # A partial build must never bless an unrelated changed binary in Payload.java.
    if not full:
        stale=[JARS[name] for name in JARS if name not in domains]
        if not native: stale+=[abi+'/libqcl2zh.so' for abi in ABIS]
        pinned=payload.read_text(encoding='ascii').splitlines()
        for path in stale:
            if not (OUT/path).is_file() or pin(path) not in pinned:
                raise SystemExit('Unselected asset missing or different from Payload.java: '+path+
                                 '. Restore the checked-in asset or rebuild with --all.')
    gcc=ndk/'toolchains/llvm/prebuilt'/platform/'bin'
    clang=gcc/('clang'+exe)
    source=HERE/'native/zh.c'
    common=['-O2','-fno-ident','-ffunction-sections','-fdata-sections','-std=c11','-Wall','-Wextra','-Werror']
    if host is not None and not native:
        raise SystemExit('The optional JNI fixture belongs to the native target.')
    if native and host is not None:
        if not windows:raise SystemExit('The optional JNI fixture target needs Windows.')
        # clang's freestanding Windows target uses only JVM function tables; no CRT.
        (temp/'stdio.h').write_bytes(b'/* The JNI headers use no stdio interfaces here. */\n')
        run([clang,'--target=x86_64-pc-windows-msvc',*common,'-ffreestanding','-fno-stack-protector',
             '-I.','-I'+str(jdk/'include'),'-I'+str(jdk/'include/win32'),'-c',source,'-o','zh.obj'],temp)
        run([gcc/'ld.lld.exe','-flavor','link','/dll','/noentry','/nodefaultlib','/timestamp:0','/out:zh.dll','zh.obj'],temp)
        write_or_check(host,(temp/'zh.dll').read_bytes(),False)
        (temp/'stdio.h').unlink()
    if native:
        # Use the JDK's portable JVMTI table with the NDK's Android-specific jni.h.
        shutil.copyfile(jdk/'include/jvmti.h',temp/'jvmti.h')
        original=source.read_bytes()
        for abi,cpu in ABIS.items():
            lib=temp/('qcl2zh-'+abi+'.so')
            run([clang,'--target='+cpu+'-linux-android'+('eabi' if cpu=='armv7a' else '')+('24' if cpu in ('armv7a','i686') else '26'),
                *common,'-I.','-fvisibility=hidden','-fPIC','-shared','-nostdlib','-fno-stack-protector',
                '-Wl,-z,max-page-size=16384,-z,relro,-z,now,-z,noexecstack,--no-undefined,--gc-sections,--build-id=sha1',
                '-Wl,-soname,libqcl2zh.so','-s',source,'-o',lib.name],temp)
            data=lib.read_bytes()
            assert data[:4]==b'\x7fELF' and b'Agent_OnLoad\0' in data
            write_or_check(OUT/abi/'libqcl2zh.so',data,check)
        assert source.read_bytes()==original
    if selected:
        classes=temp/'classes';classes.mkdir()
        # A motion-only build must not parse unrelated Java or open text data.
        java=sorted(p for p in (HERE/'java').rglob('*.java') if OWNER[p.stem] in selected)
        needed={cls for cls,domain in OWNER.items() if domain in selected}
        if {p.stem for p in java}!=needed:
            raise SystemExit('Incomplete sources for: '+', '.join(sorted(selected)))
        run([jdk/'bin'/('javac'+exe),'-J-Xmx128m','-J-XX:+UseSerialGC','-J-Dfile.encoding=UTF-8',
            '--release','8','-g:none','-proc:none','-encoding','UTF-8','-d',classes,*java],temp)
        files={p.relative_to(classes).as_posix():p.read_bytes() for p in classes.rglob('*.class')}
        assert all(n.startswith('dev/qcl2/zh/')and v[:8]==b'\xca\xfe\xba\xbe\0\0\0\x34'for n,v in files.items())
        groups={name:{} for name in selected}
        for name,data in files.items():
            groups[OWNER[name[len('dev/qcl2/zh/'):].split('$')[0].split('.')[0]]][name]=data
        assert all('dev/qcl2/zh/'+cls+'.class' in groups[OWNER[cls]] for cls in needed)
        if 'text' in selected:
            for name in ('book.tsv','glyphs.qf'):
                groups['text']['dev/qcl2/zh/'+name]=(HERE/'data'/name).read_bytes()
        for name,path in JARS.items():
            if name not in selected: continue
            packed=dict(groups[name])
            packed['META-INF/MANIFEST.MF']=b'Manifest-Version: 1.0\r\nImplementation-Title: QCL 2 '+name.encode()+b' bridge\r\nImplementation-Version: 1\r\n\r\n'
            pack(temp/path,packed)
            write_or_check(OUT/path,(temp/path).read_bytes(),check)
    lines=['package com.qcl.launcher.localization;','','// Derived from the built-in assets by tools/qcl2zh/build.py.',
        'final class Payload {','    private Payload() {}','    static String sha(String name) {','        switch(name) {']
    for path in entries:
        lines.append(pin(path))
    lines+=['            default: throw new IllegalArgumentException("Unknown QCL2 language resource");','        }','    }','}','']
    write_or_check(payload,'\n'.join(lines).encode('ascii'),check)
if __name__=='__main__':
    if not __debug__:raise SystemExit('Run Python without -O')
    ap=argparse.ArgumentParser()
    ap.add_argument('--java',default=os.environ.get('JAVA_HOME'))
    ap.add_argument('--ndk',default=os.environ.get('ANDROID_NDK_HOME') or str(Path(os.environ.get('ANDROID_HOME',''))/'ndk/27.3.13750724'))
    ap.add_argument('--check',action='store_true')
    ap.add_argument('--host',type=Path)
    ap.add_argument('--work',type=Path)
    for name in TARGETS:
        ap.add_argument('--'+name,action='store_true',
            help='Rebuild only the '+name+' domain artifacts plus the payload table; repeatable.')
    ap.add_argument('--all',action='store_true',help='Rebuild every target (default).')
    args=ap.parse_args()
    if not args.java:raise SystemExit('Specify --java or JAVA_HOME')
    domains={name for name in TARGETS if getattr(args,name)}
    if args.all or not domains:domains={'all'}
    ndk=Path(args.ndk).resolve()
    if ('all' in domains or 'native' in domains) and not ndk.is_dir():
        raise SystemExit('The native target needs the NDK; specify --ndk or ANDROID_NDK_HOME.')
    with tempfile.TemporaryDirectory(prefix='zh-',dir=args.work) as tmp:
        build(Path(args.java).resolve(),ndk,Path(tmp).resolve(),args.check,args.host,domains)
