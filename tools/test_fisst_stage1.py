"""FISST-S1-v1 independent fixtures. No Figaro calls, candidate helpers or simulated draws."""

import hashlib
import itertools
import math
import unittest
from decimal import Decimal, localcontext
from fractions import Fraction


PI = Decimal('3.14159265358979323846264338327950288419716939937510582097494459230781640628620899862803482534211706798214808651')
COUNTS = {'B0': (1, 0), 'B': (2, 3), 'B1': (0, 1), 'I': (1, 2, 3, 0, 1, 0, 1), 'I6': (0,)*6 + (1,)}
RATES = {'P0': 0, 'P': 2, 'P64': 64}
SCANS = {
    'empty': ('I', '0.6', '0.5', 1, ()),
    'ambiguous': ('I', '0.6', '0.5', 1, ('-0.25', '0.25')),
    'perfect': ('I', '1', '0', 1, ('0', '1')),
    'blind': ('B', '0', '64', 1, ('0',)),
    'impossible': ('B', '1', '0', 1, ('0', '1')),
    'narrow': ('B', '0.9', '0.1', '0.0625', ('0.75',)),
    'certain-empty': ('B1', '1', '0', 1, ()),
}


def stream(phase, case, arm, repetition):
    key = f'FISST-S1-v1:6c7f403d9e12a85b:{phase}:{case}:{arm}:{repetition}'
    return int.from_bytes(hashlib.sha256(key.encode('ascii')).digest()[:8], 'big', signed=True)


def assignments(misses, hits, clutter, limit=100000, cancelled=lambda: False):
    """Measurement-first DFS; zero terms are visited. Return coefficient, leaves and visits."""
    visits = leaves = total = 0

    def visit(column, remaining, weight):
        nonlocal visits, leaves, total
        if cancelled():
            raise InterruptedError
        if visits >= limit:
            raise OverflowError('visits')
        visits += 1
        if column == len(clutter):
            total += weight * math.prod(misses[row] for row in remaining)
            leaves += 1
            return
        visit(column + 1, remaining, weight * clutter[column])
        for row in remaining:
            visit(column + 1, remaining - {row}, weight * hits[row][column])

    visit(0, set(range(len(misses))), 1)
    return total, leaves, visits


def object_table(misses, hits, clutter):
    """Independent object-first dynamic program keyed by occupied measurement slots."""
    table = {0: Fraction(1)}
    for miss, row in zip(misses, hits, strict=True):
        updated = {}
        for mask, mass in table.items():
            updated[mask] = updated.get(mask, 0) + mass * miss
            for column, factor in enumerate(row):
                bit = 1 << column
                if not mask & bit:
                    updated[mask | bit] = updated.get(mask | bit, 0) + mass * factor
        table = updated
    return sum(mass * math.prod(value for index, value in enumerate(clutter) if not mask & (1 << index))
               for mask, mass in table.items())


def leaves(rows, columns):
    return sum(math.comb(rows, size) * math.perm(columns, size) for size in range(min(rows, columns)+1))


class DiscreteTests(unittest.TestCase):
    def test_four_site_evidence(self):
        rates = [Fraction(index, 5) for index in range(1, 5)]
        masses = {}
        for flags in itertools.product((False, True), repeat=4):
            sites = frozenset(itertools.compress(range(4), flags))
            masses[sites] = math.prod(rate if index in sites else 1-rate for index, rate in enumerate(rates))
        self.assertEqual((len(masses), sum(masses.values())), (16, 1))
        self.assertEqual(masses[frozenset()], Fraction(24, 625))
        evidence = sum(mass for sites, mass in masses.items() if 0 in sites and 3 not in sites)
        self.assertEqual(evidence, Fraction(1, 25))
        self.assertEqual(masses[frozenset([0, 2])] / evidence, Fraction(9, 25))

    def test_hand_cases(self):
        miss, hit, noise = Fraction(1, 3), Fraction(2, 5), Fraction(1, 7)
        for size, expected in enumerate((1, miss*noise + hit,
                                         miss**2 * noise**2 + 4*miss*hit*noise + 2*hit**2)):
            args = [miss]*size, [[hit]*size]*size, [noise]*size
            self.assertEqual(assignments(*args)[0], expected)
            self.assertEqual(object_table(*args), expected)

    def test_all_shapes(self):
        for rows, columns in itertools.product(range(7), repeat=2):
            hits = [[Fraction(1 + row + 2*col, 19) for col in range(columns)] for row in range(rows)]
            for no_miss, no_clutter in itertools.product((False, True), repeat=2):
                misses = [0 if no_miss else Fraction(row+1, 9) for row in range(rows)]
                clutter = [0 if no_clutter else Fraction(col+1, 8) for col in range(columns)]
                total, count, visits = assignments(misses, hits, clutter)
                self.assertEqual(total, object_table(misses, hits, clutter))
                self.assertEqual(total == 0, (no_miss and rows > columns) or (no_clutter and rows < columns))
                self.assertEqual(count, leaves(rows, columns))
                self.assertEqual(visits, sum(leaves(rows, width) for width in range(columns+1)))

    def test_work_and_cancellation(self):
        args = [1]*6, [[1]*6]*6, [1]*6
        total, count, visits = assignments(*args)
        self.assertEqual((total, count), (13327, 13327))
        self.assertLess(visits, 100000)
        self.assertRaises(OverflowError, assignments, *args, limit=visits-1)
        self.assertRaises(InterruptedError, assignments, *args, cancelled=iter([False, True]).__next__)


