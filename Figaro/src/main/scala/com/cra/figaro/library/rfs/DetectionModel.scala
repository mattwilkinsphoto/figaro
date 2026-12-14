package com.cra.figaro.library.rfs

import com.cra.figaro.language.LogConstraintType
import com.cra.figaro.library.atomic.continuous.{GaussianDistribution, MultivariateGaussianDistribution}
import java.util.concurrent.CancellationException

/** Per-score budget. The root and every leaf count as visits.
  * @param maxVisits maximum number of recursive calls in 0..100000
  * @param cancelled predicate checked before entering each node
  */
final case class Work(maxVisits: Int, cancelled: () => Boolean) {
  require(maxVisits >= 0 && maxVisits <= 100000 && cancelled != null)
}

/** Complete log likelihood of a scan and actual work for that scan.
  * @param logLikelihood natural log set density, possibly negative infinity
  * @param visits recursive nodes entered, including root and leaves
  * @param spatialEvaluations number of Gaussian log densities evaluated
  */
final case class Score private[rfs] (logLikelihood: Double, visits: Int, spatialEvaluations: Int)

/** One completed observation opportunity with independent misses, additive Gaussian
  * errors and Poisson clutter. See RFS-02, equations (5)–(6). Both sets are limited
  * to six points. The likelihood retains the full Poisson normalization.
  */
final class DetectionModel private (pD: Double, noise: Spatial, rate: Double, clutter: Spatial) {
  import DetectionModel.*

  private val dimension = sizeOf(noise)
  require(dimension == sizeOf(clutter), "noise and clutter must have the same dimension")
  require(noise match {
    case g: GaussianDistribution => g.location == 0
    case g: MultivariateGaussianDistribution => g.mean.forall(_ == 0)
  }, "additive noise must have zero mean")

  private def validate(value: PointSet, work: Work): Unit = {
    require(value != null && value.dimension == dimension && work != null, "invalid scan dimension or work")
    if (value.points.size > 6) throw new IllegalStateException("six-point limit, visits=0 spatialEvaluations=0")
  }

  /** @param objects complete hypothesized population
    * @param observed complete measurement set, possibly empty
    * @param work explicit per-score visit limit and cancellation test
    * @return full log likelihood and counters, with no partial result on failure
    */
  def score(objects: PointSet, observed: PointSet, work: Work): Score = {
    validate(objects, work)
    validate(observed, work)
    val n = objects.points.size
    val m = observed.points.size
    val meter = new Meter(work)
    meter.guarded {
      val logHit = math.log(pD)
      val logClutter = math.log(rate)
      val misses = Array.fill(n)(math.log1p(-pD))
      val hits = Array.tabulate(n,m) { (i,j) =>
        val x = objects.points(i)
        val z = observed.points(j)
        val residual = Vector.tabulate(dimension)(d => Checked.finite(z(d) - x(d)))
        product(logHit, meter.spatial(noise, residual))
      }
      val extras = Array.tabulate(m)(j => product(logClutter, meter.spatial(clutter, observed.points(j))))
      meter.sum(misses, hits, extras, rate)
    }
  }

  /** Attach one log constraint to a bounded, unobserved fixed-law root.
    * @param root Bernoulli or finite IID population in the owning graph
    * @param observed measurement set from a completed scan
    * @param work budget renewed for every sample
    * @return Unit. The population remains latent.
    */
  def attach(root: Population, observed: PointSet, work: Work): Unit =
    attachMeasured(root, observed, work, _ => ())

  private[figaro] def attachMeasured(root: Population, observed: PointSet, work: Work,
                                     record: Score => Unit): Unit = {
    validate(observed, work)
    require(root != null && root.active && !root.isTemporary, "active fixed root required")
    require(root.law.dimension == dimension && root.law.maxCardinality.exists(_ <= 6),
      "matching bounded population required")
    require(root.observation.isEmpty && !attached(root), "population already observed or scan already attached")
    root.addLogConstraint(new ScanConstraint(xs => {
      val result = score(xs, observed, work)
      record(result)
      result.logLikelihood
    }))
  }
}

