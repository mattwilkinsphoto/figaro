package com.cra.figaro.test.algorithm.sampling

import com.cra.figaro.algorithm.sampling.Importance
import com.cra.figaro.algorithm.sampling.parallel.ParImportance
import com.cra.figaro.language.*
import com.cra.figaro.util.ZeroTotalUnnormalizedProbabilityException
import org.scalatest.funsuite.AnyFunSuite

final class ZeroWeightQueryTest extends AnyFunSuite {
  private val zero = Double.NegativeInfinity
  private def refuses(body: => Any): Unit = {
    intercept[ZeroTotalUnnormalizedProbabilityException](body)
  }

  test("all-zero posterior refuses normalization, retains evidence and recovers on a fresh run") {
    Universe.withUniverse(new Universe) {
      var score = zero
      val x = Constant(1.0)
      x.addLogConstraint(_ => score)
      val q = Importance(4, x)
      try {
        q.start()
        refuses(q.probability(x, 1.0))
        refuses(q.probability(x, (_: Double) => false))
        refuses(q.expectation(x, (_: Double) => 0.0))
        refuses(q.mean(x))
        refuses(q.variance(x))
        refuses(q.distribution(x).toList)
        refuses(q.sampleFromPosterior(x).head)
        refuses(q.probabilityOfEvidence(Nil))
        assert(q.isActive && q.getSamples() == 4)
        assert(q.logProbEvidence == zero && q.getTotalWeight == zero)
        q.kill()
        score = -1000.0
        q.start()
        assert(math.abs(q.probability(x, 1.0) - 1.0) < 1e-12)
        assert(math.abs(q.logProbEvidence - score) < 1e-12)
      } finally if (q.isActive) q.kill()
    }
  }

  test("zero-mass values coexist with positive mass in one weighted sample") {
    Universe.withUniverse(new Universe) {
      val draws = Iterator(0.25, 0.75)
      val x = new AtomicFlip("coin", 0.5, Universe.universe) {
        override def generateRandomness(): Double = draws.next()
      }
      x.addLogConstraint(b => if (b) -1000.0 else zero)
      val q = Importance(2, x)
      try {
        q.start()
        assert(q.probability(x, true) == 1.0)
        assert(q.probability(x, false) == 0.0)
        assert(q.distribution(x).toSet == Set(1.0 -> true, 0.0 -> false))
      } finally if (q.isActive) q.kill()
    }
  }

  test("anytime queries propagate the refusal and leave the worker responsive") {
    Universe.withUniverse(new Universe) {
      val x = Constant(1)
      x.addLogConstraint(_ => zero)
      val q = Importance(x)
      try {
        q.start()
        refuses(q.probability(x, 1))
        q.stop()
        refuses(q.distribution(x).toList)
        assert(q.getTotalWeight == zero)
      } finally if (q.isActive) q.kill()
    }
  }

  private def workers(scores: Double*) = {
    val inputs = scores.zipWithIndex.iterator
    ParImportance(() => {
      val (score, index) = inputs.next()
      val u = new Universe
      Constant(index)(using "x", u).addLogConstraint(_ => score)
      u
    }, scores.size, scores.size, "x")
  }

  test("parallel projection drops only empty workers and preserves unequal positive weights") {
    val q = workers(zero, -1000.0, -1000.0 + math.log(3.0))
    try {
      q.start()
      assert(q.probability("x", 0) == 0.0)
      assert(math.abs(q.probability("x", 2) - 0.75) < 1e-12)
      assert(math.abs(q.distribution[Int]("x").map(_._1).sum - 1.0) < 1e-12)
    } finally if (q.isActive) q.kill()
  }

  test("all-zero parallel projection refuses to report a posterior") {
    val q = workers(zero, zero)
    try {
      q.start()
      refuses(q.probability("x", 1))
      refuses(q.distribution[Int]("x").toList)
      assert(q.getTotalWeight == zero)
    } finally if (q.isActive) q.kill()
  }

  private val impossible = List(NamedEvidence[Int]("x", LogConstraint((_: Int) => zero)))

  test("additional evidence needs a positive denominator but can have a zero numerator") {
    Universe.withUniverse(new Universe) {
      val x = Constant(1)(using "x", Universe.universe)
      val q = Importance(1, x)
      try {
        q.start()
        assert(q.probabilityOfEvidence(impossible) == 0.0)
        assert(q.logProbEvidence == zero)
        refuses(q.probabilityOfEvidence(Nil))
      } finally if (q.isActive) q.kill()
    }
    val q = workers(0.0, 0.0)
    try {
      q.start()
      assert(q.probabilityOfEvidence(impossible) == 0.0)
      refuses(q.probabilityOfEvidence(Nil))
    } finally if (q.isActive) q.kill()
  }

  test("parallel named evidence refuses an undefined worker ratio before mutating any worker") {
    val q = workers(0.0, zero)
    try {
      q.start()
      refuses(q.probabilityOfEvidence(impossible))
      assert(q.getTotalWeight == 0.0 && q.probability("x", 0) == 1.0)
    } finally if (q.isActive) q.kill()
  }
}