def power(base, count):
    return base ** count if count else Decimal(1)


def normal_log(offset, variance):
    return -((2*PI*variance).ln() + offset*offset/variance)/2


def masses(name):
    if name in COUNTS:
        weights = COUNTS[name]
        return [Decimal(value)/sum(weights) for value in weights]
    rate = Decimal(RATES[name])
    return [(-rate).exp()*power(rate, count)/math.factorial(count) for count in range(257)]


def close(left, right):
    if left != right and (not left or not right or abs(left-right) > Decimal('1e-48') * max(abs(left), abs(right))):
        raise AssertionError((left, right))


def continuous():
    results = {}
    for name in (*COUNTS, *RATES):
        law = masses(name)
        close(sum(law), Decimal(1))
        half_space = sum(mass * Decimal('0.5')**count for count, mass in enumerate(law))
        if name in RATES:
            rate = Decimal(RATES[name])
            close(half_space, (-rate/2).exp())
            close(sum(count*mass for count, mass in enumerate(law)), rate)
        results[name, 'empty-half'] = half_space
        for count in (0, 1, 2, 6, 7, 64, 256, 4096, 4097):
            factorial_log = Decimal(math.factorial(count)).ln()
            if name in RATES:
                coefficient = (-rate).exp()*power(rate, count)
                if rate and count:
                    close(coefficient.ln(), count*rate.ln()-rate)
            else:
                coefficient = (law[count] if count < len(law) else Decimal(0)) * math.factorial(count)
            if not coefficient:
                results[name, count] = Decimal('-Infinity')
                continue
            ordered_log = sum((Decimal(term).ln() for term in range(2, count+1)), Decimal(0))
            close(ordered_log, factorial_log)
            integral = (coefficient.ln()-ordered_log).exp()
            if count < len(law):
                close(integral, law[count])
            results[name, count] = law[count].ln() if count < len(law) else coefficient.ln()-ordered_log
            for dimension in (1, 2):
                if count <= 7:
                    points = [Decimal(index)/2 for index in range(count)]
                    spatial = sum((normal_log(value, Decimal(1)) for value in points), Decimal(0))
                    if dimension == 2:
                        spatial += sum((normal_log(-value/2, Decimal('1.75')) for value in points), Decimal(0))
                    results[name, count, dimension] = coefficient.ln()+spatial
    for scale, offset in [('1e-100', '0'), ('1e100', '1e100'), ('1', '40'), ('1', '1000')]:
        results[scale, offset] = normal_log(Decimal(offset), Decimal(scale)**2)
    for first, second in [(0, 0), (1, -2), (40, 3)]:
        determinant = Decimal('1.75')
        quadratic = (2*first**2-first*second+second**2)/determinant
        joint = -(2*PI).ln() - (determinant.ln()+quadratic)/2
        conditional = normal_log(Decimal(first), Decimal(1)) + normal_log(Decimal(second)-Decimal(first)/2, determinant)
        close(joint, conditional)
        results['joint', first, second] = joint
    for dimension in (1, 2):
        def spatial(first, second):
            score = normal_log(first, Decimal(1))
            if dimension == 2:
                score += normal_log(second-first/2, Decimal('1.75'))
            return score.exp()
        for count, width in [(0, 0), (0, 2), (2, 0), (1, 1), (2, 2), (6, 6)]:
            points = [(Decimal(index)/2, Decimal(0)) for index in range(count)]
            reports = [(Decimal(index)/2 - Decimal('0.25'), Decimal('0.5')) for index in range(width)]
            noise = [spatial(first, second)/2 for first, second in reports]
            hits = [[Decimal('0.6')*spatial(first-left, second-right) for first, second in reports]
                    for left, right in points]
            factor = assignments([Decimal('0.4')]*count, hits, noise)[0]
            reverse = assignments([Decimal('0.4')]*count, [row[::-1] for row in hits[::-1]], noise[::-1])[0]
            close(factor, reverse)
            results['score', dimension, count, width] = Decimal('-0.5') + Decimal(factor).ln()
    return results


