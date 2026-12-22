package com.cra.figaro.test.modernization

import com.cra.figaro.library.decision.FiniteHorizon as M

/** DEC-03 research adapter. Outside all library and publication source sets. */
object BeliefProbe {
  type Row = Vector[Double]
  type Channel = Vector[Row]
  type Menu = Vector[M.Action]
  final case class Tables(b: Row, stages: Vector[Vector[Menu]], z: Vector[Vector[Channel]],
                          discount: Double, salvage: Row, early: Set[Int] = Set.empty,
                          reportsReward: Boolean = false)
  final case class Budget(nodes: Long, cells: Long, visits: Long)
  val ceiling = Budget(50000,400000,5000000)
  enum Kind { case Invalid, Unsupported, Impossible, Numerical, Limit }
  import Kind.*
  final case class Refusal(kind: Kind, reason: String) extends RuntimeException(reason)
  private def guard(test: Boolean, kind: Kind, why: String): Unit =
    if (!test) throw Refusal(kind,why)

  private def finite(v: Double): Double = {
    guard(v.isFinite,Numerical,"nonfinite arithmetic")
    v
  }
  private def mul(x: Double,y: Double): Double = {
    val v = finite(x*y)
    guard(v != 0 || x == 0 || y == 0,Numerical,"nonzero product lost")
    v
  }
  private def ratio(x: Double,y: Double): Double = {
    val v = finite(x/y)
    guard(x == 0 || v > 0,Numerical,"lost positive support")
    v
  }
  private final class Sum {
    private var hi = 0.0
    private var lo = 0.0
    def add(x: Double): Unit = {
      val y = finite(hi+x)
      lo = finite(lo + (if (hi.abs >= x.abs) (hi-y)+x else (x-y)+hi))
      hi = y
    }
    def result: Double = finite(hi+lo)
  }
  private def sum(xs: IterableOnce[Double]): Double = {
    val s = new Sum
    xs.iterator.foreach(s.add)
    s.result
  }

  // Shape-only preflight before DEC-01 construction. BigInt avoids capacity wraparound.
  private def estimate(raw: Tables, limit: Budget): Budget = {
    guard(raw.early.isEmpty && !raw.reportsReward,Unsupported,"early termination or reward feedback")
    val n = raw.b.size
    guard(n > 0 && raw.stages.size == raw.z.size && raw.salvage.size == n,Invalid,"shape")
    guard(n <= 8 && raw.stages.size <= 6,Limit,"states or horizon")
    var level = BigInt(1)
    var count = level
    var visits = BigInt(0)
    for ((stage,t) <- raw.stages.zipWithIndex) {
      guard(stage.size == n && stage.head.nonEmpty,Invalid,"empty or malformed menu")
      val menu = stage.head
      guard(menu.size <= 4,Limit,"action count")
      guard(raw.z(t).size == menu.size,Invalid,"channels")
      stage.foreach { row =>
        guard(row.size <= 4,Limit,"action count")
        guard(row.nonEmpty && row.map(_.id).distinct.size == row.size,Invalid,"empty or duplicate")
        guard(row.map(_.id) == menu.map(_.id),Unsupported,"state-dependent menu")
        guard(row.forall(_.edges.size == n),Invalid,"dense rows required")
      }
      var width = 0
      raw.z(t).foreach { channel =>
        guard(channel.size == n && channel.head.nonEmpty,Invalid,"channel rows")
        val m = channel.head.size
        guard(m <= 4,Limit,"report count")
        guard(channel.forall(_.size == m),Invalid,"report alphabet")
        width += m
        visits += (1+level)*(n*n+n*m)
      }
      level *= width
      count += level
    }
    guard(count <= math.min(limit.nodes,ceiling.nodes) &&
      count*n <= math.min(limit.cells,ceiling.cells) &&
      visits <= math.min(limit.visits,ceiling.visits),Limit,"preflight work")
    Budget(count.toLong,(count*n).toLong,visits.toLong)
  }

  final case class Change(t: Int,a: Int,j: Int,total: Double,maxChange: Double)
  final class Prepared private[BeliefProbe] (val m: M.Model, val signals: Vector[Vector[Channel]],
      val bound: Budget, val validation: Long, val changes: Vector[Change], val buildNs: Long)

