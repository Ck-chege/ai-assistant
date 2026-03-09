package com.aiassistant.core

import ai.koog.agents.core.agent.functionalStrategy
import ai.koog.agents.core.dsl.extension.asAssistantMessage
import ai.koog.agents.core.dsl.extension.containsToolCalls
import ai.koog.agents.core.dsl.extension.executeMultipleTools
import ai.koog.agents.core.dsl.extension.extractToolCalls
import ai.koog.agents.core.dsl.extension.requestLLMMultiple
import ai.koog.agents.core.dsl.extension.sendMultipleToolResults

/**
 * Standard tool-calling loop strategy.
 * Runs the LLM, executes any tool calls, feeds results back, repeats until no more tool calls.
 */
internal fun agentStrategy() = functionalStrategy<String, String> { input ->
    var responses = requestLLMMultiple(input)
    var iterations = 0
    val maxToolRounds = 20

    while (responses.containsToolCalls() && iterations < maxToolRounds) {
        val tools = extractToolCalls(responses)
        val results = executeMultipleTools(tools)
        responses = sendMultipleToolResults(results)
        iterations++
    }

    responses.single().asAssistantMessage().content
}
