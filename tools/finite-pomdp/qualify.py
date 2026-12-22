"""Independent qualification of observable decisions against frozen exact references."""
from collections import Counter
from fractions import Fraction as F
import hashlib
import json
from pathlib import Path
import sys
from statistics import median

from boundaries import bounds
from controls import unpack
from freeze import verify
from panel import fixtures,encode,binary,write,digest
from tiny import replay

HERE=Path(__file__).resolve().parent
SOURCES=['BeliefProbe.scala','QualifyBeliefs.scala','panel.py','qualify.py','meter.py']
EPS=F(1,10**10)
PROB=F(1,10**12)
RARE=F(1,10**8)

def allowance(x):
    return EPS*(1+abs(x))


def check_inputs(d):
    cases=fixtures()
    assert (d/'cases.json').read_text()==encode(cases)+'\n'
    assert (d/'inputs.txt').read_text()=='\n'.join(binary(cases))+'\n'
    return cases


def hashes(d):
    return dict(sources={s:digest(HERE/s) for s in SOURCES+['manifest.json']},
                data={s:digest(d/s) for s in ['inputs.txt','cases.json']},
                jar=hashlib.sha256((d/'candidate.jar').read_bytes()).hexdigest())


def errors(transcript):
    outcomes={}
    for line in transcript.splitlines():
        if line.startswith('REFUSE '):
            _,label,kind,_=line.split(' ',3)
            assert label not in outcomes
            outcomes[label]=kind.lower()
    for kind,names in verify()['expected_errors'].items():
        for name in names:
            assert outcomes[name]==kind
    assert len(outcomes)==31, outcomes
    for label in ('nodes','cells','visits'):
        for delta in (0,1):
            assert f'PASS {label} {delta}' in transcript
    assert 'PASS tiger5' in transcript and 'PASS correction support' in transcript
    return outcomes


def records(path):
    result={}
    for line in path.read_text().splitlines():
        flag,key,*x=line.split()
        if flag=='F':
            raise AssertionError(line)
        if flag=='C':
            assert key not in result and len(x)==20,(key,x)
            nodes={}
            result[key]=(x,nodes)
        elif flag=='N':
            assert key not in nodes and x[3] in ['true','false']
            nodes[key]=(F(float(x[0])),int(x[1]),x[2],x[3]=='true',list(map(lambda v:F(float(v)),x[4:])),[])
        else:
            assert flag=='A' and int(x[0])==len(nodes[key][-1])
            nodes[key][-1].append((F(float(x[1])),list(map(lambda v:F(float(v)),x[2:]))))
    return result


