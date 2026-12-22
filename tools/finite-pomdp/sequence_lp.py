"""Independent one-player perfect-recall LP. No Figaro or tree enumeration code."""
from fractions import Fraction as F

import numpy as np
from scipy.optimize import linprog
from scipy.sparse import coo_matrix


def histories(m,forced):
    # Node record = parent realization variable, chance mass, outgoing variables.
    nodes=[(None,m['b'],[])]
    arcs=[]
    frontier=[0]
    for t,stage in enumerate(m['stages']):
        nxt=[]
        for u in frontier:
            _,mass,out=nodes[u]
            for a,action in enumerate(stage):
                if t==0 and forced is not None and a!=forced:
                    continue
                k=len(arcs)
                out.append(k)
                amounts=[F(0)]*len(mass)
                c=F(0)
                for i,w in enumerate(mass):
                    for j,p in enumerate(action['T'][i]):
                        amounts[j]+=w*p
                        c+=w*p*action['R'][i][j]
                children=[]
                if t+1==len(m['stages']):
                    c+=m['gamma']*sum(x*y for x,y in zip(amounts,m['g'],strict=True))
                else:
                    for col in zip(*action['Z'],strict=True):
                        joint=[x*y for x,y in zip(amounts,col)]
                        if not sum(joint):
                            children.append(None)
                            continue
                        children.append(len(nodes))
                        nxt.append(len(nodes))
                        nodes.append((k,joint,[]))
                arcs.append((a,c*m['gamma']**t,children))
        frontier=nxt
    return nodes,arcs


def optimize(m,forced=None):
    nodes,arcs=histories(m,forced)
    rr=[]; cc=[]; vv=[]
    for i,(parent,_,out) in enumerate(nodes):
        for k in out:
            rr.append(i); cc.append(k); vv.append(1)
        if parent is not None:
            rr.append(i); cc.append(parent); vv.append(-1)
    A=coo_matrix((vv,(rr,cc)),shape=(len(nodes),len(arcs))).tocsr()
    cost=np.array([float(c) for _,c,_ in arcs])
    rhs=np.zeros(len(nodes)); rhs[0]=1
    result=linprog(-cost,A_eq=A,b_eq=rhs,bounds=(0,None),method='highs-ds',
                   options=dict(presolve=True,primal_feasibility_tolerance=1e-10,
                                dual_feasibility_tolerance=1e-10))
    if not result.success:
        raise ArithmeticError(result.message)
    x=result.x
    y=-result.eqlin.marginals
    v=-float(result.fun)
    scale=1+max(abs(v),max(abs(cost)))
    stats=dict(primal=float(max(max(abs(A@x-rhs)),max(-x),0)),
               dual=float(max(0,max(cost-A.T@y))/scale),gap=float(abs(y[0]-v)/scale))
    assert all(0<=s<=1e-8 for s in stats.values()),stats
    # Round nothing in the certificate. Increase infeasible potentials bottom up.
    bound=list(map(lambda t:F.from_float(float(t)),y))
    corrections=0
    for u in reversed(range(len(nodes))):
        threshold=max(arcs[k][1]+sum(bound[i] for i in arcs[k][2] if i is not None)
                      for k in nodes[u][2])
        if bound[u]<threshold:
            bound[u]=threshold
            corrections+=1
    for u,(_,_,out) in enumerate(nodes):
        for k in out:
            assert bound[u]>=arcs[k][1]+sum(bound[i] for i in arcs[k][2] if i is not None)

    def extract(u,t):
        k=max(nodes[u][2],key=lambda k:x[k])
        assert x[k]>1-1e-8
        a,_,edges=arcs[k]
        kids=[None]*len(m['stages'][t][a]['Z'][0]) if not edges else [
            None if i is None else extract(i,t+1) for i in edges]
        return a,tuple(kids)
    return extract(0,0),dict(variables=len(arcs),rows=len(nodes),value=v,upper=bound[0],
                             corrections=corrections,**stats)
