package com.cra.figaro.library.decision

import com.cra.figaro.language.{Element, Select, Universe}
import com.cra.figaro.algorithm.factored.VariableElimination
import com.cra.figaro.util.{RandomContext, SamplingRandom}
import scala.util.control.NonFatal

/** Fully observed finite-horizon decisions. See docs/FINITE_HORIZON_MDP.md and MDP-01.
  * Positions in immutable vectors define the stable ordering of states and legal actions.
  */
object FiniteHorizon {
  enum Failure {
    case Invalid(reason: String)
    case Limit(reason: String)
    case Numerical(reason: String)
    case Unsupported(reason: String)
  }
  type Result[A] = Either[Failure, A]
  final case class Edge(to: Int, probability: Double, reward: Double)
  final case class Action(id: String, edges: Vector[Edge])
  final case class Limits(entries: Long = 1000000, cells: Long = 8320, operations: Long = 10000000)
  final case class GraphLimits(paths: Long = 4096, elements: Long = 1, factorCells: Long = 1000000)
  final case class Work(entries: Long, cells: Long, operations: Long)
  final case class Correction(stage: Int, state: Int, action: Option[String], rowSum: Double, maxChange: Double)
  final case class Path(states: Vector[Int], actions: Vector[String], rewards: Vector[Double], total: Double)
  type Policy = Vector[Vector[Option[String]]]
  private final case class Reject(error: Failure) extends scala.util.control.ControlThrowable
  private def checked[A](body: => A): Result[A] =
    try Right(body) catch { case Reject(e) => Left(e) }
  private def valid(b: Boolean, why: => String): Unit = if (!b) throw Reject(Failure.Invalid(why))
  private def limit(b: Boolean, why: => String): Unit = if (!b) throw Reject(Failure.Limit(why))
  private def finite(v: Double): Double = {
    if (!v.isFinite) throw Reject(Failure.Numerical("Nonfinite arithmetic"))
    v
  }
  private def product(x: Double, y: Double): Double = {
    val p = finite(x * y)
    if (p == 0 && x != 0 && y != 0) throw Reject(Failure.Numerical("Positive magnitude underflow"))
    p
  }
  // Neumaier compensation for signed utility sums.
  private def sum(xs: Iterator[Double]): Double = {
    var total = 0.0
    var extra = 0.0
    xs.foreach { x =>
      val next = finite(total + x)
      extra = finite(extra + (if (math.abs(total) >= math.abs(x)) (total - next) + x else (x - next) + total))
      total = next
    }
    finite(total + extra)
  }

  /** Validate immutable tables. The number of stages is rows.size. State ids are 0 until initial.size. */
  def build(initial: Vector[Double], rows: Vector[Vector[Vector[Action]]], discount: Double,
            salvage: Vector[Double], terminal: Set[Int], limits: Limits): Result[Model] = checked {
    valid(initial != null && rows != null && salvage != null && terminal != null && limits != null, "Null input")
    val n = initial.size
    valid(n > 0 && salvage.size == n && discount >= 0 && discount <= 1, "Shape or discount")
    limit(n <= 128 && rows.size <= 64, "State or horizon limit")
    val cells = (rows.size + 1L) * n
    limit(cells <= math.min(limits.cells, 8320L), "Value cells")
    valid(salvage.forall(_.isFinite) && terminal.forall(i => i >= 0 && i < n && salvage(i) == 0), "Salvage or terminal")
    var entries = 0L
    var choices = 0L
    for (stage <- rows) {
      valid(stage != null && stage.size == n, "Stage shape")
      for ((actions, i) <- stage.iterator.zipWithIndex) {
        valid(actions != null && actions.isEmpty == terminal(i), s"Legal actions at state $i")
        limit(actions.size <= 8, "Actions")
        for (a <- actions) {
          valid(a != null && a.id != null && a.id.nonEmpty && a.edges != null && a.edges.nonEmpty, "Action or edges")
          valid(a.edges.size <= n, "Too many successors")
          choices += 1
          entries += a.edges.size
          limit(entries <= math.min(limits.entries, 1000000L), "Transition entries")
        }
      }
    }
    val ops = entries * 9L + choices * 2L + n * 7L
    limit(ops <= math.min(limits.operations, 10000000L) && limits.entries >= 0, "Arithmetic budget")
    val corrections = Vector.newBuilder[Correction]
    def normalize(xs: Vector[Double], t: Int, i: Int, id: Option[String]): Vector[Double] = {
      valid(xs.forall(x => x.isFinite && x >= 0 && x <= 1.0 + 1e-12), s"Probability at $t/$i/$id")
      val z = sum(xs.iterator)
      valid(z > 0 && math.abs(z - 1) <= 1e-12, s"Row mass at $t/$i/$id")
      if (z == 1) xs else {
        val ys = xs.map(_ / z)
        if (xs.indices.exists(j => xs(j) > 0 && ys(j) == 0)) throw Reject(Failure.Numerical("Normalization underflow"))
        corrections += Correction(t,i,id,z,xs.indices.map(j => math.abs(xs(j)-ys(j))).max)
        ys
      }
    }
    val init = normalize(initial,-1,-1,None)
    val canonical = rows.zipWithIndex.map { (stage,t) =>
      stage.zipWithIndex.map { (actions,i) =>
        valid(actions.map(_.id).distinct.size == actions.size, "Duplicate action")
        actions.map { a =>
          valid(a.edges.forall(e => e != null && e.to >= 0 && e.to < n && e.reward.isFinite), "Invalid transition")
          valid(a.edges.map(_.to).distinct.size == a.edges.size, "Duplicate successor")
          val ps = normalize(a.edges.map(_.probability),t,i,Some(a.id))
          Action(a.id, a.edges.zip(ps).collect { case (e,p) if p > 0 => e.copy(probability = p) })
        }
      }
    }
    new Model(init,canonical,discount,salvage,terminal,Work(entries,cells,ops),corrections.result())
  }

