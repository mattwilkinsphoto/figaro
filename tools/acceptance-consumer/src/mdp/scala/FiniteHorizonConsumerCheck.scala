import com.cra.figaro.library.decision.FiniteHorizon.*
import java.nio.file.Files
import java.security.MessageDigest

/** Exercise the guide through the Maven dependency, with no project source dependency. */
object FiniteHorizonConsumerCheck {
  def main(args: Array[String]): Unit = {
    val jar = java.nio.file.Path.of(classOf[Action].getProtectionDomain.getCodeSource.getLocation.toURI)
    val digest = MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(jar))
    val hash = java.util.HexFormat.of().formatHex(digest)
    require(hash == sys.env("FIGARO_EXPECTED_SHA256"))
    def get[T](r: Result[T]): T = r.fold(f => sys.error(f.toString), identity)
    val wear = Vector(
      Vector(Action("run", Vector(Edge(0,.5,2), Edge(1,.5,2))), Action("replace", Vector(Edge(0,1,-3)))),
      Vector(Action("run", Vector(Edge(1,.5,1), Edge(2,.5,-4))), Action("replace", Vector(Edge(0,1,-2)))),
      Vector(Action("replace", Vector(Edge(0,1,-2)))))
    val model = get(build(Vector(0,1,0), Vector.fill(3)(wear), .9, Vector(3,1,0), Set.empty, Limits()))
    val fixed = get(model.evaluate(Vector.fill(3)(Vector(Some("run"), Some("run"), Some("replace")))))
    val best = get(model.solve())
    require(math.abs(fixed.expected + 1.606875) < 1e-10)
    require(math.abs(best.expected - 1.6225) < 1e-10)
    require(get(best.action(0,1)).contains("replace") && get(best.action(3,1)).isEmpty)
    require(get(model.evaluate(best.policy)).expected == best.expected)
    require(math.abs(get(best.graphReturn(GraphLimits(),17L)) - best.expected) < 1e-10)
    require(best.graphReturn(GraphLimits(paths = 0),17L).left.exists(_.isInstanceOf[Failure.Limit]))
    require(get(best.rollout(75101L)).states.take(2) == Vector(1,0))
    println("Finite-horizon planner and trajectory checks passed for " + hash)
  }
}
