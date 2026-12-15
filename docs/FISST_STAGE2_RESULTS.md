# Stage 2 results for random finite sets

**Passed on 2026-12-14 within the frozen scope.** Stage 2 added three Gaussian
population laws and static Figaro composition. It leaves stopping, sampling defaults
and existing elements unchanged. See the subsequent [static candidate scope](FISST_STAGE3_RESULTS.md#candidate-scope). Tracking remains out of scope. See the [user guide](FINITE_SETS.md), [protocol](FISST_VALIDATION_V1.md)
and research [RFS-01](RESEARCH_REFERENCES.md#rfs-01), [RFS-03](RESEARCH_REFERENCES.md#rfs-03)
and [RFS-04](RESEARCH_REFERENCES.md#rfs-04).

## What was tested

[Stage 1 CI](https://github.com/mattwilkinsphoto/figaro/actions/runs/49351819239)
passed all five jobs on `9cf2da3`. Both stages retain the original 7.4.1 failure.
The frozen [Python controls](../tools/test_fisst_stage1.py) and
[boundary tests](../Figaro/src/test/scala/com/cra/figaro/test/modernization/FisstBoundaryTest.scala) passed with 7.4.2.

Stage 2 used commit `68d6d4a80708c205f9dedb1af8fd4782996b8acf`.
Scala 3.9.0 compiled just the new package and tests against the unchanged 7.4.2
thin JAR listed in the protocol. Local runs used Temurin 17.0.4, Commons Math
3.6.1, LXM, Python 3.14.6 and psutil 7.2.2. The confirmation driver verified
the commit, compiled class and dependency hashes, runtime versions and passing
qualification records before starting. All 576 stream keys produced distinct seeds.
Independence here means separately reserved streams and an analytic reference
implemented outside Figaro. Both arms use the same importance engine.

The [Stage 2 tests](../Figaro/src/test/scala/com/cra/figaro/test/modernization/FisstStage2Test.scala)
check 247 independent reference rows plus canonicalization, malformed inputs,
resource and numerical refusals, cancellation, RNG ownership, graph lifecycle,
direct observation and both MH refusals. The first combined run passed 12/13.
The new test assumed clearing an observation would draw later. Figaro draws
immediately. Checking the refusal at that call and adding a successful
regeneration case gave 13/13. No frozen criterion or runtime change followed.
An external example initially used a package-private scope helper. The public
examples ran successfully with a local contextual Universe.

## Results and interpretation

Each phase returned all 2,621,440 attempts without retries, refusals, missing
records or zero-total repetitions. Each forward case pooled 16 × 8,192 draws.
Across all 160 indicator comparisons in each phase, the largest absolute errors
were 0.002480 (certain singleton, 2D) and 0.002051 (existence 0.6, 1D), below
0.01. This checks the prescribed count bins and first-coordinate event. It
does not characterize arbitrary rare tails or spatial dependence.

Each chain arm pooled 16 × 16,384 raw weights. The exact posterior was
12/17 = 0.70588235 and the evidence density was 0.425/√(2π) = 0.16955047.
The manual arm used a log constraint. The candidate directly observed a
singleton from a mixture of population laws. Both arms had to match the
analytic result independently. Public log evidence and posterior also agreed
with the independent accumulation in every repetition.

| Phase | Arm | Posterior | Evidence | Relative evidence error | Absolute centered statistic |
| --- | --- | ---: | ---: | ---: | ---: |
| Qualification | Candidate | 0.706066 | 0.169581 | 0.0182% | 0.000184 |
| Qualification | Manual | 0.706452 | 0.169646 | 0.0565% | 0.000570 |
| Confirmation | Candidate | 0.705198 | 0.169435 | 0.0679% | 0.000684 |
| Confirmation | Manual | 0.706158 | 0.169597 | 0.0273% | 0.000276 |

Limits were 0.02 absolute posterior error, 5% relative evidence error and
0.019 for the centered statistic. Both phases passed. No model selection,
stopping, rejection-based replacement or averaging normalized replicates was used.

| Phase | Forward points | Chain weights checked | Association visits | Slowest repetition | Largest peak working set | Sum of per-process wall times |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Qualification | 19,886,870 | 524,288 | 0 | 0.389 s | 729,767,936 bytes | 92.58 s |
| Confirmation | 19,879,760 | 524,288 | 0 | 0.351 s | 729,718,784 bytes | 89.78 s |

The per-repetition timer covers graph creation through cleanup. Wall times
include fresh JVM launches. Each process used a 6 GiB heap ceiling, a 300 s
deadline and an 8 GiB peak working-set gate. OS high water was read after
cleanup before allowing the JVM to exit. These are validation costs, not
throughput or speedup claims. No association or noisy measurement model ran.

## Reproduce

Run in a clean checkout of the frozen commit. Execute the Stage 1 commands in
the protocol, then `python -B tools/test_fisst_stage2.py` and the Scala suite
`com.cra.figaro.test.modernization.FisstStage2Test`. For the offline experiment
set `FISST_CLASSPATH` to the compiled main and test classes and their full
runtime classpath, using the platform separator. Use JDK 17, Python 3.11+
and psutil on Linux or Windows. On Windows set `FIGARO_WORKSPACE_OWNER` to the
authorized workspace account for explicit access checks. Create an empty
directory outside the checkout named `../fisst-run`.

```text
python -B tools/run_fisst_stage2.py qualification ../fisst-run
python -B tools/run_fisst_stage2.py confirmation ../fisst-run
python -B tools/fisst_stage2_oracle.py confirmation ../fisst-run/confirmation.jsonl
```

The [driver](../tools/run_fisst_stage2.py) launches the
[Scala harness](../Figaro/src/test/scala/com/cra/figaro/test/modernization/FisstStudy.scala) in manifest order.
The [oracle](../tools/fisst_stage2_oracle.py) verifies the schedule and pools
raw counts and weights. Preserve the freeze file, per-repetition JSONL,
summaries and any failed run. Replaying these streams cannot supply another
fresh confirmation. The remaining 8,388,608 scheduled attempts belong to
Stage 3 and were deliberately left unused.
