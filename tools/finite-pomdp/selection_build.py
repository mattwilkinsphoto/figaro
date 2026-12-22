"""Instrument the existing validation pass in an isolated source copy."""
from pathlib import Path
import sys
from panel import write,digest
from confirm import read
src=Path(__file__).resolve().parent
a,d=map(Path,sys.argv[1:])
s=(src/'BeliefProbe.scala').read_text(encoding='utf8')
def replace(x,y):
    global s
    assert s.count(x)==1
    s=s.replace(x,y)
replace('val buildNs: Long)','val buildNs: Long, val width: Int, val adaptive: Boolean)')
replace('    def support(x: Double,y: Double): Unit =\n      guard((x > 0) == (y > 0),Numerical,"normalization changed support")',
'''    var width = 0
    def measure(p: Double): Unit = { width = math.max(width,Selection.width(p)) }
    def support(x: Double,y: Double): Unit = {
      guard((x > 0) == (y > 0),Numerical,"normalization changed support")
      measure(y)
    }''')
replace('val p = ratio(x,v)','val p = ratio(x,v)\n            measure(p)')
replace('changed.result(),elapsed)','changed.result(),elapsed,width,Selection.choose(m.horizon,width))')
write(d/'BeliefProbe.scala',s.rstrip())
write(d/'Adaptive.scala',(a/'Adaptive.scala').read_text(encoding='utf8').rstrip())
h=(src/'QualifyBeliefs.scala').read_text(encoding='utf8')
assert h.count('import BeliefProbe.*')==1 and h.count('val end = System.nanoTime()')==1
h=h.replace('import BeliefProbe.*','import BeliefProbe.{optimize as _, evaluate as _, *}\nimport Selection.{optimize,evaluate}')
h=h.replace('val end = System.nanoTime()','''val end = System.nanoTime()
          if (java.lang.Boolean.getBoolean("figaro.test.routes"))
            Console.err.println(s"ROUTE $id ${p.width} ${p.adaptive}")''')
write(d/'QualifyBeliefs.scala',h.rstrip())
print('S1 generated one-pass validation with canonical width, stored choice and separate route diagnostics.')
