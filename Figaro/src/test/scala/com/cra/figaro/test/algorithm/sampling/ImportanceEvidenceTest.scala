package com.cra.figaro.test.algorithm.sampling

import com.cra.figaro.algorithm.sampling.Importance
import com.cra.figaro.language.*
import org.scalatest.funsuite.AnyFunSuite

final class ImportanceEvidenceTest extends AnyFunSuite {
  private def close(actual: Double, expected: Double): Unit =
    assert(math.abs(actual - expected) <= 1e-12, s"expected $expected, got $actual")

  test("a direct sample before the first run has no initial unit of weight") {
    Universe.withUniverse(new Universe) {
      val target = Flip(0.25)
      target.observe(true)
      val sampler = Importance(1, target)
      try {
        close(sampler.sample()._1, math.log(0.25))
        close(sampler.logProbEvidence, math.log(0.25))
        sampler.start()
        assert(sampler.getSamples() == 1)
        close(sampler.logProbEvidence, math.log(0.25))
      } finally if (sampler.isActive) sampler.kill()
    }
  }

  test("restart clears earlier evidence including a zero total") {
    Universe.withUniverse(new Universe) {
      var score = 0.0
      val target = Constant(1)
      target.addLogConstraint(_ => score)
      val sampler = Importance(3, target)
      for (value <- List(0.0, Double.NegativeInfinity, -1000.0, math.log(2.0))) {
        score = value
        try {
          sampler.start()
          assert(sampler.getSamples() == 3)
          if (value == Double.NegativeInfinity) assert(sampler.logProbEvidence == value)
          else close(sampler.logProbEvidence, value)
        } finally if (sampler.isActive) sampler.kill()
      }
    }
  }

  test("rejections enter only the evidence denominator and reset on restart") {
    Universe.withUniverse(new Universe) {
      val sequence = Iterator(-1, 1, -1, 2, 2, 1)
      val target = new Element[Int]("", Universe.universe) with Atomic[Int] {
        type Randomness = Int
        def generateRandomness(): Int = sequence.next()
        def generateValue(value: Int): Int = value
        def density(value: Int): Double = if (Set(-1, 1, 2).contains(value)) 1.0 / 3 else 0.0
      }
      target.addCondition(_ > 0)
      target.addLogConstraint(value => if (value == 1) math.log(0.25) else math.log(0.75))
      val sampler = Importance(2, target)
      for (attempts <- List(4, 2)) {
        try {
          sampler.start()
          assert(sampler.getSamples() == 2)
          close(sampler.getTotalWeight, 0.0)
          close(sampler.probability(target, 2), 0.75)
          close(sampler.logProbEvidence, -math.log(attempts.toDouble))
        } finally if (sampler.isActive) sampler.kill()
      }
      assert(!sequence.hasNext)
    }
  }

  test("additional named evidence divides out a non-unit baseline in log space") {
    Universe.withUniverse(new Universe) {
      val baseline = Constant(1)
      baseline.addLogConstraint(_ => -1000.0)
      // One baseline draw; named Observation is a condition, so then reject three and accept one.
      val draws = Iterator(0.5, 0.5, 0.5, 0.5, 0.125)
      val target = new AtomicFlip("coin", 0.25, Universe.universe) {
        override def generateRandomness(): Double = draws.next()
      }
      val sampler = Importance(1, target)
      try {
        sampler.start()
        close(sampler.logProbEvidence, -1000.0)
        close(sampler.probabilityOfEvidence(List(NamedEvidence("coin", Observation(true)))), 0.25)
        close(sampler.logProbEvidence, -1000.0 + math.log(0.25))
        assert(!draws.hasNext)
      } finally if (sampler.isActive) sampler.kill()
    }
  }
}
