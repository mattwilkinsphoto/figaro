# DEC-03 · Independent confirmation and promotion review

**Decision — hold.** The frozen test-only candidate passed the 48 new
models and all 89 retained models. Three of 13 separately frozen, valid
stress models failed. Each produced a wrong action outside the allowed
ambiguity band. These are release-blocking results for this candidate.
The frozen [validation rules](POMDP_VALIDATION_V1.md) require a revised
freeze and fresh confirmation after repair. The independent check was
computational. No external human review is claimed.

## Panel and controls

The [specification](POMDP_CONFIRMATION.md) was pinned before generating the
panel. The [new generator](../tools/finite-pomdp/confirmation_models.py)
uses random partitions of 32 and a distinct stage design. All 41 original
anchor tables matched their separate encodings. None of the 48 new cases
or 13 additional valid challenges duplicated an existing model, checked
both as rational tables and as binary64 transport rows. The original candidate
jar ran unchanged. All 89 previous model traces matched their previous
decisions, beliefs, scores and work. Timing was excluded from that comparison.

| Group | Passed | Decision histories | Action values | Better than best fixed sequence |
| --- | ---: | ---: | ---: | ---: |
| Retained | 89/89 | 2,265 | 4,867 | 47 |
| Fresh tiny | 16/16 | 208 | 416 | 4 |
| Fresh informative silence | 16/16 | 496 | 992 | 8 |
| Fresh asymmetric and time-varying | 16/16 | 808 | 1,616 | 12 |
| Additional valid stress cases | 10/13 | 62 | 92 | 7 |

On the 48 new models, exact regret was zero at all 1,512 decision
histories. The largest absolute Q error was below 1.96 × 10⁻¹⁵ and the
largest posterior L1 error below 2.47 × 10⁻¹⁶. Using reports improved
expected return in 24 cases and tied the best fixed sequence in 24.
This split describes the fixture design. It cannot predict the fraction
of applications that benefit.

All 31 original and six additional expected refusals matched. There were
no unexpected refusals. The separate rare cases at scales 2⁻³⁴, 2⁻⁸⁰ and
2⁻⁵⁰⁰ recovered the required 5/8 posterior. The delayed decision switched
at the expected cost, including the exact tie. The split channel, delayed
state reversal and six-stage narrow menu also passed.

Across all panels the check covered 3,839 decisions, 12,797 leaves, 16,486
positive report branches and 62 impossible reports. There were 37
single-action histories, 21 exact ties, five near ties and 3,776 clear
decisions. Three clear decisions failed. The raw score process deliberately
exits with status 1 after saving all results, including the failing histories.

## Failure 1 · Large reward terms can cancel after rounding

For a one-step decision let A = 2ᵏ and δ = 2ᵏ⁻⁵². The prior is (3/4, 1/4).
Action 0 pays A + δ or −3A. Action 1 pays 7δ/8 in either state. All
these inputs are exactly representable. The exact returns are

```text
Q(0) = (3/4)(A + δ) + (1/4)(−3A) = 3δ/4
Q(1) = 7δ/8
optimal action = 1, margin = δ/8
```

The first weighted product rounds upward before the negative term arrives.
The test-only adapter computes δ for action 0 and chooses it. Summation
compensation cannot restore precision already lost in a multiplication.
Replaying the selected action with the same arithmetic reproduces the error.
Independent rational replay exposes the loss.

| Case | Exact regret | Regret / allowance | Disposition |
| --- | ---: | ---: | --- |
| cancel12 | 1.137 × 10⁻¹³ | 0.00114 | Within the frozen near-tie allowance |
| cancel24 | 4.657 × 10⁻¹⁰ | 4.66 | Failed |
| cancel40 | 3.052 × 10⁻⁵ | 305,111 | Failed |

The small case is retained as counterevidence to exact action identity.
All three cancellation cases earned less than the best fixed action.
No threshold was changed. A clear-looking gap computed in binary64 alone
cannot certify that the ranking is correct.

## Failure 2 · The right evidence probability can hide the wrong posterior

