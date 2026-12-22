"""R1.1 transport correction. Keep original assertions and original R1 record."""
from fractions import Fraction as F
from pathlib import Path
import sys
import traceback
from confirm import read,sha
from panel import write,encode,binary
from qualify import records
from repair_confirm import prepare

def binary_check(m,record):
    # Independent backward evaluation of every chosen continuation on the
    # binary inputs. Propagate conditional state values instead of joint utilities.
    head,nodes=record
    assert head[-2:]==['0','0']  # input tables were not corrected by DEC-01
    def exact(x):
        return F.from_float(float(F(x)))
    def as_row(xs):
        return tuple(exact(x) for x in xs)
    g=as_row(m['g'])
    gamma=exact(m['gamma'])
    states=range(len(g))
    rows=[[{tag:[as_row(r) for r in matrix] for tag,matrix in action.items()}
           for action in stage] for stage in m['stages']]
    seen=set()
    def project(b,v):
        return sum(p*y for p,y in zip(b,v,strict=True))
    def visit(t,h,b):
        seen.add(h)
        val,pick,_,_,belief,actions=nodes[h]
        assert tuple(map(float,b))==tuple(map(float,belief))
        if t==len(rows):
            assert float(project(b,g))==float(val)
            return g
        returns=[]
        for a,entry in enumerate(rows[t]):
            T,Z,R=[entry[k] for k in ['T','Z','R']]
            score,masses=actions[a]
            next_values=[]
            for o,signal in enumerate(zip(*Z)):
                w=[project(b,column)*p for column,p in zip(zip(*T),signal)]
                q=sum(w)
                assert float(q)==float(masses[o])
                next_values.append(visit(t+1,h+f'/{a}.{o}',[x/q for x in w]) if q else [0]*len(g))
            v=[sum(T[i][j]*(R[i][j]+gamma*project(Z[j],[child[j] for child in next_values]))
                   for j in states) for i in states]
            assert float(project(b,v))==float(score),(h,a,project(b,v),score)
            returns.append(v)
        assert float(project(b,returns[pick]))==float(val)
        return returns[pick]
    b=as_row(m['b'])
    assert float(project(b,visit(0,'r',b)))==float(head[9])
    assert seen==set(nodes)
    return len(seen)



def replay(old,previous,d):
    prepare('verify',old,previous,d)
    out=d/'holdout'
    assert sha(out/'result.json')=='fa291b1c1c22a7f6f988923caae0098b21e5485eb269c97ed842bc570ef75f46'
    r=read(out/'result.json')
    models=read(out/'models.json')
    trace=records(out/'candidate.txt')
    initial=records(d/'retained/candidate.txt')
    assert len(r['failures'])==209 and set(trace)==set(models)==set(r['results'])
    assert all('ValueError: could not convert string to float' in v['binary_error'] for v in r['failures'].values())
    assert all(not v['issues'] and 'frozen' in v and 'gate_error' not in v for v in r['results'].values())
    # Confirm the exact correction is the only change to the check itself.
    import inspect
    import repair_confirm
    assert inspect.getsource(binary_check)==inspect.getsource(repair_confirm.binary_check).replace(
        'F.from_float(float(x))','F.from_float(float(F(x)))')
    assert set(binary(models))==set((out/'panel.txt').read_text().splitlines())
    failures={}
    totals={}
    for k,m in models.items():
        try:
            totals[k]=binary_check(m,trace[k])
            if k in initial:
                assert initial[k][1]==trace[k][1] and initial[k][0][:10]==trace[k][0][:10]
            if k in r['results'] and 'binaryNodes' in r['results'][k]:
                assert totals[k]==r['results'][k]['binaryNodes']
        except Exception:
            failures[k]=traceback.format_exc()
    write(d/'replay.json',encode(dict(binaryNodes=totals,failures=failures)))
    print('Replayed',len(models),'binary models, nodes',sum(totals.values()),'failures',list(failures))
    assert not failures


if __name__=='__main__':
    replay(*map(Path,sys.argv[1:]))
