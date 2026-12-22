"""Measure the entire candidate JVM high-water working set on Windows."""
import ctypes as c
import ctypes.wintypes as w
import subprocess
import sys
import time
import json

class Counters(c.Structure):
    _fields_=[('cb',w.DWORD),('faults',w.DWORD),('peak',c.c_size_t),('working',c.c_size_t),
              ('other',c.c_size_t*6)]

def run():
    stats=c.WinDLL('psapi',use_last_error=True).GetProcessMemoryInfo
    stats.argtypes=[w.HANDLE,c.POINTER(Counters),w.DWORD]
    stats.restype=w.BOOL
    high=0
    samples=0
    t=time.perf_counter()
    with subprocess.Popen(sys.argv[1:]) as child:
        while child.poll() is None:
            p=Counters()
            p.cb=c.sizeof(p)
            if stats(int(child._handle),c.byref(p),p.cb):
                high=max(high,p.peak)
                samples+=1
            elif child.poll() is None:
                raise c.WinError(c.get_last_error())
            time.sleep(.005)
        rc=child.wait()
    print(json.dumps(dict(exit=rc,seconds=time.perf_counter()-t,peakWorkingSetBytes=high,
                          successfulSamples=samples,intervalSeconds=.005)),flush=True)
    assert high>0 and samples>0
    sys.exit(rc)

if __name__=='__main__':
    run()
