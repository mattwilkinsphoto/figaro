"""Generate only the v1.1 Stage 2 inputs and independently qualify their references."""
from fractions import Fraction as F
import hashlib
import json
from pathlib import Path
import sys
from freeze import verify
from qualification import qualification
from controls import unpack, reference, anchors, compare_external

PIN='857da76c977c23de380e8b562e772d40d99527136ffb42ee044efea791274b83'


def digest(p):
    return hashlib.sha256(p.read_bytes().replace(b'\r\n',b'\n')).hexdigest()


def encode(obj):
    return json.dumps(obj,sort_keys=True,separators=(',',':'),default=str)


def fixtures():
    assert digest(Path(__file__).with_name('manifest.json'))==PIN
    m=verify()
    assert sys.version_info[:2]==(3,12) and m['protocol']=='DEC03-v1.1'
    start,end=m['seed']['qualification']
    panel={f'q{s}':v for s,v in zip(range(start,end+1),qualification(),strict=True)}
    rows=m['fixtures']|panel
    assert len(rows)==len(set(map(encode,rows.values())))==89 and len(panel)==48
    return rows


def binary(rows):
    # Exact fraction -> correctly rounded binary64 -> lossless JVM hex literal.
    def numbers(rr):
        return [float(F(x)).hex() for x in rr]
    for k,m in rows.items():
        cols=[k,str(len(m['b'])),str(len(m['stages'])),*numbers([m['gamma']]),*numbers(m['b']),*numbers(m['g'])]
        for stage in m['stages']:
            cols.append(str(len(stage)))
            for a in stage:
                cols.append(str(len(a['Z'][0])))
                for tag in ['T','R','Z']:
                    for row in a[tag]:
                        cols.extend(numbers(row))
        yield ' '.join(cols)


def write(path,data):
    with path.open('x',encoding='utf-8',newline='\n') as f:
        f.write(data+'\n')


def main(out,external):
    rows=fixtures()
    write(out/'cases.json',encode(rows))
    write(out/'inputs.txt','\n'.join(binary(rows)))
    refs={}
    for k,m in rows.items():
        rec=reference(unpack(m))
        refs[k]=rec
        print('reference',k,len(rec['histories']),rec['trees'],flush=True)
    anchors(refs)
    r=compare_external(refs,external)
    assert len(r)==9
    write(out/'reference.json',encode(refs))
    print('PASS',len(rows),'exact reference models and',len(r),'external comparisons')


if __name__=='__main__':
    main(Path(sys.argv[1]),Path(sys.argv[2]))
