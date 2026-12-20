from fractions import Fraction as F
import sys,json,hashlib
from pathlib import Path
d=Path(sys.argv[1])
manifest=json.loads((d/'manifest.json').read_bytes())
data=json.loads((d/'consumer.log').read_bytes())
assert data['exit']==0
rows=[];rejects=[];cells=[]
for line in data['stdout'].splitlines():
 k,*rest=line.split('|')
 if k=='row':
  h,n,a,f,target,entries,C,ops=map(int,rest[:8])
  g=F(9,10)
  ref=[sum((a-1-j%4)*g**(j-t)for j in range(t,h))+3*g**(h-t)for t in range(h+1)]
  low,high=([F(float(z)) for z in v.split(',')] for v in rest[-2:])
  delta=max(abs(x-y)for v in [low,high]for x,y in zip(v,ref,strict=True))
  assert all(abs(x-y)<=F('1e-10')*(1+abs(y))for v in [low,high]for x,y in zip(v,ref,strict=True))
  assert abs(F(float(rest[8]))-ref[0])<=F('1e-10')*(1+abs(ref[0]))
  assert C==(h+1)*n and entries==(target or n*h*a*f) and ops<=10000000
  rows.append(dict(h=h,n=n,a=a,f=f,target=target,entries=entries,cells=C,ops=ops,value=float(rest[8]),maxError=float(delta),constructionNs=int(rest[9]),validationNs=int(rest[10]),solveNs=int(rest[11]),graphBuildNs=int(rest[12]),inferenceCleanupNs=int(rest[13]),totalNs=int(rest[14]),sumOfHeapPoolPeaks=int(rest[15]),graph=rest[16]))
 elif k=='replacement':
  assert all(abs(float(x)-F(y))<1e-10 for x,y in zip(rest[:3],['-1.606875','1.6225','1.6225'],strict=True))
 elif k=='cells':cells.append(rest)
 elif k=='rejected':rejects.append(list(map(int,rest)))
assert [[r[k]for k in ['h','n','a','f']]for r in rows[:30]]==manifest['matrix']
assert len(rows)==34 and rows[30]['entries']==999999 and rows[31]['entries']==1000000
assert rejects==[[64,128,8,0,1000001],[65,128,8,1,0],[64,129,8,1,0],[64,128,9,1,0]]
assert cells==[['8319','false'],['8320','true'],['8321','true']]
(d/'resources.json').write_text(json.dumps(dict(rows=rows,refused=rejects,cells=cells)))
print('rows',len(rows),'worst error',max(r['maxError']for r in rows),'boundary',rows[31])