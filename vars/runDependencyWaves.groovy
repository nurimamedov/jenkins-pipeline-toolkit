/** Execute dependency-ordered waves. Separate branches in a wave run in parallel. */
def call(Map graph) {
    Map dependencies = [:]
    Map actions = [:]
    for (def entry : graph.entrySet()) {
        def name = entry.key
        def spec = entry.value
        if (!(name instanceof String) || !name.trim() || name == 'failFast' ||
            !(spec instanceof Map) || !(spec.run instanceof Closure)) {
            throw new IllegalArgumentException('Each stage needs a name and a run closure')
        }
        def needs = spec.containsKey('needs') ? spec.needs : []
        if (!(needs instanceof List) || !needs.every { it instanceof String }) {
            throw new IllegalArgumentException("Invalid dependency list for ${name}")
        }
        dependencies[name] = new ArrayList(needs)
        actions[name] = spec.run
    }
    for (def entry : dependencies.entrySet()) {
        for (String dep : entry.value) {
            if (!dependencies.containsKey(dep)) {
                throw new IllegalArgumentException("Unknown dependency '${dep}' for ${entry.key}")
            }
        }
    }
    List<List<String>> waves = []
    Set<String> finished = [] as Set
    List<String> pending = new ArrayList(dependencies.keySet())
    pending.sort()
    while (!pending.isEmpty()) {
        List<String> wave = []
        for (String name : pending) {
            if (finished.containsAll(dependencies[name])) {
                wave.add(name)
            }
        }
        if (wave.isEmpty()) {
            throw new IllegalArgumentException("Dependency cycle blocks: ${pending.join(', ')}")
        }
        waves.add(wave)
        finished.addAll(wave)
        pending.removeAll(wave)
    }
    // Do not retain map entry iterators across a Pipeline step.
    for (int i = 0; i < waves.size(); i++) {
        List<String> wave = waves[i]
        Map branches = [:]
        for (int j = 0; j < wave.size(); j++) {
            String name = wave[j]
            branches[name] = branch(name, actions[name])
        }
        parallel branches
    }
}

private Closure branch(String name, Closure action) {
    return { stage(name) { action() } }
}
