# Modernization release notes

## 7.8.1 — packaging correction under review

The library and supplemental assembly now report the sbt module version
in `Bundle-Version` and `Implementation-Version`. Examples request the
corresponding Figaro bundle. Obsolete Akka, Config and Scala 2 reflection
requirements are removed. This fixes version identification. OSGi framework
resolution remains unqualified.

Check [JAR identity](MAVEN_CENTRAL.md#jar-identity) if selecting an older
bundle by version. Existing results from a verified 7.8.0 classpath do
not require recomputation for this metadata change. Inference arithmetic,
stopping, defaults and public APIs are unchanged. The decision calibration
study remains offline. Continue to use the published 7.8.0 coordinate
until the new release has been published and independently verified.

## 7.8.0 — Maven Central

[ValueOfInformation.compare](VALUE_OF_INFORMATION.md) adds an opt-in comparison
for finite-horizon POMDPs. Ask whether an observation is worth its price and
whether both original response plans still work when the channel changes.
In the two-bin example, an inspection with 75% accuracy costs 0.20 and improves
expected utility by 0.05. If the report labels reverse, acting on the original
interpretation loses 0.45 relative to waiting. Reinterpreting the report would
restore the gain, but requires knowing that the channel changed.

- Specify a utility threshold, pricing convention and explicit work budgets.
  An included flat fee is already in the rewards. Never subtract it twice.
- The comparison supports 2–8 joint states, 1–3 stages, up to four actions per
  stage, four reports per action and eight alternative acquisition channels.
  Rewards must be constant across successors for each state and action, in
  [−1, 1], with zero terminal salvage.
- Check for a typed failure first. A successful report can still be
  `Sensitive`, `Inconclusive` or `Unsupported`. A change in reachable branches
  can prevent exact replay. No missing response is invented.
- The [7.7.0 planner](FINITE_HORIZON_POMDP_API.md) retains its six-stage limit.
  Existing applications require no migration. Sampling defaults and stopping
  rules are unchanged.

See the [integration evidence](VALUE_OF_INFORMATION.md#what-the-integration-tests-establish)
and [install 7.8.0](MAVEN_CENTRAL.md#consumer-quick-start). All four published
artifacts matched the approved bundle and all twelve [Central-only consumer checks](MAVEN_CENTRAL.md#figaro-780-on-maven-central) passed.

## 7.7.0 — Maven Central

[FiniteHorizonPOMDP](FINITE_HORIZON_POMDP_API.md) adds opt-in finite-horizon
planning when states and rewards are hidden. Start from one known prior,
compare a fixed conditional plan with the optimum, forecast report probabilities
and follow the chosen plan as reports arrive. In the guide, a 75% accurate
inspection costing 0.20 raises expected utility from 0.50 to 0.55. Raising
the cost to 0.30 makes waiting preferable.

- Use a common action menu at each stage, dense transitions and report
  likelihoods conditional on the successor state. Supply explicit work limits.
- The hard ceilings are eight states, four actions per stage, four reports
  per action and six stages. The full tree must also fit 50,000 nodes,
  400,000 belief entries and 5,000,000 visits. There is no sampling fallback.
- Intermediate operations escalate to exact arithmetic when necessary.
  Check near ties, numerical failures and impossible reports separately.
- Existing MDPs, inference defaults and stopping rules are unchanged.
  No migration is required for existing users.

See the [qualification and compatibility record](POMDP_INTEGRATION.md).
[Install 7.7.0](MAVEN_CENTRAL.md#consumer-quick-start). All four published
files matched the release bundle and all eleven [Central-only consumer checks](MAVEN_CENTRAL.md#figaro-770-on-maven-central)
passed, including conditional planning and shared-model replay.

## 7.6.0 — Maven Central

[Install from Central](MAVEN_CENTRAL.md#consumer-quick-start) or review the
[verified artifacts and consumer results](MAVEN_CENTRAL.md#figaro-760-on-maven-central).

[FiniteHorizon](FINITE_HORIZON_MDP.md) adds an opt-in Scala API for fully observed,
finite-state Markov decision processes with known dynamics. Compare a fixed policy
with an optimized one, inspect action values, simulate a seeded rollout or query
a bounded trajectory with variable elimination. No migration is required for existing
models. Existing decision algorithms, sampling defaults and stopping estimators are unchanged.

The table supports up to 64 stages, 128 states, eight actions per row and one million
transition entries. The graph has smaller limits including at most 1,000 complete
paths. A refusal leaves the table solution usable. No automatic approximation is
performed. See [qualification and limitations](FINITE_HORIZON_MDP_RESULTS.md).
Use the [current Central instructions](MAVEN_CENTRAL.md) for published artifacts.

## 7.5.0 and 6.1.2 — published and verified

Both [published versions](MAVEN_CENTRAL.md#zero-weight-query-releases) reject
undefined queries when every weight is zero. See [migration guidance](MIGRATION.md#zero-weight-posterior-queries-750).
7.5.0 also introduced [static random finite sets](FINITE_SETS.md) and
[bounded observation likelihoods](FINITE_SET_OBSERVATIONS.md).

## 7.4.2 and 6.1.1 — importance evidence correction

Both patches are [published and verified on Maven Central](MAVEN_CENTRAL.md#importance-evidence-patches).
Use 6.1.1 for applications that need the 6.x API and 7.4.2 for 7.x applications.

The previous `Importance.logProbEvidence` accumulator added a unit of weight
at construction and after reset. This also affected incremental named evidence.
Review [prior-work implications](MIGRATION.md#importance-evidence-correction-742)
before reusing evidence scores, ratios or decisions derived from them.
Posterior normalization, proposal and stopping rules, RNGs and defaults are unchanged.
The packaged evidence regression checks ordinary, tiny and exactly zero weights.
See the [publication record](MAVEN_CENTRAL.md) for availability.

## 7.4.1 — published and verified

Corrects tail-ESS quantile cutoffs when neighboring order statistics are identical.
The earlier weighted interpolation could round one representable value below a
repeated state, changing tail-indicator membership. The repair preserves equal
endpoints exactly and retains the previous unequal-endpoint arithmetic.

The independent retained-trace replay agreed on all 5,798 summaries; 45 tail-ESS
values changed, with no retained qualification decision changes. This is not a
guarantee that a new near-threshold caller will make the same decision. Sampling
transitions, mean-precision stopping, defaults and calibration thresholds are
unchanged. The failed learned-pilot workflow is not included or promoted.
See the [repair and consumer implications](TIED_QUANTILE_REPAIR.md) and
[release gates](RELEASE_7_4_1_STATUS.md). All four Central artifacts match the
approved payloads and all seven Central-only packaged consumers passed.

## Source-build tooling adopted before 7.4.1

Source and acceptance-consumer builds select stock sbt 2.0.11. The named CI gate
now validates stock binaries, real failure paths and the unchanged two-pass test
inventory; the local repair is retired from executable workflows. Generated
bundle metadata reads the pinned source-build version instead of hard-coding it.
Full adoption CI and packaged-consumer validation passed on the branch before
approved integration into `main`; see the [status and separate post-merge gate](CI_VALIDATION.md#stock-sbt-2011-adoption).
The tooling change itself did not change runtime/defaults or modify 7.4.0 artifacts;
the separately validated 7.4.1 diagnostic patch uses this stock toolchain.

## Previous release: 7.4.0 — published

Adds opt-in guided `start`/`advance`, `advanceAuxiliary` and separate proposal-work
diagnostics to `FixedBudgetParticleFilter`. Existing bootstrap calls, explicit
resampling policies and methods, stopping estimator and defaults remain unchanged.
Guidance uses full target/proposal correction; auxiliary steps add parent-selection
correction only when the configured policy resamples. No universal speedup,
automatic threshold, missing-mode detection or precision guarantee is implied.

Independent validation, final-source packaging and compatibility passed. Signed
Central publication, all four artifact byte comparisons and all six Central-only
consumers passed. The [7.4.0 release record](RELEASE_7_4_STATUS.md) retains exact
hashes, runs and one unresolved pre-existing advisory selection-timing failure.
See [usage, comparisons and limitations](GUIDED_FIXED_BUDGET_FILTER.md) before adoption.

## Previous release: 7.3.0 — published

Adds the opt-in `FixedBudgetParticleFilter` for detached immutable-state bootstrap
models, with explicit resampling policy and method, retained log weights and bounded
decision-focused stratification. All integration gates passed, including independent
numerical controls, frozen public-API benchmarks and packaged consumers. The released
stopping estimator and defaults are unchanged. No universal ESS threshold, missing-mode
guarantee or automatic fallback is introduced. See the [readiness record](RELEASE_7_3_STATUS.md)
for numerical limits, consumer impact and completed final-version publication gates.
All four public Central artifacts match the approved bytes and all five Central-only
consumers passed. Compatibility with 7.2.0 and clean reproducibility passed before publication.

## Previous release: 7.2.0 — published

Published and verified on Maven Central. Final-source CI, byte-reproducibility,
four public artifact byte comparisons and all four Central-only consumers passed.
See the [readiness and publication record](RELEASE_7_2_STATUS.md).

The [broader continuous-filter benchmark](CONTINUOUS_FILTER_BENCHMARKS.md)
exposed numerical-range and auxiliary ancestor-CDF refusals in standard nonlinear
models, plus modal depletion under work calibration. The log-domain/tree repair
now completes all 7,680 unchanged-protocol runs with all 450 checks passing. Finite
population mode loss remains a documented limitation. Integrated snapshot CI and
all four packaged consumers passed; completed final-version publication gates are tracked in
the [7.2.0 readiness record](RELEASE_7_2_STATUS.md). No released 7.1.0 artifact
has been changed. The repair retains tiny log weights through ancestor selection
and full auxiliary corrections and adds `currentLogWeights`; ordinary output weights
may still round to zero. Same-seed trajectories change with the new sampler.

The [independent-pilot budget adviser](PARTICLE_BUDGET_ADVISER.md) makes bounded
indicator-filter configuration easier without silently retuning production.
The [weighted bounded bootstrap filter](WEIGHTED_BOUNDED_FILTER.md) adds general
log-likelihood observations, separately declared score policies and weighted
ancestor selection within hard candidate limits. Both additive APIs are absent
from 7.1.0. See [weighted-filter acceptance](WEIGHTED_FILTER_STATUS.md) for current
validation. A subsequent [calibrated guided-filter extension](CALIBRATED_GUIDED_FILTER.md)
adds split-pilot score/work selection, explicit observation-informed proposals and
defensive mixtures; see its [separate acceptance record](CALIBRATED_GUIDED_STATUS.md).
The [auxiliary-filter extension](AUXILIARY_PARTICLE_FILTER.md) adds opt-in
observation-informed ancestor selection, defensive support, full weight corrections,
and scalar predictive/multivariate linear-Gaussian helpers. See its
[acceptance record](AUXILIARY_FILTER_STATUS.md). None implies automatic recovery
or precision guarantees; existing ordinary filter defaults remain unchanged.

## Previous releases

### 7.1.0 — published

Published and verified on Maven Central. All [readiness gates](RELEASE_7_1_STATUS.md),
four artifact byte comparisons and three Central-only consumers passed.

- Opt-in bounded-work **indicator** particle filtering, with corrected stopping
  estimates, retained ancestry, explicit work caps and actionable health reports.
  Existing general-likelihood filters gain diagnostics, not automatic retries.
- Nested owned observation spines and ordinary compound Normal observations in
  multi-chain MH; arbitrary shared/dynamic graphs remain unsupported.
- Exact multinomial category aggregation before finite enumeration.
- Automatic support-coordinate selection and scalar warm-up-only proposal scale
  tuning; frozen production scales and explicit legacy/custom adapters.
- Native log-ratio helpers for custom MH proposals.
- Independently checked tiny-shape extreme-value limits and direct covariance
  factor densities, with singular/unrepresentable cases still refused.

See [capability APIs and limits](CAPABILITY_EXPANSION.md) and the
[standard-versus-bounded filtering examples](BOUNDED_PARTICLE_FILTER.md).
There is no automatic budget adviser or general-likelihood bounded filtering in
this release. Existing defaults and public constructors are retained. The release
review added MiMa and TASTy checks against 7.0.0, plus long-sequence filtering tests.

### 7.0.0

The release adds log-space particle filtering and MH proposal ratios, bounded
observation support in owned multi-chain MH, exact finite-count tables, opt-in
support-aware proposals and selectively wider numerical ranges. Read the
[old/new examples and rationale](INFERENCE_INTEGRATION.md#modernization-bridge-old-and-new-usage)
through the [documentation bridge](DOCUMENTATION_MIGRATION.md).

**Changed behavior:** all-zero particle likelihoods fail explicitly by default;
`ZeroWeightPolicy.LegacyUniform` is an explicit compatibility choice, not a recovered
posterior. Failed filters must be discarded. Custom filtering subclasses must port
ordinary-weight overrides to the log-weight hooks. Custom MH ratio overrides remain
bridged, but native log hooks are needed to avoid intermediate ratio overflow.
These contract changes warrant a major version. Dependencies and Java/Scala baseline
are unchanged. There is no universal inference, mixing or shared-graph safety promise.

Local checks, all four main CI jobs, independent clean-build reproducibility,
artifact checks and packaged consumers passed. The signed release is published
on Maven Central; all four Central artifacts match the approved bytes and both
Central-only consumers passed. See the [execution record](INFERENCE_INTEGRATION_STATUS.md)
and [publication evidence](MAVEN_CENTRAL.md), including the initial publication-wait
timeout and successful continuation of the same deployment.

### Previously published 6.1.0

The preceding **6.1.0** feature release extended the 6.0 modernization baseline.
It added exact-coordinate copula conditioning, public bounded scalar-linear GVM-mixture
fitting and full-mixture linear/angular MI. See [6.1 installation, acceptance and
comparison limits](RELEASE_6_1.md). All modern.* entries below describe historical milestones.

Figaro's original modernization baseline used Java 17, Scala 3.9.0 and sbt 2.0.8. It retains the
`com.cra.figaro` modeling packages but publishes a different Scala binary artifact:
`io.github.mattwilkinsphoto:figaro_3`. Version `7.2.0` was published on Maven Central. A locally distributed
`6.0.0-modern.10-rc.1` integration bundle
was built from `9e939349`; it is not a Maven Central release or Git tag. This documentation
cleanup and attribution update do not alter that immutable bundle.

## Changes users can use

- `6.0.0-modern.23-SNAPSHOT` adds [observation semantics](OBSERVATION_MODELS.md),
  [finite atom/slab laws](MIXED_MEASURES.md), [fixed GVM mixtures](GVM_MIXTURES.md)
  and [continuous Gaussian/t copulas](COPULAS.md). Full likelihood/measure contracts,
  appropriate information metrics and explicit numerical refusals accompany each.
  [Acceptance evidence](MODELING_CAPABILITIES_ACCEPTANCE.md) includes an initial
  held-out GVM/GMM comparison; the fitter is research-only, not a production API.
  Existing inference defaults and runtime dependencies are unchanged.

- `6.0.0-modern.22-SNAPSHOT` implements the approved three-priority expansion:
  [weighted event-mixture fitting](WEIGHTED_RARE_EVENT_MIXTURES.md),
  [frozen root proposals in restricted static graphs](STATIC_GRAPH_PROPOSALS.md),
  and [extended scalar/count constructions and information measures](EXTENDED_CONSTRUCTIONS.md).
  [Complete evidence](CAPABILITY_EXPANSION_ACCEPTANCE.md) retains failures, slower
  controls and all training/setup work. Rebuild consumers for additive result fields
  and enum cases; inference defaults remain unchanged. GVM-mixture comparison is
  a [research backlog item](GVM_MIXTURE_RESEARCH_PLAN.md), not a tracking implementation.

- `6.0.0-modern.21-SNAPSHOT` adds [query-aware rare-event proposals](RARE_EVENT_PROPOSALS.md):
  explicit defensive mixtures, pilot-only weighted Gaussian CE fitting, independent
  fixed-budget production and log-space probability/MCSE reporting. Its
  [total-cost assessment](RARE_EVENT_ACCEPTANCE.md) retains fit refusals and missed-region
  counterexamples. Existing samplers/stopping defaults are unchanged.
- `6.0.0-modern.20-SNAPSHOT` adds [covariance modeling](COVARIANCE_PRIORS.md):
  LKJ correlations, inverse-Wishart covariances, lower-factor sampling and correctly
  Jacobian-adjusted factor densities, fixed/dynamic evidence adapters and analytic
  KL/Bhattacharyya. Numerical singularity fails explicitly; no matrix-entry MI or fitting.
- `6.0.0-modern.19-SNAPSHOT` consolidates [legacy distribution contracts](LEGACY_DISTRIBUTION_CONTRACTS.md):
  stable observed log likelihoods, corrected non-unit-scale inverse-Gamma draws,
  prior-versus-learned Beta/Dirichlet semantics, robust count sampling/proposals,
  and analytic KL/Bhattacharyya via `LegacyInformation`. Invalid parameter checks
  and seeded sequences change; read the migration notes before upgrading.
- `6.0.0-modern.18-SNAPSHOT` adds [five distribution representatives](DISTRIBUTION_BREADTH.md):
  multinomial count vectors, GEV/GPD, restricted full-rank Wishart and spherical
  von Mises-Fisher. Kernels, graph adapters, appropriate KL/Bhattacharyya and
  complementary count-block MI have independent reference and inference tests.
  Explicit support/measure limits remain; no new runtime dependency or default change.
  The legacy dependent-factor test now separates exact wiring from seeded,
  larger-budget sampling checks, retaining its original statistical tolerance.

- `6.0.0-modern.17-SNAPSHOT` adds the opt-in [static graph executor](STATIC_GRAPH_EXECUTION.md):
  immutable callback-free scalar DAGs, isolated evidence/RNG state, deterministic
  worker-count replay and bounded lifecycle handling. Eleven focused tests and
  1440 timing rows cover the first vocabulary. Existing Element runners are unchanged.

- `6.0.0-modern.16-SNAPSHOT` adds opt-in [predictable empirical-Bernstein
  precision stopping](ADAPTIVE_BOUNDED_PRECISION.md), with a distinct weighted
  estimate, outward arithmetic, independent references and 480 paired timing rows.
  It saves work on low-variance fixtures but is slower for cheap high-variance
  draws. Existing defaults, MCMC/importance contracts and graph behavior are unchanged.

- `6.0.0-modern.15-SNAPSHOT` adds [bounded IID reliability](BOUNDED_IID_RELIABILITY.md):
  time-uniform conservative mean intervals with absolute precision/budget outcomes,
  and fixed-budget declared-region occupancy with optional external mass assumptions.
  Exact accumulation and outward rounding protect the post-callback arithmetic.
  These do not extend finite-run guarantees to MCMC or self-normalized importance.
  The [restricted graph ownership design](OWNED_GRAPH_EXECUTION_DESIGN.md) documents
  the proposed static executor; that executor is not implemented. Existing defaults
  and graph behavior are unchanged. Rebuild consumers at the new snapshot coordinate.

- `6.0.0-modern.14-SNAPSHOT` adds [conditional joint proposals](JOINT_PROPOSALS.md),
  [elliptical multivariate Student t](MULTIVARIATE_STUDENT_T.md), and fixed-budget
  [Monte Carlo information metrics](MONTE_CARLO_INFORMATION.md), including mixtures.
  The [4,500-row cost/query assessment](GRAPH_COST_ACCEPTANCE.md) includes pilot
  costs, held-out timing targets, explicit fit refusals and counterexamples to
  universal proposal improvements. Defaults and existing stopping policies are
  unchanged. Integration/package/CI verification is a separate gate.

- `6.0.0-modern.13-SNAPSHOT` adds [owned graph proposal integration](GRAPH_PROPOSALS.md):
  explicit joint-root importance correction with ordinary graph evidence, bounded
  attempts/traversal, detached results and a graph-pilot-to-mixture example.
  Existing sampler defaults and stopping policies remain unchanged.
- `6.0.0-modern.12-SNAPSHOT` adds [pilot-only Gaussian mixture fitting](MIXTURE_PROPOSALS.md),
  explicit work/data refusal states, independent numerical oracles and paired proposal
  evidence. Existing single-component fitting and inference defaults are unchanged.
- `6.0.0-modern.11-SNAPSHOT` integrated statistical validation on main:
  scientific RNG selection/streams, inference health, public frozen vector proposals,
  and the [calibration/robustness assessment](IMPORTANCE_CALIBRATION.md). The version
  increments for main integration; historical `.10` evidence and the immutable
  `.10-rc.1` bundle remain unchanged. No calibrated interval or automatic precision
  stopping is claimed. Rebuild consumers against the new snapshot coordinate.

- [Scientific RNG backends](RNG_ASSESSMENT.md): LXM becomes the Figaro-owned default,
  with explicit Xoshiro256++, PCG RXS-M-XS-64, MT19937 and legacy replay options.
  Seeded sequences change; recompile consumers and record backend/provider provenance.
  Includes complete timing and cross-generator evidence, not a universal speedup claim.
- [Statistical validation](STATISTICAL_VALIDATION.md): corrected printed standard
  error, fixed-data posterior references and evidence of importance-weight collapse.
  Legacy significance thresholds and tests remain in place.

- [Distribution constructions and GMMs](DISTRIBUTION_CONSTRUCTIONS.md): affine/exp laws,
  finite truncation, continuous scalar mixtures, full-covariance Gaussian mixtures and
  zero-adjusted count laws. Includes Gaussian KL/Bhattacharyya and partition MI,
  transformation invariance and same-base zero-adjustment metric reductions, stable
  observation likelihoods and scoped draws. The existing multivariate Normal atomic
  adapter now uses stable log likelihoods and explicit Gaussian numeric limits;
  [migration notes](MIGRATION.md) describe seeded-sequence and validation changes.
  GMM fitting and generic mixture information estimators are not included. See
  [actual acceptance status](DISTRIBUTION_CONSTRUCTIONS_ACCEPTANCE.md).

- [Nine common distribution families](COMMON_DISTRIBUTIONS.md): Student t, Cauchy,
  Laplace, lognormal, Weibull, triangular, Kumaraswamy, negative binomial and
  hypergeometric. Immutable kernels supply log density/mass, CDF, direct survival,
  quantiles and caller-owned sampling; named and hierarchical adapters use stable
  observed log likelihoods. [Information measures](COMMON_INFORMATION_METRICS.md)
  add same-family KL/Bhattacharyya and explicit finite-table MI with analytic reductions,
  numerical safeguards and work budgets. See [acceptance status](COMMON_DISTRIBUTIONS_ACCEPTANCE.md).
  No runtime dependency, sampler default, historical bundle or stable version is changed.

- [GVM mutual information](GVM_MUTUAL_INFORMATION.md): new guarded diagnostic for
  dependence between the full linear vector and angle of a fixed joint law. Uses
  analytic conditional entropy and one-dimensional numerical marginal entropy, with
  estimated-error intervals, exact independence shortcuts and explicit refusals.
  Integrated on main with the CI-verified common-family milestone; check its guide for
  numerical limits. The [cross-family roadmap](INFORMATION_METRICS_ROADMAP.md) records broader
  information-measure support as continuing work, not blanket current availability.

- [Scalar GVM bounded-tail selection](GVM_SCALAR_TAIL_PRODUCTION.md), integrated on main
  at CI-verified `f4884cfb`,
  reduces costly curved positive comparisons by about 2.53x in the paired study, with
  unchanged API signatures and retained tail/error checks. Other fixtures change little.
  Setup has a documented fixed cap outside the integrand budget. Existing immutable
  bundles are not replaced; rebuild current main to consume the change.

- Java/Scala/build migration and retirement of deprecated APIs; native Scala 3 dependencies,
  Scala `LazyList`, direct `Creatable` invocation, and a JDK-based anytime worker replace
  the former Scala 2/Akka assumptions. See [migration](MIGRATION.md).
- Opt-in seeded parallel importance and isolated multi-chain Metropolis-Hastings;
  chain diagnostics, bounded worker ownership and cleanup are explicit.
- Gaussian block proposals and pilot calibration, explicit-density vector slice samplers,
  and parallel vector chains. These do not automatically convert arbitrary graph models.
- Gaussian truncated SPRT and guarded MCMC precision stopping, with reliability checks
  and documented undercoverage/mixing limitations.
- Primitive reductions, FFT autocovariance and sorting improvements: the cumulative
  four-worker study measures 1.161-2.183x complete-inference gains across fixture/method
  medians. This is not a promise for every model. See [acceptance evidence](CORE_PERFORMANCE_ACCEPTANCE.md).
- Tested onboarding examples, a compiler-derived public-method reference, independent
  consumer checks, artifact/legal checks and environment-specific reproducible-build gates.

## What has not changed into a guarantee

Scala 2 applications must recompile/migrate. Arbitrary shared-graph threading is unsafe;
independent chains require separate owned models. Faster inference does not certify
convergence, coverage or unexplored modes. The full historical suite is not green, and
OSGi/custom loaders/Java facades require separate validation. Use application-level
acceptance before production. No public stable release is declared by these notes.

## Historical features are still part of the learning path

The old Figaro 5 release notes introduced LSFI, structured MPE, joint posterior sampling,
kernel-density elements, element-operation extensions, annealing changes and the debugger.
Those are historical features, not new modernization claims. In particular, their old
"up to two orders of magnitude" MH claim is **not** evidence of this modernization's speedup.
The [modeling companion](LEGACY_MODELING_GUIDE.md) maps these and the tutorial's deeper
topics to present source/API locations and explains validation boundaries.

Original release notes remain in the [archive](../doc/archive/README.md). For the full
checkpoint sequence see [MODERNIZATION.md](../MODERNIZATION.md). Attribution credits in
[FigaroAttributions.txt](../FigaroAttributions.txt) now include Matthew Wilkins and Codex
for the modernization effort without replacing the original contributors or license.
