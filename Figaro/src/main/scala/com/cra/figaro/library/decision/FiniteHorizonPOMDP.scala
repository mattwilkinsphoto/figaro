package com.cra.figaro.library.decision
import com.cra.figaro.library.decision.FiniteHorizon as M

import java.math.{BigDecimal as D, MathContext, RoundingMode}

/** Exhaustive finite-horizon planning from one known prior with hidden state and reward.
  * See docs/FINITE_HORIZON_POMDP_API.md and POMDP-01 / POMDP-02.
  */
object FiniteHorizonPOMDP {
  enum Failure {
    case Invalid(reason: String)
    case Unsupported(reason: String)
    case Limit(reason: String)
    case Numerical(reason: String)
    case Impossible(stage: Int, action: String, report: String)
  }
  type Result[A] = Either[Failure, A]

  final case class Limits(nodes: Long, cells: Long, visits: Long)
  final case class Work(nodes: Long, cells: Long, visits: Long)
  /** Dense successor-ordered edges and report likelihoods indexed by successor then label. */
  final case class Action(id: String, transitions: Vector[Vector[M.Edge]],
                          labels: Vector[String], likelihoods: Vector[Vector[Double]])
  /** Include every possible next decision keyed by report, with no children at the final decision. */
  final case class Plan(action: String, branches: Map[String, Plan])
  final case class Report(label: String, probability: Double)
  final case class Score(action: String, q: Double)
  final case class ChannelCorrection(stage: Int, action: String, successor: Int,
                                     rowSum: Double, maxChange: Double)
  enum Arithmetic { case ExactIntermediates, Adaptive }

  sealed trait Model {
    def horizon: Int
    def start: Belief
    def diagnostics: Diagnostics
    /** Optimize over all positive histories. The first maximum in menu order wins. */
    def solve(): Result[Solution]
    /** Score one complete plan. Pass None only at horizon zero. */
    def evaluate(policy: Option[Plan]): Result[Solution]
  }
  sealed trait Diagnostics {
    def limits: Limits
    def required: Work
    def construction: M.Work
    def corrections: Vector[M.Correction]
    def channelCorrections: Vector[ChannelCorrection]
    def arithmetic: Arithmetic
    def maxFractionBits: Int
  }
  sealed trait Belief {
    def stage: Int
    def probabilities: Vector[Double]
    /** Forecast a legal action independently of the recommended policy. */
    def predict(action: String): Result[Forecast]
  }
  sealed trait Forecast {
    def predicted: Vector[Double]
    def reports: Vector[Report]
    /** Read the cached posterior or report an impossible or unknown symbol. */
    def observe(report: String): Result[Belief]
    def work: Work
  }
  sealed trait Solution {
    def root: Node
    def expected: Double
    def policy: Option[Plan]
    def work: Work
  }
  sealed trait Node {
    def stage: Int
    def belief: Belief
    def value: Double
    def action: Option[String]
    def comparison: Option[Comparison]
    def reports: Vector[Report]
    /** Read the saved continuation after verifying the actual action. */
    def follow(taken: String, report: String): Result[Node]
  }
  sealed trait Comparison {
    def scores: Vector[Score]
    def runnerUp: Option[Score]
    def nearTie: Boolean
  }

  private final case class Reject(error: Failure) extends scala.util.control.ControlThrowable
  private def checked[A](body: => A): Result[A] =
    try Right(body) catch { case Reject(error) => Left(error) }
  private def valid(ok: Boolean, reason: => String): Unit =
    if (!ok) throw Reject(Failure.Invalid(reason))
  private def numerical(ok: Boolean, reason: String): Unit =
    if (!ok) throw Reject(Failure.Numerical(reason))
  private def limit(resource: String, need: BigInt, maximum: Long): Unit =
    if (need > maximum) throw Reject(Failure.Limit(s"$resource requires $need, limit $maximum"))

  private final class Info(val limits: Limits, val required: Work, m: M.Model,
                           val channelCorrections: Vector[ChannelCorrection],
                           val maxFractionBits: Int) extends Diagnostics {
    val construction = m.work
    val corrections = m.corrections
    val arithmetic =
      Arithmetic.Adaptive
  }

