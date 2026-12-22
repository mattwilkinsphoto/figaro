# DEC-03 · Initialization precision selection protocol S1

Retain [v1.1](POMDP_VALIDATION_V1.md), [R1](POMDP_REPAIR_PROTOCOL.md),
[R1.1](POMDP_RECHECK.md) and [A1](POMDP_ADAPTIVE_PROTOCOL.md). Freeze before
measurement. Do not tune, drop failed results or replace panels. No runtime
promotion. Both existing solvers preserve exact intermediate values.

1. Verify the A1 archive and retained locks. Repeat arithmetic, graph and
   external controls. Use 12 independent two-state designs, seeds 3030700
   through 3030711, and five probability grids per design. Keep rewards,
   topology, discount, terminal values and ordering fixed. Round each
   probability to the nearest tick on denominators 32, 4096, 2²⁴, 2⁵¹
   and 1000, then take its complement. Require positive probabilities,
   common support, at most half a tick of change and unique rational and
   binary tables. Compare both pinned solvers and independent references
   on all 60. Preserve the original 336 cases in subsequent stages.
2. Compute maximum reduced binary denominator exponent b for canonical
   initial, transition and report probabilities during validation. Choose
   adaptive arithmetic only if (1 + 2H)b ≤ 48 at horizon H. This reserves
   five of 53 bits beyond a path probability grid. It is a cost heuristic,
   never an accuracy test. Reuse the decision for fixed policy evaluation.
   No new table pass. Lock the candidate, harness, scorers and bytecode
   before execution. Require correct routing against an independent
   rational calculation, both routes, all 396 controls and 37 refusal probes.
3. Only on a clean qualification, lock a separate generator, candidate and
   qualification evidence before opening 48 fresh models (3030800–3030847,
   three ordered strata of 16 as before) and 16 fresh stresses (four each
   for cancellation, subnormal observations, deferred utility and precision
   boundaries). Also use 12 new paired designs (3030900–3030911) across
   the same five grids. Retain all 396 cases. Seal 520 unique rational
   and binary tables before reference or candidate runs. Require all
   earlier controls, independent references and identical non-timing traces
   for all three methods. Recheck adverse probes separately. No allowed
   extra refusals. If verification fails preserve all evidence and stop.

## Additional performance decision

Three fresh JVMs per method, 1 GiB heap, no explicit warm-up, rotating
order exact/adaptive/selector, adaptive/selector/exact, selector/exact/adaptive.
In Stage 1 use exact then adaptive, reverse, then exact then adaptive.
Use the same deterministic shuffled table order for each method per stage.
Separate instrumented runs check route choice. Report process wall time,
peak working set and solve medians. Charge each workflow the measured
prepare time (including validation, construction and selection), optimization
and fixed-policy evaluation once. Exclude parsing, trace writing and
separate diagnostic runs from workflow time.

To recommend selection require median summed workflow time across runs
on the 124 fresh cases at least 10% below the faster fixed strategy,
no more than 10% above exact on any fresh matched grid or the combined
panel, and faster than both fixed arms on fresh total in at least two
of three rounds. These are additional project decision thresholds. They
do not change the frozen numerical or resource gates. Treat timings as
descriptive. A miss parks the selector and retains the exact reference.

[Planning](RESEARCH_REFERENCES.md#pomdp-01) ·
[Controls](RESEARCH_REFERENCES.md#pomdp-02)