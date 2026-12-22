"""R1: disjoint inputs, frozen gates and an additional exact binary-input check."""
from pathlib import Path
import sys
import math
from fractions import Fraction as F
from statistics import median
from collections import Counter
import traceback
import hashlib

from panel import encode,write,digest,binary
from confirm import read,sha
from confirm_check import check_paths
from qualify import inspect,records,errors
from controls import reference,unpack
from repair_lock import check,regression_lock
from repair_models import model,stress

HERE=Path(__file__).resolve().parent


def lock(old,previous,d):
    assert read(d/'gate.log')['exit']==0
    assert read(d/'regression-lock.json')==regression_lock(old,previous,d)
    assert sha(d/'regression-lock.json')=='1d72afdc92c9dce33dad1b2e5357c81ffcafdb5e6dc6b429d297b992856c17cd'
    return dict(sources={n:digest(HERE/n) for n in ['repair_models.py','repair_confirm.py']},
                original=read(d/'regression-lock.json'),seeds=[3030400,3030447],counts=[16,16,16],
                regression=sha(d/'retained/confirmation.json'))


def inputs(previous):
    extra=stress()
    groups={'retained':list(read(previous/'models.json')),'stress':list(extra)}
    new={}
    for offset,group in enumerate(['tiny','silence','asymmetric']):
        groupmodels={f'n{i}':model(i) for i in range(3030400+16*offset,3030416+16*offset)}
        groups[group]=list(groupmodels)
        new.update(groupmodels)
    allrows=read(previous/'models.json')|new|extra
    assert len(new)==48 and len(extra)==13 and len(allrows)==211
    assert len({encode(m) for m in allrows.values()})==211
    encoded=list(binary(allrows))
    assert len({s.split(' ',1)[1] for s in encoded})==211
    assert not set(range(3030400,3030448)).intersection([*range(3030200,3030248),*range(3030300,3030348)])
    for m in allrows.values():
        assert sum(map(F,m['b']))==1
        for stage in m['stages']:
            for action in stage:
                for name in ['T','Z']:
                    for r in action[name]:
                        assert min(map(F,r))>=0 and sum(map(F,r))==1
    return {'models.json':encode(allrows),'panel.txt':'\n'.join(encoded),'groups.json':encode(groups),
            'hashes.json':encode({k:hashlib.sha256(encode(m).encode()).hexdigest() for k,m in allrows.items()})}


def prepare(mode,old,previous,d):
    out=d/'holdout'
    spec=lock(old,previous,d)
    if mode=='lock':
        check(old,previous,d)
        write(out/'lock.json',encode(spec))
        print('Closed panel, locked',sha(out/'lock.json'))
        return
    assert spec==read(out/'lock.json')
    data=inputs(previous)
    if mode=='open':
        for name,content in data.items():
            write(out/name,content)
        write(out/'seal.json',encode({k:sha(out/k) for k in [*data,'lock.json']}))
    assert all((out/k).read_text(encoding='utf8')==v+'\n' for k,v in data.items())
    assert read(out/'seal.json')=={k:sha(out/k) for k in [*data,'lock.json']}
    print('Verified 211 distinct rational and binary models. Seal',sha(out/'seal.json'))


def oracle(previous,out):
    retained=read(previous/'models.json')
    failures={}
    refs={}
    for k,obj in read(out/'models.json').items():
        if k not in retained:
            try:
                refs[k]=reference(unpack(obj))
                print(k,len(refs[k]['histories']),refs[k]['trees'],flush=True)
            except Exception:
                failures[k]=traceback.format_exc()
    write(out/'fresh.json',encode(refs))
    write(out/'reference_errors.json',encode(failures))
    assert len(refs)==61 and not failures,failures.keys()
    print('PASS reference calculations',len(refs))


def binary_check(m,record):
    # Independent backward evaluation of every chosen continuation on the
    # binary inputs. Propagate conditional state values instead of joint utilities.
    head,nodes=record
    assert head[-2:]==['0','0']  # input tables were not corrected by DEC-01
    def exact(x):
        return F.from_float(float(x))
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


