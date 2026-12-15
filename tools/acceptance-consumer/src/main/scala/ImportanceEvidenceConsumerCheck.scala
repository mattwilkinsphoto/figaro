import com.cra.figaro.algorithm.sampling.Importance
import com.cra.figaro.language.*
import java.nio.file.{Files, Path}
import java.security.MessageDigest

object ImportanceEvidenceConsumerCheck {
  def main(args: Array[String]): Unit = {
    val artifact = Path.of(classOf[Importance].getProtectionDomain.getCodeSource.getLocation.toURI)
    require(artifact.getFileName.toString.endsWith(".jar"))
    val hash = java.util.HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(artifact)))
    require(hash.equalsIgnoreCase(sys.env("FIGARO_EXPECTED_SHA256")), "Unexpected runtime JAR")
    for (weight <- List(0.0, math.log(0.5), -1000.0, Double.NegativeInfinity)) {
      Universe.createNew()
      val target = Constant(1)
      target.addLogConstraint(_ => weight)
      val sampler = Importance(4, target)
      try {
        sampler.start()
        val actual = sampler.logProbEvidence
        require(actual == weight || math.abs(actual - weight) <= 1e-10, s"$actual != $weight")
        if (weight == Double.NegativeInfinity) {
          try {
            sampler.probability(target, 1)
            throw new AssertionError("Accepted an all-zero posterior")
          } catch { case _: com.cra.figaro.util.ZeroTotalUnnormalizedProbabilityException => () }
          require(sampler.logProbEvidence == Double.NegativeInfinity)
        } else require(math.abs(sampler.probability(target, 1) - 1.0) <= 1e-10)
      } finally if (sampler.isActive) sampler.kill()
    }
    println("Importance evidence regression passed: " + hash)
  }
}
