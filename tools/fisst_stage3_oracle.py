"""Stage 3 checks against the unmodified FISST-S1-v1 measurements and integrals."""
from decimal import Decimal, localcontext
from fractions import Fraction
import itertools
import json
import math
import sys
import test_fisst_stage1 as s1
import fisst_stage2_oracle as prior
from fisst_stage2_oracle import require, PHASES, ROOT

FIXTURE = ROOT/'Figaro/src/test/resources/fisst-stage3-v1.txt'


def manifest():
    prior.manifest()  # both frozen source hashes and the entire schedule
    rows = [(*key, s1.stream(*key[:4])) for key in s1.schedule() if key[1] in s1.BOUNDS]
    require(len(rows) == len({r[-1] for r in rows}) == 320, 'changed scan schedule')
    require(sum(r[4] for r in rows) == 8388608, 'changed scan budget')
    return rows


def fixtures():
    with localcontext() as ctx:
        ctx.prec = 100
        for n, m in itertools.product(range(7), repeat=2):
            hits = [[Fraction(1+i+2*j, 19) for j in range(m)] for i in range(n)]
            for a, b in itertools.product((0, 1), repeat=2):
                miss = [a*Fraction(i+1, 9) for i in range(n)]
                clutter = [b*Fraction(j+1, 8) for j in range(m)]
                value, leaves, _ = s1.assignments(miss, hits, clutter)
                log = (Decimal(value.numerator)/value.denominator).ln()
                yield f'table {n} {m} {a} {b} {log} {visits(n,m)} {leaves}'
        for key, value in s1.continuous().items():
            if key[0] == 'score':
                _, d, n, m = key
                yield f'score {d} {n} {m} {value} {visits(n,m)}'
        for name, (law, detection, rate, sd, values) in s1.SCANS.items():
            yield f"scan {name} {law} {detection} {rate} {sd} {','.join(values) or '-'}"


def visits(n, m):
    return sum(s1.leaves(i, m) for i in range(n+1))


def references():
    with localcontext() as ctx:
        ctx.prec = 100
        return {name: list(map(float, s1.posterior(name))) for name in s1.SCANS}


def assess(rows, phase):
    require(phase in PHASES, phase)
    keys = [k for k in manifest() if k[0] == phase]
    require(len(keys) == len(rows) == 160, 'incomplete panel')
    ref = references()
    groups = {}
    for row, key in zip(rows, keys, strict=True):
        _, name, arm, _, n, _ = key
        law, *_, values = s1.SCANS[name]
        m = len(values)
        require(tuple(row['key']) == key and row['failure'] is None, key)
        require(row['attempts'] == row['returned'] == row['scores'] == n, key)
        require(0 < row['seconds'] <= 300 and 0 < row['wallSeconds'] <= 300 and
                0 < row['peakBytes'] <= 8*1024**3, key)
        counts, weights, post = row['counts'], row['weights'], row['posterior']
        require(len(counts) == len(weights) == len(post) == len(s1.COUNTS[law]), key)
        require(sum(counts) == n and all(type(c) is int and c >= 0 for c in counts), key)
        require(all(math.isfinite(w) and w >= 0 for w in weights), key)
        work = sum(c*(visits(i,m) if arm == 'candidate' else visits(m,i))
                   for i,c in enumerate(counts))
        require(row['visits'] == work and row['evaluations'] == sum(c*m*(i+1) for i,c in enumerate(counts)), key)
        total = math.fsum(weights)
        require(total > 0 and abs(row['logEvidence']-math.log(total/n)) <= 1e-10, key)
        for i,(p,w,c,q) in enumerate(zip(post,weights,counts,ref[name][2:],strict=True)):
            require(abs(p-w/total) <= 1e-12+1e-10*w/total, (key,i))
            require(s1.COUNTS[law][i] or c == 0, key)
            require((w == 0) == (q == 0 or c == 0), key)
        groups.setdefault((name,arm),[]).append(row)
    results = []
    for (name,arm), batch in groups.items():
        evidence, tail, *truth = ref[name]
        n = sum(r['attempts'] for r in batch)
        weights = [math.fsum(col) for col in zip(*(r['weights'] for r in batch),strict=True)]
        total = math.fsum(weights)
        estimate = [w/total for w in weights]
        error = max(abs(q-p) for q,p in zip(truth,estimate,strict=True))
        centered = max(abs(w-q*total)/(n*evidence) for q,w in zip(truth,weights,strict=True))
        relative = abs(total/(n*evidence)-1)
        results.append(dict(case=name,arm=arm,attempts=n,posterior=estimate,evidence=total/n,
                            maxError=error,centered=centered,relative=relative,
                            passed=error <= .02 and centered <= .019 and relative <= .05))
    return dict(phase=phase,attempts=sum(r['attempts'] for r in rows),reference=ref,results=results,
                passed=all(x['passed'] for x in results))


if __name__ == '__main__':
    from pathlib import Path
    phase, path = sys.argv[1:]
    report = assess([json.loads(s) for s in Path(path).read_text().splitlines()], phase)
    print(json.dumps(report,indent=2,allow_nan=False))
    sys.exit(0 if report['passed'] else 1)
