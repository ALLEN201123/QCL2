"""Verify that QCL 2 still uses the QCL 1.7.6 game input/render stack. No external modules required."""
from pathlib import Path
import hashlib, json, sys, zipfile, re

ROOT=Path(__file__).resolve().parents[1]
LOCK=Path(__file__).with_name('input-1.7.6.json')
def digest(data):return hashlib.sha256(data).hexdigest()
def require(condition,label):
    if not condition:raise SystemExit('Unexpected input/render change: '+label)
def sources(lock):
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
    print('PASS 1.7.6 mouse / controls / rendering:',len(lock['source']),
          'identical source files +',len(lock['path_only']),'path/brand-only adapters')
def package(lock,apk):
    with zipfile.ZipFile(apk) as z:
        actual={n for n in z.namelist() if n.startswith('lib/') and n.endswith('.so')}
        abis={n.split('/')[1] for n in actual}
        require(bool(abis) and abis<=set(lock['abis']),str(apk))
        require(len(abis) in (1,4),'ABI set')
        tags={'armeabi-v7a':'arm','arm64-v8a':'arm64','x86':'x86','x86_64':'x86_64'}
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
    lock=json.loads(LOCK.read_text(encoding='utf8'))
    sources(lock)
    for apk in sys.argv[1:]:package(lock,apk)
