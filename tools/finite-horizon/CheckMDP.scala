package com.cra.figaro.test.modernization
import com.cra.figaro.library.decision.FiniteHorizon.*
import com.cra.figaro.language.Universe
import com.cra.figaro.util.{SamplingRandom,RandomContext}
import java.lang.management.ManagementFactory

object CheckMDP {
  def ok[A](x: Result[A]): A = x.fold(e=>sys.error(e.toString),identity)
  def main(args:Array[String]):Unit = {
    val u=Universe.universe
    val a=SamplingRandom.seeded(75101)
    val b=SamplingRandom.seeded(75101)
    RandomContext.withRandom(a){
      val lines=scala.io.Source.fromFile(args(0))
      try for(line<-lines.getLines()){
        val data=line.split(" ").iterator
        def int()=data.next().toInt
        def num()=data.next().toDouble
        val name=data.next()
        val n=int()
        val h=int()
        val gamma=num()
        val initial=Vector.fill(n)(num())
        val salvage=Vector.fill(n)(num())
        val terminal=Vector.fill(int())(int()).toSet
        val rows=Vector.fill(h)(Vector.fill(n)(Vector.tabulate(int())(k=>Action(k.toString,Vector.fill(int())(Edge(int(),num(),num()))))))
        require(!data.hasNext)
        val model=ok(build(initial,rows,gamma,salvage,terminal,Limits()))
        val opt=ok(model.solve())
        require(opt.policy==ok(model.solve()).policy)
        val check=ok(model.evaluate(opt.policy))
        require(check.values==opt.values)
        val flip=rows.map(_.reverse.map(_.reverse.map(e=>e.copy(edges=e.edges.map(x=>x.copy(to=n-1-x.to))))))
        val other=ok(ok(build(initial.reverse,flip,gamma,salvage.reverse,terminal.map(i=>n-1-i),Limits())).solve())
        require(other.values.map(_.reverse)==opt.values)
        for(t<-0 to h;i<-0 until n){
          require(ok(opt.value(t,i))==opt.values(t)(i))
          require(ok(opt.action(t,i))==(if(t==h)None else opt.policy(t)(i)))
        }
        val q=for(t<-rows.indices;i<-rows(t).indices;m<-rows(t)(i)) yield ok(opt.q(t,i,m.id))
        val graph=opt.graphReturn(GraphLimits(),17)
        require(opt.rollout(123)==opt.rollout(123))
        val fields=List(name,opt.expected,opt.values.flatten.mkString(","),opt.policy.flatten.map(_.getOrElse("-")).mkString(","),q.mkString(","),graph.fold(_.toString,_.toString),model.corrections.size,model.corrections.map(_.maxChange).maxOption.getOrElse(0.0),opt.gaps.flatten.flatten.count(_<=1e-9))
        println(fields.mkString("|"))
        require(Universe.universe eq u)
      } finally lines.close()
    }
    require(a.nextLong()==b.nextLong())
  }
}