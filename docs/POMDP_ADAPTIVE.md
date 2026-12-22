# DEC-03 · Adaptive precision for finite-horizon POMDPs

**The numerical gates passed. Keep the prototype test-only.** Across 336
models, selective arithmetic reproduced every reported value and decision
of the [previous repair](POMDP_REPAIR.md). Median optimization was 3.45×
faster. But on the 24 fresh models with probabilities drawn on a 51-bit
grid, median optimization took twice as long. The total time spent solving
all 64 fresh cases increased. A general speedup claim would be misleading.

## 1 · Where can binary64 be trusted?

The [original failures](POMDP_STAGE3.md) came from rounding before a
decision, sometimes before the rare observation had even been normalized.
An action gap alone cannot certify every posterior, action score and fixed
policy that callers might inspect. The [A1 protocol](POMDP_ADAPTIVE_PROTOCOL.md)
keeps the [original gates](POMDP_VALIDATION_V1.md) and the stronger
binary-input checks from [R1.1](POMDP_RECHECK.md).

[Shewchuk's introduction to adaptive predicates](https://people.eecs.berkeley.edu/~jrs/papers/robust-predicates.pdf)
motivates doing more work only where the simpler computation is uncertain.
[Ogita, Rump and Oishi, algorithms 3.1 and 3.5](https://ogilab.w.waseda.jp/ogita/math/doc/2005_OgRuOi.pdf)
supply the addition and product residual methods. Their error analyses do
not establish a POMDP guarantee. We derived the guards below for the
specific [unnormalized search](../tools/finite-pomdp/MassSearch.scala).
[Apache Commons Numbers DD](https://commons.apache.org/proper/commons-numbers/commons-numbers-core/apidocs/org/apache/commons/numbers/core/DD.html)
offers double-double operations. Fixed extended precision alone cannot
guarantee exact intermediates through arbitrary products and cancellations.
The experiment uses the existing JDK arithmetic and adds no dependency.

[Filtered](../tools/finite-pomdp/Filtered.scala) records each intermediate
as a proven exact double or an exact decimal. Once a value needs a decimal,
further operations involving it stay in decimal. Siblings can still use
doubles. Work counters charge the same traversal. No branch is retried.

- **Addition.** For finite double inputs and finite sum s, compute the
  TwoSum residual with z = s − a and e = (a − (s − z)) + (b − z).
  Keep s only if e is zero. Recompute from the original operands otherwise.
- **Multiplication.** A zero operand is exact. Otherwise require finite
  p = fl(ab), |p| ≥ 2⁻⁹⁶⁸ and [Math.fma](https://docs.oracle.com/en/java/javase/17/docs/api/java.base/java/lang/Math.html#fma(double,double,double))(a,b,−p)
  equal to zero. If the guard fails, multiply the original operands in
  decimal. A rounded residual can vanish near underflow. For example, if
  u = 2⁻¹⁰⁷⁴, (3u) × 0.5 rounds to 2u and the −u/2 residual rounds to zero.
- **Why the cutoff is sufficient.** Write a and b as integers times powers
  of two with significands shorter than 2⁵³. A product rounding to at least
  2⁻⁹⁶⁸ in magnitude has exact magnitude above 2⁻⁹⁶⁹. The sum of the two
  integer exponents must therefore be at least −1074. Both the true
  product and p are multiples of u. A nonzero difference cannot round to
  zero in a single fused operation. This conservative bound allows false
  escalations.
- **Reporting and support.** Divide two exact doubles once, checking for
  overflow and a nonzero result lost to zero. Otherwise use the previous
  decimal midpoint check. A nonzero exact double divided by a positive
  mass at most one cannot vanish. In other cases keep the exact comparison
  against mass × u/2. Preserve the first reported maximizer and carry its
  unrounded weighted utility upward, even for a tie.

The [independent fraction oracle](../tools/finite-pomdp/adaptive_controls.py)
and [JVM check](../tools/finite-pomdp/FilterCheck.scala) agreed on 2,054 pairs,
including overflow, subnormal products, cancellation and a separate
lost-continuation probe. All 2,052 support checks matched. The previous
archive and locks verified. The nine external R comparisons and independent
decision graph controls passed again.

## 2 · Retained qualification

The [builder](../tools/finite-pomdp/adaptive_build.py) substitutes arithmetic
in a generated copy of the frozen Scala traversal. Only search imports
change in the transport harness. The [gate](../tools/finite-pomdp/adaptive_gate.py)
compared all 272 retained cases and all 37 expected refusals. Every
non-timing field matched, including work counters, fixed values and the
three previous failing cases. Inspection remained worthwhile at cost 0.2
and unwarranted at 0.3. All 167 solves that stayed entirely on doubles
were included in the comparison alongside the 105 that escalated.

The median solve fell from 1,609 to 417 µs. Median process time fell only
from 1.80 to 1.77 s. This difference motivated checking total work on the
predeclared fresh input mix.

## 3 · Fresh independent confirmation

A [new generator](../tools/finite-pomdp/adaptive_models.py) and the
[confirmation driver](../tools/finite-pomdp/adaptive_confirm.py) were locked
after qualification. Seeds 3030600–3030647 cover three groups of 16,
alternating spacing grids with denominators 2⁵ and 2⁵¹. Another 16 challenges
cover offset rewards, faint reports, delayed salvage and dense probabilities.
All 336 rational and binary encodings were distinct. Inputs were sealed
before reference calculations. Independent rational recursion, forward
replay, LP certificates and backward binary checks supplied the validation.
The exact-intermediate JVM served as an additional comparator. Independence
here is computational. No external human review is claimed.

| Panel | Passed | Decision histories | Better than best fixed sequence |
| --- | ---: | ---: | ---: |
| Retained | 272/272 | 6,515 | 109 |
| Fresh tiny | 16/16 | 64 | 3 |
| Fresh informative silence | 16/16 | 208 | 3 |
| Fresh asymmetric | 16/16 | 327 | 9 |
| Fresh stress | 16/16 | 52 | 2 |
| Combined | 336/336 | 7,166 | 126 |

All 37 expected refusals matched again. No unplanned refusal occurred.
The check covered 27,461 nodes, 14,549 action scores, 304 impossible
reports and 17 rare branches. Enumeration covered 186,164 trees on 303
models. All 6,984 clear decisions matched. There were 125 single choices,
29 exact ties and 28 near ties. Maximum absolute Q error was 7.28 × 10⁻¹²
and maximum posterior L1 error was 1.50 × 10⁻¹⁶. All 48 generated cases
had zero exact regret.

Six policies lost a minute amount against the rational optimum. The four
previous cases (dust7, dust9, channel17, channel21) and two fresh cases
(faint27, faint37) have near-one complements rounded to one at input.
The maximum local regret was about 9 × 10⁻³²³. Both implementations agree.
A calculation on binary inputs cannot recover distinctions erased during
conversion. All passed the unchanged ambiguity and regret gates.

## Cost and decision

Three pairs of fresh Java 17 processes per panel used the same order of
models, a 1 GiB heap cap and no dedicated warm-up. The middle pair reversed
implementation order. A separate untimed comparison collected operation
counts. Each solve below is the median across three within-run medians.
Totals are medians of the sums of optimization times within each run.
They need not add across groups.

| Confirmation group | Exact µs | Adaptive µs | Exact total ms | Adaptive total ms |
| --- | ---: | ---: | ---: | ---: |
| Fresh 5-bit grid, 24 | 953 | 130 | 28.34 | 3.32 |
| Fresh 51-bit grid, 24 | 1,232 | 2,463 | 41.30 | 76.68 |
| Fresh stresses, 16 | 195 | 191 | 3.85 | 4.99 |
| All fresh, 64 | 824 | 308 | 73.49 | 84.99 |
| Combined, 336 | 1,501 | 435 | 1,266.52 | 1,154.76 |

All 24 short-grid solves stayed on doubles. On the long grid, only 25 of
31,452 additions and multiplications stayed on doubles. The adaptive path
was faster on just one of those 24 models by per-model median. Wide
operations still pay for the wrapper and support checks. The two grids
contain different models. Their comparison cannot isolate input precision
as the only cause. The paired comparison within each model uses identical
tables. Across the combined panel, fixed-policy median fell from 407 to
233 µs, process time from 2.39 to 2.25 s and peak working set from 880 to
863 MiB. These few runs do not establish a dependable memory saving or
a worst-case bound.

**Recommendation.** Retain exact intermediates as the reference. Keep A1
experimental. Before any production choice, compare matched tables at
several precision levels, including typical decimal inputs. Test whether
a conservative choice at validation time can bypass adaptive bookkeeping
when most operations will escalate. Require equal traces, all adverse
controls and another independent holdout for any changed candidate.
No change to production, stopping, defaults, QoI or VoI.

## SHA-256 pins

| Item | Digest |
| --- | --- |
| Adaptive jar | `f5e97a2be1f88720e05155eec15c55da8b8a3732ba4179514aafdccf78c401c6` |
| Confirmation lock | `c4a374c6c552b54d1651be89c3e09c4772f78780c3f20aec0a8781507f84cfd9` |
| Input seal | `c9ecb943280c83d0615d8d459880e91cea853b29541c9cc8e903b015cb750e71` |

[Reproduction](../tools/finite-pomdp/README.md) ·
[Planning](RESEARCH_REFERENCES.md#pomdp-01) ·
[Validation](RESEARCH_REFERENCES.md#pomdp-02)