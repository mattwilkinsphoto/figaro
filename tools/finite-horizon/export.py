import json,sys
from pathlib import Path
from fractions import Fraction as F
d=Path(sys.argv[1])
with (d/'cases.txt').open('w')as f:
 for c in json.loads((d/'manifest.json').read_bytes())['cases']:
  floats=lambda v:[float(F(i))for i in v]
  x=[c['label'],len(c['initial']),len(c['rows']),float(F(c['gamma'])),*floats(c['initial']),*floats(c['salvage']),len(c['terminal']),*c['terminal']]
  for stage in c['rows']:
   for row in stage:
    x.append(len(row))
    for action in row:
     x.append(len(action))
     for j,p,r in action:x.extend([j,*floats([p,r])])
  print(*x,file=f)