package com.cra.figaro.library.decision

import com.cra.figaro.library.decision.{FiniteHorizonPOMDP as P}
import scala.util.control.NoStackTrace

/** Optional paired, finite-horizon comparisons. All scenarios use the same utility
  * unit and exactly the same nominal response plans. No actions are executed.
  * See docs/VALUE_OF_INFORMATION.md for the bounded input contract and worked examples.
  */
object ValueOfInformation {
  final case class Problem(initial: Vector[Double], stages: Vector[Vector[P.Action]],
                           discount: Double, salvage: Vector[Double])
  final case class Channel(name: String, labels: Vector[String], likelihoods: Vector[Vector[Double]])
  enum Scope {
    case NominalOnly
    case Against(channels: Vector[Channel])
  }
  enum Price {
    case Embedded
    case IncludedFlatFee(amount: Double)
  }
  final case class Criterion(unit: String, threshold: Double)
  final case class Budget(perModel: P.Limits, total: P.Limits)
  final case class Request(problem: Problem, acquisition: String, scope: Scope,
                           price: Price, criterion: Criterion, budget: Budget)

  enum ScenarioId {
    case Nominal
    case Alternative(name: String)
  }
  enum Arm { case Full, Acquire, Masked, Other }
  enum Phase { case Validate, Build, Reserve, Solve, Support, Evaluate, Compare }
  enum Status { case Completed, Failed, Skipped }
  enum Resource { case Nodes, Cells, Visits }
  enum Screen { case Buy, Decline, Sensitive, Inconclusive, Unsupported }
  final case class Step(action: String, report: String)
  final case class Gap(history: Vector[Step], stage: Int, action: String,
                       missing: Vector[String], extra: Vector[String])
  final case class Location(id: ScenarioId, arm: Arm, phase: Phase,
                            role: Option[Arm], history: Vector[Step])
  final case class Operation(location: Location, reservation: P.Work, observed: Option[P.Work],
                             status: Status, diagnostics: Option[P.Diagnostics])
  final case class Usage(reserved: P.Work, observed: P.Work, complete: Boolean,
                         operations: Vector[Operation])
  enum Cause {
    case Invalid(field: String, reason: String)
    case OutsideScope(feature: String)
    case BudgetExceeded(resource: Resource, required: Long, allowed: Long)
    case Planner(operation: Location, cause: P.Failure)
    case Inconsistent(detail: String)
  }
  final case class Failure(operation: Location, cause: Cause, usage: Usage)
  final case class Estimate(value: Double, allowance: Double) {
    val lower: Double = value - allowance
    val upper: Double = value + allowance
  }
  final case class Nominal(chosen: String, scores: Vector[P.Score], nearTie: Boolean,
                           full: Double, acquire: Double, masked: Double, other: Double,
                           gross: Estimate, net: Estimate, option: Estimate, breakEven: Option[Estimate],
                           acquirePlan: P.Plan, otherPlan: P.Plan)
  enum Replay {
    case Scored(expected: Double, regret: Estimate)
    case Unsupported(gaps: Vector[Gap])
  }
  final case class Scenario(id: ScenarioId, optimal: Double, optimalPlan: P.Plan, nearTie: Boolean,
                            acquire: Replay, other: Replay, net: Option[Estimate], chosenRegret: Option[Estimate])
  final case class Extremum(scenario: ScenarioId, value: Double)
  final case class Worst(minNetLower: Extremum, maxAcquireRegretUpper: Extremum,
                         maxOtherRegretUpper: Extremum)
  enum Reason {
    case NominalOnly
    case SupportMismatch(id: ScenarioId, role: Arm)
    case SignChange(id: ScenarioId)
    case MaterialityChange(id: ScenarioId)
    case RegretExceeded(id: ScenarioId, role: Arm)
    case RegretUnresolved(id: ScenarioId, role: Arm)
    case ThresholdOverlap(id: ScenarioId)
    case NumericalTie(id: ScenarioId)
    case SmallAdvantage(id: ScenarioId)
    case ResponseChanged(id: ScenarioId, history: Vector[Step], frozen: String, optimal: String)
  }
  final case class Report(acquisition: String, criterion: Criterion, scope: Scope, price: Price,
                          nominal: Nominal, scenarios: Vector[Scenario], screen: Screen,
                          reasons: Vector[Reason], worst: Option[Worst], usage: Usage)

