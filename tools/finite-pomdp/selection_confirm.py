"""S1 held-out confirmation. No driver changes after lock."""
from selection_gate import (lock,read,sha,log,encode,write,digest,Path,sys,retained,
    sealed,prepare_refs,assess,decision)
from selection_study import oracle
from selection_fresh import generate,challenges,pairs

def run(mode,old,prev,ref,a,d):
    assert lock(old,prev,ref,a,d)==read(d/'pin.json')
    log(d,'retainedScore')
    checks={'pin.json':'d6614f4092ae7f52c882ec559949ffdd5ef52046758481e19d6ed73253f18339',
       'retained/result.json':'64a79877d510b78f95235f7ecbbb813a699e83892434ea7a0611d3bbc0557601',
       'retained/cost.json':'339952024eed629dad149c47365a922429a4468257fb74ea2066982475296987'}
    assert all(sha(d/k)==v for k,v in checks.items())
    out=d/'final'
    spec=dict(gates=checks,sources={k:digest(Path(__file__).with_name(k)) for k in
         ['selection_fresh.py','selection_confirm.py']},seeds=[[3030800,3030847],[3030900,3030911]],
         counts=[396,16,16,16,16,60])
    if mode=='lock':
        write(out/'lock.json',encode(spec))
        print('Locked',sha(out/'lock.json'))
        return
    assert read(out/'lock.json')==spec
    _,before,_=retained(a,d)
    assert len(before)==396
    assert not set(range(3030800,3030848)) & set(range(3030200,3030712))
    regular={'s'+str(i):generate(i) for i in range(3030800,3030848)}
    stress=challenges()
    bases,matched,g=pairs()
    m=before|regular|stress|matched
    assert len(m)==520 and len(stress)==16 and len(matched)==60 and len(bases)==12
    g.update(retained=list(before),tiny=list(regular)[:16],silence=list(regular)[16:32],
        asymmetric=list(regular)[32:],stress=list(stress),matched=list(matched),
        fresh=list(regular)+list(stress)+list(matched))
    sealed(out,m,g,bases,7307,mode=='open')
    if mode=='reference':
        oracle(out,m,before)
        extra=read(out/'new.json')
        assert len(extra)==124 and all(extra[k]['trees']>0 for k in g['tiny'])
        prepare_refs(a,d,out,extra)
    elif mode in ('verify','score'):
        assert sha(out/'new.json') in log(d,'finalOracle')['stdout']
        if mode=='score':
            assess(old,prev,ref,a,d,out)
            decision(out)
    else:
        assert mode=='open'

if __name__=='__main__':
    run(sys.argv[1],*map(Path,sys.argv[2:]))