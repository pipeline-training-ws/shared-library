def call(String configFile) {
    Map config = [:]
    pipeline {
        agent none
        options {
            // we dont need builddiscared here if glbal builddiscared is configured
            buildDiscarder(logRotator(numToKeepStr: '5'))
            //https://www.jenkins.io/blog/2018/02/22/cheetah/}
            //https://www.jenkins.io/doc/book/pipeline/scaling-pipeline/
            durabilityHint('PERFORMANCE_OPTIMIZED')
            timeout(time: 1, unit: 'HOURS')
        }
        stages {
            stage ("init"){
                agent {
                    kubernetes {
                        // static pod template from the library resources (no image rendering)
                        yaml libraryResource("podtemplates/curl.yaml")
                        defaultContainer "curl"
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
                        // static pod template from the library resources (no image rendering)
                        yaml libraryResource("podtemplates/agent.yaml")
                        //TODO: RENAME DEFAULT CONTAINER
                        defaultContainer "maven"
                    }
                }
                stages {
                    stage('Load Config') {
                        steps {
                            script {
                                // readYaml needs a workspace (hudson.FilePath), so it must run
                                // inside a stage with an agent, not at the top of the Jenkinsfile
                                config = initConfig
                            }                  
                        }
                    }
                    stage("Hello World") {
                        steps {
                            // echo step, not sh: config values come from the app repo and must not reach a shell
                            echo "Hello ${config.hello}"
                        }
                    }
                    stage("Hi") {
                        when {
                            // env.BRANCH_NAME is only populated by Multibranch/Org-scan jobs.
                            // Standalone Pipeline jobs (like this one) never set it, so fall back
                            // to GIT_BRANCH, which the checkout step exports for any job type.
                            expression {
                                env.BRANCH_NAME == 'main' || env.GIT_BRANCH == 'origin/main' || env.GIT_BRANCH == 'main'
                            }
                        }
                        steps {
                            echo "Hi ${config.firstName}  ${config.lastName}"
                        }
                    }
                }
            }
        }
    }
}