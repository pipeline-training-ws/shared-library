// vars/persistState.groovy
// Persists the step results held in config to pipeline-state.json and archives it with the build,
// so a later build can resume from it (see loadState). Only result keys and the commit SHA are
// stored: never the YAML-derived settings, never secrets.
// Usage: persistState(config: config)
// Requires: Pipeline Utility Steps (writeJSON); a workspace (agent) context.
def call(Map cfg) {
    if (!(cfg.config instanceof Map)) { error 'persistState: config (Map) is required' }
    Map results = [:]
    for (String k in ['version', 'gate', 'deploy']) {      // keep in sync with loadState
        if (cfg.config.containsKey(k)) { results[k] = cfg.config[k] }
    }
    Map state = [sha: env.GIT_COMMIT ?: '', results: results]
    writeJSON file: 'pipeline-state.json', json: state, pretty: 2
    archiveArtifacts artifacts: 'pipeline-state.json', followSymlinks: false
    echo "State persisted: ${results.keySet()}"
}
