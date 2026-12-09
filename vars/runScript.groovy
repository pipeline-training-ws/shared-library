// vars/runScript.groovy
// Usage: runScript('deploy_gate.sh', env: [APP_NAME: 'my-app'], returnStdout: true)
// Materialises resources/scripts/<script> on the agent and runs it via sh.
// Inputs go in as environment variables, never as interpolated command text.
// Groovy moves named arguments to the FRONT: runScript('x.sh', env: [...]) dispatches to
// call(Map, String). This overload makes both call styles work.
def call(Map opts, String script) {
    return call(script, opts)
}

def call(String script, Map opts = [:]) {
    if (!(script ==~ /^[A-Za-z0-9_.-]+$/)) {
        error "runScript: invalid script name '${script}'"
    }
    String dir    = "${pwd(tmp: true)}/lib-scripts"   // per-workspace tmp, on the agent
    String target = "${dir}/${script}"

    writeFile file: target, text: libraryResource("scripts/${script}")
    sh label: "prepare ${script}", script: "chmod 0700 '${target}'"   // writeFile drops the exec bit

    List envList = (opts.env ?: [:]).collect { k, v -> "${k}=${v}" }
    withEnv(envList) {
        return sh(
            label: "lib: ${script}",
            script: "'${target}'",
            returnStdout: opts.returnStdout ?: false,
            returnStatus: opts.returnStatus ?: false
        )
    }
}
