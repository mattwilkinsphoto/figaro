"""Derive the A1 test search and transport from frozen local Scala sources."""
import sys
from pathlib import Path
from panel import digest,write

here=Path(__file__).resolve().parent
dest=Path(sys.argv[1])
def read(name,pin):
    path=here/name
    assert digest(path)==pin
    return path.read_text(encoding='utf8')

s=read('MassSearch.scala','e96734547f50783eebb88e0f43f3234257a6290eff8e97627e9165f15bfb3709')
assert s[s.index('  // Check the midpoint'):s.index('  def optimize')].replace(
    'def rounded','def exactRatio').strip() in (here/'Filtered.scala').read_text(encoding='utf8')
head=s[:s.index('object MassSearch')].replace('import java.math.{BigDecimal as D, MathContext, RoundingMode}\n','')
s=head+'''object Adaptive {
  private val tally = java.lang.Boolean.getBoolean("figaro.test.precisionCounts")
  private def requireThat(ok: Boolean,kind: Kind,reason: String): Unit =
    if (!ok) throw Refusal(kind,reason)

'''+s[s.index('  def optimize'):]
s=s.replace('    val m = p.m','    val arithmetic = new Filtered\n    import arithmetic.*\n    val m = p.m')
s=s.replace('new D(','scalar(').replace('Vector[D]','Vector[X]').replace('den: D','den: X').replace('(Node,D)','(Node,X)')
s=s.replace('      val cut = den.multiply(halfMin)\n','').replace(',cut)',',den)')
s=s.replace('    Run(root,Budget','''    if (tally) Console.err.println(s"COUNT $quick $wideOps $quickRatios $wideRatios")
    Run(root,Budget''')
assert 'cut' not in s and s.count('supported(')==6
write(dest/'Adaptive.scala',s.rstrip())
h=read('QualifyBeliefs.scala','6280ef8dd07bb341e565ba5d7a335a8f0c37318bd97a29ad2993685b07e7b8c9')
assert h.count('import BeliefProbe.*')==1
write(dest/'QualifyBeliefs.scala',h.replace('import BeliefProbe.*',
    'import BeliefProbe.{optimize as _, evaluate as _, *}\nimport Adaptive.{optimize,evaluate}').rstrip())
print('Generated A1 arithmetic substitution and harness. Original traversal, gates and probes preserved.')
