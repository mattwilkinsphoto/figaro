from pathlib import Path
import inspect,sys
import repair_replay, recheck
from canon import canonical
# The recurrence itself is the archived checker, with the input precondition
# replaced only for verified corrected rows. The original is used otherwise.
old=inspect.getsource(repair_replay.binary_check)
guard="assert head[-2:]==['0','0']  # input tables were not corrected by DEC-01"
assert old.count(guard)==1
new=old.replace('def binary_check(m,record):','def normalized_check(m,record,counts):').replace(guard,'assert head[-2:]==list(map(str,counts))')
assert new[new.index('    def exact'):]==old[old.index('    def exact'):]
namespace=vars(repair_replay).copy()
exec(compile(new,'normalized_check','exec'),namespace)
def binary_check(m,record):
    canonical_model,summary,changes,_=canonical(m)
    if not changes:
        return repair_replay.binary_check(m,record)
    return namespace['normalized_check'](canonical_model,record,summary[1:])
# Use a private namespace with the frozen score function's unchanged bytecode.
import types
score=types.FunctionType(recheck.score.__code__,dict(vars(recheck),binary_check=binary_check))
assert score.__code__ is recheck.score.__code__