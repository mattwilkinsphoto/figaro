import com.cra.figaro.algorithm.sampling.Importance
import com.cra.figaro.language.*
import com.cra.figaro.library.atomic.continuous.GaussianDistribution
import com.cra.figaro.library.rfs.*
import com.cra.figaro.util.ZeroTotalUnnormalizedProbabilityException
import java.nio.file.{Files, Path}
import java.security.MessageDigest

object FisstConsumerCheck {
  def main(args: Array[String]): Unit = {
    val jar = classOf[Population].getProtectionDomain.getCodeSource.getLocation
    for (c <- List(classOf[Importance], classOf[DetectionModel], classOf[PointSet]))
      require(c.getProtectionDomain.getCodeSource.getLocation == jar)
    val bytes = Files.readAllBytes(Path.of(jar.toURI))
    val hash = java.util.HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes))
    require(hash == sys.env("FIGARO_EXPECTED_SHA256"))
    val g = GaussianDistribution(0, 1)
    val scan = PointSet(1, Vector.empty)
    val work = Work(100000, () => false)
    for (detection <- List(0.5, 1.0)) {
      val u = new Universe
      try {
        given Universe = u
        val root = Population(BernoulliSet(1, g), Limits(4096, 100000))
        DetectionModel(detection, g, 0, g).attach(root, scan, work)
        val count = Apply(root, (xs: PointSet) => xs.points.size)
        val q = Importance(4, count)
        try {
          q.start()
          require(q.getSamples() == 4)
          if (detection == 1.0) {
            require(q.logProbEvidence == Double.NegativeInfinity)
            try {
              q.probability(count, 1)
              throw new AssertionError("Accepted a posterior without positive weight")
            } catch { case _: ZeroTotalUnnormalizedProbabilityException => () }
          } else {
            require(math.abs(q.logProbEvidence - math.log(0.5)) < 1e-12)
            require(math.abs(q.probability(count, 1) - 1) < 1e-12)
          }
        } finally if (q.isActive) q.kill()
      } finally u.clear()
    }
    println("Finite-set consumer passed: " + hash)
  }
}
