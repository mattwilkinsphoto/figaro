# DEC-03 · Choosing arithmetic at model initialization

**The selector passed the frozen test-only gates. Proceed to API review.**
It reduced total workflow time on 124 new models by 10.8% relative to the
faster fixed strategy, narrowly clearing the 10% target. Across all 520
models it took 2.8% longer than always using adaptive arithmetic. Keep the
existing Figaro runtime, stopping rules and defaults unchanged.

## Why choose once?

The [first repair](POMDP_REPAIR.md) preserves intermediate precision. The
[adaptive variant](POMDP_ADAPTIVE.md) can perform the same work much faster
when many operations are exactly representable as doubles. On other inputs
it pays for both arithmetic checks and decimal operations. The question is
whether input structure can predict enough of that cost to choose once,
before the first decision.

[Xu et al., SATzilla, pp. 580–581](https://arxiv.org/pdf/1111.2249)
motivated including feature computation in selection cost. The solver
domain and rule here are different. No learned predictor or external solver
was introduced. [Georges, Buytaert and Eeckhout](https://users.elis.ugent.be/~leeckhou/papers/oopsla07-stat.pdf)
distinguish startup from steady-state measurements. We kept the existing
whole-process harness for trace identity and memory measurements across
independent JVMs. [JMH](https://github.com/openjdk/jmh) remains an option
for a separate steady-state study. These three rounds are descriptive.

## Stage 1 · Matched models

The [protocol](POMDP_SELECTION_PROTOCOL.md) was written before the timing
runs. We verified the previous archive, reran 2,054 arithmetic pairs,
nine R comparisons and the decision graph controls, then evaluated
[12 designs](../tools/finite-pomdp/selection_matched.py) on five grids.
All 60 passed independent rational, binary, work and policy checks.

Each row has two entries. Round one probability to the nearest grid tick
and take its complement. Verify positive support and at most half a tick
of change. Keep rewards, discount, topology and terminal values fixed.
These are matched variants. Rounding can legitimately change the optimal
policy. Every variant has its own independently computed answers. The
selector never alters the probabilities it receives.

| Development grid | Exact workflow ms | Adaptive workflow ms |
| --- | ---: | ---: |
| 5 bits | 52.70 | 13.51 |
| 12 bits | 48.63 | 55.79 |
| 24 bits | 57.65 | 64.80 |
| 51 bits | 176.53 | 199.36 |
| Three decimal places | 66.16 | 83.10 |
| All 60 | 390.72 | 421.53 |

Each value is the median of three sums of preparation, optimization and
one fixed-policy evaluation. Preparation includes model construction,
validation and any feature computation. Its internal build timer is never
added a second time. Parsing and trace output appear only in process time.
Grid medians do not have to add to the panel median.

## Stage 2 · One choice per model

For each canonical prior, transition and observation probability p, let
b(p) be the smallest nonnegative integer such that p × 2ᵇ⁽ᵖ⁾ is an
integer. Zero and one need zero fractional bits. The [Scala selector](../tools/finite-pomdp/Selection.scala)
uses the binary exponent and [trailing zeros](https://docs.oracle.com/en/java/javase/17/docs/api/java.base/java/lang/Long.html#numberOfTrailingZeros(long))
of the significand, including subnormals. Track the maximum b inside the
existing validation pass. With H stages, select adaptive arithmetic when

```text
(1 + 2H) × b ≤ 48
```

A hidden path multiplies one initial probability and up to H transitions
and H report likelihoods. This bounds the fractional grid width of that
product. The cutoff leaves five bits relative to a 53-bit significand.
It is a project cost heuristic. Rewards, discounting, sums, cancellation,
sparsity and common factors can all affect intermediate size. For example,
the input 0.1 has a short decimal spelling but needs 55 binary fractional
bits after conversion. Neither route drops precision checks. A large b
selects the exact-intermediate path directly. Store the choice on the
prepared model and reuse it for fixed policies. No extra table traversal,
speculative solve or retry occurs.

The [builder](../tools/finite-pomdp/selection_build.py) instruments a copy
of the validator. The source solvers and original controls remain intact.
The [qualification gate](../tools/finite-pomdp/selection_gate.py) passed
396 models including all 336 prior cases, the 60 matched variants and,
separately, 37 refusal probes. Independent fractions reproduced every
choice of arithmetic, with 179 adaptive and 217 exact. All non-timing
outputs matched both solvers. Median summed workflow times were 2,123 ms
exact, 2,058 ms adaptive and 1,832 ms selected. One adaptive JVM took
8.33 s wall time, versus 2.84 and 2.25 s in its other rounds. All were kept.

## Stage 3 · Independent confirmation

After qualification we locked a [separate generator](../tools/finite-pomdp/selection_fresh.py),
the candidate and the [confirmation driver](../tools/finite-pomdp/selection_confirm.py).
The fresh cases comprised 48 generated models, 16 stresses and 12 new
designs with five variants each. We verified 520 unique rational and
binary encodings and sealed them before computing references.

**Recorded interruption.** The reference driver saved all 124 new answers
and an empty error record, then attempted to create the same error file
again. The exclusive write failed. No candidate had run on the held-out
panel. We retained the failed run, froze a [separate recovery driver](../tools/finite-pomdp/selection_resume.py)
and required a second computation of all 124 references. The files matched
byte for byte. No seed, table, scoring condition or candidate changed.
Both computations used the same oracle. Independence comes from the
separate fixture designs, rational backups, forward replay, LP certificates,
tiny enumeration and backward binary verification.

| Control | Result |
| --- | ---: |
| Retained plus fresh models | 520/520 |
| Expected refusals | 37/37 |
| Independent route agreement | 520/520 |
| Adaptive / exact assignments | 217 / 303 |
| Clear decisions matching the reference | 9,043/9,043 |
| Decision histories / all nodes | 9,254 / 35,285 |
| Exhaustive policy trees / eligible cases | 196,088 / 487 |

At horizon one, 16 fractional bits chose adaptive and 17 chose exact.
At horizon three, six chose adaptive and seven chose exact. All three
strategies returned identical non-timing traces, including beliefs, action
scores, fixed-policy values and work counts. The 48 new generated and
60 new matched models had zero exact regret. Of 9,254 decisions, 149
had one action, 29 were exact ties and 33 were near ties. Eight root
policies lost a minute amount relative to the rational reference, including
the previous six and the new glint19 and glint43 cases. The complements of
extremely small probabilities round to one at input. Maximum local regret
was about 1.93 × 10⁻³²². Maximum absolute Q error was 2.19 × 10⁻¹¹ and
maximum posterior L1 error was 1.50 × 10⁻¹⁶. All were within the unchanged
[frozen limits](POMDP_VALIDATION_V1.md). There were no unexpected refusals.

## Cost and exit decision

Each method used three fresh Java 17 processes with a 1 GiB heap cap,
rotating method order, one fixed shuffled model order and no warm-up.
The 124 fresh cases were interleaved with retained cases. Their workflow
sums exclude retained rows but share JVM conditions. The 60 matched
variants below are a subset of the fresh cases.

| Confirmation cases | Exact ms | Adaptive ms | Selector ms | Adaptive assignments |
| --- | ---: | ---: | ---: | ---: |
| 5 bits | 26.24 | 5.07 | 7.82 | 12/12 |
| 12 bits | 36.70 | 33.79 | 33.09 | 0/12 |
| 24 bits | 28.17 | 35.05 | 25.17 | 0/12 |
| 51 bits | 31.61 | 45.72 | 33.16 | 0/12 |
| Three decimal places | 41.69 | 58.34 | 42.59 | 0/12 |
| All matched | 160.71 | 176.60 | 136.44 | 12/60 |
| All fresh | 280.82 | 278.01 | 248.00 | 38/124 |
| All 520 | 2,338.89 | 1,915.81 | 1,970.26 | 217/520 |

The selector beat both fixed strategies on fresh aggregate time in three
of three rounds. The fresh reduction was 10.80% against adaptive, the
faster fixed arm. The largest matched penalty against exact was 4.93%
on the 51-bit grid, inside the 10% ceiling. Total workflow time on all
520 was 15.76% below exact. All three additional cost conditions passed.

**Limits on interpretation.** On the full panel, always-adaptive was
faster than selection. Even on fresh cases the median individual solve
favored adaptive (743 versus 787 µs). Aggregate workflow time answers a
different question. On three-decimal inputs the selector always chose
exact, taking 2.14% longer than the exact baseline. The same arithmetic
can time differently across JVMs. The measured advantage clears the main
threshold by only 0.80 percentage points. Three rounds on synthetic cases
do not establish a durable speedup. Combined median process times were
3.20, 2.73 and 2.78 s and peak working sets 879, 863 and 842 MiB for
exact, adaptive and selected respectively.

**Recommendation.** Close this investigation and review the bounded
finite-horizon POMDP API. Preserve the exact reference and explicit
resource limits. Consider exposing the arithmetic choice in diagnostics
if selection is later adopted. Keep the cutoff internal pending production
validation. No runtime promotion or default change follows from this study.

## Reproducibility pins

| SHA-256 input | Digest |
| --- | --- |
| Selector jar | `7c6a6f7d37614c34e6e7a67bb12070b9e6892a29b8c6d4551ad34d2ee311197a` |
| Confirmation lock | `5797f8930bbb0978aba5537414708e8f44daa01f462f32d3580ea9d96a27934d` |
| Input seal | `5875523a8dc79646e2fb925e0401c72ecd61557362a07b7ef06022a2b5a68131` |
| Recovery lock | `d028d62aaf7d4003edae6a3c17fefcf3dddb816cb891c46db7e66ecd61948ab4` |

[Reproduction](../tools/finite-pomdp/README.md) ·
[Planning](RESEARCH_REFERENCES.md#pomdp-01) ·
[Validation](RESEARCH_REFERENCES.md#pomdp-02)