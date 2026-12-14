"""FISST-S1-v1 Stage 2 independent checks. No Figaro imports or Monte Carlo draws."""
import hashlib
import json
import math
from decimal import Decimal, localcontext
from pathlib import Path
import test_fisst_stage1 as s1

ROOT = Path(__file__).resolve().parents[1]
PHASES = ('qualification', 'confirmation')
BOUNDARY = ROOT / 'Figaro/src/test/scala/com/cra/figaro/test/modernization/FisstBoundaryTest.scala'


def require(ok, message):
    if not ok:
        raise ValueError(message)


def manifest():
    for path, expected in [
        (Path(s1.__file__), '68e41c710c489af228f1c973a576839ecffbbc7e5a07f52372600cb504ddffcd'),
        (BOUNDARY, '7d5a35e6dc67e88e40ee14a8d830f33b560429f0fd471a984bdf16192dea921e')
    ]:
        require(hashlib.sha256(path.read_bytes().replace(b'\r\n', b'\n')).hexdigest() == expected, str(path))
    rows = [(*entry, s1.stream(*entry[:4])) for entry in s1.schedule()]
    data = ''.join(f'{row[-1]}\n' for row in rows).encode()
    require(hashlib.sha256(data).hexdigest() == '64d3bab84bf767845640fa8bd5885c5ba15a1f1ed4896ad0a6e0ca4d144475e4', 'seed drift')
    return [r for r in rows if r[1] == 'chain' or r[2] == 'forward']


def reference_lines():
    """Frozen Decimal log scores serialized for the Scala deterministic suite."""
    with localcontext() as ctx:
        ctx.prec = 100
        ref = s1.continuous()
        for law in (*s1.COUNTS, *s1.RATES):
            mean = sum(i*p for i, p in enumerate(s1.masses(law)))
            for d in (1, 2):
                yield f'mean {law} {d} 0 {float(mean)}'
                for n in (0, 1, 2, 6, 7, 64, 256, 4096, 4097):
                    yield f'count {law} {d} {n} {ref[law, n]}'
                    if n <= 7:
                        yield f'set {law} {d} {n} {ref.get((law, n, d), Decimal("-Infinity"))}'
        for key, value in ref.items():
            if key[0] == 'joint':
                yield f'joint {key[1]} {key[2]} 0 {value}'
            elif len(key) == 2 and key[0] not in (*s1.COUNTS, *s1.RATES):
                yield f'scalar {key[0]} {key[1]} 0 {value}'


def forward_reference(name):
    with localcontext() as ctx:
        ctx.prec = 100
        p = s1.masses(name)
        half = sum(m * Decimal('0.5')**i for i, m in enumerate(p))
        if name in s1.RATES:
            half = (-Decimal(s1.RATES[name])/2).exp()
        return [float(p[i]) if i < len(p) else 0.0 for i in range(7)] + [
            float(1-sum(p[:7])), float(p[64]) if len(p) > 64 else 0.0, float(half)]


def assess(rows, phase):
    require(phase in PHASES, 'unknown phase')
    expected = [r for r in manifest() if r[0] == phase]
    require(len(rows) == len(expected) == 288, 'incomplete phase')
    groups = {}
    for row, key in zip(rows, expected, strict=True):
        require(tuple(row['key']) == key, 'missing, duplicated or reordered stream')
        _, case, arm, _, n, _ = key
        require(row['attempts'] == row['returned'] == n and row['failure'] is None, key)
        require(0 < row['seconds'] <= 300 and 0 < row['peakBytes'] <= 8*1024**3, key)
        require(row['visits'] == 0 and row['evaluations'] == (0 if arm == 'forward' else n), key)
        if arm == 'forward':
            bins = row['counts']
            require(len(bins) == 10 and all(type(x) is int and 0 <= x <= n for x in bins)
                    and sum(bins[:8]) == n and bins[8] <= bins[7], key)
        else:
            weights = row['weights']
            require(len(weights) == 2 and all(math.isfinite(w) and w >= 0 for w in weights), key)
            total = math.fsum(weights)
            require(total > 0 and abs(row['logEvidence'] - math.log(total/n)) <= 1e-10, key)
            require(abs(row['posterior'] - weights[0]/total) <= 1e-12 + 1e-10*weights[0]/total, key)
        groups.setdefault((case, arm), []).append(row)
    results = []
    for (case, arm), batch in groups.items():
        n = sum(r['attempts'] for r in batch)
        if arm == 'forward':
            estimates = [sum(col)/n for col in zip(*(r['counts'] for r in batch), strict=True)]
            truth = forward_reference(case[:-1])
            err = max(abs(a-b) for a, b in zip(estimates, truth, strict=True))
            results.append(dict(case=case, arm=arm, attempts=n, estimate=estimates,
                                reference=truth, maxError=err, passed=err <= .01))
        else:
            masses = [math.fsum(r['weights'][i] for r in batch) for i in range(2)]
            z = .425/math.sqrt(2*math.pi)
            q = 12/17
            estimated_z = sum(masses)/n
            estimated_q = masses[0]/sum(masses)
            centered = abs(masses[0]-q*sum(masses))/(n*z)
            passed = abs(estimated_q-q) <= .02 and abs(estimated_z/z-1) <= .05 and centered <= .019
            results.append(dict(case=case, arm=arm, attempts=n, posterior=estimated_q,
                                evidence=estimated_z, centered=centered, passed=passed))
    return dict(phase=phase, attempts=sum(r['attempts'] for r in rows), results=results,
                passed=all(r['passed'] for r in results))


if __name__ == '__main__':
    import sys
    manifest()
    if len(sys.argv) == 1:
        print('\n'.join(reference_lines()))
    else:
        phase, path = sys.argv[1:]
        result = assess([json.loads(line) for line in Path(path).read_text().splitlines()], phase)
        print(json.dumps(result, allow_nan=False, indent=2))
        sys.exit(0 if result['passed'] else 1)
