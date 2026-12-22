"""Locked S1 routing, retained qualification and cost decision."""
from selection_study import (validate,stage1,log,read,sha,digest,write,encode,src,matched,
    sealed,measurements,trace,records,F,Path,sys,grids)
from recheck import score

def lock(old,prev,ref,a,d):
    stage1('verify',old,prev,ref,a,d)
    assert sha(d/'selector.jar')=='7c6a6f7d37614c34e6e7a67bb12070b9e6892a29b8c6d4551ad34d2ee311197a'
    assert len(read(d/'matched/checked.json'))==60
    for k in ('controls','matchedScore','generate','compile'): log(d,k)
    return dict(sources={k:digest(src/k) for k in ('Selection.scala','selection_gate.py','selection_build.py',
        'MassSearch.scala','Filtered.scala','BeliefProbe.scala','QualifyBeliefs.scala','recheck.py',
        'adaptive_gate.py','confirm_check.py','repair_replay.py','qualify.py')},
        generated={k:sha(d/k) for k in ('selector.jar','Adaptive.scala','QualifyBeliefs.scala',
        'BeliefProbe.scala','stage1.json','matched/seal.json','matched/new.json','matched/checked.json','matched/cost.json')},
        prior={k:sha(a/'final'/k) for k in ['candidate.txt','models.json','fresh.json','seal.json']})

def route(m):
    def level(v):
        return F.from_float(float(F(v))).denominator.bit_length()-1
    vals=[level(x) for x in m['b']]
    for t in m['stages']:
        for act in t:
            vals.extend(level(x) for tag in ('T','Z') for row in act[tag] for x in row)
    b=max(vals)
    return [b,b<=48//(1+2*len(m['stages']))]

def retained(a,d):
    b,m,g=matched()
    groups=read(a/'final/groups.json')
    return b,read(a/'final/models.json')|m,dict(groups,matched=list(m),**g)

def prepare_refs(a,d,out,extra):
    answers=read(a/'final/fresh.json')|read(d/'matched/new.json')|extra
    assert len(answers)==185+len(extra)
    write(out/'fresh.json',encode(answers))
    write(out/'reference_errors.json','{}')

def assess(old,prev,ref,a,d,out):
    m=read(out/'models.json')
    g=read(out/'groups.json')
    assert sha(out/'selector1.txt')==sha(out/'candidate.txt')
    assert read(out/'fresh.json')==read(a/'final/fresh.json')|read(d/'matched/new.json')|(
      read(out/'new.json') if out.name=='final' else {})
    score(old,prev,ref,out)
    results=read(out/'result.json')
    assert not results['failures'] and results['results'].keys()==m.keys()
    stamp=trace(out/'selector1.txt')
    assert trace(out/'routes.txt')==stamp
    rows=log(d,out.name+'Routes')['stderr'].splitlines()
    routes={}
    for line in rows:
        flag,k,b,arm=line.split()
        assert flag=='ROUTE' and arm in ('true','false') and k not in routes
        routes[k]=[int(b),arm=='true']
    assert routes=={k:route(v) for k,v in m.items()}
    assert {v[1] for v in routes.values()}=={True,False}
    write(out/'routes.json',encode(routes))
    print('Verified routes',len(routes),'adaptive',sum(v[1] for v in routes.values()))
    raw=records(out/'selector1.txt')
    for p in [a/'final/candidate.txt',d/'matched/exact1.txt']+([d/'retained/selector1.txt'] if out.name=='final' else []):
        for k,(h,n) in records(p).items():
            assert raw[k][0][:10]+raw[k][0][15:]==h[:10]+h[15:] and raw[k][1]==n
    measurements(out,g,['exact','adaptive','selector'])

def decision(out):
    c=read(out/'cost.json')
    def total(g,arm):
        return c['groups'][g][arm]['workflowMs']
    def run(arm,i):
        return c['runs'][arm][i]['groups']['fresh']['workflowMs']
    ratio=total('fresh','selector')/min(total('fresh',method) for method in ('exact','adaptive'))
    penalties={k:total(k,'selector')/total(k,'exact') for k in [*grids,'all']}
    wins=sum(run('selector',i)<min(run('exact',i),run('adaptive',i)) for i in range(3))
    ok=ratio<=.90 and max(penalties.values())<=1.10 and wins>=2
    outcome=dict(freshRatio=ratio,relativeToExact=penalties,wins=wins,
                 recommendation='API REVIEW ONLY' if ok else 'PARK')
    write(out/'decision.json',encode(outcome))
    print(outcome)

def run(mode,old,prev,ref,a,d):
    data=lock(old,prev,ref,a,d)
    if mode=='pin':
        write(d/'pin.json',encode(data))
        print('Pinned',sha(d/'pin.json'))
        return
    assert data==read(d/'pin.json')
    b,m,g=retained(a,d)
    assert len(m)==396
    out=d/'retained'
    sealed(out,m,g,b,7207,mode=='open')
    if mode=='open':
        prepare_refs(a,d,out,{})
    elif mode=='score':
        assess(old,prev,ref,a,d,out)
    else:
        assert mode=='verify'

if __name__=='__main__':
    run(sys.argv[1],*map(Path,sys.argv[2:]))