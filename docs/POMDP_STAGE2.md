# DEC-03 · Stage 2 finite-horizon POMDP qualification

**Passed the frozen test-only gates.** The [Scala candidate](../tools/finite-pomdp/BeliefProbe.scala)
selected a policy with zero exact regret at every tested decision history.
The independent Stage 3 panel remains reserved. Figaro 7.6.0, its defaults
and its stopping behavior are unchanged. No planner API has been promoted.

## What observations changed

In the two-step inspection example, a 75% accurate signal lets the planner
change its next guess. At cost 0.20 the policy inspected, followed the
report and earned 0.55 in expectation. The best fixed sequence earned 0.50.
At cost 0.30 it waited and earned 0.50. At 0.25 both actions were optimal.

The distinction matters when choosing a planning method. A signal can change
a belief without changing which action is best. Of the 48 generated models,
21 benefited strictly from acting on reports and 27 tied the best fixed
sequence. The median improvement was zero. These are designed test cases
with different reward scales. Their frequencies do not estimate field performance.

| Panel | Models | Reachable decision histories | Action values | Strict gain over fixed sequence |
| --- | ---: | ---: | ---: | ---: |
| Retained controls | 41 | 521 | 1,379 | 26 |
| Tiny exhaustive | 16 | 208 | 416 | 5 |
| Informative silence | 16 | 688 | 1,376 | 6 |
| Asymmetric and time-varying | 16 | 848 | 1,696 | 10 |
| Total | 89 | 2,265 | 4,867 | 47 |

No policy did worse than the best fixed sequence. On four-stage Tiger,
the candidate listened first. Exact forward replay returned 773/1600
(0.483125) versus −175/64 for the best fixed sequence. The [Stage 1
analysis](POMDP_STAGE1.md) documents the published and external comparison.

## How the comparison worked

The [adapter](../tools/finite-pomdp/BeliefProbe.scala) accepts ordered,
dense finite input tables. It constructs a validated DEC-01 model and
checks its canonical successor support against the original input. Each
stage has an action menu common to all hidden states. Reports follow the
transition. The decision can use the observed history, never the current
hidden state or an unreported reward. The adapter uses no randomness or
filter state. It retains alternative branches for the test trace, extracts
only the chosen plan and evaluates that plan again with the same preflight.

The [harness](../tools/finite-pomdp/QualifyBeliefs.scala) received model
inputs only. [The scorer](../tools/finite-pomdp/qualify.py) independently
checked every positive history, including off-policy histories and
8,787 leaves. It compared the exact rational value to replay of the
chosen continuation from each local belief. It separately checked the
gap to the rationally verified LP upper bound. This avoids treating
floating-point optimizer choices as infallible.

- The [frozen Stage 1 references](POMDP_VALIDATION_V1.md) recomputed all
  89 models. Exact enumeration and unpruned vectors agreed over 136,292
  policy trees across 80 models. Four-stage Tiger and eight four-stage
  generated cases exceeded the 10,000-tree ceiling. They retained all
  other checks, including conditional backups, LP certificates and replay.
- 7,132 LP solves passed the original checks, including forced actions.
  Maximum primal residual was zero. Maximum scaled dual violation was
  6.67 × 10⁻¹² and scaled gap was 3.71 × 10⁻¹⁶ or less.
- Existing Figaro graph controls ran again on the 7.6.0 jar. The nine
  unchanged external comparisons reused the recorded Stage 1 R transcript.
  The generated cases have no separate R comparison.
- The 2,240 clearly separated choices all agreed. The remaining histories
  had 17 exact ties, three small nonzero gaps and five single actions.
  The candidate selected the first computed maximizer. Agreement on replay
  does not establish identical action labels on near ties.

## Numerical and failure gates

