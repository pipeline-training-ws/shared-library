// vars/deployGate.groovy
// Runs resources/scripts/deploy_gate.sh and enforces its JSON contract
// {app, env, sha, allowed, reason}. Fails the build when the gate denies.
// Usage: deployGate(targetEnv: params.TARGET_ENV, config: config)
// cfg.config (required Map, must contain appName): the parsed gate result is written to
// config.gate (recorded before the build is failed on a denial).
// Requires: Pipeline Utility Steps (readJSON); bash + jq on the agent.
def call(Map cfg) {
    if (!(cfg.config instanceof Map)) { error 'deployGate: config (Map) is required' }
    ensureConfig(cfg.config)
    if (!cfg.config.appName) { error 'deployGate: config.appName is not set (check ci-config.yaml)' }
    String branch = cfg.branch ?: env.BRANCH_NAME ?: env.GIT_BRANCH ?: ''
    String sha    = cfg.sha ?: env.GIT_COMMIT
    if (!sha) { error 'deployGate: no commit SHA (run checkout first or pass sha)' }

    String out = runScript('deploy_gate.sh', returnStdout: true,
        env: [APP_NAME: cfg.config.appName,
              TARGET_ENV: cfg.targetEnv ?: 'dev',
              GIT_SHA: sha,
              GIT_BRANCH: branch])
    def gate = readJSON text: out.trim(), returnPojo: true
    // plain Map copy: readJSON returns a JSON object type, keep config serializable and simple
    cfg.config.gate = [app: gate.app, env: gate.env, sha: gate.sha, allowed: gate.allowed, reason: gate.reason]
    if (!gate.allowed) { error "Gate failed: ${gate.reason}" }
    echo "Gate passed: ${gate.app} -> ${gate.env} (${gate.reason})"
    return cfg.config.gate
}
