# Streamlined finite-horizon MDPs: literature and source assessment

Historical assessment against 7.4.1. The [bounded plan](FINITE_HORIZON_MDP_PLAN.md) is now approved against 7.5.0.

[Research provenance: DEC-01](RESEARCH_REFERENCES.md#dec-01),
[MDP theory: MDP-01](RESEARCH_REFERENCES.md#mdp-01),
[implementation comparisons: MDP-02](RESEARCH_REFERENCES.md#mdp-02).

## Summary and recommendation

Pursue a small, fully observed, finite-state, finite-action, finite-horizon planning
layer: explicit model tables, policy evaluation, backward optimization and a bridge
to Figaro decisions and trajectory models. Keep the planner separate from the mutable
graph used to represent or simulate a policy. Do not start with reinforcement learning,
POMDP planning, arbitrary graph import or automatic solver selection.

**Recommended architecture for review:** a compact tabular backward-induction core,
with an explicit Figaro graph/policy bridge. First qualify the existing
`MultiDecisionVariableElimination` route on independent controls. Retain it as a
comparison and interoperability path, not an assumed scalable default. This is an
engineering recommendation, not an experimentally established performance result.

The concrete gap is a user-facing contract and predictable work bounds, not a missing
mathematical method. Reusing Figaro's decision elements, finite distributions, utilities
and inference for interoperability remains valuable even if planning uses a specialized
finite-state recurrence. A universal influence-diagram compiler would be a much larger task.

## What the literature establishes

| Source inspected | Relevant finding | Consequence for this milestone |
| --- | --- | --- |
| Aditya Mahajan, *Stochastic Control and Decision Theory*, Chapter 5, especially Sections 5.2–5.4 and 5.6 ([author's notes](https://adityam.github.io/stochastic-control/mdps/intro.html)) | Finite-stage Markov policies and backward dynamic programming; next-state costs and discounting are explicit variations | Define sufficient state, stage-indexed policies and reward conventions before designing convenience methods |
| Hank Yang, *Optimal Control and Reinforcement Learning*, Chapter 1, Section 1.1 ([author's notes](https://hankyang.seas.harvard.edu/OptimalControlReinforcementLearning/mdp.html)) | Policy evaluation is distinct from optimization; finite-horizon values propagate backward from the terminal condition | Provide separate evaluation and solve operations; do not confuse a policy rollout with its expected return |
| Shachter and Bhattacharjya, *Dynamic programming in influence diagrams with decision circuits*, UAI 2010, Sections 1–3 ([author-submitted paper](https://arxiv.org/abs/1203.3513v1)) | Decision information, elimination ordering, additive utilities and conditional independence affect evaluation | Restrict information to current sufficient state; preserving decision ordering is essential. Generic graph machinery is not automatically an efficient MDP implementation |
| CRA, *Figaro Tutorial*, Chapter 7 ([official tutorial](https://cra.com/wp-content/uploads/2021/05/Figaro_Tutorial.pdf)) and current source | Single/multiple decisions, utilities and backward policy construction already exist | Build on these facilities, but inspect current Scala 3 contracts rather than copying legacy tutorial syntax |

The first two sources are author-written teaching references, not new experimental
papers. The UAI paper is primary research; its decision-circuit implementation and
performance claims are not claims about Figaro. Only the identified sections were
reviewed; this is not an exhaustive review of all planning methods.

The bounded problem is established enough that a newer approximate algorithm is not
automatically preferable. The important distinction is between a tractable explicit
model and a model whose state representation is already too large. This assessment
does not establish that tabulation is best for every factored model.

### Access limitations

Bellman's 1954 *The Theory of Dynamic Programming* publisher PDF returned HTTP 403.
The [1952 paper's PMC record](https://pmc.ncbi.nlm.nih.gov/articles/PMC1063639/) was
accessible, but a full-text reading was not completed. Shachter's 1986 *Evaluating
Influence Diagrams* was identified through its [publisher record](https://doi.org/10.1287/opre.34.6.871);
the available scanned copy did not yield usable body text. These are historical
leads, not claimed full-text reviews. The accessible author notes and UAI paper
support the present bounded recommendation; no paid PDF is necessary to review it.

## Current Figaro source audit

This is source inspection, not newly executed Scala validation. Existing class names
and comments are not evidence that every proposed MDP boundary case already works.

| Inspected source | Existing capability | Boundary to qualify |
| --- | --- | --- |
| [Decision.scala](../Figaro/src/main/scala/com/cra/figaro/library/decision/Decision.scala) | A decision is a changeable Chain; a parent supplies available information. Caching decisions use a finite policy map; functions can construct state-dependent choices | Model stage explicitly; accept only legal actions. `setPolicy` changes the graph and clears caches; `getPolicy(parent)` generates an element, not just a pure table lookup |
| [DecisionPolicy.scala](../Figaro/src/main/scala/com/cra/figaro/algorithm/decision/DecisionPolicy.scala) | Exact map policy or approximate nearest-neighbor policy | Exact-map lookup throws for absent parents. Maximization iterates a map with a strict greater-than comparison: no documented stable action-order tie contract. "Exact policy" is map coverage, not proof of exact inference |
| [DecisionVariableElimination.scala](../Figaro/src/main/scala/com/cra/figaro/algorithm/decision/DecisionVariableElimination.scala) | Expected utilities for parent/action combinations; Double-valued utility check | Finite supported graphs only for the proposed exact route. General overloads can involve dependent-universe evidence sampling. Constructor utility generation also deserves RNG/side-effect checks |
| [MultiDecisionAlgorithm.scala](../Figaro/src/main/scala/com/cra/figaro/algorithm/decision/MultiDecisionAlgorithm.scala), [MultiDecisionVariableElimination.scala](../Figaro/src/main/scala/com/cra/figaro/algorithm/decision/MultiDecisionVariableElimination.scala) | Reverse decision ordering, repeated single-decision inference and automatic policy installation; one-time algorithms | The orchestration computes relevant utilities, while the VE subclass passes its full `utilityNodes` list. Inspect value-to-go versus whole-model utility semantics before exposing a value table. No MDP state/edge budget contract is present here |
| [SumProductUtilitySemiring](../Figaro/src/main/scala/com/cra/figaro/algorithm/factored/factors/Semiring.scala) | Probability/utility pairs, multiplying ordinary-space probabilities and averaging utilities | A zero-total-probability sum returns zero utility. Zero-mass combinations and long products require controls, particularly when valid actions have negative utility; this is a risk identified from source, not a demonstrated MDP bug |
| [DecisionSample.scala](../Figaro/src/main/scala/com/cra/figaro/library/decision/DecisionSample.scala) | Weighted utility and normalization | Division by weight is not a general missing-support status; a new API must not conceal undefined rows |
| [MultiDecision example](../FigaroExamples/src/main/scala/com/cra/figaro/example/MultiDecision.scala) | Sequential information acquisition and a subsequent action | Useful interoperability example, not a tabular finite-horizon MDP benchmark |

[DecisionVETest](../Figaro/src/test/scala/com/cra/figaro/test/algorithm/decision/DecisionVETest.scala)
checks utility types, policies and replacement. [MultiDecisionVETest](../Figaro/src/test/scala/com/cra/figaro/test/algorithm/decision/MultiDecisionVETest.scala)
checks a small multi-decision strategy and improved utility. These are useful starting
regressions, not coverage of the proposed horizon, terminal, legal-action, all-state
or budget contracts. Searches of the checked-in workflows/tooling did not find these
decision suites explicitly named; a green modernization workflow is not evidence
that this new MDP qualification has run. The plan calls for explicit execution.

## Existing tools and adoption tradeoffs

Repository metadata and selected official sources were inspected, not installed or
benchmarked. A recent documentation build or repository push is not proof of active
solver maintenance or suitability. No source code or third-party dataset is copied.

| Candidate | Inspected evidence | Role and tradeoff |
| --- | --- | --- |
| [Python MDP Toolbox](https://pymdptoolbox.readthedocs.io/en/latest/api/mdp.html), [FiniteHorizon source](https://pymdptoolbox.readthedocs.io/en/latest/_modules/mdptoolbox/mdp.html#FiniteHorizon) | Backward finite-horizon solver with terminal values; source policy array has H columns, despite a conflicting terminal-stage docstring. [Repository](https://github.com/sawcordwell/pymdptoolbox/tree/7c96789cc80e280437005c12065cf70266c11636) master commit is dated 2015-04-14; repository push metadata is 2023-06-04. BSD-3-Clause source header inspected | Independent comparison on the stationary, common-action subset, not a runtime dependency. Old code and environment compatibility need qualification; do not turn state-specific illegal actions into arbitrary large penalties merely to fit its interface |
| [QuickPOMDPs](https://juliapomdp.github.io/QuickPOMDPs.jl/stable/quick/) and [FiniteHorizonPOMDPs](https://github.com/JuliaPOMDP/FiniteHorizonPOMDPs.jl/tree/83a83b23258ad2f36d273557607db01d7cc875bb) | Explicit/generative model separation; stage wrapper and horizon interface. FiniteHorizonPOMDPs `interface.jl` and `fixhorizon.jl` inspected at the linked revision (2024-06-14). QuickPOMDPs revision `bc103403e200a0810c871427bfd8fda72df562f8` (2024-11-19). Both license texts say MIT | Strong interface-design comparison. A horizon wrapper is not itself a solver. Separate [FiniteHorizonValueIteration](https://github.com/JuliaPOMDP/FiniteHorizonValueIteration.jl/tree/86319324d54054cbe6093c3a4fa3b6537cf76cd1) is a possible later comparator; its README/metadata, not solver internals, were reviewed. A Julia runtime is not justified for this small JVM feature |
| [BURLAP SparseSampling](https://github.com/jmacglashan/burlap/blob/cc3b09de81f33e6bed8154144a3183dee8595e32/src/main/java/burlap/behavior/singleagent/planning/stochastic/sparsesampling/SparseSampling.java) | Source offers full-model finite-horizon Bellman evaluation via explicit exact mode; sampling is the default. Master commit dated 2017-11-27, push metadata 2022-04-17. GitHub reports Apache-2.0 | Closest reviewed JVM reuse option, but brings its own state/action/model interfaces and cache semantics. Source availability is not verified Java 17/Scala 3 compatibility. Do not add it as a production dependency without a separate fit/maintenance/license review |

The selected tools are legitimate alternatives, not evidence that all are currently
maintained to Figaro's needs. None was found to provide the combination of a narrow
Scala-facing contract, Figaro graph ownership, explicit refusal budgets and packaged
consumer support without integration work. That gap justifies assessing a small
native implementation; it does not justify rebuilding a broad planning ecosystem.

## Architecture comparison and strongest counterargument

| Approach | Benefit | Cost/risk | Recommendation |
| --- | --- | --- | --- |
| Only wrap whole-horizon `MultiDecisionVariableElimination` | Maximum reuse; natural Figaro graph | Graph expansion, factor sizes, zero-support and policy mutation need qualification; no simple work bound from state count alone | Test as the baseline; do not promise it as the production default yet |
| Repeated stage-local decision VE | Reuses utility inference while reducing graph horizon | Repeated graph construction and numerical/cache semantics remain; duplicate orchestration can exceed a tiny tabular recurrence | Retain as a design fallback, not a third implementation campaign |
| Bounded tabular backward induction plus Figaro bridge | Explicit all-state values and legal actions; work measurable in enumerated transition entries; policy lookup independent of mutable graph | Adds a small specialized solver; explicit state products can be large | Preferred bounded design, subject to stage-one controls |
| External planner dependency | Reuses a mature algorithm family | Runtime/dependency boundary and foreign model adapters; verified maintenance and support still needed | Comparator first, not a new default dependency |

**Counterevidence that matters:** a compact factored influence diagram can exploit
structure that a flat state table destroys. If the actual requirement needs a huge
Cartesian state space with small factors, this proposed tabular milestone may be the
wrong capability. A clean, efficient existing-VE adapter on the frozen controls could
also justify choosing the simpler wrapper instead. Stage one must report those results
and revisit the choice; it must not build multiple public backends merely to avoid a decision.

No speedup, exact-policy guarantee for arbitrary graphs, or suitability for a real
application has been demonstrated. The assessment recommends how to qualify a small
capability, not promotion of a solver today.
