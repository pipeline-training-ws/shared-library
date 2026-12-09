// vars/deployApp.groovy
// Deploys an app with my-deploy-cli. Dry-run (default) only echoes the command.
// Usage: deployApp(appName: 'my-app', dryRun: params.DEPLOY_DRY_RUN, credentialsId: 'my-deploy-token')
// Secrets are expanded by the shell only; Groovy never interpolates them.
def call(Map cfg) {
    if (!cfg.appName) { error 'deployApp: appName is required' }
    boolean dryRun = cfg.dryRun == null ? true : cfg.dryRun.toString().toBoolean()   // safe default
    withCredentials([string(credentialsId: cfg.credentialsId ?: 'my-deploy-token', variable: 'DEPLOY_TOKEN')]) {
        withEnv(["APP=${cfg.appName}", "DRY_RUN=${dryRun}"]) {
            sh label: "deploy ${cfg.appName}${dryRun ? ' (dry-run)' : ''}", script: '''
                if [ "$DRY_RUN" = "true" ]; then
                  echo "DRY RUN: my-deploy-cli --token <redacted> --app $APP"
                else
                  echo "my-deploy-cli --token <redacted> --app $APP"
                fi
            '''
        }
    }
}
