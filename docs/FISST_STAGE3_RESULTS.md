# Stage 3 validation of bounded noisy observations

**Both frozen panels passed locally on 2026-12-14.** The candidate is a
single-scan likelihood for static importance inference. This result does
not promote a filter, change the stopping estimator or modify sampler defaults.

[User guide](FINITE_SET_OBSERVATIONS.md) · [Protocol](FISST_VALIDATION_V1.md) ·
[Stage 2](FISST_STAGE2_RESULTS.md) · [RFS-02](RESEARCH_REFERENCES.md#rfs-02) ·
[RFS-04](RESEARCH_REFERENCES.md#rfs-04)

## What the comparison establishes

Two ambiguous measurements do not prove that two objects exist. In the
frozen example, integrating over Gaussian locations and all possible
assignments gives a probability of 0.597116 for exactly two objects.
The candidate obtained 0.596517 in qualification and 0.596893 in confirmation.
At perfect detection with no clutter, every supported positive-weight
sample had exactly two objects. With detection disabled the posterior stays
at the prior despite an evidence density of only 2.04745 × 10⁻²⁷.

The [production candidate](../Figaro/src/main/scala/com/cra/figaro/library/rfs/DetectionModel.scala)
uses the disjoint partition likelihood in equations (5)–(6) of
[García-Fernández et al.](https://arxiv.org/html/1703.04264v4).
It assigns objects to measurements in log space, with a separate option
for misses. Unmatched measurements contribute clutter intensity. The
Poisson exponential occurs once. There is no division by intensity and no
extra measurement factorial.

The [manual graph](../Figaro/src/test/scala/com/cra/figaro/test/modernization/FisstScanStudy.scala)
uses a discrete count, independent standard normal elements, a prefix of
the draws of the selected length, and a measurement-first log constraint
computed from ordinary products on these small fixtures. Both arms use
Figaro Importance. They have distinct LXM streams and different likelihood
implementations. This is not an independent implementation of Importance.
The [external analytic reference](../tools/test_fisst_stage1.py) integrates
Gaussian locations and checks measurement-first enumeration against a
separate sum over subsets. It supplies count posteriors and evidence for
each arm independently. No estimates from either arm tune the other.

## Frozen outcome

Commit `a0dae0f0cd541a66dba9f3e6121d09abef60fbc0`, Scala 3.9.0,
Temurin 17.0.4, Python 3.14.6, psutil 7.2.2. Local direct compilation
used the new finite-set package with the unchanged 7.4.2 release JAR
identified in the protocol. Confirmation rechecked qualification,
the clean commit, class files, scan fixture, dependency hashes and toolchain.
Each phase used 16 repetitions per case per arm at 16,384 attempts each
(65,536 for narrow). All 320 streams were distinct and separate from Stage 2.
The ten unreserved smoke runs are excluded by design.

The [checker](../tools/fisst_stage3_oracle.py) pools unnormalized
weights by cardinality. Each repetition also had to match public log
evidence and normalized count probabilities against its raw totals.
The table gives the largest absolute error over counts, relative error of
the evidence density, and the largest absolute centered statistic defined
in the protocol. Limits are 0.02, 5% and 0.019 respectively. Values are
rounded for display. Small displayed zeros can reflect rounding.

| Phase | Case | Arm | Posterior error | Relative evidence error | Centered |
| --- | --- | --- | ---: | ---: | ---: |
| qualification | empty | candidate | 0.0008365 | 0.067720% | 0.0008371 |
| qualification | empty | manual | 0.0003448 | 0.157536% | 0.0003443 |
| qualification | ambiguous | candidate | 0.0006425 | 0.084059% | 0.0006431 |
| qualification | ambiguous | manual | 0.0023959 | 0.284857% | 0.0023891 |
| qualification | perfect | candidate | 0.0000000 | 0.195523% | 0.0000000 |
| qualification | perfect | manual | 0.0000000 | 0.149329% | 0.0000000 |
| qualification | blind | candidate | 0.0001160 | 0.000000% | 0.0001160 |
| qualification | blind | manual | 0.0008026 | 0.000000% | 0.0008026 |
| qualification | narrow | candidate | 0.0000499 | 0.011101% | 0.0000499 |
| qualification | narrow | manual | 0.0002028 | 0.341266% | 0.0002035 |
| confirmation | empty | candidate | 0.0035683 | 0.568854% | 0.0035886 |
| confirmation | empty | manual | 0.0008578 | 0.195174% | 0.0008594 |
| confirmation | ambiguous | candidate | 0.0002760 | 0.036317% | 0.0002759 |
| confirmation | ambiguous | manual | 0.0006689 | 0.367015% | 0.0006664 |
| confirmation | perfect | candidate | 0.0000000 | 0.057190% | 0.0000000 |
| confirmation | perfect | manual | 0.0000000 | 0.093874% | 0.0000000 |
| confirmation | blind | candidate | 0.0001923 | 0.000000% | 0.0001923 |
| confirmation | blind | manual | 0.0000443 | 0.000000% | 0.0000443 |
| confirmation | narrow | candidate | 0.0002410 | 0.523752% | 0.0002423 |
| confirmation | narrow | manual | 0.0000832 | 0.124695% | 0.0000831 |

| Phase | Attempts returned | Spatial evaluations | Association visits | Peak working set (bytes) | Slowest repetition | Sum of JVM wall times |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Qualification | 4,194,304 | 11,011,947 | 29,134,876 | 328,716,288 | 0.356 s | 78.90 s |
| Confirmation | 4,194,304 | 11,012,129 | 29,178,501 | 327,221,248 | 0.334 s | 78.60 s |

One likelihood and one weight returned per attempt. No hard rejections,
retries, failed repetitions or sampled collapses occurred in these panels.
A separate decimal recalculation checked all 320 records, public values,
work and pooled criteria, using the combinatorial node count for each
traversal direction. A fresh JVM per repetition used a 6 GiB heap ceiling.
The study timer includes graph construction and cleanup. Process wall times
also include launch. All repetitions passed the 300 second and 8 GiB
working-set limits. This is not a speed comparison.

## Deterministic gates and limits

The [Scala suite](../Figaro/src/test/scala/com/cra/figaro/test/modernization/FisstStage3Test.scala)
compares all 196 rational table shapes and 12 Gaussian scores against the
[reference fixture](../Figaro/src/test/resources/fisst-stage3-v1.txt).
The largest tree visited 18,703 nodes and 13,327 leaves with 42 spatial
scores. A limit of 18,702 refused. Cancellation at the second node reported
one completed visit. Missing and empty evidence, duplicate attachment,
Poisson refusal, invalid inputs, extreme scores and propagation through
Importance were tested. Both impossible scans had zero weight for each
supported count. A forced batch of four empty populations for the perfect
scan also had zero weight despite positive analytic evidence. Neither case
has a usable sampled posterior.

The analytic omitted probabilities above six measurements were about
0.00536662 for empty and ambiguous, zero for perfect and the two impossible
controls, and 6.96808 × 10⁻¹⁰ for narrow. In blind, only about
1.68619 × 10⁻²⁰ of the count mass lies at or below six. That deliberately
adverse case checks the original likelihood at an unusual scan size. A
six-point scorer is impractical for typical scans at that clutter rate.
No tail was removed or renormalized. The statistical panels are scalar.
Bivariate support was checked deterministically. The optional dynamic
experiment remains parked.

## Candidate scope

[Stage 3 branch CI](https://github.com/mattwilkinsphoto/figaro/actions/runs/49474582586)
and packaged-consumer checks covered the static APIs. The frozen runs above
predate the [shared query repair](MIGRATION.md#zero-weight-posterior-queries-750).
That guard concerns queries after total weight vanishes. The earlier results
stand on their original inputs. The static APIs shipped in [7.5.0](MAVEN_CENTRAL.md#zero-weight-query-releases).

## Reproduction

From a clean checkout of the frozen commit run the Stage 1 and 2 checks
plus `python -B tools/test_fisst_stage3.py` and the Scala suite
`com.cra.figaro.test.modernization.FisstStage3Test`. For the offline panels
set `FISST_CLASSPATH` to the main and test classes, test resources and all
runtime dependencies using the platform separator. Follow the [Stage 2
environment instructions](FISST_STAGE2_RESULTS.md#reproduce) with an empty
external directory `../scan-run`. The [driver](../tools/run_fisst_stage3.py)
refuses an incomplete or changed qualification before confirmation.

```text
python -B tools/run_fisst_stage3.py qualification ../scan-run
python -B tools/run_fisst_stage3.py confirmation ../scan-run
python -B tools/fisst_stage3_oracle.py confirmation ../scan-run/confirmation.jsonl
```

Preserve the freeze, JSONL, reports and failure logs. Reusing these keys is
a replay. It cannot serve as new independent confirmation.
