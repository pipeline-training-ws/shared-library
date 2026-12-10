// vars/ensureConfig.groovy
// Fills `config` in place from the YAML named by config.configFile, unless it is already loaded
// (config.appName present). Needed after "Restart from Stage", where the init stage is skipped and
// config is still the initial Map. Steps cannot rebind the caller's variable, so this mutates the
// Map it receives. No-op without config.configFile.
// Usage: ensureConfig(config)
// Requires: a workspace with the checked-out repo (readYaml via initConfig).
def call(Map config) {
    if (!(config instanceof Map)) { error 'ensureConfig: config (Map) is required' }
    if (config.appName || !config.configFile) { return config }
    config.putAll(initConfig(config.configFile as String))
    return config
}
