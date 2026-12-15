# Random finite sets in Figaro

**Included in the 7.5.0 source candidate.** Build this checkout to use these examples. The
published 7.4.2 library supplies the corrected evidence engine but lacks this package.

## Overview

Use a random finite set when both the number and locations of distinct points
are uncertain and neither labels nor order carry information. A sample is one
whole population. The count law describes its size. Conditional on size, its
locations are independent draws from the same scalar or bivariate Gaussian.

Choose Bernoulli for an optional single point, an IID cluster when you have a
small count table, or Poisson when the count has no fixed upper bound. Use a
sequence instead if order matters or identical coordinates are meaningful.

## Quick start

1. In the checkout's Figaro Scala console, import the types and choose explicit
   limits. The Gaussian's second argument is a **standard deviation**.

```scala
import com.cra.figaro.library.rfs.*
import com.cra.figaro.library.atomic.continuous.GaussianDistribution
import com.cra.figaro.algorithm.sampling.Importance
import com.cra.figaro.language.*
import com.cra.figaro.util.SamplingRandom

val spatial = GaussianDistribution(0.0, 1.0)
val limits = Limits(4096, 100000)
val prior = BernoulliSet(0.6, spatial)
val one = PointSet(1, Vector(Vector(0.0)))
```

2. Draw a population with your own generator.

```scala
val sample = prior.sample(SamplingRandom.scalaRandom(8L), limits)
```

3. Score the complete singleton. This is a log density with respect to the
   set integral. The probability of exactly zero under a continuous law is zero.

```scala
prior.logDensity(one) // about -1.429764
```

## Three common patterns

Run the following blocks in order after the quick start.

### 1. Compare count assumptions without a graph

Weights start at count zero. Here the chance of exactly one point is 2/8.
The last nonzero bin permits six points. A Poisson law retains its tail.

```scala
val cluster = IidCluster(Vector(1, 2, 3, 0, 1, 0, 1), spatial)
val draw = cluster.sample(SamplingRandom.scalaRandom(42L), limits)
println((draw.points.size, cluster.logDensity(draw)))
println(math.exp(cluster.logCountMass(1))) // 0.25
val poisson = PoissonSet(2.0, spatial)
println((poisson.expectedCount, poisson.maxCardinality)) // (2.0,None)
```

### 2. Observe a whole population and query its size

The count is certain once the complete population is known. The evidence
depends on both existence and location. For an unobserved root the same
`Apply` projects sampled populations to counts.

```scala
val u = new Universe
try {
  given Universe = u
  val root = Population(prior, limits)
  root.observe(one)
  val count = Apply(root, (xs: PointSet) => xs.points.size)
  val query = Importance(4, count)
  try {
    query.start()
    println(query.probability(count, 1)) // 1.0, up to rounding
    println(query.logProbEvidence) // log(0.6) - log(2π)/2
  } finally if (query.isActive) query.kill()
} finally u.clear()
```

### 3. Infer which population law generated a singleton

With equal prior odds and the same spatial distribution, the common Gaussian
factor cancels. The Bernoulli posterior is 0.6 / (0.6 + 0.25) = 12/17.

```scala
val graph = new Universe
try {
  given Universe = graph
  val chooseB = Select(0.5 -> true, 0.5 -> false)
  val population = Chain(chooseB, (b: Boolean) =>
    Population(if (b) prior else cluster, limits))
  population.observe(one)
  val inference = Importance(16384, chooseB)
  try {
    inference.start()
    println(inference.probability(chooseB, true)) // near 12/17
  } finally if (inference.isActive) inference.kill()
} finally graph.clear()
```

## API reference

