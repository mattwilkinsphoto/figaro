package com.cra.figaro.test.modernization

import com.cra.figaro.algorithm.sampling.Importance
import com.cra.figaro.language.*
import com.cra.figaro.library.atomic.continuous.{GaussianDistribution, MultivariateGaussianDistribution}
import com.cra.figaro.library.rfs.*
import com.cra.figaro.util.{SamplingRandom, withRandomSeed}
import java.util.concurrent.CancellationException
import org.scalatest.funsuite.AnyFunSuite

final class FisstStage2Test extends AnyFunSuite {
  import FisstStudy.{joint, law, limits, normal}
  private val singleton = PointSet(1, Vector(Vector(0.0)))
  private def rng = SamplingRandom.scalaRandom(17)
  private def close(a: Double, b: Double, tol: Double = 1e-10): Unit =
    assert(a == b || (a.isFinite && b.isFinite && math.abs(a-b) <= tol), s"$a versus $b")

  test("frozen independent count, integral, spatial and set scores") {
    val source = scala.io.Source.fromResource("fisst-stage2-v1.txt")
    val rows = try source.getLines().toVector finally source.close()
    assert(rows.size == 247)
    rows.foreach { row =>
      val Array(kind, name, dim, count, ref) = row.split(" "): @unchecked
      val truth = ref.toDouble
      val n = count.toInt
      val tol = if (n >= 256) 1e-8 else 1e-10
      kind match {
        case "scalar" =>
          val l = BernoulliSet(1, GaussianDistribution(0, name.toDouble))
          close(l.logDensity(PointSet(1, Vector(Vector(dim.toDouble)))), truth, 1e-8)
        case "joint" =>
          val l = BernoulliSet(1, joint)
          close(l.logDensity(PointSet(2, Vector(Vector(name.toDouble, dim.toDouble)))), truth,
            if (name == "40") 1e-8 else tol)
        case _ =>
          val d = dim.toInt
          val l = law(name, d)
          assert(l.dimension == d)
          kind match {
            case "mean" => close(l.expectedCount, truth, 1e-12 + 1e-10 * math.abs(truth))
            case "count" =>
              close(l.logCountMass(n), truth, tol)
              close(math.exp(l.logCountMass(n)), math.exp(truth), 1e-12 + 1e-10 * math.exp(truth))
            case "set" =>
              val points = Vector.tabulate(n)(i => if (d == 1) Vector(i/2.0) else Vector(i/2.0, 0.0))
              val score = l.logDensity(PointSet(d, points))
              close(score, truth, tol)
              assert(score == l.logDensity(PointSet(d, points.reverse)))
          }
      }
    }
  }

  test("immutable canonical representation, signed zero, exact equality and no rounding") {
    assert(PointSet(1, Vector.empty) != PointSet(2, Vector.empty))
    val raw = Array(Array(1.0, 2.0), Array(-0.0, 4.0), Array(1.0, 1.0))
    val value = PointSet(2, raw.iterator.map(_.toVector).toVector)
    raw(0)(1) = 99
    assert(value.points == Vector(Vector(0, 4), Vector(1, 1), Vector(1, 2)))
    assert(java.lang.Double.doubleToRawLongBits(value.points.head.head) == 0L)
    val same = PointSet(2, value.points.reverse)
    assert(same == value && same.hashCode == value.hashCode)
    assert(PointSet(1, Vector(Vector(1.0), Vector(math.nextUp(1.0)))).points.size == 2)
    for (d <- List(0, 3)) intercept[IllegalArgumentException](PointSet(d, Vector.empty))
    for (p <- List(Vector(0.0, 1.0), Vector.empty[Double])) {
      intercept[IllegalArgumentException](PointSet(1, Vector(p)))
    }
    intercept[IllegalArgumentException](PointSet(2, Vector(Vector(0.0))))
    for (v <- List(Double.NaN, Double.PositiveInfinity, Double.NegativeInfinity))
      intercept[IllegalArgumentException](PointSet(1, Vector(Vector(v))))
    intercept[IllegalArgumentException](PointSet(1, Vector(Vector(0.0), Vector(-0.0))))
    intercept[IllegalArgumentException](PointSet(1, Vector(Vector(1e20), Vector(1e20+1))))
    intercept[IllegalArgumentException](PointSet(2, Vector.fill(2)(Vector(1.0, 2.0))))
  }

