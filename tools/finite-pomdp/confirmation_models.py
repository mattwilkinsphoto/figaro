"""Sealed DEC-03 confirmation inputs. No imports from development generators or planners."""
from fractions import Fraction as Q
from random import Random


def pack(x):
    if isinstance(x,dict):
        return {k:pack(v) for k,v in x.items()}
    if isinstance(x,(list,tuple)):
        return [pack(v) for v in x]
    return str(Q(x))


def generate(seed):
    assert 3030300<=seed<=3030347
    family,index=divmod(seed-3030300,16)
    rng=Random(seed)
    n=2+int(index>=8)
    length=(2+index%2,3,3+index%2)[family]
    # Ordered integer cuts, including zero edges only where explicitly inserted.
    def row(size):
        cuts=[0]+sorted(rng.sample(range(1,32),size-1))+[32]
        return [Q(y-x,32) for x,y in zip(cuts,cuts[1:])]
    states=range(n)
    schedule=[]
    for t in range(length):
        menu=[]
        for a in range(2):
            trans=[row(n) for _ in states]
            observation=[row(2) for _ in states]
            if family==1:
                # Silence is the last symbol, with a state-specific detection failure rate.
                miss=rng.sample(range(1,16),n)
                for j in states:
                    p=Q(miss[j],16)
                    observation[j]=[v*(1-p) for v in observation[j]]+[p] if t==0 else [1-p,p]
            if family==2:
                i=(index+t+a)%n
                trans[i]=[int(j==(i+1+t)%n) for j in states]
                observation[(i+1)%n]=[t%2,1-t%2]
                if t==length-1 and a==0:
                    observation=[[1] for _ in states]
            reward=[[Q(rng.randrange(-19,18),4)+int(j==a)-int(i==t) for j in states] for i in states]
            menu.append(dict(T=trans,Z=observation,R=reward))
        schedule.append(menu)
    return pack(dict(stages=schedule,b=row(n),g=[rng.randrange(-4,5) for _ in states],
                     gamma=[Q(7,8),1,Q(5,8),Q(3,4)][index%4]))


def action(channel,reward=(0,0),flip=False):
    return dict(T=[[int((i!=j)==flip) for j in (0,1)] for i in (0,1)],
                Z=channel,R=[[v,v] for v in reward])


def model(*stages,p=Q(1,2),g=(0,0),discount=1):
    return pack(dict(b=[p,1-p],gamma=discount,g=g,stages=stages))


def challenges():
    silent=[[1],[1]]
    guess=[action(silent,[1,0]),action(silent,[0,1])]
    delay=[action(silent)]
    def listen(x,y):
        return [action([[x,1-x],[y,1-y]])]
    out={}
    for k in [34,80,500]:
        u=Q(1,2**k)
        out[f'rare{k}']=model(listen(5*u,u),delay,guess,p=Q(1,4))
    out['lateSwitch']=model(listen(Q(7,8),Q(1,8)),delay,[action(silent,flip=True)],guess)
    for k in [-1,0,1]:
        cost=Q(3,8)+Q(k,2**30)
        sense=action([[Q(7,8),Q(1,8)],[Q(1,8),Q(7,8)]],[-cost,-cost])
        out[f'delayedCost{k}']=model([action(silent),sense],delay,guess)
    out['splitZero']=model([action([[0,Q(1,3),0,Q(2,3)],[0,0,1,0]])],guess,p=Q(1,7))
    out['sixSteps']=model(delay,delay,listen(Q(2,3),Q(1,3)),delay,delay,guess,discount=Q(3,4))
    # Exact dyadic inputs. Both weighted rewards are large and have opposite signs.
    for power in (12,24,40):
        a=2**power
        edge=Q(1,2**(52-power))
        out[f'cancel{power}']=model([action(silent,[a+edge,-3*a]),
            action(silent,[7*edge/8]*2)],p=Q(3,4))
    # Positive subnormal contributions, neither rounds to zero. Check
    # the conditional posterior even when aggregate utility barely moves.
    unit=Q(1,2**1074)
    out['subnormalRatio']=model(listen(3*unit,5*unit),guess)
    return out