| Call or field | Input and result | Example |
| --- | --- | --- |
| `PointSet(dimension, points)` | 1 or 2 and a vector of distinct finite coordinate vectors → immutable set | `PointSet(2, Vector.empty)` |
| `dimension`, `points` | Set → coordinate count and lexicographically sorted vector | `one.dimension`, `one.points.head` |
| `Limits(maxPoints, maxCalls)` | Two integers in 0..4096 and 0..100000 → per-draw limits accessible by the same names | `Limits(1, 3).maxCalls` |
| `BernoulliSet(existence, spatial)` | Probability in [0,1] and Gaussian → law on empty sets and singletons | `BernoulliSet(0.6, spatial)` |
| `IidCluster(weights, spatial)` | One to seven finite nonnegative weights with positive sum and Gaussian → normalized law | `IidCluster(Vector(1,3), spatial)` |
| `PoissonSet(rate, spatial)` | Rate in [0,64] and Gaussian → Poisson law | `PoissonSet(0, spatial)` |
| `SetLaw.dimension`, `maxCardinality`, `expectedCount` | Coordinate count, declared optional count bound and unconditional mean | `prior.dimension`, `prior.maxCardinality`, `prior.expectedCount` |
| `sample(rng, limits)` | Caller-owned Scala RNG and limits → population | `prior.sample(SamplingRandom.scalaRandom(1L), limits)` |
| `logCountMass(count)` | Nonnegative integer → log probability | `prior.logCountMass(0)` |
| `logDensity(value)` | Matching population → log set density | `prior.logDensity(one)` |
| `Population(law, limits)` | Fixed law, limits, contextual name and owner → atomic element | `val x = Population(prior, limits)` |
| Element hooks | Draw in the current sampling context, return that draw unchanged, or score it | `x.generateRandomness()`, `x.generateValue(one)`, `x.logDensity(one)` |
| Proposal hooks | Both throw before drawing | `x.nextRandomness(one)`, `x.nextLogRandomness(one)` |

`Point` is a `Vector[Double]`. `Spatial` accepts a scalar Gaussian or a
two-dimensional `MultivariateGaussianDistribution` with full-rank covariance.
Example with the second form:

```scala
import com.cra.figaro.library.atomic.continuous.MultivariateGaussianDistribution
val xy = MultivariateGaussianDistribution(Vector(0,0), Vector(Vector(1,.5), Vector(.5,2)))
PoissonSet(2, xy).logDensity(PointSet(2, Vector.empty)) // -2
```

## Gotchas

- Under the [set measure](RESEARCH_REFERENCES.md#rfs-01) the density of n points
  is n! times the count probability times the product of the spatial densities.
  The reference integral already divides by n!. Never add another factorial.
- Point order is immaterial. Signed zeros compare equal. Duplicate coordinates
  are invalid even if the duplication results from rounding. Empty sets retain
  dimension. Unsupported counts have log mass −∞.
- Malformed inputs throw `IllegalArgumentException`. Numerical overflow, lost
  positive normalized weights and collisions on generation throw
  `ArithmeticException`. Sampling counts uniform and Gaussian requests including
  Commons Math uniforms. Budget exhaustion throws `IllegalStateException`;
  interruption throws `CancellationException`. Abort the operation. Retrying
  until it fits biases the law. Zero rate consumes no randomness, and even
  zero-rate Poisson has no declared finite count bound.
- `unobserve()` immediately generates a replacement under the configured limits.
  A failed operation can leave a partially updated graph. Discard that graph.
- An empty **population** means nothing exists. Missing evidence means do not
  call `observe`. An empty set of **detections** can also reflect missed objects.
  Use the [bounded scan likelihood](FINITE_SET_OBSERVATIONS.md) for noisy observations.
  Do not encode a
  partial record as a complete population. Use static importance for these
  examples. MH, exact continuous enumeration, multi-chain cloning and dynamic
  filters are outside this qualification.

## Related

See the [generated API](api/com.cra.figaro.library.rfs.md),
[implementation](../Figaro/src/main/scala/com/cra/figaro/library/rfs/FiniteSets.scala),
[Gaussian kernels](../Figaro/src/main/scala/com/cra/figaro/library/atomic/continuous/GaussianDistribution.scala),
[frozen protocol](FISST_VALIDATION_V1.md), [bounded plan](FINITE_SET_STATISTICS_PLAN.md)
and [experiment results](FISST_STAGE2_RESULTS.md).
