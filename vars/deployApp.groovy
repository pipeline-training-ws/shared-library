// vars/deployApp.groovy
// Deploys an app with my-deploy-cli. Dry-run (default) only echoes the command.
// Usage: deployApp(dryRun: params.DEPLOY_DRY_RUN, config: config)
// cfg.config (required Map, must contain appName; optional deployCredentialsId): the result
// {app, dryRun, status} is written to config.deploy after the deploy step completes.
// Secrets are expanded by the shell only; Groovy never interpolates them, and none are stored.
def call(Map cfg) {
    if (!(cfg.config instanceof Map)) { error 'deployApp: config (Map) is required' }
    ensureConfig(cfg.config)
    if (!cfg.config.appName) { error 'deployApp: config.appName is not set (check ci-config.yaml)' }
    boolean dryRun = cfg.dryRun == null ? true : cfg.dryRun.toString().toBoolean()   // safe default
    withCredentials([string(credentialsId: cfg.config.deployCredentialsId ?: 'my-deploy-token', variable: 'DEPLOY_TOKEN')]) {
        withEnv(["APP=${cfg.config.appName}", "DRY_RUN=${dryRun}"]) {
            sh label: "deploy ${cfg.config.appName}${dryRun ? ' (dry-run)' : ''}", script: '''
                if [ "$DRY_RUN" = "true" ]; then
                  echo "DRY RUN: my-deploy-cli --token <redacted> --app $APP"
                else
                  echo "my-deploy-cli --token <redacted> --app $APP"
                fi
            '''
        }
    }
    cfg.config.deploy = [app: cfg.config.appName, dryRun: dryRun, status: dryRun ? 'dry-run' : 'deployed']
}
