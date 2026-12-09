// Pipeline template: orchestration only. Decisions live in resources/scripts/*.sh.
// Requires: Pipeline Utility Steps (readYaml, readJSON, writeJSON), Copy Artifact (resume),
// a K8s agent with bash, jq, git.
// configFile: path of the YAML in the app repo, e.g. 'ci-config.yaml' (keys: appName, deployCredentialsId)
// Resume: set RESUME_FROM_BUILD to an earlier build number; stages whose results were persisted
// by that build (same commit) are skipped. Gate is always re-evaluated for prod.
def call(String configFile) {
    Map config = [:]
    pipeline {
        agent none
        options {
            buildDiscarder(logRotator(numToKeepStr: '5'))
            timeout(time: 30, unit: 'MINUTES')
        }
        parameters {
            choice(name: 'TARGET_ENV', choices: ['dev', 'test', 'prod'], description: 'Deployment target')
            booleanParam(name: 'DEPLOY_DRY_RUN', defaultValue: true, description: 'Only echo the deploy command')
            string(name: 'RESUME_FROM_BUILD', defaultValue: '', description: 'Optional: build number whose persisted results to reuse (same commit only)')
        }
        stages {
            stage('init') {
                agent {
                    kubernetes {
                        // static pod template from the library resources (no image rendering)
                        yaml libraryResource("podtemplates/tools.yaml")
                        defaultContainer "tools"
                    }
                }
                steps {
                    script {
                        // readYaml needs a workspace (hudson.FilePath), so it must run
                        // inside a stage with an agent, not at the top of the Jenkinsfile
                        config = initConfig configFile
                        loadState(config: config, fromBuild: params.RESUME_FROM_BUILD)
                        persistState(config: config)   // new build always carries the state forward
                    }
                }
            }
            stage('CI') {
                agent {
                    kubernetes {
                        yaml libraryResource("podtemplates/tools.yaml")
                        defaultContainer "tools"
                    }
                }
                stages {
                    stage('Version') {
                        when { expression { !config.version } }
                        steps {
                            script {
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
                            deployGate(targetEnv: params.TARGET_ENV ?: 'dev', config: config)
                        }
                        post { always { persistState(config: config) } }
                    }
                    stage('Deploy') {
                        when { expression { config.deploy?.status != 'deployed' } }
                        steps {
                            deployApp(dryRun: params.DEPLOY_DRY_RUN, config: config)
                        }
                        post { always { persistState(config: config) } }
                    }
                }
            }
        }
    }
}
