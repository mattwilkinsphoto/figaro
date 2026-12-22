package com.cra.figaro.test.modernization

import com.cra.figaro.library.decision.{FiniteHorizon as M, FiniteHorizonPOMDP as P}
import org.scalatest.funsuite.AnyFunSuite

class FiniteHorizonPOMDPTest extends AnyFunSuite {
  import P.*
  private val cap = Limits(50000,400000,5000000)
  private val prior = Vector(.5,.5)
  private val zero = Vector(0.0,0.0)
  private def stay(x: Double, y: Double) = Vector(
    Vector(M.Edge(0,1,x),M.Edge(1,0,x)), Vector(M.Edge(0,0,y),M.Edge(1,1,y)))
  private val inspect = Action("inspect",stay(-.2,-.2),Vector("L","R"),
    Vector(Vector(.75,.25),Vector(.25,.75)))
  private val waitAction = Action("wait",stay(0,0),Vector("L"),Vector.fill(2)(Vector(1.0)))
  private val choices = Vector(waitAction.copy(id="left",transitions=stay(1,0)),
    waitAction.copy(id="right",transitions=stay(0,1)))
  private val stages = Vector(Vector(inspect,waitAction),choices)
  private def ok[A](r: Result[A]): A = r.fold(e => fail(e.toString),identity)
  private def invalid(r: Result[?]): Unit = assert(r.left.exists(_.isInstanceOf[Failure.Invalid]))
  private def limited(r: Result[?]): Unit = assert(r.left.exists(_.isInstanceOf[Failure.Limit]))
  private def model = ok(build(prior,stages,1,zero,cap))

  test("the value of inspection depends on the chance to act on its report") {
    val m = model
    val s = ok(m.solve())
    assert(s.root.belief eq m.start)
    assert(s.root.action.contains("inspect") && s.expected == .55)
    assert(s.root.comparison.get.scores == Vector(Score("inspect",.55),Score("wait",.5)))
    assert(s.root.comparison.get.runnerUp.contains(Score("wait",.5)))
    assert(!s.root.comparison.get.nearTie && s.work == Work(10,20,60))
    assert(m.diagnostics.required == Work(10,20,76))
    assert(m.diagnostics.arithmetic == Arithmetic.Adaptive && m.diagnostics.maxFractionBits == 2)
    val f = ok(m.start.predict("inspect"))
    assert(f.work == Work(3,6,6) && f.predicted == prior)
    assert(f.reports == Vector(Report("L",.5),Report("R",.5)))
    assert(ok(f.observe("L")) eq ok(f.observe("L")))
    val left = ok(s.root.follow("inspect","L"))
    assert(left.value == .75 && left.action.contains("left"))
    assert(left.belief.probabilities == Vector(.75,.25))
    assert(ok(s.root.follow("inspect","R")).action.contains("right"))
    invalid(s.root.follow("wait","L"))
    assert(ok(ok(s.root.belief.predict("wait")).observe("L")).probabilities == prior)
    val leaf = ok(left.follow("left","L"))
    assert(leaf.action.isEmpty && leaf.comparison.isEmpty && leaf.reports.isEmpty && leaf.stage == 2)
    invalid(leaf.follow("left","L"))
    invalid(leaf.belief.predict("inspect"))
    val fixed = ok(m.evaluate(s.policy))
    assert(fixed.expected == s.expected && fixed.policy == s.policy && fixed.root.comparison.isEmpty)
    assert(ok(m.evaluate(Some(Plan("wait",Map("L" -> Plan("left",Map.empty)))))).expected == .5)
  }

  test("report ordering, structural zeros, unknown reports and reachable policy keys") {
    val a = inspect.copy(labels=Vector("R","lost","L"),
      likelihoods=Vector(Vector(0,0,1),Vector(1,0,0)))
    val m = ok(build(prior,Vector(Vector(a),choices),1,zero,cap))
    val s = ok(m.solve())
    val f = ok(m.start.predict("inspect"))
    assert(f.reports == Vector(Report("R",.5),Report("lost",0),Report("L",.5)))
    assert(ok(f.observe("R")).probabilities == Vector(0,1))
    assert(f.observe("lost") == Left(Failure.Impossible(0,"inspect","lost")))
    assert(s.root.follow("inspect","lost") == Left(Failure.Impossible(0,"inspect","lost")))
    invalid(f.observe("r"))
    invalid(s.root.follow("invalid","lost"))
    val p = s.policy.get
    assert(p.branches.keySet == Set("L","R"))
    invalid(m.evaluate(None))
    invalid(m.evaluate(Some(null)))
    invalid(m.evaluate(Some(p.copy(action="other"))))
    invalid(m.evaluate(Some(p.copy(branches=p.branches - "L"))))
    invalid(m.evaluate(Some(p.copy(branches=p.branches.updated("R",null)))))
    invalid(m.evaluate(Some(p.copy(branches=p.branches.updated("lost",p.branches("L"))))))
    invalid(m.evaluate(Some(p.copy(branches=p.branches.updated("L",Plan("left",Map("L" -> p)))))))
  }

