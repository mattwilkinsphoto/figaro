"""Lock DEC-03 inputs and references before a single confirmation run."""
from pathlib import Path
from fractions import Fraction as F
import hashlib
import sys
import json

from freeze import verify
from confirmation_models import anchor_encodings, generate, challenges, refusals
from panel import encode, binary, write, digest
from controls import reference, unpack, compare_external

root=Path(__file__).resolve().parent
new=['confirmation_models.py','confirm.py','confirm_check.py','../../docs/POMDP_CONFIRMATION.md']
previous='224cee95e20db6b25f6f08a1cd8219c2914cde0e2d6903767205874bd372a440'


def sha(p):
    return hashlib.sha256(p.read_bytes()).hexdigest()


def read(p):
    return json.loads(p.read_bytes())


def pinned(old):
    manifest=verify()
    assert sys.version_info[:2]==(3,12)
    assert sha(old/'inputs.json')==previous
    names=read(old/'inputs.json')['inputs']
    for file in ('pin.json','candidate.jar','reference.json','inputs.txt','cases.json','adverse.txt'):
        assert sha(old/file)==names[file],file
    pin=read(old/'pin.json')
    assert sha(old/'candidate.jar')==pin['jar']
    assert all(digest(root/name)==h for name,h in pin['sources'].items())
    assert anchor_encodings()==manifest['fixtures']
    assert manifest['seed']['confirmation']==[3030300,3030347]
    assert manifest['seed']['qualification'][1]<3030300
    return dict(stage2=pin,inventory=previous,confirmation={s:digest(root/s) for s in new},
                seeds=[3030300,3030347],strata=[16]*3)


def materialize(old):
    controls=read(old/'cases.json')
    assert len(controls)==89 and all(controls[k]==v for k,v in anchor_encodings().items())
    reserved={f'c{i}':generate(i) for i in range(3030300,3030348)}
    stress=challenges()
    invalid=refusals()
    models=controls|reserved|stress
    assert len(reserved)==48 and len(stress)==13 and len(invalid)==6
    assert len(models)==150 and len(set(map(encode,models.values())))==150
    assert len(set(line.split(' ',1)[1] for line in binary(models)))==150
    for m in models.values():
        assert sum(map(F,m['b']))==1
        for stage in m['stages']:
            for a in stage:
                for tag in ('T','Z'):
                    for row in a[tag]:
                        assert sum(map(F,row))==1 and min(map(F,row))>=0
    groups={'retained':list(controls),'stress':list(stress)}
    for i,k in enumerate(['tiny','silence','asymmetric']):
        groups[k]=list(reserved)[i*16:i*16+16]
    return {'models.json':encode(models),'panel.txt':'\n'.join(binary(models)),
            'groups.json':encode(groups),'invalid.json':encode(invalid),
            'reject.txt':'\n'.join(binary({k:m for k,(_,m) in invalid.items()})),
            'hashes.json':encode({k:hashlib.sha256(encode(m).encode()).hexdigest() for k,m in models.items()})}


def validate(old,out):
    assert pinned(old)==read(out/'lock.json')
    parts=materialize(old)
    assert all((out/name).read_text(encoding='utf8')==value+'\n' for name,value in parts.items())
    assert read(out/'seal.json')=={n:sha(out/n) for n in [*parts,'lock.json']}
    print('Verified Stage 2 identity, 41 anchor encodings and 150 distinct cases. Seal',sha(out/'seal.json'))


def references(old,out):
    refs=read(old/'reference.json')
    ext=compare_external({k:dict(v=F(v['v']),q=list(map(F,v['q']))) for k,v in refs.items()},out/'external.txt')
    assert len(ext)==9
    rows=read(out/'models.json')
    failures={}
    for key in sorted(rows.keys()-refs.keys()):
        try:
            r=reference(unpack(rows[key]))
            refs[key]=r
            print('exact',key,len(r['histories']),r['trees'],flush=True)
        except Exception as e:
            import traceback
            failures[key]=traceback.format_exc()
            print('reference failed',key,repr(e),flush=True)
    write(out/'fresh.json',encode({k:v for k,v in refs.items() if k not in read(out/'groups.json')['retained']}))
    write(out/'reference_errors.json',encode(failures))
    assert not failures and refs.keys()==rows.keys()
    print('All 61 fresh references and nine R controls passed')


if __name__=='__main__':
    mode,old,out=sys.argv[1],Path(sys.argv[2]),Path(sys.argv[3])
    if mode=='lock':
        write(out/'lock.json',encode(pinned(old)))
        print('Locked without opening panel',sha(out/'lock.json'))
    elif mode=='open':
        assert pinned(old)==read(out/'lock.json')
        text=materialize(old)
        for name,s in text.items():
            write(out/name,s)
        write(out/'seal.json',encode({n:sha(out/n) for n in [*text,'lock.json']}))
        validate(old,out)
    else:
        validate(old,out)
        if mode=='references':
            references(old,out)
        else:
            assert mode=='verify'
