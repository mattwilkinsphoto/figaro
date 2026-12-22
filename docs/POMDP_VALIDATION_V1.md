# DEC-03 frozen protocol v1.1

Revision 1 halted on a policy enumerator indexing error. Revision 1.1
enumerates actions at the current depth, keeps all 33 original cases
and adds eight depth controls with changing menus and report counts.
All thresholds, later panels and independent comparators are unchanged.

Scope is the [bounded plan](FINITE_HORIZON_POMDP_PLAN.md) and the
[assessment](FINITE_HORIZON_POMDP_RESEARCH.md). This protocol covers
references and gates, not a public feature. The [manifest](../tools/finite-pomdp/manifest.json)
stores exact Stage 1 fixtures, normalized-LF source hashes, limits and seeds.
Verify the [digest](../tools/finite-pomdp/manifest.sha256) before each run.
No retries to select favorable outcomes. Any post-freeze repair needs a new
revision with original evidence retained. A blocked gate prevents advancement.

## Tables and work

State, action, successor and report indices start at zero in listed order.
Interpret integer and fraction strings exactly in references. Use correctly
rounded binary64 once at candidate input. Each transition row is indexed by
current state, observation row by successor, reward by both. Known stage and
past reports only. The belief precedes the decision. Accrue utility once,
transition, then observe. Utility itself is hidden. No hidden menu, implicit
initial signal, discounting of the immediate reward or forced terminal action.
Only horizon salvage. Policy ties use the first exact computed maximizer.

Use the [plan's hard limits](FINITE_HORIZON_POMDP_PLAN.md#proposed-capacity-envelope).
For node count N at a depth the next level has N times the sum of alphabet
sizes across actions. Start with one node. Charge all syntactic branches,
including impossible events and leaves, and S entries per node. For each
stage charge (1 + N) times the sum over actions of S² + S times that
action's report count. This budgets one validation and one execution pass
over dense transition-reward pairs and observation cells. Charge any additional
table traversals separately before work starts. Caller limits may reduce
each bound. Overflow or excess refuses before search. Test limits at requirement
minus one, exactly required and plus one. Also record actual counters, model
construction cost, peak memory and elapsed time separately in candidate testing.

## Stage 1 controls

- All figures are fixed rational inputs from [fixtures](../tools/finite-pomdp/fixtures.py).
  Enumeration is limited to 10,000 complete policies per case. Compare every
  attainable tree's score with an independently constructed unpruned vector
  in the same action-major, report-major Cartesian order. Larger fixtures must
  retain the LP, full action backup, rational replay and certificate.
- Use one realization weight per observable history and action. Children for
  each possible observation separately inherit the parent action weight.
  Chance mass appears in utility coefficients. Maximize by negating the objective
  for SciPy 1.16.3 HiGHS dual simplex, presolve on, feasibility tolerances
  1e-10. Re-solve at each positive history, both unconstrained and with each
  root action fixed. Zero horizon is direct salvage. Check all returned
  policies by forward hidden-path replay. Require a deterministic basic
  solution along every reached branch (selected weight greater than 1 − 1e-8).
- Log the raw nonnegativity/equality residual, dual violation and primal/dual
  gap before certificate adjustment. Bound the first by 1e-8 and the others
  by 1e-8 times (1 + maximum absolute coefficient or objective, whichever is
  larger). Check LP versus replay within 1e-8 times (1 + absolute replay).
  Convert dual values to exact rationals. Raise infeasible potentials from
  leaves upward solely in the certificate. Recheck every inequality.
  The repaired upper bound must enclose the independent rational optimum
  together with the original policy's exact replay. Width at most
  1e-10 times (1 + absolute replay). No change to solver output.
- Require exact equality for rational values, all Q values and probability
  identities. Compare independent hidden-path and observation backups.
  Explicitly retain zero mass without a posterior. Check structural zero,
  rare positive evidence and a positive product lost in binary64 separately.
  Test the analytical witnesses in [boundaries](../tools/finite-pomdp/boundaries.py).
  These are expected failure modes for future candidate tests.
- R 4.6.2, pomdpSolve 1.0.7 via its R API, incremental pruning, exact stop
  criterion, fixed horizon, seed 13:57:91 and requested epsilon and LP epsilon
  1e-10. Independently encode four-stage Tiger and station0 through station7.
  Read the final vectors and policy graph, maximize at the initial belief.
  Require a valid optimal root action and error at most 1e-8 times
  (1 + absolute exact value). Retain every solver transcript. Match published
  Tiger to half a unit in its last decimal place. The R comparison is an
  external check, not a proof. Do not round reference values to match output.
- Compare existing decision graphs in the 7.6.0 signed library, explicitly
  hiding or revealing the coin. Test wait versus inspect at five costs,
  both report-contingent guesses, root action utilities and exact inference
  under the installed policy. Require 1e-10 times (1 + absolute reference)
  value agreement. Require the unambiguous preference reversal at .2 and .3.
  Keep .25 and .25 ± 1e-11 as ambiguous comparisons, never as evidence of
  reliable tie resolution. Check DEC-01 on both known initial states and the
  observed mixed start. Run seeds 31 and 47 and verify caller context restoration.

## Later panels, sealed by design

Stage 2 must replay every Stage 1 case plus 48 generated models from
[qualification](../tools/finite-pomdp/qualification.py), CPython 3.12,
seeds 3030200–3030247. Three ordered strata of 16 cover exhaustive tiny,
informative silence and asymmetric time-varying controls. Sort JSON keys,
preserve array order and emit rational strings with no extraneous whitespace.
Do not use qualification data to tune after scoring. For Stage 3 reserve
3030300–3030347 for a separately authored, separately hashed generator
with the same counts and strata. No confirmation inputs are generated now.
Before revealing results, freeze that independent generator, fresh adverse
variants and candidate hashes. Disallow overlaps and shared planning helpers.

For each positive history require the support mask, 1e-12 absolute probability
and 1e-10 posterior L1 gates. Below 1e-8 evidence also require 1e-8 relative
error or the predeclared numerical refusal. Require absolute Q and value
error and certified policy regret within 1e-10 times (1 + absolute reference).
If the leading action gap exceeds twice the larger applicable allowance,
require exact action agreement. Count ambiguous comparisons separately.
No skipped cases or unexpected refusals. Require positive benefit over the
best open-loop policy at inspection cost .2 and the preference reversal by .3.

The candidate must refuse invalid rows and menu shapes, unsupported hidden
menus, early stopping and observable reward feedback, impossible observations,
positive underflow and overflow, and work violations in their designated
classes. No sampler fallback. The [stage exit rules](FINITE_HORIZON_POMDP_PLAN.md)
remain binding, including fresh independent validation and explicit API review.
No QoI/VoI expansion, runtime promotion or change to stopping or defaults.

[Planning](RESEARCH_REFERENCES.md#pomdp-01) ·
[Validation](RESEARCH_REFERENCES.md#pomdp-02)
