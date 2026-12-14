package com.cra.figaro.test.modernization

import com.cra.figaro.algorithm.sampling.Importance
import com.cra.figaro.language.*
import com.cra.figaro.util.{SamplingRandom, withRandomSeed}
import java.util.concurrent.CancellationException
import org.apache.commons.math3.distribution.PoissonDistribution
import org.apache.commons.math3.random.AbstractRandomGenerator
import org.scalatest.funsuite.AnyFunSuite

/** RFS-01/03: boundary probes only. No set distribution or observation model. */
final class FisstBoundaryTest extends AnyFunSuite {
  private final class Probe(owner: Universe, draw: () => Int, score: Int => Double)
      extends Element[Int]("", owner) with Atomic[Int] with HasLogDensity[Int] {
    type Randomness = Int
    def generateRandomness(): Int = draw()
    def generateValue(value: Int): Int = value
    def logDensity(value: Int): Double = score(value)
    override def nextRandomness(old: Int): (Int, Double, Double) =
      throw new UnsupportedOperationException("unqualified proposal")
    override def nextLogRandomness(old: Int): (Int, Double, Double) =
      throw new UnsupportedOperationException("unqualified log proposal")
  }

  test("both MH paths refuse before touching the draw or score") {
    Universe.withUniverse(new Universe) {
      val probe = new Probe(Universe.universe, () => fail("draw"), _ => fail("score"))
      intercept[UnsupportedOperationException](probe.nextRandomness(0))
      intercept[UnsupportedOperationException](probe.nextLogRandomness(0))
    }
  }

  test("one-time importance propagates faults once without treating them as rejection") {
    val faults = List(new IllegalArgumentException("duplicate"), new ArithmeticException("overflow"),
      new IllegalStateException("work limit"), new CancellationException("cancelled"))
    for (fault <- faults; path <- List("draw", "observe", "constraint")) {
      Universe.withUniverse(new Universe) {
        var attempts = 0
        def stop(): Nothing = {
          attempts += 1
          if (attempts > 1) fail("fault retried")
          throw fault
        }
        val probe = new Probe(Universe.universe, () => if (path == "draw") stop() else 1, _ => stop())
        if (path == "observe") probe.observe(1)
        if (path == "constraint") probe.addLogConstraint(_ => stop())
        val sampler = Importance(2, probe)
        try {
          assert(intercept[RuntimeException](sampler.start()) eq fault)
          assert(attempts == 1 && sampler.getSamples() == 0)
        } finally if (sampler.isActive) sampler.kill()
        assert(!sampler.isActive)
      }
    }
  }

  private def evidence(direct: Boolean, weight: Double, samples: Int): (Double, Double) = {
      Universe.withUniverse(new Universe) {
        var scores = 0
        def score(value: Int): Double = { scores += 1; weight }
        val probe = new Probe(Universe.universe, () => 1, score)
        if (direct) probe.observe(1) else probe.addLogConstraint(score)
        val sampler = Importance(samples, probe)
        try {
          sampler.start()
          assert(scores == samples && sampler.getSamples() == samples)
          (sampler.getTotalWeight, sampler.logProbEvidence)
        } finally if (sampler.isActive) sampler.kill()
      }
  }

  private val cases = for {
    direct <- List(true, false)
    weight <- List(-1000.0, math.log(0.5), Double.NegativeInfinity)
    samples <- List(1, 4)
  } yield (direct, weight, samples)

  test("direct observations and one log constraint preserve total log weight including exact zero") {
    for ((direct, weight, samples) <- cases) {
      val (total, _) = evidence(direct, weight, samples)
      val expected = weight + math.log(samples.toDouble)
      assert(total == expected || math.abs(total - expected) <= 1e-10)
    }
  }

  test("public logProbEvidence agrees with constant log likelihood on every attempt") {
    val mismatches = cases.flatMap { case (direct, weight, samples) =>
      val (total, reported) = evidence(direct, weight, samples)
      Option.when(!(reported == weight || math.abs(reported - weight) <= 1e-10))(
        s"direct=$direct samples=$samples expected=$weight total=$total reported=$reported")
    }
    assert(mismatches.isEmpty, mismatches.mkString("\n"))
  }

  private final class Meter(source: scala.util.Random, budget: Int) extends AbstractRandomGenerator {
    var calls = 0
    def setSeed(seed: Long): Unit = throw new UnsupportedOperationException("caller owns RNG")
    def nextDouble(): Double = {
      if (calls >= budget) throw new IllegalStateException("RNG limit")
      calls += 1
      val value = source.nextDouble()
      if (!(value > 0 && value < 1)) throw new ArithmeticException("not open")
      value
    }
  }

  private def count(rate: Double, rng: Meter, limit: Int): Int = {
    val result = if (rate == 0) 0 else new PoissonDistribution(rng, rate, 1e-12, 10000).sample()
    if (result > limit) throw new IllegalStateException("allocation limit")
    result
  }

  test("Commons Math consumes the caller stream on both Poisson paths and leaves ambient draws alone") {
    def trace(seed: Long, ambient: Long) = withRandomSeed(ambient) {
      val source = SamplingRandom.scalaRandom(seed)
      val meter = new Meter(source, 100000)
      intercept[UnsupportedOperationException](meter.setSeed(2L))
      assert(count(0, meter, 4096) == 0 && meter.calls == 0)
      val counts = Vector.tabulate(64)(index => count(if (index % 2 == 0) 2.5 else 64, meter, 4096))
      assert(meter.calls >= counts.size)
      val replay = SamplingRandom.scalaRandom(seed)
      for (_ <- 0 until meter.calls) replay.nextDouble()
      assert(source.nextLong() == replay.nextLong())
      assert(com.cra.figaro.util.random.nextLong() == SamplingRandom.scalaRandom(ambient).nextLong())
      counts
    }
    assert(trace(1201, 17) == trace(1201, 18))
    assert(trace(1201, 17) != trace(1202, 17))
  }

  test("count and RNG ceilings abort without redrawing") {
    val exhausted = new Meter(SamplingRandom.scalaRandom(1201), 0)
    assert(intercept[IllegalStateException](count(2.5, exhausted, 4096)).getMessage == "RNG limit")
    assert(exhausted.calls == 0)
    val baseline = new Meter(SamplingRandom.scalaRandom(1201), 100000)
    assert(count(64, baseline, 4096) > 0)
    val limited = new Meter(SamplingRandom.scalaRandom(1201), 100000)
    assert(intercept[IllegalStateException](count(64, limited, 0)).getMessage == "allocation limit")
    assert(limited.calls == baseline.calls)
  }
}
