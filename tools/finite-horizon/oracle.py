import sys,json,hashlib,itertools,os
from pathlib import Path
from fractions import Fraction as F
import numpy as np,mdptoolbox
root=Path(sys.argv[1])
manifest=root/'manifest.json'
assert hashlib.sha256(manifest.read_bytes()).hexdigest()=='aded48800acaa5c53f1db93e56a08d41f9f8e6c9adab20a9babf83aebb5e12b8'
data=json.loads(manifest.read_bytes())
assert hashlib.sha256((root/'toolbox.zip').read_bytes()).hexdigest()==data['toolbox']
def oracle(c,small):
 rows=c['rows'];h=len(rows);n=len(c['initial']);g=F(c['gamma'])
 v=[list(map(F,c['salvage']))];Q=[]
 for stage in rows[::-1]:
  scores=[[sum(F(p)*(F(r)+g*v[0][j]) for j,p,r in a)for a in row]for row in stage]
  Q.insert(0,scores)
  v.insert(0,[max(choices,default=F(0))for choices in scores])
 work=0
 if small:
  for t in range(h):
   pairs=[(k,i)for k in range(t,h)for i in range(n)if rows[k][i]]
   best=[[None]*len(row)for row in rows[t]]
   for actions in itertools.product(*(range(len(rows[k][i]))for k,i in pairs)):
    pi=dict(zip(pairs,actions))
    for i in range(n):
     if i in c['terminal']:continue
     stack=[(t,i,F(1),F(0))];total=F(0)
     while stack:
      k,s,payprob,reward=stack.pop()
      if k==h or s in c['terminal']:
       work+=1
       assert work<=100000
       total+=payprob*(reward+g**(k-t)*F(c['salvage'][s]))
      else:
       for j,p,r in rows[k][s][pi[k,s]]:
        if F(p):stack.append((k+1,j,payprob*F(p),reward+g**(k-t)*F(r)))
     m=pi[t,i]
     best[i][m]=max(total,best[i][m])if best[i][m]!=None else total
   assert best==Q[t]
 if c['external']:
  A=len(rows[0][0]);P=np.zeros((A,n,n));R=P.copy()
  for i,row in enumerate(rows[0]):
   for a,es in enumerate(row):
    for j,p,r in es:P[a,i,j]=float(F(p));R[a,i,j]=float(F(r))
  toolbox=mdptoolbox.mdp.FiniteHorizon(P,R,float(g),h,h=np.array(v[-1],dtype=float));toolbox.run()
  for k in range(h+1):
   for i,x in enumerate(v[k]):
    tol=1e-10*(1+abs(float(x)))
    assert abs(toolbox.V[i,k]-float(x))<=tol
    if k<h:assert x-Q[k][i][int(toolbox.policy[i,k])]<=tol
 return dict(name=c['label'],values=v,q=Q,initial=sum(F(p)*x for p,x in zip(c['initial'],v[0])),exhaustive=work,external=c['external'])
res=[oracle(c,i<16)for i,c in enumerate(data['cases'])]
assert len(res)==80 and res[2]['values'][0]==[5,10]and res[2]['values'][1]==[2,5]and res[3]['initial']==F(1,2)
(root/'oracle.json').write_text(json.dumps(res,default=str))
print('controls',len(res),'external',sum(t['external']for t in res),'max paths',max(t['exhaustive']for t in res))
