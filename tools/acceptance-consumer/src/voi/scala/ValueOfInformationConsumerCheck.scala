import com.cra.figaro.library.decision.{FiniteHorizon as M, FiniteHorizonPOMDP as P, ValueOfInformation as V}
import java.nio.file.{Files, Path}
import java.security.MessageDigest

/** A standalone client with no dependency on Figaro test classes. */
object ValueOfInformationConsumerCheck {
  def main(args: Array[String]): Unit = {
    val jar = Path.of(classOf[V.Request].getProtectionDomain.getCodeSource.getLocation.toURI)
    require(Files.isRegularFile(jar) && jar == Path.of(classOf[P.Action].getProtectionDomain.getCodeSource.getLocation.toURI))
    val digest = java.util.HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(jar)))
    require(digest == sys.env("FIGARO_EXPECTED_SHA256"))
    val cap = P.Limits(50000,400000,5000000)
    val labels = Vector("north","east","south","west")
    def channel(p: Double) = Vector.tabulate(8,4) { (i,j) =>
      val q = p + (if (i%2 == 0) .03125 else -.03125)
      if (i/2 == j) q else (1-q)/3
    }
    def payments(f: Int => Double) = Vector.tabulate(8,8) { (i,j) =>
      M.Edge(j, if (i == j) 1 else 0, f(i))
    }
    def quiet(id: String, f: Int => Double) =
      P.Action(id, payments(f), Vector("none"), Vector.fill(8)(Vector(1.0)))
    val end = Vector.tabulate(4)(j => quiet(labels(j), i => if (i/2 == j) 1 else 0))
    val prior = Vector.fill(8)(.125)
    val alt = Vector(V.Channel("low", labels, channel(.5625)), V.Channel("high", labels, channel(.8125)))
    for ((cost,screen) <- Vector(.125 -> V.Screen.Buy, .6875 -> V.Screen.Decline)) {
      val read = P.Action("inspect", payments(_ => -cost), labels, channel(.6875))
      val problem = V.Problem(prior, Vector(Vector(read, quiet("skip", _ => 0)),end), 1, Vector.fill(8)(0.0))
      for (threshold <- Vector(.002,.01,.05)) {
        val req = V.Request(problem, "inspect", V.Scope.Against(alt), V.Price.IncludedFlatFee(cost),
          V.Criterion("utility per episode", threshold), V.Budget(cap,cap))
        val report = V.compare(req).fold(e => sys.error(e.toString), identity)
        require(report.screen == screen && report.scenarios.size == 3 && report.usage.complete)
        require(report.nominal.chosen == (if (cost == .125) "inspect" else "skip"))
        require(math.abs(report.nominal.gross.value-.4375) <= 1e-10)
        report.scenarios.zip(Vector(.6875,.5625,.8125)).foreach { (s,p) =>
          require(math.abs(s.net.get.value-(p-.25-cost)) <= 1e-10)
          require(math.abs(s.chosenRegret.get.value) <= 1e-10)
          require(s.chosenRegret.get.upper < threshold)
        }
        require(V.compare(req.copy(budget = V.Budget(cap,cap.copy(nodes=0)))).left.exists(
          _.cause.isInstanceOf[V.Cause.BudgetExceeded]))
      }
    }
    println(s"Value of information consumer passed (eight-state Buy and Decline, SHA-256 $digest)")
  }
}