  /** Compare one explicitly identified initial action with its best alternative.
    * @param request model, acquisition ID, observation scenarios, pricing, criterion and explicit work caps
    * @return a report including incompatible support, or a typed failure with partial work
    */
  def compare(request: Request): Either[Failure,Report] = {
    val job = new Job(request)
    try Right(job.run()) catch { case Stop(f) => Left(f) }
  }

  private final case class Stop(f: Failure) extends RuntimeException with NoStackTrace
  private val zero = P.Work(0,0,0)
  private def plus(x: P.Work,y: P.Work) = P.Work(
    Math.addExact(x.nodes,y.nodes), Math.addExact(x.cells,y.cells), Math.addExact(x.visits,y.visits))
  private def traversal(w: P.Work) = P.Work(2*w.nodes,2*w.cells,w.visits)
  private def allowance(x: Double) = 1e-10*(1+math.abs(x))
  private def delta(x: Double,y: Double) = Estimate(x-y, allowance(x)+allowance(y))
  private def regret(r: Replay): Option[Estimate] = r match {
    case Replay.Scored(_,v) => Some(v)
    case _ => None
  }

  // B3 ordered classification. No economic threshold changes an optimized policy.
  private[decision] def classify(rows: Vector[Scenario],t: Double):
      (Screen,Vector[Reason],Option[Worst]) = {
    val why = Vector.newBuilder[Reason]
    val pairs = rows.flatMap { row =>
      val id = row.id
      if (row.nearTie) why += Reason.NumericalTie(id)
      if (regret(row.acquire).isEmpty) why += Reason.SupportMismatch(id,Arm.Acquire)
      if (regret(row.other).isEmpty) why += Reason.SupportMismatch(id,Arm.Other)
      for (net <- row.net; a <- regret(row.acquire); o <- regret(row.other)) yield {
        val zone = if (net.lower > t) 3 else if (net.upper < -t) -3
          else if (net.lower > 0 && net.upper < t) 1
          else if (net.upper < 0 && net.lower > -t) -1
          else if (net.lower <= 0 && net.upper >= 0) 0 else 2
        val sign = if (net.lower > 0) 1 else if (net.upper < 0) -1 else 0
        if (zone == 0 && !row.nearTie) why += Reason.NumericalTie(id)
        if (zone.abs == 1) why += Reason.SmallAdvantage(id)
        if (zone == 2) why += Reason.ThresholdOverlap(id)
        val (role,loss) = if (sign > 0) (Arm.Acquire,a) else (Arm.Other,o)
        val excessive = sign != 0 && loss.value > t
        if (excessive) why += Reason.RegretExceeded(id,role)
        else if (sign != 0 && loss.upper > t) why += Reason.RegretUnresolved(id,role)
        (id,net,a,o,zone,sign,excessive)
      }
    }
    val complete = rows.nonEmpty && pairs.size == rows.size
    pairs.headOption.foreach { base =>
      pairs.tail.foreach { p =>
        if (p._6 != base._6) why += Reason.SignChange(p._1)
        if (p._5.abs != base._5.abs) why += Reason.MaterialityChange(p._1)
      }
    }
    val screen = if (!complete) Screen.Unsupported
      else if (pairs.forall(p => p._2.lower > t && p._3.upper <= t)) Screen.Buy
      else if (pairs.forall(p => p._2.upper < -t && p._4.upper <= t)) Screen.Decline
      else if (pairs.map(_._5).distinct.size > 1 || pairs.exists(_._7)) Screen.Sensitive
      else Screen.Inconclusive
    val worst = Option.when(complete) {
      val lo = pairs.minBy(_._2.lower)
      val a = pairs.maxBy(_._3.upper)
      val o = pairs.maxBy(_._4.upper)
      Worst(Extremum(lo._1,lo._2.lower),Extremum(a._1,a._3.upper),Extremum(o._1,o._4.upper))
    }
    (screen,why.result(),worst)
  }

