"""DEC-03 Stage 1. Exact rational data, no Figaro or solver imports."""
from fractions import Fraction as F
import json

I = [[1,0],[0,1]]
U = [['1/2','1/2']]*2
W = [[0,1],[1,0]]
N = [[1],[1]]


def act(t, z, r):
    return dict(T=t, Z=z, R=[[v,v] if not isinstance(v,list) else v for v in r])


def model(rows, p='1/2', gamma=1, g=(0,0)):
    return dict(b=[p,1-F(p)], stages=rows, gamma=gamma, g=list(g))


def sensor(p):
    return [[p,1-F(p)],[1-F(p),p]]


def fixed(rows, h, **kw):
    return model([rows]*h, **kw)


def controls():
    tiger=[act(I,sensor('17/20'),[-1,-1]),act(U,U,[-100,10]),act(U,U,[10,-100])]
    cases={'tiger'+str(h):fixed(tiger,h,gamma='3/4') for h in range(1,5)}
    for i in range(8):
        # Separate stationary controls, all positive, no reset semantics.
        trans=[[['4/5','1/5'],['3/10','7/10']],
               [['1/4','3/4'],['3/5','2/5']]]
        rows=[act(trans[i%2],sensor(F(6+i%4,10)),[3,-2]),
              act(trans[1-i%2],sensor('7/10'),[-1,2+i%3])]
        cases['station'+str(i)]=fixed(rows,2+i%2,p=F(1+i,10),gamma=('1/2','3/4')[i//4])
    guess=[act(I,N,[1,0]),act(I,N,[0,1])]
    for p in [0,1,'1/2']:
        cases['coin'+('Mixed' if p=='1/2' else str(p))]=model([guess],p)
    cases['late']=model([[act(I,I,[1,0]),act(I,I,[0,1])]])
    for cost in ('1/5','1/4','3/10','24999999999/100000000000','25000000001/100000000000'):
        cases['inspect'+str(cost).split('/')[0]+'d'+str(cost).split('/')[1]]=model([
            [act(I,sensor('3/4'),[-F(cost)]*2),act(I,N,[0,0])],guess])
    cases['swap']=model([[act(W,I,[0,0])],guess],p='3/4')
    cases['silence']=model([[act(I,[['4/5','1/5',0],['1/5','4/5',0]],[0,0])],guess])
    cases['split']=model([[act(I,[['2/5','2/5','1/5'],['1/10','1/10','4/5']],[0,0])],guess])
    cases['blind']=model([guess]*3)
    cases['zero']=model([],p='1/4',g=(-2,4))
    cases['discount0']=model([[act(I,I,[-2,-1]),act(W,N,[-1,-1])],guess],gamma=0,g=(6,7))
    cases['salvage']=model([[act(W,I,[[-5,-2],[-4,-1]]),act(I,I,[-3,-3])]],
                            p='3/4',gamma='1/2',g=(0,4))
    cases['rare']=model([[act(I,[['1/1000000000000','999999999999/1000000000000'],[0,1]],[0,0])],guess])
    for p in (0,1,'1/2'):
        reveal=[act(U,I,[1,0]),act(U,I,[0,1])]
        cases['reveal'+('Mixed' if p=='1/2' else str(p))]=model([reveal,reveal],p)
    cases['permuted']=model([[act(W,I,[0,0])],guess[::-1]],p='1/4')
    # Revision 1.1 extra controls. Unequal menu and alphabet sizes at different depths.
    for j in range(1,9):
        mix=[[F(j,10),F(10-j,10)],[F(1,3),F(2,3)]]
        probe=act(mix,[[0,'2/7','5/7'],['3/7','3/7','1/7']],[-1,1])
        wait=act(W,N,[1,-2])
        final=guess+[act(mix,sensor('4/9'),[[-2,1],[1,-1]])]
        cases['depth'+str(j)]=model([[probe,wait] if j%2 else [wait,probe],final],
                                    p=F(j,11),gamma=F(2,3),g=(-2,3))
    return cases


def encode(data):
    if isinstance(data,list):
        return [encode(v) for v in data]
    if isinstance(data,dict):
        return {k:encode(v) for k,v in data.items()}
    return str(F(data))


def manifest():
    return json.dumps(encode(controls()),sort_keys=True,separators=(',',':'))+'\n'


if __name__=='__main__':
    print(manifest(),end='')
