package com.aiassistant.core

import kotlinx.serialization.Serializable

/**
 * Events emitted by an agent run — streamed back to the caller.
 */
@Serializable
sealed class AgentEvent {

    /** A chunk of text the LLM is streaming. */
    @Serializable
    data class Token(val text: String) : AgentEvent()

    /** The LLM is calling a tool. */
    @Serializable
    data class ToolCallStart(
        val toolName: String,
        val args: String,
    ) : AgentEvent()

    /** A tool finished executing. */
    @Serializable
    data class ToolCallResult(
        val toolName: String,
        val result: String,
        val durationMs: Long,
    ) : AgentEvent()

    /** The run finished successfully. */
    @Serializable
    data class RunComplete(
        val finalText: String,
        val totalTokens: Int = 0,
    ) : AgentEvent()

    /** The run failed. */
    @Serializable
    data class RunError(
        val message: String,
        val code: String = "AGENT_ERROR",
    ) : AgentEvent()
}