  private final class Job(req: Request) {
    private var location = Location(ScenarioId.Nominal, Arm.Full, Phase.Validate,None,Vector.empty)
    private var entries = Vector.empty[Operation]
    private var total = zero
    private var used = zero
    private var complete = true
    private var reserved = zero
    private var incurred = zero
    private def usage = Usage(total,used,complete,entries)
    private def fail(c: Cause): Nothing = throw Stop(Failure(location,c,usage))
    private def invalid(field: String,why: String): Nothing = fail(Cause.Invalid(field,why))
    private def check(condition: Boolean,field: String): Unit =
      if (!condition) invalid(field,"Missing, malformed or inconsistent value")
    private def ensure(condition: Boolean,message: String): Unit =
      if (!condition) fail(Cause.Inconsistent(message))
    private def scope(condition: Boolean,feature: String): Unit =
      if (!condition) fail(Cause.OutsideScope(feature))
    private def requireValue[A](x: Option[A],field: String): A =
      x.getOrElse(fail(Cause.Inconsistent(field)))
    private def begin(id: ScenarioId,arm: Arm,p: Phase,w: P.Work,role: Option[Arm]=None): Unit = {
      location=Location(id,arm,p,role,Vector.empty)
      reserved=w
      incurred=zero
    }
    private def finish(status: Status=Status.Completed,diag: Option[P.Diagnostics]=None): Unit = {
      ensure(incurred.nodes<=reserved.nodes && incurred.cells<=reserved.cells &&
             incurred.visits<=reserved.visits,"Work exceeded its reservation")
      entries :+= Operation(location,reserved,Some(incurred),status,diag)
    }
    private def charge(w: P.Work): Unit = {
      incurred=plus(incurred,w)
      used=plus(used,w)
    }
    private def from[A](answer: P.Result[A]): A = answer match {
      case Right(x) => x
      case Left(e) =>
        complete=false
        entries :+= Operation(location,reserved,None,Status.Failed,None)
        fail(Cause.Planner(location,e))
    }

    private def validId(x: String) = x!=null && !x.isBlank
    private def limits(x: P.Limits) = x!=null && x.nodes>=0 && x.cells>=0 && x.visits>=0
    private def validate(): Vector[Channel] = {
      check(req!=null && req.problem!=null,"request")
      check(validId(req.acquisition),"acquisition")
      check(req.criterion!=null && validId(req.criterion.unit) && req.criterion.threshold.isFinite &&
        req.criterion.threshold>0,"criterion")
      check(req.budget!=null && limits(req.budget.perModel) && limits(req.budget.total),"budget")
      val m=req.problem
      check(m.initial!=null && m.stages!=null && m.salvage!=null,"problem")
      val n=m.initial.size
      scope(n>=2 && n<=8,"joint state count")
      scope(m.stages.nonEmpty && m.stages.size<=3,"horizon")
      check(m.discount>=0 && m.discount<=1 && m.salvage.size==n && m.salvage.forall(_.isFinite),"discount/salvage")
      scope(m.salvage.forall(_==0),"nonzero salvage")
      def table(z: Vector[Vector[Double]],k: Int,field: String): Unit =
        check(z!=null && z.size==n && z.forall(row => row!=null && row.size==k),field)
      m.stages.zipWithIndex.foreach { (menu,t) =>
        check(menu!=null && menu.nonEmpty,"menu "+t)
        scope(menu.size<=4 && (t!=0 || menu.size>=2),"action count")
        menu.foreach { a =>
          check(a!=null && validId(a.id),"action ID")
          check(a.labels!=null && a.labels.nonEmpty,"labels")
          scope(a.labels.size<=4,"report count")
          check(a.labels.forall(validId) && a.labels.distinct.size==a.labels.size,"labels")
          table(a.likelihoods,a.labels.size,"likelihoods")
          check(a.transitions!=null && a.transitions.size==n,"transitions")
          a.transitions.foreach { row =>
            check(row!=null && row.size==n && row.forall(e=>e!=null && e.reward.isFinite),"edge")
            scope(row.forall(e=>e.reward.abs<=1 && e.reward==row.head.reward),"payoff form")
          }
        }
        check(menu.map(_.id).distinct.size==menu.size,"action IDs")
      }
      val inspect=m.stages.head.find(_.id==req.acquisition).getOrElse(invalid("acquisition","Unknown ID"))
      check(req.price!=null && req.scope!=null,"price/scope")
      req.price match {
        case Price.Embedded => ()
        case Price.IncludedFlatFee(f) =>
          check(f.isFinite && f>=0 && inspect.transitions.forall(_.forall(_.reward == -f)),"flat fee")
      }
      req.scope match {
        case Scope.NominalOnly => Vector.empty
        case Scope.Against(channels) =>
          check(channels!=null && channels.nonEmpty,"channels")
          scope(channels.size<=8,"alternatives")
          channels.foreach { c =>
            check(c!=null && validId(c.name),"channel")
            check(c.labels==inspect.labels,"channel label order")
            table(c.likelihoods,inspect.labels.size,"channel shape")
          }
          check(channels.map(_.name).distinct.size==channels.size,"channel names")
          channels
      }
    }

