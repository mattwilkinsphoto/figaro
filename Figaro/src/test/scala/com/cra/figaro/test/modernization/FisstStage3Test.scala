package com.cra.figaro.test.modernization

import com.cra.figaro.algorithm.sampling.Importance
import com.cra.figaro.language.*
import com.cra.figaro.library.atomic.continuous.GaussianDistribution
import com.cra.figaro.library.rfs.*
import com.cra.figaro.util.RandomContext
import java.util.concurrent.CancellationException
import org.scalatest.funsuite.AnyFunSuite

final class FisstStage3Test extends AnyFunSuite {
  import FisstScanStudy.*
  import FisstStudy.{limits, normal, joint}
  private val model = DetectionModel(.6,normal,.5,normal)
  private val empty = points(Vector.empty)
  private val one = points(Vector(0))
  private val six = points(Vector.tabulate(6)(_.toDouble))
  private val seven = points(Vector.tabulate(7)(_.toDouble))
  private def close(a: Double, b: Double): Unit =
    assert(a == b || (a.isFinite && b.isFinite && math.abs(a-b) <= 1e-10), s"$a vs $b")
  private def owned(body: => Unit): Unit = {
    val before = Universe.universe
    val u = new Universe
    try Universe.withUniverse(u)(body) finally u.clear()
    assert(u.activeElements.isEmpty && (Universe.universe eq before))
  }

  test("all 196 rational association shapes include zero terms and have exact work counts") {
    val rows = lines.filter(_.head == "table")
    assert(rows.size == 196)
    rows.foreach { r =>
      val n = r(1).toInt
      val m = r(2).toInt
      val misses = Array.tabulate(n)(i => math.log(r(3).toInt*(i+1)/9.0))
      val hits = Array.tabulate(n,m)((i,j) => math.log((1+i+2*j)/19.0))
      val extras = Array.tabulate(m)(j => math.log(r(4).toInt*(j+1)/8.0))
      val result = DetectionModel.associations(misses,hits,extras,work)
      close(result.logLikelihood,r(5).toDouble)
      assert(result.visits == r(6).toInt && result.spatialEvaluations == 0)
      val all = DetectionModel.associations(Array.fill(n)(0.0), Array.fill(n,m)(0.0), Array.fill(m)(0.0), work)
      close(all.logLikelihood,math.log(r(7).toDouble))
    }
  }

  test("Gaussian set scores match independent 100-digit references in both dimensions and orders") {
    val rows = lines.filter(_.head == "score")
    assert(rows.size == 12)
    rows.foreach { r =>
      val d = r(1).toInt
      val n = r(2).toInt
      val m = r(3).toInt
      val g: Spatial = if (d == 1) normal else joint
      val sensor = DetectionModel(.6,g,.5,g)
      val xs = Vector.tabulate(n)(i => Vector(i/2.0,0.0).take(d))
      val zs = Vector.tabulate(m)(j => Vector(j/2.0-.25,.5).take(d))
      val score = sensor.score(PointSet(d,xs),PointSet(d,zs),work)
      close(score.logLikelihood,r(4).toDouble)
      assert(score.visits == r(5).toInt && score.spatialEvaluations == n*m+m)
      assert(sensor.score(PointSet(d,xs.reverse),PointSet(d,zs.reverse),work) == score)
    }
    val tail = DetectionModel(1,normal,0,normal).score(one,points(Vector(1000)),work)
    close(tail.logLikelihood,-500000 - .5*math.log(2*math.Pi))
  }

  test("shape and model refusals happen before inference, including zero-rate Poisson") {
    for (p <- List(-1.0,1.01,Double.NaN,Double.PositiveInfinity))
      intercept[IllegalArgumentException](DetectionModel(p,normal,0,normal))
    for (r <- List(-1.0,64.01,Double.NaN,Double.PositiveInfinity))
      intercept[IllegalArgumentException](DetectionModel(0,normal,r,normal))
    intercept[IllegalArgumentException](DetectionModel(.6,GaussianDistribution(.1,1),0,normal))
    intercept[IllegalArgumentException](DetectionModel(.6,joint,.2,normal))
    intercept[IllegalArgumentException](DetectionModel(.6,joint.copy(mean=Vector(.1,0)),0,joint))
    for (b <- List(-1,100001)) intercept[IllegalArgumentException](Work(b,() => false))
    intercept[IllegalArgumentException](model.score(PointSet(2,Vector.empty),empty,work))
    intercept[IllegalArgumentException](model.score(empty,PointSet(2,Vector.empty),work))
    for ((x,z) <- List((empty,seven),(seven,empty))) {
      val e = intercept[IllegalStateException](model.score(x,z,work))
      assert(e.getMessage.contains("visits=0 spatialEvaluations=0"))
    }
    owned {
      for (law <- List(PoissonSet(0,normal),PoissonSet(2,normal),BernoulliSet(.5,joint))) {
        val root = Population(law,limits)
        intercept[IllegalArgumentException](model.attach(root,empty,work))
        assert(root.allConstraints.isEmpty)
      }
      val root = Population(BernoulliSet(.6,normal),limits)
      intercept[IllegalStateException](model.attach(root,seven,work))
      assert(root.allConstraints.isEmpty)
    }
  }

