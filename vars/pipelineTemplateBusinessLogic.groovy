// Pipeline template: orchestration only. Decisions live in resources/scripts/*.sh.
// Requires: Pipeline Utility Steps (readYaml, readJSON, writeJSON), a K8s agent with bash, jq, git.
// configFile: path of the YAML in the app repo, e.g. 'ci-config.yaml' (keys: appName, deployCredentialsId)
def call(String configFile) {
    Map configFileMap = [configFile: configFile]   // steps load the YAML into it on demand (ensureConfig)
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
                        ensureConfig(configFileMap)
                        persistState(config: configFileMap)
                    }
                }
            }
            stage('Version') {
                //when { expression { !configFileMap.version } }
                steps {
                    script {
                        def next = newSemanticVersion(arg: '-p', version: '2.0.1', config: configFileMap)
                        echo "next=${next}"                       // 2.0.2
                    }
                    echo "env=${env.NEW_SEMANTIC_VERSION}"    // same value, set by the step
                }
                post { always { persistState(config: configFileMap) } }
            }
            stage('Gate') {
                // never trust a restored gate result for prod
                when { expression { params.TARGET_ENV == 'prod' || configFileMap.gate?.allowed != true } }
                steps {
                    deployGate(targetEnv: params.TARGET_ENV ?: 'dev', config: configFileMap)
                }
                post { always { persistState(config: configFileMap) } }
            }
            stage('Deploy') {
                when { expression { configFileMap.deploy?.status != 'deployed' } }
                steps {
                    deployApp(dryRun: params.DEPLOY_DRY_RUN, config: configFileMap)
                }
                post { always { persistState(config: configFileMap) } }
            }
        }
    }
}
