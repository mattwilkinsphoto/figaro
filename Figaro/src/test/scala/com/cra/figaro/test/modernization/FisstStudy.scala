package com.cra.figaro.test.modernization

import com.cra.figaro.algorithm.sampling.{Importance, OneTimeProbQuerySampler}
import com.cra.figaro.language.*
import com.cra.figaro.library.atomic.continuous.{GaussianDistribution, MultivariateGaussianDistribution}
import com.cra.figaro.library.rfs.*
import com.cra.figaro.util.{SamplingRandom, withRandomSeed}
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import java.security.MessageDigest

/** FISST-S1-v1 fixed-work harness. Input order and acceptance belong to the Python driver. */
object FisstStudy {
  private[modernization] val limits = Limits(4096, 100000)
  private[modernization] val normal = GaussianDistribution(0, 1)
  private[modernization] val joint = MultivariateGaussianDistribution(
    Vector(0, 0), Vector(Vector(1, .5), Vector(.5, 2)))
  private[modernization] def law(name: String, d: Int): SetLaw = {
    require(d == 1 || d == 2)
    val kernel: Spatial = if (d == 1) normal else joint
    name match {
      case "B0" => BernoulliSet(0, kernel)
      case "B" => BernoulliSet(.6, kernel)
      case "B1" => BernoulliSet(1, kernel)
      case "I" => IidCluster(Vector(1, 2, 3, 0, 1, 0, 1), kernel)
      case "I6" => IidCluster(Vector(0, 0, 0, 0, 0, 0, 1), kernel)
      case "P0" => PoissonSet(0, kernel)
      case "P" => PoissonSet(2, kernel)
      case "P64" => PoissonSet(64, kernel)
    }
  }

  private final class Run {
    var attempts = 0
    var returned = 0
    var evaluations = 0
    var points = 0L
    val bins = Array.fill(10)(0)
    val weights = Array(0.0, 0.0)
    var posterior = 0.0
    var logEvidence = 0.0

    def forward(name: String, n: Int, seed: Long): Unit = {
      val rng = SamplingRandom.scalaRandom(seed, SamplingRandom.Algorithm.Lxm)
      val prior = law(name.init, name.last.asDigit)
      while (attempts < n) {
        attempts += 1
        val sample = prior.sample(rng, limits)
        val size = sample.points.size
        points += size
        bins(math.min(7, size)) += 1
        if (size == 64) bins(8) += 1
        if (!sample.points.exists(_.head > 0)) bins(9) += 1
        returned += 1
      }
    }

    def chain(arm: String, n: Int, seed: Long): Unit = withRandomSeed(seed, SamplingRandom.Algorithm.Lxm) {
      val u = new Universe
      try Universe.withUniverse(u) {
        val b = Select(.5 -> true, .5 -> false)
        val analytic = Vector(.6, .25).map(p => math.log(p) - .5 * math.log(2 * math.Pi))
        if (arm == "candidate") {
          val x = Chain(b, (isB: Boolean) => Population(law(if (isB) "B" else "I", 1), limits))
          x.observe(PointSet(1, Vector(Vector(0.0))))
        } else {
          require(arm == "manual")
          b.addLogConstraint(isB => analytic(if (isB) 0 else 1))
        }
        val audit = this
        val sampler = new Importance(u, b) with OneTimeProbQuerySampler {
          val numSamples = n
          override protected def checkSamplingInterrupted(): Unit = {
            audit.attempts += 1
            require(audit.attempts == audit.returned + 1, "hard evidence retry")
          }
          override protected def updateWeightSeenForTarget[A](s: Sample, seen: WeightSeen[A]): Unit = {
            audit.evaluations += 1
            val index = if (s._2(b).asInstanceOf[Boolean]) 0 else 1
            require(math.abs(s._1 - analytic(index)) <= 1e-10, "unexpected branch log weight")
            audit.weights(index) += math.exp(s._1)
            audit.returned += 1
            super.updateWeightSeenForTarget(s, seen)
          }
        }
        try {
          sampler.start()
          require(sampler.getSamples() == n && returned == n && attempts == n)
          posterior = sampler.probability(b, true)
          logEvidence = sampler.logProbEvidence
          require(posterior.isFinite && logEvidence.isFinite)
        } finally if (sampler.isActive) sampler.kill()
      } finally u.clear()
    }
  }

  def main(args: Array[String]): Unit = {
    require(args.length == 6)
    val key = "FISST-S1-v1:6c7f403d9e12a85b:" + args.take(4).mkString(":")
    val seed = args(5).toLong
    require(ByteBuffer.wrap(MessageDigest.getInstance("SHA-256")
      .digest(key.getBytes(StandardCharsets.US_ASCII))).getLong == seed)
    val n = args(4).toInt
    val start = System.nanoTime()
    val run = new Run
    val failure = try {
      if (args(2) == "forward") run.forward(args(1), n, seed)
      else run.chain(args(2), n, seed)
      "null"
    } catch {
      case scala.util.control.NonFatal(e) =>
        e.printStackTrace()
        "\"" + e.getClass.getName + "\""
    }
    val seconds = (System.nanoTime() - start) * 1e-9
    val bins = run.bins.mkString("[", ",", "]")
    val weights = run.weights.mkString("[", ",", "]")
    println(s"""FISST {"attempts":${run.attempts},"returned":${run.returned},"counts":$bins,"points":${run.points},"weights":$weights,"logEvidence":${run.logEvidence},"posterior":${run.posterior},"visits":0,"evaluations":${run.evaluations},"failure":$failure,"seconds":$seconds}""")
    System.out.flush()
    require(scala.io.StdIn.readLine() == "done")
  }
}
