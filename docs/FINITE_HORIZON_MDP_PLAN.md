# Finite-horizon MDP support

**Original approved contract against 7.5.0.** See the [subsequent results](FINITE_HORIZON_MDP_RESULTS.md). DEC-01 only.
[Assessment](FINITE_HORIZON_MDP_RESEARCH.md) · [MDP-01](RESEARCH_REFERENCES.md#mdp-01)
· [DEC-01](RESEARCH_REFERENCES.md#dec-01) · [MDP-02](RESEARCH_REFERENCES.md#mdp-02).

## 1. Outcome and architectural recommendation

Let a developer describe a small known MDP once, evaluate a policy, find a
finite-horizon policy, and use that policy in a Figaro trajectory model. The intended
workflow is three steps: define the finite model; solve or evaluate; query the policy
or create a trajectory model. This is a planned workflow, not runnable API documentation.

Recommend a small tabular backward-induction core plus an explicit Figaro bridge.
Reuse `Decision`, `Select`, `Constant`, `Apply` and existing inference where appropriate;
do not modify their default behavior. Use `MultiDecisionVariableElimination` as a
qualification comparator. Stage one may recommend a wrapper instead if evidence
shows it meets the same contract more simply. Changing the selected architecture
requires review, not an automatic fallback to a different public solver.

The initial API accepts finite, materialized model data, not arbitrary live Figaro
graphs or black-box callbacks. This makes validation and work accounting tractable.
Convenience builders must finish constructing the data before solver budgets apply;
their caller-controlled execution is not claimed to be time-bounded.

## 2. Proposed mathematical and user contract

Use stages `t = 0,...,H-1`, with H transitions and H+1 states on an unstopped trajectory.
H is a nonnegative integer. Use a finite stable state ordering and stable legal-action
ordering for each stage/state. Dynamics and rewards may vary with stage.

For a nonterminal state, define transition probabilities `P_t(s' | s,a)`, reward
`r_t(s,a,s')`, scalar discount `gamma` in [0,1], and horizon salvage `g(s)`.
Maximize expected return:

```text
E[sum(t=0..H-1, gamma^t * r_t(S_t,A_t,S_(t+1))) + gamma^H * g(S_H)]
V_H(s) = g(s)
Q_t(s,a) = sum(s', P_t(s'|s,a) * [r_t(s,a,s') + gamma * V_(t+1)(s')])
V_t(s) = max over legal a of Q_t(s,a)
```

The recurrence adapts the finite-horizon conventions reviewed in
[Mahajan](https://adityam.github.io/stochastic-control/mdps/intro.html) and
[Yang](https://hankyang.seas.harvard.edu/OptimalControlReinforcementLearning/mdp.html).
Cost minimization is expressed by negating cost; no separate minimization solver is needed.
Fixed deterministic policy evaluation substitutes its legal action for maximization.
State is observed before acting; the next state is not. A distribution over initial
states weights `V_0`, but does not make the problem partially observed.

### Boundaries that must be explicit

- **Finite data:** unique state/action identifiers, immutable copied rows, successors
  inside the declared state set, finite rewards and probabilities, nonnegative mass,
  and nonempty legal actions for every nonterminal stage/state. Duplicate successors
  are rejected rather than accidentally counted twice. Zero-mass entries may be omitted;
  positive small entries must not be silently pruned.
- **Probability rows:** proposed absolute row-sum tolerance `1e-12`. Reject outside
  tolerance or zero total. Within tolerance, normalize once and report the affected
  rows and maximum correction. This is a disclosed canonicalization rule, not silent
  repair of an invalid model. Validate the initial distribution the same way.
- **Terminal semantics:** a declared early-terminal state has no action and zero future
  reward; its horizon salvage must be zero. Pay any early-termination reward on the
  transition into it, once. Nonterminal survivors receive `g` only at H. Starting in
  an early-terminal state has value zero. H=0 returns salvage and no policy decisions.
  The graph bridge may pad a stopped trajectory internally with an absorbing state
  and no-action marker; it must not invent a user action or pay terminal reward twice.
- **All-state solution:** compute values/policies for every declared nonterminal
  stage/state, including states unreachable under the chosen initial distribution.
  Unknown states and out-of-range stages return explicit errors. Terminal and horizon
  lookups explicitly report no decision, not a fabricated default action.
- **Policies:** deterministic and time-dependent for this milestone. Resolve exactly
  equal computed values by declared action order. Report small action gaps separately;
  do not treat a near tie as mathematical equality or let map iteration choose a tie.
  Evaluating stochastic policies is a later extension, not needed for the first contract.
- **Numerics:** exact enumeration of the specified finite model, using Double arithmetic,
  is not exact real arithmetic or a guarantee of the correct action under arbitrarily
  small gaps. Use stable accumulation and finite-result checks; report precision
  concerns and refuse overflow/nonfinite output. No unvalidated extreme-range claims.
- **Model validity:** the caller asserts that state is sufficient and the dynamics are
  Markov. A fixed hidden parameter shared across time cannot generally be marginalized
  independently in each transition without changing the model. Add it to the fully
  observed state only if it really is observed; otherwise this is outside DEC-01.
  Averaging over uncertain models is not automatically Bayes-adaptive planning.
- **Evidence:** no observation/constraint evidence on future outcomes, observation
  likelihoods, shared external Universes, nested dynamic graphs or automatic import
  of arbitrary elements in the first solver. Conditioning on success is not choosing
  an action that maximizes the original expected reward.

### Proposed operations, not finalized Scala signatures

| Operation | Inputs | Return / example of use |
| --- | --- | --- |
| Validate/materialize | State and legal-action ordering, finite transition/reward rows, terminal states, H, gamma, salvage, resource limits | Immutable model or structured validation errors; build a three-state replacement model |
| Solve | Validated model and explicit limits | Immutable time-indexed policy/value tables plus diagnostics, or a refusal; choose maintain/replace given current wear and remaining horizon |
| Evaluate | Validated model and a complete deterministic legal policy | Expected value tables and initial-distribution return; compare always-maintain with the optimized policy |
| Query | Completed solution, stage and state; optional legal action for Q | Action/no-decision or error; value and optional action gap. Avoid requiring a large persisted Q table |
| Build Figaro trajectory | Validated model, fixed completed policy, initial distribution, explicit graph limits and ownership | An owned, disposable model exposing states/actions/rewards/return for ordinary Figaro queries; no mutation of an unrelated Universe |

Use one structured failure model: invalid input, resource limit, numerical failure or
unsupported bridge request. Refusal does not return a partially populated policy as
an optimal solution. No automatic approximation, resampling or backend switch.

## 3. Three stages after approval

### Stage 1 — freeze semantics and qualify the existing decision route

Deliver a frozen fixture manifest and **test-only** comparison after approval, before
production APIs. Use the model contract above, with manual finite Figaro unrolling,
`MultiDecisionVariableElimination`, and independent reference calculations.

Required controls:

1. A one-step hand-checkable choice, negative utilities, and terminal-only H=0.
2. A horizon-dependent choice: immediate reward versus an investment whose benefit
   arrives later. Verify time-dependent decisions rather than a stationary policy.
3. Three-state equipment replacement (healthy, worn, failed), legal maintenance and
   replacement actions, stochastic wear and terminal salvage. Use project-authored
   finite rational rows, not copied third-party implementation code or dataset assets.
4. State-dependent legal actions, a forbidden action that would otherwise be attractive,
   zero-probability combinations, unreachable states, ties and tiny positive mass.
5. A no-clairvoyance control: current actions cannot depend on a later random result.
   Compare the correct information boundary with a deliberately different fully informed
   oracle; the latter is not the expected answer for the original problem.

Freeze **16 tiny cases** with at most 3 states, 2 actions per state and H<=3.
Use exhaustive deterministic policy enumeration with independently evaluated rational
trajectory sums, capped at 100,000 policy/path evaluations per case. Do not compute
the oracle with the production Bellman routine. Separately freeze **64 finite cases**
with at most 8 states, 3 actions and H<=8; use an independently written rational
backward reference and the external comparator on its supported subset.

For stochastic case generation, freeze the generator, engine and seed manifest before
running either candidate. These counts are proposed study limits, not completed tests.
Use rational moderate-scale rewards/salvage in [-100,100] and rational probabilities
for the ordinary controls. Keep distinct adverse fixtures for nearly tied values,
cancellation, tiny positive mass, probability-row normalization and nonfinite inputs;
record an explicit numerical refusal where accurate output is not supported rather
than loosening ordinary-case tolerances to accommodate them.
External comparison: start with Python MDP Toolbox on finite stationary rows with a
common action set and positive discount; pin its exact revision/environment. If it
cannot run, report that gate blocked and review an alternative; do not claim a comparison
from documentation or silently replace it with another copy of the same code.

Explicitly run existing `DecisionVETest`, `MultiDecisionVETest`, related decision-policy
tests and the single/multiple decision examples. Inspect utility-to-go semantics,
zero-support behavior, repeated policy changes, cleanup and RNG effects. Do not infer
these checks from the already-green modernization CI.

**Exit:** all correctness comparisons agree within the frozen tolerances and policy
regret criteria below, or the discrepancies are reported with a minimized reproducer.
If a legacy decision defect appears, separate its review from MDP feature development;
no silent fix, acceptance weakening or bypass. Report the backend recommendation before
production promotion, especially if it differs from the proposed tabular core.

### Stage 2 — implement the bounded core and explicit Figaro bridge

Only after stage-one review, implement the approved backend, immutable inputs/results,
validation and budgets. If the tabular core is selected, its work is proportional to
the total enumerated stage/state/action/successor entries; dense worst-case work is
O(H * S^2 * A). Stored model entries dominate input memory; values/policies add O(H*S)
with per-row working space. Do not persist every Q table by default.

Qualification envelope proposed for review: H<=64, S<=128, at most 8 legal actions per
stage/state and at most 1,000,000 transition entries in total. These are initial
qualification ceilings, not inherent mathematical limits. Solver limits must also
bound value cells and planned arithmetic operations, checked using overflow-safe counts
before allocation. Caller limits may be lower; exceeding a ceiling means explicit refusal.
No arbitrary callback, wall-clock or JVM memory guarantee follows from these counts.

The Figaro bridge builds **fresh owned** models from those same validated tables and
an already selected policy. Use explicit construction context, no replacement of a
caller's current Universe, no concurrent graph guarantee, and cleanup on success/failure.
Return an immutable policy snapshot so ordinary action lookup does not call
`Decision.getPolicy` or generate random values. The tabular solve/evaluate path consumes
no RNG; trajectory sampling must use Figaro's explicit stream ownership conventions.
The full graph has a smaller separate qualification envelope: H<=8, S<=8, A<=3,
plus pre-expansion element and factor-cell budgets. A bounded table does not imply
a bounded VE factor. If reliable graph preflight cannot be implemented in this envelope,
stop the bridge promotion and request review rather than exposing unbounded inference.

**Exit:** core and bridge pass the frozen controls, preserve every existing default,
and demonstrate repeated-call cleanup and isolation. No imported arbitrary graph API,
new planner dependency, parallel execution, learned model or approximate backend.

### Stage 3 — independent validation, usability and promotion review

Validate the packaged consumer independently of repository-local classes. Implement
three complete examples: fixed-policy evaluation, optimal finite-horizon replacement,
and a fixed-policy Figaro trajectory with expected-return queries. Verify the examples
against the same immutable model contract, not separately hand-edited transition tables.

Report values, action disagreements, regret, normalization corrections, refusals,
model-construction cost, solver cost, graph-construction/inference cost, total cost,
peak memory where measurable, and structural work counts. Compare the streamlined
route with manual Figaro construction. The purpose is a simpler and bounded API;
there is no assumed order-of-magnitude speedup.

Freeze a resource matrix with H in {1,8,32}, S in {4,16,64}, A in {2,4}, sparse fanout
up to 4 and a dense subset. Run the graph comparator only inside its declared envelope;
mark larger comparisons unsupported, not won by timeout. Do not alter cases or budgets
after observing failures. A ceiling change needs a recorded review and new qualification.
Add structural boundary cases at H=64, S=128 and A=8 and immediately below/at/above
the transition-entry and value-cell limits; the smaller resource matrix alone does
not qualify those ceilings. Include one boundary-scale numerical comparison against
an independently evaluated high-precision reference, not only allocation/refusal checks.

**Exit:** all correctness/robustness gates, explicit decision regressions, documentation
checks, remote CI and packaged-consumer acceptance pass; independent review confirms
the information and reward semantics. No promotion for partial agreement or a blocked
external-control gate. Archive inputs/hashes, scripts, versions, seeds, actual logs and
machine-readable results before reporting numerical findings.

## 4. Acceptance details and firm stop conditions

Proposed moderate-scale fixture tolerance: `1e-10 * (1 + abs(reference value))` for
values/Q values. A unique action is required when the rational-reference action gap
exceeds twice that tolerance; otherwise any legal action within the tolerance of
optimal reference value is acceptable, with the ambiguity reported. Exact computed
ties still use stable declared order. Evaluate returned-policy regret independently;
do not check only agreement with another implementation's argmax. Freeze numerical
ranges and tolerances with the fixture manifest before execution, not after failure.

Also require deterministic repeatability, state/action relabeling invariance,
initial-distribution consistency, correct gamma=0 and gamma=1 endpoints, terminal
reward counted once, policy evaluation matching optimization's chosen policy, invalid
input rejection, and rejection immediately below required resource limits. Compare
Bellman residuals, but never use small residuals alone as an independent proof.

Stop and return for review if:

- A proposed MDP needs hidden persistent state, partial observability or history that
  cannot be represented within the finite fully observed contract.
- An existing-decision discrepancy is unresolved, an independent comparison is missing,
  or the core/bridge disagree on rewards, actions or information.
- Meeting the bounds requires arbitrary graph introspection, global cache changes,
  silently dropping support, an approximate fallback or a new runtime framework.
- Results pass only after changing the frozen cases, tolerances or budgets.

## 5. Documentation and review decisions

Before promotion provide overview, quick start in three steps or fewer, every public
operation's parameters/returns/errors/examples, the three common patterns above,
gotchas and related modules. Include a direct manual-Figaro versus streamlined example.
Explain that H decisions differ from H+1 states, time-dependent policies differ from
stationary policies, action selection differs from observing an action, and finite
planning differs from precision stopping. Cross-link source, controls and research IDs.

Independent validation and a separate promotion decision are required.