Let u = 2⁻¹⁰⁷⁴, the smallest positive binary64 value. A fair prior and
report likelihoods (3u, 5u) give a rare observation. The two terms are
rounded separately under [Java floating-point semantics](https://docs.oracle.com/javase/specs/jls/se17/html/jls-4.html#jls-4.2.4).

| Quantity | Exact | Candidate |
| --- | --- | --- |
| Unnormalized joint masses | (1.5u, 2.5u) | (2u, 2u) |
| Observation probability | 4u | 4u |
| Posterior | (0.375, 0.625) | (0.5, 0.5) |
| Next guess | State 1 | State 0 after a computed tie |

The support and the evidence sum both pass. The posterior L1 error is
0.25 against 10⁻¹⁰. The loss conditional on observing that report is 0.25,
even though its contribution to initial expected regret is only u.
The two rare likelihoods are representable exactly. The complementary
probabilities round to one at input, which does not change the two rare
products. The failure requires an extreme range. It does not establish
a general defect in ordinary rare-event planning or in released filters.

## Evidence and work

The independent [path check](../tools/finite-pomdp/confirm_check.py)
propagates unnormalized state masses over observable prefixes. It checks
every reference Q before comparing the candidate, then carries accumulated
reward and probability forward from every decision history under the actual
chosen subpolicy. Neither calculation calls the candidate's planning code.
The [frozen scorer](../tools/finite-pomdp/qualify.py) separately flagged
the same three models. No reference failure or unscored model remained.

The 61 new references ran from scratch, including 4,536 LP solves for
the 48-model panel. The 89 retained references were hash-verified and
reused. Across both sets the references include 11,822 LP solves and
154,852 enumerated trees on 133 models within the enumeration ceiling.
The remaining 17 retained exact history backups and LP certificates.
All nine R stationary comparisons and the existing Figaro graph controls
ran again. These comparators cover their original models only.

All work counts passed. The optimized traces report 16,636 nodes and
96,480 logical cell visits, within cumulative preflight counts of 16,822
and 102,202. On one Windows JVM run, median parsing, preparation, planning
and fixed-policy evaluation times were 0.105, 0.134, 0.168 and 0.085 ms.
The JVM took 0.551 s with an observed peak working set of 164,962,304
bytes. Timing includes process startup in the overall figure, excludes
the separately running references and is descriptive only.

## Promotion review and bounded next investigation

The usefulness, work, model timing and refusal controls support retaining
the design. The numerical gates veto promotion. Defer public API approval,
production integration, QoI and VoI. Keep DEC-01, stopping and defaults
unchanged. No finding here establishes a defect in an existing release.

1. Keep this jar, every input and all failures as regressions. Establish
   an independent high-precision comparison for rounded inputs and a
   forward error bound that covers products and accumulated sums. Test
   whether a seemingly clear ranking is trustworthy before accepting it.
2. In test-only work, compare compensated dot products with product
   residuals against a bounded higher-precision calculation. For the
   observation update, separately test common power-of-two scaling before
   multiplication and normalization. Preserve evidence probability,
   impossibility and the existing positive-to-zero refusal cases. Recheck
   support and action rankings rather than relying on an aggregate return.
3. Require a revised predeclared protocol with unchanged accuracy gates,
   explicit cost accounting and a disjoint fresh confirmation panel.
   The current seeds are spent. Do not convert valid failures into allowed
   refusals or use these data as fresh confirmation. A pass permits API
   review only.

[Ogita, Rump and Oishi, sections 3 and 5](https://ogilab.w.waseda.jp/ogita/math/doc/2005_OgRuOi.pdf)
motivate checking product residuals and treating underflow separately.
The [Java exact double constructor](https://docs.oracle.com/en/java/javase/17/docs/api/java.base/java/math/BigDecimal.html#%3Cinit%3E(double))
is a possible diagnostic for the binary inputs. Neither proposed repair
has been tested here. Higher precision cannot recover information lost
before model construction.

## Reproduction

Use the [test instructions](../tools/finite-pomdp/README.md). SHA-256 pins
for this run follow. Text source digests in the locks normalize CRLF to LF.

| Item | SHA-256 |
| --- | --- |
| Stage 2 candidate jar | `c9cea562a4b4f641d5d19dcadaf9aad457ae5c33b08b7b56c5ba1226b5cb4ba7` |
| Independent generator | `3158c3fd484cb4de402a1602f06d617c14034b9644a0489534988d9c86c1aa7d` |
| Pre-generation lock | `96df88c4fee8bd4472a79ccee0e94dceb213c4509654273d2e83a712ddc4f380` |
| Model seal | `9028d0318e13eeddaa34002439a07931f1f9349b50cde01c088a6ecc907ae913` |

[Planning](RESEARCH_REFERENCES.md#pomdp-01) ·
[Validation](RESEARCH_REFERENCES.md#pomdp-02)