  test("one bounded attachment, no observation, removal and direct observation are distinct") {
    owned {
      val root = Population(BernoulliSet(.6,normal),limits)
      assert(root.constraint(one) == 0)
      val prior = Importance(4,root)
      try { prior.start(); close(prior.logProbEvidence,0) }
      finally prior.kill()
      model.attach(root,empty,work)
      assert(root.observation.isEmpty && root.allConstraints.size == 1)
      close(root.constraint(one),math.log(.4)-.5)
      close(root.constraint(empty),-.5)
      intercept[IllegalArgumentException](new Scan("blind").model.attach(root,one,work))
      intercept[IllegalArgumentException](root.observe(one))
      assert(root.observation.isEmpty && root.allConstraints.size == 1)
      root.removeConstraints()
      root.observe(one)
      intercept[IllegalArgumentException](model.attach(root,empty,work))
      assert(root.allConstraints.isEmpty)
      root.unobserve()
      model.attach(root,one,work)
      assert(root.allConstraints.size == 1)
    }
  }

  test("full traversal, cancellation at node two and exact resource accounting") {
    val full = model.score(six,six,Work(18703,() => false))
    assert(full.visits == 18703 && full.spatialEvaluations == 42)
    val limited = intercept[IllegalStateException](model.score(six,six,Work(18702,() => false)))
    assert(limited.getMessage.contains("visits=18702 spatialEvaluations=42"))
    var calls = 0
    val cancelled = intercept[CancellationException](model.score(six,six,Work(100000,() => {
      calls += 1
      calls == 2
    })))
    assert(calls == 2 && cancelled.getMessage.contains("visits=1 spatialEvaluations=42"))
    info(limited.getMessage)
    info(cancelled.getMessage)
  }

  test("resource, cancellation and unrepresentable scores propagate once through Importance") {
    for (fault <- List("limit","cancel","numeric")) owned {
      var checks = 0
      val root = Population(BernoulliSet(1,normal),limits)
      val z = if (fault == "numeric") points(Vector(1e308)) else one
      model.attach(root,z,Work(if (fault == "limit") 0 else 100000,() => {
        checks += 1
        fault == "cancel"
      }))
      val query = Importance(2,root)
      try {
        val error = intercept[RuntimeException](query.start())
        assert(query.getSamples() == 0 && checks == (if (fault == "numeric") 0 else 1))
        fault match {
          case "limit" => assert(error.isInstanceOf[IllegalStateException])
          case "cancel" => assert(error.isInstanceOf[CancellationException])
          case "numeric" => assert(error.isInstanceOf[ArithmeticException])
        }
        info(error.getMessage)
      } finally if (query.isActive) query.kill()
    }
  }

  test("impossible scans and sampled collapse have no normalized posterior") {
    for (name <- List("impossible","certain-empty","perfect")) {
      val s = new Scan(name)
      val cases = if (name == "perfect") Vector.fill(4)(0) else s.masses.indices.filter(s.masses(_) > 0).toVector
      for (n <- cases.distinct) owned {
        val xs = Vector.tabulate(n)(_/2.0)
        assert(s.model.score(points(xs),s.observed,work).logLikelihood == Double.NegativeInfinity)
        assert(new Panel().manual(s,xs) == Double.NegativeInfinity)
        val rng = new java.util.Random(0L) {
          override def nextDouble(): Double = if (n == 0) .05 else .95
          override def nextGaussian(): Double = 0
        }
        RandomContext.withRandom(rng) {
          val root = Population(s.prior,limits)
          val draws = cases.count(_ == n)
          var scored = 0
          s.model.attachMeasured(root,s.observed,work,r => {
            assert(r.logLikelihood == Double.NegativeInfinity)
            scored += 1
          })
          val query = Importance(draws,root)
          try {
            query.start()
            assert(root.value == points(xs) && query.getSamples() == draws && scored == draws)
            assert(query.getTotalWeight == Double.NegativeInfinity && query.logProbEvidence == Double.NegativeInfinity)
          } finally if (query.isActive) query.kill()
        }
      }
      info(s"$name zero weights: ${cases.size}, no posterior")
    }
    val perfect = new Scan("perfect")
    assert(perfect.model.score(points(Vector(0,1)),perfect.observed,work).logLikelihood.isFinite)
  }
}
