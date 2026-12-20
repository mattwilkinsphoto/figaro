package com.cra.figaro.test.modernization
import com.cra.figaro.language.*
import com.cra.figaro.library.decision.Decision
import com.cra.figaro.algorithm.decision.*
import com.cra.figaro.algorithm.factored.VariableElimination
import com.cra.figaro.util.{RandomContext,SamplingRandom}

object DecisionQualification {
  def main(args: Array[String]): Unit = {
    val original = Universe.universe
    val external = SamplingRandom.seeded(99)
    val expected = SamplingRandom.seeded(99)
    RandomContext.withRandom(external) {
      for (seed <- 1 to 2) {
        val u = new Universe
        RandomContext.withRandom(SamplingRandom.seeded(seed)) {
          Universe.withUniverse(u) {
            try {
              val current = Select(0.5 -> 0, 0.5 -> 1)
              val now = Decision(current, List(0,1))
              val reward = Apply(current,now,(s:Int,a:Int) => if(s==0) { if(a==0) 2.0 else 0.0 } else if(a==0) 5.0 else 1.0)
              val next = Apply(current,now,(s:Int,a:Int) => math.max(s,a))
              val later = Decision(next,List(0,1))
              val reward2 = Apply(next,later,(s:Int,a:Int) => if(s==0) { if(a==0) 2.0 else 0.0 } else if(a==0) 5.0 else 1.0)
              val m = MultiDecisionVariableElimination(List(reward,reward2),now,later)
              m.start()
              try {
                val actions = List(now.getPolicy(0).value,now.getPolicy(1).value,later.getPolicy(0).value,later.getPolicy(1).value)
                println(s"invest $actions")
                require(actions==List(1,0,0,0))
                val ve = VariableElimination(reward,reward2)
                ve.start()
                try {
                  val v=ve.expectation(reward,identity[Double])+ve.expectation(reward2,identity[Double])
                  println(s"uniform initial expected $v")
                  require(math.abs(v-7.5)<1e-10)
                } finally ve.kill()
              } finally m.kill()
              val a = Decision(List(0,1))
              val future = Select(.5 -> 0,.5 -> 1)
              val pay = Apply(a,future,(i:Int,j:Int)=>if(i==j) 1.0 else 0.0)
              val d = DecisionVariableElimination(List(pay),a)
              d.start()
              try {
                for(i <- 0 to 1) require(math.abs(d.getUtility(0,i).norm - .5)<1e-10)
                println("Without future information 0.5, revealed-outcome oracle 1")
              } finally d.kill()
              val b = Decision(List(0,1))
              val neg = Apply(b,(i:Int)=>if(i==0) -5.0 else -2.0)
              val alg=DecisionVariableElimination(List(neg),b)
              alg.start()
              try {
                alg.setPolicy(b)
                require(b.getPolicy(0).value==1)
                b.setPolicy((_:Int)=>Constant(0))
                require(b.getPolicy(0).value==0)
                alg.setPolicy(b)
                require(b.getPolicy(0).value==1)
              } finally alg.kill()
            } finally u.clear()
          }
        }
        require(u.activeElements.isEmpty && (Universe.universe eq original))
      }
      require(external.nextLong()==expected.nextLong())
    }
    println("manual decisions, policy reset, RNG and universe isolation passed")
  }
}