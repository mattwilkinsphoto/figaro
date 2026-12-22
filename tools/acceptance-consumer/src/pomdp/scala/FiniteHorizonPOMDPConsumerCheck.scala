import com.cra.figaro.library.decision.FiniteHorizon.Edge
import com.cra.figaro.library.decision.FiniteHorizonPOMDP.*
import java.nio.file.{Files, Path}
import java.security.MessageDigest
import java.util.concurrent.{Callable, CountDownLatch, Executors, TimeUnit}

/** Independent closed-form checks against the resolved library alone. */
object FiniteHorizonPOMDPConsumerCheck {
  def main(args: Array[String]): Unit = {
    val jar = Path.of(classOf[Action].getProtectionDomain.getCodeSource.getLocation.toURI)
    val hash = java.util.HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(jar)))
    require(hash == sys.env("FIGARO_EXPECTED_SHA256"))
    def get[T](r: Result[T]): T = r.fold(f => sys.error(f.toString), identity)
    val cap = Limits(50000,400000,5000000)
    def stay(r: Double, s: Double) = Vector(
      Vector(Edge(0,1,r),Edge(1,0,r)), Vector(Edge(0,0,s),Edge(1,1,s)))
    val signal = Action("sample",stay(-.1,-.1),Vector("yes","no","missing"),
      Vector(Vector(.9,.1,0),Vector(.2,.8,0)))
    def blind(id: String, x: Double, y: Double) =
      Action(id,stay(x,y),Vector("end"),Vector.fill(2)(Vector(1.0)))
    val stages = Vector(Vector(signal,blind("skip",0,0)),Vector(blind("a",1,0),blind("b",0,1)))
    def make(l: Limits) = build(Vector(.4,.6),stages,1,Vector(0,0),l)
    require(make(cap.copy(nodes=1)).left.exists(_.isInstanceOf[Failure.Limit]))
    val model = get(make(cap))
    require(model.diagnostics.arithmetic == Arithmetic.Adaptive)
    // Correct guesses occur with mass .4*.9 + .6*.8. Skipping earns .6.
    def close(x: Double, y: Double): Unit = require(math.abs(x-y) < 1e-14)
    val start = new CountDownLatch(1)
    val pool = Executors.newFixedThreadPool(4)
    try {
      val tasks = Vector.fill(4)(pool.submit(new Callable[Unit] {
        def call(): Unit = {
          start.await()
          for (_ <- 1 to 16) {
            val result = get(model.solve())
            close(result.expected,.74)
            close(get(model.evaluate(result.policy)).expected,.74)
            require(result.root.action.contains("sample"))
            val f = get(model.start.predict("sample"))
            close(f.reports.head.probability,.48)
            close(get(f.observe("yes")).probabilities.head,.75)
            close(get(f.observe("no")).probabilities.head,1.0/13)
            require(f.observe("missing") == Left(Failure.Impossible(0,"sample","missing")))
            require(get(result.root.follow("sample","yes")).action.contains("a"))
            require(get(result.root.follow("sample","no")).action.contains("b"))
          }
        }
      }))
      start.countDown()
      tasks.foreach(_.get(60, TimeUnit.SECONDS))
    } finally pool.shutdownNow()
    // Width is measured on normalized binary64 probabilities.
    val corrected = get(build(Vector(.296,.689,.015),Vector.empty,1,Vector(0,0,0),cap))
    require(corrected.diagnostics.maxFractionBits == 59)
    require(corrected.diagnostics.corrections.nonEmpty)
    println(s"Finite-horizon POMDP consumer passed (64 shared-model solves and replays, SHA-256 $hash)")
  }
}