    private def build(id: ScenarioId,arm: Arm,initial: Vector[P.Action]): P.Model = {
      begin(id,arm,Phase.Build,zero)
      val p=req.problem
      val m=from(P.build(p.initial,p.stages.updated(0,initial),p.discount,p.salvage,req.budget.perModel))
      finish(diag=Some(m.diagnostics))
      val d=m.diagnostics.required
      total=plus(total,d)
      if (arm==Arm.Full) {
        val pair=plus(d,traversal(d))
        total=plus(total,plus(pair,pair))
      }
      m
    }
    private def admit(): Unit = {
      begin(ScenarioId.Nominal,Arm.Full,Phase.Reserve,zero)
      val cap=req.budget.total
      def limit(r: Resource,n: Long,max: Long): Unit =
        if (n>max) fail(Cause.BudgetExceeded(r,n,max))
      limit(Resource.Nodes,total.nodes,cap.nodes)
      limit(Resource.Cells,total.cells,cap.cells)
      limit(Resource.Visits,total.visits,cap.visits)
    }
    private def solve(m: P.Model,id: ScenarioId,arm: Arm): P.Solution = {
      begin(id,arm,Phase.Solve,m.diagnostics.required)
      val answer=from(m.solve())
      charge(answer.work)
      finish()
      answer
    }
    // Traverse only the supplied response, retaining the model's internal posterior.
    private def replay(m: P.Model,id: ScenarioId,role: Arm,plan: P.Plan,best: Double): Replay = {
      val d=m.diagnostics.required
      begin(id,Arm.Full,Phase.Support,traversal(d),Some(role))
      val missing=Vector.newBuilder[Gap]
      def walk(b: P.Belief,p: P.Plan,path: Vector[Step]): Unit = {
        location=location.copy(history=path)
        val f=from(b.predict(p.action))
        charge(f.work)
        if (b.stage+1<m.horizon) {
          val labels=f.reports.map(_.label)
          val live=f.reports.filter(_.probability>0).map(_.label)
          val absent=live.filterNot(p.branches.contains)
          val extra=labels.filter(k=>p.branches.contains(k) && !live.contains(k))
          ensure(p.branches.keys.forall(labels.contains),"Unknown nominal response label")
          if (absent.nonEmpty || extra.nonEmpty) missing += Gap(path,b.stage,p.action,absent,extra)
          live.foreach { k =>
            p.branches.get(k).foreach { child =>
              val next=path :+ Step(p.action,k)
              location=location.copy(history=next)
              walk(from(f.observe(k)),child,next)
            }
          }
        } else ensure(p.branches.isEmpty,"Final decision has a continuation")
      }
      walk(m.start,plan,Vector.empty)
      location=location.copy(history=Vector.empty)
      finish()
      val gaps=missing.result()
      begin(id,Arm.Full,Phase.Evaluate,d,Some(role))
      if (gaps.nonEmpty) {
        ensure(id!=ScenarioId.Nominal,"Nominal support mismatch")
        finish(Status.Skipped)
        Replay.Unsupported(gaps)
      } else {
        val evaluated=from(m.evaluate(Some(plan)))
        charge(evaluated.work)
        finish()
        val loss=delta(best,evaluated.expected)
        ensure(evaluated.policy.contains(plan) && loss.upper>=0,"Invalid replay or negative regret")
        Replay.Scored(evaluated.expected,loss)
      }
    }

