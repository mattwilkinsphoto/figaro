package com.cra.figaro.test.modernization

import java.math.{BigDecimal as D, MathContext, RoundingMode}
import BeliefProbe.{optimize as _, evaluate as _, *}
import Kind.*

/** Test-only search over the original, validated DEC-01 adapter.
  * Carry unnormalized joint masses and weighted returns. All internal products,
  * sums and pre-rounding differences use exact values of canonical binary64 inputs.
  */
object MassSearch {
  private val zero = D.ZERO
  private val one = D.ONE
  private val precision = new MathContext(40,RoundingMode.HALF_EVEN)
  private val halfMin = new D(java.lang.Double.MIN_VALUE).divide(new D(2))
  private def requireThat(ok: Boolean,kind: Kind,reason: String): Unit =
    if (!ok) throw Refusal(kind,reason)

  // An absolute history can be minuscule even when every conditional step
  // is representable. Apply the original zero-product guard at the local scale.
  private def supported(x: D,cut: D): Unit =
    requireThat(x.signum == 0 || x.abs.compareTo(cut)>0,Numerical,"nonzero product lost")

  // Check the midpoint of the nearest interval in exact arithmetic to avoid
  // double rounding if the finite-precision quotient happened to straddle it.
  private def rounded(x: D,den: D): Double = {
    if (x.signum == 0) return 0.0
    val v = x.divide(den,precision).doubleValue
    requireThat(v.isFinite,Numerical,"nonfinite arithmetic")
    requireThat(v != 0,Numerical,"nonzero product lost")
    val delta = x.subtract(new D(v).multiply(den))
    if (delta.signum == 0) return v
    val neighbor = if (delta.signum > 0) Math.nextUp(v) else Math.nextDown(v)
    val step = if (neighbor.isFinite) new D(neighbor).subtract(new D(v)).abs else new D(Math.ulp(v))
    val position = delta.abs.add(delta.abs).compareTo(step.multiply(den))
    val odd = (java.lang.Double.doubleToRawLongBits(v) & 1L) != 0L
    val result = if (position > 0 || (position == 0 && odd)) neighbor else v
    requireThat(result.isFinite && result != 0,Numerical,"nonrepresentable ratio")
    result
  }

  def optimize(p: Prepared): Run = solve(p,None)
  def evaluate(p: Prepared,policy: Option[Plan]): Run = solve(p,Some(policy))

  private def solve(p: Prepared,fixed: Option[Option[Plan]]): Run = {
    val m = p.m
    val gamma = new D(m.discount)
    val n = m.initial.size
    var visits = p.validation
    var nodes = 0L
    // The multiplier of this node's local value is den. At the root it is 1,
    // keeping the validated initial probabilities as supplied by DEC-01.
    def visit(t: Int,weights: Vector[D],den: D,plan: Option[Plan]): (Node,D) = {
      nodes += 1
      val b = weights.map(x => rounded(x,den))
      val cut = den.multiply(halfMin)
      if (t == m.horizon) {
        requireThat(plan.isEmpty,Invalid,"action after horizon")
        val v = weights.indices.foldLeft(zero) { (s,i) =>
          val term = weights(i).multiply(new D(m.salvage(i)))
          supported(term,cut)
          s.add(term)
        }
        return (Node(b,rounded(v,den),Vector.empty,None),v)
      }
      val allowed = p.signals(t).indices
      requireThat(fixed.isEmpty || plan.exists(k => allowed.contains(k.a)),Invalid,"missing or unknown action")
      val actions = plan.map(k => Vector(k.a)).getOrElse(allowed.toVector)
      val scores = actions.map { a =>
        val pred = Array.fill(n)(zero)
        var reward = zero
        for (i <- weights.indices; edge <- m.rows(t)(i)(a).edges) {
          visits += 1
          val path = weights(i).multiply(new D(edge.probability))
          supported(path,cut)
          pred(edge.to) = pred(edge.to).add(path)
          val term = path.multiply(new D(edge.reward))
          supported(term,cut)
          reward = reward.add(term)
        }
        val signal = p.signals(t)(a)
        var future = zero
        val recovered = Array.fill(n)(0.0)
        val reports = signal.head.indices.toVector.map { o =>
          val joint = weights.indices.toVector.map { j =>
            visits += 1
            val v = pred(j).multiply(new D(signal(j)(o)))
            supported(v,cut)
            v
          }
          val mass = joint.foldLeft(zero)((x,y) => x.add(y))
          if (mass.signum == 0) Branch(0,None)
          else {
            val q = rounded(mass,den)
            val (child,weighted) = visit(t+1,joint,mass,plan.flatMap(_.children.get(o)))
            requireThat((child.b.sum-1).abs<=1e-12,Numerical,"posterior mass")
            child.b.indices.foreach { j =>
              val contribution = q*child.b(j)
              requireThat(contribution>0 || child.b(j)==0,Numerical,"lost weighted posterior")
              recovered(j) += contribution
            }
            supported(weighted,cut)
            future = future.add(weighted)
            Branch(q,Some(child))
          }
        }
        requireThat((reports.map(_.mass).sum-1).abs<=1e-12 &&
          pred.indices.forall(j => (recovered(j)-rounded(pred(j),den)).abs<=1e-12),
          Numerical,"report accounting")
        plan.foreach { f =>
          val needed = reports.indices.filter(o => reports(o).mass>0 && t+1<m.horizon).toSet
          requireThat(f.children.keySet==needed,Invalid,"unexpected policy branches")
        }
        val delayed = gamma.multiply(future)
        supported(delayed,cut)
        val total = reward.add(delayed)
        (Score(a,rounded(total,den),reports),total)
      }
      // First maximizer on the declared binary64 output scale. Carry that
      // actual policy's exact payoff upward, never its rounded display value.
      val winner = scores.reduceLeft((x,y) => if (y._1.q>x._1.q) y else x)
      (Node(b,winner._1.q,scores.map(_._1),Some(winner._1)),winner._2)
    }
    val (root,_) = visit(0,m.initial.map(v => new D(v)),one,fixed.flatten)
    requireThat(nodes<=p.bound.nodes && nodes*n<=p.bound.cells && visits<=p.bound.visits,Limit,"work overrun")
    Run(root,Budget(nodes,nodes*n,visits))
  }
}
