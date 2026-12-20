import random,json,sys,hashlib
from pathlib import Path
R=random.Random(75101)
cases=[]
def add(label,init,gamma,end,T,terminal=(),external=False):
 cases.append(dict(label=label,initial=init,gamma=gamma,salvage=end,rows=T,terminal=terminal,external=external))
def d(i,r):return [[i,1,r]]
def coin(a,b):return [[0,'1/2',a],[1,'1/2',b]]
def simple(name,rewards):add(name,[1],1,[0],[[[d(0,k)for k in rewards]]])
simple('negative',[-5,-2])
add('salvage',['1/4','3/4'],0,[-1,3],[])
invest=[[d(0,2),d(1,0)],[d(1,5),d(1,1)]]
add('invest',[1,0],1,[0,0],[invest]*2,external=True)
add('no-future',[1,0],1,[0,0],[[[coin(1,0),coin(0,1)],[coin(1,0),coin(0,1)]]],external=True)
wear=[[[[0,'1/2',2],[1,'1/2',2]],d(0,-3)],[[[1,'1/2',1],[2,'1/2',-4]],d(0,-2)],[d(0,-2)]]
add('replace',[0,1,0],'9/10',[3,1,0],[wear]*3)
add('stopped',[1,0],1,[3,0],[[[d(1,4),d(0,0)],[]]]*2,[1])
add('starts-stopped',[0,1],1,[3,0],[[[d(1,4)],[]]],[1])
add('unreachable',[1,0],1,[0,0],[[[d(0,-2)],[d(1,4),d(1,5)]]])
simple('tie',[1,1])
simple('near-tie',[1,'10000000000001/10000000000000'])
add('tiny',[1,0],1,[0,0],[[[[[0,'999999999999999/1000000000000000',0],[1,'1/1000000000000000',2]]],[d(0,3)]]])
add('zero-discount',[1,0],0,[50,0],[invest]*3)
add('zero-mass',[1,0],1,[9,0],[[[[[0,0,100],[1,1,-1]],d(1,-3)],[d(0,4)]]])
add('cancel',['1/2','1/2'],'1/2',[0,0],[[[coin(80,-80),coin(-2,1)],[coin(7,9),coin(1,0)]]],external=True)
add('nonstationary',[1],1,[5],[[[d(0,9),d(0,-1)]],[[d(0,-1),d(0,9)]]])
add('salvage-choice',[1,0],'1/2',[8,-2],[[[d(1,2),d(0,1)],[d(0,-9),d(1,-3)]]],external=True)
assert len(cases)==16
def probabilities(n):
 a=[R.randrange(1,10)for _ in range(n)]
 return [str(k)+'/'+str(sum(a)) for k in a]
for k in range(64):
 n=2+k%7;h=k%8+1;fixed=k<32;degree=2+(k//2)%2
 def row():
  return [[[[j,q,R.randint(-20,20)]for j,q in enumerate(probabilities(n))]for a in range(degree if fixed else R.randint(1,3))]for s in range(n)]
 add('finite-'+str(k),probabilities(n),['1/2','9/10',1][k%3],[R.randint(-12,12)for j in range(n)],[row()]*h if fixed else [row()for t in range(h)],external=fixed)
protocol=dict(cases=cases,seed=75101,tolerance='1e-10*(1+abs(ref))',gap='unique if > 2*tol, otherwise regret <= tol',ceilings=[64,128,8,1000000,8320,10000000],graph=[8,8,3,4096,1000000],matrix=[[h,n,a,f]for h in [1,8,32]for n in [4,16,64]for a in [2,4]for f in sorted({4,n})],toolbox='49a4e4653b3baea832b333f8623ae832ee7d572815396d9c57356bd64b18d982')
dest=Path(sys.argv[1]);dest.write_bytes(json.dumps(protocol,sort_keys=True).encode());print(hashlib.sha256(dest.read_bytes()).hexdigest())