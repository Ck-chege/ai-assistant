package com.aiassistant.model

/**
 * Supported LLM providers.
 */
enum class ModelProvider {
    ANTHROPIC,
    OPENAI,
}

/**
 * A model config the consuming app passes in.
 *
 * Examples:
 *   ModelConfig(ModelProvider.ANTHROPIC, "claude-haiku-4-5", anthropicApiKey)
 *   ModelConfig(ModelProvider.OPENAI, "gpt-4o-mini", openAiApiKey)
 */
data class ModelConfig(
    val provider: ModelProvider,
    val modelId: String,
    val apiKey: String,
)