def inspect(m,ref,actual):
    head,nodes=actual
    counts=Counter()
    worst=Counter()
    def gate(key,diff,limit):
        err=abs(diff)
        assert err<=limit,(key,float(err),float(limit))
        worst[key]=max(worst[key],float(err))
    def prob(x,y):
        assert 0<=x<=1+PROB and (x>0)==(y>0)
        gate('mass',x-y,PROB)
        if 0<y<RARE:
            counts['rare']+=1
            gate('rareRelative',x/y-1,RARE)
    def belief(x,y):
        gate('L1',sum(abs(u-v) for u,v in zip(x,y,strict=True)),EPS)
        gate('normalization',sum(x)-1,PROB)
        for u,v in zip(x,y,strict=True):
            prob(u,v)
    n=len(m['b'])
    H=len(m['stages'])
    shape=[[len(a['Z'][0]) for a in stage] for stage in m['stages']]
    limit=bounds(n,shape)
    assert list(map(int,head[:3]))==list(limit)
    validation=sum(n*n+n*width for stage in shape for width in stage)
    def work(key,fixed):
        t=key.count('/')
        if t==H:
            return 1,0
        _,chosen,_,_,_,acts=nodes[key]
        count=1
        visits=0
        for a,(_,masses) in enumerate(acts):
            if fixed and a!=chosen:
                continue
            visits+=sum(x>0 for row in m['stages'][t][a]['T'] for x in row)+n*shape[t][a]
            for o,v in enumerate(masses):
                if v:
                    c,u=work(key+f'/{a}.{o}',fixed)
                    count+=c
                    visits+=u
        return count,visits
    for offset in [3,6]:
        c,u=work('r',offset==6)
        actualwork=list(map(int,head[offset:offset+3]))
        assert actualwork==[c,c*n,validation+u]
        assert all(i<=j for i,j in zip(actualwork,limit))
        if offset==3:
            assert c==len(nodes)
    expected={'r'}
    posterior={'r':m['b']}
    hs={'r'+row['h']:row for row in ref['histories']}
    for h in hs.values():
        for a in h['actions']:
            for r in a['reports']:
                if F(r['mass']):
                    label='r'+r['label']
                    assert label not in expected
                    expected.add(label)
                    posterior[label]=list(map(F,r['posterior']))
    assert expected==set(nodes)
    def plan(key):
        _,chosen,_,_,_,acts=nodes[key]
        if not acts:
            return None
        return chosen,tuple(plan(key+f'/{chosen}.{o}') if w else None
                            for o,w in enumerate(acts[chosen][1]))
    for key,(value,pick,second,close,b,acts) in nodes.items():
        t=key.count('/')
        exact=posterior[key]
        belief(b,exact)
        if t==H:
            assert pick==-1 and not acts and second=='-' and not close
            target=sum(w*g for w,g in zip(exact,m['g'],strict=True))
            gate('leafValue',value-target,allowance(target))
            counts['leaves']+=1
            continue
        counts['histories']+=1
        h=hs[key]
        assert list(map(F,h['b']))==exact
        qs=[F(a['q']) for a in h['actions']]
        best=max(qs)
        scores=[a[0] for a in acts]
        assert pick==scores.index(max(scores)) and value==scores[pick]
        gate('value',value-best,allowance(best))
        if len(qs)>1:
            runner=sorted(qs)[-2]
            observed=sorted(scores)[-2]
            assert F(float(second))==observed
            assert close==(float(value)-float(observed)<=2e-10*(1+max(abs(float(value)),abs(float(observed)))))
            if best-runner>2*max(allowance(best),allowance(runner)):
                assert qs[pick]==best
                counts['clear']+=1
            else:
                counts['ties' if runner==best else 'near']+=1
        else:
            assert second=='-' and not close
            counts['single']+=1
        for (score,masses),a in zip(acts,h['actions'],strict=True):
            counts['actions']+=1
            target=F(a['q'])
            gate('Q',score-target,allowance(target))
            gate('normalization',sum(masses)-1,PROB)
            for w,r in zip(masses,a['reports'],strict=True):
                prob(w,F(r['mass']))
                counts['positiveReports' if w else 'impossible']+=1
        sub=dict(m,b=exact,stages=m['stages'][t:])
        achieved=replay(sub,plan(key))
        assert achieved<=best
        gate('regret',best-achieved,allowance(best))
        gate('certified',F(h['solution']['upper'])-achieved,allowance(best))
    opt=F(ref['v'])
    gate('root',nodes['r'][0]-opt,allowance(opt))
    achieved=replay(m,plan('r'))
    gate('fixed',F(float(head[9]))-achieved,allowance(achieved))
    assert 0<=opt-achieved<=allowance(opt)
    return dict(counts=dict(counts),maxima=dict(worst),replayed=str(achieved),openLoop=ref['open'],
                gain=str(achieved-F(ref['open'])),root=float(nodes['r'][0]),first=nodes['r'][1],
                preflight=limit,actual=list(map(int,head[3:6])),fixed=list(map(int,head[6:9])),
                ns=dict(zip(['parse','prepare','dec01WithinPrepare','optimize','fixed'],map(int,head[10:15]))),
                dec01=list(map(int,head[15:18])),corrections=list(map(int,head[18:])))


def main(d):
    cases=check_inputs(d)
    if sys.argv[1]=='pin':
        write(d/'pin.json',encode(hashes(d)))
        print('Pinned',digest(d/'pin.json'))
        return
    assert sys.argv[1]=='score' and hashes(d)==json.loads((d/'pin.json').read_bytes())
    refs=json.loads((d/'reference.json').read_bytes())
    logs=records(d/'candidate.txt')
    assert cases.keys()==refs.keys()==logs.keys()
    outcomes=errors((d/'adverse.txt').read_text())
    summaries={}
    for k in cases:
        try:
            summaries[k]=inspect(unpack(cases[k]),refs[k],logs[k])
        except Exception:
            print('failure',k,flush=True)
            raise
    assert F(summaries['inspect1d5']['gain'])>0 and summaries['inspect1d5']['first']==0
    assert summaries['inspect3d10']['first']==1
    groups={}
    for group in ['all','retained','tiny','silence','asymmetric']:
        subset=[x for k,x in summaries.items() if group=='all' or group==(
            ['tiny','silence','asymmetric'][(int(k[1:])-3030200)//16] if k.startswith('q') else 'retained')]
        totals=Counter()
        maxima=Counter()
        for x in subset:
            totals.update(x['counts'])
            for name,v in x['maxima'].items():
                maxima[name]=max(maxima[name],v)
        groups[group]=dict(models=len(subset),counts=dict(totals),maxima=dict(maxima),
            positiveGain=sum(F(x['gain'])>0 for x in subset),negativeGain=sum(F(x['gain'])<0 for x in subset),
            medianNs={k:median(x['ns'][k] for x in subset) for k in subset[0]['ns']},
            maxNs={k:max(x['ns'][k] for x in subset) for k in subset[0]['ns']})
    print(groups['all'],len(outcomes),'refusals')
    write(d/'metrics.json',encode(dict(groups=groups,cases=summaries,refusals=outcomes)))
    print('PASS Stage 2',len(cases),'models. No confirmation cases.')


if __name__=='__main__':
    main(Path(sys.argv[2]))