  // Include impossible histories in the bound. Inspect dimensions before allocating
  // a transposed table or examining the contents of potentially oversized rows.
  private def preflight(n: Int, stages: Vector[Vector[Action]], limits: Limits): Work = {
    valid(n > 0, "Empty state space")
    valid(limits.nodes >= 0 && limits.cells >= 0 && limits.visits >= 0, "Negative budget")
    limit("states", n, 8)
    limit("stages", stages.size, 6)
    var level = BigInt(1)
    var count = level
    var visits = BigInt(0)
    stages.foreach { menu =>
      valid(menu != null && menu.nonEmpty, "Missing menu")
      limit("actions", menu.size, 4)
      var width = 0
      menu.foreach { a =>
        valid(a != null && a.id != null && a.id.nonEmpty, "Missing action ID")
        valid(a.labels != null && a.labels.nonEmpty, "Empty report alphabet")
        val k = a.labels.size
        limit("reports", k, 4)
        valid(a.labels.forall(s => s != null && s.nonEmpty) && a.labels.distinct.size == k,
          "Empty or duplicate report label")
        valid(a.transitions != null && a.transitions.size == n &&
          a.transitions.forall(row => row != null && row.size == n), "Dense transitions required")
        valid(a.likelihoods != null && a.likelihoods.size == n &&
          a.likelihoods.forall(row => row != null && row.size == k), "Report table shape")
        visits += (level + 1) * (n*n + n*k)
        width += k
      }
      level *= width
      count += level
    }
    limit("nodes", count, math.min(limits.nodes, 50000L))
    limit("cells", count*n, math.min(limits.cells, 400000L))
    limit("visits", visits, math.min(limits.visits, 5000000L))
    Work(count.toLong, (count*n).toLong, visits.toLong)
  }

  private final case class Channel(labels: Vector[String], rows: Vector[Vector[Double]])

  /** Validate all rows, including unreachable successors. Limits cover a full solve
    * even if the caller only intends to forecast or evaluate a single plan.
    */
  def build(initial: Vector[Double], stages: Vector[Vector[Action]], discount: Double,
            salvage: Vector[Double], limits: Limits): Result[Model] = checked {
    valid(initial != null && stages != null && salvage != null && limits != null, "Null input")
    val n = initial.size
    val required = preflight(n, stages, limits)
    valid(salvage.size == n, "Salvage shape")
    // Rearrange references to rows only. DEC-01 owns edge validation and normalization.
    val rows = stages.map(menu => Vector.tabulate(n)(i => menu.map(a => M.Action(a.id, a.transitions(i)))))
    val m = M.build(initial, rows, discount, salvage, Set.empty, M.Limits()).fold({
      case M.Failure.Invalid(s) => throw Reject(Failure.Invalid(s))
      case M.Failure.Numerical(s) => throw Reject(Failure.Numerical(s))
      case M.Failure.Limit(s) => throw Reject(Failure.Limit(s))
      case M.Failure.Unsupported(s) => throw Reject(Failure.Unsupported(s))
    }, identity)
    var visits = 0L
    var bits = 0
    def support(raw: Double, canonical: Double): Unit = {
      numerical((raw > 0) == (canonical > 0), "Normalization changed support")
      bits = math.max(bits, width(canonical))
    }
    initial.indices.foreach(i => support(initial(i), m.initial(i)))
    val changes = Vector.newBuilder[ChannelCorrection]
    val channels = stages.zipWithIndex.map { (menu,t) =>
      menu.zipWithIndex.map { (action,a) =>
        action.transitions.zipWithIndex.foreach { (row,i) =>
          val saved = m.rows(t)(i)(a).edges.iterator.buffered
          row.indices.foreach { j =>
            visits += 1
            val edge = row(j)
            valid(edge.to == j, s"Successor out of order at $t/${action.id}/$i/$j")
            val p = if (saved.hasNext && saved.head.to == j) saved.next().probability else 0.0
            support(edge.probability, p)
          }
          numerical(!saved.hasNext, "Unmatched canonical successor")
        }
        val likelihoods = action.likelihoods.zipWithIndex.map { (row,j) =>
          var sum = 0.0
          var residual = 0.0
          val buffer = row.map { x =>
            visits += 1
            valid(x.isFinite && x >= 0 && x <= 1 + 1e-12, "Invalid report probability")
            val next = sum + x
            residual += (if (sum >= x) (sum-next)+x else (x-next)+sum)
            sum = next
            x
          }
          val total = sum + residual
          valid((total-1).abs <= 1e-12, s"Report mass at $t/${action.id}/$j")
          var diff = 0.0
          val normalized = buffer.map { x =>
            val p = x / total
            support(x,p)
            diff = math.max(diff, (x-p).abs)
            p
          }
          if (total != 1) changes += ChannelCorrection(t,action.id,j,total,diff)
          normalized
        }
        Channel(action.labels,likelihoods)
      }
    }
    new Planner(m, channels, new Info(limits, required, m, changes.result(), bits), visits)
  }

