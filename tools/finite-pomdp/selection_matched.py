"""S1 paired development controls. No solver imports."""
from fractions import Fraction as F
from random import Random

grids={'five':32,'twelve':4096,'medium':2**24,'long':2**51,'decimal':1000}

def design(seed):
    assert 3030700<=seed<=3030711
    r=Random(seed)
    def vector():
        return [str(F(r.randrange(-20,25),8)) for _ in range(2)]
    def prob():
        return F(r.randrange(100001,899999),1000000)
    def move():
        return dict(T=[prob(),prob()],Z=[prob(),prob()],R=[vector(),vector()])
    base=dict(g=vector(),gamma='7/8',b=prob(),stages=[[move(),move()] for _ in range(2+seed%2)])
    def version(n):
        def pair(x):
            v=F(round(x*n),n) if n else x
            assert 0<v<1 and (not n or abs(v-x)*2*n<=1)
            return [str(v),str(1-v)]
        def table(a):
            return dict(T=list(map(pair,a['T'])),Z=list(map(pair,a['Z'])),R=a['R'])
        return dict(base,b=pair(base['b']),stages=[[table(a) for a in s] for s in base['stages']])
    return version(None),{label:version(n) for label,n in grids.items()}

def matched():
    bases,models,groups={},{},{key:[] for key in grids}
    for seed in range(3030700,3030712):
        bases[str(seed)],variants=design(seed)
        for label,obj in variants.items():
            name='m'+str(seed)+label
            groups[label].append(name)
            models[name]=obj
    return bases,models,groups
