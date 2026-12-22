"""Independent exact bounds for binary64 products and scaled observation ratios."""
from fractions import Fraction as F
from pathlib import Path
from math import ldexp, fsum, ulp
from sys import argv
from zipfile import ZipFile
import json, hashlib
from confirm import validate, sha, read
from panel import encode,write


def bound(pairs):
    # A posteriori forward bound for ordinary rounded products and a running sum.
    # Split uncertainty from the input representation, multiplication and addition.
    t=0.0
    src=mul=add=F(0)
    for x,y in pairs:
        a,b=float(x),float(y)
        v=a*b
        z=t+v
        src+=abs(x*y-F(a)*F(b))
        mul+=abs(F(a)*F(b)-F(v))
        add+=abs(F(t)+F(v)-F(z))
        t=z
    exact=sum(x*y for x,y in pairs)
    assert abs(exact-F(t))<=src+mul+add
    return dict(value=F(t),exact=exact,input=src,mul=mul,add=add,radius=src+mul+add)


def main(old,failed,archive,out):
    assert sha(archive)=='e9a1f7aa208a764b25199a047f64991564b6f6ce78a0808b4a35d119fa44bd60'
    with ZipFile(archive) as z:
        assert z.testzip() is None
        for line in z.read('SHA256SUMS').decode().splitlines():
            h,name=line.split('  ',1)
            assert hashlib.sha256(z.read(name)).hexdigest()==h
        for name in ('models.json','candidate.txt','fresh.json','confirmation.json','lock.json','seal.json'):
            assert z.read('evidence/'+name)==(failed/name).read_bytes()
    validate(old,failed)
    assert set(read(failed/'confirmation.json')['failed'])=={'cancel24','cancel40','subnormalRatio'}
    rows=read(failed/'models.json')
    report={}
    for k in (12,24,40):
        m=rows[f'cancel{k}']
        probes=[bound([(F(p),F(a['R'][i][i])) for i,p in enumerate(m['b'])]) for a in m['stages'][0]]
        x,y=probes
        assert x['value']>y['value'] and x['exact']<y['exact']
        assert x['value']-y['value']<=x['radius']+y['radius']
        assert x['mul']==F(2)**(k-54) and x['add']==x['input']==0
        report[f'cancel{k}']=probes
    # Addition error persists even with exact products if a small term is swallowed.
    sample=[(F(1),F(v)) for v in (2**55,1,-2**55)]
    z=bound(sample)
    assert z['add']==1 and z['mul']==0 and fsum(float(v) for _,v in sample)==1
    report['runningSum']=z
    u=F(1,2**1074)
    for L,R in [(3,5),(7,9),(11,17),(13,31)]:
        exact=[L*u/2,R*u/2]
        rounded=[F(float(t)) for t in exact]
        denom=sum(exact)
        q=sum(rounded)
        delta=sum(abs(x-y) for x,y in zip(exact,rounded))
        err=sum(abs(x/denom-y/q) for x,y in zip(exact,rounded))
        assert err<=2*delta/denom and all(rounded)
        scaled=[ldexp(float(t*2),1022)*.5 for t in exact]
        post=[v/fsum(scaled) for v in scaled]
        assert all(abs(F(v)-t/denom)<=F(ulp(v))/2 for v,t in zip(post,exact))
        report[f'ratio{L}_{R}']=dict(rawL1=err,bound=2*delta/denom,post=post,
            evidenceUnits=denom/u,roundedUnits=q/u)
    assert report['ratio3_5']['rawL1']==F(1,4)
    write(out/'analytical.json',encode(report))
    print('PASS archive, original three failures, product and sum bounds, four scaled posterior controls')


if __name__=='__main__':
    main(*map(Path,argv[1:]))
