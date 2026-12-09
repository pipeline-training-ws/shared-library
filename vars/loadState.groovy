// vars/loadState.groovy
// Restores step results from the archived pipeline-state.json of an earlier build into config.
// Usage: boolean resumed = loadState(config: config, fromBuild: params.RESUME_FROM_BUILD)
// No-op (returns false) when fromBuild is empty, the artifact is missing, or the commit SHA of
// that build differs from the current one (stale results must never authorise a new commit).
// Requires: Copy Artifact plugin, Pipeline Utility Steps (readJSON with returnPojo);
// call after checkout so env.GIT_COMMIT is set.
def call(Map cfg) {
    if (!(cfg.config instanceof Map)) { error 'loadState: config (Map) is required' }
    String from = (cfg.fromBuild ?: '').toString().trim()
    if (!from) { return false }
    if (!(from ==~ /^\d+$/)) { error "loadState: fromBuild must be a build number, got '${from}'" }

    copyArtifacts projectName: env.JOB_NAME, selector: specific(from),
                  filter: 'pipeline-state.json', optional: true
    if (!fileExists('pipeline-state.json')) {
        echo "loadState: no pipeline-state.json in build #${from}; starting fresh"
        return false
    }
    def saved = readJSON(file: 'pipeline-state.json', returnPojo: true)
    if (saved.sha != env.GIT_COMMIT) {
        echo "loadState: build #${from} ran on ${saved.sha}, current is ${env.GIT_COMMIT}; discarding saved results"
        return false
    }
    for (String k in ['version', 'gate', 'deploy']) {      // keep in sync with persistState
        if (saved.results?.containsKey(k)) { cfg.config[k] = saved.results[k] }
    }
    echo "loadState: restored ${saved.results?.keySet()} from build #${from}"
    return true
}
