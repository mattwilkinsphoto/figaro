"""A2.1 independent row calculations. Never read planner outputs to construct expectations."""
from fractions import Fraction as F
from selection_gate import route
import copy,math
def support(raw,new):
    assert len(raw)==len(new) and all((x>0)==(y>0) for x,y in zip(raw,new))
def row(xs):
    raw=[F.from_float(float(F(x))) for x in xs]
    assert raw and all(0<=x<=1+1e-12 for x in raw)
    total=float(sum(raw))
    assert total>0 and abs(total-1)<=1e-12
    new=[F.from_float(float(x/F(total))) for x in raw]
    support(raw,new)
    return list(map(str,new)),total,float(max(abs(x-y) for x,y in zip(raw,new)))
def canonical(m):
    obj=copy.deepcopy(m)
    changes=[]
    def apply(xs,t,j,a,tag):
        r,total,delta=row(xs)
        if total!=1:changes.append([tag,t,j,a,total,delta])
        return r
    obj['b']=apply(obj['b'],-1,-1,'-','T')
    for t,stage in enumerate(obj['stages']):
        for a,entry in enumerate(stage):
            for tag in ['T','Z']:
                entry[tag]=[apply(xs,t,j,str(a),tag) for j,xs in enumerate(entry[tag])]
    bits,routeFlag=route(obj)
    counts=[sum(c[0]==tag for c in changes) for tag in ('T','Z')]
    return obj,[bits,*counts],sorted(changes),routeFlag
def check(meta,changes,seen):
    assert seen[0]==meta and sorted(seen[1])==changes,(meta,changes,seen)
def audit(models,p):
    rows={}
    for line in p.read_text().splitlines():
        kind,key,*values=line.split()
        if kind=='M':
            assert key not in rows
            rows[key]=[list(map(int,values)),[]]
        else:
            assert kind in ('T','Z')
            t,j,a,total,diff=values
            rows[key][1].append([kind,int(t),int(j),a,float(total),float(diff)])
    assert models.keys()==rows.keys()
    for key,m in models.items():
        _,meta,changes,_=canonical(m)
        check(meta,changes,rows[key])
    return {k:v for k,v in rows.items() if v[1]}
def tests():
    x=['37/125','689/1000','3/200']
    y=['817/1000','39/1000','18/125']
    def reject(f,*args):
        try:f(*args)
        except AssertionError:return
        raise AssertionError('missed negative control')
    assert row(x)[1:]==row(y)[1:]==(math.nextafter(1,0),2**-53)
    assert row(['0','1'])[0]==['0','1']
    model=dict(b=x,stages=[[dict(T=[x,y,x],Z=[y,x,y])]])
    _,meta,changes,_=canonical(model)
    assert meta==[59,4,3] and len(changes)==7
    for i in range(3):
        v=meta.copy();v[i]+=1
        reject(check,meta,changes,[v,changes])
    for i in range(6):
        v=copy.deepcopy(changes)
        v[0][i]=['Z',99,99,'99',1.0,0.0][i]
        reject(check,meta,changes,[meta,v])
    reject(check,meta,changes,[meta,changes[1:]])
    reject(check,meta,changes,[meta,changes+[changes[0]]])
    for values in (['-1','2'],['1','1'],[0,0],['1','1/1000000000']):
        reject(row,values)
    # Verify a support mismatch is caught even though a normalized row inside
    # tolerance cannot normally turn a positive binary64 minimum into zero.
    reject(support,[F(1,2**1074),F(1)],[F(0),F(1)])
    print('PASS 16 negative controls, ordinary and corrected initial, transition and channel rows')
if __name__=='__main__':tests()