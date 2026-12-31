"""CPU-only GL_C3F_V3F adapter test for the eight locked Android ELF files.

The ELF export runs in Unicorn; isolate the GLES state toggles and read the
pointer setters or their inlined VAO stores. Not a GPU or driver test.
Requires pyelftools 0.33 and unicorn 2.1.4; no internet access at runtime.
"""
import io
import struct
from elftools.elf.elffile import ELFFile
import unicorn as uc
from unicorn import arm64_const as a64, arm_const as a32, x86_const as xx

if not __debug__:
    raise RuntimeError("Run renderer probes without -O")

def trace(raw,abi,fmt=0x2a24,stride=0):
    elf=ELFFile(io.BytesIO(raw));sym=elf.get_section_by_name('.dynsym')
    start=0x1000000;heap=0x3400000;stack=0x4010000;stop=0x5100000
    func=sym.get_symbol_by_name('glInterleavedArrays')[0]
    addr=start+func['st_value']
    arch,mode,reg,params={
       'arm64-v8a':(uc.UC_ARCH_ARM64,uc.UC_MODE_ARM,[a64.UC_ARM64_REG_SP,a64.UC_ARM64_REG_PC,a64.UC_ARM64_REG_LR],
        [a64.UC_ARM64_REG_X0,a64.UC_ARM64_REG_X1,a64.UC_ARM64_REG_X2,a64.UC_ARM64_REG_X3]),
       'armeabi-v7a':(uc.UC_ARCH_ARM,uc.UC_MODE_THUMB if addr&1 else uc.UC_MODE_ARM,[a32.UC_ARM_REG_SP,a32.UC_ARM_REG_PC,a32.UC_ARM_REG_LR],
        [a32.UC_ARM_REG_R0,a32.UC_ARM_REG_R1,a32.UC_ARM_REG_R2,a32.UC_ARM_REG_R3]),
       'x86_64':(uc.UC_ARCH_X86,uc.UC_MODE_64,[xx.UC_X86_REG_RSP,xx.UC_X86_REG_RIP,None],
        [xx.UC_X86_REG_RDI,xx.UC_X86_REG_RSI,xx.UC_X86_REG_RDX,xx.UC_X86_REG_RCX]),
       'x86':(uc.UC_ARCH_X86,uc.UC_MODE_32,[xx.UC_X86_REG_ESP,xx.UC_X86_REG_EIP,None],[])
    }[abi]
    cpu=uc.Uc(arch,mode)
    size=elf.elfclass//8
    word='<Q'if size==8 else'<I'
    sp,pc,lr=reg
    # A zero-initialized scratch GL state and no bound buffers. All reads/writes live only inside the emulator.
    cpu.mem_map(0,0x10000,uc.UC_PROT_READ|uc.UC_PROT_WRITE)
    cpu.mem_map(0x4000000,0x20000,uc.UC_PROT_READ|uc.UC_PROT_WRITE)
    cpu.mem_map(stop,0x1000)
    cpu.mem_map(start,0x900000)
    for s in elf.iter_segments():
        if s['p_type']=='PT_LOAD':
            assert s['p_vaddr']+s['p_memsz']<0x900000
            cpu.mem_write(start+s['p_vaddr'],s.data())
    # The 32-bit REL and some RELR images contain link-time .bss addresses for
    # the global state slot. Mirror only those zero-filled, non-code pages.
    bss=elf.get_section_by_name('.bss')
    lo=bss['sh_addr']&~4095
    hi=(bss['sh_addr']+bss['sh_size']+4095)&~4095
    assert 0x10000<=lo<hi<start
    cpu.mem_map(lo,hi-lo,uc.UC_PROT_READ|uc.UC_PROT_WRITE)
    args=(fmt,stride,heap)
    if not lr:
        stack-=size
        cpu.mem_write(stack,struct.pack(word,stop))
    else:cpu.reg_write(lr,stop|(addr&1))
    if not params:cpu.mem_write(stack+4,struct.pack('<III',*args))
    for r,v in zip(params,args):cpu.reg_write(r,v)
    cpu.reg_write(sp,stack)
    if abi=='armeabi-v7a':
        cpu.reg_write(a32.UC_ARM_REG_C1_C0_2,0xf<<20)
        cpu.reg_write(a32.UC_ARM_REG_FPEXC,1<<30)
    if abi.startswith('x86'):
        cpu.reg_write(xx.UC_X86_REG_CR4,cpu.reg_read(xx.UC_X86_REG_CR4)|0x600)
    def get(i):
        if params:return cpu.reg_read(params[i])&0xffffffff
        return struct.unpack('<I',cpu.mem_read(cpu.reg_read(sp)+4+4*i,4))[0]
    def ret():
        if lr:cpu.reg_write(pc,cpu.reg_read(lr))
        else:
            v=cpu.reg_read(sp)
            cpu.reg_write(sp,v+size)
            cpu.reg_write(pc,struct.unpack(word,cpu.mem_read(v,size))[0])
    enabled=[];attempts=[];writes=set();direct={}
    names={start+(v['st_value']&~int(abi=='armeabi-v7a')):v.name for name in ('glVertexPointer','glColorPointer','glTexCoordPointer','glEnableClientState') for v in sym.get_symbol_by_name(name)or[]}
    def watch(u,x,n,_):
        if (addr&~1)<=x<(addr&~1)+func['st_size']:return
        v=get(0)
        if abi=='x86' and names.get(x)!='glEnableClientState':
            # New NG uses an internal fastcall here, unlike the public cdecl export.
            v=cpu.reg_read(xx.UC_X86_REG_ECX) if cpu.reg_read(xx.UC_X86_REG_EDX)==1 else 0
        if v in (0x8074,0x8076,0x8078) and v not in enabled:
            enabled.append(v);ret();return
        if names.get(x)in ('glVertexPointer','glColorPointer','glTexCoordPointer'):
            direct[names[x]]=[get(k)for k in range(4)]
            ret();return
        if len(attempts)<10:attempts.append((hex(x-start),hex(get(0))))
    def note(u,access,loc,n,val,_):
        if not 0x4000000<=loc<0x4020000:writes.add(loc)
    faults=[]
    def invalid(_cpu,access,loc,n,val,_):
        faults.append((access,hex(loc),n))
        return False
    cpu.hook_add(uc.UC_HOOK_MEM_INVALID,invalid)
    cpu.hook_add(uc.UC_HOOK_CODE,watch)
    cpu.hook_add(uc.UC_HOOK_MEM_WRITE,note)
    try:
        cpu.emu_start(addr,stop,timeout=1000000,count=8000)
    except Exception as e:
        raise RuntimeError((abi,'PC',hex(cpu.reg_read(pc)-start),enabled,attempts,faults,str(e)))from e
    assert cpu.reg_read(pc)==stop,(abi,attempts)
    # gl4es inlines one or both writers depending on the compiler. Record actual VAO fields, not constants.
    for loc in sorted(writes):
        if loc&3:continue
        b=cpu.mem_read(loc,24)
        num,ty,step=struct.unpack_from('<III',b)
        if ty!=0x1406 or num not in (2,3,4):continue
        p=struct.unpack_from(word,b,16 if size==8 else 12)[0]
        if not heap<=p<=heap+48:continue
        tag='glVertexPointer' if p!=heap or fmt==0x2a21 else 'glColorPointer'
        direct[tag]=[num,ty,step,p]
    if not 'glVertexPointer'in direct:
        details=[(hex(loc),bytes(cpu.mem_read(loc,20)).hex())for loc in sorted(writes)if loc%4==0][:14]
        raise AssertionError((abi,'missing vertex',enabled,attempts,direct,details))
    for item in direct.values():item[3]-=heap
    return dict(enabled=enabled,fields=direct)

def check(raw, abi):
    """Check implicit and explicit strides plus a plain-vertex control."""
    for fmt, stride, expected in ((0x2a24, 0, 24), (0x2a24, 40, 40), (0x2a21, 0, 12)):
        actual = trace(raw, abi, fmt, stride)
        color = fmt == 0x2a24
        fields = {'glVertexPointer': [3, 0x1406, expected, 12 if color else 0]}
        if color:
            fields['glColorPointer'] = [3, 0x1406, expected, 0]
        enabled = [0x8076, 0x8074] if color else [0x8074]
        if actual != {'enabled': enabled, 'fields': fields}:
            raise ValueError((abi, hex(fmt), stride, actual))

if __name__ == '__main__':
    import sys
    from pathlib import Path
    sys.path.insert(0, str(Path(__file__).resolve().parent))
    from verify_gl4es import main
    main(['--execute'])