  test("parameter refusals are distinct from numerical failures and exact support zeros") {
    for (p <- List(-1.0, 1.01, Double.PositiveInfinity, Double.NaN))
      intercept[IllegalArgumentException](BernoulliSet(p, normal))
    for (rate <- List(-1.0, 64.01, Double.PositiveInfinity, Double.NaN))
      intercept[IllegalArgumentException](PoissonSet(rate, normal))
    for (w <- List(Vector.empty[Double], Vector(0.0, 0.0), Vector(-1.0, 2.0),
        Vector.fill(8)(1.0), Vector(Double.NaN), Vector(Double.PositiveInfinity)))
      intercept[IllegalArgumentException](IidCluster(w, normal))
    intercept[IllegalArgumentException](GaussianDistribution(0, 0))
    intercept[IllegalArgumentException](MultivariateGaussianDistribution(Vector(0,0), Vector.fill(2)(Vector(1,1))))
    intercept[IllegalArgumentException](PoissonSet(1, MultivariateGaussianDistribution(Vector(0), Vector(Vector(1)))))
    intercept[ArithmeticException](IidCluster(Vector(Double.MinPositiveValue, 2), normal))
    intercept[ArithmeticException](IidCluster(Vector(1e308, 1e308), normal))
    close(IidCluster(Vector(2, 3), normal).logCountMass(1), math.log(.6))
    val b = law("B", 1)
    intercept[IllegalArgumentException](b.logDensity(PointSet(2, Vector.empty)))
    intercept[IllegalArgumentException](b.logCountMass(-1))
    intercept[ArithmeticException](b.logDensity(PointSet(1, Vector(Vector(1e308)))))
    assert(b.maxCardinality.contains(1) && law("I", 1).maxCardinality.contains(6))
    assert(law("P0", 1).maxCardinality.isEmpty && law("P64", 1).logCountMass(4097).isFinite)
    assert(b.logDensity(PointSet(1, Vector(Vector(1e308), Vector(0)))) == Double.NegativeInfinity)
  }

  private final class Fixed extends scala.util.Random(0L) {
    var draws = 0
    override def nextDouble(): Double = { draws += 1; .5 }
    override def nextGaussian(): Double = { draws += 1; 1.0 }
  }

  test("limits, deterministic collision, zero-rate bypass and interruption") {
    for ((points, calls) <- List((-1,1),(4097,1),(1,-1),(1,100001)))
      intercept[IllegalArgumentException](Limits(points, calls))
    assert(limits.checkedCount(4096) == 4096)
    intercept[IllegalStateException](limits.checkedCount(4097))
    val f = new Fixed
    assert(law("P0", 2).sample(f, Limits(0,0)) == PointSet(2, Vector.empty))
    intercept[IllegalStateException](law("B1", 1).sample(f, Limits(0, 5)))
    intercept[IllegalStateException](law("P", 1).sample(f, Limits(1, 0)))
    assert(f.draws == 0)
    intercept[IllegalStateException](law("B1", 2).sample(f, Limits(1, 1)))
    assert(f.draws == 1)
    intercept[ArithmeticException](law("I6", 1).sample(f, limits))
    assert(f.draws == 7)
    Thread.currentThread().interrupt()
    try intercept[CancellationException](law("B1", 1).sample(f, limits))
    finally Thread.interrupted()
  }

  test("detached samples replay from caller stream without consuming ambient randomness") {
    for (name <- List("B", "I", "P", "P64"); d <- List(1, 2)) {
      def trace(ambient: Long) = withRandomSeed(ambient) {
        val source = rng
        val prior = law(name,d)
        val result = Vector.fill(10)(prior.sample(source,limits))
        assert(com.cra.figaro.util.random.nextLong() == SamplingRandom.scalaRandom(ambient).nextLong())
        result
      }
      assert(trace(1201) == trace(1202))
    }
  }

  test("owned atomic population, direct observation, Apply projection and proposal refusal") {
    val previous = Universe.universe
    val u = new Universe
    try Universe.withUniverse(u) {
      val root = Population(law("B1",1), Limits(0,0))
      assert(root.universe eq u)
      intercept[UnsupportedOperationException](root.nextRandomness(singleton))
      intercept[UnsupportedOperationException](root.nextLogRandomness(singleton))
      root.observe(singleton)
      val count = Apply(root, (x: PointSet) => x.points.size)
      val alg = Importance(4,count)
      try {
        alg.start()
        close(alg.logProbEvidence, -.5 * math.log(2 * math.Pi))
        close(alg.probability(count,1), 1)
      } finally alg.kill()
      assert(!alg.isActive)
      // Element.unobserve regenerates immediately, before returning to the caller.
      intercept[IllegalStateException](root.unobserve())
      val valid = Population(law("B0",1), Limits(0,0))
      valid.observe(singleton)
      valid.unobserve()
      assert(valid.value == PointSet(1,Vector.empty) && valid.observation.isEmpty)
      intercept[IllegalStateException](root.generateRandomness())
    } finally u.clear()
    assert((Universe.universe eq previous) && u.activeElements.isEmpty)
  }

  test("Importance propagates real draw and score failures without replacement") {
    for (failure <- List("points", "calls", "score", "collision", "cancel")) {
      val u = new Universe
      try Universe.withUniverse(u) {
        val prior = if (failure == "collision") IidCluster(Vector(0,0,1), GaussianDistribution(1e100,1e-100)) else law("B1",1)
        val root = Population(prior, if (failure == "points") Limits(0,10) else if (failure == "calls") Limits(1,0) else limits)
        if (failure == "score") root.observe(PointSet(1,Vector(Vector(1e308))))
        if (failure == "cancel") root.addLogConstraint(_ => throw new CancellationException("cancelled"))
        val alg = Importance(2,root)
        try {
          val error = intercept[RuntimeException](alg.start())
          assert(alg.getSamples() == 0)
          failure match {
            case "points" | "calls" => assert(error.isInstanceOf[IllegalStateException])
            case "cancel" => assert(error.isInstanceOf[CancellationException])
            case _ => assert(error.isInstanceOf[ArithmeticException])
          }
        } finally if (alg.isActive) alg.kill()
      } finally u.clear()
    }
  }
}
