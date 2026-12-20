import com.cra.figaro.library.decision.FiniteHorizon.*
import com.cra.figaro.algorithm.factored.VariableElimination
import com.cra.figaro.language.Universe
import java.lang.management.ManagementFactory

object Replacement {
  def run(): Unit = {
    val wear = Vector(
      Vector(Action("run", Vector(Edge(0,.5,2),Edge(1,.5,2))), Action("replace", Vector(Edge(0,1,-3)))),
      Vector(Action("run", Vector(Edge(1,.5,1),Edge(2,.5,-4))), Action("replace", Vector(Edge(0,1,-2)))),
      Vector(Action("replace", Vector(Edge(0,1,-2)))))
    val m = build(Vector(0,1,0),Vector.fill(3)(wear),.9,Vector(3,1,0),Set.empty,Limits()).toOption.get
    val baseline = m.evaluate(Vector.fill(3)(Vector(Some("run"),Some("run"),Some("replace")))).toOption.get
    val best = m.solve().toOption.get
    val result = best.graphReturn(GraphLimits(),17).toOption.get
    val viaQuery = best.trajectory(GraphLimits(),17) { path =>
      val ve = VariableElimination(path)
      try {
        ve.start()
        ve.expectation(path, (p: Path) => p.total)
      } finally ve.kill()
    }.toOption.get
    require(math.abs(result-best.expected)<1e-10 && result==viaQuery)
    require(baseline.expected<=best.expected && best.action(0,1)==Right(Some("replace")))
    println(s"replacement|${baseline.expected}|${best.expected}|$result|${best.rollout(75101)}")
  }
}

object Consumer {
  def clock():Long=System.nanoTime()
  def main(args:Array[String]):Unit={
    val loaded=classOf[Action].getProtectionDomain.getCodeSource.getLocation
    require(new java.io.File(loaded.toURI).getCanonicalFile == new java.io.File(args(0)).getCanonicalFile)
    println("loaded|"+loaded)
    Replacement.run()
    val host=Universe.universe
    def run(h:Int,n:Int,a:Int,f:Int,target:Int = 0): Unit={
      val start=clock()
      var extra=target-h*n*a
      val rows=Vector.tabulate(h,n,a){(t,i,b)=>
        val size=if(target==0) f else {
          val inc=math.min(n-1,extra)
          extra-=inc
          1+inc
        }
        Action(b.toString,Vector.tabulate(size)(k=>Edge((k+i)%n,1.0/size,b.toDouble - (t%4))))
      }
      val ready=clock()
      val r=build(Vector.fill(n)(1.0/n),rows,.9,Vector.fill(n)(3.0),Set.empty,Limits())
      val built=clock()
      if(target>1000000 || n>128 || h>64 || a>8){
        require(r.left.exists(_.isInstanceOf[Failure.Limit]))
        println(s"rejected|$h|$n|$a|$f|$target")
      } else {
        val m=r.toOption.get
        require(m.work.entries==(if(target>0) target.toLong else h.toLong*n*a*f))
        val opt=m.solve().toOption.get
        val solved=clock()
        require(opt.policy.forall(_.forall(_.contains((a-1).toString))))
        val graphStart=clock()
        var entered=0L
        val gr=opt.trajectory(GraphLimits(),75101){p=>
          entered=clock()
          val v=VariableElimination(p)
          try { v.start();v.expectation(p,(x:Path)=>x.total) } finally v.kill()
        }
        val end=clock()
        if(h<=8 && n<=8 && a<=3 && n*math.pow(f,h)<=1000)require(math.abs(gr.toOption.get-opt.expected)<1e-10)
        else require(gr.isLeft)
        val mem=ManagementFactory.getMemoryPoolMXBeans.toArray.collect{
          case p:java.lang.management.MemoryPoolMXBean if p.getType==java.lang.management.MemoryType.HEAP => p.getPeakUsage.getUsed
        }.sum
        println(List("row",h,n,a,f,target,m.work.entries,m.work.cells,m.work.operations,opt.expected,ready-start,built-ready,solved-built,if(entered==0) -1L else entered-graphStart,if(entered==0) -1L else end-entered,end-start,mem,gr.fold(_.toString,_.toString),opt.values.map(_.min).mkString(","),opt.values.map(_.max).mkString(",")).mkString("|"))
      }
    }
    for(h<-List(1,8,32);n<-List(4,16,64);a<-List(2,4);f<-List(4,n).distinct)run(h,n,a,f)
    for(k<-999999 to 1000001)run(64,128,8,0,k)
    run(64,128,8,1)
    run(65,128,8,1)
    run(64,129,8,1)
    run(64,128,9,1)
    run(8,8,3,1)
    val row=Vector.fill(128)(Vector(Action("a",Vector(Edge(0,1,0)))))
    for(cells<-8319 to 8321){
      val m=build(Vector.fill(128)(1.0/128),Vector.fill(64)(row),1,Vector.fill(128)(0.0),Set.empty,Limits(cells=cells))
      require(m.isRight==(cells>=8320))
      println(s"cells|$cells|${m.isRight}")
    }
    require(host eq Universe.universe)
  }
}