object DetectionModel {
  /** @param pD detection probability in [0,1] for each object
    * @param noise zero-mean scalar or bivariate Gaussian measurement error
    * @param rate Poisson mean clutter count in [0,64]
    * @param clutter normalized Gaussian location law of each spurious point
    * @return immutable observation model for matching dimensions
    */
  def apply(pD: Double, noise: Spatial, rate: Double, clutter: Spatial): DetectionModel = {
    require(pD >= 0 && pD <= 1 && rate >= 0 && rate <= 64)
    require(noise != null && clutter != null)
    new DetectionModel(pD, noise, rate, clutter)
  }

  private def sizeOf(spatial: Spatial): Int = spatial match {
    case _: GaussianDistribution => 1
    case g: MultivariateGaussianDistribution => require(g.dimension == 2); 2
  }

  private final class ScanConstraint(f: PointSet => Double) extends (PointSet => Double) {
    def apply(xs: PointSet): Double = f(xs)
  }

  // Inspect the actual constraint so that removeConstraints also removes the marker.
  private[rfs] def attached(root: Population): Boolean = root.allConstraints.exists {
    case (LogConstraintType(_: ScanConstraint), _) => true
    case _ => false
  }

  private val zero = Double.NegativeInfinity
  private def product(left: Double, right: Double): Double =
    if (left == zero || right == zero) zero else Checked.finite(left + right)

  private def plus(a: Double, b: Double): Double =
    if (a == zero) b else if (b == zero) a
    else math.max(a,b) + math.log1p(math.exp(-math.abs(a-b)))

  // Test access to the same traversal on exact-rational coefficient fixtures.
  private[figaro] def associations(misses: Array[Double], hits: Array[Array[Double]],
                                   extras: Array[Double], work: Work): Score = {
    require(misses.length <= 6 && extras.length <= 6 && hits.length == misses.length &&
      hits.forall(_.length == extras.length))
    val meter = new Meter(work)
    meter.guarded(meter.sum(misses, hits, extras, 0))
  }

  private final class Meter(work: Work) {
    private var visits = 0
    private var evaluations = 0
    private def counts = s"visits=$visits spatialEvaluations=$evaluations"

    def guarded(body: => Score): Score = try body catch {
      case e: ArithmeticException =>
        throw new ArithmeticException(s"${e.getMessage}, $counts").initCause(e)
    }

    def spatial(g: Spatial, point: Point): Double = {
      evaluations += 1
      Checked.finite(g match {
        case s: GaussianDistribution => s.logDensity(point.head)
        case b: MultivariateGaussianDistribution => b.logDensity(point)
      })
    }

    def sum(misses: Array[Double], hits: Array[Array[Double]], extras: Array[Double], rate: Double): Score = {
      // Each path chooses miss or one unused observation for each object.
      // Only the unmatched observations contribute intensity at a leaf.
      def visit(i: Int, used: Int, weight: Double): Double = {
        if (Thread.currentThread().isInterrupted || work.cancelled())
          throw new CancellationException(s"scan cancelled, $counts")
        if (visits >= work.maxVisits) throw new IllegalStateException(s"visit limit, $counts")
        visits += 1
        if (i == misses.length) {
          var total = weight
          var j = 0
          while (j < extras.length) {
            if ((used & (1 << j)) == 0) total = product(total, extras(j))
            j += 1
          }
          total
        } else {
          var total = visit(i+1, used, product(weight, misses(i)))
          var j = 0
          while (j < extras.length) {
            val bit = 1 << j
            if ((used & bit) == 0) total = plus(total, visit(i+1, used | bit, product(weight, hits(i)(j))))
            j += 1
          }
          total
        }
      }
      val result = visit(0, 0, -rate)
      Score(result, visits, evaluations)
    }
  }
}