  // Exponent of the denominator after reduction of a finite nonnegative dyadic.
  private def width(p: Double): Int = {
    if (p == 0.0) return 0
    val bits = java.lang.Double.doubleToRawLongBits(p)
    val e = (bits >>> 52).toInt
    val fraction = bits & ((1L << 52) - 1L)
    val significand = if (e == 0) fraction else fraction | (1L << 52)
    math.max(0,1075 - math.max(1,e) - java.lang.Long.numberOfTrailingZeros(significand))
  }

  // A narrow value certifies an exact binary64 intermediate. Escalate on any
  // uncertain residual and keep all subsequent operations on that value wide.
  private final class ArithmeticOps {
    final class X private[ArithmeticOps] (val value: Double, val wide: D) {
      // Cache exact conversions per immutable operand. Never use rounded text.
      private lazy val converted = new D(value)
      def decimal: D = if (wide == null) converted else wide
      // One exact threshold per denominator, computed only if needed.
      lazy val supportFloor: D = decimal.multiply(halfMin)
      def signum: Int = if (wide != null) wide.signum else if (value == 0) 0 else if (value < 0) -1 else 1

      def add(y: X): X = {
        if (wide == null && y.wide == null) {
          val s = value+y.value
          if (s.isFinite) {
            val z = s-value
            if ((value-(s-z))+(y.value-z) == 0) {
              return scalar(s)
            }
          }
        }
        expand(decimal.add(y.decimal))
      }

      def multiply(y: X): X = {
        if (wide == null && y.wide == null) {
          val p = value*y.value
          // At or above this conservative cutoff both operands' product
          // lattice and p are multiples of the smallest positive double.
          if (value == 0 || y.value == 0 ||
              (p.isFinite && p.abs >= cutoff && Math.fma(value,y.value,-p) == 0)) {
            return scalar(p)
          }
        }
        expand(decimal.multiply(y.decimal))
      }
    }

    private val cutoff = Math.scalb(1.0,-968)
    private val halfMin = new D(java.lang.Double.MIN_VALUE).divide(new D(2))
    private val precision = new MathContext(40,RoundingMode.HALF_EVEN)
    def scalar(x: Double): X = new X(x,null)
    private def expand(x: D): X = {
      new X(0,x)
    }
    val zero = scalar(0)
    val one = scalar(1)

    def supported(x: X,den: X): Unit = {
      if (x.wide == null && den.wide == null && den.value <= 1.0) return
      numerical(x.signum == 0 || x.decimal.abs.compareTo(den.supportFloor)>0, "nonzero product lost")
    }

    def rounded(x: X,den: X): Double = {
      if (x.wide == null && den.wide == null) {
        val result = if (x.value == 0) 0.0 else x.value/den.value
        numerical(result.isFinite, "nonfinite arithmetic")
        numerical(result != 0 || x.value == 0, "nonzero product lost")
        result
      } else {
        exactRatio(x.decimal,den.decimal)
      }
    }
    // Check the midpoint of the nearest interval in exact arithmetic to avoid
    // double rounding if the finite-precision quotient happened to straddle it.
    private def exactRatio(x: D,den: D): Double = {
      if (x.signum == 0) return 0.0
      val v = x.divide(den,precision).doubleValue
      numerical(v.isFinite, "nonfinite arithmetic")
      numerical(v != 0, "nonzero product lost")
      val delta = x.subtract(new D(v).multiply(den))
      if (delta.signum == 0) return v
      val neighbor = if (delta.signum > 0) Math.nextUp(v) else Math.nextDown(v)
      val step = if (neighbor.isFinite) new D(neighbor).subtract(new D(v)).abs else new D(Math.ulp(v))
      val position = delta.abs.add(delta.abs).compareTo(step.multiply(den))
      val odd = (java.lang.Double.doubleToRawLongBits(v) & 1L) != 0L
      val result = if (position > 0 || (position == 0 && odd)) neighbor else v
      numerical(result.isFinite && result != 0, "nonrepresentable ratio")
      result
    }
  }