  final class Model private[FiniteHorizon] (
    val initial: Vector[Double], val rows: Vector[Vector[Vector[Action]]], val discount: Double,
    val salvage: Vector[Double], val terminal: Set[Int], val work: Work, val corrections: Vector[Correction]) {
    val horizon: Int = rows.size
    private[FiniteHorizon] def score(a: Action, next: Vector[Double]): Double =
      sum(a.edges.iterator.map(e => product(e.probability, finite(e.reward + product(discount,next(e.to))))))
    /** Optimize expected return for every stage and state without using random draws. */
    def solve(): Result[Solution] = compute(None)
    /** Evaluate one complete time-dependent policy including unreachable states. */
    def evaluate(policy: Policy): Result[Solution] = compute(Some(policy))
    private def compute(fixed: Option[Policy]): Result[Solution] = checked {
      fixed.foreach(p => valid(p != null && p.size == horizon && p.forall(r => r != null && r.size == initial.size), "Policy shape"))
      val table = new Array[Vector[Double]](horizon+1)
      val chosen = new Array[Vector[Option[String]]](horizon)
      val gaps = new Array[Vector[Option[Double]]](horizon)
      table(horizon) = salvage
      for (t <- (0 until horizon).reverse) {
        val ids = Vector.newBuilder[Option[String]]
        val margins = Vector.newBuilder[Option[Double]]
        table(t) = rows(t).zipWithIndex.map { (actions,i) =>
          val pick = fixed.map(_(t)(i))
          if (actions.isEmpty) {
            valid(pick.forall(_ == None), "Action after termination")
            ids += None
            margins += None
            0.0
          } else {
            val scores = actions.map(a => score(a,table(t+1)))
            val best = scores.indices.reduceLeft((a,b) => if (scores(b) > scores(a)) b else a)
            val j = pick.fold(best)(name => actions.indexWhere(a => Some(a.id) == name))
            valid(j >= 0, s"Illegal action at $t/$i")
            ids += Some(actions(j).id)
            margins += (if (scores.size < 2) None else Some(finite(scores(best) - scores.patch(best,Nil,1).max)))
            scores(j)
          }
        }
        chosen(t) = ids.result()
        gaps(t) = margins.result()
      }
      val value = sum(initial.indices.iterator.map(i => product(initial(i),table(0)(i))))
      new Solution(this,table.toVector,chosen.toVector,gaps.toVector,value)
    }
  }

