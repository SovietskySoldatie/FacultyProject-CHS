package com.smartalarm.perception

import com.smartalarm.domain.model.ChallengeConfig
import com.smartalarm.domain.model.ChallengeType
import com.smartalarm.domain.model.ValidationResult
import com.smartalarm.domain.repository.ChallengeCatalogRepository

class ChallengeRegistry(
    plugins: List<ChallengePlugin>,
    private val catalog: ChallengeCatalogRepository
) {
    private val pluginMap: Map<ChallengeType, ChallengePlugin> = plugins.associateBy { it.type }
    private val orderedPlugins: List<ChallengePlugin> = plugins.toList()

    fun getAllPlugins(): List<ChallengePlugin> = orderedPlugins

    fun getPlugin(type: ChallengeType): ChallengePlugin =
        pluginMap[type] ?: error("No ChallengePlugin registered for type $type")

    fun findPlugin(type: ChallengeType): ChallengePlugin? = pluginMap[type]

    fun validateConfig(config: ChallengeConfig): ValidationResult {
        val plugin = pluginMap[config.type]
            ?: return ValidationResult.Invalid(listOf("Unsupported challenge type: ${config.type}"))
        return plugin.validateConfig(config, catalog)
    }

    fun summarizeConfig(config: ChallengeConfig): String {
        val plugin = pluginMap[config.type] ?: return config.type.displayName
        return plugin.summarizeConfig(config, catalog)
    }

    fun defaultConfig(): ChallengeConfig = orderedPlugins.first().defaultConfig(catalog)
}
