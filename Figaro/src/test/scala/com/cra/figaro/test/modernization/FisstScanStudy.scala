package com.cra.figaro.test.modernization

import com.cra.figaro.algorithm.sampling.{Importance, OneTimeProbQuerySampler}
import com.cra.figaro.language.*
import com.cra.figaro.library.atomic.continuous.{GaussianDistribution, Normal}
import com.cra.figaro.library.rfs.*
import com.cra.figaro.util.{SamplingRandom, withRandomSeed}
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import java.security.MessageDigest

/** Frozen Stage 3 harness. The manual graph has its own draws and measurement-first recursion. */
object FisstScanStudy {
  val work = Work(100000, () => false)
  val clutter = GaussianDistribution(0,2)
  def points(xs: Vector[Double]): PointSet = PointSet(1, xs.map(x => Vector(x)))
  val lines: Vector[Array[String]] = {
    val src = scala.io.Source.fromResource("fisst-stage3-v1.txt")
    try src.getLines().map(_.split(" ")).toVector finally src.close()
  }
  final class Scan(name: String) {
    private val row = lines.find(r => r.head == "scan" && r(1) == name).get
    val prior = FisstStudy.law(row(2),1)
    val masses = row(2) match {
      case "B" => Vector(.4,.6)
      case "B1" => Vector(0.0,1.0)
      case "I" => Vector(1,2,3,0,1,0,1).map(_/8.0)
    }
    val p = row(3).toDouble
    val rate = row(4).toDouble
    val sd = row(5).toDouble
    val z = if (row(6) == "-") Vector.empty else row(6).split(",").toVector.map(_.toDouble)
    val observed = points(z)
    val model = DetectionModel(p,GaussianDistribution(0,sd),rate,clutter)
  }

  final class Panel {
    var attempts = 0
    var returned = 0
    var evaluations = 0L
    var visits = 0L
    var scores = 0
    var counts = Array.empty[Int]
    var weights = Array.empty[Double]
    var posterior = Array.empty[Double]
    var logEvidence = 0.0

    // Direct products are safe on these small scalar fixtures. Each measurement
    // can be clutter or can consume one unused object. No production scoring code.
    def manual(s: Scan, xs: Vector[Double]): Double = {
      def normal(x: Double, sd: Double): Double = {
        evaluations += 1
        math.exp(-.5 * (x/sd) * (x/sd)) / (sd * math.sqrt(2*math.Pi))
      }
      val hit = s.z.map(y => xs.map(x => s.p * normal(y-x,s.sd)))
      val extra = s.z.map(y => s.rate * normal(y,2))
      def allocate(j: Int, remaining: List[Int]): Double = {
        visits += 1
        if (j == s.z.size) math.pow(1-s.p,remaining.size)
        else extra(j)*allocate(j+1,remaining) + remaining.map { i =>
          hit(j)(i)*allocate(j+1,remaining.filterNot(_ == i))
        }.sum
      }
      val mass = allocate(0,xs.indices.toList)
      scores += 1
      math.log(mass)-s.rate
    }

    private def graph(s: Scan, arm: String): Element[Int] = {
      if (arm == "candidate") {
        val root = Population(s.prior, FisstStudy.limits)
        s.model.attachMeasured(root, s.observed, work, result => {
          scores += 1
          visits += result.visits
          evaluations += result.spatialEvaluations
        })
        Apply(root,(p: PointSet) => p.points.size)
      } else {
        require(arm == "manual")
        val count = Select(s.masses.zipWithIndex.filter(_._1 > 0)*)
        val samples = Inject(List.fill(s.masses.size-1)(Normal(0.0,1.0))*)
        val population = Apply(count,samples,(n: Int, draws: List[Double]) => draws.take(n).toVector)
        population.addLogConstraint(xs => manual(s,xs))
        count
      }
    }

    def run(name: String, arm: String, n: Int, seed: Long): Unit =
      withRandomSeed(seed, SamplingRandom.Algorithm.Lxm) {
        val u = new Universe
        try Universe.withUniverse(u) {
          val s = new Scan(name)
          counts = Array.fill(s.masses.size)(0)
          weights = Array.fill(s.masses.size)(0.0)
          val count = graph(s,arm)
          val audit = this
          val sampler = new Importance(u,count) with OneTimeProbQuerySampler {
            val numSamples = n
            override protected def checkSamplingInterrupted(): Unit = {
              audit.attempts += 1
              require(audit.attempts == audit.returned + 1, "hard evidence retry")
            }
            override protected def updateWeightSeenForTarget[A](sample: Sample, seen: WeightSeen[A]): Unit = {
              val k = sample._2(count).asInstanceOf[Int]
              val logWeight = sample._1
              require(logWeight.isFinite || logWeight == Double.NegativeInfinity)
              audit.counts(k) += 1
              audit.weights(k) += math.exp(logWeight)
              audit.returned += 1
              require(audit.scores == audit.returned, "wrong number of constraint applications")
              super.updateWeightSeenForTarget(sample,seen)
            }
          }
          try {
            sampler.start()
            require(sampler.getSamples() == n && returned == n && attempts == n)
            if (sampler.getTotalWeight == Double.NegativeInfinity)
              throw new IllegalStateException("sampled weight collapse")
            logEvidence = sampler.logProbEvidence
            posterior = Array.tabulate(weights.length)(k => sampler.probability(count,k))
            require(posterior.forall(_.isFinite) && logEvidence.isFinite)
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
    val start = System.nanoTime()
    val panel = new Panel
    val failure = try {
      panel.run(args(1), args(2), args(4).toInt, seed)
      "null"
    } catch {
      case scala.util.control.NonFatal(e) =>
        e.printStackTrace()
        "\"" + e.getClass.getName + "\""
    }
    val seconds = (System.nanoTime() - start) * 1e-9
    val counts = panel.counts.mkString("[", ",", "]")
    val weights = panel.weights.mkString("[", ",", "]")
    val posterior = panel.posterior.mkString("[", ",", "]")
    println(s"""FISST {"attempts":${panel.attempts},"returned":${panel.returned},"counts":$counts,"weights":$weights,"logEvidence":${panel.logEvidence},"posterior":$posterior,"scores":${panel.scores},"visits":${panel.visits},"evaluations":${panel.evaluations},"failure":$failure,"seconds":$seconds}""")
    System.out.flush()
    require(scala.io.StdIn.readLine() == "done")
  }
}
