package com.aiassistant.core

import ai.koog.agents.core.tools.ToolRegistry
import ai.koog.agents.core.tools.reflect.ToolSet
import ai.koog.agents.core.tools.reflect.tools
import com.aiassistant.model.ModelConfig
import com.aiassistant.session.JsonlSessionStore
import com.aiassistant.session.SessionStore
import java.nio.file.Path

/**
 * DSL builder for [AgentSession].
 *
 * ```kotlin
 * val agent = agentSession {
 *     systemPrompt = "You are a scheduling assistant..."
 *     model = ModelConfig(ModelProvider.ANTHROPIC, "claude-haiku-4-5", apiKey)
 *     sessionStore = JsonlSessionStore(Path.of("./sessions"))
 *     tools(myToolSet)
 * }
 * ```
 */
fun agentSession(block: AgentSessionBuilder.() -> Unit): AgentSession =
    AgentSessionBuilder().apply(block).build()

class AgentSessionBuilder {
    var systemPrompt: String = ""
    var model: ModelConfig? = null
    var sessionStore: SessionStore? = null
    var sessionsDir: Path? = null
    var maxIterations: Int = 15

    private val toolSets = mutableListOf<ToolSet>()

    fun tools(toolSet: ToolSet) {
        toolSets.add(toolSet)
    }

    fun build(): AgentSession {
        val resolvedModel = requireNotNull(model) { "model must be set" }
        require(systemPrompt.isNotBlank()) { "systemPrompt must not be blank" }

        val store = sessionStore ?: sessionsDir?.let { JsonlSessionStore(it) }

        val registry = if (toolSets.isEmpty()) {
            ToolRegistry.EMPTY
        } else {
            ToolRegistry { toolSets.forEach { tools(it) } }
        }

        return AgentSession(
            systemPrompt = systemPrompt,
            model = resolvedModel,
            sessionStore = store,
            toolRegistry = registry,
            maxIterations = maxIterations,
        )
    }
}
