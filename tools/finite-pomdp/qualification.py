"""Stage 2 only. Deterministic generator, no support for generating confirmation here."""
from random import Random
from fixtures import model,act,encode
from fractions import Fraction as F


def qualification():
    def simplex(n):
        counts=[rng.randint(1,9) for _ in range(n)]
        return [F(x,sum(counts)) for x in counts]
    for i in range(48):
        rng=Random(3030200+i)
        group=i//16
        n=2+i%2
        horizon=(2+i%2,3,3+i%2)[group]
        rows=[]
        for t in range(horizon):
            actions=[]
            for a in range(2):
                transition=[simplex(n) for _ in range(n)]
                z=[simplex(2) for _ in range(n)]
                if group==1:
                    # Last column models informative silence.
                    z=[simplex(3) for _ in range(n)]
                if group==2:
                    z[0]=[F(0),F(1)]
                    if (t+a)%2:
                        transition[0]=[0]*(n-1)+[1]
                actions.append(act(transition,z,[[rng.randint(-6,5) for j in range(n)]
                                                 for s in range(n)]))
            rows.append(actions)
        m=model(rows,gamma=[F(1,2),F(3,4),1][i%3],g=[rng.randint(-2,3) for _ in range(n)])
        m['b']=simplex(n)
        yield encode(m)
