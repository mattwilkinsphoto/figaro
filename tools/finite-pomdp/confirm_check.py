"""Independent unnormalized history check and full v1.1 scoring. No JVM planner imports."""
from fractions import Fraction as F
from pathlib import Path
from collections import Counter
from statistics import median
import sys
import traceback

from confirm import read,validate
from panel import encode,write
from qualify import inspect,records,errors

TOL=F(1,10**10)


def check_paths(m,ref,record):
    # Materialize the unnormalized probability of each hidden state at each
    # action/report prefix. Forward reward totals retain reward-state correlation.
    def row(xs):
        return tuple(map(F,xs))
    prior=row(m['b'])
    states=range(len(prior))
    d=F(m['gamma'])
    g=row(m['g'])
    tree={'r':prior}
    edge={}
    levels=[['r']]
    table=[]
    for t,menu in enumerate(m['stages']):
        layer=[{k:list(map(row,act[k])) for k in ('T','R','Z')} for act in menu]
        table.append(layer)
        child=[]
        for h in levels[-1]:
            edge[h]=[]
            for a,act in enumerate(layer):
                branches=[]
                coeff=F(0)
                for i in states:
                    for j in states:
                        coeff+=tree[h][i]*act['T'][i][j]*act['R'][i][j]
                for o in range(len(act['Z'][0])):
                    weights=tuple(sum(tree[h][i]*act['T'][i][j]*act['Z'][j][o] for i in states) for j in states)
                    label=h+f'/{a}.{o}'
                    if sum(weights):
                        tree[label]=weights
                        child.append(label)
                    branches.append((label,sum(weights)))
                assert sum(p for _,p in branches)==sum(tree[h])
                edge[h].append((coeff,branches))
        levels.append(child)

    header,nodes=record
    assert nodes.keys()==tree.keys()
    reference={'r'+u['h']:u for u in ref['histories']}
    assert reference.keys()==edge.keys()
    best={}
    counts=Counter()
    issues=[]
    maximum=Counter()
    ambiguities=[]
    def check(k,err,lim,h):
        maximum[k]=max(maximum[k],float(abs(err)))
        if abs(err)>lim:
            issues.append([k,h,str(err),str(lim)])
    def probability(x,y,h):
        if (x>0)!=(y>0):
            issues.append(['support',h,str(x),str(y)])
        check('probability',x-y,F(1,10**12),h)
        if 0<y<F(1,10**8):
            check('relative',x/y-1,F(1,10**8),h)
    for t in reversed(range(len(levels))):
        for h in levels[t]:
            total=sum(tree[h])
            value,pick,_,_,belief,acts=nodes[h]
            expected=[v/total for v in tree[h]]
            for x,y in zip(belief,expected,strict=True):
                probability(x,y,h)
            check('posteriorL1',sum(abs(x-y) for x,y in zip(belief,expected)),TOL,h)
            if h not in edge:
                best[h]=sum(y*z for y,z in zip(tree[h],g))
                counts['leaves']+=1
            else:
                rh=reference[h]
                assert list(map(F,rh['b']))==expected
                qs=[]
                counts['histories']+=1
                for a,((immediate,kids),(score,prob),ra) in enumerate(zip(edge[h],acts,rh['actions'],strict=True)):
                    unscaled=immediate+d*sum(best[k] for k,mass in kids if mass)
                    target=unscaled/total
                    assert target==F(ra['q'])
                    qs.append(unscaled)
                    counts['actions']+=1
                    check('Q',score-target,TOL*(1+abs(target)),h+f'/{a}')
                    for (k,mass),v,r in zip(kids,prob,ra['reports'],strict=True):
                        truth=mass/total
                        assert truth==F(r['mass'])
                        probability(v,truth,k)
                        counts['positive' if mass else 'impossible']+=1
                        if 0<truth<F(1,10**8):
                            counts['rare']+=1
                best[h]=max(qs)
                rank=sorted((v/total for v in qs),reverse=True)
                if len(qs)==1:
                    counts['single']+=1
                elif rank[0]-rank[1]>2*TOL*(1+max(abs(rank[0]),abs(rank[1]))):
                    counts['clear']+=1
                    if qs[pick]!=best[h]:
                        issues.append(['action',h,pick,qs.index(best[h])])
                else:
                    counts['tie' if rank[0]==rank[1] else 'near']+=1
                    ambiguities.append([h,pick,str(rank[0]-rank[1])])
            target=best[h]/total
            check('value',value-target,TOL*(1+abs(target)),h)
    assert best['r']==F(ref['v'])

    def forward(h,t):
        # Independent forward propagation from this history. No maximization,
        # no belief updates. A bucket contains mass and cumulative weighted utility.
        active={(h,i):(p,F(0)) for i,p in enumerate(tree[h]) if p}
        for u in range(t,len(table)):
            after={}
            for (key,i),(p,cost) in active.items():
                a=nodes[key][1]
                act=table[u][a]
                for j,r in enumerate(act['T'][i]):
                    if r:
                        for o,z in enumerate(act['Z'][j]):
                            if z:
                                dest=(key+f'/{a}.{o}',j)
                                mass,utility=after.get(dest,(0,0))
                                after[dest]=(mass+p*r*z,utility+(cost+p*d**(u-t)*act['R'][i][j])*r*z)
            active=after
        assert sum(p for p,v in active.values())==sum(tree[h])
        return sum(v+d**(len(table)-t)*p*g[i] for (_,i),(p,v) in active.items())/sum(tree[h])

    for t,level in enumerate(levels):
        for h in level:
            if h in edge or h=='r':
                achieved=forward(h,t)
                optimum=best[h]/sum(tree[h])
                assert achieved<=optimum
                check('regret',optimum-achieved,TOL*(1+abs(optimum)),h)
                if h in edge:
                    upper=F(reference[h]['solution']['upper'])
                    assert upper>=optimum
                    check('certificate',upper-achieved,TOL*(1+abs(optimum)),h)
                if h=='r':
                    initial=achieved
                    check('fixed',F(float(header[9]))-initial,TOL*(1+abs(initial)),h)
    return dict(issues=issues,counts=dict(counts),maxima=dict(maximum),ambiguous=ambiguities,
                earned=initial,optimum=best['r'],gain=initial-F(ref['open']),action=nodes['r'][1],
                times=list(map(int,header[10:15])),work=list(map(int,header[:9])))


