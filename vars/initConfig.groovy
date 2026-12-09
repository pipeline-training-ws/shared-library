def call(String configFile) {
    def result = null
    container("yq") {    
        result = readYaml(file: configFile)
        archiveArtifacts artifacts: '*.yaml', followSymlinks: false
        return result
    }
}

