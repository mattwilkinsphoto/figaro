# Figaro capability wishlist

This is a capability backlog, with family-first distribution coverage and separate
inference and decision-making candidates, not a promise to implement every item.
The [roadmap](ROADMAP.md) selects delivery milestones; the
[support inventory](docs/DISTRIBUTION_SUPPORT.md) records what already exists.
Initial scope: broader distribution support, starting with **both circular von Mises
and joint linear-angular Gauss-von Mises**, as requested on 2026-09-07.

## How to read and extend this list

This is an **optional capability backlog**, not a queue of adoption blockers.
The [current roadmap](ROADMAP.md) puts the released 7.6.0 baseline in application-driven maintenance.
Promote an item only for a demonstrated model requirement or measured bottleneck;
historical P0/P1 family labels below do not schedule another modernization stage.

Historically, Figaro 6.1 added exact-coordinate copula conditioning/partial evidence, public
scalar-linear GVM-mixture fitting and full-mixture linear/angular MI. See the
[release record](docs/RELEASE_6_1.md) for bounded contracts and validation.
Higher-dimensional fitting and automatic component selection remain unshipped,
but their bounded experiments are now closed/parked rather than an untouched next
task. Mixed/count copulas remain optional candidates. Temporal grammar work is
outside this library program.

### Current research disposition

