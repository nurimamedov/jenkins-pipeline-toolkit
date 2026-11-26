import java.nio.file.Files

def makeStep = { String name, Map steps ->
    def shell = new GroovyShell(new Binding(steps))
    shell.parse(new File("vars/${name}.groovy"))
}
def waves = []
def executed = []
def runGraph = { Map graph ->
    makeStep('runDependencyWaves', [
        stage: { String name, Closure body -> executed << name; body() },
        parallel: { Map branches -> waves << branches.keySet().toList(); branches.values().each { it() } }
    ]).call(graph)
}
def sample = [
    verify: [needs: ['seed', 'build'], run: { }],
    build: [needs: [], run: { }],
    seed: [needs: ['network'], run: { }],
    network: [run: { }]
]
runGraph(sample)
assert waves == [['build','network'],['seed'],['verify']]
assert executed == ['build','network','seed','verify']
int baseline = waves.size()
try { runGraph([first:[run:{}], loop:[needs:['loop'],run:{}]]) ; assert false }
catch(IllegalArgumentException e) { assert e.message.contains('cycle') }
try { runGraph([first:[needs:['missing'],run:{}]]) ; assert false }
catch(IllegalArgumentException e) { assert e.message.contains('missing') }
assert waves.size() == baseline

def delays = []
def retry = makeStep('retryStatus', [
    sleep: { Map p -> assert p.unit == 'SECONDS'; delays << p.time },
    error: { String msg -> throw new IllegalStateException(msg) }
])
def outcomes = [75, 75, 75, 0]
assert retry.call([attempts:4, baseSeconds:2, capSeconds:5, retryCodes:[75]]) { outcomes.remove(0) } == 0
assert delays == [2,4,5]
int count = 0
try { retry.call([retryCodes:[75]]) { count++; 2 }; assert false }
catch(IllegalStateException e) { assert e.message.contains('status 2') }
assert count == 1
assert delays == [2,4,5]
try { retry.call([attempts:2,retryCodes:[75]]) { 75 }; assert false }
catch(IllegalStateException e) { assert e.message.contains('2 attempt') }
try { retry.call([attempts:0]) { 0 }; assert false }
catch(IllegalArgumentException ignored) {}

def env = []
def sleeps = []
def outputs = [1, 0]
def readiness = makeStep('waitForTargets', [
    timeout: { Map m, Closure act -> assert m == [time:30, unit:'SECONDS']; act() },
    withEnv: { List e, Closure act -> env << e; act() },
    libraryResource: { String path -> assert path == 'toolkit/probe.py'; new File('resources/toolkit/probe.py').text },
    sh: { Map args -> assert args.returnStatus; assert args.script.contains('urllib'); outputs.remove(0) },
    sleep: { Map opts -> sleeps << opts.time },
    error: { String msg -> throw new IllegalStateException(msg) }
])
readiness.call([seconds:30, pollSeconds:2], ['http://127.0.0.1:8080/ready','tcp://127.0.0.1:5432'])
assert sleeps == [2]
assert env[0].join(' ').contains('tcp://127.0.0.1:5432')
try { readiness.call([seconds:30], ['file:///etc/passwd']); assert false }
catch(IllegalArgumentException ignored) {}
println 'PASS: dependency order, validation, classified retry, and readiness orchestration'
