"""S1.1 reference transport only. Preserve failed S1 and require byte-identical re-evaluation."""
from pathlib import Path
import sys
from selection_study import read,sha,digest,log,write,encode,oracle
from selection_gate import run as validate,retained,assess,decision,sealed
from selection_fresh import generate,challenges,pairs

def run(mode,old,prev,ref,a,d):
    validate('verify',old,prev,ref,a,d)
    out=d/'final'
    log(d,'retainedScore')
    assert sha(out/'lock.json')=='5797f8930bbb0978aba5537414708e8f44daa01f462f32d3580ea9d96a27934d'
    assert sha(out/'seal.json')=='5875523a8dc79646e2fb925e0401c72ecd61557362a07b7ef06022a2b5a68131'
    spec=read(out/'lock.json')
    assert all(sha(d/k)==v for k,v in spec['gates'].items())
    assert all(digest(Path(__file__).with_name(k))==v for k,v in spec['sources'].items())
    failed=read(d/'finalOracle.log')
    assert sha(d/'finalOracle.log')=='0401dc24f2aaa832827f6285d58081bea36a58a89119cf3311d0d955b640615b'
    assert failed['exit']==1 and 'FileExistsError' in failed['stderr'] and 'reference_errors.json' in failed['stderr']
    assert not read(out/'reference_errors.json') and 'References 124 '+sha(out/'new.json') in failed['stdout']
    assert sha(out/'fresh.json')=='9807f1964ca6ebcf07eee711d5603802d6bc92a13338071e3918d54bf56716e5'
    _,before,_=retained(a,d)
    regular={'s'+str(i):generate(i) for i in range(3030800,3030848)}
    stress=challenges()
    bases,matched,g=pairs()
    m=before|regular|stress|matched
    assert len(before)==396 and len(m)==520 and len(stress)==16 and len(matched)==60 and len(bases)==12
    g.update(retained=list(before),tiny=list(regular)[:16],silence=list(regular)[16:32],
        asymmetric=list(regular)[32:],stress=list(stress),matched=list(matched),
        fresh=list(regular)+list(stress)+list(matched))
    sealed(out,m,g,bases,7307,False)
    check=d/'oracleReplay'
    pin=encode(dict(driver=digest(Path(__file__)),lock=sha(out/'lock.json'),seal=sha(out/'seal.json'),
                    errorLog=sha(d/'finalOracle.log'),priorOutput=sha(out/'new.json')))
    if mode=='lock':
        assert not (out/'selector1.txt').exists()
        write(check/'pin.json',pin)
        print('S1.1 transport locked',sha(check/'pin.json'))
        return
    assert (check/'pin.json').read_text()==pin+'\n'
    if mode=='reference':
        oracle(check,m,before)
    assert not read(check/'reference_errors.json')
    assert sha(check/'new.json')==sha(out/'new.json')
    extra=read(check/'new.json')
    assert len(extra)==124 and all(extra[k]['trees']>0 for k in g['tiny'])
    assert read(out/'fresh.json')==read(a/'final/fresh.json')|read(d/'matched/new.json')|extra
    print('Verified 124 references byte-identical',sha(check/'new.json'))
    if mode=='reference': return
    assert 'Verified 124 references byte-identical '+sha(check/'new.json') in log(d,'oracleReplay')['stdout']
    if mode=='score':
        assess(old,prev,ref,a,d,out)
        decision(out)
    else:
        assert mode=='verify'

if __name__=='__main__':
    run(sys.argv[1],*map(Path,sys.argv[2:]))