def main(old,out):
    validate(old,out)
    cases=read(out/'models.json')
    refs=read(old/'reference.json')|read(out/'fresh.json')
    groups=read(out/'groups.json')
    faults=read(out/'reference_errors.json')
    failures={}
    report={}
    probes=errors((out/'adverse.txt').read_text())
    assert (out/'adverse.txt').read_text()==(old/'adverse.txt').read_text()
    invalid=read(out/'invalid.json')
    refused={}
    for line in (out/'reject-out.txt').read_text().splitlines():
        tag,name,kind,reason=line.split(' ',3)
        assert tag=='F' and kind==invalid[name][0] and name not in refused
        refused[name]=kind
    assert refused.keys()==invalid.keys()

    raw=(out/'candidate.txt').read_text().splitlines()
    unexpected={line.split()[1]:line for line in raw if line.startswith('F ')}
    if unexpected:
        write(out/'accepted.txt','\n'.join(x for x in raw if not x.startswith('F ')))
    candidate=records(out/('accepted.txt' if unexpected else 'candidate.txt'))
    assert cases.keys()==candidate.keys()|unexpected.keys()
    assert cases.keys()==refs.keys()|faults.keys()
    for k,m in cases.items():
        if k in unexpected or k in faults:
            failures[k]=dict(refusal=unexpected.get(k),reference=faults.get(k))
            continue
        result={}
        try:
            result=check_paths(m,refs[k],candidate[k])
        except Exception:
            result['path_error']=traceback.format_exc()
        try:
            from controls import unpack
            result['frozen']=inspect(unpack(m),refs[k],candidate[k])
            assert F(result['frozen']['replayed'])==result['earned']
        except Exception:
            result['gate_error']=traceback.format_exc()
        if result.get('issues') or 'path_error' in result or 'gate_error' in result:
            failures[k]=result
        report[k]=result
    summary={}
    for name,keys in groups.items():
        rows=[report[k] for k in keys if k in report and 'earned' in report[k]]
        totals=Counter()
        maxes=Counter()
        for v in rows:
            totals.update(v['counts'])
            for k,x in v['maxima'].items():
                maxes[k]=max(maxes[k],x)
        summary[name]=dict(models=len(keys),failed=[k for k in keys if k in failures],
                           scores=len(rows),counts=dict(totals),maxima=dict(maxes),
                           gain=sum(x['gain']>0 for x in rows),loss=sum(x['gain']<0 for x in rows),
                           medians=[median(v['times'][j] for v in rows) for j in range(5)] if rows else [])
    for k in ('inspect1d5','inspect3d10'):
        assert k in report
    assert report['inspect1d5']['gain']>0 and report['inspect1d5']['action']==0
    assert report['inspect3d10']['action']==1
    assert len(probes)==31 and len(refused)==6
    for power in (34,80,500):
        row=refs[f'rare{power}']['histories'][-1]['actions'][0]['reports'][0]
        assert F(row['posterior'][0])==F(5,8)
    write(out/'confirmation.json',encode(dict(results=report,groups=summary,failed=failures,
          probes=probes,extraRefusals=refused,decision='HOLD' if failures else 'API REVIEW ONLY')))
    print('Assessed',len(cases),'failed',list(failures),'refusals',len(probes)+len(refused))
    if failures:
        raise SystemExit(1)


if __name__=='__main__':
    main(Path(sys.argv[1]),Path(sys.argv[2]))
