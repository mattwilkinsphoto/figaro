# Finite-horizon POMDP reference controls

These are isolated validation tools. Read the [protocol](../../docs/POMDP_VALIDATION_V1.md)
and [Stage 1 results](../../docs/POMDP_STAGE1.md). Stage 1 adds no runtime solver. For the approved 7.7.0 implementation see the [integration review](../../docs/POMDP_INTEGRATION.md).

## Reproduce Stage 1

Use CPython 3.12.16 with NumPy 2.3.5 and SciPy 1.16.3, R 4.6.2 with
pomdpSolve 1.0.7, Java 17 and Scala 3.9.0. Use an empty writable directory
separate from the checkout. Set SRC to this directory's absolute source path
and CP to the signed Figaro 7.6.0 jar and its runtime dependencies. Use the
platform classpath separator. The following shell example assumes a POSIX shell.

```sh
set -eu
export OPENBLAS_NUM_THREADS=1 OMP_NUM_THREADS=1 PYTHONHASHSEED=0
python -B "$SRC/freeze.py"
python -B "$SRC/boundaries.py"
Rscript --vanilla "$SRC/incremental.R" > external.txt
python -B "$SRC/controls.py" results.json external.txt
python -B "$SRC/audit.py" results.json
scalac -release:17 -no-indent -feature -deprecation -Wconf:cat=deprecation:error \
  -language:postfixOps -classpath "$CP" -d controls.jar "$SRC/GraphControls.scala"
java -Xmx1g -Xss6m -cp "controls.jar:$CP" com.cra.figaro.test.modernization.GraphControls
```

For Windows use a semicolon in the classpath, save stdout as UTF-8 and
point R temporary variables at a writable space-free directory. Run
the external solver in a fresh directory each time. Preserve the transcript,
models, vectors and policy graphs. Require all exit codes to be zero, nine
external comparisons, the graph success line and the audit summary. Omitting
the R argument is useful for diagnosis only. Do not disable assertions.

## Reproduce the Stage 2 comparison

The [test-only adapter](BeliefProbe.scala) is outside the runtime source
trees. [QualifyBeliefs.scala](QualifyBeliefs.scala) reads model inputs and
emits every local action score, report probability and reachable belief.
[panel.py](panel.py) builds 41 retained and 48 qualification models from
the verified Stage 1 inputs. It converts each rational number once to an
exact binary64 hex literal for transport. The independent references stay
outside the JVM. Stage 3 has a separate generator.

Use the Stage 1 versions, environment and absolute paths above. Set OUT to
a new empty directory and R_RESULTS to the complete Stage 1 external transcript
in UTF-8. The following uses POSIX syntax. Use a semicolon for the classpath
on Windows. The qualification step requires assertions and can take much
longer than the candidate because it enumerates every small policy.

```sh
set -eu
python -B "$SRC/freeze.py"
python -B "$SRC/panel.py" "$OUT" "$R_RESULTS"
scalac -release:17 -no-indent -feature -deprecation -Wconf:cat=deprecation:error \
  -language:postfixOps -classpath "$CP" -d "$OUT/candidate.jar" \
  "$SRC/BeliefProbe.scala" "$SRC/QualifyBeliefs.scala"
python -B "$SRC/qualify.py" pin "$OUT"
MAIN=com.cra.figaro.test.modernization.QualifyBeliefs
java -XX:-UsePerfData -Xmx1g -Xss6m -cp "$OUT/candidate.jar:$CP" "$MAIN" \
  --adverse > "$OUT/adverse.txt"
java -XX:-UsePerfData -Xmx1g -Xss6m -cp "$OUT/candidate.jar:$CP" "$MAIN" \
  "$OUT/inputs.txt" "$OUT/candidate.txt"
python -B "$SRC/qualify.py" score "$OUT"
```

For the Windows measurement prepend `python -B "$SRC/meter.py"` to the
second Java command. The [meter](meter.py) polls the Windows peak working
set counter for the child JVM. Use an equivalent OS measurement on other
platforms and name it explicitly. The shell commands alone on POSIX only
reproduce the correctness checks and internal timers. Keep each output set
separate. Never replace the frozen protocol with a new pin. A pin records the
current candidate and checks for intervening changes, including the jar
whose timestamps may vary across builds.

[qualify.py](qualify.py) checks all expected and emitted history labels,
open-loop advantage, agreement with the exact optimum and dual bound,
posterior support and errors, counter limits, and refusal classes. It replays
the selected subpolicy from every attainable decision history. A pass requires
all commands to succeed, all 89 cases and all adverse probes. See the
[Stage 2 results](../../docs/POMDP_STAGE2.md).

### Reading the trace

- C records contain case ID, preflight, optimization and fixed-policy work
  triples (nodes, cells, visits), fixed return, five times in ns (parse,
  preparation, DEC-01 within preparation, optimization, fixed evaluation),
  DEC-01 entries, cells, operations and two correction counts (DEC-01, channel).
