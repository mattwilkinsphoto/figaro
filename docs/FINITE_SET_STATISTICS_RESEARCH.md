# Finite set statistics: feasibility within Figaro

Assessment date: 2026-12-10. **Research and proposed scope only; no FISST API or
filter is implemented by this assessment.** The separate finite-horizon MDP plan
remains under review. Released stopping estimators, defaults and version are unchanged.

Documentation integration approved 2026-12-11. The subsequent
[bounded-plan review](FINITE_SET_STATISTICS_PLAN.md) recommends starting with test-only
controls after separate implementation authorization. Its refined contracts supersede
ambiguities in the initial outline below; documenting them does not approve coding
or promotion. **2026-12-13 update:** [Stage 1 validation](FISST_VALIDATION_V1.md)
passed locally after the evidence repair. At that stage FISST remained test-only. See the [subsequent static implementation](FINITE_SET_STATISTICS_PLAN.md) for the 7.5.0 candidate.

Research provenance: [RFS-01](RESEARCH_REFERENCES.md#rfs-01),
[RFS-02](RESEARCH_REFERENCES.md#rfs-02), [RFS-03](RESEARCH_REFERENCES.md#rfs-03).

## Recommendation

Finite Set Statistics (FISST) is a good candidate for a **bounded, reusable
random-finite-set distribution and likelihood layer** in Figaro. It would let a
model express uncertainty about both how many objects exist and their attributes,
without assigning meaning to their storage order. Figaro's composition and
log-likelihood interfaces provide useful integration points.

A production multi-object tracker is a substantially larger undertaking. Supporting
set-valued variables does not supply association management, identity continuity,
tractable posterior representations or validated variable-cardinality proposals.
Do not begin by adding every RFS filter or by treating the current particle filter
as a ready-made FISST engine. My recommendation is a foundation milestone with
small exact controls, followed by an independently justified filtering milestone.

The strongest counterargument is that mature specialized tools already exist.
If the requirement is solely operational multi-object tracking, using a tracker
externally may cost less and perform better than building one inside a general PPL.
The case for Figaro is strongest when uncertain populations must participate in a
larger hierarchical probabilistic model. This is an architectural assessment, not
a measured performance claim.

## What the literature establishes

| Inspected source | Relevant result and consequence |
| --- | --- |
| Ristic, Vo, Vo and Farina, [A Tutorial on Bernoulli Filters](https://ba-ngu.vo-au.com/vo/RVVF_Bernoulli_TSP13.pdf), 2013, Section II-B | Defines cardinality plus symmetric conditional spatial laws and the set-integral convention. Bernoulli, IID-cluster and Poisson RFSs provide a compact starting vocabulary. |
| Vo and Ma, [The Gaussian Mixture Probability Hypothesis Density Filter](https://ba-ngu.vo-au.com/vo/VM_GMPHD_SP06.pdf), 2006, introduction and assumptions A.1–A.3 | PHD filtering propagates intensity, the first moment of the population. The tractable recursion uses explicit independence/Poisson assumptions; it does not retain the complete posterior over configurations. |
| Vo and Vo, [Labeled Random Finite Sets and Multi-Object Conjugate Priors](https://ba-ngu.vo-au.com/vo/VV_Conjugate_TSP13.pdf), 2013, selected Sections II–III | Labels and multi-Bernoulli representations require distinct definitions. A multi-Bernoulli prior is not generally closed under the multi-object observation update. |
| García-Fernández, Williams, Granström and Svensson, [PMBM: Direct Derivation and Implementation](https://arxiv.org/html/1703.04264v4), 2018, selected Sections I–III and V | PMBM combines an undetected Poisson population with association-dependent multi-Bernoulli hypotheses. Conjugacy under the specified point-object model does not prevent hypothesis growth; practical implementations gate and prune. |
| Vo, Vo, Nguyen and Shim, [2024 LRFS overview](https://arxiv.org/html/2409.18531v1), Sections I-B and V-D/E | Distinguishes population snapshots from trajectories and reviews LMB approximation, ranked assignment and Gibbs-based hypothesis selection. Recent work makes specialized inference more practical; it does not make arbitrary population graphs tractable. |
| Rahmathullah, García-Fernández and Svensson, [GOSPA](https://arxiv.org/html/1601.05585v3), 2017 publication, Section II | At alpha=2, separates localization, missed-object and false-object costs. Useful for later estimator benchmarks, alongside posterior/cardinality calibration. It is a set-estimation metric, not KL divergence between probability laws. |

These are selected full-text sections, not a complete review of every proof or
benchmark. The 2024 overview is the recent synthesis used here; its cited 2023
linear-complexity Gibbs method was not independently reproduced or fully reviewed.
Mahler's originating work is important historical provenance, but this assessment
does not claim a full reading of his books. Accessible author manuscripts suffice
for this feasibility decision; no paywalled PDF is presently required.

## The contract that must be correct first

For a continuous, simple RFS with cardinality law rho and symmetric conditional
joint density p_n, the convention in the Bernoulli tutorial is

```text
f({x1,...,xn}) = n! rho(n) p_n(x1,...,xn)
integral f(X) delta X = f(empty) + sum(n>=1) [1/n! integral f({x1,...,xn}) dx1...dxn]
```

For IID locations, p_n is the product of the individual spatial densities.
A Poisson RFS with finite intensity v has density exp(-Lambda) times the product
of v(x), where Lambda is the integral of v. The empty-set case is essential.
These formulas are relative to the specified set measure, not an ordered-vector
PDF. [Definition source](https://ba-ngu.vo-au.com/vo/RVVF_Bernoulli_TSP13.pdf).

Proposed engineering requirements:

- Use immutable values with order-independent equality, hashing and scoring.
  Canonical iteration can help reproducibility but must not create object identities.
- Keep set density, cardinality probability and intensity separate. In particular,
  PHD mixture weights integrate to expected count and need not sum to one. Reusing
  a normalized Gaussian-mixture class without an intensity wrapper would lose count.
- A mathematical set removes duplicates. IID draws on a discrete/atomic space can
  collide with positive probability; converting them to a set changes cardinality.
  Separate finite-subset laws, labeled populations and multiplicity-bearing counting
  measures. Do not claim one continuous-set formula covers all three.
- For continuous sampling, finite-precision collisions must have an explicit failure
  contract. Silently dropping duplicates or retrying until distinct changes the law.
- Require a common reference measure and physical units across compared hypotheses.
  Evaluate factorials and association sums in logs. Never interpret a raw density
  comparison across cardinalities as a coordinate-independent MAP estimator.
- A computational cap on Poisson samples must refuse an oversized draw; it must not
  clamp or retry it. A genuinely truncated population law needs its own normalized
  definition. Failed draws cannot silently disappear from validation statistics.

## Fit to the inspected Figaro code

Source inspected at baseline `fa8871be51154ed6ee1f1f6d24e83547813b428d`
(7.4.1 code). Searches of main/test Scala sources found no named FISST, random-finite-set,
multi-Bernoulli or PHD implementation. This is a source inventory, not proof that
no equivalent user-composed model can be written.

| Existing building block | Useful contribution | Remaining work |
| --- | --- | --- |
| [VariableSizeArray / MakeArray](../Figaro/src/main/scala/com/cra/figaro/library/collection/VariableSizeArray.scala) | Random cardinality and indexed element generation | An ordered generative collection is not a normalized unordered set-density implementation |
| [HasLogDensity](../Figaro/src/main/scala/com/cra/figaro/language/HasLogDensity.scala), [LikelihoodWeighter](../Figaro/src/main/scala/com/cra/figaro/algorithm/sampling/LikelihoodWeighter.scala) | Likelihood weighting consumes an element's log density | A fixed set-valued atomic adapter must establish measure, ownership, equality and sampling contracts |
| [Element.addLogConstraint](../Figaro/src/main/scala/com/cra/figaro/language/Element.scala) | Attach a conditional observation-set log likelihood | Must integrate out valid associations and model detection/clutter explicitly; evidence is not an element-wise equality test |
| [MixedScalarDistribution](../Figaro/src/main/scala/com/cra/figaro/library/atomic/continuous/MixedScalarDistribution.scala) | Existing example of a non-Lebesgue observation adapter | An interface precedent, not a reusable RFS measure implementation |
| [FixedBudgetParticleFilter](../Figaro/src/main/scala/com/cra/figaro/algorithm/filtering/FixedBudgetParticleFilter.scala) | Generic detached immutable state S and log observation weights | A whole finite set could be one state; no RFS-specific validation or scalability follows from the type parameter |
| [WeightedParticleProposal](../Figaro/src/main/scala/com/cra/figaro/algorithm/filtering/WeightedParticleProposal.scala) | Explicit normalized target/proposal laws and reference-measure requirement | Birth/death and association-aware proposal densities need separate derivation; a sampleable transition alone is insufficient for guided corrections |

The smallest extension would be immutable kernels in a dedicated RFS package,
with narrow adapters into these existing boundaries. No global Universe redesign,
new thread-safety promise or stopping-estimator modification is necessary for that
scope. An RFS state must contain detached values, not mutable graph elements.

### Inference coverage we could reasonably target

| Inference path | Assessment |
| --- | --- |
| Forward simulation and static importance sampling | Strong initial fit, subject to density and observation controls; high-count or informative observations may still collapse weights |
| Exact finite inference | Feasible for explicitly enumerated, bounded subset/label spaces; exponential support remains. Continuous RFSs do not become enumerable |
| Bootstrap fixed-budget filtering | Plausible second integration using whole-set states and an exact bounded likelihood; benchmark first. A population particle represents an entire configuration, not one object |
| Guided/auxiliary filtering | Later qualification: target and proposal must score the same unordered or explicitly labeled representation, including variable-cardinality terms |
| Generic MH, multi-chain graph cloning and learned proposals | No blanket support claim. Whole-set independent prior proposals may be possible, but require separate tests; local birth/death moves need valid forward/reverse probabilities and, where applicable, dimension-changing Jacobians |
| PHD/CPHD, LMB/GLMB, PMBM and trajectory filters | Dedicated algorithms and posterior data structures, not automatically enabled by a distribution adapter |

GVM, Gaussian mixtures or other normalized kernels could eventually describe
individual-object attributes. That composability does not establish a closed-form
set update or GVM conjugacy. No application-specific fusion or tracking implementation
is proposed here.

## Existing software and build-versus-integrate decision

[Stone Soup](https://github.com/dstl/Stone-Soup) is the most useful first external
validation candidate. Its [GM-PHD tutorial](https://stonesoup.readthedocs.io/en/latest/auto_tutorials/filters/GMPHDTutorial.html)
and [point-process updater](https://github.com/dstl/Stone-Soup/blob/5dcfe81936c2f047db0732a11315ee663ecec9a8/stonesoup/updater/pointprocess.py)
were inspected. The source includes PHD and LCC implementations. Its updater uses
ordinary-space Gaussian likelihoods and replaces zero component weights with epsilon;
that means it is not an extreme-tail numerical oracle for Figaro. Its MIT license
was read; repository activity was present on the assessment date.

[García-Fernández's MTT repository](https://github.com/Agarciafernandez/MTT/tree/cc5c6df0e9343dc1345d91ed6ab95f01db4d1821)
provides author implementations and scenarios for PMBM-related work. README and
[BSD-2-Clause license](https://github.com/Agarciafernandez/MTT/blob/cc5c6df0e9343dc1345d91ed6ab95f01db4d1821/license.txt)
were read, but its MATLAB algorithms were not executed or audited. Any later reuse
must also inspect assignment routines and third-party notices in the selected files.

Inspected repository heads: Stone Soup `5dcfe81936c2f047db0732a11315ee663ecec9a8`
(2026-12-10); MTT `cc5c6df0e9343dc1345d91ed6ab95f01db4d1821` (2026-04-24).
No software or datasets were installed, copied into Figaro or benchmarked.

Recommendation: keep these as independent reference implementations initially.
A Python/MATLAB runtime bridge would add deployment and state-transfer costs without
providing native Figaro graph semantics. A small JVM kernel layer addresses that
specific gap. Reconsider external integration before undertaking a complete tracker.

## Bounded next milestone for review

The following is a proposed sequence, not approval to code or a release promise.
The [reviewed plan](FINITE_SET_STATISTICS_PLAN.md) separates unbounded Poisson laws
from bounded inference examples, defines supported evidence paths and failure behavior,
and requires a frozen Stage 1 protocol before runtime work. The bullets below retain
the original assessment outline, not the final scope specification.

1. **Freeze semantics and independent controls.** Specify continuous simple sets
   and a separate finite-subset oracle; freeze empty-set, duplicate, label and measure
   conventions. Use small finite spaces with explicit probabilities and independent
   exhaustive enumeration. Do not discretize a Poisson process by silently discarding
   multiple points occupying the same cell. Add continuous analytic cardinality and
   normalization controls. Stop if the representation needs invasive graph changes.
2. **Implement the smallest reusable laws and graph bridge.** Bernoulli RFS,
   finite-intensity Poisson RFS and bounded-cardinality IID-cluster laws; sample,
   log set density, cardinality queries and expected count. Initially qualify scalar
   and two-dimensional Gaussian spatial laws. Add one fixed-law observation adapter
   and examples showing latent population queries. Multi-Bernoulli, labels and
   general mixed/atomic spatial laws remain follow-ups, not hidden scope additions.
3. **Qualify bounded observation and filtering composition.** One observation batch,
   independent object detection, at most one measurement per detected object and
   independent Poisson clutter with known finite intensity. Sum all valid partial
   injective associations in logs. Start with at most six objects/six measurements
   and an explicit association-work budget; refuse larger cases without substituting
   nearest-neighbor matching. Validate static posteriors and a one-object Bernoulli
   dynamic example before any whole-population bootstrap experiment.

The initial validation envelope above is a proposed engineering limit, not a measured
capacity or a restriction inherited from the theory. Freeze tolerances, seed schedules,
refusal accounting and cost ceilings before implementation. Acceptance must include:

- permutation invariance, empty-set normalization, endpoint probabilities and
  cardinality/expected-count agreement;
- detection probabilities zero/one, zero clutter, impossible evidence and repeated
  or quantized reports handled according to an explicit observation model;
- independent exhaustive association likelihoods and posterior/cardinality checks,
  including ambiguous explanations rather than only separated objects;
- multiple-seed accuracy and total-cost comparisons with the manually composed
  Figaro baseline; count refusals and memory as well as successful-step time;
- owned RNG reproducibility, log-tail behavior, resource refusal, packaged-consumer
  examples and regression checks proving existing stopping/defaults are unchanged.

Do not divide by clutter intensity in a way that makes a valid zero-clutter case
undefined. Score unmatched-measurement terms directly. An empty measurement set
means a completed observation opportunity with no detections, not missing data or
proof that the population is empty.

No promotion if measure/normalization checks fail, the declared budget is exceeded,
or apparent gains depend on dropping ambiguous cases. Revise a model or park a
candidate rather than relax a failed gate. A research result alone does not authorize
promotion or publication.

## Later choices and relationship to other work

- **Multi-Bernoulli and labels:** add when per-object existence/identity is required.
  Keep component index, physical identity and association hypothesis distinct.
- **Filtering choice:** use PHD when intensity/expected count is the deliverable;
  assess CPHD for richer count information. Prefer a PMBM-versus-GLMB/LMB study when
  the objective needs identity or competing association explanations. Do not select
  a first-moment approximation merely because it is the easiest implementation.
- **Information measures:** reserve KL and Bhattacharyya between full set laws for
  a separately validated extension; start with Bernoulli/Poisson cases. Comparing
  normalized intensities loses population information. Mutual information also needs
  a joint model, not two marginal intensities. Existing scalar/vector metrics do not
  automatically extend to RFSs.
- **MDP relationship:** a fully observed finite-set state could be enumerated in a
  small finite-horizon MDP. Acting on an uncertain population is belief-state planning
  (a POMDP problem), beyond the [decision wishlist](../WISHLIST.md#decision-making-and-planning).

Related: [wishlist](../WISHLIST.md#random-finite-sets-and-finite-set-statistics),
[observation semantics](OBSERVATION_MODELS.md), [mixed measures](MIXED_MEASURES.md),
[fixed-budget filtering](FIXED_BUDGET_FILTER.md),
[information-metric roadmap](INFORMATION_METRICS_ROADMAP.md).

Evidence status: literature and source inspection complete for this assessment;
numerical correctness, performance and integration remain untested hypotheses.
