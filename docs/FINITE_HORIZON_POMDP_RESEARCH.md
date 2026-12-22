# Finite-horizon planning with hidden state

**DEC-03 · Original literature assessment.** The [unreleased public interface](FINITE_HORIZON_POMDP_API.md) now implements the bounded design. See the
[bounded plan](FINITE_HORIZON_POMDP_PLAN.md),
[existing MDP API](FINITE_HORIZON_MDP.md) and
[research index](RESEARCH_REFERENCES.md#pomdp-01).

## The decision that motivates the work

A machine may be healthy or worn. A controller can run it, replace it or spend
a shift inspecting it. The inspection is fallible. With a shift left, the result
may arrive too late to help. With several shifts left, the same inspection may
prevent a costly mistake. A useful solver must price the lost shift and the
opportunity to **change a later action** in response to the result.

**Original recommendation.** First solve a small finite model from one specified starting
belief by expanding every reachable action and observation history through the
horizon. Return a contingent plan, expected return and work record. Require a
separate reference for each planning claim. Defer the general all-beliefs solver,
model learning, stochastic approximation and a public API until the evidence
supports them. This gives a reference against which faster methods can later
be evaluated.

The existing planner sees the current state before choosing. Feeding it the
most likely state discards uncertainty. Averaging its optimal state values can
give it information the controller never receives. Suppose a hidden coin is
fair, a correct guess pays one and a wrong guess pays zero. The expected reward
of choosing a guess now is one half. Choosing after seeing the coin gives one.
An implementation that reports one for the first problem has leaked information.
This example is an analytical control proposed for validation.

## What the literature contributes

| Evidence reviewed | Implication for Figaro |
| --- | --- |
| Smallwood and Sondik (1973), [publication record](https://doi.org/10.1287/opre.21.5.1071). Kaelbling, Littman and Cassandra (1998), [belief states, policy trees and Tiger](https://people.smp.uq.edu.au/YoniNazarathy/Control4406_2014/resources/KaelblingLittmanCassandra1998.pdf) | A finite conditional policy has a return vector indexed by starting state. Its expectation is linear in the belief. Maximizing over feasible policies yields a piecewise-linear convex upper envelope for reward maximization. Use this geometry to check the solver independently. The 1973 item was checked bibliographically. The later exposition supplies the technical basis here. |
| Ross, Pineau, Paquet and Chaib-draa (2008), [Sections 2–3](https://arxiv.org/pdf/1401.3436) | Beliefs summarize the observable history under the specified model. Decision nodes maximize over actions. Chance nodes average over observations. Use the entire remaining finite horizon, with specified terminal value. No heuristic leaf estimate or online time cutoff is needed in the proposed scope. |
| Cassandra, Littman and Zhang (1997), [incremental pruning, Section 4](https://arxiv.org/pdf/1302.1525) | Combining and pruning sets of return vectors incrementally can avoid constructing the entire cross-product. This is attractive when reusing a solution for many priors. Correct dominance tests, tolerances and backpointers substantially expand the validation surface. Retain unpruned vectors only for tiny controls. |
| Pineau, Gordon and Thrun (2003), [point-based value iteration](https://robots.stanford.edu/papers/Pineau03a.pdf). Kim and Kurniawati (2025), [PORPP](https://www.ijcai.org/proceedings/2025/0949.pdf) | Sampling beliefs or future histories addresses scale. A useful anytime action can be preferable under a real-time constraint. Neither approach supplies the exhaustive short-horizon reference requested here. Revisit only after measuring missed deadlines and decision loss on a concrete workload. |
| Hahsler and Cassandra, [R Journal finite-horizon Tiger example](https://journal.r-project.org/articles/RJ-2024-021/) | A reproducible external target with an explicit horizon, discount and observation convention. Match these before comparing returns. The article's example uses incremental pruning. The R package's default grid method is a different comparison. |

### Why one starting belief

A horizon of four with three actions and two observations admits
`3^(1+2+4+8)` complete deterministic policy trees, even before considering
which histories matter. A full search from one prior has at most
`1+6+36+216+1296` belief nodes, counting leaves, with no merging.
Each action can choose its best continuation separately after each report.
This avoids listing every *combination* of those continuations. Both methods
grow rapidly. Repeated queries at many priors can favor an all-beliefs solver.
A fully observable problem should continue to use DEC-01 directly.

A root-specific plan is valid for the specified model, prior and horizon.
It does not define an optimal action at a different prior, after an unmodeled
event, or following a deviation from the plan. The caller must explicitly
replan from an updated belief and the remaining stage schedule.

## Existing implementation and reuse assessment

| Candidate inspected | Recommended use and gap |
| --- | --- |
| [FiniteHorizon.scala](../Figaro/src/main/scala/com/cra/figaro/library/decision/FiniteHorizon.scala) and [qualification](FINITE_HORIZON_MDP_RESULTS.md) | Reuse the validated model's canonical initial distribution, successor rows, transition rewards, discount, salvage and correction record. Add stricter checks on common legal actions and horizon-only termination outside the existing class. Its state-indexed optimization and fixed-policy path bridge assume observed state. Never call its optimal action with the hidden state during planning. |
| [MultiDecisionAlgorithm](../Figaro/src/main/scala/com/cra/figaro/algorithm/decision/MultiDecisionAlgorithm.scala) and [MultiDecisionVariableElimination](../Figaro/src/main/scala/com/cra/figaro/algorithm/decision/MultiDecisionVariableElimination.scala) | Represent a tiny problem with the decision parent containing only observable history and compare expected utility. These graph facilities can express information constraints but do not supply a uniform bounded belief-update contract. Check model construction and utility timing before treating agreement as evidence. |
| [Filtering](../Figaro/src/main/scala/com/cra/figaro/algorithm/filtering/Filtering.scala) | Advancing evidence and querying the current state can supply an estimate for an application. A filter alone cannot evaluate counterfactual observations under every legal action. A sampled posterior is an approximate input. Keep the first solver independent of mutable filters and random streams. |
| BURLAP [BeliefMDPGenerator](https://github.com/jmacglashan/burlap/blob/cc3b09de81f33e6bed8154144a3183dee8595e32/src/main/java/burlap/mdp/singleagent/pomdp/BeliefMDPGenerator.java), [existing JVM comparison](FINITE_HORIZON_MDP_RESEARCH.md) | The transition code enumerates observations and aggregates matching belief states. Useful JVM precedent. Retaining observation labels, time-varying rows, failure accounting and per-history decisions would require adapter work. Source review only. No equivalence or runtime compatibility claim. |
| JuliaPOMDP [DiscreteUpdater](https://github.com/JuliaPOMDP/POMDPs.jl/blob/ce615379446bce6a90b48e5142fdeb958fa328f9/lib/POMDPTools/src/BeliefUpdaters/discrete.jl) | A useful example of weighting predicted states with an observation likelihood and explicitly failing if the sum is zero. The proposed contract separately detects positive mass lost numerically and restricts observations to dependence on the action and next state. |
| R [pomdp 1.2.7](https://cran.r-project.org/web/packages/pomdp/refman/pomdp.html) and [pomdpSolve 1.0.7](https://cran.r-project.org/web/packages/pomdpSolve/index.html) | Preferred external solver comparison for compatible stationary tables. Set the horizon and method explicitly. Pin versions and archive inputs and outputs. CRAN reports GPL ≥3. The [standalone solver site](https://pomdp.org/code/copyright.html) gives different licensing terms. Treat these as distinct distributions. |

A small Scala implementation would be justified **only** if Stage 1 confirms
the need for the combined budget, timing, numerical and policy contract.
First compare the existing graph route against the same requirements. If it
meets them more simply, return for architecture review. No package, algorithm
source or benchmark files have been imported. External tools were reviewed as
references. Review the exact revision and applicable license again before reuse.
The initial assessment ran no R, Julia or BURLAP comparison. The independent local solver cross-check
proposed in the plan uses a separate formulation with [SciPy/HiGHS](https://docs.scipy.org/doc/scipy/reference/generated/scipy.optimize.linprog.html).

The assessment environment has an importable SciPy 1.16.3 installation.
Rscript, Julia and the standalone pomdp-solve executable were not found on
the search path during that review. [Stage 1](POMDP_STAGE1.md) subsequently
reproduced Tiger with isolated R and pomdpSolve and checked the existing
Figaro decision graphs. The [protocol](POMDP_VALIDATION_V1.md) records the
comparison conditions. [Stage 2](POMDP_STAGE2.md) tested a bounded Scala
adapter using DEC-01 tables. [Stage 3](POMDP_STAGE3.md) identified errors
in nearly cancelling weighted rewards and subnormal report likelihoods.
The [numerical repair](POMDP_REPAIR.md) passed fresh confirmation at higher cost.
The [adaptive study](POMDP_ADAPTIVE.md) preserved decisions but slowed down
on tables with longer binary significands. [Model initialization](POMDP_SELECTION.md)
can guide the choice of arithmetic. The observed benefit depended on the input mix.
No runtime dependency was added.

## Later extension A · Quality of information

[Bisdikian, Kaplan and Srivastava (2013)](https://doi.org/10.1145/2489253.2489265),
Figures 5 and 6 and Sections 4.1–4.2, separate information characteristics from
the user's purpose. The following translation into a probabilistic model is
a Figaro proposal. The attribute trees do not supply numerical likelihoods.

| Attribute or context | Where it belongs | Validation question |
| --- | --- | --- |
| Accuracy, integrity and physical context | Conditional observation probabilities including false alarms and missed detections | Do predicted report frequencies match independent labeled observations within each condition? |
| Provenance, reputation and shared calibration | Evidence about source reliability or a persistent latent mode | Does a repeat from the same source count shared uncertainty only once? |
| Accessibility, latency and encoding | Explicit availability or no-report symbols, coarsening, later a pending-report state | Is absence informative? Does the controller see a result before it could arrive? |
| Relevance, timeliness, trust and cost | Consequences, deadlines and feasible choices for a specified user task | Is every consequence represented once? Does it change the choice? |

For a finite latent quality mode, a fresh independent mode may be marginalized
into a channel. Persistent uncertainty usually requires the joint belief over
state and quality. If a report exposes a quality label, use the joint likelihood
of the label and report. Keep a known pre-action condition separate from a label
learned afterward. Adding a tag to the state without specifying who sees it
can accidentally reveal hidden information. Do not multiply a posterior by
a subjective quality score or charge a cost in both likelihood and utility.

<a id="decision-value"></a>

## Later extension B · Value of information

For a fixed hidden variable, common action set and **same decision time**, let
`U(b) = max_a sum_s b(s) u(s,a)`. After a free sample Y, write `b_y` for the
posterior. In units of utility,

```text
EVSI = sum_y P(y) U(b_y) - U(b)
EVPI = sum_s b(s) max_a u(s,a) - U(b)
```

The [ISPOR analytical methods report, equations 8–10](https://eprints.whiterose.ac.uk/id/eprint/158254/1/ISPOR_TF_Report2_Final.pdf)
provides the expected-utility comparison. For a signal about this same state
that can be ignored, require `0 <= EVSI <= EVPI`. Under otherwise identical
conditions, random post-processing of the signal cannot improve optimal gross
value. See [Rauh et al., Theorem 1](https://arxiv.org/pdf/1701.07602). This
ordering need not hold when sensors have different costs or consume different
amounts of time.

For **sequential acquisition**, compare two feasible policies from the same
belief, clock and terminal utility. Force the first measurement in one branch
and the best allowed alternative in the other. Both can adapt afterward.
The difference includes any cost, delay, drift and lost actions. It can be
negative. Separately report the option value of *allowing* sensing, which
cannot be negative when all old policies remain feasible. Neither quantity
is generally a one-step EVSI minus a fee.

A useful counterexample is a fair pair of independent bits. Reward one for
guessing the first bit correctly. A perfect report of the second bit supplies
one bit of information about the pair and has zero decision value. A report of
the first bit with 75% accuracy supplies less information but raises optimal
expected reward from 0.5 to 0.75. These are analytical predictions, not
experimental results. Keep [information metrics](COMMON_INFORMATION_METRICS.md)
as diagnostics separate from utility. See [MET-01](RESEARCH_REFERENCES.md#met-01).

## Decision and evidence status

The [analytical controls](POMDP_STAGE1.md) illustrate when
observation-contingent planning beats a fixed action sequence, how much a
perfect-information shortcut overstates achievable utility, and where exhaustive
search becomes unaffordable. Do not promote a solver on the strength of one
published example. [Stage gates and exit rules](FINITE_HORIZON_POMDP_PLAN.md)
define the required evidence.

[Planning sources](RESEARCH_REFERENCES.md#pomdp-01) ·
[Independent controls](RESEARCH_REFERENCES.md#pomdp-02) ·
[Information quality and decision value](RESEARCH_REFERENCES.md#voi-01) ·
[Decision foundation](RESEARCH_REFERENCES.md#dec-01) ·
[Existing validation tools](RESEARCH_REFERENCES.md#mdp-02)
