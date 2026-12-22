"""Run Stage 1 controls only. All fixtures loaded from the frozen manifest."""
from fractions import Fraction as F
from pathlib import Path
import hashlib
import json
import sys

import numpy
import scipy

from tiny import enumerate_exact, open_loop, replay
from sequence_lp import optimize

ROOT=Path(__file__).resolve().parent


def unpack(obj):
    if isinstance(obj,list):
        return [unpack(x) for x in obj]
    if isinstance(obj,dict):
        return {k:unpack(v) for k,v in obj.items()}
    return F(obj)


def dot(x,y):
    return sum(a*b for a,b in zip(x,y,strict=True))


def certify(m,a=None):
    pi,rec=optimize(m,a)
    lower=replay(m,pi)
    eps=F(1,10**10)*(1+abs(lower))
    assert 0<=rec['upper']-lower<=eps,(a,rec,lower)
    assert abs(rec['value']-lower)<=1e-8*(1+abs(lower))
    return dict(rec,lower=lower,regret_bound=rec['upper']-lower,chosen=pi[0])


def observed(m):
    v=m['g']
    for stage in reversed(m['stages']):
        v=[max(sum(p*(r+m['gamma']*w) for p,r,w in zip(a['T'][i],a['R'][i],v,strict=True))
               for a in stage) for i in range(len(v))]
    return dot(m['b'],v)


def reference(m):
    # Independent probability checks via a prior over hidden-state pairs.
    history=[]
    def visit(b,t,h):
        if t==len(m['stages']):
            return dot(b,m['g'])
        sub=dict(m,b=b,stages=m['stages'][t:])
        solution=certify(sub)
        actions=[]
        for a,row in enumerate(sub['stages'][0]):
            pairs=[(i,j,w*p) for i,w in enumerate(b) for j,p in enumerate(row['T'][i])]
            immediate=sum(p*row['R'][i][j] for i,j,p in pairs)
            pred=[sum(p for _,j,p in pairs if j==k) for k in range(len(b))]
            reports=[]
            q=immediate
            recovered=[F(0)]*len(b)
            for o in range(len(row['Z'][0])):
                joint=[p*row['Z'][j][o] for j,p in enumerate(pred)]
                mass=sum(joint)
                label=h+f'/{a}.{o}'
                if not mass:
                    reports.append(dict(label=label,mass=0,posterior=None))
                    continue
                posterior=[p/mass for p in joint]
                assert sum(posterior)==1
                recovered=[x+mass*y for x,y in zip(recovered,posterior)]
                reports.append(dict(label=label,mass=mass,posterior=posterior))
                q+=m['gamma']*mass*visit(posterior,t+1,label)
            assert sum(v['mass'] for v in reports)==1 and recovered==pred
            forced=certify(sub,a)
            assert forced['chosen']==a and forced['lower']<=q<=forced['upper']
            actions.append(dict(q=q,reports=reports,forced=forced))
        scores=[a['q'] for a in actions]
        best=max(scores)
        assert solution['lower']<=best<=solution['upper']
        assert best-scores[solution['chosen']]<=F(1,10**10)*(1+abs(best))
        history.append(dict(h=h,b=b,solution=solution,actions=actions))
        return best
    v=visit(m['b'],0,'')
    q=[a['q'] for a in history[-1]['actions']] if history else []
    tiny=enumerate_exact(m)
    if tiny:
        assert (tiny['q'],tiny['value'])==(q,v)
    lo=open_loop(m)
    hi=observed(m)
    assert lo<=v<=hi
    return dict(v=v,q=q,open=lo,visible=hi,trees=tiny['trees'] if tiny else 0,histories=history)


def anchors(results):
    def value(k):
        return results[k]['v']
    def report(k,y=0):
        return results[k]['histories'][-1]['actions'][0]['reports'][y]
    assert results['tiger1']['q']==[-1,-45,-45]
    assert abs(value('tiger4')-F('0.483125'))<=F('0.0000005')
    assert results['tiger4']['q'][0]>max(results['tiger4']['q'][1:])
    assert value('tiger4')>results['tiger4']['open']
    assert value('coin0')==value('coin1')==1
    assert value('late')==value('coinMixed')==F('1/2')
    assert value('revealMixed')==F('3/2')
    assert all(value(k)==results[k]['visible']==2 for k in ['reveal0','reveal1'])
    assert value('blind')==results['blind']['open']==F('3/2')
    assert value('swap')==value('permuted')==1
    assert report('swap')['mass']==F('1/4') and report('swap')['posterior']==[1,0]
    assert value('silence')==value('split')==F('4/5')
    assert report('silence')['posterior']==[F('4/5'),F('1/5')]
    assert report('silence',2)['posterior'] is None
    assert report('rare')['mass']==F(1,2*10**12) and report('rare')['posterior']==[1,0]
    assert value('zero')==F('5/2') and value('discount0')==-1
    assert results['salvage']['q']==[-1,F('-5/2')]
    for k in results:
        if k.startswith('inspect'):
            fee=F(k[7:].replace('d','/'))
            assert results[k]['q']==[F('3/4')-fee,F('1/2')]
            assert results[k]['open']==F('1/2')
    assert value('inspect1d5')>results['inspect1d5']['open']


def compare_external(results,path):
    rows={}
    for line in Path(path).read_text(encoding='utf-8').splitlines():
        if not line.startswith('CONTROL '):
            continue
        _,k,h,n,v,a=line.split()
        assert k not in rows and int(n)>0
        assert int(h)==(4 if k=='tiger4' else 2+int(k[-1])%2)
        score=results[k]['v']
        delta=abs(F(v)-score)
        assert delta<=F(1,10**8)*(1+abs(score)),(k,delta)
        assert 0<=int(a)<len(results[k]['q']) and results[k]['q'][int(a)]==score
        rows[k]=dict(action=int(a),vectors=int(n),value=v,error=delta)
    assert set(rows)=={'tiger4'}|{f'station{i}' for i in range(8)}
    return rows


def main():
    from freeze import verify
    data=verify()
    results={}
    for k,obj in data['fixtures'].items():
        results[k]=reference(unpack(obj))
        u=results[k]
        print(k,u['v'],u['q'],u['trees'],len(u['histories']),flush=True)
    anchors(results)
    external=compare_external(results,sys.argv[2]) if len(sys.argv)>2 else None
    output=dict(python=sys.version,scipy=scipy.__version__,numpy=numpy.__version__,
                manifest=hashlib.sha256((ROOT/'manifest.json').read_bytes()).hexdigest(),
                controls=results,external=external)
    with Path(sys.argv[1]).open('x',encoding='utf-8') as f:
        json.dump(output,f,default=str,sort_keys=True)
    print('PASS rational, LP, bounds, analytical anchors. R comparisons:',len(external or {}))


if __name__=='__main__':
    main()
