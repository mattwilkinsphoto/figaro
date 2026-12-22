"""Frozen A1 confirmation. Run lock, open, reference, verify, then score."""
from pathlib import Path
import sys,traceback,hashlib
from fractions import Fraction as F
from adaptive_gate import passed,log,compare,read,sha,score
from adaptive_models import random_case,challenges
from panel import encode,binary,write,digest
from controls import reference,unpack

def specification(old,prev,ref,d):
    log(d,'validate')
    gate=passed(old,prev,ref,d)
    assert gate=={'pin.json':'87fb301d3892ff582b41f143ec8cb86b911a5e8dd0460f82b3e192e60215b3a7',
      'retained/result.json':'095f20312effca4c9407977dbb65eb6554771738606c6077d91a85e6d813f17d',
      'retained/cost.json':'ef3c40b8851422f9a50955a1b61c4ee22fa43a3e49f0e478374c44e0c8b63f4b'}
    return dict(seeds=[3030600,3030647],counts=[16,16,16,16],gate=gate,
        driver=digest(Path(__file__)),generator=digest(Path(__file__).with_name('adaptive_models.py')))

def panel(ref):
    before=read(ref/'final/models.json')
    gen={'a'+str(i):random_case(i) for i in range(3030600,3030648)}
    stress=challenges()
    groups={'retained':list(before),'tiny':list(gen)[:16],'silence':list(gen)[16:32],
            'asymmetric':list(gen)[32:],'stress':list(stress)}
    assert len(stress)==16 and len(gen)==48
    m=before|gen|stress
    for ob in m.values():
        for row in [ob['b']]+[r for stage in ob['stages'] for act in stage for tag in ('T','Z') for r in act[tag]]:
            assert min(map(F,row))>=0 and sum(map(F,row))==1
    lines=list(binary(m))
    assert len(m)==len({encode(v) for v in m.values()})==len({s.split(' ',1)[1] for s in lines})==336
    assert min(range(3030600,3030648))>3030547
    return {'panel.txt':'\n'.join(lines),'models.json':encode(m),'groups.json':encode(groups),
        'hashes.json':encode({k:hashlib.sha256(encode(x).encode()).hexdigest() for k,x in m.items()})}

def run(mode,old,prev,ref,d):
    out=d/'final'
    spec=specification(old,prev,ref,d)
    if mode=='lock':
        write(out/'lock.json',encode(spec))
        print('Locked',sha(out/'lock.json'))
        return
    assert read(out/'lock.json')==spec
    files=panel(ref)
    if mode=='open':
        for name,content in files.items():
            write(out/name,content)
        write(out/'seal.json',encode({k:sha(out/k) for k in [*files,'lock.json']}))
    assert all((out/k).read_text()==v+'\n' for k,v in files.items())
    assert read(out/'seal.json')=={k:sha(out/k) for k in [*files,'lock.json']}
    print('Sealed 336 unique tables',sha(out/'seal.json'))
    m=read(out/'models.json')
    g=read(out/'groups.json')
    if mode=='reference':
        # R1.1 scorer loads its last reference tranche from this location.
        answers=read(ref/'final/fresh.json')
        failures={}
        for k,obj in m.items():
            if k not in g['retained']:
                try:
                    answers[k]=reference(unpack(obj))
                    print(k,len(answers[k]['histories']),answers[k]['trees'],flush=True)
                except Exception:
                    failures[k]=traceback.format_exc()
        write(out/'fresh.json',encode(answers))
        write(out/'reference_errors.json',encode(failures))
        assert not failures and len(answers)==125, failures.keys()
        assert all(answers[k]['trees']>0 for k in g['tiny'])
        print('Reference pass 64',sha(out/'fresh.json'))
    elif mode in ('verify','score'):
        assert 'Reference pass 64 '+sha(out/'fresh.json') in log(d,'oracle')['stdout']
        assert not read(out/'reference_errors.json')
        if mode=='score':
            score(old,prev,ref,out)
            assert len(read(out/'result.json')['results'])==336
            gen=g['tiny']+g['silence']+g['asymmetric']
            compare(ref,d,out,['exact','candidate','candidate2','exact2','exact3','candidate3'],
              {'all':list(m),'short':gen[::2],'long':gen[1::2],'stress':g['stress'],'fresh':gen+g['stress']})
    else:
        assert mode=='open'

if __name__=='__main__':
    run(sys.argv[1],*map(Path,sys.argv[2:]))