  final class Solution private[FiniteHorizon] (val model: Model, val values: Vector[Vector[Double]],
    val policy: Policy, val gaps: Vector[Vector[Option[Double]]], val expected: Double) {
    private def check(t: Int, i: Int): Unit =
      valid(t >= 0 && t <= model.horizon && model.initial.indices.contains(i), "Stage or state")
    /** Returns None at the horizon or after termination. */
    def action(t: Int, i: Int): Result[Option[String]] = checked {
      check(t,i)
      if (t == model.horizon) None else policy(t)(i)
    }
    /** Value to go at a state, including horizon salvage at the horizon. */
    def value(t: Int, i: Int): Result[Double] = checked { check(t,i); values(t)(i) }
    /** Expected value of one legal action followed by this policy. */
    def q(t: Int, i: Int, id: String): Result[Double] = checked {
      check(t,i)
      valid(t < model.horizon, "Horizon")
      val a = model.rows(t)(i).find(_.id == id).getOrElse(throw Reject(Failure.Invalid("Unknown action")))
      model.score(a,values(t+1))
    }
    /** Sample one trajectory using a fresh explicitly seeded Figaro stream. */
    def rollout(seed: Long): Result[Path] = checked {
      val rng = SamplingRandom.seeded(seed)
      def choose[A](xs: Vector[A], p: A => Double): A = {
        val u = rng.nextDouble()
        var k = 0
        var weight = 0.0
        var found = -1
        while (k < xs.size) {
          val w = p(xs(k))
          val top = weight + w
          if (w > 0 && (top == weight || weight >= 1)) throw Reject(Failure.Numerical("Collapsed sampling interval"))
          if (found < 0 && u < top) found = k
          weight = top
          k += 1
        }
        if (found < 0) throw Reject(Failure.Numerical("Sampling interval lost mass"))
        xs(found)
      }
      var state = choose(model.initial.indices.toVector,model.initial(_))
      var path = Path(Vector(state),Vector.empty,Vector.empty,0)
      while (path.actions.size < model.horizon && !model.terminal(state)) {
        val a = selected(path.actions.size,state)
        val e = choose(a.edges, (edge: Edge) => edge.probability)
        path = extend(path,a,e)
        state = e.to
      }
      finish(path)
    }
    private def selected(t: Int, i: Int): Action = model.rows(t)(i).find(a => policy(t)(i).contains(a.id)).get
    private def extend(p: Path, a: Action, e: Edge): Path =
      Path(p.states :+ e.to,p.actions :+ a.id,p.rewards :+ e.reward,0)
    private def finish(p: Path): Path = {
      val g = model.salvage(p.states.last)
      p.copy(total=p.rewards.foldRight(g)((r,v) => finite(r + product(model.discount,v))))
    }

    /** Query the trajectory return with variable elimination over one atomic path element. */
    def graphReturn(limits: GraphLimits, seed: Long): Result[Double] =
      trajectory(limits,seed) { path =>
        val ve = VariableElimination(path)
        try {
          ve.start()
          finite(ve.expectation(path, (p: Path) => p.total))
        } finally if (ve.isActive) ve.kill()
      }

    /** Own one atomic distribution of complete paths during the callback. Never retain its elements. */
    def trajectory[A](limits: GraphLimits, seed: Long)(query: Element[Path] => A): Result[A] = checked {
      valid(limits != null && query != null, "Graph arguments")
      if (model.horizon > 8 || model.initial.size > 8 || model.rows.exists(_.exists(_.size > 3)))
        throw Reject(Failure.Unsupported("Bridge shape"))
      limit(limits.elements >= 1, "Graph elements")
      val bound = math.min(limits.paths,4096L)
      val counts = model.initial.map(p => if (p > 0) 1L else 0L).toArray
      for (t <- model.rows.indices) {
        val next = Array.fill(counts.length)(0L)
        counts.indices.foreach { i =>
          if (model.terminal(i)) next(i) += counts(i)
          else selected(t,i).edges.foreach(e => next(e.to) += counts(i))
        }
        Array.copy(next,0,counts,0,counts.length)
      }
      val count = counts.sum
      limit(count <= bound && count*count <= math.min(1000000L,limits.factorCells), "Paths or factor work")
      val paths = Vector.newBuilder[(Double,Path)]
      def visit(p: Path, w: Double): Unit = {
        val t = p.actions.size
        val i = p.states.last
        if (t == model.horizon || model.terminal(i)) paths += w -> finish(p)
        else {
          val a = selected(t,i)
          a.edges.foreach(e => visit(extend(p,a,e),product(w,e.probability)))
        }
      }
      model.initial.indices.filter(i => model.initial(i)>0).foreach { i =>
        visit(Path(Vector(i),Vector.empty,Vector.empty,0),model.initial(i))
      }
      val all = paths.result()
      limit(all.size == count, "Trajectory accounting")
      val u = new Universe
      try RandomContext.withRandom(SamplingRandom.seeded(seed)) {
        Universe.withUniverse(u) {
          try query(Select(all*)) finally u.clear()
        }
      } catch {
        case NonFatal(e) => throw Reject(Failure.Unsupported("Trajectory query failed: " + e.toString))
      }
    }
  }
}
