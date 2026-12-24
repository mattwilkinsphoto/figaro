# When is a measured observation channel good enough for a decision?

**Research only.** Figaro 7.8.0 accepts caller-supplied tables through
[ValueOfInformation.compare](VALUE_OF_INFORMATION.md). It does not estimate or
certify those tables. See [QOI-01](RESEARCH_REFERENCES.md#qoi-01) and
[ISRHC-01](RESEARCH_REFERENCES.md#isrhc-01).

## Why check twice?

Imagine an inspection followed by a choice between two equally likely bins.
A correct choice earns one unit. With symmetric accuracy p, following the
report instead of guessing improves expected utility by p − 0.5 before cost.
At an estimated accuracy of 0.75 and a fee of 0.23 the net advantage is 0.02.
At actual accuracy 0.72 it is −0.01. A three-point error fits inside a
five-point calibration tolerance yet reverses the choice. At a fee of 0.10
both models favor inspection. Price changes the consequence of the error.

The earlier A1–A3 synthetic study checked ordinary frequencies, including
silent readings and dependent observations. In one confirmation case, two
silent attempts reversed a close choice after fitting. In another, neither
split contained a particular report pair. Smoothing estimated about 0.000019
against a known probability near 3.1 × 10⁻¹³. The prototype could convert
a failed audit to an action. It remains a test tool. Absence in a sample does
not establish a structural zero.

## Which evidence matters?

Zhao and colleagues connect calibration to decisions over a restricted action
class. Rossellini and colleagues examine which binary calibration errors can be
tested. Pérez-Lebel and colleagues distinguish miscalibration from information
lost by grouping observations. These motivate measuring policy loss alongside
frequency error. We do not transfer a classifier guarantee to a sequential
planner. Following the separation of fitting and testing in Learn then Test,
keep independent labeled trials and declare every comparison in advance.
Bovy and colleagues show why the timing of uncertainty matters in a POMDP.
Here the unknown channel is fixed for the first reading. Later actions keep
their original interpretation of the report.

## Bounded experiment

Check two independently labeled binary rows after fitting on separate data.
Use simultaneous exact binomial intervals. Keep unexplained silence, a missed
deadline and an unrequested reading distinct. Preserve all earlier adverse
controls separately. When an interval touches the unresolved rare region,
withhold a qualification claim. For eligible rows evaluate the four corners
of the interval rectangle plus the fitted channel. Freeze both nominal plans.
Under each plan the expected return is affine in the two row probabilities.
The best competing return is a maximum of affine functions, so the regret
of a fixed plan is convex. Its maximum, and the extremes of the net advantage,
occur at corners. This argument assumes unchanged branch support, fixed priors
and rewards and a single uncertain observation. It does not cover repeated
use of the same unknown parameter. The [released screen](VALUE_OF_INFORMATION.md#numerical-and-economic-decisions)
still determines the recommendation on each supplied scope.

## What the three stages found

**Keep this an offline diagnostic.** It identified costly mistakes, but
also withheld sound choices. No calibration type or revised planner ships.

1. Analytical controls reproduced the previous calibration and policy
   regressions, including the failed-audit conversion, rare histories,
   missing reports, incompatible branches and near ties. These are reused
   controls. Two-bin hand calculations checked fee, sign and regret.
2. Qualification used 48 new cases. At 0.01 utility per episode a frequency
   audit followed by the nominal comparison gave 25 clear recommendations.
   Checking the fitted channel and the four corners retained 16, flagging
   two incorrect purchases and seven correct declines as sensitive.
3. Fresh confirmation used 48 different cases with a separate generator and
   rational enumeration of all six policies. At the same threshold, five
   incorrect purchases and seven correct declines became sensitive. Both
   methods retained all 16 deliberately clear cases. This is algorithmic
   independence within the project. No external replication is claimed.

| Fresh confirmation, 48 cases | Frequency audit and nominal decision | Also check corners |
| --- | ---: | ---: |
| Buy | 13 | 8 |
| Decline | 15 | 8 |
| Sensitive | 0 | 15 |
| Inconclusive | 3 | 0 |
| Audit withheld before planning | 17 | 17 |
| Wrong among decisive calls | 5 of 28 | 0 of 16 |

Each experiment used eight cases each of strong gain, strong loss, small
loss, a 0.033 reliability shift, a 0.10 shift and an allowed but rare
outcome. The fitted channel used half-count smoothing on 8,192 independent
labeled trials per state. Another 16,384 trials per state supplied
Clopper–Pearson limits with tail probability 0.05 / 3,072. The original
±0.05 containment gate stayed in force. The additional audit withheld
intervals extending below 0.01 or above 0.99. This tail rule concerns
frequency. The utility threshold is a separate economic input.

In one confirmation case a fitted advantage of +0.01009 became a loss
of 0.019 under the generating probabilities. In another, a correct decline
was withheld because a corner favored acquisition by only 0.00049.
The latter illustrates the cost of requiring a decisive margin at every
corner. At the higher 0.05 utility threshold both methods already retained
16 decisions without a wrong call. The extra check evaluated about 193
planner nodes per admitted case versus 52 for nominal alone at 0.01.

The trials deliberately stress boundaries. They do not estimate field
error rates. The two-state tests included an optional fixed delay with
no discount or changed state. No new evidence supports repeated uncertain
measurements or learned dependencies. In the absence of a cost for
deferral, fewer mistakes among fewer answers do not establish higher
expected utility. Before adopting an automatic rule, compare fallback
actions under a declared cost using new data and unchanged refusal gates.


## Sparse outcome benchmark

**Proposed research only.** A correct solution of a fitted model can still
give poor advice. For example, one disputed positive may determine whether
a second observation appears worth its price. Test that dependency before
spending more computation on a larger policy.

### 1. Qualify the decision in each context

Publish a small reproducible synthetic fixture with known truth, a split
manifest and exact policy values. Include two contexts with different signal
quality, a weak label, a silent first channel despite a second event, a
sparsely sampled context and a flat alternative channel. Vary duration and
source quality independently. When they co-vary in field observations,
report the confounding and avoid attributing the difference to either.

- Record label origin, confidence, verification status, observation identity,
  acquisition time and availability time. Keep review leads separate from
  adjudicated outcomes. Count eligible, reviewed, verified and positive cases
  by context and split. Zero observed positives cannot prove zero utility.
- Hold out whole episodes and time blocks according to the intended use.
  Fit channels, thresholds and a simple above-training-median rule within
  each training fold. Compare pooled and conditional fits with that rule,
  including a duration-matched version. Repeated splits of one small sample
  remain exploratory. Reserve a genuinely new panel for confirmation.
- Freeze costs and sensitivity ranges first. Omit disputed labels, then
  recode them under each plausible interpretation, refitting each time.
  Show which recommendations change. Preserve Sensitive and Inconclusive
  outcomes and record insufficient support separately. Price any fallback
  such as waiting, another read or manual review. Never count abstention
  as a free correct decision.
- Under identical minute budgets report held-out misses, workload, coverage,
  log and Brier scores, and excess loss relative to the simple rule.
  Report regret against the exact benchmark where truth is known. If two
  policies select the same cases at the same cost, neither has demonstrated
  an advantage. Keep unverified outcomes unknown and report lead exposure
  separately from recall.

### 2. Explain a sequential decision

Start with a recorded signal, an optional second reading and a final review
choice. Compare a conditional second channel with an independence assumption
and a flat channel. Trace the prior, available evidence, conditional table,
posterior, branch values and costs. Explain a skip, including whether the
reading was unavailable, redundant, late or too expensive. Key evidence by
source and event so a derived score cannot reuse the same report as a new
independent observation.

Observed silence has a likelihood. A missing reading supplies no report
value, although availability itself may carry information if modeled.
A structural zero requires a model constraint. Exercise occlusion, a
delayed arrival and two events inside one reporting interval. Recompute
small policies independently and track changes across costs and label fits
even when the solvers agree. Keep these checks ahead of larger search limits.

## After calibration

### 3. Allocate review time and revisit decisions

Charge actual review duration and acquisition overhead. Reserve a declared
portion of the budget for randomly checking otherwise skipped cases. Log
selection probabilities and audit yield so the chosen policy does not
control all future labels. Replan on arrival of the next report using only
information then available and the remaining minutes. Require independent
confirmation with fresh, adjudicated field observations before promotion.
These are proposed controls, separate from the completed synthetic audit.


A scheduler must choose repeatedly. The proposed ISRHC comparison starts with
one resource, two binary targets and a choice of one reading or waiting.
Compare a one-step rule, round robin, a fixed sequence, rolling open-loop
planning and full finite feedback. Replan after the first observation and
measure loss against exact feedback before approximating the search.
Report task utility, information gain, refusals and total work separately.
A measurement can reduce entropy while leaving the best action unchanged.
Validate belief transfer and a separate information objective before any
runtime proposal. No larger model limits or autonomous tasking are implied.
