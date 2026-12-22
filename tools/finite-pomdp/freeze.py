"""Build once before evaluation. Subsequent executions must verify the pinned files."""
from pathlib import Path
import hashlib
import json
import sys
from fixtures import manifest

HERE=Path(__file__).resolve().parent
INPUTS=['fixtures.py','tiny.py','sequence_lp.py','controls.py','qualification.py',
        'freeze.py','incremental.R','GraphControls.scala','boundaries.py',
        '../../docs/POMDP_VALIDATION_V1.md']


def frozen():
    files={p:hashlib.sha256((HERE/p).read_bytes().replace(b'\r\n',b'\n')).hexdigest()
           for p in INPUTS}
    return dict(protocol='DEC03-v1.1',sha256_lf=files,fixtures=json.loads(manifest()),
                seed=dict(qualification=[3030200,3030247],confirmation=[3030300,3030347],
                          external='13:57:91',figaro=[31,47]),panels=[48,48],
                ceilings=dict(states=8,actions=4,reports=4,horizon=6,nodes=50000,
                              cells=400000,visits=5000000,trees=10000),
                expected_errors=dict(invalid=['row-total','negative','infinite','NaN'],
                  unsupported=['hidden-menu','early-terminal','observed-reward'],
                  impossible=['structural-zero'],numerical=['positive-underflow','overflow'],
                  limit=['tiger6','nodes-minus-one','cells-minus-one','visits-minus-one']))


def verify():
    if not __debug__:
        raise RuntimeError('assertions required')
    raw=(HERE/'manifest.json').read_bytes().replace(b'\r\n',b'\n')
    assert hashlib.sha256(raw).hexdigest()==(HERE/'manifest.sha256').read_text().split()[0]
    data=json.loads(raw)
    assert frozen()==data,'frozen sources or specification changed'
    return data


if __name__=='__main__':
    if sys.argv[1:]==['--create']:
        data=(json.dumps(frozen(),sort_keys=True,separators=(',',':'))+'\n').encode()
        with (HERE/'manifest.json').open('xb') as f:
            f.write(data)
        with (HERE/'manifest.sha256').open('x',encoding='ascii') as f:
            print(hashlib.sha256(data).hexdigest(),' manifest.json',file=f)
    print(verify()['protocol'],len(verify()['fixtures']),'controls')
