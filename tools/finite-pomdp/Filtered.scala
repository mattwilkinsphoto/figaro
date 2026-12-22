package com.cra.figaro.test.modernization

import java.math.{BigDecimal as D, MathContext, RoundingMode}
import BeliefProbe.{Refusal, Kind}
import Kind.Numerical

/** Test-only exact intermediates. A null wide field certifies a finite, exact double. */
private[modernization] final class Filtered {
  final class X private[Filtered] (val value: Double, val wide: D) {
    def decimal: D = if (wide == null) new D(value) else wide
    def signum: Int = if (wide != null) wide.signum else if (value == 0) 0 else if (value < 0) -1 else 1

    def add(y: X): X = {
      if (wide == null && y.wide == null) {
        val s = value+y.value
        if (s.isFinite) {
          val z = s-value
          if ((value-(s-z))+(y.value-z) == 0) {
            quick += 1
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
          quick += 1
          return scalar(p)
        }
      }
      expand(decimal.multiply(y.decimal))
    }
  }

  private val cutoff = Math.scalb(1.0,-968)
  private val halfMin = new D(java.lang.Double.MIN_VALUE).divide(new D(2))
  private val precision = new MathContext(40,RoundingMode.HALF_EVEN)
  var quick = 0L
  var wideOps = 0L
  var quickRatios = 0L
  var wideRatios = 0L
  def scalar(x: Double): X = new X(x,null)
  private def expand(x: D): X = {
    wideOps += 1
    new X(0,x)
  }
  val zero = scalar(0)
  val one = scalar(1)
  private def requireThat(ok: Boolean,kind: Kind,reason: String): Unit =
    if (!ok) throw Refusal(kind,reason)

  def supported(x: X,den: X): Unit = {
    if (x.wide == null && den.wide == null && den.value <= 1.0) return
    requireThat(x.signum == 0 || x.decimal.abs.compareTo(den.decimal.multiply(halfMin))>0,
      Numerical,"nonzero product lost")
  }

  def rounded(x: X,den: X): Double = {
    if (x.wide == null && den.wide == null) {
      quickRatios += 1
      val result = if (x.value == 0) 0.0 else x.value/den.value
      requireThat(result.isFinite,Numerical,"nonfinite arithmetic")
      requireThat(result != 0 || x.value == 0,Numerical,"nonzero product lost")
      result
    } else {
      wideRatios += 1
      exactRatio(x.decimal,den.decimal)
    }
  }
  // Check the midpoint of the nearest interval in exact arithmetic to avoid
  // double rounding if the finite-precision quotient happened to straddle it.
  private def exactRatio(x: D,den: D): Double = {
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
}