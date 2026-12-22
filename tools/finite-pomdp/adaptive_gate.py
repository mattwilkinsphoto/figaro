"""A1 audit. Reuse the sealed R1.1 scorer without editing its source."""
import sys,hashlib
from pathlib import Path
from statistics import median
from panel import write,encode,digest
from recheck import prepare,score,sha,read

here=Path(__file__).resolve().parent
def log(d,tag):
    a=read(d/(tag+'.log'))
    assert a['exit']==0,tag
    return a

def pin(old,prev,ref,d):
    prepare('verify',old,prev,ref)
    assert sha(ref/'bounded.jar')=='9cc7163f344561f8648fc6bf3578e19d79cce49c90bc870f5d229b2bec622f00'
    assert sha(d/'adaptive.jar')=='f5e97a2be1f88720e05155eec15c55da8b8a3732ba4179514aafdccf78c401c6'
    for tag in ['analysis','compileFilter','primitives','compile','graph','external','generate']:
        log(d,tag)
    return dict(source={k:digest(here/k) for k in ['Filtered.scala','FilterCheck.scala','adaptive_controls.py',
        'adaptive_build.py','adaptive_gate.py','../../docs/POMDP_ADAPTIVE_PROTOCOL.md']},
        jars={k:sha(d/k) for k in ['adaptive.jar','QualifyBeliefs.scala','Adaptive.scala']},
        evidence={k:sha(ref/'final'/k) for k in ['candidate.txt','models.json','groups.json','panel.txt',
          'result.json','fresh.json','seal.json','adverse.txt','reject-out.txt']},stage1=sha(d/'pairs.txt'))

def trace(path):
    parts=path.read_text().splitlines()
    assert not any(s.startswith('F ') for s in parts)
    data='\n'.join(' '.join(s.split()[:12]+s.split()[17:]) if s.startswith('C ') else s for s in parts)
    return hashlib.sha256(data.encode()).hexdigest()

def times(p):
    return {s.split()[1]:[int(v)/1000 for v in s.split()[12:17]]
        for s in p.read_text().splitlines() if s.startswith('C ')}

def compare(ref,d,out,tags,groups):
    models=read(out/'models.json')
    stamp=trace(out/'candidate.txt')
    if out.name=='retained':
        assert stamp==trace(ref/'final/candidate.txt')
    counts=log(d,out.name+'Counts')['stderr'].splitlines()
    assert len(counts)==2*len(models) and all(x.startswith('COUNT ') for x in counts)
    assert trace(out/'counts.txt')==stamp
    raw=[list(map(int,x.split()[1:])) for x in counts]
    bykey={k:[raw[2*i],raw[2*i+1]] for i,k in enumerate(times(out/'counts.txt'))}
    runs=[]
    for tag in tags:
        p=out/(tag+'.txt')
        assert trace(p)==stamp,tag
        t=times(p)
        assert set(t)==models.keys()
        import json
        info=json.loads(log(d,out.name+tag)['stdout'])
        runs.append(dict(name=tag,wall=info['seconds'],peak=info['peakWorkingSetBytes']/2**20,
            time={g:[median(t[k][i] for k in ids) for i in range(5)] for g,ids in groups.items()}))
    costs={}
    for g,ids in groups.items():
        operations=[sum(bykey[k][0][i] for k in ids) for i in range(4)]
        assert sum(operations)>0
        costs[g]=dict(operations=operations,fullyFast=sum(bykey[k][0][1]+bykey[k][0][3]==0 for k in ids))
        for arm in ['exact','candidate']:
            a=[r for r in runs if r['name'].startswith(arm)]
            costs[g][arm]=dict(solve=median(r['time'][g][3] for r in a),fixed=median(r['time'][g][4] for r in a))
        print(g,costs[g])
    assert min(costs['all']['operations'])>0
    process={arm:{k:median(r[k] for r in runs if r['name'].startswith(arm)) for k in ['wall','peak']}
        for arm in ['exact','candidate']}
    print('Process',process)
    write(out/'cost.json',encode(dict(trace=stamp,groups=costs,process=process,runs=runs,counts=bykey)))

def passed(old,prev,ref,d):
    assert pin(old,prev,ref,d)==read(d/'pin.json')
    log(d,'qualify')
    r=read(d/'retained/result.json')
    assert not r['failures'] and r['decision']=='API REVIEW ONLY' and len(r['results'])==272
    assert read(d/'retained/cost.json')['trace']==trace(ref/'final/candidate.txt')
    return {p:sha(d/p) for p in ('pin.json','retained/result.json','retained/cost.json')}

def run(mode,old,prev,ref,d):
    out=d/'retained'
    if mode=='pin':
        data=pin(old,prev,ref,d)
        write(d/'pin.json',encode(data))
        print('Locked',sha(d/'pin.json'))
        return
    assert pin(old,prev,ref,d)==read(d/'pin.json')
    if mode=='stage':
        for name in ['models.json','groups.json','panel.txt','fresh.json','reference_errors.json']:
            write(out/name,(ref/'final'/name).read_text().rstrip())
            assert sha(out/name)==sha(ref/'final'/name)
    elif mode=='qualify':
        score(old,prev,ref,out)
        assert len(read(out/'result.json')['results'])==272
        compare(ref,d,out,['exact','candidate','candidate2','exact2','exact3','candidate3'],
            {'all':list(read(out/'models.json')),'original150':list(read(prev/'models.json'))})
    else:
        assert mode=='validate'
        print(passed(old,prev,ref,d))

if __name__=='__main__':
    run(sys.argv[1],*map(Path,sys.argv[2:]))
