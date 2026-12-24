package com.cra.figaro.test.modernization

import com.cra.figaro.library.decision.{FiniteHorizon as M, FiniteHorizonPOMDP as P, ValueOfInformation as V}
import org.scalatest.funsuite.AnyFunSuite

class ValueOfInformationTest extends AnyFunSuite {
  import V.*
  private val states = Vector.range(0, 8)
  private val labels = Vector("a", "b", "c", "d")
  private val limits = P.Limits(50000, 400000, 5000000)
  private def close(x: Double, y: Double): Unit =
    assert(math.abs(x-y) <= 1e-10*(1+math.abs(y)), s"$x vs $y")

  private def edges(payment: Int => Double) = states.map { i =>
    states.map(j => M.Edge(j, if (i == j) 1.0 else 0.0, payment(i)))
  }
  private def silent(name: String, payment: Int => Double) =
    P.Action(name, edges(payment), Vector("none"), states.map(_ => Vector(1.0)))
  private def channel(mean: Double) = states.map { i =>
    val accuracy = mean + (if (i < 4) -0.0625 else 0.0625)
    labels.indices.toVector.map(j => if (j == i%4) accuracy else (1-accuracy)/3)
  }
  private def request(fee: Double, threshold: Double): Request = {
    val sample = P.Action("read", edges(_ => -fee), labels, channel(.75))
    val menu = Vector(silent("wait", _ => 0), sample)
    val decisions = labels.zipWithIndex.map { (name, j) =>
      silent(name, i => if (i%4 == j) 1 else 0)
    }
    val problem = Problem(states.map(_ => .125),
      Vector(menu, Vector(silent("delay", _ => 0)), decisions), 1, states.map(_ => 0.0))
    val alternatives = Vector(Channel("low", labels, channel(.625)), Channel("high", labels, channel(.875)))
    Request(problem, "read", Scope.Against(alternatives), Price.IncludedFlatFee(fee),
      Criterion("utility per episode", threshold), Budget(limits, limits))
  }

  // For each of four answers there are two equally likely quality modes.
  // Conditional on any report the matching answer has probability equal to
  // the mean accuracy. Waiting or masking gives exactly 1/4.
  for ((fee, expected) <- Vector(.125 -> Screen.Buy, .75 -> Screen.Decline)) {
    test(s"stable $expected across three channels with eight states and delayed action") {
      for (t <- Vector(.002, .01, .05)) {
        val r = compare(request(fee,t)).fold(e => fail(e.toString), identity)
        assert(r.screen == expected && r.usage.complete && r.worst.nonEmpty)
        assert(r.nominal.chosen == (if (expected == Screen.Buy) "read" else "wait"))
        close(r.nominal.gross.value, .5)
        close(r.nominal.other, .25)
        close(r.nominal.masked, .25-fee)
        close(r.nominal.option.value, math.max(0, .5-fee))
        close(r.nominal.breakEven.get.value, .5)
        assert(r.nominal.acquirePlan.branches.keySet == labels.toSet)
        labels.foreach { name =>
          val next = r.nominal.acquirePlan.branches(name)
          assert(next.action == "delay" && next.branches("none").action == name)
        }
        assert(r.scenarios.size == 3)
        r.scenarios.zip(Vector(.75, .625, .875)).foreach { (s, p) =>
          close(s.net.get.value, p-.25-fee)
          close(s.optimal, math.max(.25, p-fee))
          close(s.chosenRegret.get.value, 0)
          assert(s.chosenRegret.get.upper < t)
          assert(if (expected == Screen.Buy) s.net.get.lower > t else s.net.get.upper < -t)
        }
      }
    }
  }

  test("reversed reports invalidate the nominal response even when reoptimization still favors reading") {
    val req = request(.125, .01)
    val reversed = Channel("reversed", labels, channel(.75).map(_.reverse))
    val r = compare(req.copy(scope = Scope.Against(Vector(reversed)))).toOption.get
    assert(r.screen == Screen.Sensitive)
    val alt = r.scenarios.last
    assert(alt.optimalPlan.action == "read")
    close(alt.optimal, .625)
    close(alt.net.get.value, .25/3-.125-.25)
    close(alt.chosenRegret.get.value, .75-.25/3)
    assert(r.reasons.exists(_.isInstanceOf[Reason.ResponseChanged]))
  }

  test("missing support, invalid fee and insufficient total budget have distinct outcomes") {
    val req = request(.125, .01)
    val collapsed = Channel("constant", labels, states.map(_ => Vector(1.0,0.0,0.0,0.0)))
    val r = compare(req.copy(scope = Scope.Against(Vector(collapsed)))).toOption.get
    assert(r.screen == Screen.Unsupported && r.worst.isEmpty)
    assert(r.scenarios.last.net.isEmpty && r.usage.operations.count(_.status == Status.Skipped) == 1)
    assert(compare(req.copy(price = Price.IncludedFlatFee(.5))).left.exists(_.cause.isInstanceOf[Cause.Invalid]))
    val denied = req.copy(budget = Budget(limits, limits.copy(nodes = 1)))
    val failure = compare(denied).left.toOption.get
    assert(failure.cause.isInstanceOf[Cause.BudgetExceeded])
    assert(!failure.usage.operations.exists(_.location.phase == Phase.Solve))
  }
}
