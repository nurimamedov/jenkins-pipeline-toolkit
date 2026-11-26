/** Retry explicitly classified exit codes. Exceptions/cancellations propagate. */
def call(Map options = [:], Closure action) {
    int attempts = bounded(options, 'attempts', 3, 1, 20)
    int base = bounded(options, 'baseSeconds', 1, 1, 3600)
    int cap = bounded(options, 'capSeconds', 30, base, 3600)
    def codes = options.get('retryCodes', [])
    if (!(codes instanceof Collection) ||
        !codes.every { it instanceof Integer && it >= 1 && it <= 255 }) {
        throw new IllegalArgumentException('retryCodes must contain exit codes 1..255')
    }
    Set<Integer> retryCodes = new LinkedHashSet<Integer>(codes)
    int delay = base
    for (int attempt = 1; attempt <= attempts; attempt++) {
        def status = action()
        if (!(status instanceof Integer) || status < 0 || status > 255) {
            throw new IllegalArgumentException('The action must return an integer exit status 0..255')
        }
        if (status == 0) {
            return 0
        }
        if (!retryCodes.contains(status)) {
            error "Action failed with non-retryable status ${status}"
        }
        if (attempt == attempts) {
            error "Action failed with status ${status} after ${attempts} attempt(s)"
        }
        sleep time: delay, unit: 'SECONDS'
        delay = Math.min(cap, delay * 2)
    }
}

private int bounded(Map options, String key, int fallback, int min, int max) {
    def n = options.get(key, fallback)
    if (!(n instanceof Integer) || n < min || n > max) {
        throw new IllegalArgumentException("${key} must be an integer in ${min}..${max}")
    }
    return n
}
