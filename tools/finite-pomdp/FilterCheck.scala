package com.cra.figaro.test.modernization

import java.math.{BigDecimal as D}
import BeliefProbe.{Refusal,Kind}

object FilterCheck {
  def main(args: Array[String]): Unit = {
    val f = new Filtered
    import f.*
    val lines = scala.io.Source.fromFile(args(0),"UTF-8")
    var count = 0
    var refused = 0
    var supportedChecks = 0
    try {
      for (line <- lines.getLines()) {
        val t = line.split(" ")
        val a = scalar(t(0).toDouble)
        val b = scalar(t(1).toDouble)
        val s = a.add(b)
        val p = a.multiply(b)
        require(s.decimal.compareTo(new D(t(2))) == 0 && p.decimal.compareTo(new D(t(3))) == 0,line)
        if (t(4) != "-") {
          val elevated = a.add(scalar(Math.scalb(1.0,-1074))).add(scalar(-Math.scalb(1.0,-1074)))
          for (input <- Vector(a,elevated)) {
            try {
              val q = rounded(input,b)
              require(t(4) != "refuse" && q == t(4).toDouble,line)
            } catch {
              case Refusal(Kind.Numerical,_) => require(t(4)=="refuse",line); refused += 1
            }
            try {
              supported(input,b)
              require(t(5)=="0",line)
            } catch {
              case Refusal(Kind.Numerical,_) => require(t(5)=="1",line)
            }
            supportedChecks += 1
          }
        }
        count += 1
      }
    } finally lines.close()
    val big = scalar(Math.scalb(1.0,55))
    require(rounded(big.add(one).add(scalar(-big.value)),one)==1.0)
    require(scalar(3*java.lang.Double.MIN_VALUE).multiply(scalar(.5)).wide != null)
    require(count==2054 && quick>0 && wideOps>0 && quickRatios>0 && wideRatios>0 && refused>0)
    println(s"PASS pairs=$count supported=$supportedChecks refusals=$refused fast=$quick wide=$wideOps fastRatio=$quickRatios wideRatio=$wideRatios")
  }
}