| Check | Worst observed | Frozen allowance |
| --- | ---: | ---: |
| Absolute component or report probability error | 2.39 × 10⁻¹⁶ | 10⁻¹² |
| Posterior L1 error | 2.83 × 10⁻¹⁶ | 10⁻¹⁰ |
| Rare positive report relative error | 2.02 × 10⁻¹⁷ | 10⁻⁸ |
| Absolute action-value error | 9.35 × 10⁻¹⁵ | 10⁻¹⁰ × (1 + absolute reference) |
| Absolute local optimal value error | 1.52 × 10⁻¹⁵ | same scaled gate |
| Absolute fixed-policy evaluation error | 1.27 × 10⁻¹⁵ | same scaled gate |
| Exact regret on replay | 0 | same scaled gate |
| Certified upper gap | 8.27 × 10⁻¹⁶ | same scaled gate |

Nonzero maxima are rounded upward. All 10,963 positive report branches
remained reachable. The structural zero had no posterior. The one rare
report at probability 5 × 10⁻¹³ yielded the correct conditional decision
and exact initial value 0.5000000000005. This distinguishes a representable
rare event from the separate adverse case where two positive binary64
inputs multiply to zero. The latter received a numerical refusal.

All 31 expected refusals passed (17 invalid, eight capacity, three
unsupported, two numerical and one impossible). They include an invalid
unreachable observation row, malformed fixed plans, hidden menus, reward
feedback, overflow and unsupported early termination. A separate small
row correction preserved positive support and both correction records.
No valid-panel model was refused. No exceptions were reclassified.

## Resource limits and measurement

The panel expanded 11,052 nodes and charged 61,254 transition and report
cell visits across optimized runs. Every actual count matched a separate
recount and stayed within its preflight. The maximum on this panel was
Tiger at 1,555 nodes and 5,794 visits against a 6,312-visit bound. The
additional five-stage probe accepted 9,331 nodes. Six-stage Tiger was
refused before expansion at 55,987 projected nodes. Each of the three
caller budgets refused one below the four-stage requirement and accepted
at the requirement and one above.

DEC-01 construction has its own recorded entries, cells and operations.
Each planning budget includes one adapter validation pass over the raw
and canonical pairs and one expansion pass. Zero transition entries removed
by DEC-01 need no expansion visit. Each fixed-policy run includes the same
validation charge even when reusing a prepared model. Counters are logical
table cells, with local arithmetic and temporary allocations outside that unit.

On one Windows JVM run, median input parsing took 0.155 ms, preparation
0.237 ms (including 0.111 ms median DEC-01 construction), optimization
0.253 ms and fixed-policy extraction and evaluation 0.149 ms. The entire
panel process took 0.528 s. The largest observed [Windows peak working
set](https://learn.microsoft.com/en-us/windows/win32/api/psapi/ns-psapi-process_memory_counters)
was 168,284,160 bytes (160.5 MiB), polled 93 times at a nominal 5 ms
interval. This includes JVM overhead and trace writing. The external
reference calculation ran concurrently. This single run has no warm-up,
replication or latency guarantee. It excludes compilation and reference
time. No speedup claim follows.

## Reproduction and decision

See the [run instructions](../tools/finite-pomdp/README.md) and
[bounded plan](FINITE_HORIZON_POMDP_PLAN.md). The source and data pin was
written before the candidate ran. SHA-256 values use LF for text.

| Input | Digest |
| --- | --- |
| Stage 1 manifest | `857da76c977c23de380e8b562e772d40d99527136ffb42ee044efea791274b83` |
| Qualification including retained cases | `8689698f65accfe399693f112c0d91523104fa18df84fa20bd874a9e69b5c36a` |
| Scala adapter | `d2d11198cd6428020a3614587f9b2bf8404d6882819ee2fda1f52be449faad93` |
| Scala harness | `6280ef8dd07bb341e565ba5d7a335a8f0c37318bd97a29ad2993685b07e7b8c9` |

**Proceed to independent confirmation only.** The 89 models use two or
three states and horizons up to four. The extra work probes do not qualify
the whole capacity envelope. Rare-event coverage rests on one representable
example. Before opening the separate panel, freeze a separately authored
generator, verify no overlap and pin the candidate. Retain the original
controls and add fresh adverse variants, particularly rare branches and
delayed changes in the best action. A pass would permit an API review.
QoI and VoI extensions remain deferred.

[Planning](RESEARCH_REFERENCES.md#pomdp-01) ·
[Validation](RESEARCH_REFERENCES.md#pomdp-02)
