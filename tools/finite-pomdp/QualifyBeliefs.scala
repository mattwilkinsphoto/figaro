package com.cra.figaro.test.modernization

import com.cra.figaro.library.decision.FiniteHorizon as M
import java.nio.file.{Files,Paths,StandardOpenOption}
import BeliefProbe.*
import Kind.*

/** File harness for qualification. Only model tables enter the JVM. */
object QualifyBeliefs {
  private def read(it: Iterator[String]): Tables = {
    def integer() = it.next().toInt
    def number() = java.lang.Double.parseDouble(it.next())
    val n = integer()
    val h = integer()
    val discount = number()
    def row() = Vector.fill(n)(number())
    val prior = row()
    val terminal = row()
    val stages = Vector.fill(h) {
      val count = integer()
      val tables = Vector.tabulate(count) { a =>
        val width = integer()
        val ps = Vector.fill(n)(row())
        val rewards = Vector.fill(n)(row())
        val z = Vector.fill(n)(Vector.fill(width)(number()))
        val rows = Vector.tabulate(n)(i => M.Action(a.toString,
          Vector.tabulate(n)(j => M.Edge(j,ps(i)(j),rewards(i)(j)))))
        (rows,z)
      }
      (Vector.tabulate(n)(i => tables.map(_._1(i))),tables.map(_._2))
    }
    require(!it.hasNext)
    Tables(prior,stages.map(_._1),stages.map(_._2),discount,terminal)
  }

  private def probes(): Unit = {
    val identity = Vector(Vector(1.0,0.0),Vector(0.0,1.0))
    val menu = Vector.tabulate(2)(i => Vector.tabulate(2)(a =>
      M.Action(a.toString,Vector.tabulate(2)(j => M.Edge(j,identity(i)(j),if (a==i) 1 else 0)))))
    val base = Tables(Vector(.5,.5),Vector.fill(2)(menu),
      Vector.fill(2)(Vector.fill(2)(identity)),1,Vector(0,0))
    def first(c: Channel) = base.copy(z=base.z.updated(0,base.z.head.updated(0,c)))
    def signal(xs: Double*) = first(identity.updated(0,xs.toVector))
    def altered(row: Menu) = base.copy(stages=base.stages.updated(0,menu.updated(0,row)))
    def checked(t: Tables) = optimize(prepare(t,ceiling))
    def reject(key: String,why: Kind)(f: => Any): Unit = {
      try {
        f
        throw new AssertionError("accepted "+key)
      } catch {
        case Refusal(k,msg) =>
          require(k == why,s"$key gave $k")
          println(s"REFUSE $key $k $msg")
      }
    }
    reject("row-total",Invalid)(checked(signal(.2,.2)))
    reject("negative",Invalid)(checked(signal(-.1,1.1)))
    reject("infinite",Invalid)(checked(signal(Double.PositiveInfinity,0)))
    reject("NaN",Invalid)(checked(signal(Double.NaN,1)))
    reject("unreachable-invalid",Invalid)(checked(signal(.1,.1).copy(b=Vector(0,1))))
    reject("prior",Invalid)(checked(base.copy(b=Vector(0,0))))
    reject("reward",Invalid)(checked(altered(menu.head.updated(0,
      M.Action("0",Vector(M.Edge(0,1,Double.NaN),M.Edge(1,0,1)))))))
    reject("salvage",Invalid)(checked(base.copy(salvage=Vector(1,Double.PositiveInfinity))))
    reject("transition",Invalid)(checked(altered(menu.head.updated(0,
      M.Action("0",Vector(M.Edge(0,.2,1),M.Edge(1,.3,1)))))))
    reject("alphabet",Invalid)(checked(signal(1)))
    reject("duplicate",Invalid)(checked(altered(Vector.fill(2)(menu.head.head))))
    reject("menu-shape",Invalid)(checked(altered(Vector.empty)))
    reject("hidden-menu",Unsupported)(checked(altered(menu.head.reverse)))
    reject("early-terminal",Unsupported)(checked(base.copy(early=Set(1))))
    reject("observed-reward",Unsupported)(checked(base.copy(reportsReward=true)))
    val root = checked(base.copy(b=Vector(1,0))).root
    reject("structural-zero",Impossible)(root.choices.head.follow(1))
    reject("unknown-symbol",Invalid)(root.choices.head.follow(2))
    reject("positive-underflow",Numerical)(checked(signal(1e-200,1).copy(b=Vector(1e-200,1))))
    reject("overflow",Numerical)(checked(base.copy(b=Vector(1,0),
      salvage=Vector(Double.MaxValue,0),stages=base.stages.map(_.map(_.map(a =>
        a.copy(edges=a.edges.map(_.copy(reward=Double.MaxValue)))))))))
    val p = prepare(base,ceiling)
    val good = optimize(p).root.policy.get
    reject("missing",Invalid)(evaluate(p,None))
    reject("unknown-action",Invalid)(evaluate(p,Some(good.copy(a=9))))
    reject("missing-branch",Invalid)(evaluate(p,Some(good.copy(children=Map.empty))))
    reject("extra-branch",Invalid)(evaluate(p,Some(good.copy(children=good.children.updated(7,good)))))
    val corrected = prepare(signal(1,5e-13).copy(b=Vector(.5,.5+5e-13)),ceiling)
    require(corrected.changes.size == 1 && corrected.m.corrections.size == 1)
    require(optimize(corrected).root.choices.head.follow(1).b.head > 0)
    val other = Plan(1,Map(0 -> Plan(1,Map.empty),1 -> Plan(0,Map.empty)))
    require(evaluate(p,Some(other)).root.value == .5)
    require(optimize(p).root.value == 1.5 && good.a == 0)
    println("PASS correction support, exact tie and suboptimal fixed policy")
    val width3 = Vector.tabulate(2)(i => Vector.tabulate(3)(a =>
      M.Action(a.toString,Vector.tabulate(2)(j =>
        M.Edge(j,if (a==0) identity(i)(j) else .5,if (a==0) -1 else if (a-1==i) -100 else 10)))))
    val sound = Vector(Vector(.85,.15),Vector(.15,.85))
    def tiger(h: Int) = base.copy(stages=Vector.fill(h)(width3),discount=.75,
      z=Vector.fill(h)(Vector(sound,Vector.fill(2)(Vector(.5,.5)),Vector.fill(2)(Vector(.5,.5)))))
    reject("tiger6",Limit)(checked(tiger(6)))
    reject("horizon",Limit)(checked(tiger(7)))
    reject("reports",Limit)(checked(first(Vector.fill(2)(Vector.fill(5)(.2)))))
    reject("states",Limit)(checked(base.copy(b=Vector.fill(9)(1.0/9),salvage=Vector.fill(9)(0))))
    reject("actions",Limit)(checked(base.copy(stages=Vector.fill(2)(Vector.fill(2)(
      Vector.tabulate(5)(i => menu.head.head.copy(id=i.toString)))))))
    val expected = Budget(1555,3110,6312)
    for (key <- Vector("nodes","cells","visits"); delta <- -1 to 1) {
      val lim = key match {
        case "nodes" => ceiling.copy(nodes=1555+delta)
        case "cells" => ceiling.copy(cells=3110+delta)
        case _ => ceiling.copy(visits=6312+delta)
      }
      if (delta < 0) reject(key+"-minus-one",Limit)(prepare(tiger(4),lim))
      else {
        val x = prepare(tiger(4),lim)
        require(x.bound == expected && optimize(x).root.value.isFinite)
        println(s"PASS $key $delta")
      }
    }
    val larger = prepare(tiger(5),ceiling)
    require(larger.bound==Budget(9331,18662,37440) && optimize(larger).actual.nodes==9331)
    println("PASS tiger5")
  }

