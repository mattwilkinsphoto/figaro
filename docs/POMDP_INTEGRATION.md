# DEC-03 • Always-adaptive arithmetic with exact escalation

**[Published and verified in 7.7.0](MAVEN_CENTRAL.md#figaro-770-on-maven-central).** The candidate passed the revised independent confirmation with the frozen tolerances and performance requirements. The initial confirmation was blocked by a checker assumption and remains a failed attempt. The release adds the opt-in planner and preserves the stopping estimator and inference defaults.

## Why the change helped

The previous model-level rule selected arithmetic from the probability grid and horizon. That choice did not pass integrated confirmation. This investigation gave every model the same arithmetic strategy. Each operation starts on binary64 values when they remain exact. If a residual test cannot certify the result, the implementation carries the exact value for that expression and its descendants. It keeps the original support and midpoint checks. A narrow operand converted repeatedly now shares its exact decimal conversion. A denominator shares the comparison threshold used to detect nonrepresentable positive mass. Both caches are local lazy values, with no shared global table.

The distinction between exact conversion of a binary value and parsing its displayed decimal matters here. See the [Java 17 BigDecimal contract](https://docs.oracle.com/en/java/javase/17/docs/api/java.base/java/math/BigDecimal.html) and the earlier research on [adaptive precision](https://www.cs.cmu.edu/~quake/robust.html). These are background for the design. The tests below establish the observed Figaro behavior.

On 60 retained matched models the original adaptive path made 39,217 exact conversions and 24,698 threshold calculations. The candidate made 21,355 and 3,024 respectively. The counts of wide results and ratio paths matched. This supports a plausible mechanism for the time savings. The experiment did not separate the two cache effects or measure retained heap.

## Qualification and the failed first confirmation

The original oracle verified 2,054 primitive witnesses with uncertain sums, products, underflow and ratio cases. We tested both the original primitive harness and a test copy of the candidate kernel. The 41 anchor controls, graph checks and comparisons to nine archived R results passed. R itself was not rerun. All 644 earlier models passed, including 40,475 reachable histories. The 31 original raw refusal controls and six extra cases were retained. Three unsupported settings are excluded by the public types, leaving 34 public counterparts. Their required classifications were unchanged.

The first new panel failed before timing. For a2ordinary3031233 and a2ordinary3031245, rational transition rows summed to one. The sum of their rounded binary inputs rounded to 0.9999999999999999. DEC-01 normalized them as documented, with a maximum change of 1.11 × 10⁻¹⁶. In the first model the maximum binary denominator exponent changed from 58 to 59. Replay had computed the width before normalization. A second checker assumed no rows had been corrected. All three solvers gave identical non-time traces. The post-failure diagnostic reproduced both corrections from the input and checked all 45,665 histories. It did not convert the failed run into a pass.

We froze a separate revision, A2.1, with the same planner binaries. It computes row sums from exact fractions of the binary inputs, rounds once, independently reconstructs normalized rows and checks support, widths, correction coordinates, counts and magnitudes against every arm. Sixteen negative controls passed. The original rational, LP, policy, tie, work, refusal and regret checks remain in force. The binary reference uses the original checker for unchanged rows and exactly the same recurrence on independently normalized inputs for corrected rows.

The revised replay passed all 768 retained models, including both regressions. We then locked a separate generator and a new 124-model holdout. Two additional corrected cases occurred naturally, bOrd3031435 and bOrd3031443. Their metadata and reference results also agreed. No case was dropped, reseeded within a panel or timed twice to select a winner.

| Confirmation metric | New holdout | Combined |
| --- | ---: | ---: |
| Models passing | 124/124 | 892/892 |
| Reachable histories including leaves | 5,190 | 50,855 |
| Action values | 2,916 | 27,449 |
| Clear choices agreeing with reference | 1,414 | 13,286 |
| Exact ties / additional near ties | 2 / 2 | 35 / 38 |
| Rare positive / impossible reports | 4 / 8 | 33 / 328 |
| Models with exhaustive policy enumeration | 124 | 859 |
| Largest posterior L1 error | 1.59 × 10⁻¹⁶ | 1.59 × 10⁻¹⁶ |
| Largest absolute action-value error | 2.64 × 10⁻¹¹ | 2.64 × 10⁻¹¹ |

## Timing and decision

Each entry is the median of three summed workflow times in milliseconds. Each workflow includes model construction, optimization and replay of the selected policy. Each round rotated the three implementations in separate JVMs with a 1 GiB heap, no dedicated warm-up and the same shuffled order. Each matched row contains 12 fresh models. Medians need not add.

| Panel | Exact-only | Original adaptive | A2 |
| --- | ---: | ---: | ---: |
| Fresh, 124 | 192.57 | 167.35 | **135.41** |
| Five-bit | 17.70 | 3.03 | 2.63 |
| Twelve-bit | 17.64 | 16.40 | 14.23 |
| Twenty-four-bit | 18.99 | 19.22 | 16.92 |
| Fifty-one-bit | 19.20 | 22.90 | 17.43 |
| Thousandths | 30.12 | 34.08 | 27.15 |
| Combined, 892 | 1,903.41 | 1,522.01 | **1,180.10** |



A2 saved 19.1% relative to the faster fixed arm on the holdout. The limit was 150.62 ms. It won three rounds, with two required. Its largest ratio to exact among the five grids and combined panel was 0.908, below the ceiling of 1.10. On the combined panel A2 saved 22.5% relative to original adaptive. Median process wall times were 2.20, 1.83 and 1.50 seconds in table order. Process peak working sets were 833, 851 and 841 MiB. These peaks include JVM overhead.

The workflow is synthetic and bounded. Three rounds on one host establish neither a portable speedup nor worst-case latency. The fastest small-grid median is only 2.63 ms across 12 models. Cache fields may increase memory per object. This experiment cannot attribute the improvement to a single code change. Computationally independent checks used separate algorithms, fresh data and the same machine. No independent human review is claimed.


## Integration review

The [API guide](FINITE_HORIZON_POMDP_API.md) describes the 7.7.0 planner.
The [older selector](POMDP_SELECTION.md) remains a research comparator. All models
now report `Arithmetic.Adaptive`, even when individual operations escalate.
`ExactIntermediates` is retained for interpreting comparisons. There is no
public switch. Width measures the normalized inputs and is descriptive.

Each lazy value belongs to one immutable arithmetic operand. Its lifetime can
extend through a retained model or policy tree. The only shared constants
carry no per-model keys. Search counters, branch maps under construction
and work accounting are local to each call. Simultaneous calls can multiply
memory use. Caps apply separately and provide no process-wide resource limit.

For an isolated check, run [the packaged consumer](../tools/acceptance-consumer/src/pomdp/scala/FiniteHorizonPOMDPConsumerCheck.scala)
against the candidate Maven layout with the expected thin JAR hash. With a
0.4 prior, sensitivity 0.9 and false positive probability 0.2, the correct
classification probability is 0.4 × 0.9 + 0.6 × 0.8 = 0.84. A report costs
0.10, so the optimal value is 0.74 versus 0.60 without it. The client also
checks a zero-mass report, a budget refusal, corrected row width and repeated
concurrent use of one model. This bounded check gives no general guarantee
for mutable Figaro graphs.

## Production integration results

[All five CI jobs](https://github.com/mattwilkinsphoto/figaro/actions/runs/50988619117)
passed on [the integration snapshot](https://github.com/mattwilkinsphoto/figaro/commit/f9f15638ae45c174674860e687db1fcedafedbca).
The source and tests matched the confirmed implementation. Two clean sbt
builds produced identical thin and fat JARs. The following results concern
that snapshot. Publication and final-coordinate acceptance are separate steps.

| Check | Result |
| --- | --- |
| Packaged replay against frozen references | 892 models, 50,855 histories, 27,449 forecasts and 328 impossible reports matched. The correction and width report matched byte for byte. |
| Adverse inputs | All 34 public refusal cases passed. The public types exclude the other three raw unsupported settings. |
| Compatibility | Binary checks passed across nine 7.x releases through 7.6.0. Scala 3 TASTy checks passed on seven from 7.2.0 through 7.6.0. All 2,475 prior class and TASTy entries were byte-identical. |
| Independent client tests | Eleven clients passed against the downloaded JAR. All ten existing clients compiled against 7.6.0 also ran with the replacement alone. Six guide examples and 99 planner, decision and filtering tests passed. |
| Resource checks | Four threads completed 64 solves and policy replays on one model. Six object traversals found one retained branch and belief per selected history. Tiger at horizon four retained 31 of 1,555 visited histories. |

This replay exercised the previous independent holdout again. It supplied
no new timing measurement or additional independent panel. A planner change
requires fresh independent confirmation. Existing inference, stopping and
defaults remain unchanged.

See [POMDP-01](RESEARCH_REFERENCES.md#pomdp-01) and [POMDP-02](RESEARCH_REFERENCES.md#pomdp-02).
