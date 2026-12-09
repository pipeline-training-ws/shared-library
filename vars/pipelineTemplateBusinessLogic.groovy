// Pipeline template: orchestration only. Decisions live in resources/scripts/*.sh.
// Requires: Pipeline Utility Steps (readYaml, readJSON), a K8s agent with bash, jq, git.
// configFile: path of the YAML in the app repo, e.g. 'ci-config.yaml' (keys: appName, deployCredentialsId)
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
                        steps {
                            script {
                                def next = newSemanticVersion(arg: '-p', version: '2.0.1')
                                echo "next=${next}"                       // 2.0.2
                            }
                            echo "env=${env.NEW_SEMANTIC_VERSION}"    // same value, set by the step

                        }
                    }
                    stage('Gate') {
                        steps {
                            deployGate(appName: config.appName, targetEnv: params.TARGET_ENV ?: 'dev')
                        }
                    }
                    stage('Deploy') {
                        steps {
                            deployApp(appName: config.appName,
                                      dryRun: params.DEPLOY_DRY_RUN,
                                      credentialsId: config.deployCredentialsId)
                        }
                    }
                }
            }
        }
    }
}
