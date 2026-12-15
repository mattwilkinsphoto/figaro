# FISST foundation: bounded plan review

Reviewed 2026-12-11. **2026-12-15 update: Stage 1 closed and Stage 2
passed [qualification and confirmation](FISST_STAGE2_RESULTS.md). The [Stage 3 panels](FISST_STAGE3_RESULTS.md) also passed. Only the static APIs are in scope for the 7.5.0 candidate. Dynamic support remains parked.** See the [frozen validation record](FISST_VALIDATION_V1.md).
The original recommendations below are retained as the pre-execution review.

Provenance: [RFS-01](RESEARCH_REFERENCES.md#rfs-01),
[RFS-02](RESEARCH_REFERENCES.md#rfs-02), [RFS-03](RESEARCH_REFERENCES.md#rfs-03).
The [feasibility assessment](FINITE_SET_STATISTICS_RESEARCH.md) remains the broader
literature record. This document refines its proposed three stages and governs the
recommended first milestone where the earlier outline was ambiguous.

## Review verdict and changes required

The foundation is suitable for Figaro without redesigning the inference engine.
The initial outline was not yet an execution-ready protocol. The following changes
are required before runtime implementation; none is evidence of a released Figaro bug.

| Finding | Resolution in this plan |
| --- | --- |
| Unbounded Poisson cardinality conflicts with a six-object likelihood limit | Keep Poisson as a standalone mathematical law with explicit sampling-resource refusal. Qualify graph inference first with truly bounded cardinality laws. Never discard oversized particles or retry whole runs until they fit |
| Discrete subset enumeration does not validate continuous set normalization by itself | Use separate finite-subset mass controls and continuous analytic set-integral/count controls; retain both |
| Directly observing a population and observing detections of it are different operations | Separate a fixed-law atomic observation adapter from a conditional detection-set log-likelihood attachment |
| Declaring a common log-density interface can accidentally imply broad inference support | Initially qualify forward sampling and static importance only. Explicitly refuse new-element MH proposals until separately tested; do not advertise exact continuous VE, multi-chain cloning or guided filtering |
| External PHD output is not an oracle for a full RFS posterior | Use exhaustive associations, exact finite calculations and analytic continuous controls first; Stone Soup/PMBM comparisons belong to later matched-algorithm work |
| Acceptance and failure behavior were only outlined | Freeze a fixture manifest and numerical/statistical/cost gates in Stage 1 before candidate results exist; preserve every failed or refused case |

The principal counterevidence remains computational: generic importance sampling can
collapse on informative population observations. Correct set semantics will not cure
that. A foundation milestone can deliver reliable small-model building blocks without
claiming scalable tracking or a speedup.

## Mathematical and representation contract

Retain the continuous simple-set measure and factorial convention in the
[assessment](FINITE_SET_STATISTICS_RESEARCH.md#the-contract-that-must-be-correct-first).
Reinspection of the [Bernoulli tutorial, Section II-B](https://ba-ngu.vo-au.com/vo/RVVF_Bernoulli_TSP13.pdf)
supports that convention. Finite-subset probabilities use their own counting measure;
do not insert continuous-set factorials into a table over subsets.

Proposed representation: one immutable finite set of points, represented internally
by canonical vectors. Initial spatial dimension is explicitly 1 or 2, including for
the empty set. Coordinates must be finite; normalize signed zero before exact
duplicate detection, equality, hashing and lexicographic ordering. No tolerance-based
merging, coordinate rounding, identity inference or mutable array aliases. Construction
from repeated coordinates fails rather than silently removing an object. These are
numerical representation rules, not a model for quantized observations.

The first spatial kernels are the existing scalar/full-rank Gaussian laws, adapted
without retaining a Universe or RNG. Their validation restrictions continue to apply;
their presence does not qualify every extreme RFS parameter combination. For finite
Gaussian arguments, a nonfinite log density caused by overflow is a numerical refusal,
not evidence of mathematically zero support. Exact support zeros must come from an
explicit cardinality/detection/clutter rule. No density flooring or silent jitter.

Initial laws:

- **Bernoulli:** existence probability in [0,1], plus one normalized spatial law.
- **IID cluster:** caller supplies nonnegative cardinality weights on 0 through K,
  with positive finite total, K <= 6. Normalize explicitly and retain the normalized
  probabilities. Detect unrepresentable positive normalized masses rather than drop
  them. No arbitrary user-provided count sampler in the first API.
- **Poisson:** nonnegative finite rate with an initial qualification range [0,64],
  plus normalized spatial law; intensity is rate times that law. Rate zero is a
  deterministic empty population. This rate range is an engineering proposal, not
  a mathematical limit. Poisson support is still unbounded.

For a standalone Poisson draw, propose an explicit allocation ceiling of 4096 points
and a bounded RNG-call budget of 100,000. A larger count or exhausted budget terminates
the operation without retry. These ceilings do not define a truncated Poisson law.
Successful-only output is not an unconditional sample if refusals occur. Artificial
fault controls must exercise refusal even when it is very unlikely in ordinary cases.
Do not expose Poisson as a supported latent prior for the six-object scorer in this
milestone; its use there must be rejected before inference starts.

Reuse Apache Commons Math's existing Poisson sampling implementation with an explicit
caller RNG, not a new count-sampling algorithm. Its
[RNG constructor](https://commons.apache.org/proper/commons-math/javadocs/api-3.6.1/org/apache/commons/math3/distribution/PoissonDistribution.html)
accepts the provider; other constructors can create their own RNG. Zero rate needs
a separate deterministic branch. Existing [Poisson.scala](../Figaro/src/main/scala/com/cra/figaro/library/atomic/discrete/Poisson.scala)
and [LegacyCountRandom.scala](../Figaro/src/main/scala/com/cra/figaro/library/atomic/discrete/LegacyCountRandom.scala)
show existing conventions, but the latter reads the ambient Figaro RNG and is not a
detached caller-RNG kernel. Add a narrowly scoped adapter for the new laws if needed;
do not alter the legacy implementation or RNG defaults for this milestone. The
Commons Math CDF iteration setting is not a sampling-work bound.

## Proposed API responsibilities, not shipped signatures

Names below are descriptive; final Scala signatures are a Stage 1 deliverable.

| Surface | Inputs and output | Required boundary |
| --- | --- | --- |
| Finite point-set constructor | Dimension and immutable point values -> validated canonical set | Preserve cardinality; reject duplicates/nonfinite values; retain dimension for empty sets |
| Bernoulli / IID-cluster / Poisson law | Validated parameters and Gaussian spatial kernel -> immutable law | Separate mathematical support from computation budgets |
| Law sampling | Caller RNG and explicit sampling limits -> set or explicit failure | No retained RNG, ambient Universe, retry-until-success or modified defaults |
| Law scoring and summaries | Set -> log set density; count -> log mass; law -> expected count | Wrong dimension/malformed set is an error; a valid set outside cardinality support has log density -Infinity |
| Fixed-law graph element | Law and normal Figaro ownership context -> set-valued element | Qualify simulation and static importance; direct observation means exact population observation |
| Detection-set scorer / attachment | Fixed Bernoulli/bounded-IID root element, fixed observed set and validated observation model -> log likelihood / one log constraint | Known cardinality bound checked before inference; observation applied once, without directly observing the latent population |

For hierarchical use, the first demonstrated composition is a finite `Select`/`Chain`
over compatible fixed laws sharing spatial dimension and reference measure, with
direct population observation. Noisy detection attachment initially accepts only
the fixed bounded root elements above, whose support bounds the helper can inspect;
it rejects arbitrary elements with unknown bounds. The pure scorer can be called on
individual valid sets, but that does not qualify an arbitrary generative model.
Scalar queries such as expected count or probability of a nonempty region can use
`Apply`. This does not qualify arbitrary dynamic graphs or shared-universe threading.

Because [HasDensity](../Figaro/src/main/scala/com/cra/figaro/language/HasDensity.scala)
inherits a proposal path, the new adapter must not accidentally expose it as qualified
MH support. Stage 1 must verify that both ordinary/log proposal entry points can fail
explicitly for this new element without modifying other elements. Factored algorithms
may approximate continuous atomics; no exact-inference claim follows from an adapter.

## Observation model and work limits

First model: a completed observation opportunity, independent constant detection
probability pD in [0,1], at most one observation per object, additive Gaussian noise
in the same 1D/2D coordinates, and independent Poisson clutter with known rate in
[0,64] and a normalized Gaussian spatial law. Missing observation opportunities,
quantized/repeated reports, unknown detection/clutter parameters, extended objects,
arbitrary callbacks and correlated detections are excluded. Exclusions are not
assertions that these models cannot be represented in future.

The [PMBM paper, equations (5)–(6)](https://arxiv.org/html/1703.04264v4) gives a
disjoint-partition likelihood. Re-express it as a sum over partial injective
object-to-measurement assignments: each object contributes a miss probability or
a detection probability times measurement density; unmatched measurements contribute
clutter intensity; multiply by exp(-clutter rate). This avoids dividing by clutter
intensity. Do not add another measurement-cardinality factorial to this set density.

The two enumeration directions must be independent in candidate and oracle: proposed
candidate recurses over objects; oracle allocates measurements to objects/clutter and
rejects repeated positive assignments. At zero clutter only terms with no unmatched
measurement can survive. At pD=1 only fully detected-object terms can survive. Handle
zero times log zero by branches, never by producing NaN. Empty products equal one.

Keep the initial n <= 6, m <= 6 scorer envelope. Bound recursive-node visits by
100,000, and precompute at most n*m Gaussian measurement scores plus m clutter scores.
Report completed work. Exhaustive summation within these limits is combinatorially
exact but still uses floating-point arithmetic. No gating, best-assignment shortcut,
pruning or association sampling in this milestone. A time limit/cancellation is a
failure, not a usable partial likelihood.

The observation model itself has unbounded measurement cardinality due to clutter;
refusing an observed set above six is a computational limitation, not conditioning the
model on m <= 6. The evaluated density retains its original normalization. Validation
must not sum only accepted cardinalities and assert the sum is one; account analytically
for the omitted count tail. Do not remove large-observation trials from success-rate
reporting. A completed empty set and an absent observation remain different inputs.

Distinguish invalid input, valid zero likelihood (-Infinity), numerical/resource
refusal and sampled-population collapse. Resource/representation exceptions must not
be raised as `Importance.Reject`: [Importance.scala](../Figaro/src/main/scala/com/cra/figaro/algorithm/sampling/Importance.scala)
catches that signal and retries. Verify propagation through the actual wrapper.
An all-zero sampled population does not prove that evidence is impossible.

## Three stages and their exit gates

### Stage 1 — test-only controls and frozen protocol

After separate authorization, record the exact fixture manifest, proposed signatures,
budgets, tolerances and fresh confirmation seeds before a candidate implementation is
run. Protocol revisions receive a new identifier; failed results remain recorded.

Required fixture classes:

1. Finite-subset masses over at most four distinguishable sites; exact rational
   enumeration verifies subset probability and evidence bookkeeping. This is a
   separate discrete model, not a discretized simple Poisson process.
2. Continuous Bernoulli/IID/Poisson normalization and count laws with normalized
   Gaussians; independent log-factorial/count calculations and analytic spatial
   integrals. Check cardinality 0,1,2 and upper bounds, including degenerate endpoints.
3. Association coefficients supplied as positive rational factors and true zeros;
   exact enumeration across both assignment directions. Independently derive small
   one/two-object formulas before testing the six-by-six boundary. Gaussian scores
   receive separate analytic/high-precision checks rather than share candidate helpers.
4. Continuous posterior-count controls with IID Gaussian objects, constant pD and
   Gaussian clutter. Integrate object attributes analytically, then enumerate
   detections/associations to obtain reference evidence and cardinality posterior.
   Include an independent empty-observation formula and ambiguous observations.
5. Malformed dimensions, duplicates, signed zero, tiny/large scales, probability/rate
   endpoints, forced overflow, count/work-budget exhaustion, cancellation, and injected
   errors through Figaro's inference wrappers.

Proposed deterministic targets: probability absolute error <= 1e-12 plus relative
error <= 1e-10 as a combined tolerance; ordinary finite log-score absolute error
<= 1e-10, designated tail log-score error <= 1e-8. Expected exact zeros/refusals must
match exactly. Stage 1 must justify the fixture-specific tolerances using independent
precision/convergence checks; it may tighten or flag an infeasible proposal before
candidate results, not loosen it after failure.

Statistical protocol: predeclare observables, number of independent repetitions,
sample/attempt budgets, simultaneous error handling and a materially useful absolute
error target for count/region probabilities. Choose budgets from analytic or independent
baseline variance/cost information. Do not treat an ESS-only interval as proof of
posterior calibration or inspect seeds to select passing cases. Freeze paired ordinary
and adverse cases and unseen confirmation seeds before Stage 2. No statistical or
performance gate is declared passed by this review.

Exit: independent controls agree on hand-derived cases; all resource/failure decisions
and the protocol manifest are reviewable; safe proposal refusal and caller-owned RNG
integration are demonstrated in test-only controls. Stop if this needs engine redesign
or if measure/normalization discrepancies remain. Stage 2 cannot start with unresolved
protocol fields or changing acceptance criteria.

### Stage 2 — kernels and narrow graph integration

Implement only the three laws, immutable value, scoring/summaries and qualified graph
surfaces above. Reuse existing Gaussian kernels and Commons Math sampling through an
explicit RNG adapter. No general point-process abstraction or new dependency is needed
for the proposed scope. Run deterministic and statistical controls, endpoint cases,
ownership/lifecycle tests, and consumer examples. Require independent-oracle agreement
before proceeding. A public element is not complete merely because it compiles.

### Stage 3 — bounded evidence, composition and promotion review

Implement the exact bounded scorer, then qualify static importance with bounded
cardinality priors. Compare with both independent posterior controls and a manually
composed Figaro baseline under the same model. Record accuracy, all attempts/refusals,
end-to-end elapsed time, peak memory and likelihood/association work; no equal-particle
speedup or scalable-tracking claim without matched-cost evidence.

Retain one optional test-only Bernoulli dynamic example using existing fixed-budget
bootstrap filtering. Freeze an absent/present state transition with Gaussian birth and
linear-Gaussian survival, known pD/clutter and at most five steps; an independent exact
Gaussian-mixture enumeration supplies the reference. It must not introduce a new
production filter, guided proposal or whole-population tracker. If this control cannot
remain small and independent, park it explicitly and do not promote dynamic support.

Promotion requires the complete frozen static gates, existing regression checks,
remote CI and packaged-consumer acceptance, followed by explicit review. Write an
overview, <=3-step quick start, every public API's parameters/returns/examples,
three common patterns, gotchas and related modules. Examples must distinguish direct
population observation, uncertain detections and hierarchical population inference.
Published performance/support claims must stay within the executed envelope. No merge
or release is authorized by the review itself.

## Scope protections and remaining decisions

Released stopping estimators, default RNG/resampling policies and existing inference
behavior stay unchanged. Preserve the MDP work and every parked research result.
Do not include labeled or multi-Bernoulli laws, general mixed measures, PHD/CPHD,
GLMB/PMBM, trajectories, learned/guided proposals, GVM updates, RFS divergences or
belief-state planning in this implementation milestone.

No unresolved architecture choice prevents the proposed Stage 1. Exact Scala names,
fixture manifest, statistical sample budgets and measured cost ceilings are Stage 1
deliverables and must be frozen before runtime work. Unexpected requirements for a
different set representation, conditioning semantics or engine modification require
a revised plan and review. A failed gate is an outcome, not permission to expand scope.

Original review evidence (2026-12-11): primary definitions and relevant Figaro/Commons Math interfaces were
inspected; no FISST algorithms, scientific controls or numerical benchmarks were run.
