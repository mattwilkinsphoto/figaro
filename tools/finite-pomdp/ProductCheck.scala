package com.cra.figaro.test.modernization

import java.math.{BigDecimal as D}

/** Mechanism checks only. Not a replacement for the full forward error check. */
object ProductCheck {
  def main(args: Array[String]): Unit = {
    for (k <- List(12,24,40)) {
      val a = Math.scalb(1.0,k)
      val x = a + Math.ulp(a)
      val p = .75*x
      val residual = Math.fma(.75,x,-p)
      val fixedScore = (p - .75*a) + residual
      val exact = new D(.75).multiply(new D(x)).subtract(new D(.75*a))
      require(new D(fixedScore).compareTo(exact)==0)
      require(fixedScore < .875*Math.ulp(a) && p - .75*a > .875*Math.ulp(a))
      println(s"power=$k plain=${p-.75*a} productResidual=$residual corrected=$fixedScore")
    }
    val u = java.lang.Double.MIN_VALUE
    for ((l,r) <- List((3,5),(7,9),(11,17),(13,31))) {
      val x = l*u
      val y = r*u
      val a = Math.scalb(x,1022)*.5
      val b = Math.scalb(y,1022)*.5
      require(a/(a+b)==l.toDouble/(l+r))
      require(Math.fma(.5,x,-(.5*x))==0.0)
      println(s"units=$l,$r direct=${(.5*x)/(.5*x+.5*y)} scaled=${a/(a+b)}")
    }
    // Even a perfect local product sum cannot recover a term a previous stage rounded away.
    val offset = Math.scalb(1.0,55)
    require((offset+1.0)-offset==0 && new D(offset).add(D.ONE).subtract(new D(offset)).intValueExact()==1)
    println("PASS residual, scaling and deferred rounding witnesses")
  }
}
