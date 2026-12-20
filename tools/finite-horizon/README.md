# Finite-horizon validation tools

These controls are separate from the solver and introduce no runtime dependency.
Read the [contract](../../docs/FINITE_HORIZON_MDP_PLAN.md), [results](../../docs/FINITE_HORIZON_MDP_RESULTS.md)
and [MDP-02](../../docs/RESEARCH_REFERENCES.md#mdp-02). Keep assertions enabled.
Use an empty private output directory and Python 3.12 with NumPy 2.3.5, SciPy
1.16.3 and the unmodified Python MDP Toolbox 4.0-b3 source ZIP from PyPI. Put
that ZIP in the output directory as toolbox.zip and add its internal
pymdptoolbox-4.0-b3/src directory to PYTHONPATH. The oracle checks the ZIP hash.
Use the published hash before importing external code.

From this directory run the following with OUT replaced by that directory.

    python -B generate.py OUT/manifest.json
    python -B oracle.py OUT
    python -B export.py OUT

Compile CheckMDP.scala, Consumer.scala, ManualComparison.scala and DecisionQualification.scala
using the project Scala version against a packaged candidate and runtime dependencies.
Run the four main classes below on that classpath. Capture the first two with capture.py
so the auditors can read their output. Replace CP with the classpath and JAR with
the actual candidate library path. Avoid any other Figaro binary or source directory.

    python -B capture.py OUT/packaged.log java -cp CP com.cra.figaro.test.modernization.CheckMDP OUT/cases.txt
    python -B audit.py OUT packaged
    python -B capture.py OUT/consumer.log java -cp CP Consumer JAR
    python -B matrix.py OUT
    java -cp CP ManualComparison
    java -cp CP com.cra.figaro.test.modernization.DecisionQualification

The manifest fixes exact rational controls, numerical limits and resource combinations.
The independent audit recomputes the value of the returned policy, including unreachable
states, and predicts which graph requests exceed the work bound. The consumer requires
the JAR supplying Action to match JAR. Collect memory figures as cumulative JVM heap-pool
peaks. Do not infer a general speedup from the one-pass timings.
