package com.cra.figaro.test.modernization
import com.cra.figaro.language.*
import com.cra.figaro.library.decision.{Decision,FiniteHorizon}
import com.cra.figaro.algorithm.decision.{DecisionVariableElimination,MultiDecisionVariableElimination}
import com.cra.figaro.algorithm.factored.VariableElimination
import com.cra.figaro.util.{RandomContext,SamplingRandom}

/** Existing 7.6.0 decision APIs with package-scoped test isolation. These graphs are hand-written analytical controls. */
object GraphControls {
  private def check(x:Double,y:Double):Unit =
    require(x.isFinite && math.abs(x-y)<=1e-10*(1+math.abs(y)),s"$x differs from $y")

  private def isolated(seed:Long)(f: => Unit):Unit = {
    val old=Universe.universe
    val u=new Universe
    RandomContext.withRandom(SamplingRandom.seeded(seed)){
      Universe.withUniverse(u){ try f finally u.clear() }
    }
    require(u.activeElements.isEmpty && (Universe.universe eq old))
  }

  private def coin(visible:Boolean):Unit = {
    val state=Select(.5 -> 0,.5 -> 1)
    val parent:Element[Int]=if(visible) state else Constant(0)
    val guess=Decision(parent,List(0,1))
    val payoff=Apply(state,guess,(s:Int,a:Int)=>if(s==a) 1.0 else 0.0)
    val solver=DecisionVariableElimination(List(payoff),guess)
    solver.start()
    try {
      if(!visible) for(a <- 0 to 1) check(solver.getUtility(0,a).norm,.5)
      solver.setPolicy(guess)
      val ve=VariableElimination(payoff)
      ve.start()
      try {
        val v=ve.expectation(payoff,identity[Double])
        println(s"coin visible=$visible expected=$v")
        check(v,if(visible) 1.0 else .5)
      } finally ve.kill()
    } finally solver.kill()
  }

  private def inspection(cost:Double):Unit = {
    val bit=Select(.5 -> 0,.5 -> 1)
    val accurate=Flip(.75)
    val first=Decision(Constant(0),List(0,1)) // 0 waits, 1 inspects
    val report=Apply(first,bit,accurate,(a:Int,s:Int,ok:Boolean)=>
      if(a==0) 2 else if(ok) s else 1-s)
    // Symbol 2 uniquely identifies waiting. No state or accuracy flag in the parent.
    val guess=Decision(report,List(0,1))
    val payoff=Apply(bit,guess,(s:Int,a:Int)=>if(a==s) 1.0 else 0.0)
    val fee=Apply(first,(a:Int)=>if(a==1) -cost else 0.0)
    val solver=MultiDecisionVariableElimination(List(fee,payoff),first,guess)
    solver.start()
    try {
      val q0=solver.getUtility(first,0,0).norm
      val q1=solver.getUtility(first,0,1).norm
      val a=first.getPolicy(0).value
      val ve=VariableElimination(fee,payoff)
      ve.start()
      try {
        val v=ve.expectation(payoff,identity[Double])+ve.expectation(fee,identity[Double])
        println(s"inspect cost=$cost waitQ=$q0 inspectQ=$q1 first=$a value=$v")
        check(q0,.5)
        check(q1,.75-cost)
        check(v,math.max(.5,.75-cost))
        if(math.abs(cost-.25)>1e-9) require(a==(if(cost<.25) 1 else 0))
        require(guess.getPolicy(0).value==0 && guess.getPolicy(1).value==1)
      } finally ve.kill()
    } finally solver.kill()
  }

  private def revealed():Unit = {
    import FiniteHorizon.*
    val stage=Vector.tabulate(2)(i=>Vector.tabulate(2)(a=>Action(a.toString,
      Vector.tabulate(2)(j=>Edge(j,.5,if(i==a) 1.0 else 0.0)))))
    for(p <- List(0.0,.5,1.0)){
      val solved=build(Vector(p,1-p),Vector(stage,stage),1.0,Vector(0,0),Set.empty,Limits())
        .flatMap(_.solve()).toOption.get
      println(s"DEC-01 state visible before acting p=$p value=${solved.expected}")
      check(solved.expected,2.0)
    }
  }

  def main(args:Array[String]):Unit = {
    val rng=SamplingRandom.seeded(123)
    val original=SamplingRandom.seeded(123)
    RandomContext.withRandom(rng) {
      for(seed <- List(31L,47L)) {
        isolated(seed){coin(false)}
        isolated(seed){coin(true)}
        for(cost <- List(.2,.25,.3,.24999999999,.25000000001)) isolated(seed){inspection(cost)}
        isolated(seed){revealed()}
      }
      require(rng.nextLong()==original.nextLong())
    }
    println("PASS graph controls and isolation")
  }
}
