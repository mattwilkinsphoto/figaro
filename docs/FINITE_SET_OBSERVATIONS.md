# Inferring a population from noisy observations

**Included in the 7.5.0 source candidate.** Build this checkout for the examples.
Released 7.4.2 does not include this package.

## Overview

A completed scan contains points. Some may be spurious, some objects may
have been missed, and a real detection may be displaced by noise. The
`DetectionModel` sums the likelihoods of every valid way to explain the scan.
It can score a hypothetical population directly or add one likelihood to a
bounded Figaro population so that static Importance can infer its size.

The model assumes independent detections with a common probability, at most
one measurement per object, independent zero-mean Gaussian measurement errors,
and independent Poisson clutter. Locations share a coordinate system and units.
See the [point measurement model](RESEARCH_REFERENCES.md#rfs-02).

## Quick start

1. Choose the prior, sensor and explicit budgets. Here Gaussian scales are
   standard deviations. Each object is detected with probability 0.6 and
   each scan has 0.5 spurious points on average.

```scala
import com.cra.figaro.algorithm.sampling.Importance
import com.cra.figaro.language.*
import com.cra.figaro.library.atomic.continuous.GaussianDistribution
import com.cra.figaro.library.rfs.*

val location = GaussianDistribution(0, 1)
val populationLaw = IidCluster(Vector(1, 2, 3, 0, 1, 0, 1), location)
val limits = Limits(4096, 100000)
val work = Work(100000, () => false)
val sensor = DetectionModel(0.6, location, 0.5, GaussianDistribution(0, 2))
val scan = PointSet(1, Vector(Vector(-0.25), Vector(0.25)))
```

2. Check how plausible the two measurements are given exactly one object.
   The result includes the work actually performed.

```scala
val hypothesis = PointSet(1, Vector(Vector(0.0)))
val result = sensor.score(hypothesis, scan, work)
println((result.logLikelihood, result.visits, result.spatialEvaluations))
```

3. Let the population vary and query its count. The two observations can
   have several explanations. On the frozen model the chance of exactly
   two objects is about 60%. Smaller Monte Carlo runs will vary.

```scala
val graph = new Universe
try {
  given Universe = graph
  val root = Population(populationLaw, limits)
  sensor.attach(root, scan, work)
  val count = Apply(root, (x: PointSet) => x.points.size)
  val sampler = Importance(16384, count)
  try {
    sampler.start()
    if (sampler.getTotalWeight == Double.NegativeInfinity)
      println("No sampled population has positive weight. No posterior available.")
    else {
      println(sampler.probability(count, 2)) // near 0.5971
      println(sampler.logProbEvidence)
    }
  } finally if (sampler.isActive) sampler.kill()
} finally graph.clear()
```

## Three common patterns

### 1. Distinguish a completed empty scan from missing data

For one object, an empty scan requires both a miss and zero clutter. The
likelihood is 0.4 times exp(−0.5). For uncertain populations use
`sensor.attach(root, emptyScan, work)` in place of the attachment above.
If no observation took place, omit the attachment entirely.

```scala
val emptyScan = PointSet(1, Vector.empty)
val emptyResult = sensor.score(hypothesis, emptyScan, work)
println(emptyResult.logLikelihood) // log(0.4) - 0.5
```

### 2. Use direct observation for an exact inventory

If you know the complete true population, use the [direct population
API](FINITE_SETS.md). The two calls are mutually exclusive on one root.

```scala
val exactGraph = new Universe
try {
  given Universe = exactGraph
  val root = Population(populationLaw, limits)
  root.observe(hypothesis) // one object at zero, known exactly
} finally exactGraph.clear()
```

### 3. Enforce a smaller work budget

A budget limits the complete sum. A refusal returns no estimate. Use the same
work object with `attach` to apply that ceiling separately to every score.
For cooperative cancellation pass a function that reads your cancellation flag.

```scala
val strict = Work(1, () => false)
try sensor.score(hypothesis, scan, strict)
catch {
  case e: IllegalStateException => println(e.getMessage) // insufficient visit budget
}
```

## API reference

| Operation | Parameters and return | Example |
| --- | --- | --- |
| `Work(maxVisits, cancelled)` | Integer 0..100000, zero-argument Boolean predicate → immutable per-score settings | `Work(18703, () => false)` |
| `DetectionModel(pD, noise, rate, clutter)` | Detection probability [0,1], zero-mean Gaussian error law, clutter rate [0,64], Gaussian clutter location law → reusable model | `DetectionModel(1, location, 0, location)` |
| `score(objects, observed, work)` | Two compatible point sets and a budget → complete `Score` | `sensor.score(hypothesis, scan, work)` |
| `attach(root, observed, work)` | Unobserved active Bernoulli or finite IID root, measurement set and budget → Unit, with one new log constraint | `sensor.attach(root, scan, work)` |
| `Score` fields | Natural log set density, number of nodes visited and number of Gaussian score calls | `result.logLikelihood`, `result.visits`, `result.spatialEvaluations` |

## Gotchas

- Both sets must have at most six points. Use scalar or full-rank 2D Gaussian
  kernels. Coordinate duplicates, incompatible dimensions and invalid parameters
  are rejected. Reported detections can be empty even when objects exist.
- Poisson population roots, including rate zero, cannot be attached. The scorer
  alone accepts any realized set within its size limit. Discarding large draws
  from an unbounded prior would change the model.
- This API scores one scan. A duplicate attachment or mixing direct population
  observation and noisy evidence throws `IllegalArgumentException`. Use a fresh
  graph for another experiment. `removeConstraints()` clears other unconditional
  constraints too.
- A 6 × 6 score has 13,327 complete assignments, 18,703 visits and 42 Gaussian
  scores. The calculation uses the original probability model even when larger
  scans are likely. There is no conditioning on scan size, pruning or added
  factorial. Density can exceed one.
- A true zero contributes negative infinity. If every sampled weight is zero,
  check the model and sample budget before drawing conclusions. Never query a
  normalized posterior for that run. This is possible even when the evidence
  has positive density. The example checks total weight explicitly.
  In 7.5.0 an unguarded posterior query raises
  [ZeroTotalUnnormalizedProbabilityException](MIGRATION.md#zero-weight-posterior-queries-750).
- Size or visit exhaustion throws `IllegalStateException`, numeric failure
  throws `ArithmeticException`, and cancellation throws `CancellationException`.
  Abort the run on failure. No retry or partial result is supported.
- This is static likelihood weighting. The qualification does not cover tracking,
  correlated errors, multiple detections per object, learned sensor parameters,
  arbitrary nested graphs, MH or automatic precision stopping.

## Related

[Population laws](FINITE_SETS.md) · [API index](api/com.cra.figaro.library.rfs.md) ·
[Implementation](../Figaro/src/main/scala/com/cra/figaro/library/rfs/DetectionModel.scala) ·
[Stage 3 results](FISST_STAGE3_RESULTS.md) · [Frozen protocol](FISST_VALIDATION_V1.md)