def posterior(name):
    law, detection, clutter, scale, values = SCANS[name]
    detect, rate, sigma = map(Decimal, (detection, clutter, scale))
    observations = list(map(Decimal, values))
    missed = 1-detect
    hits = [detect*normal_log(value, 1+sigma*sigma).exp() for value in observations]
    noise = [rate*normal_log(value, Decimal(4)).exp() for value in observations]
    weights = []
    tail = Decimal(0)
    for count, prior in enumerate(masses(law)):
        coefficient = assignments([missed]*count, [hits]*count, noise)[0]
        alternative = Decimal(0)
        for flags in itertools.product((False, True), repeat=len(values)):
            size = sum(flags)
            if size <= count:
                term = math.perm(count, size)*power(missed, count-size)
                alternative += term*math.prod(hit if flag else other for flag, hit, other in zip(flags, hits, noise))
        close(coefficient, alternative)
        weights.append(prior*coefficient*(-rate).exp())
        for size in range(count+1):
            probability = math.comb(count, size)*power(detect, size)*power(missed, count-size)
            accepted = sum(power(rate, extra)/math.factorial(extra) for extra in range(7-size)) * (-rate).exp()
            tail += prior*probability*(1-accepted)
    evidence = sum(weights)
    if not values:
        close(evidence, (-rate).exp()*sum(prior*power(missed, count) for count, prior in enumerate(masses(law))))
    if not evidence:
        return (evidence, tail)
    return (evidence, tail, *(weight/evidence for weight in weights))


class ContinuousTests(unittest.TestCase):
    def test_precision_and_analytic_integrals(self):
        def references(precision):
            with localcontext() as context:
                context.prec = precision
                result = continuous()
                for name in SCANS:
                    for index, value in enumerate(posterior(name)):
                        result[name, index] = value
                return result
        coarse, fine = references(60), references(100)
        self.assertEqual(coarse.keys(), fine.keys())
        with localcontext() as context:
            context.prec = 100
            for key, value in fine.items():
                close(coarse[key], value)

    def test_posterior_endpoints_and_tail(self):
        with localcontext() as context:
            context.prec = 80
            for name in SCANS:
                evidence, omitted, *posterior_mass = posterior(name)
                self.assertTrue(0 <= omitted <= 1)
                if name in ('impossible', 'certain-empty'):
                    self.assertEqual((evidence, posterior_mass), (0, []))
                else:
                    close(sum(posterior_mass), Decimal(1))
            self.assertEqual(posterior('perfect')[2:], (0, 0, 1, 0, 0, 0, 0))
            self.assertGreater(posterior('blind')[1], Decimal('0.99'))
            close(posterior('blind')[3], Decimal('0.6'))
            self.assertGreater(posterior('ambiguous')[1], 0)


def canonical(dimension, points):
    if dimension not in (1, 2):
        raise ValueError('dimension')
    if any(len(point) != dimension or not all(map(math.isfinite, point)) for point in points):
        raise ValueError('coordinates')
    ordered = tuple(sorted(tuple(value or 0.0 for value in point) for point in points))
    if len(set(ordered)) != len(ordered):
        raise ValueError('duplicate')
    return dimension, ordered


def normalized(weights):
    if not 1 <= len(weights) <= 7 or not all(math.isfinite(value) and value >= 0 for value in weights):
        raise ValueError('weights')
    total = math.fsum(weights)
    if not total:
        raise ValueError('zero total')
    if any(value > 0 and value/total == 0 for value in weights):
        raise ArithmeticError('positive mass lost')
    return tuple(value/total for value in weights)


BOUNDS = {'empty': 4, 'ambiguous': 3, 'perfect': 7, 'blind': 2, 'narrow': 34}


def schedule():
    for phase in ('qualification', 'confirmation'):
        for case in (*COUNTS, *RATES):
            for dimension in (1, 2):
                for repetition in range(16):
                    yield phase, case+str(dimension), 'forward', repetition, 8192
        for case in (*BOUNDS, 'chain'):
            for arm in ('candidate', 'manual'):
                for repetition in range(16):
                    yield phase, case, arm, repetition, 65536 if case == 'narrow' else 16384


