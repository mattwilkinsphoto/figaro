# Figaro | Finite-horizon Value of Information API

**[Install Figaro 7.8.0 from Maven Central](MAVEN_CENTRAL.md#consumer-quick-start).** The published 7.7.0 planner does not include this helper.
[Implementation](../Figaro/src/main/scala/com/cra/figaro/library/decision/ValueOfInformation.scala) · [Planner](FINITE_HORIZON_POMDP_API.md) · [Research provenance](RESEARCH_REFERENCES.md#voi-01)

## Overview

Should we pay for a report now, and what should we do after it arrives? These are different decisions. A reliable signal might arrive too late. A cheaper one might reverse a critical response in a particular context. A useful comparison needs the later actions as well as the acquisition price.

The API provides one optional entry point, `ValueOfInformation.compare(request)`. It derives matched experiments from one immutable model, freezes both nominal strategies, replays them under the supplied channels and explains the result. It never performs the acquisition. All planning stays with `FiniteHorizonPOMDP` (P) and its existing `FiniteHorizon` (M) edge type.

**Use the planner directly (7.7.0 or later)** for the nominal action choice or a first-action Q difference. Call `P.build(...).flatMap(_.solve())` and read `solution.root.comparison`. The winning plan is available through `solution.policy`. Comparing the two complete responses after the channel changes is the main reason to add this helper.

## Quick start in three steps

Run `sbt console` in an application using Figaro 7.8.0 or `sbt "figaro / console"` from the `v7.8.0` checkout. Paste the snippets in order. The example adapts the published two-bin control. Waiting comes first to show that the ID selects inspection. Correct placement earns one unit. The 0.20 fee already appears in the supplied rewards. The observation refers to the successor state.

### 1. Describe one decision problem

```scala
import com.cra.figaro.library.decision.{
  FiniteHorizon as M, FiniteHorizonPOMDP as P, ValueOfInformation as V
}

def stay(a: Double, b: Double) = Vector(
  Vector(M.Edge(0, 1.0, a), M.Edge(1, 0.0, a)),
  Vector(M.Edge(0, 0.0, b), M.Edge(1, 1.0, b))
)
val quiet = Vector(Vector(1.0), Vector(1.0))
val waitAction = P.Action("wait", stay(0, 0), Vector("none"), quiet)
val inspect = P.Action("inspect", stay(-0.20, -0.20), Vector("L", "R"),
                       Vector(Vector(.75, .25), Vector(.25, .75)))
val guesses = Vector(
  P.Action("left", stay(1, 0), Vector("done"), quiet),
  P.Action("right", stay(0, 1), Vector("done"), quiet)
)
val problem = V.Problem(Vector(.5, .5), Vector(Vector(waitAction, inspect), guesses),
                        discount = 1.0, salvage = Vector(0.0, 0.0))
```

### 2. Specify the comparison, economic threshold and work budgets

```scala
val request = V.Request(
  problem = problem, acquisition = "inspect",
  scope = V.Scope.NominalOnly,
  price = V.Price.IncludedFlatFee(0.20),
  criterion = V.Criterion("correct decisions per episode", 0.01),
  budget = V.Budget(perModel = P.Limits(100, 200, 500),
                    total = P.Limits(1000, 2000, 10000))
)
```

### 3. Read the raw choice and the comparison together

```scala
val result = V.compare(request)
val view = result.map(r => (r.nominal.chosen, r.nominal.net.value,
                            r.nominal.breakEven.map(_.value), r.screen))
```

The example selects inspection with a net gain of approximately +0.05, a break-even price of 0.25 and a screen of `Buy` **under nominal assumptions only**. No alternative channel was tested. A caller must handle `Left` before acting. Even on `Right`, inspect the scope and reasons first.

## API reference

### Comparison operation

`ValueOfInformation.compare(request: Request): Either[Failure, Report]`

The sole argument supplies all assumptions. There are no implicit budgets, acquisition indices, fee deductions, threshold defaults, automatic retries, shared mutable state or random draws. A successful comparison can be unfavorable, sensitive, inconclusive or unsupported. Invalid data and failed computation are explicit errors. The output records below describe read-only accessors. Pattern-match returned records. Only compare validates them, so treat user-constructed results as unverified. All collections are immutable Scala vectors unless stated otherwise. All real inputs and estimates use finite Double values.

| Input and fields in constructor order | Contract |
|---|---|
| `Request(problem: Problem, acquisition: String, scope: Scope, price: Price, criterion: Criterion, budget: Budget)` | A single named first-stage option. At least one alternative must remain. Other actions may themselves acquire information. |
| `Problem(initial: Vector[Double], stages: Vector[Vector[P.Action]], discount: Double, salvage: Vector[Double])` | Original build inputs, sufficient to derive every arm. A solved model alone cannot reconstruct the tables. |
| `Scope.NominalOnly` | Deliberate single-model analysis. The report must retain this qualifier. |
| `Scope.Against(channels: Vector[Channel])` | One to eight named alternatives in caller order, in addition to nominal. Empty is invalid. |
| `Channel(name: String, labels: Vector[String], likelihoods: Vector[Vector[Double]])` | Replace only the designated initial action's likelihoods. One row per successor in original order. Labels must exactly match the nominal vector in content and order. Names are unique, nonblank and case-sensitive. |
| `Price.Embedded` | Use supplied rewards unchanged. No separately identified price or break-even result. Use for bundled consequences, state-dependent payments or an unknown cost breakdown. |
| `Price.IncludedFlatFee(amount: Double)` | A nonnegative price already charged once. Require every initial acquisition edge reward, including zero-probability edges, to equal negative amount. Signed zeros compare equal. A mismatch is invalid. The caller certifies the economic interpretation. |
| `Criterion(unit: String, threshold: Double)` | Nonblank utility unit **per episode** and positive minimum consequential improvement in that same unit. Both are explicit. The same threshold caps regret. The study uses 0.01. |
| `Budget(perModel: P.Limits, total: P.Limits)` | Nonnegative nodes, cells and visits. The first limit applies to each model. The second caps the conservative combined search, evaluation and forecast reservation below. |

The model uses **2–8 joint states, 1–3 stages, 2–4 initial actions, 1–4 actions at later stages and 1–4 report labels per action**. Model hidden quality as part of the state, with a common menu at each stage. The qualification models combined up to four physical states and two quality modes. The helper sees joint tables and cannot infer or certify that decomposition. A caller supplies any joint channel explicitly. There is no independence assumption, source-fusion interface or hidden-state-specific menu.

For v1 require zero salvage, rewards constant across successors within each current-state/action row, reward range [−1, 1] in normalized utility units, and discount in [0, 1]. This retains the tested payoff form. It does not bound total return to one over multiple stages. All dense transition rows include every successor in index order, even at probability zero. Action IDs are unique within a stage. An ID can recur later. No trimming, relabeling, sorting, clipping or normalization outside the planner. Null, blank identifier, nonfinite input, dimension or alignment errors fail before a claim. Only the planner performs its documented probability corrections, which remain visible.

### Return contract

| Record or variant | Required fields and meaning |
|---|---|
| `Report` | `acquisition: String`, `criterion: Criterion`, `scope: Scope`, `price: Price`, `nominal: Nominal`, `scenarios: Vector[Scenario]`, `screen: Screen`, `reasons: Vector[Reason]`, `worst: Option[Worst]`, `usage: Usage`. Nominal is the first scenario, followed by all declared alternatives. |
| `Nominal` | `chosen: String`, `scores: Vector[P.Score]`, `nearTie: Boolean`, `full, acquire, masked, other: Double`, `gross, net, option: Estimate`, `breakEven: Option[Estimate]`, `acquirePlan, otherPlan: P.Plan`. The raw choice and ordered scores come from the full solver. Each plan carries all later responses by report. |
| `Estimate` | `value, allowance, lower, upper: Double`. Numerical screening interval only. It conveys neither sampling uncertainty nor a confidence level. Retain signed values and do not round before screening. |
| `Scenario` | `id: ScenarioId`, `optimal: Double`, `optimalPlan: P.Plan`, `nearTie: Boolean`, `acquire, other: Replay`, `net, chosenRegret: Option[Estimate]`. The optimum benchmarks regret. It must never supply a missing response. |
| `ScenarioId` | `Nominal` or `Alternative(name: String)`. The alternatives are deterministic assumptions without weights. |
| `Replay` | `Scored(expected: Double, regret: Estimate)` or `Unsupported(gaps: Vector[Gap])`. Keep the scored side even when its partner cannot be evaluated. |
| `Gap` | `history: Vector[Step]`, `stage: Int`, `action: String`, `missing, extra: Vector[String]`. History contains earlier `Step(action: String, report: String)` entries. Stage is zero-based. Return mismatches in model order, not concatenated path strings. |
| `Worst` | Three `Extremum(scenario: ScenarioId, value: Double)` entries for `minNetLower`, `maxAcquireRegretUpper`, `maxOtherRegretUpper`. Use first scenario on ties. Absent if any pair is unsupported. |
| `Screen` | `Buy`, `Decline`, `Sensitive`, `Inconclusive`, `Unsupported`. Decline means prefer the best other initial strategy. It need not mean waiting or avoiding all future sensing. |
| `Reason` | Typed explanations with affected scenario IDs. Include `NominalOnly`, `SupportMismatch`, `SignChange`, `MaterialityChange`, `RegretExceeded`, `RegretUnresolved`, `ThresholdOverlap`, `NumericalTie`, `SmallAdvantage` and `ResponseChanged` as applicable. For a changed response include the first differing reachable history and both action IDs when initial actions agree. Reasons explain the screen and never override it. |

The chosen nominal plan is the acquisition plan if the full winner is the acquisition, otherwise the best other plan. Require the corresponding plan to agree with the full optimizer, preserving menu order throughout. A scenario's net is absent unless both replays succeed. Its chosen regret is present exactly when the nominal winner is scorable. A response change may be harmless in a tie. Report it separately from consequential regret.

### Failure contract

`Left(Failure)` carries the failing operation, available usage and one of these typed causes. IDs and coordinates are structured data. Explanatory text is for readers.

| Cause | Caller response |
|---|---|
| `Invalid(field, reason)` | Correct malformed input, duplicate names, shifted columns, a missing acquisition, a fee mismatch or a nonpositive threshold. |
| `OutsideScope(feature)` | Use direct planner calls or redesign the problem for a valid smaller model. Examples include zero horizon, nonzero salvage, a transition-dependent reward or nine alternative channels. |
| `BudgetExceeded(resource, required, allowed)` | Report the preflight bound and explicit cap. No partial recommendation. |
| `Planner(operation, cause: P.Failure)` | Preserve the original planner failure and the operation's scenario, arm and history where available. No error-message matching. |
| `Inconsistent(detail)` | Stop on nonfinite derived arithmetic, unexplained support inconsistency, incompatible plans, materially negative regret or failed paired identities. Preserve diagnostic evidence. |

Use `Right` with `Unsupported` only for a well-formed scenario where a frozen plan has incompatible required branches. A planner error, including its own `P.Failure.Unsupported`, remains a failure. A malformed or incomplete request never yields a favorable partial report.

## Comparison semantics

1. Solve **Full** on the original problem. Preserve the first computed maximum in menu order and the planner's numerical near-tie flag.
2. Solve **Acquire** with only the designated initial action. Solve **Masked** with that same action and a single certain dummy report in every successor state. The price, transition, stage, continuation and future menus stay identical.
3. Solve **Other** with only that initial option removed. Preserve every other action in order, including all later occurrences of the acquisition ID. Check that Acquire and Other agree with the designated full Q and best remaining Q.
4. Freeze the two complete plans. Evaluate them on the nominal full problem and every named alternative. For each alternative solve its full problem once to measure regret. Never optimize either transferred plan again.
5. Return the raw nominal answer, the matched values, the per-scenario outcomes and an explicitly scoped screen.

| Question | Reported calculation |
|---|---|
| What does seeing this report add if the action still occurs? | Gross = Acquire − Masked |
| Is taking this action preferable to the best other first action? | Net = Acquire − Other |
| What is the benefit of making this option available? | Option = Full − Other = max(0, Net), within numerical allowances |
| At what flat price would the nominal actions tie? | Break-even = included fee + Net. Only defined when the flat fee contract holds. A negative answer means a subsidy would be required. It is not a robust price or a threshold-adjusted bid. |
| What do the original policies earn under channel s? | Scenario net = return of frozen acquisition plan − return of frozen alternative plan |
| What is lost through acting on the nominal model? | Regret of a frozen plan = scenario optimum − its replayed return |

No price is deducted by the helper. Delay, changed state and lost opportunities belong in the supplied model. Matched gross and option cannot be materially negative when ignoring the signal is feasible. Preserve tiny signed discrepancies and flag a violation outside allowances.

### Support and branch changes

At each common positive history with a future decision, use the target model's `Belief.predict` and cached `Forecast.observe` to compare required positive labels with the frozen plan's branch keys. Recurse only down common positive branches using model-bound beliefs. Do not rebuild beliefs from rounded probability vectors. Record gaps at the first unmatched edge on each path. Never descend through an absent or impossible child.

A newly required response is missing. A stored response that can no longer occur is extra. Either mismatch makes that replay unsupported because the planner requires exact branch sets. Never prune, fill, smooth or reoptimize. Even unchanged root support can hide a later mismatch when the changed first report alters reachable states. The final action has no further policy branches, regardless of report support. Changes at that final report alone cannot invalidate a plan. For compatible plans use `model.evaluate(Some(plan))` and preserve its error if it fails.

### Numerical and economic decisions

Use the engineering allowance e(v) = 10⁻¹⁰ × (1 + |v|). A difference of two returns receives the sum of their allowances. The break-even estimate shifts net by the fixed supplied price, preserving its radius. Compare unrounded values. The threshold t is distinct from this allowance and the planner's near-tie diagnostic.

For each scenario let [L,U] denote the interval for frozen net. Let A and O be the upper regret bounds for the acquisition and alternative plans. Apply the following rules in order to the complete scope, including nominal.

1. Any incompatible replay gives **Unsupported**.
2. Every L > t and every A ≤ t gives **Buy**.
3. Every U < −t and every O ≤ t gives **Decline**.
4. Otherwise classify each interval in order as gain (L > t), loss (U < −t), small positive (L > 0 and U < t), small negative (U < 0 and L > −t), tied (L ≤ 0 ≤ U), or boundary (all remaining intervals). Different classes across scenarios give **Sensitive**. The same applies if L > 0 and acquisition point regret > t, or U < 0 and alternative point regret > t, anywhere.
5. All remaining comparisons are **Inconclusive**. This includes uniformly small gains, unresolved boundaries and a favorable sign with a regret interval that straddles the allowable cap, absent another sensitivity reason.

A favorable label is conditional on the supplied set. A nominal-only label must be displayed with its scope. No frequency weighting or probability of being correct is implied.

### Work and diagnostics

`Usage` contains `reserved: P.Work`, `observed: P.Work` and ordered `operations: Vector[Operation]`. Each operation identifies scenario, arm (Full, Acquire, Masked, Other), phase (build, solve, support check, evaluate), policy role when relevant and an optional history. Keep per-operation reservation, observed work when available and status (completed, failed, skipped for incompatible support). Failed work that the planner does not expose stays unknown. Mark the observed subtotal incomplete. Do not silently record zero. Each successful build supplies its `P.Diagnostics`, including construction work, corrections, arithmetic and maximum fraction bits.

For s alternative channels reserve four nominal builds and solves plus s full builds and solves, up to 2(1+s) policy checks and as many evaluations. Admit no more than eight alternatives. Count nominal exactly once. Build after shape checks. Use each built model's `diagnostics.required` rather than a competing estimator. Enforce the caller's per-model limit and the planner ceilings of 50,000 nodes, 400,000 belief cells and 5,000,000 visits. Refuse an insufficient aggregate budget **before the first optimization**. A refused request may already have incurred construction work.

For a model with required work D = (N,C,V), reserve D for a solve and D for each evaluation. A support traversal visits each common decision history at most once. Forecast work counts its parent and positive children, so reserve (2N,2C,V) per traversal. Sum all work componentwise with overflow-safe integers. The total reservation is D for each of Acquire, Masked and Other, plus **(7N,7C,5V) for each full model**, including nominal. Use the same conservative bound even if a branch is later unsupported. Sum successful solver, evaluation and forecast work separately from required bounds. Construction uses M.Work entries, cells and operations. Report it separately without adding unlike units to P.Work. The budget is not a wall-clock or memory guarantee.

## Three common patterns

All snippets use the request above.

**1. Quote a price under one model.** The report's matched benefit can stay fixed while the first action changes. If the price changes, rebuild the acquisition rewards and declaration together.

```scala
val quote = V.compare(request).map(_.nominal.breakEven)
```

The analytical two-bin control gives gross 0.25 and break-even 0.25. With fees of 0.20, 0.25 and 0.30, net is +0.05, zero and −0.05. The middle result is inconclusive even if menu order selects a winner.

**2. Test whether interpreting the signal backwards would matter.** Change only the report distribution. Keep label identity fixed.

```scala
val reversed = V.Channel("reversed", Vector("L", "R"),
  Vector(Vector(.25, .75), Vector(.75, .25)))
val stressed = request.copy(scope = V.Scope.Against(Vector(reversed)))
val sensitivity = V.compare(stressed).map(r => (r.screen, r.scenarios))
```

By hand the frozen inspection response earns 0.25 − 0.20 = 0.05 under reversal. Waiting earns 0.50. The scenario optimizer can still earn 0.55 by interpreting the report differently. Frozen net is −0.45, regret is 0.50 and the scope is sensitive.

**3. Distinguish an absent continuation from low value.** A changed channel can make a previously possible label impossible while preserving the alphabet.

```scala
val alwaysLeft = V.Channel("only-L", Vector("L", "R"),
  Vector(Vector(1.0, 0.0), Vector(1.0, 0.0)))
val changed = request.copy(scope = V.Scope.Against(Vector(alwaysLeft)),
                           price = V.Price.Embedded)
val support = V.compare(changed).map(r => (r.screen, r.scenarios.last.acquire))
```

The nominal response to R becomes extra at stage zero. The strict rule reports unsupported, and the price breakdown is absent. The converse also matters. A newly possible report may have no stored response.

## Gotchas and related modules

- A higher hit rate can leave the decision unchanged. A small shift in likelihood can change a later action even when the same acquisition wins.
- A report received after the last decision has no matched decision benefit. It can still cost money. A state-dependent silence symbol is different from a masked report.
- The helper cannot detect a mislabeled physical state, an incorrectly stated fee, a miscalibrated channel or missing contextual data. Check those upstream. Never multiply expected utility by a second quality score.
- `FiniteHorizon` supplies the edge representation and remains the direct choice for known-state problems. `FiniteHorizonPOMDP` supplies planning, forecasting, policy replay and diagnostics. QoI calibration remains separate. No automatic replanning, sequential sensor scheduler, robust optimizer, sampling or inference-stopping change is included.

## Reading diagnostics

Match `Failure.cause` against `Cause.Invalid`, `Cause.OutsideScope`, `Cause.BudgetExceeded`, `Cause.Planner` or `Cause.Inconsistent`. The first two identify malformed and out-of-scope inputs. A failed per-model limit comes through the planner. Aggregate admission uses BudgetExceeded. Location identifies the scenario, arm, phase, optional policy role and history. A failed planner call with unavailable work leaves Usage.complete false.

For an incompatible scenario, inspect each Replay.Unsupported.gaps vector. A new positive branch requires a response. An extra branch is an existing response the new channel can no longer reach. Unsupported covers both. Keep all values in their declared utility units. A boundary is never evidence of a strictly positive consequential gain.

## Research basis

The comparison uses the finite POMDP planner's published decision and observation timing. [Sequential information value](https://arxiv.org/abs/1912.12534) and [constraints on acting on evidence](https://arxiv.org/abs/2106.04984) motivate distinguishing matched gross value from net acquisition advantage. The threshold and refusal rules are Figaro study choices. The helper does not fit likelihoods or optimize an observation schedule.

## What the integration tests establish

The [integration run](https://github.com/mattwilkinsphoto/figaro/actions/runs/51508620590)
passed all five jobs. The decision suite ran 33 tests. Twelve separate programs
passed against the preflight Maven layout, the runner’s local publication and
the rebuilt bundle. The Linux library matched the library used for the local
confirmation replay byte for byte. These checks cover the reviewed implementation.
All twelve [Central-only consumer checks](MAVEN_CENTRAL.md#figaro-780-on-maven-central) passed on the published library.

The [library checks](../Figaro/src/test/scala/com/cra/figaro/test/modernization/ValueOfInformationTest.scala) use eight equally likely states, combining four possible answers with two quality modes. With symmetric errors and accuracy p averaged over modes, the report identifies the correct answer with probability p. Acting without it succeeds with probability 1/4. A forced intervening step leaves the decision unchanged. Under unit reward, no discount and an acquisition fee f, the expected advantage is p − 1/4 − f.

At p = 0.625, 0.75 and 0.875 the fee 0.125 always favors acquisition. At a fee of 0.75 it always favors waiting. Both conclusions survive all three test thresholds. The [packaged consumer](../tools/acceptance-consumer/src/voi/scala/ValueOfInformationConsumerCheck.scala) uses a different state ordering, channel strengths and prices, and verifies the resolved library digest.

A pre-integration comparison against exact complete policy enumeration used 48 fresh synthetic cases. All 144 screens agreed, including five incompatible-support cases at each threshold. The first confirmation attempt failed because its trace reader misidentified a column. Its cases became regression controls before the fresh run. Twelve eight-state cases deliberately varied quality enough to reverse the advantage of the original response. In eleven, a different sensor became optimal in at least one alternative. In one, changing the response was sufficient to retain the original sensor. The reoptimized policy is a diagnostic benchmark. It assumes the channel is known.

These are designed controls. They establish neither field calibration nor a universal advantage of buying information. Independent checks used separate algorithms and a separately compiled caller within the project. No third-party replication is claimed. The largest full comparison enumerated 16,384 policies. The maximum branching factor at all three stages together was outside the independent enumeration budget.