- N records contain history, value, selected action (−1 at leaves), runner-up,
  small-gap flag and belief. The initial history is r. Each child appends
  `/action.report`. A records give history, action, Q and the ordered masses.
  An F record is an unexpected refusal on the valid panel.
- In metrics.json, each exact gain equals replayed return minus the best
  fixed action sequence. The certified gap uses the checked dual upper bound.
  The regret field uses the exact optimum. Keep them distinct.

## Reproduce the Stage 3 hold

Use a separate empty OUT and the preserved Stage 2 directory OLD with
its exact inputs.json, pin.json, candidate.jar, cases.json, inputs.txt,
reference.json and adverse.txt. Use the Stage 1 versions and runtime CP
above. Regenerate the stationary external.txt in OUT with incremental.R
or use the complete captured Stage 3 transcript. The signed Figaro jar
and frozen test candidate are separate artifacts. Do not recompile or
replace the test jar for an identity check.

```sh
set -eu
python -B "$SRC/confirm.py" lock "$OLD" "$OUT"
python -B "$SRC/confirm.py" open "$OLD" "$OUT"
python -B "$SRC/confirm.py" references "$OLD" "$OUT"
MAIN=com.cra.figaro.test.modernization.QualifyBeliefs
java -XX:-UsePerfData -Xmx1g -Xss6m -cp "$OLD/candidate.jar:$CP" "$MAIN" --adverse > "$OUT/adverse.txt"
java -XX:-UsePerfData -Xmx1g -Xss6m -cp "$OLD/candidate.jar:$CP" "$MAIN" "$OUT/reject.txt" "$OUT/reject-out.txt"
java -XX:-UsePerfData -Xmx1g -Xss6m -cp "$OLD/candidate.jar:$CP" "$MAIN" "$OUT/panel.txt" "$OUT/candidate.txt"
python -B "$SRC/confirm_check.py" "$OLD" "$OUT"
```

Use UTF-8, the platform classpath separator and the Stage 2 measurement
instructions for the last JVM invocation. Check both SHA-256 values printed
by lock and open against the [results](../../docs/POMDP_STAGE3.md) before
scoring. The final command exits **1** with three failed models on this
frozen version. Preserve the failure and confirmation.json. A zero exit,
different case set or missing results require investigation.

The [generator](confirmation_models.py) and [lock driver](confirm.py)
use only the designated seeds. The [checker](confirm_check.py) records
all failures, ambiguous choices, forward returns and work. The Stage 3
inputs are now regression data. A new confirmation requires new inputs.

## Reproduce the numerical repair

Read the [protocol](../../docs/POMDP_REPAIR_PROTOCOL.md), [recheck](../../docs/POMDP_RECHECK.md)
and [pins and results](../../docs/POMDP_REPAIR.md). Use the original OLD and
OUT above, an empty D and the original Stage 3 archive. Keep the original
candidate and the new bounded.jar separate. A source rebuild can differ
in jar timestamps. The identity checks require the preserved binary.

1. Run repair_analysis.py OLD OUT ARCHIVE D. Compile and run ProductCheck.scala.
   Run repair_harness.py D/QualifyBeliefs.scala and compile this copy with
   BeliefProbe.scala and MassSearch.scala using Stage 2 flags. Verify the jar
   digest before using repair_lock.py pin OLD OUT D. Repeat the external and
   graph comparisons. Copy the sealed Stage 3 panel inputs into D/retained,
   including invalid.json and reject.txt. Use the Stage 3 transport commands
   on that panel, saving fresh traces for bounded.jar and the original
   baseline in D/baseline.txt. Run confirm_check.py OLD D/retained, then
   repair_lock.py check OLD OUT D. Keep captured stdout and exit status in
   gate.log as JSON with keys stdout and exit. Preserve D/external.txt.
2. Create D/holdout. Run repair_confirm.py with lock, open, reference and
   verify in order, each followed by OLD OUT D. Use the same JVM commands
   with bounded.jar, D/holdout/panel.txt and OUT/reject.txt, writing
   candidate.txt, adverse.txt and reject-out.txt inside D/holdout. Score
   with repair_confirm.py score OLD OUT D. This historical run exits 1
   from fraction parsing. Preserve it. The replay pins that original result
   including timings. New raw runs cannot replace the archived traces.
3. On a copy of the pinned R1 evidence, run repair_replay.py OLD OUT D and
   record replay.log as for the gate. Create D/final. Repeat step 2 using
   recheck.py and D/final instead of repair_confirm.py and D/holdout.
   The final command must exit zero. Check result.json, including all
   failures, ambiguity, logical work and per-panel summaries. Use new
   evidence directories for each revision.

## Reproduce adaptive confirmation

Use [A1](../../docs/POMDP_ADAPTIVE_PROTOCOL.md) and its [results](../../docs/POMDP_ADAPTIVE.md).
Keep OLD and OUT from Stage 3, the complete repair directory REF, its
archive ZIP and an empty work directory D. Use the pinned jars for identity
checks. Source rebuilds can differ in jar metadata. Never regenerate a pin
to clear a failed comparison.

