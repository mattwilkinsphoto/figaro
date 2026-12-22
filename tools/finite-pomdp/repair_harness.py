"""Build a copy of the frozen harness selecting only the new search implementation."""
from pathlib import Path
import sys
from panel import digest,write

source=Path(__file__).with_name('QualifyBeliefs.scala')
assert digest(source)=='6280ef8dd07bb341e565ba5d7a335a8f0c37318bd97a29ad2993685b07e7b8c9'
old=source.read_text(encoding='utf8')
assert old.count('import BeliefProbe.*')==1
write(Path(sys.argv[1]),old.replace('import BeliefProbe.*',
    'import BeliefProbe.{optimize as _, evaluate as _, *}\nimport MassSearch.{optimize,evaluate}').rstrip())
print('Harness search imports only. No changes to probe bodies or gates.')
