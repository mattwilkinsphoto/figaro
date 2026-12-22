# DEC-03 · Numerical repair and independent confirmation

**Ready for a bounded API review. Production promotion remains on hold.**
The test-only repair corrected the three [original failures](POMDP_STAGE3.md)
and the smaller cancellation reversal. All 272 models and 37 expected refusals
passed, including 61 newly sealed cases after a checker correction. Exact
intermediates cost about 14 times as much per solve on the retained comparison.
Keep this implementation as a correctness reference while reviewing resource
limits. No change to Figaro runtime, stopping, defaults or release version.

## 1 · What failed and why

We verified the archived failure results, then tested two explanations using
[exact fractions](../tools/finite-pomdp/repair_analysis.py) and independent
[JVM probes](../tools/finite-pomdp/ProductCheck.scala). A reported probability
or a small computed gap alone can conceal large relative errors.

**Cancellation.** For products accumulated in order, let A and B be exact
inputs, a and b their supplied doubles, p the rounded product and s the
running rounded sum with s₀ = 0. The triangle inequality gives

```text
|Σ AᵢBᵢ − sₙ| ≤ Σ |AᵢBᵢ − aᵢbᵢ| + Σ |aᵢbᵢ − pᵢ| + Σ |sᵢ₋₁ + pᵢ − sᵢ|.
```

