/** Wait for all HTTP(S) and TCP targets from a trusted Pipeline definition. */
def call(Map options, List<String> targets) {
    def seconds = options.get('seconds', 60)
    def interval = options.get('pollSeconds', 2)
    if (!(seconds instanceof Integer) || seconds < 1 || seconds > 1800 ||
        !(interval instanceof Integer) || interval < 1 || interval > seconds) {
        throw new IllegalArgumentException('Use 1..1800 seconds and a positive polling interval')
    }
    if (targets.isEmpty() || targets.size() > 16 || !targets.every {
        it instanceof String && it ==~ /(?:https?|tcp):\/\/[^\s]+/
    }) {
        throw new IllegalArgumentException('Supply 1..16 HTTP(S) or TCP targets')
    }
    String probe = libraryResource('toolkit/probe.py')
    // Only the trusted library source becomes shell text. Targets travel via an env value.
    String command = "python3 - <<'TOOLKIT_PY'\n${probe}\nTOOLKIT_PY\n"
    timeout(time: seconds, unit: 'SECONDS') {
        withEnv(["TOOLKIT_READINESS_TARGETS=${targets.join('\n')}".toString()]) {
            boolean ready = false
            while (!ready) {
                int status = sh(script: command, returnStatus: true)
                if (status == 0) {
                    ready = true
                } else if (status == 1) {
                    sleep time: interval, unit: 'SECONDS'
                } else {
                    error "Readiness probe failed with status ${status}"
                }
            }
        }
    }
}
