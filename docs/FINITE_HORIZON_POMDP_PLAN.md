# DEC-03 · Bounded finite-horizon POMDP plan

**[Stage 1](POMDP_STAGE1.md) and [Stage 2](POMDP_STAGE2.md) passed.**
**[Stage 3](POMDP_STAGE3.md) blocked the original candidate.** The
[repair](POMDP_REPAIR.md) passed fresh independent confirmation with the
[frozen gates](POMDP_VALIDATION_V1.md). [Adaptive precision](POMDP_ADAPTIVE.md) passed the same gates with mixed costs.
[Initialization selection](POMDP_SELECTION.md) qualified for API review.
The [public planner](FINITE_HORIZON_POMDP_API.md) passed numerical checks.
The [initial selector](FINITE_HORIZON_POMDP_API.md#stage-3-promotion-review)
missed its cost gates. The [always-adaptive replacement](POMDP_INTEGRATION.md)
passed fresh confirmation and production integration review for 7.7.0.
The original adapter remains test-only. Read the [literature assessment](FINITE_HORIZON_POMDP_RESEARCH.md)
and [DEC-01 guide](FINITE_HORIZON_MDP.md). All Figaro defaults remain unchanged.

## What a caller should be able to do

1. Supply a validated finite transition and reward table, initial belief,
   action-dependent observation rows and explicit work limits.
2. Ask for the predicted report probabilities, update a belief from one report,
   evaluate a fixed conditional plan or optimize from the starting belief.
3. Inspect the chosen action and alternatives, then follow the branch labeled
   by the actual report. If the prior or model changes, plan again explicitly.

The integrated candidate supports these operations. The numbered stages below refer to the original feasibility study.
There is no automatic dispatch from the existing MDP planner or filters.

## Model and timing contract

Use a fixed ordered finite state set S and H decision stages indexed from zero.
At stage t the decision-maker knows the initial belief and past actions and
reports. It does **not** see the current hidden state. A prior observation, if
any, must already be reflected once in the initial belief. There is no implicit
initial signal. At each stage, in order,

1. Choose action a from the ordered stage menu shared by every hidden state.
2. Draw next state j with probability `T_t(j|i,a)` from current state i.
   Accrue utility `r_t(i,a,j)` once. Utility itself is not a report.
3. Emit observable symbol y from `Z_t(y|j,a)`. Update the belief before
   choosing again. Pay salvage `g(S_H)` once at H.

This excludes a revealed transition reward, hidden action availability,
observation dependence on the previous hidden state, arbitrary graph callbacks,
latent early termination and unmodeled information. An observable consequence
must be included explicitly in a supported report. Reject unsupported contracts.
A no-report symbol with a likelihood can carry information. An unattempted
measurement can instead use a single certain symbol. Do not discard missing
reports and assume they all mean the same thing.

Use immutable copies of [DEC-01](RESEARCH_REFERENCES.md#mdp-01) canonical rows
where possible. Require an empty early-terminal set and the same ordered action
IDs at every state in a stage. Validate every observation row, including rows
unreachable at the supplied prior. Each action has a fixed ordered alphabet
for that stage. Reject duplicates, bad shapes, nonfinite inputs, negative
mass, zero totals and totals outside the proposed absolute tolerance `1e-12`.
Within tolerance normalize once, recording row corrections and preserving
input corrections from DEC-01. No threshold-based sparsification. Check
canonicalization against the raw tables for lost positive entries before
reuse. Discount gamma lies in [0,1]. All rewards and salvage must be finite.

### Reference equations

For belief b, the prediction, joint mass, evidence and updated belief are

```text
p(j)   = sum_i b(i) T_t(j|i,a)
w(j,y) = p(j) Z_t(y|j,a)
q(y)   = sum_j w(j,y)
b_y(j) = w(j,y) / q(y)                           when q(y) > 0

V_H(b)   = sum_i b(i) g(i)
Q_t(b,a) = sum_ij b(i) T_t(j|i,a) r_t(i,a,j)
           + gamma sum_{y:q(y)>0} q(y) V_{t+1}(b_y)
V_t(b)   = max_{a in A_t} Q_t(b,a)
```

Maximize **after** averaging over the reports yet to arrive. Evaluate a fixed
policy by substituting its prescribed action at every reached history.
At H=0 return expected salvage and no action. At gamma=0 future reward
does not affect current choice. Still validate the full model and provide
valid continuations. The last report cannot change salvage in expectation.

### Proposed search and output

For each candidate action, score transitions, enumerate all possible reports
and recurse to H. Use depth-first evaluation, retaining the winning conditional
branches, action values and work counters. Keep different histories distinct
even when their beliefs coincide. The initial action is common to all hidden
states. Reaching different observations can legitimately select different next
actions. Only the chosen action's continuation is executable at a node.

Return the root value, action values at each optimized policy node, report
probabilities, beliefs, continuation labels, tie diagnostics and actual work.
A fixed policy needs exactly one legal action at every positive-reach decision
history. Reject malformed trees, missing positive branches and extra branches
for unknown symbols. A structurally impossible symbol may be marked unreachable
without fabricating a posterior. A decision on an unmodeled history needs a
new solve. No global policy over the belief simplex is promised.

Use deterministic order, compensated sums and checked products. Select the
first action only on an exact computed tie. Flag small gaps separately and
retain the runner-up value. Distinguish invalid input, unsupported semantics,
impossible evidence, numerical failure and capacity refusal. A known observation
with no positive generating path has zero probability. A reachable path lost
to underflow is a numerical failure, even if other paths survive. Check positive
support independently of floating-point mass. Refuse nonfinite arithmetic and
detectable loss of positive support during products or normalization.
Require report probabilities summing to one and weighted posteriors that reconstruct
the predicted distribution within the frozen probability allowances. Do not
return a uniform posterior, the previous belief, a partial optimum or a sampled
fallback. Exhaustive search still uses finite-precision arithmetic.

## Proposed capacity envelope

| Quantity | Initial hard maximum |
| --- | ---: |
| Hidden states S | 8 |
| Actions per stage A | 4 |
| Reports per action O | 4 |
| Decision stages H | 6 |
| Belief nodes including leaves | 50,000 |
| Transition and observation table visits, including validation | 5,000,000 |
| Stored belief entries across the expansion | 400,000 |

These are ceilings, not a supported Cartesian product. Accept lower caller
limits. Preflight before search using checked integer arithmetic. For an
upper bound let `N_0=1` and `N_(t+1)=N_t sum_a O_(t,a)`. Count
`sum_t N_t` through H, including all syntactic zero-mass branches. Bound
belief entries by S times this total. For a single dense pass per decision
node, count `sum_(t<H) N_t sum_a (S² + S O_(t,a))` table visits plus
validation. Charge all additional passes in the implementation. Freeze the
exact counter definition before coding. Verify actual counters stay under
the bound. Use the same conservative preflight for fixed-policy comparison.
Report input construction, elapsed time and peak memory separately. These
budgets bound structural work, not JVM memory or wall time.

The four-stage Tiger case needs at most 1,555 belief nodes. With the same
branching factor six stages need 55,987 and must be refused. Five stages
need 9,331 and fit the proposed ceilings. Test a lower caller limit immediately
below, at and above a known requirement. Verify refusals before expansion,
without exhausting memory to demonstrate failure.

## Stage 1 · Independent controls and frozen protocol

**Test and reference material only.** Freeze a versioned manifest, canonical
ordering, expected errors, seeds, generator and oracle hashes, panel sizes,
work counters, thresholds and exclusions before testing a candidate. Keep
confirmation inputs held back from development. Preserve all attempts.

1. **Exact tiny oracle.** Use independent rational arithmetic outside Scala.
   Enumerate deterministic observation-contingent policy trees and sum over
   hidden paths forward. For tiny cases compute unpruned return vectors
   independently by assigning a child vector to each report,
   `alpha(i) = sum_j T(j|i,a) [r(i,a,j) + gamma sum_y Z(y|j,a) alpha_y(j)]`,
   with terminal vector g. Evaluate by taking the maximum dot product with
   b. Keep a separate enumeration ceiling of 10,000 policy trees per fixture.
   This excludes four-stage Tiger from literal policy enumeration.
2. **Independent wider oracle.** Build a sequence-form linear program over
   observable action/report histories, adapting [perfect-recall realization
   plans](RESEARCH_REFERENCES.md#pomdp-02) to one decision-maker. At each
   information history h, use nonnegative action realization weights x(h,a).
   Their sum equals one at the root and the parent action weight at each
   child history. Each report gets that same parent weight. Chance probabilities
   belong in objective coefficients, not these constraints. Compute coefficients
   independently by propagating unnormalized hidden path masses for the actions
   in the history. Include discounted rewards and final salvage. A separate
   variable per hidden state would leak information. Force each root action
   in turn to check every root Q. Restart from each positive conditional
   history to check local choices, even when the discount is zero. Check
   primal feasibility, objective and dual gap.
   Use exact rational forward replay of the returned policy regardless of solver.
   For a rigorous upper bound, check the LP dual inequalities in rational
   arithmetic. For each history the dual potential must dominate each action's
   objective coefficient plus the sum of child potentials. Repair a violated
   inequality in the *certificate* by raising its potential from the leaves
   upward. Retain the original solver residuals. The root potential bounds
   achievable reward from above. Subtract the replay value to bound regret.
   This certificate cannot excuse a failed solver check or change a policy.
3. **Anchors.** Require the two references to agree on their overlapping
   well-conditioned domain. Independently reproduce the published Tiger control
   below. Compare with [R incremental pruning](https://journal.r-project.org/articles/RJ-2024-021/)
   on Tiger and at least eight compatible stationary cases. Use isolated,
   version-pinned tooling. If the external comparison is unavailable, record
   the gate as blocked and review an alternative before proceeding.
4. **Figaro feasibility.** Use an explicit observable-parent decision graph on
   the coin and inspect-or-act fixtures. Verify utilities and timing. Check
   whether an existing interface can meet the full contract more simply
   before selecting the test-only adapter. Freeze the decision and any
   resource changes before Stage 2.

**Tiger fixture.** Use a uniform initial location, two doors, listen cost 1,
correct sound probability 0.85 and unchanged location when listening. Opening
the safe door pays 10, opening the tiger door pays −100, then the state resets
uniformly and the report is uninformative. Four decision stages, discount 0.75, zero
salvage. The [published example](https://journal.r-project.org/articles/RJ-2024-021/)
reports optimal expected return **0.483125** and listening first. This is a
published comparison target, not a result from Figaro. Check the shown precision
against independent values. Do not use this rounded number as a full-precision
oracle. At one action with the same prior, listening gives −1 and opening gives
−45. Do not force a final opening.

**Adverse controls retained in all stages**

| Check | Expected outcome |
| --- | --- |
| Hidden fair coin, equal reward for either correct guess | 0.5 before observing, 1 after a perfect initial signal. A perfect *later* report cannot help the first guess. |
| Fully revealing next-state reports | Equality with DEC-01 from each known initial state. Average those optima only if the initial state is revealed before acting. A mixed hidden start uses a shared first action. |
| One uninformative symbol and no other feedback | Same value as the best open-loop action sequence. Never exceed the fully observed value under matched timing and menus. |
| Forced state swap followed by a perfect observation | The report describes the successor. Catch transposed tables and observing before transition. |
| Two-step inspect-or-guess | Allow inspection or waiting first, then guess a fair static bit for reward one if correct. At unit discount, 75% accurate inspection beats waiting at cost 0.2, ties at 0.25 and loses at 0.3. Include nearby costs. |
| Missing reports, duplicate-likelihood symbols and impossible events | State-dependent silence updates beliefs. Splitting one symbol independently leaves optimal value unchanged. Distinguish structural zero from a positive product below the floating-point range. |
| One stage, zero stages, gamma endpoints, salvage, negative rewards, permutations and near ties | Check payment timing, stable labels, no extra reward, tie handling and no early revelation. |
| Invalid probabilities, nonfinite fields, inconsistent menus, oversize work and numerical overflow | Correct explicit failure class. No partial policy, hidden normalization or silent branch deletion. |

**Exit.** Stop before the Scala prototype if any control disagrees, if the
independent references cannot be qualified, or if the common timing and
capacity contract cannot be frozen. The assessment itself ran no planning experiments.

## Stage 2 · Test-only Scala feasibility and qualification

Run the frozen controls plus **48 generated qualification models**,
16 each for tiny exhaustive comparison, noisy or missing observations, and
time-varying or asymmetric dynamics. Freeze separate stationary cases for
the external comparison. Include the boundary failures in addition to valid
models. Use explicit finite inputs, no production code or dependency change.
Compare conditional and open-loop performance, policy regret, root
values, posteriors and individual action values. Record every refusal, runtime,
peak memory and work count. Compare all positive branches, including rare ones. Require belief updates to match
normalized independent joint masses for every tested history. Measure the
expected regret of the chosen plan, not the noise of one sampled trajectory.

The following gates apply to both panels under the frozen protocol.

- All expected refusals, support masks and stage information rules must match.
  No unexpected refusal on the in-scope panel. No positive branch may vanish.
- For regular cases require absolute probability error at most `1e-12` and
  posterior L1 error at most `1e-10`. For positive evidence below `1e-8`
  also require relative error at most `1e-8` or the predeclared numerical
  refusal for an unrepresentable case. No retrospective reclassification.
- Against the rational reference use `eps(v) = 1e-10 (1 + |v|)` for returns
  and every Q. Separately require scaled LP feasibility, dual gap and value
  agreement within `1e-8` on ordinary cases. Freeze the scale, exact input
  serialization and comparator settings in Stage 1. The LP cannot certify
  extremely rare branches. Use rational controls there.
- Where the top two reference Q values differ by more than twice the larger
  applicable error allowance, require the correct action. Report all smaller
  gaps separately. Independent forward policy regret must stay within the
  reference value tolerance even for ties. Compare only to the precision
  actually established by each oracle. For larger cases require an independently
  certified optimum bound of sufficient precision or mark the gate inconclusive.
- Require the inspect-or-act preference reversal and a strict improvement over
  the best open-loop plan in a prespecified informative case. A correct solver
  that fails the usefulness gate remains experimental.

## Stage 3 · Fresh confirmation and promotion review

A separately authored generator must supply another **48 unseen valid models**
with the same strata, plus fresh adverse perturbations and all original
regressions. Use disjoint recorded seeds and verify fixture hashes. Independence
requires separate reference code, no shared posterior or planning helpers and
no expected answers taken from the candidate. Check at least one independently
encoded representation of every anchor. Replay every chosen plan forward.
Report all outcomes and retain failures, ambiguous actions and resource refusals.

Any disagreement, unresolved reference uncertainty, missing comparator,
unexplained numerical refusal or budget violation blocks promotion. Preserve the
failed panel. A repair requires a revised frozen protocol and fresh confirmation.
Independent computational validation is distinct from external human review.
The original study permitted an API review. The approved integration still
requires independent confirmation. Before any subsequent release, requalify the production version,
verify packaged consumers, regress DEC-01, decision and filtering tests, and
check unchanged stopping, defaults and compatibility. No version is reserved.

## Separate follow-ups after validation

**QoI first.** Build independently calibrated discrete observation channels with
known conditions, hidden persistent quality and shared-source errors. Hold out
contexts and compare predicted probabilities with observed frequencies, log
score and Brier score against a fixed-channel baseline. Include silence and
repeated correlated measurements. Require a separately frozen calibration
criterion before using a channel to optimize decisions.

**VoI comparison integrated for 7.8.0.** The [bounded helper](VALUE_OF_INFORMATION.md)
accepts a nominal model and optional caller-supplied channel alternatives.
It compares frozen response plans. Learning those channels and scheduling a
sequence of acquisitions remain separate research tasks.

**Further validation.** Use the [decision-value definitions](FINITE_HORIZON_POMDP_RESEARCH.md#decision-value).
Compare free signals, ignored signals, garbled signals, perfect information,
action costs and one-step delays. Require the two-bit counterexample and
inspect-or-guess break-even checks. Hold out estimates of sensor reliability
and evaluate regret under misspecification. Fix a minimum consequential
utility improvement and computation budget before any recommendation. No
automatic sensor selection, continuous channels, asynchronous reports or
application-specific ingestion enters this milestone.

[Planning](RESEARCH_REFERENCES.md#pomdp-01) ·
[Comparators and validation](RESEARCH_REFERENCES.md#pomdp-02) ·
[QoI and VoI](RESEARCH_REFERENCES.md#voi-01) ·
[DEC-01 validation](FINITE_HORIZON_MDP_RESULTS.md)
