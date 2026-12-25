# Reads the newest crash report of the emulator without any extra package: where it stopped, and which
# libraries were on the stack.
import bisect, glob, os, struct, subprocess, sys

files = [f for base in ('/tmp/android-*', '/tmp') for f in glob.glob(base + '/**/*.dmp', recursive=True)]
if not files:
    print('no crash report', glob.glob('/tmp/android-*/*')[:20])
    sys.exit()
path = max(set(files), key=os.path.getmtime)
data = open(path, 'rb').read()
print(path, len(data))
u32 = lambda at: struct.unpack_from('<I', data, at)[0]
u64 = lambda at: struct.unpack_from('<Q', data, at)[0]
streams = {}
for i in range(u32(8)):
    kind, size, rva = struct.unpack_from('<III', data, u32(12) + 12 * i)
    streams.setdefault(kind, (rva, size))

modules = []
rva = streams[4][0]
for i in range(u32(rva)):
    at = rva + 4 + 108 * i
    name_at = u32(at + 20)
    name = data[name_at + 4:name_at + 4 + u32(name_at)].decode('utf-16-le')
    modules.append((u64(at), u32(at + 8), name))
modules.sort()
starts = [m[0] for m in modules]
symbols = {}

def names(path):
    if path not in symbols:
        found = []
        try:
            for line in subprocess.run(['nm', '-D', '--defined-only', '-C', path], capture_output=True, text=True).stdout.splitlines():
                part = line.split(None, 2)
                if len(part) == 3:
                    found.append((int(part[0], 16), part[2]))
        except Exception:
            pass
        symbols[path] = sorted(found)
    return symbols[path]

def where(address):
    i = bisect.bisect_right(starts, address) - 1
    if i < 0 or address >= modules[i][0] + modules[i][1]:
        return None
    base, size, path = modules[i]
    offset = address - base
    known = names(path)
    k = bisect.bisect_right([n[0] for n in known], offset) - 1
    near = ' %s+%x' % (known[k][1][:70], offset - known[k][0]) if k >= 0 else ''
    return '%s+%x%s' % (os.path.basename(path), offset, near)

at = streams[6][0]
thread = u32(at)
code, flags = u32(at + 8), u32(at + 12)
address = u64(at + 24)
context = u32(at + 8 + 152 + 4)
rip, rsp = u64(context + 0xF8), u64(context + 0x98)
print('signal %d address %x rip %x %s' % (code, address, rip, where(rip)))
rva = streams[3][0]
for i in range(u32(rva)):
    t = rva + 4 + 48 * i
    if u32(t) != thread:
        continue
    start, size, memory = u64(t + 24), u32(t + 32), u32(t + 36)
    shown = 0
    for a in range(max(rsp, start), start + size - 8, 8):
        spot = where(u64(memory + a - start))
        if spot and '.so' in spot or spot and 'qemu' in spot:
            print(spot)
            shown += 1
            if shown == 34:
                break
