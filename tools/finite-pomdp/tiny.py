"""Two exact reference calculations. Policy order follows the ordered report alphabet."""
from fractions import Fraction as F
from itertools import product


def trees(rows):
    if not rows:
        return [None]
    below=trees(rows[1:])
    return [(a,children) for a,row in enumerate(rows[0])
            for children in product(below,repeat=len(row['Z'][0]))]


def replay(m,policy):
    # Explicit paths carry discounted reward to leaves, never a posterior or a maximum.
    stack=[(0,i,w,F(0),policy) for i,w in enumerate(m['b']) if w]
    mass=value=F(0)
    while stack:
        t,i,w,total,node=stack.pop()
        if t==len(m['stages']):
            assert node is None
            value+=w*(total+m['gamma']**t*m['g'][i])
            mass+=w
            continue
        a,children=node
        row=m['stages'][t][a]
        for j,p in enumerate(row['T'][i]):
            if not p:
                continue
            earned=total+m['gamma']**t*row['R'][i][j]
            for y,z in enumerate(row['Z'][j]):
                if z:
                    stack.append((t+1,j,w*p*z,earned,children[y]))
    assert mass==1
    return value


def vectors(m):
    # Unpruned cross-products. No history probability or reachability computation.
    pool=[m['g']]
    for stage in reversed(m['stages']):
        newer=[]
        for row in stage:
            for children in product(pool,repeat=len(row['Z'][0])):
                future=[m['gamma']*sum(z*children[o][j] for o,z in enumerate(signal))
                        for j,signal in enumerate(row['Z'])]
                newer.append([sum(x*(r+v) for x,r,v in zip(probs,rewards,future,strict=True))
                              for probs,rewards in zip(row['T'],row['R'],strict=True)])
        pool=newer
    return pool


def enumerate_exact(m):
    n=1
    for stage in reversed(m['stages']):
        n=sum(n**len(row['Z'][0]) for row in stage)
        if n>10000:
            return None
    plans=trees(m['stages'])
    scores=[replay(m,p) for p in plans]
    alphas=vectors(m)
    assert len(scores)==n and scores==[sum(w*x for w,x in zip(m['b'],v,strict=True)) for v in alphas]
    q=[max(s for p,s in zip(plans,scores) if p[0]==a) for a in range(len(m['stages'][0]))] if m['stages'] else []
    return dict(trees=n,value=max(scores),q=q)


def open_loop(m):
    def plan(seq,t):
        if t==len(seq):
            return None
        a=seq[t]
        return a,(plan(seq,t+1),)*len(m['stages'][t][a]['Z'][0])
    return max(replay(m,plan(seq,0)) for seq in product(*(range(len(stage)) for stage in m['stages'])))