The [experiment retrospective](docs/LITERATURE_EXPERIMENTS_REPORT.md) records the
completed nonlinear-guide, higher-dimensional GVM-fitting and MCMC-adaptation
campaigns. None of those failed promotion gates is reopened by this wishlist.
The [transformed joint-block investigation](ROADMAP.md#transformed-joint-blocks)
also closed without promotion. Preserve existing stopping, defaults and strict calibration.

Status meanings: **native** = a current named Figaro element exists; **composable** =
a mathematical construction is available but may lack a tested density/evidence API;
**researched** = definition/method investigated, no shipped implementation implied;
**wishlist** = candidate requiring assessment. Native does not mean every algorithm
or numerical edge case is validated. Family rows below describe expansion work, not
blanket support for all family members. Circular von Mises is now implemented and
validated on main; joint GVM and its documented diagnostics/information APIs ship in
the [6.1.0 release](docs/RELEASE_6_1.md) and remain available in the
[current Central release](docs/MAVEN_CENTRAL.md).
The nine D3 common-family representatives are also integrated; specialized variants
and other directional families remain future work.

The approved follow-on has integrated [legacy numerical contracts](docs/LEGACY_DISTRIBUTION_CONTRACTS.md)
and [LKJ/inverse-Wishart covariance modeling](docs/COVARIANCE_PRIORS.md). The bounded
[query-aware rare-event proposal](docs/RARE_EVENT_PROPOSALS.md) milestone is integrated
on main at CI-verified `751579be`. See the [ordered delivery plan](ROADMAP.md); these priorities do not
mark the remaining family flavors or generic inference guarantees complete.

Weighted event mixtures, restricted static root proposals and extended reusable
constructions are integrated as modern.22 at `742061bd`, with passing main CI.
Modern.23 adds [observation semantics](docs/OBSERVATION_MODELS.md),
[mixed scalar measures](docs/MIXED_MEASURES.md), [fixed GVM mixtures](docs/GVM_MIXTURES.md)
and [continuous copulas](docs/COPULAS.md). The [GVM/GMM comparison](docs/GVM_MIXTURE_RESEARCH_PLAN.md)
now includes the 6.1 bounded scalar-linear fitter and stronger representation controls.
Higher-dimensional fitting, optimized wrapped-model controls and automatic component
selection remain open; application tracking/fusion is outside this library milestone.

Use stable `DIST-xx` IDs when moving work into the roadmap. Historical family ordering
was P0 (first program), P1 (common missing breadth), P2 (subsequent breadth) and P3
(specialist research). These labels describe the original expansion sequence, not
the present urgency of unimplemented flavors within an already delivered family.
Record a source, concrete use case, representative first member, dependencies, numerical
and inference tests, and acceptance evidence when promoting a candidate. Keep aliases
and special cases attached to their family instead of creating duplicate implementations.

## Inference research disposition

**PF-PROPOSAL-01 — completed test-only assessments; no promotion.** Nonlinear and
multi-component construction did not meet the frozen delivery/total-cost gates.
The expensive-likelihood follow-up stopped at relevance and precomputation checks.
See the [retrospective](docs/LITERATURE_EXPERIMENTS_REPORT.md#3-can-observation-informed-proposals-become-more-automatic)
and [INF-17](docs/RESEARCH_REFERENCES.md#inf-17). Caller-specified blocks also remain unpromoted.

## Decision-making and planning

**DEC-01 is available in [7.6.0 on Maven Central](docs/MAVEN_CENTRAL.md#figaro-760-on-maven-central).** DEC-03 is available in [7.7.0](docs/MAVEN_CENTRAL.md#figaro-770-on-maven-central). DEC-02, DEC-04 and DEC-05
remain unscheduled. The [bounded plan](docs/FINITE_HORIZON_MDP_PLAN.md) defines
the distinction between a fully observed state and a belief about hidden state.

Use the planner when legal actions, transition probabilities and rewards are known.
For manually structured utility models, Figaro still provides `Decision` and
`MultiDecision*` algorithms. See [DEC-01](docs/RESEARCH_REFERENCES.md#dec-01)
for the tutorial and source mapping. Existing inference defaults, stopping rules
and parked research remain unchanged.

| ID | Capability class | First useful scope | Later extensions / boundaries |
| --- | --- | --- | --- |
| DEC-01 | Basic fully observed MDPs | Finite discrete states/actions and finite horizon; transition/reward specification, policy evaluation and optimization | Time-dependent policies and legal actions; no implicit infinite-horizon or continuous-state guarantee |
| DEC-02 | Repeated/infinite-horizon planning | Assess discounted finite-state value iteration and policy iteration | Explicit convergence/error contracts; average-reward and stochastic-shortest-path problems need separate assumptions |
| DEC-03 | Partial observability and information gathering | Finite observation tables, belief updates and conditional planning from a specified prior | QoI calibration, VoI extensions and approximate search require separate validation |
| DEC-04 | Duration, constraints and risk | Assess semi-Markov durations, constrained decisions and risk-sensitive objectives against concrete requirements | Expected reward is not automatically risk control or a chance constraint |
| DEC-05 | Large/continuous models and learned policies | Assess approximate planning, simulation-based search and reinforcement-learning interoperability after the finite baseline | Distinguish a known transition model from learning one; sample-based decisions do not inherit exact-policy guarantees |

### DEC-01 finite-horizon planning

The [assessment](docs/FINITE_HORIZON_MDP_RESEARCH.md) supports comparing the
existing decision algorithms with exact finite tabular planning and trajectory queries.

The [planner](docs/FINITE_HORIZON_MDP.md) covers fixed-policy evaluation,
optimization and bounded trajectory queries. The [qualification record](docs/FINITE_HORIZON_MDP_RESULTS.md)
explains why the table can solve models that exceed the path budget.

### DEC-03 finite-horizon decisions with hidden state

The [assessment](docs/FINITE_HORIZON_POMDP_RESEARCH.md) and
[bounded plan](docs/FINITE_HORIZON_POMDP_PLAN.md) propose three stages for
small discrete models. [Stage 1](docs/POMDP_STAGE1.md) established independent
references. [Stage 2](docs/POMDP_STAGE2.md) qualified the test-only adapter.
The [test-only repair](docs/POMDP_REPAIR.md) addressed the [original failures](docs/POMDP_STAGE3.md).
The [adaptive study](docs/POMDP_ADAPTIVE.md) found mixed performance.
[Initialization selection](docs/POMDP_SELECTION.md) passed the matched and
fresh cost gates. The [integrated API](docs/FINITE_HORIZON_POMDP_API.md)
passed the numerical checks. The integrated selector missed the cost criteria.
The [always-adaptive implementation](docs/POMDP_INTEGRATION.md) passed fresh independent confirmation and packaged acceptance. See the [POMDP guide](docs/FINITE_HORIZON_POMDP_API.md).

- **QoI calibration.** A1–A3 tested discrete channels, informative silence,
  shared errors and persistent quality in synthetic models. The research
  adapter can convert a table after a failed audit. Keep it private.
  [Decision-aware validation](docs/DECISION_CALIBRATION.md) found that
  the interval check withheld costly errors and some sound decisions.
  Prioritize a [small reproducible rare-event benchmark](docs/DECISION_CALIBRATION.md#sparse-outcome-benchmark).
  Require evidence provenance, per-context support, grouped holdouts and
  explicit abstention. Omit and recode uncertain labels separately. Compare
  missed outcomes, regret and review minutes against a simple rule alongside
  probability scores. Price deferral and rechecking. No automatic export.
- **VoI comparison shipped in 7.8.0.** [Compare two response plans](docs/VALUE_OF_INFORMATION.md)
  using explicit channels and costs. Keep information gain and expected utility
  distinct. Repeated scheduling and calibration remain separate work.
- **Sequential acquisition diagnostics, proposed.** Explain each branch of
  a read, wait or review policy. Include correlated, delayed, obscured and
  unavailable reports. Separate silence from missing evidence and impossible
  events. Trace skipped readings and prevent double counting. Stress
  dependence before increasing capacity.
- **Capacity study, proposed.** Measure joint state growth separately from
  report branching and planning depth. Test four through six stages within
  planner budgets before considering larger joint tables. The VoI limit
  remains eight joint states and three stages.
- **Time budgets and information space receding horizon control (ISRHC),
  exploratory.** Compare fixed, greedy, rolling and exact feedback plans.
  Account for variable durations, reserve review time to sample skipped
  cases and replan when another report arrives. Require fresh, independently
  labeled real-world confirmation before promotion. See the
  [research sequence](docs/DECISION_CALIBRATION.md#after-calibration).

## Random finite sets and finite set statistics

**RFS-FOUNDATION-01 — Static support shipped in 7.5.0.**
The [literature-led feasibility assessment](docs/FINITE_SET_STATISTICS_RESEARCH.md)
recommends a bounded random-finite-set distribution/likelihood foundation:
Bernoulli, finite-intensity Poisson and IID-cluster laws, followed by small exact
observation controls and narrow Figaro integration. Random-size arrays alone do not
supply set-density semantics. See [provenance](docs/RESEARCH_REFERENCES.md#rfs-01).

The [bounded plan](docs/FINITE_SET_STATISTICS_PLAN.md) now has a [frozen validation
protocol](docs/FISST_VALIDATION_V1.md). The original 7.4.1 evidence failure is
retained; the [7.4.2 correction](docs/MIGRATION.md#importance-evidence-correction-742)
passed the unchanged controls. See the [population guide](docs/FINITE_SETS.md) and
[qualification and confirmation](docs/FISST_STAGE2_RESULTS.md). The [bounded noisy-observation API](docs/FINITE_SET_OBSERVATIONS.md)
passed [both static panels](docs/FISST_STAGE3_RESULTS.md). See the [validated scope](docs/FISST_STAGE3_RESULTS.md#candidate-scope).
Multi-Bernoulli/labeled populations, PHD/CPHD,
PMBM/GLMB, trajectory estimation and full-set information measures remain separate
follow-up candidates. This milestone does not schedule a tracker,
reopen parked experiments, change released stopping or defaults, or supersede the
separate finite-horizon MDP milestone. Promotion requires an approved bounded contract
and independent validation.

Dynamic Bernoulli filtering is a research candidate. Keep exact short-history
controls and require independent scaling evidence. Component protection under an
eight-component cap is parked after the service gate failed. Neither result
changes the static API.

## Broad families first

| ID / priority | Family and current expansion status | First useful capability | Later flavors / shared work |
| --- | --- | --- | --- |
| DIST-01 / P0 | Circular von Mises native; S2 von Mises-Fisher implemented for modern.18 | [Spherical kernel and divergences](docs/DISTRIBUTION_BREADTH.md), alongside circular angle conventions | Other vMF dimensions, wrapped normal/Cauchy, Kent and Bingham with sphere/axis-aware contracts |
| DIST-02 / P0 | Joint linear-angular kernels and diagnostics shipped; 6.1 also includes bounded mixture fitting/MI | [Fixed-kernel Horwood-Poore Gauss-von Mises](docs/GAUSS_VON_MISES.md) using DIST-01 | Mardia-Sutton, multiple angles, higher-dimensional mixture fitting and newer generalized GVM variants; broader quadrature/uncertainty-propagation research requires separate review, not an automatic filtering claim |
| DIST-03 / P1 | Real-line location/scale and heavy tails; Student t/Cauchy/Laplace now native, Normal already native | [Three new location/scale representatives](docs/COMMON_DISTRIBUTIONS.md), with KL/Bhattacharyya support | Logistic, skew/noncentral variants, generalized normal, stable and hyperbolic families |
| DIST-04 / P1 | Finite choices and count laws; negative binomial/hypergeometric now native | Real-shape failure counts and finite-population draws; count divergences and explicit finite-table MI | Beta mixtures, heterogeneous Bernoulli sums, noncentral and zero-truncated flavors |
| DIST-05 / P1 | Positive-valued scale/lifetime laws; lognormal/Weibull now native | Observation-ready kernels and analytic/guarded divergences; Gamma special-case conveniences remain | Inverse Gaussian, Rayleigh/Rice/Nakagami, generalized Gamma, fatigue-life and survival variants |
| DIST-06 / P1 | Bounded scalar laws; triangular/Kumaraswamy now native alongside Beta/Uniform | Kernels, adapters and guarded divergences; reusable bounded transforms remain | PERT, trapezoidal, raised cosine, logit-normal and continuous Bernoulli/binomial |
| DIST-07 / P2 | GEV/GPD implemented for modern.18 | [Parameter-dependent support and tail APIs](docs/DISTRIBUTION_BREADTH.md), including zero-shape Gumbel/exponential limits | Convenience Frechet/Lomax aliases, Zipf-Mandelbrot and further tail/truncation variants |
| DIST-08 / P2 | MVN/Dirichlet native; multivariate t and multinomial count vectors implemented | [Joint counts and complementary-block MI](docs/DISTRIBUTION_BREADTH.md), alongside elliptical t | Negative multinomial, Dirichlet count mixtures, joint survival and continuous-categorical |
| DIST-09 / P2 | Restricted Wishart, inverse-Wishart and LKJ integrated through modern.20 | [Covariance priors and KL/Bhattacharyya](docs/COVARIANCE_PRIORS.md) | Near-singular df, matrix normal/t/beta, matrix Langevin, Stiefel-uniform; support measures differ |
| DIST-10 / P1 | Construction/GMM kernels, mixed measures and bounded 6.1 GVM fitting/MI implemented | Affine/exp/monotone transforms, finite/half-infinite truncation, folding, wrapped Cauchy, count/scalar/GVM mixtures, GMMs, zero-adjusted counts, atoms/slabs, clipping and censoring evidence | Generic wrapped sums, compound Poisson-Gamma, mixed convolutions; higher-dimensional GVM fitting, component selection and broader mixture information |
| DIST-11 / P3 | Flexible systems and quantile-defined laws; wishlist | Valid parameter/monotonicity contracts before fitting APIs | Pearson, Johnson, metalog, quantile-parameterized, Tukey lambda and Wakeby |
| DIST-12 / P3 | Singular/degenerate and nonnumeric measures; Constant/Select native | Explicit distinction between atoms, densities and singular laws | Cantor, circular point masses; no fabricated Lebesgue PDF for a singular law |
| DIST-13 / P3 | Physical/scattering and random-matrix spectral laws; wishlist | Verify domain, reference measure and normalization first | Henyey-Greenstein, Mie, Marchenko-Pastur, Wigner, Tracy-Widom and other specialist laws |
| DIST-14 / P3 | Process-derived and niche discrete families; wishlist | A reusable phase-type/compound-count representation when justified | Absorption-time, branching, occupancy/partition and specialized empirical laws |

The first implementation plan is [von Mises and GVM](docs/GAUSS_VON_MISES_PLAN.md).
The nine D3 representatives have [passing CI and main-integration evidence](docs/COMMON_DISTRIBUTIONS_ACCEPTANCE.md);
consult that record for numerical/inference limits and the separate advisory timing result.
Underlying libraries already offer some scalar laws; see the inventory before writing
new kernels or adding dependencies. First-class support includes likelihood/inference
semantics, not merely calling another library's random-number generator.

## Named-distribution intake from the requested list

Source: Wikipedia contributors, [List of probability distributions](https://en.wikipedia.org/wiki/List_of_probability_distributions),
[reviewed revision 1373058746](https://en.wikipedia.org/w/index.php?title=List_of_probability_distributions&oldid=1373058746),
reviewed 2026-09-07. The following is a factual name/alias intake, including nested
variants and related families, **not a copy of the article's explanatory prose**.
Use primary literature or official implementation documentation for specifications.

This inventory retains even obscure candidates; they are not all equally useful or
equally well-defined. Names already listed as native in the support inventory remain
native, not new work. All other names are wishlist candidates unless the family row
explicitly records research; possible composition is not a validated implementation.
Duplicates/aliases are grouped. Several source placements need review: Kent/Bingham
are not scalar bounded-interval laws; scattering phase functions need an explicit
spherical measure; modified half-normal and skew-elliptical names do not establish
discrete support. Dirac delta/comb notation is not an ordinary continuous density API.

### Finite discrete names — DIST-04, DIST-07, DIST-12, DIST-14

- Bernoulli; Rademacher; binomial; beta-binomial; degenerate/point mass; discrete uniform.
- Hypergeometric; negative hypergeometric; Poisson binomial; Fisher's noncentral
  hypergeometric; Wallenius' noncentral hypergeometric.
- Benford; ideal soliton; robust soliton; finite Zipf; Zipf-Mandelbrot.

### Count, process and other names in the infinite-support intake — DIST-04, DIST-14

- Beta negative binomial; negative binomial/Pascal; extended negative binomial;
  geometric; generalized log-series; logarithmic series.
- Poisson; mixed Poisson; discrete compound Poisson; displaced Poisson; hyper-Poisson;
  general Poisson binomial; Poisson type distributions; Conway-Maxwell-Poisson;
  zero-truncated Poisson; Hermite; Skellam.
- Borel; discrete phase-type; Gauss-Kuzmin; Polya-Eggenberger; Yule-Simon;
  parabolic fractal; zeta/infinite Zipf; Hardy.
- Boltzmann and Maxwell-Boltzmann: resolve discrete energy-state versus continuous
  velocity/speed conventions (`DIST-13`) rather than copy a support label blindly.
- Skew elliptical (`DIST-03`/`DIST-08`) and modified half-normal (`DIST-05`): retain
  names for assessment, but do not inherit their placement in the source's discrete list.

### Bounded scalar names — DIST-06, DIST-10, DIST-11, DIST-12

- Beta; four-parameter Beta; arcsine; PERT; continuous uniform/rectangular;
  Irwin-Hall; Bates; logit-normal; Kumaraswamy.
- Logit metalog; bounded quantile-parameterized; raised cosine; reciprocal;
  triangular; trapezoidal; truncated normal; U-quadratic; continuous Bernoulli;
  continuous binomial/cobin.
- Dirac delta: record under point masses, not an ordinary continuous distribution.
- The source also names Kent, von Mises-Fisher, Bingham, Marchenko-Pastur and Wigner
  semicircle here; they are routed to directional/spectral families below.

### Circular, directional and scattering names — DIST-01, DIST-13

- Von Mises; wrapped normal; wrapped exponential; wrapped Levy; wrapped Cauchy;
  wrapped Laplace; wrapped asymmetric Laplace.
- Von Mises-Fisher; Kent; Bingham.
- Dirac comb/circular point mass (`DIST-12`); Henyey-Greenstein and Mie phase
  functions (`DIST-13`, requiring physical/measure specifications).
- User-requested addition beyond the source list: **Gauss-von Mises** (`DIST-02`).
  Later research additions: Mardia-Sutton, generalized von Mises, generalized Bernoulli
  GVM and multiple-angle joint models. These are distinct names, not aliases of GVM.

### Positive, lifetime and semi-bounded names — DIST-05, DIST-07, DIST-10, DIST-11, DIST-14

- Beta prime; Birnbaum-Saunders/fatigue life; chi; noncentral chi; chi-squared;
  inverse-chi-squared; noncentral chi-squared; scaled inverse chi-squared.
- Dagum; exponential; exponential-logarithmic; F; noncentral F; folded normal;
  Frechet; Gamma; Erlang; inverse-gamma; generalized Gamma; generalized Pareto.
- Gamma/Gompertz; Gompertz; half-normal; modified half-normal; Hartman-Watson;
  Hotelling's T-squared; inverse Gaussian/Wald; Levy.
- Log-Cauchy; log-Laplace; log-logistic; log-metalog; lognormal; Lomax;
  Mittag-Leffler; Nakagami; Pareto; Pearson type III.
- Phase-type; phased bi-exponential; phased bi-Weibull; semi-bounded
  quantile-parameterized; Rayleigh; Rayleigh mixture; Rice; shifted Gompertz;
  type-2 Gumbel; Weibull/Rosin-Rammler.

### Real-line and flexible-shape names — DIST-03, DIST-07, DIST-10, DIST-11, DIST-13

- Behrens-Fisher; Cauchy/Lorentzian; centralized inverse-Fano; Chernoff;
  exponentially modified Gaussian; Gaussian minus exponential; expectile.
- Fisher-Tippett/extreme value/log-Weibull; Fisher's z; skewed generalized t;
  gamma-difference; generalized logistic; generalized normal; geometric stable;
  Gumbel/type-1 Gumbel; Holtsmark.
- Hyperbolic; hyperbolic secant; Johnson SU; Landau; Laplace;
  Levy skew alpha-stable/stable; Linnik; logistic; map-Airy; metalog.
- Normal/Gaussian; normal-exponential-gamma; normal-inverse Gaussian; Pearson type IV;
  quantile-parameterized; skew normal; Student t; noncentral t; skew t;
  Champernowne; Tracy-Widom; Voigt/profile.
- Chen: retain from the source intake, but verify its positive lifetime support
  and parameterization under `DIST-05` rather than assume a real-line law.

### Parameter-dependent support — DIST-07, DIST-11

- Generalized extreme value; generalized Pareto; metalog (unbounded/bounded/
  semi-bounded variants); Tukey lambda; Wakeby.

### Mixed discrete/continuous — DIST-10

- Rectified Gaussian; compound Poisson-Gamma/Tweedie (the atom-plus-positive-density
  regime, not a blanket description of every Tweedie index).
- Family-level additions: zero-inflated, hurdle, censored and spike-and-slab laws;
  keep their different likelihood conventions explicit.

### Joint vector, count and simplex names — DIST-08, DIST-14

- Dirichlet; multinomial; multivariate normal; multivariate t; negative multinomial;
  Dirichlet negative multinomial; generalized multivariate log-gamma;
  Marshall-Olkin exponential; continuous-categorical.
- Ewens sampling formula; Balding-Nichols model: establish the exact random object
  and parameterization before assigning an element/result type.

### Matrix and geometric names — DIST-09, DIST-13

- Wishart; inverse-Wishart; Lewandowski-Kurowicka-Joe/LKJ; matrix normal;
  matrix t; matrix Langevin; matrix-variate Beta; uniform on a Stiefel manifold.
- Spectral laws: Marchenko-Pastur; Wigner semicircle; Tracy-Widom (also in the
  real-line intake). These are not interchangeable with matrix-valued distributions.

### Nonnumeric and miscellaneous families — DIST-10, DIST-11, DIST-12, DIST-14

- Categorical (native `Select`); Cantor; generalized logistic family; metalog family;
  Pearson family; phase-type family; mixture distributions.
- Related classification resources named by the source: relationships among
  distributions and ProbOnto. These are possible catalog aids, not distribution APIs.

## DIST-02 diagnostic extensions (2026-09-07)

- **KL and canonical/Mahalanobis utilities — validated, integrated on main at `3615e26e`:**
  see [diagnostic contracts](docs/GVM_DIAGNOSTICS.md).
- **Circular/mixed moments and exact angular conditionals — integrated on main at CI-verified `df5a7bf4`:**
  [physical-coordinate summaries and hierarchical examples](docs/GVM_MOMENTS.md).
  Reverse conditionals and general posterior moments are not implied by this support.
- **Finite-concentration score calibration — integrated on main at CI-verified `755eb425`:**
  [CDF, direct survival and squared-score quantiles](docs/GVM_SCORE_CALIBRATION.md),
  with independent fixtures and known-kernel coverage tests. Not a fitted-parameter
  confidence procedure or an operational decision policy.
- **Analytic state gradients — integrated on main at CI-verified `141dcc15`:**
  [Log-density and squared-score derivatives](docs/GVM_GRADIENTS.md), in physical
  coordinates and per radian. Parameter gradients, Hessians and gradient-based inference
  algorithms are not implied.
- **Third-order sparse quadrature — on main at CI-verified `b06e957f`:**
  [Scalar/vector expectations](docs/GVM_QUADRATURE.md) with 2n+3 signed-weight nodes,
  a specified canonical exactness class and explicit failure examples. No automatic
  error bound or refinement; not a filtering implementation.
- **Positive-weight tensor reference — on main at CI-verified `9cbcce00`:**
  [Adjustable Gaussian/angular order](docs/GVM_TENSOR_QUADRATURE.md), streamed points,
  exponential callback-budget guard and analytic accuracy-versus-cost cases. Positivity
  is not accuracy.
- **Budgeted order-comparison diagnostics — on main at CI-verified `4f90f815`:**
  [Four-corner Gaussian/angular comparisons](docs/GVM_QUADRATURE_COMPARISON.md),
  total callback-budget preflight, per-output tolerance flags and directional changes.
  Explicit false-agreement tests prevent treating these diagnostics as certified error
  bounds or automatic stopping criteria. No new sampler or parallel execution mode.
- **Bhattacharyya divergence — bounded Scala API on main at CI-verified `251f9540`:**
  [Exact angular reduction and Fourier/Gaussian series](docs/GVM_BHATTACHARYYA_RESEARCH.md)
  with 12 research tests and passing CI at `b5da340c`, independent positive integration
  and an analytic truncation bound. The [guarded Scala API](docs/GVM_BHATTACHARYYA.md)
  now adds scaled coefficient evaluation, exact reductions and explicit unresolved
  outcomes, initially for nonidentity concentrations through 50 and dimensions through
  32. A [matched-accuracy timing study](docs/GVM_BHATTACHARYYA_PERFORMANCE.md) now records
  substantial six-dimensional tensor-grid savings and faster reduced/reused counterexamples;
  study is integrated on main through CI-verified `e30c8b03`. Wider concentration
  support and rigorous rounding-error certification remain separate work.
- **Bhattacharyya numerical reliability — stress grid on main at CI-verified `e30c8b03`:**
  [96 fixed pairs at three tolerances in both directions](docs/GVM_BHATTACHARYYA_RELIABILITY.md),
  with high-precision oracles and representative independent positive integration controls.
  All 460 resolved comparisons meet requested accuracy; 116 remain explicitly unresolved.
  This does not broaden concentration/dimension caps or establish a statistical success rate.
- **Positive scalar Bhattacharyya integration — research CI passed:**
  [Positive-integrand assessment](docs/GVM_BHATTACHARYYA_POSITIVE_RESEARCH.md) avoids signed-series
  cancellation on 84 scalar fixtures and checks ten unequal-concentration pairs. Seven
  tests cover accuracy, budgets, cancellation and range/precision refusals.
  [CI passed at `70b083f4`](https://github.com/mattwilkinsphoto/figaro/actions/runs/34194233164).
  Integrated on main through CI-verified `a54d665e`. No automatic fallback or wider caps.
- **Positive scalar Scala comparison — public opt-in API, integrated on main at `21269b97`:**
  The [physical-kernel prototype](docs/GVM_POSITIVE_SCALAR_PROTOTYPE.md) has moved into
  the [public scalar comparison](docs/GVM_SCALAR_BHATTACHARYYA.md). It retains the
  oracle grid, preprocessing-error estimates, budgets, interruption and concurrency
  controls, and adds analytic shortcuts, near-limit tests and executable user examples.
  `Estimated` is not a certified bound; no automatic Fourier fallback or multidimensional extension.
- **Scalar method-selection evidence — integrated on main through CI-verified `42d4ec1f`:**
  The [matched-accuracy study](docs/GVM_SCALAR_PERFORMANCE.md) retains three fresh JVMs,
  eight fixtures and 336 rounds at a 1e-8-nat target, with 13 evidence/oracle checks.
  Fourier is the starting choice for ordinary coupled cases; positive integration
  recovers the tested eligible tiny-overlap refusals.
- **Audited scalar totals — integrated on main at CI-verified `213aa587`:**
  [Profile-driven bookkeeping improvement](docs/GVM_SCALAR_AUDITED_TOTALS.md) retains
  mandatory fresh final sums, matches the frozen control on 299 differential comparisons,
  and improves three fixtures by about 2.9–7.75x across three JVMs. Six evidence/provenance
  tests protect the 126 timing records and frozen control. Residual integrand and
  initial-panel work are the next performance candidates, not relaxed error safeguards.
- **Scalar tail-radius selection — research-only assessment complete:**
  [Positive cell-minimum bounds](docs/GVM_SCALAR_TAIL_ASSESSMENT.md) reduce the candidate
  radius in 49 of 84 fixtures; the curved fixture's initial partition falls from 4,650
  to 1,494 panels while the difficult tiny-overlap case retains its wide radius.
  Seven tests include oracle validation and evidence freshness. The follow-on
  [test-only JVM candidate](docs/GVM_SCALAR_TAIL_JVM.md) now has outward-rounded cell
  arithmetic, independent phase-bound controls and setup-inclusive timings: about 2.54x
  on the costly curved fixture, little change on four others. Its original 325-test
  milestone is preserved in the report. [Production integration](docs/GVM_SCALAR_TAIL_PRODUCTION.md)
  now retires duplicate prototype code, adds 44 held-out/boundary fixtures and passes
  319 distinct modernization tests, artifact checks and the published consumer.
  A repeated timing study retains about 2.53x on the curved fixture. Integrated on main
  at CI-verified `f4884cfb`; this targeted milestone is complete, with no further scalar
  micro-optimization scheduled here.
- **Mutual information — approved implementation milestone:** the
  [guarded GVM diagnostic](docs/GVM_MUTUAL_INFORMATION.md) uses analytic conditional
  entropy and one-dimensional Fourier marginal integration, with independence controls,
  high-precision oracles and numerical refusal statuses. It measures the full linear
  vector versus angle within one law, not the difference between two GVMs.
- **Cross-family information measures — approved continuing direction:** retain KL,
  Bhattacharyya and MI in the capability assessment for all broad distribution families.
  Follow [INFO-01 through INFO-05](docs/INFORMATION_METRICS_ROADMAP.md): inventory and
  conventions, exact finite-discrete/Gaussian representatives, guarded numerical methods,
  then specialized variants. Keep Mahalanobis scoring separate and applicable geometry
  explicit. This is a roadmap, not current blanket support or an immediate universal API.

These additions retain the domain-independent scope and do not authorize a report-fusion,
tracking or propagation implementation. They follow the KL/residual milestone.

## Particle-diversity robustness: bounded experiment complete

**PF-DIVERSITY-01 — tested; not promoted.** The [literature assessment and bounded plan](docs/PARTICLE_DIVERSITY_RESEARCH.md)
addresses the finite-population mode depletion recorded during 7.2 validation.
All three stages are complete: diagnostic/cost instrumentation, a test-only
fixed-budget experiment on explicit density-evaluable states, and a no-promotion
review. See the [executed results](docs/PARTICLE_DIVERSITY_STATUS.md) and unchanged
[protocol](docs/PARTICLE_DIVERSITY_PROTOCOL.md). Correctness screens passed, but
the selected option failed accuracy/diversity gates. Released estimators/defaults
are unchanged; no consumer release is warranted. The separate single-selection
follow-up is recorded below as PF-DIVERSITY-02; it does not overwrite this result.

## Resampling schedules: shipped in 7.3.0

**PF-DIVERSITY-02 — bounded integration shipped and verified in 7.3.0.**
The [frozen follow-up](docs/RESAMPLING_SCHEDULE_PROTOCOL.md) and
[held-out result](docs/RESAMPLING_SCHEDULE_STATUS.md) support reviewing one-selection
and retained-weight fixed-budget filtering. The selected ESS75/N256 combination
passed the predeclared accuracy, depletion and measured-resource gates, including
one unseen finite-state fixture. That research alone changed no runtime API/default.
The subsequent production review addressed finite-resolution selection, lifecycle,
numerical and packaged-consumer contracts; .75 is not a universal recommendation.
The [separate fixed-budget API](docs/FIXED_BUDGET_FILTER.md) and
[integration validation](docs/FIXED_BUDGET_STATUS.md) preserve stopping behavior.
The [decision-focused repair](docs/STRATIFIED_INTEGRATION.md) passed all local and
remote gates, completing this bounded integration milestone. Historical frequent
CDF refusals remain recorded separately. Numerical/resource limits still apply,
especially ambiguous nonuniform populations above 4096. See [7.3.0 readiness](docs/RELEASE_7_3_STATUS.md);
no hidden fallback, default threshold or stopping-estimator change was introduced.

## Promotion record template

For a new item record: `ID`, `family`, `status`, `priority`, `user problem`,
`current/native/composable alternative`, `precise mathematical definition`,
`first representative`, `later variants`, `dependencies and licenses`,
`inference support targets`, `numerical and statistical tests`, `performance evidence`,
`exclusions`, and `completion commit`. Use the GVM plan as the first worked record.

Support for broad families does not mean implementing a single universal distribution
class. Reuse kernels and construction rules where sound; give different supports and
reference measures distinct contracts. Favor a small reliable core over a long list of
constructors with incomplete likelihoods.