  test("successor likelihoods follow the transition, terminal conditioning and discount apply once") {
    val swap = inspect.copy(transitions=Vector(
      Vector(M.Edge(0,0,0),M.Edge(1,1,2)),Vector(M.Edge(0,1,3),M.Edge(1,0,0))))
    val m = ok(build(Vector(.75,.25),Vector(Vector(swap)),.5,Vector(0,4),cap))
    val f = ok(m.start.predict("inspect"))
    assert(f.predicted == Vector(.25,.75) && f.reports.head.probability == .375)
    val s = ok(m.solve())
    assert(s.expected == 3.75 && s.policy.get.branches.isEmpty)
    assert(ok(s.root.follow("inspect","L")).value == 2)
    assert(s.root.comparison.get.runnerUp.isEmpty && !s.root.comparison.get.nearTie)
    val h0 = ok(build(prior,Vector.empty,1,Vector(1,4),Limits(1,2,0)))
    assert(ok(h0.solve()).expected == 2.5 && ok(h0.evaluate(None)).policy.isEmpty)
    invalid(h0.evaluate(s.policy))
    val g0 = ok(build(prior,stages,0,zero,cap))
    assert(ok(g0.solve()).root.action.contains("wait"))
    invalid(g0.evaluate(Some(Plan("wait",Map.empty))))
  }

  test("an exact tie keeps the first action and a close higher score wins") {
    def run(y: Double) = ok(build(prior,Vector(Vector(waitAction,
      waitAction.copy(id="second",transitions=stay(y,y)))),1,zero,cap).flatMap(_.solve())).root
    assert(run(0).action.contains("wait"))
    assert(run(0).comparison.get.nearTie)
    assert(run(1e-12).action.contains("second") && run(1e-12).comparison.get.nearTie)
  }

  test("two observations preserve unrounded joint masses across all three paths") {
    val a = inspect.copy(likelihoods=Vector(Vector(.1,.9),Vector(.2,.8)))
    val m = ok(build(Vector(.1,.9),Vector.fill(2)(Vector(a)),1,zero,cap))
    assert(m.diagnostics.arithmetic == Arithmetic.Adaptive)
    val f = ok(ok(m.start.predict("inspect")).observe("L"))
    val b = ok(ok(f.predict("inspect")).observe("L"))
    // Exact rational products of the binary64 inputs, then one division.
    // Rebuilding from the first rounded posterior gives 0.027027027027027032.
    assert(b.probabilities.head == 0.02702702702702703)
    val s = ok(m.solve())
    for (root <- Vector(s.root,ok(m.evaluate(s.policy)).root)) {
      val leaf = ok(ok(root.follow("inspect","L")).follow("inspect","L"))
      assert(leaf.belief.probabilities == b.probabilities)
    }
  }

  test("check unreachable rows, ordered dense successors, IDs, labels and corrections") {
    def one(a: Action) = build(Vector(1,0),Vector(Vector(a)),1,zero,cap)
    invalid(one(inspect.copy(labels=Vector("x","x"))))
    invalid(one(inspect.copy(labels=Vector("x",null))))
    invalid(one(inspect.copy(id="")))
    invalid(one(inspect.copy(transitions=inspect.transitions.map(_.reverse))))
    invalid(one(inspect.copy(transitions=inspect.transitions.map(_.take(1)))))
    invalid(one(inspect.copy(likelihoods=Vector(prior,zero))))
    invalid(one(inspect.copy(likelihoods=Vector(prior,Vector(Double.NaN,1)))))
    invalid(one(inspect.copy(likelihoods=null)))
    invalid(build(prior,Vector(Vector(inspect,inspect)),1,zero,cap))
    val adjusted = inspect.copy(likelihoods=Vector(Vector(.5,.5+5e-13),prior))
    val d = ok(build(Vector(.5,.5+5e-13),Vector(Vector(adjusted)),1,zero,cap)).diagnostics
    assert(d.corrections.size == 1 && d.channelCorrections.size == 1)
    assert(d.channelCorrections.head.successor == 0 && d.channelCorrections.head.maxChange > 0)
  }

  test("differentiate tiny support from underflow even with another surviving path") {
    val a = inspect.copy(likelihoods=Vector(Vector(1e-200,1),prior))
    def tiny(p: Double) = ok(build(Vector(p,1-p),Vector(Vector(a)),1,zero,cap))
    val f = ok(tiny(.5).start.predict("inspect"))
    assert(ok(f.observe("L")).probabilities.head > 0)
    assert(tiny(1e-200).solve().left.exists(_.isInstanceOf[Failure.Numerical]))
    assert(tiny(1e-200).start.predict("inspect").left.exists(_.isInstanceOf[Failure.Numerical]))
  }

  test("preflight charges impossible branches and checks caller and hard limits") {
    def check(c: Limits) = build(prior,stages,1,zero,c)
    val exact = Limits(10,20,76)
    limited(check(exact.copy(nodes=9)))
    limited(check(exact.copy(cells=19)))
    limited(check(exact.copy(visits=75)))
    invalid(check(exact.copy(visits = -1)))
    assert(check(exact).isRight && check(Limits(11,21,77)).isRight)
    val wide = Vector.tabulate(4)(i => inspect.copy(id=i.toString))
    limited(build(prior,Vector.fill(6)(wide),1,zero,Limits(Long.MaxValue,Long.MaxValue,Long.MaxValue)))
    val sparse = inspect.copy(likelihoods=Vector.fill(2)(Vector(1,0)))
    val m = ok(build(prior,Vector(Vector(sparse)),1,zero,cap))
    assert(m.diagnostics.required.nodes == 3 && ok(m.solve()).work.nodes == 2)
  }
}
