def call(String configFile) {
    def result = null
    container("tools") {    
        result = readYaml(file: configFile)
        archiveArtifacts artifacts: configFile, followSymlinks: false   
    }
    return result
}

