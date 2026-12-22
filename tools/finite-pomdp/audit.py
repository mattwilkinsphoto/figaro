"""Read-only report of the reference checks. No candidate generation or evaluation."""
from fractions import Fraction as F
import json
from pathlib import Path
import sys
from freeze import verify

data=verify()
r=json.loads(Path(sys.argv[1]).read_bytes())
assert r['manifest']==Path(__file__).with_name('manifest.sha256').read_text().split()[0]
cases=r['controls']
assert cases.keys()==data['fixtures'].keys() and len(r['external'])==9
histories=[h for c in cases.values() for h in c['histories']]
actions=[a for h in histories for a in h['actions']]
solves=[h['solution'] for h in histories]+[a['forced'] for a in actions]
reports=[y for a in actions for y in a['reports']]
eps=F(1,10**10)
ties=near=clear=single=0
for h in histories:
    q=[F(a['q']) for a in h['actions']]
    picked=q[h['solution']['chosen']]
    if len(q)<2:
        single+=1
        continue
    best,second=sorted(q,reverse=True)[:2]
    if best==second:
        ties+=1
    elif best-second<=2*eps*(1+max(abs(best),abs(second))):
        near+=1
    else:
        assert picked==best
        clear+=1
for k in r['external']:
    assert F(r['external'][k]['error'])<=F(1,10**8)*(1+abs(F(cases[k]['v'])))
for s in solves:
    assert 0<=F(s['regret_bound'])<=eps*(1+abs(F(s['lower'])))
assert {k for k,c in cases.items() if not c['trees']}=={'tiger4'}
assert cases['tiger4']['v']=='773/1600'
print(json.dumps(dict(
    controls=len(cases),trees=sum(c['trees'] for c in cases.values()),
    enumerated=sum(c['trees']>0 for c in cases.values()),
    histories=len(histories),actions=len(actions),solves=len(solves),
    possible=sum(F(y['mass'])>0 for y in reports),impossible=sum(F(y['mass'])==0 for y in reports),
    single=single,clear=clear,ties=ties,near=near,
    primal=max(s['primal'] for s in solves),scaledDual=max(s['dual'] for s in solves),
    scaledGap=max(s['gap'] for s in solves),
    adjustedSolves=sum(bool(s['corrections']) for s in solves),
    adjustedRows=sum(s['corrections'] for s in solves),
    maxWidth=float(max(F(s['regret_bound']) for s in solves)),
    maxRelativeWidth=float(max(F(s['regret_bound'])/(1+abs(F(s['lower']))) for s in solves)),
    maxExternalError=float(max(F(s['error']) for s in r['external'].values())),
    tigerOpen=cases['tiger4']['open'],tiger=r['external']['tiger4'],
    manifest=r['manifest']),indent=2))