class ProtocolTests(unittest.TestCase):
    def test_representation(self):
        self.assertNotEqual(canonical(1, []), canonical(2, []))
        for dimension, points in [(0, []), (3, []), (1, [(0, 1)]), (2, [(0,)]),
                                  (1, [(math.nan,)]), (1, [(math.inf,)]), (1, [(-math.inf,)]),
                                  (1, [(0.0,), (-0.0,)]), (2, [(1, 2), (1, 2)]),
                                  (1, [(1e20,), (1e20+1,)])]:
            self.assertRaises(ValueError, canonical, dimension, points)
        mutable = [[1, 2], [-0.0, 4], [1, 1]]
        snapshot = canonical(2, mutable)
        mutable[0][1] = 99
        self.assertEqual(snapshot, (2, ((0, 4), (1, 1), (1, 2))))
        self.assertEqual(math.copysign(1, snapshot[1][0][0]), 1)
        self.assertEqual(hash(snapshot), hash(canonical(2, [(1, 1), (1, 2), (0, 4)])))
        self.assertEqual(len(canonical(1, [(1,), (math.nextafter(1, 2),)])[1]), 2)

    def test_malformed_and_numerical_classification(self):
        for weights in [[], [0, 0], [-1, 2], [1]*8, [math.nan], [math.inf]]:
            self.assertRaises(ValueError, normalized, weights)
        self.assertRaises(ArithmeticError, normalized, [math.ulp(0.0), 2])
        self.assertRaises(OverflowError, normalized, [1e308, 1e308])
        self.assertEqual(normalized([2, 3]), (0.4, 0.6))
        with localcontext() as context:
            context.prec = 60
            exact = normal_log(Decimal('1e308'), Decimal(1))
            self.assertTrue(exact.is_finite() and not math.isfinite(float(exact)))

    def test_input_limits_and_collapse(self):
        def validate(probability, rate, rows, columns, bounded):
            if not 0 <= probability <= 1 or not 0 <= rate <= 64 or not bounded:
                raise ValueError('model')
            if rows > 6 or columns > 6:
                raise OverflowError('scoring envelope')
        for invalid in (-1, 1.01, math.inf, math.nan):
            self.assertRaises(ValueError, validate, invalid, 0, 0, 0, True)
        for invalid in (-1, 64.01, math.inf, math.nan):
            self.assertRaises(ValueError, validate, 0, invalid, 0, 0, True)
        self.assertRaises(ValueError, validate, 1, 0, 0, 0, False)
        for shape in [(7, 0), (0, 7)]:
            self.assertRaises(OverflowError, validate, 1, 64, *shape, True)
        validate(1, 64, 6, 6, True)
        with localcontext() as context:
            context.prec = 60
            self.assertGreater(posterior('perfect')[0], 0)
            self.assertEqual(assignments([], [], [0, 0])[0], 0)

    def test_frozen_streams_and_simultaneous_budget(self):
        streams = [stream(*entry[:4]) for entry in schedule()]
        self.assertEqual(len(streams), 896)
        self.assertEqual(len(set(streams)), len(streams))
        self.assertTrue(set(streams).isdisjoint({1201, 1202, 17, 18}))
        def check(attempts, bound, variance, tolerance):
            exponent = attempts*tolerance**2 / (2*(variance+bound*tolerance/3))
            self.assertLess(2*math.exp(-exponent), 0.01/1024)
        check(16*8192, 1, 0.25, 0.01)
        with localcontext() as context:
            context.prec = 80
            for name, bound in BOUNDS.items():
                law, detection, clutter, scale, values = SCANS[name]
                detect, rate, sigma = map(Decimal, (detection, clutter, scale))
                peak = detect*normal_log(Decimal(0), sigma**2).exp()
                noise = [rate*normal_log(Decimal(value), Decimal(4)).exp() for value in values]
                maximum = max(assignments([1-detect]*count, [[peak]*len(values)]*count, noise)[0]
                              for count, mass in enumerate(masses(law)) if mass)
                self.assertLess(maximum*(-rate).exp(), bound*posterior(name)[0])
        for name, bound in {**BOUNDS, 'chain': 2}.items():
            attempts = sum(entry[4] for entry in schedule() if entry[:3] == ('confirmation', name, 'candidate'))
            check(attempts, bound, bound, 0.05)
            check(attempts, bound, bound/4, 0.019)


if __name__ == '__main__':
    unittest.main(verbosity=2)