1. Record graph.log and external.txt from the original independent controls.
   Run adaptive_controls.py OLD OUT REF ZIP D. Compile FilterCheck.scala
   and Filtered.scala with BeliefProbe.scala and run FilterCheck on D/pairs.txt.
   Run adaptive_build.py D. Compile D/Adaptive.scala and D/QualifyBeliefs.scala
   with Filtered.scala and BeliefProbe.scala using the same Scala and Java flags.
2. For adaptive_gate.py use modes pin, stage, qualify, validate in order.
   For adaptive_confirm.py use lock, open, reference, verify, score after
   qualification. Each mode takes OLD OUT REF D after its name. Create
   D/retained and D/final before their respective stages. The drivers also
   verify archived JSON command logs, so retain the original inputs and
   measured timing records alongside any independent rebuilds.
3. Before qualify and score, run the Stage 3 transport on that stage's
   panel.txt. Save the two refusal outputs, then exact, candidate, candidate2,
   exact2, exact3, candidate3 traces with the .txt suffix. Use the repair jar
   for exact and the A1 jar for candidate. Capture meter.py output. Run
   one separate adaptive pass with -Dfigaro.test.precisionCounts=true,
   saving counts.txt and stderr. Counts are ordered by model, optimization
   then fixed evaluation, with fast arithmetic, wide arithmetic, fast ratios
   and wide ratios. See adaptive_gate.py for log names and result files.
   The archive replay script verifies the pinned results without retiming.

## Reproduce precision selection at initialization

Read [S1](../../docs/POMDP_SELECTION_PROTOCOL.md) and its
[decision](../../docs/POMDP_SELECTION.md). The selection study uses OLD,
OUT, REF as above, the complete A1 evidence directory A and a new D.
Pass those five directories in order after each driver mode. Use original
bytes for identity checks. The archived replay script rescored the retained
traces with their measured timings. Recompiled jars or retimed runs must
remain separate from the frozen originals.

1. Repeat the arithmetic, R and graph controls. Run selection_study.py
   controls with the A1 archive as an additional argument. For matched
   use open, reference, verify and score. Run the original exact and
   adaptive jars between verify and score.
2. Run selection_build.py A D. Compile D/BeliefProbe.scala, D/Adaptive.scala,
   D/QualifyBeliefs.scala, Selection.scala, MassSearch.scala and Filtered.scala
   together with the Stage 2 flags. For retained use selection_gate.py
   pin, open, verify and score. Use all three jars between verify and score.
3. For final use selection_confirm.py lock, open and reference. The last
   command historically exited 1 on a duplicate exclusive write. Preserve
   its original finalOracle.log and results. On copies of those inputs
   use selection_resume.py lock, reference, verify and score. The separate
   oracleReplay directory must produce identical answers before JVM runs.
   The original sealed panel and scorer remain binding.

Use the protocol order and meter.py, with .txt outputs named exact1,
adaptive1, selector1 and so on for each round. Copy selector1.txt to
candidate.txt for the original scorer. Capture a separate diagnostic run
with -Dfigaro.test.routes=true in routes.txt and its stderr in the Routes
log for the corresponding panel. Preserve all independent comparator and
refusal outputs. The manifest includes command vectors, software versions,
source hashes and branch-specific input locks for exact replay.

## What is frozen

- [Manifest](manifest.json) and [SHA-256](manifest.sha256) pin the exact cases,
  protocol and sources using LF. Compare the digest to the Stage 1 report.
  The creation option is only for a new freeze in a clean location.
- [Fixtures](fixtures.py) encode fractions as strings. [Tiny](tiny.py)
  scores full plans and builds unpruned vectors. [The LP](sequence_lp.py)
  builds unnormalized path coefficients, solves and verifies dual inequalities.
  [Controls](controls.py) independently condition and back up all actions.
  Histories use slash-separated zero-based action.report pairs.
- [Incremental pruning](incremental.R) and [graph controls](GraphControls.scala)
  encode their inputs independently. [Boundaries](boundaries.py) checks
  arithmetic and work examples. [Audit](audit.py) summarizes recorded results
  and checks clear choices. It is a reporting tool outside the solver freeze.
- [Qualification](qualification.py) supplies only Stage 2. It cannot supply
  the independent Stage 3 panel. Never regenerate a freeze to clear a mismatch.

[Planning](../../docs/RESEARCH_REFERENCES.md#pomdp-01) ·
[Independent controls](../../docs/RESEARCH_REFERENCES.md#pomdp-02)

## Always-adaptive review

With the same Python dependencies, run `python -B canon.py` for the normalization
controls. [Holdout definitions](independent.py) and the [binary recurrence adapter](checked.py)
record the independent confirmation inputs and treatment of adjusted rows.
These are research controls, separate from the compiled library.