def score(old,previous,d,out):
    models=read(out/'models.json')
    groups=read(out/'groups.json')
    refs=read(old/'reference.json')|read(previous/'fresh.json')|read(out/'fresh.json')
    faults=read(out/'reference_errors.json')
    assert set(refs)|set(faults)==models.keys()
    probes=errors((out/'adverse.txt').read_text())
    assert (out/'adverse.txt').read_text()==(old/'adverse.txt').read_text()
    assert (out/'reject-out.txt').read_text()==(d/'retained/reject-out.txt').read_text()
    assert len(probes)==31 and len(read(previous/'invalid.json'))==6
    lines=(out/'candidate.txt').read_text().splitlines()
    refused={s.split()[1]:s for s in lines if s.startswith('F ')}
    if refused:
        write(out/'accepted.txt','\n'.join(s for s in lines if not s.startswith('F ')))
    raw=records(out/('accepted.txt' if refused else 'candidate.txt'))
    assert raw.keys()|refused.keys()==models.keys()
    before=records(d/'retained/candidate.txt')
    results={}
    failures={}
    for k,obj in models.items():
        if k in refused or k in faults:
            failures[k]=[refused.get(k),faults.get(k)]
            continue
        r={}
        try:
            r=check_paths(obj,refs[k],raw[k])
        except Exception:
            r['path_error']=traceback.format_exc()
        try:
            r['frozen']=inspect(unpack(obj),refs[k],raw[k])
            assert F(r['frozen']['replayed'])==r['earned']
        except Exception:
            r['gate_error']=traceback.format_exc()
        try:
            r['binaryNodes']=binary_check(obj,raw[k])
            if k in before:
                assert raw[k][1]==before[k][1] and raw[k][0][:10]==before[k][0][:10]
        except Exception:
            r['binary_error']=traceback.format_exc()
        if r.get('issues') or any(field.endswith('_error') for field in r):
            failures[k]=r
        results[k]=r
    summary={}
    groups['new48']=groups['tiny']+groups['silence']+groups['asymmetric']
    groups['all']=list(models)
    for name,keys in groups.items():
        rows=[results[k] for k in keys if k in results and 'earned' in results[k]]
        counts=Counter()
        maxima=Counter()
        for r in rows:
            counts.update(r['counts'])
            for x,v in r['maxima'].items():
                maxima[x]=max(maxima[x],v)
        summary[name]=dict(models=len(keys),failed=[k for k in keys if k in failures],
            counts=dict(counts),maxima=dict(maxima),binaryNodes=sum(v.get('binaryNodes',0) for v in rows),
            gain=sum(v['gain']>0 for v in rows),loss=sum(v['gain']<0 for v in rows),
            work=[sum(v['work'][i] for v in rows) for i in range(9)],
            medianNs=[median(v['times'][i] for v in rows) for i in range(5)] if rows else [],
            trees=sum(refs[k]['trees'] for k in keys if k in refs),
            enumerated=sum(refs[k]['trees']>0 for k in keys if k in refs))
    write(out/'result.json',encode(dict(results=results,groups=summary,failures=failures,
          decision='HOLD' if failures else 'API REVIEW ONLY')))
    print('Assessed',len(models),'failed',list(failures),'refusals',len(probes)+6)
    assert results['inspect1d5']['gain']>0 and results['inspect1d5']['action']==0
    assert results['inspect3d10']['action']==1
    if failures:
        raise SystemExit(1)


if __name__=='__main__':
    mode=sys.argv[1]
    old,previous,d=map(Path,sys.argv[2:])
    prepare(mode,old,previous,d)
    if mode=='reference':
        oracle(previous,d/'holdout')
    elif mode=='score':
        score(old,previous,d,d/'holdout')
    else:
        assert mode in ('lock','open','verify')
