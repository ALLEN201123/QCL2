"""Verify both prebuilt renderers and, optionally, their actual VAO writes. Never loads a host DLL."""
import argparse
import hashlib
import json
from pathlib import Path
import sys
import zipfile

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
LIBS = ('libgl4es_114.so', 'libng_gl4es.so')
ABI = {'arm': 'armeabi-v7a', 'arm64': 'arm64-v8a', 'x86': 'x86', 'x86_64': 'x86_64'}
LOCK = '51c0d9e5145ed4ef842879a4e9e964de48a73dd08a06172cc9f1084230562387'
PATCH = {
    'holy-c3f-v3f.patch': 'ad96a08620aeaab369a35860908297af506b70319a4902bbbdf298221bb1f211',
    'ng-c3f-v3f.patch': '6b17e014beed3209582a1847dbe4e5b4208126c51331d87034174dbc11686f82',
}

def require(ok, name):
    if not ok:
        raise SystemExit('GL4ES regression: ' + str(name))

def sha(raw):
    return hashlib.sha256(raw).hexdigest()

def check(label, abis, read, lock, execute):
    count = 0
    for abi in sorted(abis):
        for lib in LIBS:
            name = abi + '/' + lib
            raw = read(name)
            require(sha(raw) == lock['lib/' + name], label + ': ' + name)
            if execute:
                import vao
                vao.check(raw, abi)
            count += 1
    print('PASS GL_C3F_V3F:', label, count, 'ELF files',
          '(actual VAO: RGB3@0 + XYZ3@12, 24/40 bytes; V3F 12)' if execute else '(1.7.6 digest pins)')

def main(argv=None):
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument('--execute', action='store_true', help='Run CPU tests (pyelftools + unicorn)')
    cli.add_argument('apk', type=Path, nargs='*')
    args = cli.parse_args(argv)
    if args.execute:
        sys.path.insert(0, str(HERE))  # Windows SafePath mode omits the script directory.
    pinned = (HERE.parent / 'input-1.7.6.json').read_bytes()
    require(sha(pinned) == LOCK, 'input-1.7.6.json; review native changes before advancing pins')
    for name, expected in PATCH.items():
        require(sha((HERE / name).read_bytes().replace(b'\r\n', b'\n')) == expected, name)
    lock = json.loads(pinned)['apk']
    folder = ROOT / 'PojavLauncher/src/main/jniLibs'
    check('source', ABI.values(), lambda n: (folder / n).read_bytes(), lock, args.execute)
    for apk in args.apk:
        with zipfile.ZipFile(apk) as z:
            paths = [p for p in z.namelist() if p.startswith('lib/') and p.endswith('.so')]
            require(len(paths) == len(set(paths)), str(apk) + ': duplicate library')
            abis = {p.split('/')[1] for p in paths}
            require(abis <= set(ABI.values()) and len(abis) in (1, 4), apk.name + ': ABI set')
            tag = apk.stem.rsplit('-', 1)[-1]
            if tag in ABI or tag == 'universal':
                expected = set(ABI.values()) if tag == 'universal' else {ABI[tag]}
                require(abis == expected, apk.name + ': ABI label')
            check(apk.name, abis, lambda n: z.read('lib/' + n), lock, args.execute)

if __name__ == '__main__':
    main()
