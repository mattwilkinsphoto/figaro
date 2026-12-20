import com.cra.figaro.language.*
import com.cra.figaro.library.decision.{Decision,FiniteHorizon}
import com.cra.figaro.algorithm.decision.MultiDecisionVariableElimination
import com.cra.figaro.algorithm.factored.VariableElimination

object ManualComparison {
  def main(args:Array[String]):Unit = {
    import FiniteHorizon.*
    def now()=System.nanoTime()
    val before=now()
    val s=Select(0.5 -> 0,0.5 -> 1)
    val a=Decision(s,List(0,1))
    def earn(i:Int,k:Int):Double=if(i==0) {if(k==0)2 else 0} else if(k==0)5 else 1
    val pay=Apply(s,a,earn)
    val next=Apply(s,a,(i:Int,k:Int)=>math.max(i,k))
    val b=Decision(next,List(0,1))
    val pay2=Apply(next,b,earn)
    val built=now()
    val plan=MultiDecisionVariableElimination(List(pay,pay2),a,b)
    plan.start()
    val solved=now()
    val ve=VariableElimination(pay,pay2)
    ve.start()
    val v=ve.expectation(pay,identity[Double])+ve.expectation(pay2,identity[Double])
    println(s"manual Q0 = ${plan.getUtility(a,0,0).norm},${plan.getUtility(a,0,1).norm} Q1 = ${plan.getUtility(b,1,0).norm},${plan.getUtility(b,1,1).norm}")
    ve.kill()
    plan.kill()
    val done=now()
    def step(id:String,j:Int,r:Double)=Action(id,Vector(Edge(j,1,r)))
    val stage=Vector(Vector(step("take",0,2),step("invest",1,0)),Vector(step("take",1,5),step("invest",1,1)))
    val model=build(Vector(.5,.5),Vector.fill(2)(stage),1,Vector(0,0),Set.empty,Limits()).toOption.get
    val ready=now()
    val x=model.solve().toOption.get
    val opt=now()
    val g=x.graphReturn(GraphLimits(),75101).toOption.get
    val end=now()
    require(v==7.5 && x.expected==v && g==v)
    println(s"manual build, solve, query ns ${built-before} ${solved-built} ${done-solved}")
    println(s"table build, solve, query ns ${ready-done} ${opt-ready} ${end-opt}")
    val impossible=Select(1.0->0,0.0->1)
    val choice=Decision(impossible,List(0,1))
    val cost=Apply(impossible,choice,(i:Int,k:Int)=>if(k==0) -3.0 else -1.0)
    val one=com.cra.figaro.algorithm.decision.DecisionVariableElimination(List(cost),choice)
    one.start()
    try {
      one.setPolicy(choice)
      require(choice.getPolicy(0).value==1)
      println("legacy null-support utility weights "+one.getUtility().filter(_._1._1==1))
    } finally one.kill()
  }
}