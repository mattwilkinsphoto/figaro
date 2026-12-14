package com.cra.figaro.library.rfs

import com.cra.figaro.language.*
import com.cra.figaro.library.atomic.continuous.{GaussianDistribution, MultivariateGaussianDistribution}
import java.util.concurrent.CancellationException
import org.apache.commons.math3.distribution.PoissonDistribution
import org.apache.commons.math3.random.AbstractRandomGenerator
import org.apache.commons.math3.special.Gamma
import scala.util.Random

/** One or two finite coordinates, according to the enclosing set's dimension. */
type Point = Vector[Double]

/** A scalar Gaussian or a full-rank two-dimensional Gaussian. */
type Spatial = GaussianDistribution | MultivariateGaussianDistribution

/** Immutable, unordered, unlabeled population. Empty populations retain their dimension. */
final class PointSet private (val dimension: Int, val points: Vector[Point]) {
  override def equals(other: Any): Boolean = other match {
    case that: PointSet => dimension == that.dimension && points == that.points
    case _ => false
  }
  override def hashCode(): Int = 31 * dimension + points.hashCode()
}

object PointSet {
  /** @param dimension 1 or 2, even for an empty population
    * @param points distinct finite points in any order
    * @return lexicographically ordered points with signed zeros canonicalized
    * @example `PointSet(1, Vector(Vector(2.0), Vector(-1.0)))`
    */
  def apply(dimension: Int, points: Vector[Point]): PointSet = canonical(dimension, points, false)

  private[rfs] def canonical(dimension: Int, points: Vector[Point], generated: Boolean): PointSet = {
    require(dimension == 1 || dimension == 2, "expected one or two coordinates")
    require(points != null)
    val ordered = points.map { p =>
      require(p != null && p.size == dimension && p.forall(_.isFinite), "invalid point")
      p.map(x => if (x == 0) 0.0 else x)
    }.sortWith { (a,b) =>
      a.head < b.head || (dimension == 2 && a.head == b.head && a(1) < b(1))
    }
    if (ordered.indices.drop(1).exists(i => ordered(i) == ordered(i-1))) {
      if (generated) throw new ArithmeticException("generated points coincide at machine precision")
      throw new IllegalArgumentException("duplicate point")
    }
    new PointSet(dimension, ordered)
  }
}

/** Hard limits for one draw. A refusal terminates the draw without replacement.
  * @param maxPoints allocation limit in 0..4096
  * @param maxCalls exposed uniform and Gaussian requests in 0..100000
  */
final case class Limits(maxPoints: Int, maxCalls: Int) {
  require(maxPoints >= 0 && maxPoints <= 4096 && maxCalls >= 0 && maxCalls <= 100000)
  private[figaro] def checkedCount(n: Int): Int = {
    if (n < 0 || n > maxPoints) throw new IllegalStateException("population allocation limit")
    n
  }
}

private object Checked {
  def active(): Unit =
    if (Thread.currentThread().isInterrupted) throw new CancellationException("set operation cancelled")

  def finite(x: Double): Double = {
    if (!x.isFinite) throw new ArithmeticException("unrepresentable population calculation")
    x
  }

  // The two Gaussian kernels request only nextGaussian. Commons uses the uniform adapter below.
  final class Meter(source: Random, budget: Int) extends Random(0L) {
    private var calls = 0
    private def charge(): Unit = {
      active()
      if (calls >= budget) throw new IllegalStateException("population RNG limit")
      calls += 1
    }
    override def nextGaussian(): Double = { charge(); finite(source.nextGaussian()) }
    override def nextDouble(): Double = {
      charge()
      val x = source.nextDouble()
      if (!(x >= 0 && x < 1)) throw new ArithmeticException("invalid uniform draw")
      x
    }
  }
}

/** Continuous random finite set with IID locations conditional on cardinality.
  * Scores use the FISST set integral with a 1/n! reference factor (RFS-01, RFS-03).
  */
sealed abstract class SetLaw private[rfs] (spatial: Spatial) {
  require(spatial != null)
  /** Number of coordinates per point. */
  final val dimension: Int = spatial match {
    case _: GaussianDistribution => 1
    case g: MultivariateGaussianDistribution => require(g.dimension == 2); 2
  }

  /** Declared finite count bound, or None for the Poisson family, including zero rate. */
  def maxCardinality: Option[Int]
  /** Mean number of points before any work limits. */
  def expectedCount: Double
  /** @param count nonnegative cardinality
    * @return natural log probability mass, negative infinity for a support zero
    */
  def logCountMass(count: Int): Double
  private[rfs] def drawCount(rng: Random): Int
  private[rfs] def logCoefficient(n: Int): Double

  /** @param rng caller-owned random source
    * @param limits hard allocation and request limits for this draw
    * @return one population, or throw on refusal, cancellation or numerical failure
    */
  final def sample(rng: Random, limits: Limits): PointSet = {
    require(rng != null && limits != null)
    Checked.active()
    val meter = new Checked.Meter(rng, limits.maxCalls)
    val n = limits.checkedCount(drawCount(meter))
    val points = Vector.fill(n) {
      spatial match {
        case g: GaussianDistribution => Vector(g.sample(meter))
        case g: MultivariateGaussianDistribution => g.sample(meter)
      }
    }
    PointSet.canonical(dimension, points, true)
  }

