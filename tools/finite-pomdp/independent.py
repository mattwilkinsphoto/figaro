"""Independent A2.1 holdout. No scorer, candidate, or previous generator imports."""
from fractions import Fraction as F
from random import Random
def serialize(value):
    if isinstance(value,dict):return {k:serialize(v) for k,v in value.items()}
    if isinstance(value,(list,tuple)):return [serialize(x) for x in value]
    return str(F(value))
def split(x):
    return (x,1-x)
def ordinary(seed):
    case=(seed-3031400)//16
    pos=seed%16
    rng=Random(seed)
    n=3 if case==2 and pos%2 else 2
    scale=[16,128,2**48,1000][pos%4]
    def row():
        cuts=[0,*sorted(rng.sample(range(1,scale),n-1)),scale]
        return [F(cuts[i+1]-cuts[i],scale) for i in range(n)]
    def utility():return F(rng.randint(-58,63),16)
    menus=[]
    for t in range(2 if case==0 else 3):
        entries=[]
        count=3 if case==2 and t==1 else 2
        for a in range(count):
            transition=[row() for i in range(n)]
            if count==3:
                transition[(pos+a)%n]=[int(j==(pos+a+1)%n) for j in range(n)]
            if case==0:
                reports=[split(row()[1]) if t==0 else (1,) for j in range(n)]
            elif case==1:
                reports=[split((1-j+row()[0])/2) if a==t%2 else (1,) for j in range(n)]
            else:
                reports=[split((pos+t)%2 if j==(a+t)%n else row()[0]) if a==0 or not t else (1,) for j in range(n)]
            entries.append(dict(Z=reports,T=transition,R=[[utility() for j in range(n)] for i in range(n)]))
        menus.append(entries)
    return serialize(dict(b=row(),g=[utility() for i in range(n)],gamma=F(5+pos%4,8),stages=menus))
def stresses():
    def action(u,v,obs=((1,),(1,))):
        return dict(T=((1,0),(0,1)),R=((u,u),(v,v)),Z=obs)
    def make(p,menus,g=(0,0)):
        return serialize(dict(b=split(p),stages=menus,g=g,gamma=1))
    items={}
    for j,k in enumerate([12,18,28,36]):
        c=2**k
        u=F(c,2**52)
        items['bCancel'+str(j)]=make(F(5,16),[[action(11*c+8*u,-5*c),action(2*u,2*u)]])
        z=[split(F(v,2**1074)) for v in [(39,17),(49,29),(57,11),(65,39)][j]]
        items['bRare'+str(j)]=make(F(1,2),[[action(0,0,z)],[action(4,0),action(0,7)]])
        x=2**(9+j*3)
        items['bLate'+str(j)]=make(F(3,8),[[action(-x,-x)],[action(0,0)],[action(x,x)]],(F(x,2**52),F(x,2**55)))
        h,e=[(1,16),(1,17),(2,9),(2,10)][j]
        q=F(1,2)-F(5,2**e)
        items['bGate'+str(j)]=make(q,[[action(0,2,[split(q),split(1-q)]),action(2,0)] for t in range(h)],(1,-1))
    return items
def generate():
    models={}
    groups={}
    for j,kind in enumerate(('tiny','silence','asymmetric')):
        group={}
        for s in range(3031400+j*16,3031416+j*16):
            group['bOrd'+str(s)]=ordinary(s)
        groups[kind]=list(group)
        models.update(group)
    extra=stresses()
    groups['stress']=list(extra)
    models.update(extra)
    bases={}
    grids=[('five',32),('twelve',4096),('medium',2**24),('long',2**51),('decimal',1000)]
    groups.update({k:[] for k,_ in grids})
    groups['matched']=[]
    for seed in range(3031500,3031512):
        rng=Random(seed)
        def p():return F(rng.randrange(10**8,9*10**8),10**9)
        def u():return F(rng.randint(-37,42),8)
        b=p()
        terminal=[u(),u()]
        entries=[[([p(),p(),p(),p()],[[u(),u()],[u(),u()]]) for a in range(2)] for t in range(2+seed%2)]
        def model(res):
            def rows(x):
                y=F(round(x*res),res) if res else x
                assert 0<y<1 and (not res or 2*res*abs(y-x)<=1)
                return split(y)
            stages=[[dict(T=[rows(pair[0]),rows(pair[1])],Z=[rows(pair[2]),rows(pair[3])],R=rewards) for pair,rewards in stage] for stage in entries]
            return serialize(dict(b=rows(b),g=terminal,gamma=F(11,16),stages=stages))
        bases[str(seed)]=model(None)
        for key,resolution in grids:
            name='bGrid'+str(seed)+key
            models[name]=model(resolution)
            groups[key].append(name)
            groups['matched'].append(name)
    assert len(models)==124 and len(extra)==16 and len(groups['matched'])==60
    return models,groups,bases