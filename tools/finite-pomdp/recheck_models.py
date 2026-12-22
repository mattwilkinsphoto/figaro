"""DEC-03 R1.1 holdout. No imports from earlier panel generators or planners."""
from fractions import Fraction as Q
from random import Random


def table(initial,phases,discount=1,end=None):
    def text(x):
        if isinstance(x,list):
            return [text(item) for item in x]
        if isinstance(x,dict):
            return {key:text(value) for key,value in x.items()}
        return str(Q(x))
    return text(dict(b=initial,stages=phases,gamma=discount,g=end or [0]*len(initial)))


def sample(seed):
    assert 3030500<=seed<=3030547
    rng=Random(seed)
    f,i=divmod(seed-3030500,16)
    n=2+(i//4)%3
    h=[2,3,3+i%2][f]
    def simplex(size):
        # A shuffled binary stick-breaking law, strictly positive.
        parts=[]
        rem=Q(1)
        for _ in range(size-1):
            x=rem*Q(rng.randint(2,6),8)
            parts.append(x)
            rem-=x
        parts.append(rem)
        rng.shuffle(parts)
        return parts
    def choice(t,a):
        trows=[simplex(n) for _ in range(n)]
        z=[simplex(2) for _ in range(n)]
        if f==0 and t==1 and a==0:
            z=[[1] for _ in range(n)]
        if f==1:
            if t==2:
                z=[[1] for _ in range(n)]
            elif a==t:
                silent=rng.sample(range(1,16),n)
                z=[[Q(x,16),1-Q(x,16)] for x in silent]
            else:
                z=[[1] for _ in range(n)]
        if f==2:
            j=(t+a+i)%n
            trows[j]=[int(k==(2*j+t+1)%n) for k in range(n)]
            z[(j+1)%n]=[1-a,a]
            if t==0 and a:
                z=[simplex(3) for _ in range(n)]
        rewards=[[Q(rng.randint(-24,40),16)+int(k==a)-int(j==k)
                  for k in range(n)] for j in range(n)]
        return dict(T=trows,Z=z,R=rewards)
    schedule=[[choice(t,a) for a in range(2)] for t in range(h)]
    return table(simplex(n),schedule,Q(16-i%5,16),[Q(rng.randint(-15,9),8) for _ in range(n)])


def variants():
    def step(x=0,y=0,z=None):
        return dict(T=[[1,0],[0,1]],Z=z or [[1],[1]],R=[[x,x],[y,y]])
    res={}
    b=[Q(1,2)]*2
    wait=[step()]
    choices=[step(1,0),step(0,1)]
    for a,c in [(3,13),(17,7),(21,11),(23,27)]:
        x,y=Q(a,2**1074),Q(c,2**1074)
        first=[step(z=[[x,1-x],[y,1-y]])]
        res[f'channel{a}']=table(b,[wait,first,choices])
    for k in [18,26,35,47]:
        u=Q(2)**(k-52)
        high=2**k
        test=step(high+u,-3*high)
        safe=step(15*u/16,15*u/16)
        res[f'weighted{k}']=table([Q(3,4),Q(1,4)],[[test,safe],wait])
    for k in [10,15]:
        h=2**k
        v=Q(h,2**54)
        res[f'late{k}']=table(b,[[step(h,h)],[step(-h,-h)]],end=[v,v])
    for j in [-1,0,1]:
        p=Q(15,16)
        cost=p-Q(1,2)+Q(j,2**23)
        acquire=step(-cost,-cost,[[p,1-p],[1-p,p]])
        res[f'wait{j}']=table(b,[wait,[step(),acquire],wait,choices])
    return res
