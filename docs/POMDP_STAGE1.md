# DEC-03 · Stage 1 analytical results

**Passed for test-only feasibility.** The [frozen protocol](POMDP_VALIDATION_V1.md)
qualifies the reference calculations on the cases below. Figaro still has
no new POMDP planner. No runtime, stopping, defaults or release changes.

## Why observation timing matters

Consider a hidden fair bit. A correct guess pays one. With no signal the
best guess earns 0.5 on average. A perfect signal before the guess raises
this to 1. Receiving the same signal after the guess leaves it at 0.5.
Exposing the bit to a fully observed solver would double the apparent
achievable value. In the two-stage reset model, revealing only the next
state gives 1.5 from a hidden mixed start. Revealing the initial state too
gives 2. The observed-state planner agrees on each known initial state.

Now allow a 75% accurate inspection before guessing. Waiting earns 0.5.
Inspecting earns 0.75 minus its cost, provided the second action can depend
on the report. The best fixed sequence earns 0.5 at all five tested costs.

| Cost | Inspection | Waiting | Result |
| ---: | ---: | ---: | --- |
| 0.20 | 0.55 | 0.50 | Inspect and follow the report |
| 0.25 | 0.50 | 0.50 | Tie |
| 0.30 | 0.45 | 0.50 | Wait |

The remaining costs, 0.25 ± 10⁻¹¹, deliberately stress optimizer precision.
The [7.6.0 graph controls](../tools/finite-pomdp/GraphControls.scala) matched
utilities, the two clear choices and the contingent guesses for both seeds.
The installed policies were evaluated by variable elimination. Universe and
random context checks passed. Graph action 0 means wait, whereas the rational
fixture lists inspect first. Compare meanings, never raw IDs between encodings.

## Independent checks

The [reproduction guide](../tools/finite-pomdp/README.md) describes how to
rerun these checks. All 41 fixtures have two hidden states. They exercise
timing and branching, without establishing scalability to eight states.

| Gate | Observed result |
| --- | --- |
| Exhaustive agreement | Forward hidden paths and unpruned vectors gave identical rational scores for all 3,108 policy trees across 40 cases. Four-stage Tiger exceeds the 10,000-tree ceiling. |
| Conditional histories | 521 decision histories, 1,379 local action values, 2,611 positive report branches and one structural zero. Recombined posteriors recovered the prediction exactly. Every optimal value lay between open-loop and fully observed bounds. |
| Independent optimization | 1,900 history LPs including each forced action. Every exact backup was enclosed between rational replay and the checked dual upper bound. Maximum absolute width 10⁻¹¹. |
| Separation | Five single-action histories, 496 clear choices, 17 exact ties and three small nonzero gaps. Every clear choice agreed. |
| External incremental pruning | Four-stage Tiger and eight separately encoded stationary models all matched optimal root actions. Maximum absolute value difference 1.3 × 10⁻¹⁵ against the printed R values. |
| Adverse cases | State swap, informative silence, split symbols, rare evidence, zero horizon, zero discount, salvage, negative rewards and permutations passed. Silence moves the fair prior to (0.8, 0.2). An impossible symbol has no posterior. |
| Work and arithmetic | Tiger requires 1,555, 9,331 and 55,987 syntactic nodes at horizons 4, 5 and 6. The last exceeds 50,000. Just-below, equal and above-limit comparisons passed for all three counters. Invalid rows, loss of positive support and overflow have analytical witnesses. Candidate refusal behavior remains to be tested. |

For Tiger the exact initial value was **773/1600 = 0.483125** with listening
first. Fixing all actions in advance gives −175/64. The external solver
returned 0.4831249999999998, matching the [published example](https://journal.r-project.org/articles/RJ-2024-021/)
at its reported precision. We used the [pomdpSolve interface](https://cran.r-project.org/web/packages/pomdpSolve/refman/pomdpSolve.html)
with separate [model files](https://pomdp.org/code/pomdp-file-spec.html).
Only optimal initial actions and values were compared externally. Nine final
vectors in this run do not establish identical pruning or policy graphs.

## Why retain the rational reference

The [sequence-form LP](../tools/finite-pomdp/sequence_lp.py) assigns decisions
to observable histories. Each report inherits the entire parent realization
weight. The chance of seeing the report enters the objective. Splitting the
weight between possible reports would let the agent control its own evidence.

The largest primal residual was zero. The largest scaled dual violation
and scaled primal–dual gap were about 6.67 × 10⁻¹² and 3.09 × 10⁻¹⁶.
Exact inequality checks required raising 609 dual potentials across 308
solves. These adjustments only establish upper bounds. The original
[HiGHS dual simplex](https://docs.scipy.org/doc/scipy/reference/optimize.linprog-highs-ds.html)
policies and residuals remain in the comparison.

Two unconstrained LP policies lost a small amount on exact replay.

- Just above the break-even inspection cost, the LP inspected and lost
  10⁻¹¹ relative to waiting.
- A report of probability 5 × 10⁻¹³ identifies the first state with
  certainty. The LP's continuation lost 5 × 10⁻¹³ in expectation. The
  same loss appears when forcing the sole root action. Solving again from
  the rare posterior exposes the clear conditional decision.

Both pass the frozen regret allowance. Neither establishes exact policy
identity. Keep support checks, conditional solves and exact replay even
when the starting value looks correct. A small aggregate error can hide
a consequential decision on a rare branch.

## Disposition and next boundary

The first freeze (SHA-256
`90d39624a38a4d79ce2d6a3b6489566957ae7912d9c0fc3daa34b36eacd7fc68`)
halted before scoring the first complete case. The tree enumerator indexed
a stage as an action. Revision 1.1 corrects that index, retains all 33 cases
and adds eight changing-menu cases. Limits, thresholds, comparators and
reserved seeds are unchanged. The complete rerun passed under
`857da76c977c23de380e8b562e772d40d99527136ffb42ee044efea791274b83`.

Freeze the [Stage 2 design](FINITE_HORIZON_POMDP_PLAN.md) as a **test-only**
adapter around verified immutable DEC-01 tables. Require shared action menus,
explicit successor observation rows and a support check against the original
inputs. Keep the existing capacity limits. Hand-built decision graphs already
solve tiny cases. Their interfaces leave construction, history labeling,
support-loss checks and preflight budgets to each caller. Use them as controls.
Never dispatch to a state-indexed optimum for a hidden state.

No candidate was run. The 48-model qualification panel and the separately
authored 48-model confirmation panel remain unused. Require both, the adverse
controls and an explicit API review before considering runtime work. QoI
calibration and VoI extensions remain deferred.

[Planning](RESEARCH_REFERENCES.md#pomdp-01) ·
[Validation](RESEARCH_REFERENCES.md#pomdp-02)
