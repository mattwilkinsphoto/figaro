# Finite-horizon decisions

**[Install Figaro 7.6.0 from Maven Central](MAVEN_CENTRAL.md#consumer-quick-start).**
To run from source, check out tag `v7.6.0` containing
[FiniteHorizon.scala](../Figaro/src/main/scala/com/cra/figaro/library/decision/FiniteHorizon.scala)
and run `sbt "figaro / console"` from the repository root. Paste the Scala examples in order.

See the [qualification record](FINITE_HORIZON_MDP_RESULTS.md), [plan](FINITE_HORIZON_MDP_PLAN.md)
and [MDP-01](RESEARCH_REFERENCES.md#mdp-01).

If you receive a noisy report instead of the state itself, see
[finite-horizon POMDPs](FINITE_HORIZON_POMDP_API.md) in the 7.7.0 source tree.

## Overview

A machine may keep working, wear out or fail. At the beginning of each shift you see its
condition. Running earns money but can cause a breakdown. Replacement costs money and
restores the machine. How should you act when only three shifts remain?

Use this finite Markov decision process (MDP) when you know the transition probabilities
and the state you see contains all the information you need. The solver works backward
from a final salvage value. It compares each action's expected immediate reward plus
the discounted value of the next state. It never sees the next random outcome before acting.

## Quick start in three steps

1. Describe the legal actions for healthy, worn and failed machines, in that order.
Only replacement is legal after failure. Here failure is repairable.

```scala
import com.cra.figaro.library.decision.FiniteHorizon.*

val wear = Vector(
  Vector(Action("run", Vector(Edge(0,.5,2),Edge(1,.5,2))),
         Action("replace", Vector(Edge(0,1,-3)))),
  Vector(Action("run", Vector(Edge(1,.5,1),Edge(2,.5,-4))),
         Action("replace", Vector(Edge(0,1,-2)))),
  Vector(Action("replace", Vector(Edge(0,1,-2)))))
```

2. Start worn, repeat the table for three shifts and discount future payoffs by 0.9.

```scala
val model = build(Vector(0,1,0), Vector.fill(3)(wear), .9,
                  Vector(3,1,0), Set.empty, Limits())
```

3. Solve and ask what to do at the start of shift zero.

```scala
val optimal = model.flatMap(_.solve())
val choice = optimal.flatMap(_.action(0,1))  // Right(Some("replace"))
```

## Three common patterns

**Evaluate an existing policy.** A policy has one row per decision time. Supply one
legal action per nonterminal state, even if you never expect to reach it.

```scala
val runUntilFailure = Vector.fill(3)(Vector(Some("run"),Some("run"),Some("replace")))
val fixed = model.flatMap(_.evaluate(runUntilFailure))
val current = fixed.map(_.expected)  // approximately -1.606875
```

**Optimize and inspect the alternatives.** For the same model the optimal expected
return is approximately 1.6225. Q compares a one-step choice followed by the selected
policy. The first action in the row wins an exact computed tie.

```scala
val gain = for (x <- optimal; y <- fixed) yield x.expected - y.expected
val runNow = optimal.flatMap(_.q(0,1,"run"))
val finalShift = optimal.flatMap(_.action(2,1))
```

**Simulate or query complete trajectories.** A rollout follows one explicitly seeded
path. For a small model, query the entire path distribution with variable elimination.
Use the built-in query for expected discounted return or calculate a path statistic.

```scala
import com.cra.figaro.algorithm.factored.VariableElimination
val sample = optimal.flatMap(_.rollout(75101L))
val average = optimal.flatMap(_.graphReturn(GraphLimits(),17L))
val breakdown = optimal.flatMap(_.trajectory(GraphLimits(),17L) { path =>
  val ve = VariableElimination(path)
  try {
    ve.start()
    ve.expectation(path, (p: Path) => if (p.states.contains(2)) 1.0 else 0.0)
  } finally ve.kill()
})
```

## API reference

Every operation returns `Either[Failure,A]`. A failure is `Invalid` for malformed
input, `Limit` for exhausted structural budgets, `Numerical` for detected arithmetic
failure or `Unsupported` for incompatible graph requests and callback failures.
Handle the left branch explicitly. A refusal produces no partial policy.

| Operation | Inputs | Successful result and example |
|---|---|---|
| build | Initial probability vector, stage/state/action rows, discount in [0,1], salvage vector, terminal state set, explicit Limits | Validated immutable Model as in step 2. H is rows.size and state IDs are vector indices. |
| solve | No parameters | Optimal Solution for every state, including unreachable ones. `model.flatMap(_.solve())` |
| evaluate | Complete Policy of optional action IDs with None at early terminals | Solution for that fixed policy. `model.flatMap(_.evaluate(runUntilFailure))` |
| action | Stage t in 0 through H, state i | Optional ID, None at H and terminal states. `optimal.flatMap(_.action(3,1))` |
| value | Stage t and state i | Discounted value from that time, including salvage at H. `optimal.flatMap(_.value(3,0))` gives 3. |
| q | Decision stage t, state i, legal action ID | Expected return taking this action and following the policy thereafter. `optimal.flatMap(_.q(0,1,"replace"))` |
| rollout | Explicit Long seed | Path with states, action IDs, transition rewards and total including salvage. `optimal.flatMap(_.rollout(7L))` |
| graphReturn | GraphLimits and Long seed | Expected total via variable elimination. `optimal.flatMap(_.graphReturn(GraphLimits(),17L))` |
| trajectory | GraphLimits, seed and scoped function from Element[Path] to A | Callback result A. See breakdown above. Only use the element inside the callback. |

`Edge(to, probability, reward)` represents one successor and its immediate reward.
`Action(id, edges)` lists distinct successors. Each row has unique nonempty IDs.
`Model` exposes initial, rows, discount, salvage, terminal, horizon, work and corrections.
`Work(entries,cells,operations)` records structural counts. Each
`Correction(stage,state,action,rowSum,maxChange)` reports the original sum and largest
absolute adjustment. Stage and state are −1 for initial probabilities. The initial vector retains all state
indices, including zeros. Transition rows omit only exact zero weights. Rows outside an absolute 1e-12 sum tolerance fail.

`Solution` exposes model, values, policy, gaps and expected. The gap is the difference
between the best and second-best one-step alternatives under that continuation, with
None for fewer than two options. A fixed policy can choose a lower-ranked action.
For example, if the three returns are 7, 5 and −10, the gap is 2 even if the policy
chooses −10. Its one-step loss is 17. Compare the two solutions’ expected returns
to measure the cost of following a policy over the whole horizon. Inspect small gaps before acting. Double arithmetic
can obscure close choices. The generated [method inventory](api/com.cra.figaro.library.decision.md)
includes compiler-generated methods.

## Manual Figaro comparison

For a two-shift example, taking cash earns 2 in state zero. Investing earns zero but
moves to state one, where taking cash earns 5. The original decision route explicitly
builds both decisions, the intermediate state and two utilities.

```scala
import com.cra.figaro.language.*
import com.cra.figaro.library.decision.Decision
import com.cra.figaro.algorithm.decision.MultiDecisionVariableElimination
val s = Select(.5 -> 0, .5 -> 1)
val a = Decision(s,List(0,1))
def gainAt(i:Int,k:Int):Double = if(i==0) { if(k==0) 2 else 0 } else if(k==0) 5 else 1
val pay = Apply(s,a,gainAt)
val next = Apply(s,a,(i:Int,k:Int) => math.max(i,k))
val b = Decision(next,List(0,1))
val pay2 = Apply(next,b,gainAt)
val legacy = MultiDecisionVariableElimination(List(pay,pay2),a,b)
try {
  legacy.start()
  println(b.getPolicy(1).value)
} finally legacy.kill()
```

The tabular version repeats one transition table.

```scala
def step(id:String,j:Int,r:Double) = Action(id,Vector(Edge(j,1,r)))
val stage = Vector(Vector(step("take",0,2),step("invest",1,0)),
                   Vector(step("take",1,5),step("invest",1,1)))
val two = build(Vector(.5,.5),Vector.fill(2)(stage),1,Vector(0,0),Set.empty,Limits())
val takeLater = two.flatMap(_.solve()).flatMap(_.q(1,1,"take"))  // Right(5.0)
```

Both choose to take cash in state one. The manual whole-model utility for that choice
is 7 because it includes 2 in expected prior earnings given that intermediate state
under the exploratory first decision. The value remaining at the last decision is 5.
The [regression](../Figaro/src/test/scala/com/cra/figaro/test/modernization/FiniteHorizonTest.scala)
checks that distinction.

## Gotchas and related modules

- H transitions give H+1 states unless the trajectory ends early. An early terminal
  has an empty action row, zero salvage and no future earnings. Pay its reward once on
  arrival. A zero horizon uses only salvage. A zero discount retains immediate reward.
- `Limits(entries,cells,operations)` defaults to 1,000,000 supplied edges, 8,320 value
  cells and 10,000,000 planned operations. The charge is nine per supplied edge,
  two per action and seven per state. Structural ceilings are 64 transitions, 128
  states and eight actions per row. Pass smaller budgets to restrict work. Materializing
  input vectors, user functions, wall time and heap allocation lie outside these counts.
- `GraphLimits(paths,elements,factorCells)` defaults to 4,096, 1 and 1,000,000. The graph
  uses one atomic Select of distinct paths. It conservatively charges the square of
  path count for factor work, so at most 1,000 paths fit. It also requires H ≤ 8,
  at most eight states and three actions per row. Use rollout for one path or solve for
  expected return when the graph is too large. No automatic switching occurs.
- The scoped graph and random stream are fresh. Kill any algorithm you create.
  Keep callbacks synchronous, return materialized values and avoid external graphs or
  additional factors. Extra work inside a callback has no budget guarantee. Do not share
  the model's graph across threads. Rollouts have finite random resolution. Extreme
  probability and reward ranges can lose accuracy or trigger numerical refusals.
- The solver enumerates finite transitions and uses no sampling or precision stopping.
  It does not learn unknown transitions. Persistent hidden parameters and observations
  require a separate belief model. See [filtering](FIXED_BUDGET_FILTER.md),
  [existing decisions](RESEARCH_REFERENCES.md#dec-01) and [planning research](FINITE_HORIZON_MDP_RESEARCH.md).