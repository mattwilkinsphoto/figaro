"""Analytical support, capacity and refusal controls, not a runtime model validator."""
from fractions import Fraction as F
import sys
import math
from freeze import verify


def bounds(n, menus):
    nodes=level=1
    visits=0
    for actions in menus:
        dense=sum(n*n+n*o for o in actions)
        visits+=(1+level)*dense
        level*=sum(actions)
        nodes+=level
    return (nodes,n*nodes,visits)


def probes():
    spec=verify()
    caps=spec['ceilings']
    limits=tuple(caps[x] for x in ('nodes','cells','visits'))
    def refused(m,c):
        return any(x>y for x,y in zip(m,c,strict=True))
    b=bounds(2,[[2]*3]*4)
    assert b==(1555,3110,24*(4+1+6+36+216))
    for i,label in enumerate(('nodes','cells','visits')):
        for offset in [-1,0,1]:
            c=list(limits)
            c[i]=b[i]+offset
            assert refused(b,c)==(offset<0)
    for h,expected in [(4,1555),(5,9331),(6,55987)]:
        q=bounds(2,[[2]*3]*h)
        assert q[0]==expected and refused(q,limits)==(h==6)
        print('Tiger',h,q)
    for bad in [[.2,.2],[-.1,1.1],[float('inf'),0],[float('nan'),1]]:
        assert not (all(math.isfinite(x) and x>=0 for x in bad) and abs(sum(bad)-1)<=1e-12)
    for x in [1e-200,0.0]:
        exact=F.from_float(x)*F.from_float(1e-200)
        assert x*1e-200==0.0 and (exact>0)==(x!=0.0)
    assert math.isinf(sys.float_info.max+sys.float_info.max)
    print('PASS structural bounds, invalid rows and representability witnesses')


if __name__=='__main__':
    probes()