  def prepare(raw: Tables,limit: Budget): Prepared = {
    val bound = estimate(raw,limit)
    val start = System.nanoTime()
    val m = M.build(raw.b,raw.stages,raw.discount,raw.salvage,Set.empty,M.Limits()).fold(
      e => throw Refusal(e match {
        case M.Failure.Invalid(_) => Invalid
        case M.Failure.Limit(_) => Limit
        case M.Failure.Numerical(_) => Numerical
        case M.Failure.Unsupported(_) => Unsupported
      },e.toString),identity)
    val elapsed = System.nanoTime()-start
    // DEC-01 input construction has its own Work counters. The adapter's single
    // validation pass compares the dense input to the sparse canonical rows.
    var visits = 0L
    def support(x: Double,y: Double): Unit =
      guard((x > 0) == (y > 0),Numerical,"normalization changed support")
    raw.b.indices.foreach(i => support(raw.b(i),m.initial(i)))
    for ((stage,t) <- raw.stages.zipWithIndex; (menu,i) <- stage.zipWithIndex;
         (act,a) <- menu.zipWithIndex) {
      val saved = m.rows(t)(i)(a).edges.iterator.buffered
      act.edges.foreach { e =>
        visits += 1
        val p = if (saved.hasNext && saved.head.to == e.to) saved.next().probability else 0.0
        support(e.probability,p)
      }
      guard(!saved.hasNext,Numerical,"extra successor")
    }
    val changed = Vector.newBuilder[Change]
    val z = raw.z.zipWithIndex.map { (stage,t) =>
      stage.zipWithIndex.map { (channel,a) =>
        channel.zipWithIndex.map { (row,j) =>
          val total = new Sum
          val buffer = row.map { x =>
            guard(x.isFinite && x >= 0 && x <= 1+1e-12,Invalid,"report probability")
            visits += 1
            total.add(x)
            x
          }
          val v = total.result
          guard((v-1).abs <= 1e-12,Invalid,"report mass")
          var diff = 0.0
          val normalized = buffer.map { x =>
            val p = ratio(x,v)
            diff = math.max(diff,(x-p).abs)
            p
          }
          if (v != 1) changed += Change(t,a,j,v,diff)
          normalized
        }
      }
    }
    new Prepared(m,z,bound,visits,changed.result(),elapsed)
  }

  final case class Branch(mass: Double, next: Option[Node])
  final case class Score(action: Int,q: Double,reports: Vector[Branch]) {
    def follow(y: Int): Node = {
      guard(reports.indices.contains(y),Invalid,"unknown report")
      reports(y).next.getOrElse(throw Refusal(Impossible,"no generating path"))
    }
  }
  final case class Node(b: Row,value: Double,choices: Vector[Score],best: Option[Score]) {
    def policy: Option[Plan] = best.map { a =>
      Plan(a.action,a.reports.zipWithIndex.flatMap { (r,o) =>
        r.next.flatMap(_.policy).map(p => o -> p)
      }.toMap)
    }
  }
  // Only decision children are keys. A leaf needs no action.
  final case class Plan(a: Int,children: Map[Int,Plan])
  final case class Run(root: Node,actual: Budget)
  def optimize(p: Prepared): Run = search(p,None)
  def evaluate(p: Prepared,policy: Option[Plan]): Run = search(p,Some(policy))

  private def search(p: Prepared, fixed: Option[Option[Plan]]): Run = {
    val m = p.m
    val n = m.initial.size
    var visits = p.validation
    var nodes = 0L
    def visit(t: Int,b: Row,plan: Option[Plan]): Node = {
      nodes += 1
      if (t == m.horizon) {
        guard(plan.isEmpty,Invalid,"action after horizon")
        val v = sum(b.indices.iterator.map(i => mul(b(i),m.salvage(i))))
        return Node(b,v,Vector.empty,None)
      }
      val allowed = p.signals(t).indices
      guard(fixed.isEmpty || plan.exists(k => allowed.contains(k.a)),Invalid,"missing or unknown action")
      val actions = plan.map(q => Vector(q.a)).getOrElse(allowed.toVector)
      val scores = actions.map { a =>
        val pred = Array.fill(n)(new Sum)
        val reward = new Sum
        for (i <- b.indices; edge <- m.rows(t)(i)(a).edges) {
          visits += 1
          val path = mul(b(i),edge.probability)
          pred(edge.to).add(path)
          reward.add(mul(path,edge.reward))
        }
        val signal = p.signals(t)(a)
        val prediction = pred.map(_.result)
        val future = new Sum
        val recovered = Array.fill(n)(new Sum)
        val rs = signal.head.indices.toVector.map { o =>
          val joint = b.indices.toVector.map { j =>
            visits += 1
            mul(prediction(j),signal(j)(o))
          }
          val q = sum(joint)
          if (q == 0) Branch(0,None)
          else {
            val post = joint.map(x => ratio(x,q))
            guard((sum(post)-1).abs <= 1e-12,Numerical,"posterior mass")
            post.indices.foreach(j => recovered(j).add(mul(q,post(j))))
            val next = visit(t+1,post,plan.flatMap(_.children.get(o)))
            future.add(mul(q,next.value))
            Branch(q,Some(next))
          }
        }
        guard((sum(rs.iterator.map(_.mass))-1).abs <= 1e-12 &&
          b.indices.forall(j => (recovered(j).result-prediction(j)).abs <= 1e-12),Numerical,"report accounting")
        plan.foreach { f =>
          val needed = rs.indices.filter(o => rs(o).mass > 0 && t+1 < m.horizon).toSet
          guard(f.children.keySet == needed,Invalid,"unexpected policy branches")
        }
        Score(a,finite(reward.result+mul(m.discount,future.result)),rs)
      }
      val winner = scores.reduceLeft((x,y) => if (y.q > x.q) y else x)
      Node(b,winner.q,scores,Some(winner))
    }
    val root = visit(0,m.initial,fixed.flatten)
    guard(nodes <= p.bound.nodes && nodes*n <= p.bound.cells && visits <= p.bound.visits,Limit,"work overrun")
    Run(root,Budget(nodes,nodes*n,visits))
  }
}
