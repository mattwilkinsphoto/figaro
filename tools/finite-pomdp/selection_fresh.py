"""Separate S1 held-out design. No study generator or solver imports."""
from fractions import Fraction as Q
from random import Random

def model(b,rows,end=None,gamma=1):
    def walk(x):
        if isinstance(x,dict):
            return {k:walk(v) for k,v in x.items()}
        if isinstance(x,list):
            return [walk(y) for y in x]
        return str(Q(x))
    return walk(dict(b=[b,1-b],stages=rows,g=end or [0,0],gamma=gamma))

def act(p=1,q=0,z=None,u=0,v=0):
    return dict(T=[[p,1-p],[q,1-q]],R=[[u,u],[v,v]],Z=z or [[1],[1]])

def channel(x,y):
    return [[x,1-x],[y,1-y]]

def generate(seed):
    assert 3030800<=seed<=3030847
    r=Random(seed)
    f,i=divmod(seed-3030800,16)
    scale=[16,256,1000,2**49][i%4]
    def prob():
        return Q(r.randrange(1,scale),scale)
    def payoff():
        return Q(r.randrange(-100,101),32)
    def arm(t,a):
        p,q=prob(),prob()
        x,y=prob(),prob()
        z=channel(x,y)
        if f==1:
            z=channel(x/2,(1+y)/2) if a==t%2 else [[1],[1]]
        elif f==2:
            if t==1:
                q=a
                z=channel(x,1-a)
            if t==2 and a:
                z=[[1],[1]]
        elif t==1:
            z=[[1],[1]]
        return act(p,q,z,payoff()+a,payoff()-a)
    return model(prob(),[[arm(t,a) for a in range(2)] for t in range(2 if f==0 else 3)],
                 [payoff(),payoff()],Q(8+i%9,16))

def challenges():
    b=Q(1,2)
    out={}
    for k in [13,23,32,42]:
        x=2**k
        step=Q(x,2**52)
        out['compete'+str(k)]=model(Q(3,8),[[act(u=5*x+4*step,v=-3*x),
            act(u=Q(7,4)*step,v=Q(7,4)*step)],[act()]])
    for a,c in [(9,15),(19,13),(25,39),(43,17)]:
        tiny=Q(1,2**1074)
        out['glint'+str(a)]=model(b,[[act(z=channel(a*tiny,c*tiny))],
            [act(u=3),act(v=3)]])
    for k in [9,12,16,18]:
        x=2**k
        out['settle'+str(k)]=model(b,[[act(u=-x,v=-x)],[act(u=x,v=x)],[act()]],
            [Q(x,2**54),Q(x,2**53)])
    for h,k in [(1,16),(1,17),(3,6),(3,7)]:
        p=b+Q(1,2**k)
        out['switch'+str(k)]=model(p,[[act(p,b,channel(b,p),u=1),act(b,p,v=2)] for _ in range(h)])
    return out

def pairs():
    grids=dict(five=32,twelve=4096,medium=2**24,long=2**51,decimal=1000)
    groups={k:[] for k in grids}
    bases={}
    results={}
    for seed in range(3030900,3030912):
        rng=Random(seed)
        n=2+int(seed%3==1)
        def draw():
            return Q(rng.getrandbits(48)+2**46,3*2**47)
        b=draw()
        end=[Q(rng.randrange(-32,33),16) for _ in range(2)]
        rows=[[(draw(),draw(),draw(),draw(),Q(rng.randint(-48,48),16),
                Q(rng.randint(-48,48),16)) for a in range(2)] for t in range(n)]
        def render(m):
            def tick(x):
                p=Q((2*x.numerator*m+x.denominator)//(2*x.denominator),m) if m else x
                assert 0<p<1 and (not m or 2*m*abs(p-x)<=1)
                return p
            return model(tick(b),[[act(tick(p),tick(q),channel(tick(x),tick(y)),u,v)
                for p,q,x,y,u,v in stage] for stage in rows],end,Q(3,4))
        bases[str(seed)]=render(None)
        for grid,m in grids.items():
            key='p'+str(seed)+grid
            results[key]=render(m)
            groups[grid].append(key)
    return bases,results,groups