  /** @param value population of the same dimension
    * @return natural log set density, including the cardinality coefficient
    */
  final def logDensity(value: PointSet): Double = {
    require(value != null && value.dimension == dimension)
    Checked.active()
    val initial = logCoefficient(value.points.size)
    if (initial == Double.NegativeInfinity) initial
    else value.points.foldLeft(initial) { (sum, p) =>
      Checked.active()
      val score = spatial match {
        case g: GaussianDistribution => g.logDensity(p.head)
        case g: MultivariateGaussianDistribution => g.logDensity(p)
      }
      Checked.finite(sum + score)
    }
  }
}

private final class FiniteLaw(mass: Vector[Double], spatial: Spatial) extends SetLaw(spatial) {
  val maxCardinality = Some(mass.size - 1)
  val expectedCount = mass.indices.map(i => i * mass(i)).sum
  private val active = mass.indices.filter(mass(_) > 0).sortBy(mass(_))
  def logCountMass(count: Int): Double = {
    require(count >= 0)
    if (count >= mass.size) Double.NegativeInfinity else math.log(mass(count))
  }
  private[rfs] def logCoefficient(n: Int): Double = logCountMass(n) + Gamma.logGamma(n + 1.0)
  private[rfs] def drawCount(rng: Random): Int = {
    if (active.size == 1) active.head
    else {
      val u = rng.nextDouble()
      var i = 0
      var sum = mass(active.head)
      while (i < active.size - 1 && u >= sum) {
        i += 1
        sum += mass(active(i))
      }
      active(i)
    }
  }
}

object BernoulliSet {
  /** @param existence probability in [0,1] of a singleton
    * @param spatial law of the point when present
    * @return empty-or-singleton population law
    */
  def apply(existence: Double, spatial: Spatial): SetLaw = {
    require(existence >= 0 && existence <= 1)
    new FiniteLaw(Vector(1-existence, existence), spatial)
  }
}

object IidCluster {
  /** @param weights one to seven finite nonnegative weights indexed from cardinality zero
    * @param spatial common point law
    * @return population law with normalized finite cardinality mass
    */
  def apply(weights: Vector[Double], spatial: Spatial): SetLaw = {
    require(weights != null && weights.nonEmpty && weights.size <= 7)
    require(weights.forall(w => w.isFinite && w >= 0))
    val total = Checked.finite(weights.sum)
    require(total > 0, "at least one positive weight required")
    val mass = weights.map { w =>
      val p = w / total
      if (w > 0 && p == 0) throw new ArithmeticException("positive count mass underflow")
      p
    }
    new FiniteLaw(mass, spatial)
  }
}

object PoissonSet {
  /** @param rate expected count in [0,64]
    * @param spatial common normalized point law
    * @return Poisson population law without count truncation
    */
  def apply(rate: Double, spatial: Spatial): SetLaw = {
    require(rate >= 0 && rate <= 64)
    new SetLaw(spatial) {
      val maxCardinality = None
      val expectedCount = rate
      private[rfs] def logCoefficient(n: Int): Double =
        if (n == 0) -rate else n * math.log(rate) - rate
      def logCountMass(count: Int): Double = {
        require(count >= 0)
        logCoefficient(count) - Gamma.logGamma(count + 1.0)
      }
      private[rfs] def drawCount(source: Random): Int = {
        if (rate == 0) 0
        else {
          val uniforms = new AbstractRandomGenerator {
            def setSeed(seed: Long): Unit = throw new UnsupportedOperationException("caller owns RNG")
            def nextDouble(): Double = {
              val u = source.nextDouble()
              if (u == 0) throw new ArithmeticException("Poisson requires an open uniform")
              u
            }
          }
          new PoissonDistribution(uniforms, rate, 1e-12, 10000).sample()
        }
      }
    }
  }
}

/** Fixed-law population element for simulation and static importance.
  * An observation specifies the entire population exactly. MH is unsupported.
  */
final class Population private (private[rfs] val law: SetLaw, limits: Limits, name: Name[PointSet], owner: ElementCollection)
    extends Element[PointSet](name, owner) with Atomic[PointSet] with HasLogDensity[PointSet] {
  type Randomness = PointSet
  override def observe(observation: PointSet): Unit = {
    require(!DetectionModel.attached(this), "remove noisy evidence before direct observation")
    super.observe(observation)
  }
  def generateRandomness(): PointSet = law.sample(com.cra.figaro.util.random, limits)
  def generateValue(value: PointSet): PointSet = value
  def logDensity(value: PointSet): Double = law.logDensity(value)
  override def nextRandomness(old: PointSet): (PointSet, Double, Double) =
    throw new UnsupportedOperationException("population MH is unsupported")
  override def nextLogRandomness(old: PointSet): (PointSet, Double, Double) =
    throw new UnsupportedOperationException("population MH is unsupported")
}

object Population {
  /** @param law fixed population distribution
    * @param limits per-draw work limits
    * @param name Figaro element name
    * @param collection owning element collection
    * @return an atomic population in the supplied graph
    */
  def apply(law: SetLaw, limits: Limits)(using name: Name[PointSet], collection: ElementCollection): Population = {
    require(law != null && limits != null)
    new Population(law, limits, name, collection)
  }
}