  private def lookup[A](t: Int, id: String, reports: Vector[Report], next: Map[String,A],
                        label: String): Result[A] =
    if (!reports.exists(_.label == label)) Left(Failure.Invalid("Unknown report"))
    else next.get(label).toRight(Failure.Impossible(t,id,label))

  private final class Branch(val belief: Belief, val value: Double, val action: Option[String],
                             val comparison: Option[Comparison], val reports: Vector[Report],
                             children: Map[String,Branch]) extends Node {
    val stage = belief.stage
    def follow(taken: String, report: String): Result[Node] =
      if (!action.contains(taken)) Left(Failure.Invalid("No matching prescribed action"))
      else lookup(stage, taken, reports, children, report)

    def plan: Option[Plan] = action.map { id =>
      Plan(id, children.flatMap { (label,child) => child.plan.map(label -> _) })
    }
  }

  private final class Answer(val root: Branch, val work: Work) extends Solution {
    val expected = root.value
    val policy = root.plan
  }

  private final class Ranking(val scores: Vector[Score], winner: Int) extends Comparison {
    val runnerUp = scores.indices.filter(_ != winner).map(scores).reduceLeftOption {
      (x,y) => if (y.q > x.q) y else x
    }
    val nearTie = runnerUp.exists { second =>
      val first = scores(winner).q
      val threshold = 2e-10 * (1 + math.max(first.abs, second.q.abs))
      // Opposite signs can overflow on subtraction. Reject a large gap first.
      if (first > 0 && second.q < 0 && first > threshold) false
      else first - second.q <= threshold
    }
  }

