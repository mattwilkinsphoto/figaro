# DEC-01 qualification record

**Local candidate only. Promotion remains on hold.** [Guide](FINITE_HORIZON_MDP.md) ·
[Plan](FINITE_HORIZON_MDP_PLAN.md) · [DEC-01](RESEARCH_REFERENCES.md#dec-01) ·
[MDP-01](RESEARCH_REFERENCES.md#mdp-01) · [MDP-02](RESEARCH_REFERENCES.md#mdp-02)

## Stage 1 • references and semantics

The frozen manifest used seed 75101 and SHA-256
`aded48800acaa5c53f1db93e56a08d41f9f8e6c9adab20a9babf83aebb5e12b8`.
Sixteen small rational problems included negative rewards, unreachable states, terminal
salvage, early stops, tiny mass, legal actions, ties and a two-stage investment. Exhaustive
policy and path sums checked the rational backward recurrence on those cases. Sixty-four
additional cases used that independent rational recurrence. Python MDP Toolbox 4.0-b3
agreed on the 36 compatible stationary cases. Its generic convergence warning at discount
one does not affect the prescribed finite number of backward steps.

The ten existing decision suites passed 43 tests against the published library. Both legacy
examples ran. A manual two-stage model agreed on actions and total value. A separate binary
guessing control returned expected reward 0.5 before observing the outcome, versus 1 with
advance information. Conditional whole-model utilities include past reward in the manual
case. The tabular contract requires remaining return and an explicit answer in every state.
This motivated a dedicated core with existing decision algorithms kept as controls.

## Stage 2 • bounded implementation

[FiniteHorizon](../Figaro/src/main/scala/com/cra/figaro/library/decision/FiniteHorizon.scala)
uses validated immutable rows and compensated Double sums. Values and policies are indexed
by stage and state. A deterministic policy produces path probabilities by multiplying
transition probabilities, stopping at the horizon or first terminal. The graph preflight
counts complete paths before creating one atomic distribution. Only original graph work
is bounded. User code can add arbitrary work and must obey the scoped ownership contract.

All 80 core cases agreed with the references. The audit compared every state value and
legal Q value at absolute tolerance 1e-10 times one plus the magnitude of the reference,
then evaluated the entire returned policy independently in rational arithmetic. There
were five ambiguous comparisons under the twice-tolerance rule, zero action disagreements
and zero reference regret. Maximum observed absolute error was below 5.0e-14. Twenty rows
were normalized, with largest individual correction below 5.6e-17. The graph agreed on
45 cases and refused the remaining 35 at the declared budget. All refusals matched the
independent path counts. No failed solve was replaced with sampled inference.

## Stage 3 • packaging and scale

A local Java 17 and Scala 3.9.0 build compiled the complete source tree. An isolated
consumer compiled against the resulting candidate JAR and runtime dependencies,
checked the class origin and ran fixed-policy evaluation, optimization and trajectory
queries on one replacement table. All 80 cases were checked again on this JAR.
The 43 existing tests and seven [new controls](../Figaro/src/test/scala/com/cra/figaro/test/modernization/FiniteHorizonTest.scala)
passed together. This local packaging exercise does not replace the sbt CI pipeline.

The 30 resource configurations cover horizons 1, 8 and 32, states 4, 16 and 64, actions
2 and 4, with fanout four and dense transitions (coincident cases counted once).
Extra checks covered the 64-stage, 128-state, eight-action envelope, 999,999 and
1,000,000 entries, rejection of 1,000,001 entries, individual shape overruns, value-cell
budgets 8,319 through 8,321 and a small graph at the shape ceiling. The largest core
case used 8,320 value cells. Its rewards depend on time and action, so the exact return
is a discounted sum independent of the successor. The separate rational formula checked
the extrema across states at every time. This tests numerical scale with a simple
known answer. It does not establish arbitrary near-tie accuracy at that size.

Single local measurements for the million-entry case were approximately 12 ms input
construction, 48 ms validation and 15 ms solving. The sum of JVM heap pool peaks was
about 633 MB, a cumulative indicator across runs. In the two-stage example, manual
construction, optimization and query took about 73, 141 and 17 ms. Tabular construction,
optimization and graph query took about 14, 4 and 11 ms. Run order, startup and class
loading make these observations unsuitable for estimating speedup.

## Promotion decision

Keep the candidate separate from published releases. Remote CI and independent review
of information and reward semantics are still required. No release, merge, new default,
stopping change or general POMDP support is implied.