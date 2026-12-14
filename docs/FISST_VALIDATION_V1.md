# FISST-S1-v1: frozen foundation validation

**Current status:** [Stage 1 closed on 7.4.2](#stage-1-closeout-on-742).
[Stage 2 results](FISST_STAGE2_RESULTS.md) cover forward and chain only.
[Stage 3 results](FISST_STAGE3_RESULTS.md) cover bounded noisy scans on the same protocol.
The original pre-implementation protocol below is retained for comparison.

Frozen 2026-12-12, before runtime implementation. **Initial result: hold.** The independent
references agree, but the released importance evidence accessor fails the constant
likelihood control. See [execution record](#execution-record). No runtime FISST API,
new default, stopping change, dynamic support or promotion is implied.

[Bounded plan](FINITE_SET_STATISTICS_PLAN.md) · [RFS-01](RESEARCH_REFERENCES.md#rfs-01) ·
[RFS-02](RESEARCH_REFERENCES.md#rfs-02) · [RFS-03](RESEARCH_REFERENCES.md#rfs-03) ·
[RFS-04](RESEARCH_REFERENCES.md#rfs-04)

## Reproduce and identify the controls

From the repository root, run both commands. The first requires Python 3.10+ with
only its standard library; the second runs against the checkout's Figaro build.

```text
python -B tools/test_fisst_stage1.py
sbt --server --batch "figaro / Test / testOnly com.cra.figaro.test.modernization.FisstBoundaryTest"
```

The [Python manifest and reference calculations](../tools/test_fisst_stage1.py) and
[Scala boundary suite](../Figaro/src/test/scala/com/cra/figaro/test/modernization/FisstBoundaryTest.scala)
are test artifacts. Neither is a production algorithm. SHA-256 of UTF-8 text with
LF endings, retaining the final newline:

| Input | Digest |
| --- | --- |
| Python | `68e41c710c489af228f1c973a576839ecffbbc7e5a07f52372600cb504ddffcd` |
| Scala | `7d5a35e6dc67e88e40ee14a8d830f33b560429f0fd471a984bdf16192dea921e` |
| Seeds in `schedule()` order, signed decimal with LF after each | `64d3bab84bf767845640fa8bd5885c5ba15a1f1ed4896ad0a6e0ca4d144475e4` |

Preserve this version and failures. Any changed inputs, estimands, criteria, work
limits or seed allocations require another identifier and review before new runs.
Record the exact tested commit, runtime, backend and results even for aborted arms.

## Proposed signatures, not available APIs

Package `com.cra.figaro.library.rfs`. `Point` means `Vector[Double]`; `Spatial`
means `GaussianDistribution | MultivariateGaussianDistribution` (scalar or 2D
respectively). `Limits` and `Work` are immutable, explicitly supplied, no defaults.
The element uses the owning Figaro sampling context; detached calls use only `rng`.

```scala
PointSet.apply(dimension: Int, points: Vector[Point]): PointSet
PointSet.dimension: Int
PointSet.points: Vector[Point]
Limits.apply(maxPoints: Int, maxCalls: Int): Limits
Work.apply(maxVisits: Int, cancelled: () => Boolean): Work
BernoulliSet.apply(existence: Double, spatial: Spatial): SetLaw
IidCluster.apply(weights: Vector[Double], spatial: Spatial): SetLaw
PoissonSet.apply(rate: Double, spatial: Spatial): SetLaw
SetLaw.dimension: Int
SetLaw.maxCardinality: Option[Int]
SetLaw.sample(rng: scala.util.Random, limits: Limits): PointSet
SetLaw.logDensity(value: PointSet): Double
SetLaw.logCountMass(count: Int): Double
SetLaw.expectedCount: Double
Population.apply(law: SetLaw, limits: Limits)(using Name[PointSet], ElementCollection): Population
DetectionModel.apply(pD: Double, noise: Spatial, rate: Double, clutter: Spatial): DetectionModel
DetectionModel.score(objects: PointSet, observed: PointSet, work: Work): Score
DetectionModel.attach(root: Population, observed: PointSet, work: Work): Unit
Score.logLikelihood: Double
Score.visits: Int
Score.spatialEvaluations: Int
```

`Population` is an atomic `Element[PointSet]` with `HasLogDensity[PointSet]`;
both MH entry points must throw `UnsupportedOperationException` before drawing.
`observe` fixes the population. `attach` adds exactly one log constraint, never
observes the latent set and rejects duplicate attachments or an already observed
root. Only a fixed bounded root is eligible, never Poisson (even rate zero), an
arbitrary graph or unknown support. A missing observation means no attachment.
An empty completed opportunity still contributes a likelihood. Noise is additive,
zero-mean, dimensions match; retain the Gaussian kernels' validation limits.

## Deterministic manifest and decision rules

Use the executable manifest's exact decimals and rational inputs. Compare probabilities
with absolute error at most `1e-12 + 1e-10*abs(reference)`, expected counts with the
same rule, finite natural logs within `1e-10` absolute (`1e-8` for counts 256, 4096,
4097, extreme scales and offsets of magnitude at least 40). Test log values even when
ordinary densities underflow. Exact zeros, support, refusal categories, point identity,
integer work counts and absence of retries must agree exactly. Never accept NaN.
The 60/100-digit comparisons use relative `1e-48` for nonzero outputs and equality
at zero. This checks reference stability, not implementation accuracy. The larger
tail allowance covers accumulated binary64 log arithmetic, not loss of support.

1. **Counting measure.** All 16 subsets of four independent sites with probabilities
   `(1,2,3,4)/5`. Site 0 present and 3 absent has mass `1/25`; conditional mass of
   `{0,2}` is `9/25`. No factorial in this discrete control.
2. **Continuous laws.** `B0,B,B1` have existence `0,0.6,1`; `I,I6` have weights
   `(1,2,3,0,1,0,1)` and unit mass at six. `P0,P,P64` use rates `0,2,64`.
   Check log counts `0,1,2,6,7,64,256,4096,4097` and expected count. Gaussian means
   zero, variance one or covariance `((1,.5),(.5,2))`. For supported counts through
   seven in that list use points `i/2` or `(i/2,0)` starting at zero. Also check
   unsupported counts as exact zeros. `continuous()` supplies scores and boundary
   offsets. Check reversed inputs. Conditional Gaussian integration gives unit mass;
   dividing the symmetric product coefficient by `n!` must give the count PMF.
   Compare log of integer factorial against summed logs. Poisson sums through 256
   are a precision check only: for rate <=64 the omitted mass is bounded by mass at
   257 divided by `1-64/258` by successive ratios. No renormalization. The chance
   of no positive first coordinate is the count PGF at 1/2, `exp(-rate/2)` for Poisson.
3. **Associations.** Every `n,m` in 0..6, all four zero/nonzero miss and clutter
   combinations, otherwise `miss_i=(i+1)/9`, `clutter_j=(j+1)/8`,
   `hit_ij=(1+i+2j)/19` (zero-based). Compare measurement-first enumeration with
   object-first mask aggregation and one/two-object expansions. Future object-first
   scorer must be checked against the measurement-first oracle, not its own recursion.
   In both dimensions `continuous()` additionally freezes six Gaussian score shapes,
   reversed inputs, `pD=.6`, rate `.5`, noise and clutter as in item 2. Multiply by
   `exp(-rate)` once, never divide by clutter or insert an extra `m!`.
4. **Integrated scans.** `SCANS` specifies `(prior,pD,rate,noise SD,observations)`;
   objects standard normal, clutter normal with SD 2. Compare Gaussian convolution
   and exhaustive assignments with summing detected subsets of size k weighted by
   `n!/(n-k)!`. `posterior(name)` returns evidence density, omitted measurement count
   probability, then posterior masses (none at zero evidence). Include `empty`,
   `ambiguous`, `perfect`, `blind`, `narrow`, `impossible`, `certain-empty`.
   The tail is from binomial detections plus Poisson clutter, not a conditioning
   constant. Separately test no attachment (unit likelihood). In `perfect` a sample
   of only empty populations has zero total weight despite positive analytic evidence.
5. **Faults.** Replay all `ProtocolTests` malformed cases and Scala injection paths.
   Invalid inputs → `IllegalArgumentException` (including negative count, invalid or
   mismatched dimensions, signed-zero duplicates, singular all-ones covariance,
   zero SD and nonfinite parameters). Valid empty sets retain dimension. No aliasing,
   rounding or tolerance merging. Unrepresentable positive weights, overflowing sums,
   finite `1e308` under a standard Gaussian with unrepresentable log score, or a
   generated point collision → `ArithmeticException`. True zero → `-Infinity`.
   A sampled collapse must be reported as such before normalization, not as a proof
   of impossibility. Runtime tests must inject these actual failures, not only mock them.

## Work and statistical contract

Hard per-draw ceilings: 4,096 points and 100,000 calls to the caller RNG, including
spatial draws (count each exposed `nextDouble`/`nextGaussian` request once, including
uniform calls from the Commons adapter). Count zero-rate bypass consumes no RNG.
Force a zero call budget, a zero allocation budget for a positive draw, and simulated
counts 4,096/4,097. No retry, flooring, dropped particles or successful-only estimates.
For the bounded scorer reject either size above six before scoring. Use at most
`n*m+m` spatial scores and 100,000 recursive visits including root and leaves.
For full object-first traversal visit `sum_{i=0..n} leaves(i,m)` nodes, no pruning;
at 6×6 both directions give 18,703 visits, 13,327 leaves and at most 42 scores.
Inject visit limit 18,702 and cancellation at the second visit. Resource refusal →
`IllegalStateException`, cancellation → `CancellationException`; neither returns
a partial result or becomes `Importance.Reject`. Log work at failure as well as success.

For later validation run `schedule()` in order, completing qualification for a stage
before its confirmation. Stage 2 owns `forward` and `chain`, Stage 3 the five noisy
scans. Use `SamplingRandom.Algorithm.Lxm` with the signed big-endian first 8 bytes
of SHA-256 of the exact ASCII key in `stream()`. Distinct case/arm/repetition/phase
keys, repetitions 0..15. No draws for these streams in Stage 1; the Scala smoke seeds
are separate. Freeze candidate before confirmation; no selection or interim stopping.

| Panel (each phase) | Attempts per repetition per case and arm | Pooled gate per phase, case and arm |
| --- | ---: | --- |
| Eight laws × both dimensions, forward only | 8,192 | Absolute error ≤0.01 for each of counts 0..6, >6, 64, and no positive first coordinate |
| `chain`, `empty`, `ambiguous`, `perfect`, `blind`; candidate and manual | 16,384 | Every posterior count (or branch) within 0.02 absolute, evidence within 5% relative |
| `narrow`; candidate and manual | 65,536 | Same posterior and evidence gates |

The chain selects `B` or `I` with equal chance, directly observes singleton `{0}`
under standard normal spatial laws. Evidence is `(.6+.25)/2` times the standard
normal density at zero, branch B posterior `12/17`. Manual chain uses a discrete
branch with analytic singleton log weight. Manual noisy arm uses a count `Select`,
independent Gaussian draws and measurement-first likelihood in a log constraint.
Compare each arm independently to the analytic result. For the two impossible cases
force one attempt per supported count with points `i/2`: all weights must be zero,
no posterior. For sampled collapse force four empty draws on `perfect`. No stochastic
success criterion substitutes for these deterministic cases.

Pool unnormalized weights and denominators, never average normalized replicates.
Require one returned weight per attempt, no hard rejection or replacement; compare
both the public evidence result and the independently accumulated log mean. Zero
total in a positive-evidence repetition, an unexpected refusal, nonfinite value,
missed budget or incomplete arm fails qualification. Preserve every attempt count,
failure category, per-repetition outputs, duration, peak process memory, evaluations
and visits. Limits: 6 GiB JVM heap, 8 GiB peak process working set, 300 seconds per
repetition including graph construction and cleanup, excluding compilation. These
are operational stop limits, not measured candidate performance. The complete
schedule has 13,631,488 attempts across both phases, not an adaptive target.

**Why these budgets.** For independent prior draws let `W = likelihood / exact evidence`,
so `E W=1`. Replace each hit density by its peak, sum the positive terms and maximize
over supported counts. `ProtocolTests` verifies upper bounds `B` on W of 4, 3, 7, 2,
34 respectively for empty, ambiguous, perfect, blind and narrow. Chain has B=2 by
equal prior weights. For an indicator H of posterior probability q, `W(H-q)` has
mean zero, magnitude ≤B and variance ≤`B*q*(1-q)` ≤`B/4`. Test its pooled mean
within 0.019 as well as `mean(W)` within 0.05 of one (variance ≤B). The resulting
ratio error is ≤`0.019/0.95 = 0.02`. Forward indicators have variance ≤1/4.
Use the two-sided bounded Bernstein bound `2 exp(-N t²/(2(v+Bt/3)))` with N pooled
attempts and per-draw variance bound v. Each bound must be below `0.01/1024`;
at most `2*(16*10 + 12*8) = 512` distinct statistical events across both phases.
This is a conservative design under independent, correctly sampled draws, not a
guarantee for correlated samples, adaptive stopping, numerical bias or arbitrary
models. ESS alone cannot pass the gate. The optional dynamic example is parked.

## Execution record

2026-12-12: Python 3.14.6, all ten independent checks passed locally. Earlier
precision run failed for `I6` at six: subtracting differently evaluated log
factorials left `1e-59` versus `1e-99` for log mass zero. The reference now uses
the normalized PMF directly, retaining both independent factorial and integral
checks at the same tolerance. No candidate results informed this correction.

Scala 3.9.0, Java 17, ScalaTest 3.2.20, direct compiler and runner against the
release-notes-matched Figaro 7.4.1 thin JAR (SHA-256
`cdf9a7fdaa9c3beb1f3fcb1feb6ead3b525c28e5920246cd5b3bbf4d5c963adb`), not full sbt CI.
Initial result 4/5: log evidence 0 instead of −1000. Expanded suite 5/6: both MH
paths refuse, all 12 injected fault paths propagate once, caller RNG and budget
probes pass, and total weights agree. **Public log evidence fails 12/12**: direct
and constraint, one and four draws, log weights −1000, log(0.5) and −∞. With one
draw at 0.5 the reported log evidence is 0.4054651081 rather than −0.6931471806.
[Importance](../Figaro/src/main/scala/com/cra/figaro/algorithm/sampling/Importance.scala)
initializes and resets its log sum to 0, adding unit mass before dividing by attempts.
[WeightedSampler](../Figaro/src/main/scala/com/cra/figaro/algorithm/sampling/WeightedSampler.scala)
uses −∞ for the separate total. This does not establish a posterior failure.

**Exit rule:** all independent controls and all six boundary tests must pass. Review
the evidence defect separately, including reset and rejection accounting. Do not
substitute the total-weight accessor to waive the failed gate. No runtime stage
or promotion until the applicable gates pass and the next work is authorized.

### 2026-12-13 repair rerun

**Stage 1 passed locally.** Reproduced all 12 evidence discrepancies on 7.4.1.
Checked both source digests and the reserved seed digest above. With only the
[importance accumulator correction](MIGRATION.md#importance-evidence-correction-742)
in runtime code, 10/10 Python and 6/6 Scala controls passed unchanged, including
all 12 evidence cases. Direct Scala 3.9.0 compilation and ScalaTest against 7.4.1
with the repaired sampler first on the classpath; not a packaged release or CI.
All four additional [evidence regressions](../Figaro/src/test/scala/com/cra/figaro/test/algorithm/sampling/ImportanceEvidenceTest.scala)
passed, including restart and rejected attempts. The new named-evidence test initially
assumed a random condition had a fixed attempt count; the corrected test scripts
three rejections and one success. No frozen fixture or tolerance changed.
No Stage 2/3 candidate streams used; no FISST runtime work or promotion.

### Stage 1 closeout on 7.4.2

The unchanged six Scala boundary tests passed against the published 7.4.2
thin JAR (SHA-256 `971e9c8591268efc65f4e64df0ddc52a671f3f24dcfcea91b44d8a93d57ad655`).
No sampler override was present. This includes all twelve public evidence
cases and the separate weight check. All ten independent Python controls and
all three digests passed. The original failure remains recorded above.
The [Stage 1 branch run](https://github.com/mattwilkinsphoto/figaro/actions/runs/49351819239)
passed both suites and the separate importance evidence regressions on `9cf2da3`. Stage 1 establishes the engine boundaries
and reference calculations only. It does not qualify a set-valued candidate.
