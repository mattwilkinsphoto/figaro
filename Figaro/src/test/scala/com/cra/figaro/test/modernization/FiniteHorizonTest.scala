package com.cra.figaro.test.modernization

import com.cra.figaro.library.decision.FiniteHorizon.*
import com.cra.figaro.language.Universe
import com.cra.figaro.util.{RandomContext,SamplingRandom}
import org.scalatest.funsuite.AnyFunSuite

class FiniteHorizonTest extends AnyFunSuite {
  private def ok[A](r: Result[A]): A = r.fold(e => fail(e.toString),identity)
  private def step(id: String, j: Int, x: Double) = Action(id,Vector(Edge(j,1,x)))
  private val waitRow = Vector(step("take",0,2),step("invest",1,0))
  private val row = Vector(waitRow,Vector(step("take",1,5),step("invest",1,1)))
  private def model = ok(build(Vector(1,0),Vector(row,row),1,Vector(0,0),Set.empty,Limits()))

  test("the horizon changes the preferred action and fixed policies use their own continuation") {
    val m=model
    val x=ok(m.solve())
    assert(x.expected==5 && ok(x.action(0,0)).contains("invest") && ok(x.action(1,0)).contains("take"))
    assert(ok(x.value(0,1))==10 && ok(x.q(0,0,"take"))==4)
    assert(ok(x.action(2,1)).isEmpty && x.action(3,1).isLeft && x.value(-1,0).isLeft && x.action(1,2).isLeft)
    assert(x.q(2,0,"take").isLeft && x.q(0,1,"invalid").isLeft)
    assert(ok(m.evaluate(x.policy)).expected==5)
    val fixed=ok(m.evaluate(Vector.fill(2,2)(Some("take"))))
    assert(fixed.expected==4 && ok(fixed.q(0,0,"invest"))==5)
    assert(m.evaluate(Vector.empty).isLeft && m.evaluate(Vector.fill(2,2)(Some("bad"))).isLeft)
    assert(ok(x.rollout(5)).states==Vector(0,1,1))
  }
  test("horizon salvage and early termination are mutually exclusive") {
    val s=Vector(Vector(step("finish",1,7)),Vector.empty[Action])
    def make(init:Vector[Double],h:Int)=ok(build(init,Vector.fill(h)(s),0.5,Vector(3,0),Set(1),Limits()))
    val m=make(Vector(1,0),2)
    val x=ok(m.solve())
    assert(x.expected==7 && ok(x.rollout(0)).rewards==Vector(7.0))
    assert(ok(x.graphReturn(GraphLimits(),0))==7)
    assert(m.evaluate(Vector.fill(2,2)(Some("finish"))).isLeft)
    assert(ok(make(Vector(0,1),2).solve()).expected==0)
    assert(ok(make(Vector(1,0),0).solve()).expected==3)
    assert(build(Vector(1,0),Vector(s),1,Vector(0,1),Set(1),Limits()).isLeft)
  }
  test("invalid input and duplicate support are rejected, tiny positive edges survive") {
    def testRow(a:Vector[Action],p:Double=1,discount:Double=1)=build(Vector(p,0),Vector(Vector(a,row(1))),discount,Vector(0,0),Set.empty,Limits())
    for (p<-List(-1.0,0.0,1.00000000001,Double.NaN,Double.PositiveInfinity)) {
      assert(testRow(waitRow,p).isLeft)
      assert(testRow(Vector(Action("a",Vector(Edge(0,p,1))))).isLeft)
    }
    assert(testRow(waitRow,discount=1.01).isLeft && testRow(waitRow,discount=Double.NaN).isLeft)
    assert(testRow(Vector.empty).isLeft && testRow(waitRow ++ waitRow).isLeft)
    assert(testRow(Vector(step("a",2,3))).isLeft && testRow(Vector(step("a",0,Double.NaN))).isLeft)
    assert(testRow(Vector(Action("a",Vector.fill(2)(Edge(0,.5,1))))).isLeft)
    val a=Action("x",Vector(Edge(0,1-1e-15,0),Edge(1,1e-15,5)))
    val repaired=ok(testRow(Vector(a),1+5e-13))
    assert(repaired.corrections.size==1 && ok(repaired.solve()).expected>0)
    assert(ok(testRow(Vector(Action("b",Vector(Edge(0,1-5e-13,1)))))).corrections.head.stage==0)
  }
  test("ties use input order and small positive gaps remain distinct") {
    def opt(v:Double)=ok(ok(build(Vector(1),Vector(Vector(Vector(step("z",0,1),step("a",0,v)))),1,Vector(0),Set.empty,Limits())).solve())
    assert(opt(1).policy.head.head.contains("z") && opt(1).gaps.head.head.contains(0.0))
    assert(opt(1+1e-14).policy.head.head.contains("a"))
    val huge=ok(build(Vector(1),Vector(Vector(Vector(step("x",0,Double.MaxValue)))),1,Vector(Double.MaxValue),Set.empty,Limits()))
    assert(huge.solve().left.exists(_.isInstanceOf[Failure.Numerical]))
  }
  test("check value cells, transitions, arithmetic and graph work before expansion") {
    val m=model
    val w=m.work
    def rebuild(l:Limits)=build(m.initial,m.rows,m.discount,m.salvage,m.terminal,l)
    assert(rebuild(Limits(w.entries,w.cells,w.operations)).isRight)
    assert(rebuild(Limits(entries=w.entries-1)).isLeft && rebuild(Limits(cells=w.cells-1)).isLeft)
    assert(rebuild(Limits(operations=w.operations-1)).isLeft)
    val x=ok(m.solve())
    for(l<-Vector(GraphLimits(paths=0),GraphLimits(elements=0),GraphLimits(factorCells=0)))
      assert(x.trajectory(l,1)(_=>fail("entered oversized graph")).isLeft)
    assert(ok(x.graphReturn(GraphLimits(1,1,1),1))==5)
    val other=ok(build(m.initial,Vector.fill(9)(row),1,m.salvage,Set.empty,Limits()))
    assert(ok(other.solve()).graphReturn(GraphLimits(),5).isLeft)
  }
  test("graph scopes and random streams are isolated even when a query throws") {
    val host=Universe.universe
    val prior=host.activeElements.toSet
    val rng=SamplingRandom.seeded(79)
    RandomContext.withRandom(rng) {
      val act=Action("go",Vector(Edge(0,.25,1),Edge(1,.75,-1)))
      val x=ok(ok(build(Vector(1,0),Vector(Vector.fill(2)(Vector(act))),1,Vector(0,0),Set.empty,Limits())).solve())
      assert(ok(x.rollout(7))==ok(x.rollout(7)))
      assert(x.graphReturn(GraphLimits(factorCells=3),7).isLeft)
      for(seed<-1 to 3) {
        assert(ok(x.graphReturn(GraphLimits(2,1,4),seed))== -.5)
        var owned=host
        val bad=x.trajectory(GraphLimits(),seed){ p =>
          owned=p.universe
          throw new IllegalStateException("fixture")
        }
        assert(bad.isLeft && (owned ne host) && owned.activeElements.isEmpty)
        assert((Universe.universe eq host) && host.activeElements.toSet==prior)
      }
      assert(rng.nextLong()==SamplingRandom.seeded(79).nextLong())
    }
  }
  test("legacy whole-model utility includes a past contribution, Q contains only the continuation") {
    import com.cra.figaro.language.{Apply, Select}
    import com.cra.figaro.library.decision.Decision
    import com.cra.figaro.algorithm.decision.MultiDecisionVariableElimination
    val owned = new Universe
    try Universe.withUniverse(owned) {
      RandomContext.withRandom(SamplingRandom.seeded(75101)) {
        val s = Select(.5 -> 0, .5 -> 1)
        val a = Decision(s,List(0,1))
        def gain(i:Int,k:Int):Double = if(i==0) { if(k==0) 2 else 0 } else if(k==0) 5 else 1
        val pay = Apply(s,a,gain)
        val next = Apply(s,a,(i:Int,k:Int)=>math.max(i,k))
        val b = Decision(next,List(0,1))
        val pay2 = Apply(next,b,gain)
        val legacy = MultiDecisionVariableElimination(List(pay,pay2),a,b)
        try {
          legacy.start()
          val x = ok(model.solve())
          for (k <- 0 to 1) {
            val id = Vector("take","invest")(k)
            assert(legacy.getUtility(a,0,k).norm == ok(x.q(0,0,id)))
            // Conditional on reaching state one under the exploratory first decision,
            // past gains are 0, 5 and 1 with equal mass. Their mean is 2.
            assert(legacy.getUtility(b,1,k).norm == 2 + ok(x.q(1,1,id)))
          }
          assert(a.getPolicy(0).value==1 && b.getPolicy(1).value==0)
        } finally if (legacy.isActive) legacy.kill()
      }
    } finally owned.clear()
  }
}
