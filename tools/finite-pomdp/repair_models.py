"""R1 holdout. Generated independently of the candidate and both older generators."""
from fractions import Fraction as Q
from random import Random


def strings(x):
    if isinstance(x,dict):
        return {k:strings(v) for k,v in x.items()}
    if isinstance(x,(list,tuple)):
        return [strings(v) for v in x]
    return str(Q(x))


def model(seed):
    index=seed-3030400
    assert index in range(48)
    group,j=divmod(index,16)
    gen=Random(seed)
    n=2+j%3
    h=[2,3,3+j%2][group]

    def urn(k):
        # Rotating counts give every outcome a nonzero floor.
        counts=[1]*k
        for _ in range(64-k):
            counts[gen.randrange(k)]+=1
        return [Q(c,64) for c in counts]

    def choice(t,a):
        T=[urn(n) for _ in range(n)]
        Z=[urn(2) for _ in range(n)]
        if group==0 and a==1 and t==0:
            Z=[urn(3) for _ in range(n)]
        if group==1:
            if a==1:
                Z=[[1] for _ in range(n)]
            else:
                # One attempted acquisition and one no-attempt action per stage.
                miss=gen.sample(range(2,31),n)
                for i in range(n):
                    p=Q(miss[i],32)
                    Z[i]=[p]+[(1-p)*x for x in Z[i]]
        if group==2:
            # Alternate stochastic nearest-neighbor moves and state resets.
            for i in range(n):
                offset=(t+i+a)%n
                p=Q(gen.randrange(1,16),16)
                T[i]=[p*int(k==offset)+(1-p)*int(k==(offset+1)%n) for k in range(n)]
            Z[(t+1)%n]=[a,1-a]
            if t==1 and a==0:
                T=[[int(k==j%n) for k in range(n)] for i in range(n)]
            if t==h-1:
                Z=[[1] for _ in range(n)]
        R=[[Q(gen.randrange(-48,33),8)+2*(k==i)-a for k in range(n)] for i in range(n)]
        return dict(T=T,Z=Z,R=R)

    return strings(dict(b=urn(n),gamma=Q(gen.randrange(9,17),16),
                        stages=[[choice(t,a) for a in range(2)] for t in range(h)],
                        g=[Q(gen.randrange(-12,15),4) for _ in range(n)]))


def stress():
    def move(r=0,s=0,channel=None):
        return dict(T=[[1,0],[0,1]],R=[[r,r],[s,s]],Z=channel or [[1],[1]])
    def problem(rows,p=Q(1,2),g=(0,0)):
        return strings(dict(stages=rows,b=[p,1-p],gamma=1,g=g))
    examples={}
    guess=[move(0,1),move(1,0)]
    blank=[move()]
    for i,j in [(7,11),(13,9),(9,23),(31,3)]:
        u=Q(1,2**1074)
        x,y=i*u,j*u
        channel=[[1-x,x],[1-y,y]]
        examples[f'dust{i}']=problem([[move(channel=channel)],blank,guess])
    for k in (20,27,36,44):
        scale=2**k
        step=Q(scale,2**52)
        alt=-step*Q(7,8)
        # Negative of the prior case with reversed state probabilities.
        examples[f'signed{k}']=problem([[move(alt,alt),move(3*scale,-scale-step)]],Q(1,4))
    for k in (12,16):
        amount=2**k
        delta=Q(amount,2**53)
        examples[f'latePay{k}']=problem([[move(-amount,-amount)],blank,[move(amount,amount)]],g=[delta,delta])
    for gap in [-1,0,1]:
        cost=Q(5,16)+Q(gap,2**26)
        p=Q(13,16)
        listen=move(-cost,-cost,[[1-p,p],[p,1-p]])
        examples[f'lag{gap}']=problem([[listen,move()],blank,blank,guess])
    return examples