  private def fields(w: Budget) = s"${w.nodes} ${w.cells} ${w.visits}"
  def main(args: Array[String]): Unit = {
    if (args.sameElements(Array("--adverse"))) {
      probes()
      return
    }
    val lines = scala.io.Source.fromFile(args(0),"UTF-8")
    val out = Files.newBufferedWriter(Paths.get(args(1)),StandardOpenOption.CREATE_NEW)
    def emit(s: String): Unit = { out.write(s); out.newLine() }
    def dump(h: String,node: Node): Unit = {
      val rank = node.choices.map(_.q).sorted.reverse
      val runner = rank.lift(1)
      val close = runner.exists(v => rank.head-v <= 2e-10*(1+math.max(v.abs,rank.head.abs)))
      emit(s"N $h ${node.value} ${node.best.fold(-1)(_.action)} ${runner.fold("-")(_.toString)} $close ${node.b.mkString(" ")}")
      node.choices.foreach { a =>
        emit(s"A $h ${a.action} ${a.q} ${a.reports.map(_.mass).mkString(" ")}")
        a.reports.zipWithIndex.foreach { (r,o) =>
          r.next.foreach(child => dump(s"$h/${a.action}.$o",child))
        }
      }
    }
    try {
      for (line <- lines.getLines()) {
        val it = line.split(" ").iterator
        val id = it.next()
        try {
          val start = System.nanoTime()
          val raw = read(it)
          val parsed = System.nanoTime()
          val p = prepare(raw,ceiling)
          val ready = System.nanoTime()
          val opt = optimize(p)
          val solved = System.nanoTime()
          val fixed = evaluate(p,opt.root.policy)
          val end = System.nanoTime()
          emit(s"C $id ${fields(p.bound)} ${fields(opt.actual)} ${fields(fixed.actual)} "+
            s"${fixed.root.value} ${parsed-start} ${ready-parsed} ${p.buildNs} ${solved-ready} ${end-solved} "+
            s"${p.m.work.entries} ${p.m.work.cells} ${p.m.work.operations} ${p.m.corrections.size} ${p.changes.size}")
          dump("r",opt.root)
        } catch { case Refusal(k,msg) => emit(s"F $id $k $msg") }
      }
    } finally { lines.close(); out.close() }
  }
}
