"""A1. Generate independent rational answers for Java primitive witnesses."""
from pathlib import Path
from fractions import Fraction as F
from random import Random
import sys,math,zipfile,hashlib
from panel import write,encode
from recheck import prepare,read,sha
from controls import compare_external

old,previous,repair,archive,out=map(Path,sys.argv[1:])
assert sha(archive)=='d0941f68b7408fbeedd53bd885dbd588ac8bf8e5de8de70380d44957e2f0c0f6'
with zipfile.ZipFile(archive) as z:
    for s in z.read('SHA256SUMS').decode().splitlines():
        h,name=s.split('  ',1)
        assert hashlib.sha256(z.read(name)).hexdigest()==h
        if name.startswith('repo/tools/finite-pomdp/') and not name.endswith('README.md'):
            assert sha(Path(__file__).with_name(Path(name).name))==h
        if name.startswith('evidence/final/') or name=='evidence/bounded.jar':
            assert sha(repair/name[9:])==h
prepare('verify',old,previous,repair)
assert not read(repair/'final/result.json')['failures']
assert 'PASS graph controls and isolation' in read(out/'graph.log')['stdout']
assert len(compare_external({k:dict(v=F(v['v']),q=list(map(F,v['q']))) for k,v in
    read(old/'reference.json').items()},out/'external.txt'))==9
rng=Random(87061)
u=2.**-1074
assert F(u)/2>0 and float(F(u)/2)==0 and u*.5==0
# A zero rounded FMA residual does not prove exactness near underflow.
danger=(3*u,.5)
assert float(F(3*u)*F(.5)-F(3*u*.5))==0 and F(3*u)*F(.5)!=F(3*u*.5)
assert (2.**55+1)-2.**55==0
xs=[0.,u,3*u,5*u,2.**-1022,2.**-970,2.**-969,2.**-968,2.**-550,
    .5,.75,1.,math.nextafter(1.,2.),2.**55,2.**512,sys.float_info.max]
pairs=[(a,b) for a in xs+[-v for v in xs] for b in xs+[-v for v in xs]]
for _ in range(1024):
    def draw():
        e=rng.randrange(-1074,1024)
        return math.ldexp(rng.uniform(-1,1),e)
    pairs.append((draw(),draw()))
for k in (12,24,40):
    x=2.**k
    pairs.extend([(.75,math.nextafter(x,math.inf)),(.25,-3*x)])
def decimal(q):
    n=q.denominator.bit_length()-1
    return str(q.numerator*5**n)+'e-'+str(n)
def ratio(a,b):
    if b<=0: return '-'
    try: v=float(a/b)
    except OverflowError: return 'refuse'
    if a and not v: return 'refuse'
    return v.hex()
rows=[]
for x,y in pairs:
    a,b=F(x),F(y)
    rows.append(' '.join([x.hex(),y.hex(),decimal(a+b),decimal(a*b),ratio(a,b),
        '1' if b>0 and a and abs(a)<=b*F(u)/2 else '0']))
write(out/'pairs.txt','\n'.join(rows))
print('Verified repair archive, 272 fixtures, graph, 9 R comparisons and',len(rows),'exact pair oracles')