At scales 2¹², 2²⁴ and 2⁴⁰ the middle term alone accounted for the
reversal. With δ = 2ᵏ⁻⁵², the computed δ became 3δ/4 after recovering
the lost −δ/4, below the alternative 7δ/8. A separate running-sum
witness (2⁵⁵, 1, −2⁵⁵) loses a unit even with exact products.
[Ogita, Rump and Oishi](https://ogilab.w.waseda.jp/ogita/math/doc/2005_OgRuOi.pdf)
motivate tracking both errors. [Java FMA](https://docs.oracle.com/en/java/javase/17/docs/api/java.base/java/lang/Math.html#fma(double,double,double))
recovered the tested product residuals. It cannot recover information already
lost by rounding a continuation before its parent's backup.

**Rare reports.** For exact joint weights w of total m > 0, perturbed
nonnegative weights v of positive total n and e = ‖w − v‖₁, inserting
v/m gives ‖w/m − v/n‖₁ ≤ (e + |m − n|)/m ≤ 2e/m.
A fair prior on likelihoods (3u, 5u), u = 2⁻¹⁰⁷⁴, gave the correct total
4u but rounded the posterior to (1/2, 1/2). Its L1 error was 1/4.
Scaling before multiplication recovered (3/8, 5/8) and passed three more
ratios. Scaling here says little about repeated rounding across stages.

## 2 · Test-only repair and retained qualification

[MassSearch](../tools/finite-pomdp/MassSearch.scala) retains the DEC-01
adapter and changes the search behind a [copy of the harness](../tools/finite-pomdp/repair_harness.py).
Use [BigDecimal(double)](https://docs.oracle.com/en/java/javase/17/docs/api/java.base/java/math/BigDecimal.html)
to preserve each validated binary64 input exactly. With unnormalized state
masses w at history h, compute the following for an action a and report o.

```text
w(h,a,o,j) = Z(j,o) Σᵢ w(h,i) T(i,j)
U(h,a)     = Σᵢⱼ w(h,i) T(i,j) R(i,j) + γ Σₒ U(h,a,o)
U(leaf)    = Σᵢ w(leaf,i) G(i)
Q(h,a)     = U(h,a) / mass(h)
```

The root has scale one. Child mass is the sum of its joint weights.
A zero-mass report has no continuation. Use exact products and sums and
pass the selected weighted payoff upward. The first maximum of the reported
double scores wins. For a ratio, check a 40-digit estimate against the
adjacent binary midpoint using exact arithmetic and ties to even. Keep
local underflow, accounting, overflow and resource checks. This does not
recover information lost before validation or distinguish all rational ties.

The [regression gate](../tools/finite-pomdp/repair_lock.py) checked all 150
original models, 31 original and six additional refusal probes, the original
binary's decision traces and the corrected four decisions. All 150 repaired
policies earned their exact reference root optimum. The nine stationary R
comparisons and independent graph controls passed. The inspection policy
still acquired information at cost 0.2 and declined at 0.3. Fixed policies,
budget boundaries and all original [v1.1 gates](POMDP_VALIDATION_V1.md) remained
in force. DEC-01 construction and search work were recorded separately.

## 3 · Independent confirmation

The [R1 protocol](POMDP_REPAIR_PROTOCOL.md) added 48 models and 13 stresses.
The original scorer and path checker passed. The extra binary-input check
failed on 209 models because it passed rational strings such as 3/4 to a
decimal parser. We retained that failed result. The [replay](../tools/finite-pomdp/repair_replay.py)
checks the one-line decoding change, then converts the rational to a double
before recovering its exact binary fraction. All 20,584 nodes passed on
the same 211 traces. These became regressions.

We froze the [R1.1 recheck](POMDP_RECHECK.md) and a [separate generator](../tools/finite-pomdp/recheck_models.py)
before opening seeds 3030500–3030547 and 13 further challenges. All rational
and binary models were distinct. The unchanged jar ran after the fresh
references were computed. Validation used rational backups, independent
forward policy replay and LP certificates, plus exhaustive enumeration where
within the original ceiling. A separate backward calculation checked every
reported belief, report mass and score on the actual binary inputs. This is
computational independence. No outside reviewer is implied.

| Final panel | Passed | Decisions | Action scores | Better than best fixed sequence |
| --- | ---: | ---: | ---: | ---: |
| Retained | 211/211 | 5,159 | 10,587 | 92 |
| New tiny | 16/16 | 80 | 160 | 1 |
| New informative silence | 16/16 | 208 | 416 | 5 |
| New asymmetric | 16/16 | 1,012 | 2,024 | 8 |
| New stress | 13/13 | 56 | 80 | 3 |
| Total | 272/272 | 6,515 | 13,267 | 109 |

All 37 expected refusals matched again. No unexpected refusal occurred.
All 6,366 clear choices agreed. There were 105 single-action histories,
29 exact ties and 15 near ties. The binary check covered 25,364 nodes
including 18,849 leaves. Enumeration covered 177,724 trees in 239 models.
Maximum absolute Q error was 7.28 × 10⁻¹² and maximum posterior L1 error
1.50 × 10⁻¹⁶. All 48 new generated models had zero exact regret.

**Residual ambiguity matters.** In dust7, dust9, channel17 and channel21
the complementary probabilities near one round to one. A near-tie decision
loses a tiny amount against the original rational problem. Maximum local
regret was about 3.5 × 10⁻³²³. All four passed the unchanged gap and regret
rules. No case earned less than the best fixed sequence. Passing these
fixtures does not prove universal exact action identity.

## Cost and recommendation

Three pairs of separate Java 17 processes used the original 150 models,
a 1 GiB heap cap and no dedicated warm-up. The middle pair reversed order.
Every implementation repeated its own non-timing trace exactly. Values below
are medians across runs, using per-case medians for the first two rows.

| Measure | Original | Repair | Ratio |
| --- | ---: | ---: | ---: |
| Optimization, µs | 191.15 | 2,666.2 | 13.95 |
| Fixed policy extraction and evaluation, µs | 104.65 | 544.7 | 5.20 |
| Process elapsed, s | 0.629 | 1.668 | 2.65 |
| Peak working set, MiB | 169.93 | 788.44 | 4.64 |

The baseline made wrong decisions. These observations measure the cost of
correcting them on this machine. Working set includes JVM overhead. Logical
node, cell and visit counts cannot bound the size of exact intermediates.
The small panels do not establish worst-case memory or latency.

Review explicit time and memory expectations before choosing a public API.
Keep this exact-intermediate path as a comparator. If lower cost is required,
study whether certified bounds can safely accept easy cases and recompute
uncertain histories from original inputs. Require the same adverse cases
and new independent confirmation for any other implementation. Defer
QoI and VoI until that decision.

## Reproduction pins

| SHA-256 input | Digest |
| --- | --- |
| Test jar | `9cc7163f344561f8648fc6bf3578e19d79cce49c90bc870f5d229b2bec622f00` |
| R1.1 lock | `702d7e2a6429255afaf80d7f33b44cce0b8b39e5c4cf47f53e127168a36bd2f2` |
| R1.1 panel seal | `d4dced0d8b31a539406ff1713d19d44ed16458019e6ec07b7cf8d81839b83b97` |

[Reproduction](../tools/finite-pomdp/README.md) ·
[Planning](RESEARCH_REFERENCES.md#pomdp-01) ·
[Validation](RESEARCH_REFERENCES.md#pomdp-02)