    private def changed(id: ScenarioId,frozen: P.Plan,optimal: P.Plan,path: Vector[Step]): Option[Reason] = {
      if (frozen.action!=optimal.action)
        Some(Reason.ResponseChanged(id,path,frozen.action,optimal.action))
      else if (frozen.branches.isEmpty) None
      else {
        val actions=req.problem.stages(path.size)
        val a=requireValue(actions.find(_.id==frozen.action),"Unknown plan action")
        a.labels.iterator.flatMap { k =>
          for (left <- frozen.branches.get(k); right <- optimal.branches.get(k);
               diff <- changed(id,left,right,path :+ Step(a.id,k))) yield diff
        }.nextOption()
      }
    }

    def run(): Report = {
      val channels=validate()
      val first=req.problem.stages.head
      val i=first.indexWhere(_.id==req.acquisition)
      val inspect=first(i)
      val base=ScenarioId.Nominal
      val full=build(base,Arm.Full,first)
      val acquire=build(base,Arm.Acquire,Vector(inspect))
      val masked=build(base,Arm.Masked,Vector(inspect.copy(labels=Vector("hidden"),
        likelihoods=Vector.fill(req.problem.initial.size)(Vector(1.0)))))
      val other=build(base,Arm.Other,first.patch(i,Nil,1))
      val alternatives=channels.map { channel =>
        val id=ScenarioId.Alternative(channel.name)
        (id,build(id,Arm.Full,first.updated(i,inspect.copy(likelihoods=channel.likelihoods))))
      }
      admit()
      val f=solve(full,base,Arm.Full)
      val a=solve(acquire,base,Arm.Acquire)
      val h=solve(masked,base,Arm.Masked)
      val o=solve(other,base,Arm.Other)
      begin(base,Arm.Full,Phase.Compare,zero)
      val choice=requireValue(f.root.action,"Missing full choice")
      val ranking=requireValue(f.root.comparison,"Missing ranking")
      val buy=requireValue(a.policy,"Missing acquisition policy")
      val skip=requireValue(o.policy,"Missing alternative policy")
      val chosen=if (choice==req.acquisition) buy else skip
      val qs=ranking.scores
      ensure(qs.map(_.action)==first.map(_.id) && f.policy.contains(chosen) &&
        qs(i).q==a.expected && qs.patch(i,Nil,1).map(_.q).max==o.expected,
        "Forced arm or selected plan disagrees with the full menu")
      val gross=delta(a.expected,h.expected)
      val net=delta(a.expected,o.expected)
      val option=delta(f.expected,o.expected)
      ensure(gross.upper>=0 && option.upper>=0 && f.expected==math.max(a.expected,o.expected),
        "Paired value invariant")
      val fee=req.price match {
        case Price.Embedded => None
        case Price.IncludedFlatFee(v) => Some(net.copy(value=v+net.value))
      }
      val nominal=Nominal(choice,qs,ranking.nearTie,f.expected,a.expected,h.expected,o.expected,
        gross,net,option,fee,buy,skip)
      val why=Vector.newBuilder[Reason]
      if (channels.isEmpty) why += Reason.NominalOnly
      val scenarios=((base,full) +: alternatives).map { (id,m) =>
        val opt=if (id==base) f else solve(m,id,Arm.Full)
        val best=requireValue(opt.policy,"Missing optimal policy")
        val x=replay(m,id,Arm.Acquire,buy,opt.expected)
        val y=replay(m,id,Arm.Other,skip,opt.expected)
        begin(id,Arm.Full,Phase.Compare,zero)
        val diff=(x,y) match {
          case (Replay.Scored(v,_),Replay.Scored(w,_)) =>
            if (id==base) ensure(v==a.expected && w==o.expected,"Nominal replay disagreement")
            Some(delta(v,w))
          case _ => None
        }
        if (best.action==choice) changed(id,chosen,best,Vector.empty).foreach(r=>why += r)
        Scenario(id,opt.expected,best,requireValue(opt.root.comparison,"Missing ranking").nearTie,
          x,y,diff,regret(if (choice==req.acquisition) x else y))
      }
      val (screen,reasons,worst)=classify(scenarios,req.criterion.threshold)
      Report(req.acquisition,req.criterion,req.scope,req.price,nominal,scenarios,screen,
        why.result() ++ reasons,worst,usage)
    }
  }
}
