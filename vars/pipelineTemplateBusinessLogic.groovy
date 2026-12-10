// Pipeline template: orchestration only. Decisions live in resources/scripts/*.sh.
// Requires: Pipeline Utility Steps (readYaml, readJSON, writeJSON), a K8s agent with bash, jq, git.
// configFile: path of the YAML in the app repo, e.g. 'ci-config.yaml' (keys: appName, deployCredentialsId)
def call(String configFile) {
    Map config = [:]
    pipeline {
        agent {
            kubernetes {
                // one pod for the whole run: shared workspace, single checkout
                // static pod template from the library resources (no image rendering)
                yaml libraryResource("podtemplates/tools.yaml")
                defaultContainer "tools"
            }
        }
        options {
            buildDiscarder(logRotator(numToKeepStr: '5'))
            timeout(time: 30, unit: 'MINUTES')
        }
        parameters {
            choice(name: 'TARGET_ENV', choices: ['dev', 'test', 'prod'], description: 'Deployment target')
            booleanParam(name: 'DEPLOY_DRY_RUN', defaultValue: true, description: 'Only echo the deploy command')        }
        stages {
            stage('init') {
                steps {
                    script {
                        // readYaml needs a workspace (hudson.FilePath), so it must run
                        // inside a stage (the pipeline-level agent provides it)
                        config = initConfig configFile
                        persistState(config: config)
                    }
                }
            }
            stage('Version') {
                //when { expression { !config.version } }
                steps {
                    script {
                        // after "Restart from Stage" init is skipped and config is empty: reload it
                        if (!config) { config = initConfig configFile }
                        def next = newSemanticVersion(arg: '-p', version: '2.0.1', config: config)
                        echo "next=${next}"                       // 2.0.2
                    }
                    echo "env=${env.NEW_SEMANTIC_VERSION}"    // same value, set by the step
                }
                post { always { persistState(config: config) } }
            }
            stage('Gate') {
                // never trust a restored gate result for prod
                when { expression { params.TARGET_ENV == 'prod' || config.gate?.allowed != true } }
                steps {
                    script {
                        // after "Restart from Stage" init is skipped and config is empty: reload it
                        if (!config) { config = initConfig configFile }
                        deployGate(targetEnv: params.TARGET_ENV ?: 'dev', config: config)
                    }
                }
                post { always { persistState(config: config) } }
            }
            stage('Deploy') {
                when { expression { config.deploy?.status != 'deployed' } }
                steps {
                    script {
                        // after "Restart from Stage" init is skipped and config is empty: reload it
                        if (!config) { config = initConfig configFile }
                        deployApp(dryRun: params.DEPLOY_DRY_RUN, config: config)
                    }
                }
                post { always { persistState(config: config) } }
            }
        }
    }
}
