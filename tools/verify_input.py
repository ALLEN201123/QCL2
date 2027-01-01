"""Verify that QCL 2 still uses the QCL 1.7.6 game input/render stack. No external modules required."""
from pathlib import Path
import hashlib, json, sys, zipfile, re
sys.path.insert(0,str(Path(__file__).resolve().parent))
import verify_runtime

ROOT=Path(__file__).resolve().parents[1]
LOCK=Path(__file__).with_name('input-1.7.6.json')
def digest(data):return hashlib.sha256(data).hexdigest()
def require(condition,label):
    if not condition:raise SystemExit('Unexpected input/render change: '+label)

# Preserve the original release reference, then require only the reviewed deltas.
# No wildcard exceptions, no automatic re-locking of changed files.
SOURCE_CHANGES = {
    'PojavLauncher/src/main/jniLibs/x86/libunpack200.so': (
        '9659699a3cd940f2111046713ec28f412b98f4e92cdb828e5023971fc800f532', verify_runtime.PIE_SHA),
    'QCL/src/main/java/com/qcl/launcher/control/MKManager.java': (
        '5bfea20a7319bac35f400d200849ca610d41fb97cd6681622ff4be9f55b65127',
        'd01f55904b864a68f9801df9350ada54ddcb000d037eb60e5886b28306349842'),
    'QCL/src/main/java/com/qcl/launcher/control/view/TouchCharInput.java': (
        '29ad53d7ad72919621a3424044d136fccfd84ca04a23153dab44836e0f213259',
        '04fdb895b5e337320c13f9cf6746c39921c22f90a5c95051d878fe83daaca933')
}

def load_pins():
    raw = LOCK.read_bytes()
    require(digest(raw)=='51c0d9e5145ed4ef842879a4e9e964de48a73dd08a06172cc9f1084230562387',LOCK.name)
    lock = json.loads(raw)
    for name,(old,new) in SOURCE_CHANGES.items():
        require(lock['source'][name]==old,name)
        lock['source'][name] = new
    name = 'lib/x86/libunpack200.so'
    old,new = SOURCE_CHANGES['PojavLauncher/src/main/jniLibs/x86/libunpack200.so']
    require(lock['apk'][name]==old,name)
    lock['apk'][name] = new
    return lock

def sources(lock):
    verify_runtime.sources(ROOT)
    for name,expected in lock['source'].items():
        f=ROOT/name
        require(f.resolve()==f and f.is_file() and digest(f.read_bytes())==expected,name)
    for name in lock['sealed']:
        d=ROOT/name
        exact={f.relative_to(ROOT).as_posix() for f in d.rglob('*') if f.is_file()}
        require(exact=={n for n in lock['source'] if n.startswith(name)},name)
    for name,(original,changes) in lock['path_only'].items():
        s=(ROOT/name).read_bytes()
        for before,after,count in changes:
            require(s.count(after.encode())==count,name)
            s=s.replace(after.encode(),before.encode())
        require(digest(s)==original,name)
    print('PASS 1.7.6 + pinned Android N changes (3 sources, 1 x86 tool):',len(lock['source']),
          'verified source files +',len(lock['path_only']),'path/brand-only adapters')
def package(lock,apk):
    with zipfile.ZipFile(apk) as z:
        actual={n for n in z.namelist() if n.startswith('lib/') and n.endswith('.so')}
        abis={n.split('/')[1] for n in actual}
        require(bool(abis) and abis<=set(lock['abis']),str(apk))
        require(len(abis) in (1,4),'ABI set')
        tags={'armeabi-v7a':'arm','arm64-v8a':'arm64','x86':'x86','x86_64':'x86_64'}
        verify_runtime.package(z,abis)
        expected={n for n in lock['apk'] if n.startswith('lib/') and n.split('/')[1] in abis}
        require(actual==expected,str(apk))
        def applies(name):
            if name.startswith('lib/'):return name in expected
            match=re.match('assets/app_runtime/java/jre[0-9]+/bin-([a-z0-9_]+)[.]tar[.]xz$',name)
            if match:return match[1] in {tags[a] for a in abis}
            match=re.match('assets/app_runtime/lwjgl(?:333/(?:natives|jna)|341/natives)/([^/]+)/',name)
            return match is None or match[1] in abis
        names={n for n in lock['apk'] if applies(n)}
        actual_names={n for n in z.namelist() if n.startswith(('lib/','assets/app_runtime/', 'assets/control/', 'assets/plugin/touch/'))}
        require(actual_names==names,'files: '+str(sorted(actual_names^names)[:4]))
        for name in sorted(names):
            require(digest(z.read(name))==lock['apk'][name],name)
        print('PASS',Path(apk).name,':',len(actual),'native libraries,',
            len(names)-len(actual),'runtime/control assets match 1.7.6')
if __name__=='__main__':
    lock=load_pins()
    sources(lock)
    for apk in sys.argv[1:]:package(lock,apk)
