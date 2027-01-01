"""Guard Java 8 setup: the .so is an external program, not just a loadable library."""
from pathlib import Path
import hashlib, io, struct, tarfile, sys, zipfile

ARCHIVE = 'assets/app_runtime/java/jre8/bin-x86.tar.xz'
JRE_SHA = 'c97c82178ea86d487c9398a900742c2249dd81556208c83c2e4663ff4d79329b'
PIE_SHA = '087914babfe573f625f8dbf0b9389e91aa6308820ed611159f8e9ee4b495c6e2'
MACHINES = {'x86': (1,3), 'armeabi-v7a': (1,40), 'x86_64': (2,62), 'arm64-v8a': (2,183)}

def require(ok, message):
    if not ok:
        raise ValueError('Java 8 unpacker: '+message)

def elf(abi, raw):
    kind, machine = MACHINES[abi]
    require(raw[:7] == b'\x7fELF'+bytes([kind,1,1]), abi+' invalid ELF class')
    wide = kind == 2
    hdr = struct.unpack_from('<HHIQQQIHHH' if wide else '<HHIIIIIHHH',raw,16)
    require(hdr[0:2] == (3,machine) and hdr[3] != 0, abi+' expected ET_DYN executable for this CPU')
    entry, off, size, count = hdr[3], hdr[4], hdr[8], hdr[9]
    require(size == (56 if wide else 32) and 0 < count < 1024 and off+size*count <= len(raw), abi+' program headers')
    interpreter = []
    executable = False
    for i in range(count):
        row = struct.unpack_from('<IIQQQQQQ' if wide else '<IIIIIIII',raw,off+i*size)
        if wide:
            flags, start, addr, length = row[1], row[2], row[3], row[5]
        else:
            flags, start, addr, length = row[6], row[1], row[2], row[4]
        require(start+length <= len(raw), abi+' invalid segment')
        if row[0] == 3:
            interpreter.append(raw[start:start+length].rstrip(b'\0'))
        if row[0] == 1 and flags & 1 and addr <= entry < addr+length:
            executable = True
    require(interpreter == [b'/system/bin/linker64' if wide else b'/system/bin/linker'] and executable,
            abi+' invalid program interpreter or entry point')

def check(read_tool, read_archive, abis):
    for abi in abis:
        raw = read_tool(abi)
        elf(abi,raw)
        if abi != 'x86':
            continue
        archive = read_archive()
        require(hashlib.sha256(archive).hexdigest() == JRE_SHA, 'unexpected bundled x86 JRE')
        with tarfile.open(fileobj=io.BytesIO(archive),mode='r:xz') as tar:
            entries = [m for m in tar if m.name == './bin/unpack200']
            require(len(entries) == 1 and entries[0].isfile() and entries[0].size == 188772, 'x86 donor')
            require(raw == tar.extractfile(entries[0]).read() and hashlib.sha256(raw).hexdigest() == PIE_SHA,
                    'x86 tool must exactly match bin/unpack200 in the supplied JRE')

def sources(root):
    check(lambda a: (root/'PojavLauncher/src/main/jniLibs'/a/'libunpack200.so').read_bytes(),
          lambda: (root/'QCL/src/main'/ARCHIVE).read_bytes(), MACHINES)

def package(z, abis):
    expected = {'lib/'+abi+'/libunpack200.so' for abi in abis}
    actual = [n for n in z.namelist() if n.endswith('/libunpack200.so')]
    require(abis and sorted(expected) == sorted(actual), 'missing or duplicate native tool')
    check(lambda a: z.read('lib/'+a+'/libunpack200.so'), lambda: z.read(ARCHIVE), abis)

if __name__ == '__main__':
    sources(Path(__file__).resolve().parents[1])
    for name in sys.argv[1:]:
        with zipfile.ZipFile(name) as z:
            package(z,{n.split('/')[1] for n in z.namelist() if n.startswith('lib/') and n.endswith('.so')})
    print('PASS Java 8 ELF entry, interpreter, architecture, x86 donor and APK checks:',len(sys.argv)-1)
