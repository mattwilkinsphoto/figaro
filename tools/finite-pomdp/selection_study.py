"""S1 study. Reference and timing controls shared by the three stages."""
from pathlib import Path
import sys,traceback,zipfile,hashlib,json
from fractions import Fraction as F
from statistics import median
from random import Random
from panel import write,encode,binary,digest
from adaptive_gate import trace,times,read,sha,log
from adaptive_confirm import run as check_prior
from controls import reference,unpack
from confirm_check import check_paths
from repair_replay import binary_check
from qualify import records,inspect
from selection_matched import matched,grids

src=Path(__file__).resolve().parent
def validate(old,prev,ref,a,d):
    check_prior('verify',old,prev,ref,a)
    assert read(a/'final/result.json')['failures']=={}
    for name in ['analysis','primitives','graph','external']:
        log(d,name)
    assert sha(a/'adaptive.jar')=='f5e97a2be1f88720e05155eec15c55da8b8a3732ba4179514aafdccf78c401c6'
    assert sha(ref/'bounded.jar')=='9cc7163f344561f8648fc6bf3578e19d79cce49c90bc870f5d229b2bec622f00'
    assert sha(d/'pairs.txt')==sha(a/'pairs.txt')

def controls(old,prev,ref,a,d,z):
    validate(old,prev,ref,a,d)
    assert sha(z)=='476ba179597890a058b2a68886a626a5c0f3abd927a04ca2daf25f99bb1e6579'
    with zipfile.ZipFile(z) as archive:
        for line in archive.read('SHA256SUMS').decode().splitlines():
            h,file=line.split('  ',1)
            assert hashlib.sha256(archive.read(file)).hexdigest()==h
            if file.startswith('repo/tools/finite-pomdp/') and not file.endswith('README.md'):
                assert sha(src/Path(file).name)==h
            if file.startswith('evidence/final/') or file in ('evidence/Adaptive.scala','evidence/adaptive.jar'):
                assert sha(a/file[9:])==h
    names=['selection_study.py','selection_matched.py','../../docs/POMDP_SELECTION_PROTOCOL.md']
    write(d/'stage1.json',encode(dict(files={k:digest(src/k) for k in names},prior=sha(z))))
    print('PASS previous archive and frozen controls',sha(d/'stage1.json'))

def sealed(out,m,g,bases,seed,create):
    order=sorted(m)
    Random(seed).shuffle(order)
    for obj in m.values():
        for row in [obj['b']]+[r for s in obj['stages'] for a in s for kind in ('T','Z') for r in a[kind]]:
            assert min(map(F,row))>=0 and sum(map(F,row))==1
    lines=list(binary({k:m[k] for k in order}))
    assert len(m)==len(set(map(encode,m.values())))==len({s.split(' ',1)[1] for s in lines})
    dataset={'models.json':encode(m),'groups.json':encode(g),'panel.txt':'\n'.join(lines),'bases.json':encode(bases),
      'hashes.json':encode({k:hashlib.sha256(encode(x).encode()).hexdigest() for k,x in m.items()})}
    if create:
        for name,data in dataset.items():
            write(out/name,data)
        write(out/'seal.json',encode({k:sha(out/k) for k in dataset}))
    assert all((out/name).read_text()==data+'\n' for name,data in dataset.items())
    assert read(out/'seal.json')=={k:sha(out/k) for k in dataset}
    print('Sealed',len(m),'models',sha(out/'seal.json'))

def oracle(out,m,before):
    answers,errors={},{}
    for k,obj in m.items():
        if k not in before:
            try:
                answers[k]=reference(unpack(obj))
                print(k,len(answers[k]['histories']),answers[k]['trees'],flush=True)
            except Exception:
                errors[k]=traceback.format_exc()
    write(out/'reference_errors.json',encode(errors))
    write(out/'new.json',encode(answers))
    assert not errors and len(answers)==len(m)-len(before),errors.keys()
    print('References',len(answers),sha(out/'new.json'))

def measurements(out,groups,methods):
    ids=read(out/'models.json')
    stamp=trace(out/'exact1.txt')
    groups=dict(groups,all=list(ids))
    runs={}
    for method in methods:
        run=[]
        for i in range(1,4):
            label=method+str(i)
            p=out/(label+'.txt')
            assert trace(p)==stamp,label
            t=times(p)
            assert t.keys()==ids.keys()
            info=json.loads(log(out.parent,out.name+label)['stdout'])
            def results(keys):
                return dict(solveUs=median(t[k][3] for k in keys),prepareUs=median(t[k][1] for k in keys),
                  workflowMs=sum(t[k][1]+t[k][3]+t[k][4] for k in keys)/1000)
            run.append(dict(wall=info['seconds'],peakMiB=info['peakWorkingSetBytes']/2**20,
                           groups={g:results(keys) for g,keys in groups.items()}))
        runs[method]=run
    stats={g:{method:{metric:median(r['groups'][g][metric] for r in rr)
            for metric in ['solveUs','prepareUs','workflowMs']} for method,rr in runs.items()} for g in groups}
    process={method:{metric:median(r[metric] for r in rr) for metric in ['peakMiB','wall']} for method,rr in runs.items()}
    for g,v in stats.items():
        print(g,[(key,round(x['workflowMs'],3)) for key,x in v.items()])
    write(out/'cost.json',encode(dict(trace=stamp,runs=runs,groups=stats,process=process)))

def stage1(mode,old,prev,ref,a,d):
    validate(old,prev,ref,a,d)
    assert all(digest(src/k)==v for k,v in read(d/'stage1.json')['files'].items())
    out=d/'matched'
    b,m,g=matched()
    assert len(m)==60
    sealed(out,m,g,b,7107,mode=='open')
    if mode=='reference':
        oracle(out,m,{})
    elif mode in ['score','verify']:
        assert sha(out/'new.json') in log(d,'matchedOracle')['stdout']
        if mode=='verify': return
        ans=read(out/'new.json')
        data=records(out/'exact1.txt')
        checks={}
        for k,obj in m.items():
            r=check_paths(obj,ans[k],data[k])
            assert not r['issues']
            r['frozen']=inspect(unpack(obj),ans[k],data[k])
            assert F(r['frozen']['replayed'])==r['earned']
            r['binaryNodes']=binary_check(obj,data[k])
            checks[k]=r
        write(out/'checked.json',encode(checks))
        measurements(out,g,['exact','adaptive'])
        print('PASS all 60 matched designs and independent replay')
    else:
        assert mode=='open'

if __name__=='__main__':
    args=list(map(Path,sys.argv[2:]))
    if sys.argv[1]=='controls':
        controls(*args)
    else:
        stage1(sys.argv[1],*args)
