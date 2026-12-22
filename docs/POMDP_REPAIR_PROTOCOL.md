# DEC-03 numerical repair protocol R1

This annex retains the [v1.1 gates](POMDP_VALIDATION_V1.md), [adverse
specification](POMDP_CONFIRMATION.md) and [capacity contract](FINITE_HORIZON_POMDP_PLAN.md).
No change to accuracy, timing, support, work, refusal or usefulness requirements.
No skipped failures, reseeding, solver retries or tuning from confirmation.
A passing study permits API review only.

1. Recheck the failed archive. Use exact rationals for the binary inputs,
   error radii for products and sums, and a JVM product-residual and scaling
   experiment. A missing original failure, unexplained reference disagreement
   or failed diagnostic blocks advancement.
2. Freeze the new test-only search, compiler output, harness and scorer before
   scoring. Keep the unchanged validation adapter and use the original Scala
   harness with only its search imports redirected. Recheck all 150 models,
   all 37 refusals, nine stationary R comparisons, graph controls, fixed
   policies and the three work budgets. Verify the prior reference hashes.
   Require both frozen checkers, forward replay at all histories and the
   original inspection reversal. Additionally require correct decisions on
   all three retained cancellation scales and the subnormal posterior.
   Run one paired baseline JVM on identical inputs. Record construction,
   solve and fixed-policy times, process peak memory and logical work.
   Timing is diagnostic. A failed regression prevents opening new seeds.
3. On a clean regression only, pin a separately written generator and
   adverse variants before generating 48 new models. Use CPython 3.12
   seeds 3030400 through 3030447 in three ordered strata of 16 (tiny
   exhaustive, informative silence, asymmetric time-varying). Use new
   independent stress variants for reward cancellation, late utility,
   delayed decisions, and rare posteriors. Require disjoint rational
   and binary encodings, exact generation hashes and no previous seed.
   Freeze inputs before reference or candidate execution. Recheck all
   original regressions and refusal probes. No new allowed refusal.
   Run the frozen reference, local LP certificates, tiny enumeration within
   the original ceiling, the original scorer and independent path checker.
   Also compare the candidate with independent exact arithmetic on the
   binary inputs. Record representational ambiguity and all failures.
   Keep a failed candidate and all logs even if only one case fails.

Charge DEC-01 construction separately as before. For each search charge
one adapter validation pass and one visit per traversed transition pair
or observation cell. Exact operations use the same traversal, with no
additional scan of source tables. Use the existing counters and caps.
Record the additional arithmetic and memory cost separately. Do not infer
latency or memory bounds from visit counts.

[Planning](RESEARCH_REFERENCES.md#pomdp-01) ·
[Validation](RESEARCH_REFERENCES.md#pomdp-02)
