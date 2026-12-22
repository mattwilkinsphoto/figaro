# DEC-03 · Finite-horizon POMDP public API

**Unreleased candidate. [Always-adaptive integration review](POMDP_INTEGRATION.md) in progress.** The [planner](../Figaro/src/main/scala/com/cra/figaro/library/decision/FiniteHorizonPOMDP.scala) is
available in this source tree under `com.cra.figaro.library.decision`.
Build this revision to try the examples. Figaro 7.6.0 does not contain
these calls. See the [earlier selector results and cost decision](#stage-3-promotion-review).

## Overview

Use this planner when a decision changes what you can learn before the next
decision. You know the model and starting probabilities. You can see the
actions taken and the reports received, while the actual state stays hidden.

Suppose a part is in the left or right bin with equal probability. A correct
guess earns one unit. You may spend 0.20 to inspect before guessing. The
inspector names the correct bin 75% of the time. Waiting is free and produces
no information. Which action should you take, and how should you respond?

**Inspect, then guess the reported bin.** This earns 0.75 − 0.20 = 0.55 in
expectation. Waiting earns 0.50. If inspection costs 0.30, wait. At 0.25 both
plans earn 0.50. This is the [inspection control](../tools/finite-pomdp/fixtures.py)
with names added to its actions and reports.

For a known state use the existing [finite-horizon MDP](FINITE_HORIZON_MDP.md).
Averaging decisions made with knowledge of the correct bin would incorrectly
promise a payoff of one before inspection.

## Quick start in three steps

Use the Scala snippets in order. State indices 0 and 1 denote left
and right. Each transition row lists both successors, including zeros.

### 1. Declare actions and the reports they can produce

```scala
import com.cra.figaro.library.decision.{FiniteHorizon as M, FiniteHorizonPOMDP as P}

val quiet = Vector(Vector(1.0), Vector(1.0))
def stay(first: Double, second: Double) = Vector(
  Vector(M.Edge(0, 1.0, first),  M.Edge(1, 0.0, first)),
  Vector(M.Edge(0, 0.0, second), M.Edge(1, 1.0, second))
)
val inspect = P.Action("inspect", stay(-0.20, -0.20), Vector("L", "R"),
                       Vector(Vector(.75, .25), Vector(.25, .75)))
val waitAction = P.Action("wait", stay(0, 0), Vector("none"), quiet)
val guesses = Vector(
  P.Action("left",  stay(1, 0), Vector("done"), quiet),
  P.Action("right", stay(0, 1), Vector("done"), quiet)
)
```

An inspection leaves the bin unchanged. Its first likelihood row means that
when the **successor** is left, the report is L with probability 0.75 and R
with probability 0.25. A certain single report such as `none` carries no
information. A possible silence with state-dependent likelihood can be informative.

### 2. Build once and solve from the supplied prior

```scala
val limits = P.Limits(nodes = 100, cells = 200, visits = 500)
val model = P.build(Vector(.5, .5), Vector(Vector(inspect, waitAction), guesses),
                    discount = 1.0, salvage = Vector(0.0, 0.0), limits = limits)
val optimum = model.flatMap(_.solve())
val recommendation = optimum.map(s => (s.root.action, s.expected))
// Right((Some("inspect"), 0.55))
```

### 3. After taking the recommended action, follow the actual report

```scala
val afterL = optimum.flatMap(_.root.follow("inspect", "L"))
val next = afterL.map(n => (n.belief.probabilities, n.action, n.value))
// Right((Vector(0.75, 0.25), Some("left"), 0.75))
val finished = afterL.flatMap(_.follow("left", "done")).map(_.action)
// Right(None)
```

The 0.75 is the value **from the second decision onward**. The inspection
cost has already been incurred. The final report leads to a leaf with no
further action. Keep the original node if another independent run starts.

## Three common patterns

### Predict reports and update without committing to a policy

```scala
val forecast = model.flatMap(_.start.predict("inspect"))
val signals = forecast.map(_.reports)
val updated = forecast.flatMap(_.observe("R")).map(_.probabilities)
// Right(Vector(0.25, 0.75))

val afterWait = optimum.flatMap(_.root.belief.predict("wait"))
                     .flatMap(_.observe("none"))
val remaining = afterWait.flatMap(b =>
  P.build(b.probabilities, Vector(guesses), 1.0, Vector(0.0, 0.0), limits))
val revised = remaining.flatMap(_.solve()).map(_.expected) // Right(0.5)
```

Each inspection report has probability 0.5. If you waited instead, the
`none` report leaves the prior unchanged. This example explicitly rebuilds
the remaining one-stage problem. Its stage numbers restart at zero. Only
use remaining actions and future payoffs. Copying a displayed posterior
into a new model introduces a binary64 rounding boundary. Prefer following
a valid stored branch when executing the planned policy.

### Compare a fixed conditional policy with the optimum

```scala
val baseline = P.Plan("wait", Map("none" -> P.Plan("left", Map.empty)))
val gain = for {
  m <- model
  fixed <- m.evaluate(Some(baseline))
  best <- m.solve()
} yield best.expected - fixed.expected  // approximately 0.05

val replay = for {
  m <- model
  best <- m.solve()
  fixed <- m.evaluate(best.policy)
} yield fixed.expected // Right(0.55)
```

Here the action after waiting is always left. To prescribe different
second actions after inspection, use
`P.Plan("inspect", Map("L" -> P.Plan("left", Map.empty), "R" -> P.Plan("right", Map.empty)))`.
The last decision has no policy children. Its reports still lead to
terminal result nodes.

### Inspect close choices, costs and failures

```scala
val details = optimum.map(s => (s.root.comparison, s.work))
val capacity = model.map(_.diagnostics.required)
val strategy = model.map(_.diagnostics.arithmetic)

def describe(outcome: P.Result[P.Node]): String = outcome match {
  case Right(n) => n.action.getOrElse("finished")
  case Left(P.Failure.Impossible(t, a, y)) => s"Review report $y after $a at $t"
  case Left(P.Failure.Numerical(reason)) => s"Review numeric range: $reason"
  case Left(P.Failure.Limit(reason)) => s"Review model size: $reason"
  case Left(P.Failure.Unsupported(reason)) => s"Review assumptions: $reason"
  case Left(P.Failure.Invalid(reason)) => s"Review input: $reason"
}
val response = describe(afterL) // "left"
```

For the inspection model, the root scores are 0.55 and 0.50. The runner-up
is wait. The conservative work requirement is 10 nodes, 20 belief entries
and 76 visits. The integrated search used 10, 20 and 60, respectively.
The selected arithmetic was adaptive. These figures come from the archived
`inspect1d5` control. The [public tests](../Figaro/src/test/scala/com/cra/figaro/test/modernization/FiniteHorizonPOMDPTest.scala) check these results.

## Scala contract

The following signatures summarize the factory and its return types. Output traits stand for immutable, library-created views.
Only inputs and small value records have public constructors. Import the two
modules by alias to avoid confusing their actions and policies.

```scala
import com.cra.figaro.library.decision.FiniteHorizon as M

object FiniteHorizonPOMDP {
  enum Failure {
    case Invalid(reason: String)
    case Unsupported(reason: String)
    case Limit(reason: String)
    case Numerical(reason: String)
    case Impossible(stage: Int, action: String, report: String)
  }
  type Result[A] = Either[Failure, A]

  final case class Limits(nodes: Long, cells: Long, visits: Long)
  final case class Work(nodes: Long, cells: Long, visits: Long)
  final case class Action(id: String, transitions: Vector[Vector[M.Edge]],
                          labels: Vector[String], likelihoods: Vector[Vector[Double]])
  final case class Plan(action: String, branches: Map[String, Plan])
  final case class Report(label: String, probability: Double)
  final case class Score(action: String, q: Double)
  final case class ChannelCorrection(stage: Int, action: String, successor: Int,
                                     rowSum: Double, maxChange: Double)
  enum Arithmetic { case ExactIntermediates, Adaptive }

  def build(initial: Vector[Double], stages: Vector[Vector[Action]], discount: Double,
            salvage: Vector[Double], limits: Limits): Result[Model]

  sealed trait Model {
    def horizon: Int
    def start: Belief
    def diagnostics: Diagnostics
    def solve(): Result[Solution]
    def evaluate(policy: Option[Plan]): Result[Solution]
  }
  sealed trait Diagnostics {
    def limits: Limits
    def required: Work
    def construction: M.Work
    def corrections: Vector[M.Correction]
    def channelCorrections: Vector[ChannelCorrection]
    def arithmetic: Arithmetic
    def maxFractionBits: Int
  }
  sealed trait Belief {
    def stage: Int
    def probabilities: Vector[Double]
    def predict(action: String): Result[Forecast]
  }
  sealed trait Forecast {
    def predicted: Vector[Double]
    def reports: Vector[Report]
    def observe(report: String): Result[Belief]
    def work: Work
  }
  sealed trait Solution {
    def root: Node
    def expected: Double
    def policy: Option[Plan]
    def work: Work
  }
  sealed trait Node {
    def stage: Int
    def belief: Belief
    def value: Double
    def action: Option[String]
    def comparison: Option[Comparison]
    def reports: Vector[Report]
    def follow(taken: String, report: String): Result[Node]
  }
  sealed trait Comparison {
    def scores: Vector[Score]
    def runnerUp: Option[Score]
    def nearTie: Boolean
  }
}
```

## API reference

| Operation | Parameters and successful result | Example |
| --- | --- | --- |
| `build` | Initial state probabilities, ordered stage menus, discount in [0,1], horizon salvage by state and explicit limits. Returns a validated immutable model after preflight. | Step 2 |
| `Model.solve()` | No arguments. Optimizes from this prior through the whole horizon. Returns the chosen policy, executable tree, alternatives and work. | `model.flatMap(_.solve())` |
| `Model.evaluate(policy)` | A complete conditional plan wrapped in Some, or None only at horizon zero. Returns its expected value, executable tree and work, with no counterfactual scores. | `model.flatMap(_.evaluate(Some(baseline)))` |
| `Belief.predict(action)` | Legal stage action ID. Returns the next-state marginal, ordered report probabilities, cached updates and structural work for one step, without optimization. | `model.flatMap(_.start.predict("wait"))` |
| `Forecast.observe(report)` | A known report label for this forecast. Returns the next model-bound belief for positive evidence. Reading the same forecast twice does not consume evidence. | `forecast.flatMap(_.observe("L"))` |
| `Node.follow(taken, report)` | Actual action ID and observed report on the prescribed branch. Returns the next stored node, including the final leaf. No filtering or optimization is run again. | Step 3 |

### Input records

- **Action.** The stage vector defines a common ordered menu. Each ID is
  nonempty, unique in that stage and case-sensitive. For S states,
  `transitions(i)(j)` is an existing `FiniteHorizon.Edge` with `to == j`,
  transition probability and finite immediate reward. Each of the S rows
  contains S edges. Exactly zero entries must be present. Each successor
  has one likelihood row indexed by the action's ordered, unique, nonempty
  report labels. Labels may recur under other actions or stages.
- **Plan.** The action is a legal ID at that history. The immutable map
  keys are report labels, never state IDs. At each nonfinal decision include
  exactly one child for each positive report under the selected action and
  no zero-mass branches. Supply an empty map at the last decision. A map
  cannot recover duplicates a caller already overwrote. Check duplicates
  before converting external data to a map. Validate shape and reachable
  keys under the supplied model on every evaluation.
- **Limits.** Pass nonnegative Long counts. Hard limits still apply when a
  larger number is supplied. Lower limits can refuse an otherwise valid
  request. The new type keeps belief-tree budgets separate from DEC-01
  graph and construction budgets. No global settings are changed.

### Reading a result

| View | Fields and meaning |
| --- | --- |
| Model | `horizon` is the number of stage menus. `start` is the initial belief at stage 0. `diagnostics` is fixed at construction. |
| Diagnostics | `limits` is the caller request. `required` is the conservative full-tree bound. `construction` and `corrections` preserve DEC-01 counts and normalization records. `channelCorrections` identifies adjusted report rows by stage, action and successor with original total and largest absolute change. `arithmetic` and `maxFractionBits` record the selected path and largest reduced binary denominator exponent among canonical probabilities. |
| Belief and Forecast | `stage` identifies the next decision and `probabilities` follows state order. `predicted` is the successor distribution before conditioning. `reports` lists label and conditional probability in input order, including zeros. A successful observation advances exactly one stage. |
| Solution | `expected == root.value`. `policy` is reusable input to evaluate. `work` reports actual traversal with one validation charge. A fixed evaluation never installs or replaces an optimal plan. |
| Node | `stage == belief.stage` and `value` is local to this history. The model-bound `belief` can predict any legal action at this node. `action` is the optimized or prescribed ID. `reports` belongs only to that action. At H the node has expected salvage, empty reports, no action and no comparison. |
| Comparison | Available only at optimized decision nodes. `scores` contains each ID and its Q in menu order, assuming optimal continuation. `runnerUp` is the second entry after stable descending ranking, or None for one action. `nearTie` is false with one action. A fixed-policy node has no comparison, even if other legal actions exist. |
| Work | `nodes` includes the root and leaves. `cells` counts belief entries. `visits` counts transition/reward pairs and observation cells. Forecast work is incremental. Reading cached views adds no model visits. |

## Timing and execution rules

At time t choose an action using past reports, transition from i to j,
accrue its hidden reward once, then observe a symbol drawn from the row
for j. Apply gamma once to the continuation. Include a prior signal in
the initial belief once. At H pay salvage once. A final observation may
change conditional salvage but cannot change the preceding choice after
the fact. At gamma zero still validate and compute later branches. At H
zero both solve and evaluate(None) return expected salvage with no action.
See the [equations](FINITE_HORIZON_POMDP_PLAN.md#reference-equations).

Keep these two ways of advancing separate.

| Situation | Correct operation | Why |
| --- | --- | --- |
| Took the prescribed action | `node.follow(taken, report)` | Uses the stored continuation for this history. The action check prevents a shared label from selecting the wrong branch. |
| Took another legal action | Use `node.belief.predict(actual)` and observe the report. Build the remaining problem to optimize again. | Alternative Q scores describe hypothetical continuations. Only the selected plan is executable. |
| Have no solved policy | Chain forecast and observation from `model.start` for each actual action and report. | A forecast needs one stage of tables and no search tree. |
| Need a belief after several prior actions | Use `node.belief` on a stored branch or the Belief returned by the last forecast. For a deliberate rebuild supply `belief.probabilities`. | No arbitrary vector is accepted as a continuation token. |

Forecast and node views are immutable. At the same history, prediction and
conditioning must agree with the optimized and fixed-policy traces for the
same action. Share the model-bound belief with its node. Retain unrounded joint masses internally across chained updates.
Never derive the next internal belief from a displayed rounded vector. A
forecast is bound to its originating model, action and stage. The caller
must associate external reports with the correct forecast. The API cannot
detect a mistimed report if its label also happens to be valid.

## Failures and gotchas

All fallible operations return `Either[Failure, A]`. No partial optimum,
uniform fallback, silent evidence replacement or sampled recovery.

| Failure | Examples and response |
| --- | --- |
| Invalid | Nulls, malformed tables, invalid IDs, wrong successor order, unknown report, incomplete plan, action after H or a follow call naming a different action. Correct the request. |
| Unsupported | Unsupported information contract at an adapter boundary. The public shape excludes state-specific menus, revealed utility and early terminals by construction. The original raw adapter refusal tests remain mandatory. |
| Impossible | The action and report are known, but no positive path generated that report. Forecast and node display zero. Conditioning or following returns the stage, action and label. Check the model and evidence. |
| Numerical | Loss of a positive contribution, underflow, overflow or failed probability accounting. Treat it as a numerical failure even if a different path survives. |
| Limit | A dimension, preflight bound or structural accounting limit is exceeded. Report the resource, required count and effective limit in the reason. Reduce the model or revise a lower caller limit within the hard ceiling. |

Check the action and stage before looking up the report. Check the report
label before its mass. A zero-probability label is different from an unknown
label. For example, in the [silence control](../tools/finite-pomdp/fixtures.py)
the three probabilities are 0.5, 0.5 and 0. The first two symbols give
different posteriors. The third is impossible. A fourth is invalid.

Validate all probability rows including unreachable ones. Require finite
entries in [0, 1 + 1e−12], positive totals and absolute sum error at most
1e−12. Normalize once inside tolerance, report corrections and refuse any
lost positive support. No pruning threshold. Use the existing DEC-01
canonicalization with a separate raw-to-canonical support check. Avoid
accepting an already canonical MDP as the sole input because the original
dense rows and their zeros are then unavailable.

The first exact computed maximum wins. Do not use a tolerance to pick
a winner. Mark a close comparison when the top two returned scores differ
by at most `2e-10 × (1 + max(abs(best), abs(second)))` using overflow-safe
arithmetic. This flag is advisory. The [validation gates](POMDP_VALIDATION_V1.md)
also check independent reference gaps and policy regret. Finite input
precision can erase distinctions even with exact intermediates.

## Capacity and accounting

The [hard ceilings](FINITE_HORIZON_POMDP_PLAN.md#proposed-capacity-envelope)
remain 8 states, 4 actions per stage, 4 reports per action and 6 stages,
with 50,000 nodes, 400,000 belief entries and 5,000,000 visits. They cannot
all be reached simultaneously. Check shapes and conservative work using
checked integers before search or expensive model allocation. Validate
all data before returning a model. The same full bound applies to fixed
plans and prediction-only use of a built model in this first version.

For N current histories, the next depth has at most N times the sum of
report counts across actions. Start at one and include zero-probability
branches in preflight. For an action with O symbols charge S² + S×O visits
for validation and again per expanded decision history. Count actual
canonical transition edges during execution. Keep DEC-01 construction
separate. Construction rearranges immutable row references. The support check
compares each original edge with the canonical row in successor order.

For a single forecast charge one parent and each positive child, S cells
per node and at most S² + S×O additional visits. Cache each positive
posterior once. Repeated requests are separate operations, without a
lifetime work guarantee. Validate fixed plans against bounded depth and
branch counts before descending. The figures bound logical work. They
provide no hard memory or latency guarantee.

## Arithmetic on this branch

All models start with adaptive arithmetic. Operations that cannot certify
an exact binary64 intermediate escalate to exact arithmetic. The returned
Double still has finite precision. The width diagnostic describes canonical
probabilities after normalization. It no longer selects a strategy.
The following two sections preserve the history of the earlier selector.
See [the follow-up results](POMDP_INTEGRATION.md) for this implementation.

## Stage 2 integration checks

The six example blocks ran together as a separately compiled Scala 3.9.0
consumer against a local JAR built from the full library sources on Java 17.
The 11 example checks and eight POMDP tests passed. Seven existing
finite-horizon MDP tests and 70 tests in five filtering suites also passed.

The retained [selection panel](POMDP_SELECTION.md) checks for regressions.
It reuses prior answers and cannot establish independent confirmation.

| Public API check | Local result |
| --- | --- |
| Models, selected arithmetic, work, solve and fixed replay | 520 matched the archived traces, including 217 adaptive and 303 exact-intermediate models |
| Chained forecasts for every action | 18,701 forecasts over 35,285 reachable histories including leaves. All displayed beliefs and report probabilities matched. Conditioning refused 304 impossible reports. |
| Executable tree | 6,095 stored histories matched the archived choices, local values and beliefs. Ordered Q values and runner-up values matched on optimized decision nodes. |
| Adverse controls | The original adapter reproduced all 37 refusals. The public API reproduced the 34 expressible counterparts. State-specific menus, early terminals and reward feedback remain excluded by construction. |

A separate [object graph check](https://github.com/openjdk/jol) examined
six retained models, including small positive probabilities and long binary
significands. Each result held one node and one belief per selected history.
For example, Tiger at horizon four visited 1,555 histories and retained 31.
The first process-wide heap probe gave negative differences and was discarded.
Graph counts describe reachability only. Stage 3 measures process cost separately.

The archived replay checks public results on the winning tree and forecasts
on alternatives. It cannot inspect every discarded continuation score.
The [original validation criteria](POMDP_VALIDATION_V1.md) still apply.
The local JAR used the Scala compiler directly. Stage 3 below adds fresh confirmation and local compatibility checks.

## Stage 3 promotion review

**Hold promotion.** The planner passed the independent accuracy checks.
The rule that chooses arithmetic when building a model missed the
[predeclared cost criteria](POMDP_SELECTION_PROTOCOL.md). Neither a
change to inference defaults nor a switch of planner arithmetic follows
from this result.

### What the independent checks covered

We froze the Stage 2 source, JAR and test harness before replaying 520 models.
We then locked a separate generator and the retained results before opening
124 new models. Seeds 3031000–3031047 cover 16 tiny, 16 informative-silence
and 16 asymmetric time-varying models. Four cases each test cancellation,
subnormal signals, delayed utility and arithmetic boundaries. Twelve new
designs (3031100–3031111) each use the same five precision grids as the
[original selection experiment](POMDP_SELECTION.md). All 644 tables are
distinct in both rational and binary64 representations.

A test-only observer recorded every action before losing alternatives were
discarded. We checked those values with the [frozen scoring rules](POMDP_VALIDATION_V1.md),
including LP bounds, independent rational backups, forward replay and a
separate check on the actual binary inputs. The public JAR separately
replayed stored plans and forecasts across all positive histories. The
timed runs used no observer. A supplemental comparison of full traces
under both forced arithmetic strategies also matched the selector.

| Check | Fresh | Combined |
| --- | ---: | ---: |
| Models passing | 124/124 | 644/644 |
| Reachable histories including leaves | 5,190 | 40,475 |
| Action scores | 2,916 | 21,617 |
| Clear choices matching the reference | 1,415 | 10,458 |
| Exact ties / additional near ties | 2 / 1 | 31 / 34 |
| Rare positive / impossible reports | 4 / 8 | 25 / 312 |
| Models exhaustively enumerated within the cap | 124 | 611 |
| Improvement / loss versus best open-loop plan | 14 / 0 | 188 / 0 |

The largest posterior L1 error was below 1.56 × 10⁻¹⁶. All three
cancellation controls remained in the panel. The subnormal report recovered
the posterior (0.375, 0.625). Inspection was preferable at cost 0.20 and
waiting at 0.30. All 37 original refusal probes were retained, including
three excluded by the public types. Nine separately encoded stationary
problems agreed with the R comparator. Computational independence here
does not imply external peer review.

### Why the timing result blocks promotion

Each strategy ran in three fresh JVMs with the same shuffled order, a 1 GiB
heap and rotating strategy order. Workflow time sums model preparation,
optimization and fixed-policy replay once per model. The table reports
medians of workflow totals and of per-run medians for preparation and solve.
Wall time and peak working set cover the whole process. The latter includes
JVM overhead and cannot be interpreted as retained model size.

| Strategy | Fresh ms | All ms | All prepare µs | All solve µs | Wall s | Peak MiB |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| Exact intermediates | 1,194.7 | 8,346.4 | 749 | 4,332 | 9.71 | 817.0 |
| Always adaptive | 1,076.5 | 6,302.9 | 630 | 1,201 | 8.02 | 822.2 |
| Select once per model | 1,284.2 | 8,174.1 | 754 | 2,228 | 9.83 | 790.4 |

Selection took 19.3% longer than the faster fixed strategy on fresh models.
It needed to save at least 10% and beat both fixed strategies in two of
three rounds. It won zero. Relative to exact arithmetic, overhead exceeded
the 10% limit on the 12-bit, 24-bit and decimal grids (67.4%, 12.2% and
28.4%). On all models combined selection was 2.1% faster than exact.

The strongest evidence for keeping selection is the five-bit grid, where
selection took only 14.5% of exact time. Always-adaptive was faster still
on that grid. The selector chose adaptive on 38 fresh models, including
all 12 five-bit variants. It chose exact on all other matched grids. The
12-bit comparison therefore used the same arithmetic on those models.
Differences may include JVM warm-up, allocation, scheduling and effects
from surrounding models. This experiment cannot isolate a cause or
establish that the selector check itself accounts for the penalty.

### Disposition

Keep the frozen candidate out of a release. Review a simpler always-adaptive
candidate with exact escalation and the exact-only reference as a control.
Require a new freeze and fresh independent confirmation before changing
the implementation. Do not reuse these data to tune the threshold.

Local checks passed for 99 tests, six guide snippets, ten isolated consumer
programs and TASTy comparisons against 7.5.0 and 7.6.0, including older
filter clients. These used a directly compiled library JAR. Full branch CI,
sbt packaging, the complete compatibility matrix and publication acceptance
are outstanding. The build version and existing inference behavior are unchanged.

## Review decisions and remaining risks

| Approved decision | Why and what remains |
| --- | --- |
| Add a sibling `FiniteHorizonPOMDP` | Preserve the existing MDP entry points and use their Edge, Work and Correction types. Avoid hidden-state queries and dispatch based on model shape. A separate failure enum adds Impossible without altering DEC-01 pattern matches. |
| Accept action-centered dense rows and named reports | One shared menu and one alphabet per action make alignment explicit. This rules out the common error of choosing legal actions by hidden state. Validate row-to-index correspondence and ordering in the adapter. |
| Separate forecasting from plan execution | [POMDPs.jl](https://juliapomdp.github.io/POMDPs.jl/stable/api/) documents updating a belief with the actual action and report. [Hahsler and Cassandra](https://journal.r-project.org/articles/RJ-2024-021/) describe finite-horizon policy trees. The candidate offers both operations while keeping the plan tied to one starting belief. |
| Retain only chosen executable branches | Preserve ordered alternative scores for comparison. Avoid exposing the entire search tree or implying support for arbitrary priors. Confirm that losing branches can be discarded without changing work or scores. Measure retained heap for unrounded belief snapshots, including long-significand and tiny probabilities. |
| Expose arithmetic diagnostics only | The [test-only selector](POMDP_SELECTION.md) narrowly cleared the initial cost threshold. The integrated selector failed fresh confirmation. Always-adaptive was faster over the combined panel. Keep the cutoff internal and retain the exact implementation as the comparator. No public speed guarantee or precision knob. |

### Requirements before any production promotion

1. **Keep the approved scope.** The planner adds no graph callbacks,
   automatic replanning, sensor selection, QoI calibration, VoI optimization,
   continuous models or solver fallback. Existing stopping and defaults stay unchanged.
2. **Retain the public boundary tests.** Check the same examples against
   the release package. Preserve coverage of report labels and successor
   ordering, corrections, structural zeros, tiny probabilities, zero horizon
   and discount, policy shape, actual action checks, final observations,
   unrounded updates, arithmetic diagnostics and work limits.
3. **Requalify the implementation.** Retain all 520 models, 37 refusals,
   original numerical gates, both arithmetic paths and adverse cases.
   Use a test-only observer to check discarded branches. Require fresh
   independent confirmation on a frozen production candidate, measured
   cost including preparation, DEC-01 and filtering regressions, CI and
   packaged-consumer acceptance. A passing prototype alone cannot authorize
   a release.

[Research basis](RESEARCH_REFERENCES.md#pomdp-01) ·
[Validation and reuse](RESEARCH_REFERENCES.md#pomdp-02) ·
[Related MDP guide](FINITE_HORIZON_MDP.md)
