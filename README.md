# Jenkins Pipeline Toolkit

Three small Groovy shared-library steps for a fictional delivery pipeline.
Written independently as a portfolio example. No production configuration,
credentials, fixtures or internal links are needed to run the tests.

## What it demonstrates

| Step | Contract |
| --- | --- |
| `runDependencyWaves(graph)` | Validate a DAG before side effects, then run each topological wave with Jenkins `parallel`. Unknown prerequisites and cycles stop execution. A whole wave completes before the next starts. |
| `retryStatus(options, action)` | Retry only the numeric exit statuses the caller classifies as transient. Backoff is exponential with a cap. Thrown exceptions, cancellations and other statuses are not retried. |
| `waitForTargets(options, targets)` | Poll trusted HTTP(S) and TCP targets under one Jenkins deadline. A probe succeeds only when each target succeeds in the same pass; HTTP requires 2xx and redirects are not followed. The probe logs target positions, not addresses or response bodies. |

```text
compile ─┐
         ├─ packageDemo
seed ────┘
```

Register the repository as the Jenkins shared library `pipeline-toolkit` and
use [the example Jenkinsfile](examples/Jenkinsfile). The example uses a Linux
agent, Helm and a checkout of this repository. It packages a toy chart and
archives the result; publishing to a registry is intentionally not part of
the demo. On an agent with Python 3, use `waitForTargets` with fixed endpoints
owned by the Pipeline, not user-controlled URLs. For an API that exposes
service registration, give the probe a dedicated HTTP readiness endpoint.
An open TCP port alone is not an application readiness signal.

```groovy
retryStatus(attempts: 4, baseSeconds: 2, capSeconds: 15, retryCodes: [75]) {
    sh(script: './sync-fixture', returnStatus: true)
}
waitForTargets([seconds: 60, pollSeconds: 2],
               ['http://127.0.0.1:8080/ready', 'tcp://127.0.0.1:5432'])
```

Only retry idempotent operations (or calls with an idempotency key). Put a
separate timeout around an action that can hang. The readiness script uses a
two-second connection timeout per target and Jenkins enforces the overall
wall-clock deadline.

## Test locally

```sh
groovy tests/toolkitTest.groovy
python3 -B tests/probe_test.py
helm lint examples/hello-chart  # optional, checks the packaging example
```

Groovy tests substitute Pipeline steps; Python tests use local HTTP and TCP
sockets. This is not proof of sandbox allow-list compatibility, Jenkins
controller restarts or concurrent-build behavior. See [CPS notes](docs/cps.md).
The library does not implement a shared environment lock: protecting a
physical resource against multiple builds requires a lock shared by those
builds. A workspace file is not a safe fallback on multiple agents. Webhook
notifications, authenticated Helm publication and tool selection are future
extensions, not implemented here.

## License

[MIT](LICENSE). Copyright © 2026 Nuri Mamedov. Keep the copyright and license notice when copying or redistributing substantial portions.

See [third-party tools and dependencies](THIRD_PARTY.md) for their separate licenses.