def refusals():
    # Explicit failures tested separately, never an exception list for valid models.
    z=[[1],[1]]
    bad=action([[1,0],[Q(1,2),Q(1,4)]])
    return {
        'badUnseen':('Invalid',model([bad],p=1)),
        'signalOverflow':('Invalid',model([action([[2,-1],[1,0]])])),
        'lostDespiteOtherPath':('Numerical',model([action([[Q(1,2**650),1-Q(1,2**650)],[1,0]])],p=Q(1,2**650))),
        'tooWide':('Limit',model([action([[Q(1,6)]*6]*2)])),
        'excessWork':('Limit',model(*([[action([[Q(1,4)]*4]*2)]*4]*4))),
        'salvageOverflow':('Numerical',model([action(z,[2**1023]*2)],g=[2**1023]*2))
    }


def anchor_encodings():
    """Alternate specification as Bernoulli parameters and conditional payoffs."""
    def binary(p):
        return [Q(p),1-Q(p)]
    def move(r,obs=None,trans=(1,0)):
        return dict(T=list(map(binary,trans)),Z=[[1],[1]] if obs is None else list(map(binary,obs)),
                    R=[v if type(v)==list else [v,v] for v in r])
    half=Q(1,2)
    reset=(half,half)
    yes=(1,0)
    swapped=(0,1)
    menus=[move([int(i==a) for i in (0,1)]) for a in (0,1)]
    sound=Q(85,100)
    doors=[move((-1,-1),binary(sound))]+[move([10-110*int(i==a) for i in (0,1)],reset,reset) for a in (0,1)]
    cases={'tiger'+str(h):model(*([doors]*h),discount=Q(75,100)) for h in range(1,5)}
    for i in range(8):
        t=[('4/5','3/10'),('1/4','3/5')]
        stage=[move((3,-2),binary(Q(6+i%4,10)),t[i%2]),
               move((-1,2+i%3),binary('7/10'),t[1-i%2])]
        cases[f'station{i}']=model(*([stage]*(2+i%2)),p=Q(i+1,10),discount=(half if i<4 else Q(3,4)))
    for name,p in [('Mixed',half),('0',0),('1',1)]:
        reveal=[move([1-i,i],yes,reset) for i in (0,1)]
        cases['reveal'+name]=model(reveal,reveal,p=p)
        cases['coin'+name]=model(menus,p=p)
    cases['late']=model([move([1-i,i],yes) for i in (0,1)])
    for fee in [Q(1,5),Q(1,4),Q(3,10),Q(1,4)-Q(1,10**11),Q(1,4)+Q(1,10**11)]:
        cases['inspect'+str(fee).replace('/','d')]=model(
            [move([-fee]*2,binary(Q(3,4))),move([0,0])],menus)
    for k in range(1,9):
        sense=move([-1,1],None,(Q(k,10),Q(1,3)))
        sense['Z']=[[Q(x,7) for x in r] for r in [[0,2,5],[3,3,1]]]
        wait=move([1,-2],None,swapped)
        last=move([[-2,1],[1,-1]],binary('4/9'),(Q(k,10),Q(1,3)))
        cases[f'depth{k}']=model([sense,wait][::1 if k%2 else -1],menus+[last],
                                 p=Q(k,11),discount=Q(2,3),g=(-2,3))
    for tag,mass in [('silence',[[8,2,0],[2,8,0]]),('split',[[4,4,2],[1,1,8]])]:
        a=move((0,0))
        a['Z']=[[Q(v,10) for v in row] for row in mass]
        cases[tag]=model([a],menus)
    cases.update(zero=model(p=Q(1,4),g=(-2,4)),blind=model(menus,menus,menus),
        swap=model([move([0,0],yes,swapped)],menus,p=Q(3,4)),
        permuted=model([move([0,0],yes,swapped)],menus[::-1],p=Q(1,4)),
        rare=model([move([0,0],(Q(1,10**12),0))],menus),
        discount0=model([move([-2,-1],yes),move([-1,-1],None,swapped)],menus,discount=0,g=(6,7)),
        salvage=model([move([[-5,-2],[-4,-1]],yes,swapped),move([-3,-3],yes)],p=Q(3,4),discount=half,g=(0,4)))
    return cases
