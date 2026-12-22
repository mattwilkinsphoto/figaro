"""Reproducible test-only repair driver. No candidate code or runtime imports."""
from pathlib import Path
import sys
from fractions import Fraction as F
from confirm import validate,read,sha
from panel import write,encode,digest
from controls import compare_external
from qualify import records

HERE=Path(__file__).resolve().parent


def regression_lock(old,failed,d):
    validate(old,failed)
    assert sha(failed/'seal.json')=='9028d0318e13eeddaa34002439a07931f1f9349b50cde01c088a6ecc907ae913'
    assert sha(failed/'fresh.json')=='f0a7a5da7323440a7d027126fb2df24dbd2f7226d7c687d01ceb5e9da4f564ba'
    assert sha(d/'bounded.jar')=='9cc7163f344561f8648fc6bf3578e19d79cce49c90bc870f5d229b2bec622f00'
    assert digest(HERE/'MassSearch.scala')=='e96734547f50783eebb88e0f43f3234257a6290eff8e97627e9165f15bfb3709'
    names=['MassSearch.scala','ProductCheck.scala','repair_harness.py','repair_analysis.py',
           'repair_lock.py','../../docs/POMDP_REPAIR_PROTOCOL.md']
    return dict(sources={n:digest(HERE/n) for n in names},binary=sha(d/'bounded.jar'),
                harness=sha(d/'QualifyBeliefs.scala'),previous=sha(failed/'seal.json'),
                references=[sha(old/'reference.json'),sha(failed/'fresh.json')])


def check(old,failed,d):
    assert read(d/'regression-lock.json')==regression_lock(old,failed,d)
    out=d/'retained'
    report=read(out/'confirmation.json')
    assert not report['failed'] and report['decision']=='API REVIEW ONLY'
    assert len(report['results'])==150 and len(report['probes'])+len(report['extraRefusals'])==37
    refs=read(old/'reference.json')
    assert len(compare_external({k:dict(v=F(v['v']),q=list(map(F,v['q']))) for k,v in refs.items()},d/'external.txt'))==9
    raw=records(out/'candidate.txt')
    before=records(d/'baseline.txt')
    original=records(failed/'candidate.txt')
    assert all(before[k][1]==original[k][1] for k in original)
    for k in ['cancel12','cancel24','cancel40']:
        assert raw[k][1]['r'][1]==1 and before[k][1]['r'][1]==0
    n=raw['subnormalRatio'][1]['r/0.0']
    assert n[4]==[F(3,8),F(5,8)] and n[1]==1
    assert all(F(r['earned'])==F(r['optimum']) for r in report['results'].values())
    print('PASS 150 retained models, 37 refusals, stationary comparisons and stress decisions')


if __name__=='__main__':
    mode=sys.argv[1]
    old,failed,d=map(Path,sys.argv[2:])
    if mode=='pin':
        write(d/'regression-lock.json',encode(regression_lock(old,failed,d)))
        print(sha(d/'regression-lock.json'))
    else:
        assert mode=='check'
        check(old,failed,d)
