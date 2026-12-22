"""A1 independent fixture design. No imports from planners or other panels."""
from fractions import Fraction as Q
from random import Random

def pack(initial,sequence,discount=1,terminal=None):
    def encode(x):
        if type(x)==list:
            return list(map(encode,x))
        if type(x)==dict:
            return {k:encode(v) for k,v in x.items()}
        return str(Q(x))
    return encode(dict(b=initial,stages=sequence,gamma=discount,g=terminal or [0]*len(initial)))

def random_case(seed):
    group,j=divmod(seed-3030600,16)
    assert 0<=group<3
    g=Random(seed)
    size=2+j%3
    length=[2,3,3][group]
    ticks=2**(51 if j%2 else 5)
    def row(n):
        # Random circular spacings with a reserved minimum count in each cell.
        floor=ticks//(3*n)
        width=ticks-n*floor
        split=[0]+sorted(g.sample(range(1,width),n-1))+[width]
        return [Q(b-a+floor,ticks) for a,b in zip(split,split[1:])]
    def act(t,a):
        T=[row(size) for _ in range(size)]
        ports=2
        if group==0 and t==0 and a==0:
            ports=1
        if group==1 and (a==(j+t)%2 or t==length-1):
            ports=1
        if group==2:
            ports=1+(t+2*a+j)%3
            state=(j+a+t)%size
            T[state]=[int(i==(state+t+1)%size) for i in range(size)]
        Z=[row(ports) for _ in range(size)]
        if group==1 and ports==2:
            if len({v[0] for v in Z})==1:
                Z[-1]=[0,1]
        if group==2:
            Z[-1]=[int(i==(j+t)%ports) for i in range(ports)]
        R=[[Q(g.randrange(-80,81),32)+int((i+k+t)%2==a) for k in range(size)] for i in range(size)]
        return dict(T=T,Z=Z,R=R)
    return pack(row(size),[[act(t,0),act(t,1)] for t in range(length)],
                Q(12+j%5,16),[Q(g.randint(-20,16),16) for _ in range(size)])

def challenges():
    identity=[[1,0],[0,1]]
    half=[Q(1,2)]*2
    def edge(a=0,b=0,z=None,T=None):
        return dict(T=T or identity,Z=z or [[1],[1]],R=[[a,a],[b,b]])
    rows={}
    for k in [16,25,34,45]:
        x=2**k
        gap=Q(x,2**52)
        # New prior, cancellation at the second decision.
        rows['offset'+str(k)]=pack([Q(5,8),Q(3,8)],[[edge()],
            [edge(3*x+2*gap,-5*x),edge(Q(11,8)*gap,Q(11,8)*gap)]])
    for a,b in [(5,19),(27,9),(15,31),(37,25)]:
        u=Q(1,2**1074)
        z=[[1-a*u,a*u],[1-b*u,b*u]]
        rows['faint'+str(a)]=pack(half,[[edge()],[edge(z=z)],[edge(2,0),edge(0,2)]])
    for k in [8,11,14,17]:
        x=2**k
        rows['deferred'+str(k)]=pack(half,[[edge(x,x)],[edge(-2*x,-2*x)]],
            Q(1,2),[Q(x,2**53),Q(x,2**54)])
    for k in [43,46,49,52]:
        d=Q(3,2**k)
        p=Q(5,8)+d
        q=Q(3,8)+d
        t=[[p,1-p],[1-q,q]]
        z=[[q,1-q],[p,1-p]]
        rows['dense'+str(k)]=pack([p,1-p],[[edge(1,-1,z,t),edge(-1,1,z,t)],
           [edge(1,0),edge(0,1)]],Q(7,8),[p,q])
    return rows