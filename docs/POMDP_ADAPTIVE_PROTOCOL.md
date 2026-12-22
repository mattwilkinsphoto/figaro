# DEC-03 · Adaptive precision protocol A1

Keep the [frozen gates](POMDP_VALIDATION_V1.md), [R1](POMDP_REPAIR_PROTOCOL.md)
and [R1.1](POMDP_RECHECK.md) requirements. Only an API review can follow.
No production changes, panel substitution, omitted failures or post-score
tuning. Preserve all attempts. A gate failure ends advancement.

1. Verify the prior archive and reproduce its locks. Use independent exact
   arithmetic to check the product and sum filters, output rounding, local
   support and counterexamples including cancellation, subnormals, overflow
   and lost continuation values. Require zero incorrect fast acceptances
   and exercise both paths. Apply the same witnesses on the JVM before
   qualification. Recheck stationary and graph controls.
2. Freeze the isolated Scala implementation, harness, driver and binary.
   Run all 272 retained models and all 37 refusal probes, including the
   original work boundaries. Compare against the previous exact-intermediate
   jar on identical inputs. Require identical non-timing traces, the original
   scorers, independent binary and rational checks, all inspection controls
   and evidence of both precision paths. Measure three new JVM pairs in
   alternating order, exact first, 1 GiB heap, no warm-up. Use medians of
   run medians and record whole-process cost and peak working sets. Count
   arithmetic decisions separately from table visits. Timing is descriptive.
3. After a clean gate only, lock the new independent generator before use.
   Use CPython 3.12 seeds 3030600–3030647 in three ordered groups of 16
   (tiny exhaustive, informative silence, asymmetric time-varying).
   Add 16 fresh stresses, four each for cancellation, rare reports, delayed
   utility and high-significand probability tables. Include all 272 previous
   models and 37 refusal probes. Verify disjoint rational and binary encodings
   and seal inputs before reference calculation or candidate runs. Require
   independent exact backups, forward policy replay, LP certificates,
   tiny enumeration under the original cap, binary verification and matching
   non-timing traces against the prior repair. Record runtime separately by
   input mix. No automatic promotion even after a pass.

[Planning](RESEARCH_REFERENCES.md#pomdp-01) ·
[Validation](RESEARCH_REFERENCES.md#pomdp-02)