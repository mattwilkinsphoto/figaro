package com.cra.figaro.test.modernization

import BeliefProbe.{Prepared, Plan, Run}

/** S1 test only. Choose once per canonical model, never round an input to fit. */
object Selection {
  // Exponent of the denominator after reduction of a finite nonnegative dyadic.
  def width(p: Double): Int = {
    if (p == 0.0) return 0
    val bits = java.lang.Double.doubleToRawLongBits(p)
    val e = (bits >>> 52).toInt
    val fraction = bits & ((1L << 52) - 1L)
    val significand = if (e == 0) fraction else fraction | (1L << 52)
    math.max(0,1075 - math.max(1,e) - java.lang.Long.numberOfTrailingZeros(significand))
  }

  def choose(horizon: Int, exponent: Int): Boolean = (1+2*horizon)*exponent <= 48

  def optimize(p: Prepared): Run =
    if (p.adaptive) Adaptive.optimize(p) else MassSearch.optimize(p)

  def evaluate(p: Prepared,plan: Option[Plan]): Run =
    if (p.adaptive) Adaptive.evaluate(p,plan) else MassSearch.evaluate(p,plan)
}