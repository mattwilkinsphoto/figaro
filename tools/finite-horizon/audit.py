from fractions import Fraction as F
import json,sys,math,hashlib
from pathlib import Path
d=Path(sys.argv[1]);tag=sys.argv[2]
assert hashlib.sha256((d/'manifest.json').read_bytes()).hexdigest()=='aded48800acaa5c53f1db93e56a08d41f9f8e6c9adab20a9babf83aebb5e12b8'
cases=json.loads((d/'manifest.json').read_bytes())['cases']
refs=json.loads((d/'oracle.json').read_bytes())
log=json.loads((d/(tag+'.log')).read_bytes());assert not log['exit']
report=[]
for c,r,line in zip(cases,refs,log['stdout'].splitlines(),strict=True):
 name,v0,vals,choices,scores,graph,norm,correction,gaps=line.split('|')
 assert name==c['label']==r['name']
 def nums(s):return list(map(float,s.split(',')))if s else []
 errors=[];regrets=[];bell=[];ties=0;diff=0
 def check(got,x):
  delta=abs(F(got)-F(x));assert delta<=F('1e-10')*(1+abs(F(x))),(name,got,x)
  errors.append(float(delta))
 check(float(v0),r['initial'])
 n=len(c['initial']);V=nums(vals);pi=choices.split(',')if choices else [];Q=iter(nums(scores))
 assert len(V)==n*len(r['values'])and len(pi)==n*len(c['rows'])
 for x,y in zip(V,[j for row in r['values']for j in row],strict=True):check(x,y)
 for t,rows in enumerate(r['q']):
  for i,qs in enumerate(rows):
   exp=list(map(F,qs));a=pi[t*n+i]
   if not exp:assert a=='-';continue
   a=int(a);assert 0<=a<len(exp)
   num=[]
   for x in exp:
    g=next(Q);check(g,x);num.append(g)
   assert a==num.index(max(num))
   best=max(exp);tol=F('1e-10')*(1+abs(best));gap=(best-sorted(exp)[-2])if len(exp)>1 else None
   assert best-exp[a]<=tol
   diff+=a!=exp.index(best)
   if gap is not None and gap<=2*tol:ties+=1
   else:assert exp[a]==best
   b=max(sum(float(F(p))*(float(F(w))+float(F(c['gamma']))*V[n*(t+1)+j])for j,p,w in action)for action in c['rows'][t][i])
   check(b,r['values'][t][i]);bell.append(abs(b-V[t*n+i]))
 assert next(Q,None)==None
 value=list(map(F,c['salvage']));count=[1]*n
 for t in reversed(range(len(c['rows']))):
  def row(i):return c['rows'][t][i][int(pi[t*n+i])]
  value=[F(0)if i in c['terminal']else sum(F(p)*(F(w)+F(c['gamma'])*value[j])for j,p,w in row(i))for i in range(n)]
  count=[1 if i in c['terminal']else sum(count[j]for j,p,w in row(i)if F(p))for i in range(n)]
  for i,g in enumerate(value):
   regret=F(r['values'][t][i])-g
   assert 0<=regret<=F('1e-10')*(1+abs(F(r['values'][t][i])))
   regrets.append(float(regret))
 paths=sum(count[i]for i,p in enumerate(c['initial'])if F(p))
 if paths>1000:assert graph=='Limit(Paths or factor work)'
 else:check(float(graph),r['initial'])
 report.append(dict(name=name,error=max(errors),residual=max(bell,default=0),regret=max(regrets,default=0),disagreements=diff,ambiguous=ties,paths=paths,graph=graph,corrections=int(norm),maxChange=float(correction),gapFlags=int(gaps)))
(d/(tag+'.json')).write_text(json.dumps(report))
print(len(report),{k:max(t[k]for t in report)for k in ['error','regret','residual','maxChange']},{k:sum(t[k]for t in report)for k in ['disagreements','ambiguous','corrections']},sum(t['paths']<=1000 for t in report))