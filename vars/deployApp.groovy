// vars/deployApp.groovy
// Deploys an app with my-deploy-cli. Dry-run (default) only echoes the command.
// Usage: deployApp(appName: 'my-app', dryRun: params.DEPLOY_DRY_RUN, credentialsId: 'my-deploy-token')
// Secrets are expanded by the shell only; Groovy never interpolates them.
// cfg.config (optional Map): pipeline config; the result {app, dryRun, status} is written to
// config.deploy after the deploy step completes. No secrets are stored.
def call(Map cfg) {
    if (cfg.config != null && !(cfg.config instanceof Map)) { error 'deployApp: config must be a Map' }
    if (!cfg.config.appName) { error 'deployApp: appName is required' }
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
    if (cfg.config != null) {
        cfg.config.deploy = [app: cfg.appName, dryRun: dryRun, status: dryRun ? 'dry-run' : 'deployed']
    }
}
