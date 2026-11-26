# Pipeline persistence notes

Pipeline code must be able to suspend at steps such as `sleep`, `parallel` and
`sh`. The dependency planner retains only stage names, dependency lists and the
caller's stage closures across those boundaries, not Java map entry iterators.
Use explicit loops when there is doubt about closure-taking Groovy library
methods. Sorting here has no custom closure or call to a Pipeline step.

An `@NonCPS` helper may return plain serializable data, but may not call Pipeline
steps or invoke a Pipeline-transformed closure. Do not freely capture a client,
stream, iterator or process handle in a Pipeline branch. The GitHub tests run
plain Groovy; a real Pipeline resume test is still required before adoption.