  private final class Planner(m: M.Model, channels: Vector[Vector[Channel]],
                              val diagnostics: Diagnostics, validation: Long) extends Model {
    private val mathOps = new ArithmeticOps
    import mathOps.*
    private val n = m.initial.size
    private val gamma = scalar(m.discount)
    val horizon = m.horizon

    // A belief is tied to one model and one history. Never feed its rounded
    // public probabilities back into prediction or continuation values.
    private final class History(val stage: Int, val weights: Vector[X], val den: X) extends Belief {
      val probabilities = weights.map(x => rounded(x,den))
      def predict(action: String): Result[Forecast] = checked {
        val a = index(stage,action)
        val step = expandAction(this,a,scoreReward = false)
        val count = 1L + step.next.size
        val cost = work(count,step.visits)
        new Forecast {
          val predicted = step.predicted
          val reports = step.reports
          val work = cost
          def observe(report: String): Result[Belief] = lookup(stage,action,reports,step.next,report)
        }
      }
    }

    private val first = new History(0, m.initial.map(scalar), one)
    val start: Belief = first
    private def index(t: Int, id: String): Int = {
      valid(t < horizon, "Action after horizon")
      val a = m.rows(t).head.indexWhere(_.id == id)
      valid(a >= 0, s"Unknown action at stage $t")
      a
    }

    private def work(nodes: Long, visits: Long): Work = {
      val bound = diagnostics.required
      limit("nodes", nodes, bound.nodes)
      limit("cells", nodes*n, bound.cells)
      limit("visits", visits, bound.visits)
      Work(nodes, nodes*n, visits)
    }

    private final class Step(val predicted: Vector[Double], val reports: Vector[Report],
                             val next: Map[String,History], val reward: X, val visits: Long)

    // One predictive kernel for forecasts, fixed policies and optimization.
    // Rewards are hidden and do not enter a forecast.
    private def expandAction(b: History, a: Int, scoreReward: Boolean): Step = {
      val t = b.stage
      val pred = Array.fill(n)(zero)
      var reward = zero
      var visits = 0L
      for (i <- b.weights.indices; edge <- m.rows(t)(i)(a).edges) {
        visits += 1
        val path = b.weights(i).multiply(scalar(edge.probability))
        supported(path,b.den)
        pred(edge.to) = pred(edge.to).add(path)
        if (scoreReward) {
          val term = path.multiply(scalar(edge.reward))
          supported(term,b.den)
          reward = reward.add(term)
        }
      }
      val channel = channels(t)(a)
      val recovered = Array.fill(n)(0.0)
      val next = Map.newBuilder[String,History]
      val reports = channel.labels.zipWithIndex.map { (label,o) =>
        val joint = Vector.tabulate(n) { j =>
          visits += 1
          val v = pred(j).multiply(scalar(channel.rows(j)(o)))
          supported(v,b.den)
          v
        }
        val mass = joint.foldLeft(zero)((x,y) => x.add(y))
        if (mass.signum == 0) Report(label,0)
        else {
          val q = rounded(mass,b.den)
          val child = new History(t+1,joint,mass)
          val posterior = child.probabilities
          numerical((posterior.sum-1).abs <= 1e-12, "Posterior mass")
          posterior.indices.foreach { j =>
            val contribution = q * posterior(j)
            numerical(contribution > 0 || posterior(j) == 0, "Lost weighted posterior")
            recovered(j) += contribution
          }
          next += label -> child
          Report(label,q)
        }
      }
      val predicted = pred.iterator.map(x => rounded(x,b.den)).toVector
      numerical((reports.map(_.probability).sum-1).abs <= 1e-12 &&
        predicted.indices.forall(j => (recovered(j)-predicted(j)).abs <= 1e-12), "Report accounting")
      new Step(predicted,reports,next.result(),reward,visits)
    }

    def solve(): Result[Solution] = checked { search(None) }
    def evaluate(policy: Option[Plan]): Result[Solution] = checked {
      valid(policy != null && policy.isDefined == (horizon > 0), "Policy and horizon disagree")
      search(Some(policy))
    }

    private def search(fixed: Option[Option[Plan]]): Solution = {
      var visits = validation
      var nodes = 0L

      // The second result is the selected policy's exact mass-weighted return.
      // Compare displayed Qs strictly in menu order, carrying no rounded payoff upward.
      def visit(b: History, plan: Option[Plan]): (Branch,X) = {
        nodes += 1
        val t = b.stage
        if (t == horizon) {
          val v = b.weights.indices.foldLeft(zero) { (s,i) =>
            val term = b.weights(i).multiply(scalar(m.salvage(i)))
            supported(term,b.den)
            s.add(term)
          }
          return (new Branch(b,rounded(v,b.den),None,None,Vector.empty,Map.empty),v)
        }
        val actions = plan match {
          case Some(p) =>
            valid(p != null && p.branches != null, "Missing policy data")
            Vector(index(t,p.action))
          case None =>
            valid(fixed.isEmpty, "Missing policy action")
            channels(t).indices.toVector
        }
        val alternatives = actions.map { a =>
          val id = m.rows(t).head(a).id
          val step = expandAction(b,a,scoreReward = true)
          visits += step.visits
          plan.foreach { p =>
            val required = if (t+1 == horizon) Set.empty[String] else step.next.keySet
            valid(p.branches.size == required.size && p.branches.keysIterator.forall(required.contains),
              s"Unexpected or missing policy branches at $t/$id")
          }
          var future = zero
          val children = Map.newBuilder[String,Branch]
          step.reports.foreach { report =>
            val label = report.label
            step.next.get(label).foreach { child =>
              val (node,weighted) = visit(child,plan.flatMap(_.branches.get(label)))
              supported(weighted,b.den)
              future = future.add(weighted)
              children += label -> node
            }
          }
          val delayed = gamma.multiply(future)
          supported(delayed,b.den)
          val total = step.reward.add(delayed)
          (Score(id,rounded(total,b.den)),total,step.reports,children.result())
        }
        val scores = alternatives.map(_._1)
        val best = scores.indices.reduceLeft((i,j) => if (scores(j).q > scores(i).q) j else i)
        val (winner,total,reports,children) = alternatives(best)
        val ranking = if (fixed.isDefined) None else Some(new Ranking(scores,best))
        (new Branch(b,winner.q,Some(winner.action),ranking,reports,children),total)
      }
      val (root,_) = visit(first,fixed.flatten)
      new Answer(root,work(nodes,visits))
    }
  }
}
