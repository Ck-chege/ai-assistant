package com.aiassistant.core

import ai.koog.agents.core.agent.AIAgent
import ai.koog.agents.core.agent.config.AIAgentConfig
import ai.koog.agents.core.tools.ToolRegistry
import ai.koog.agents.features.eventHandler.feature.EventHandler
import ai.koog.prompt.dsl.prompt
import ai.koog.prompt.executor.clients.anthropic.AnthropicLLMClient
import ai.koog.prompt.executor.clients.anthropic.AnthropicModels
import ai.koog.prompt.executor.clients.openai.OpenAILLMClient
import ai.koog.prompt.executor.clients.openai.OpenAIModels
import ai.koog.prompt.executor.llms.SingleLLMPromptExecutor
import ai.koog.prompt.llm.LLModel
import ai.koog.prompt.streaming.StreamFrame
import com.aiassistant.model.ModelConfig
import com.aiassistant.model.ModelProvider
import com.aiassistant.session.SessionMessage
import com.aiassistant.session.SessionStore
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.Clock
import java.util.UUID
import kotlin.time.Duration.Companion.seconds

private val logger = KotlinLogging.logger {}

/**
 * The main entry point for the ai-assistant library.
 *
 * Each instance represents one agent configuration (system prompt + model + tools).
 * Sessions (conversation history) are managed per [SessionId] via [SessionStore].
 *
 * Usage:
 * ```kotlin
 * val agent = agentSession {
 *     systemPrompt = "You are a scheduling assistant..."
 *     model = ModelConfig(ModelProvider.ANTHROPIC, "claude-haiku-4-5", apiKey)
 *     sessionsDir = Path.of("./sessions")
 *     tools(myToolSet)
 * }
 *
 * agent.send(sessionId, "Create a morning shift template")
 *     .collect { event -> ... }
 * ```
 */
class AgentSession(
    private val systemPrompt: String,
    private val model: ModelConfig,
    private val sessionStore: SessionStore? = null,
    private val toolRegistry: ToolRegistry = ToolRegistry.EMPTY,
    private val maxIterations: Int = 15,
) {
    private val executor: SingleLLMPromptExecutor by lazy { buildExecutor(model) }
    private val koogModel: LLModel by lazy { resolveModel(model) }

    /**
     * Send a user message and receive a streaming [Flow] of [AgentEvent].
     * The run starts when the flow is collected (cold flow).
     */
    fun send(sessionId: SessionId, userMessage: String): Flow<AgentEvent> = channelFlow {
        val tokenChannel = Channel<String>(Channel.BUFFERED)
        var bridgeJob: Job? = null

        try {
            // 1. Load conversation history from store
            val history = sessionStore?.getHistory(sessionId) ?: emptyList()

            // 2. Persist user message
            sessionStore?.append(
                sessionId,
                SessionMessage.User(
                    id = UUID.randomUUID().toString(),
                    timestamp = Clock.System.now(),
                    text = userMessage,
                )
            )

            // 3. Build agent config with history seeded into the prompt
            val agentConfig = AIAgentConfig(
                prompt = prompt("ai-assistant-${sessionId.raw}") {
                    system(systemPrompt)
                    for (msg in history) {
                        when (msg) {
                            is SessionMessage.User -> user(msg.text)
                            is SessionMessage.Assistant -> assistant(msg.text)
                            is SessionMessage.System -> { /* skip */ }
                        }
                    }
                },
                model = koogModel,
                maxAgentIterations = maxIterations,
            )

            // 4. Forward token stream to the outer channelFlow
            bridgeJob = launch {
                for (token in tokenChannel) {
                    send(AgentEvent.Token(token))
                }
            }

            // 5. Build KOOG agent with event hooks for streaming
            //    Note: functionalStrategy produces a FunctionalAIAgent, so we must use
            //    install(EventHandler.Feature) directly — handleEvents() only works with GraphAIAgent.
            val agent = AIAgent(
                promptExecutor = executor,
                agentConfig = agentConfig,
                strategy = agentStrategy(),
                toolRegistry = toolRegistry,
            ) {
                install(EventHandler.Feature) {
                    onLLMStreamingFrameReceived { ctx ->
                        val frame = ctx.streamFrame
                        if (frame is StreamFrame.Append) {
                            tokenChannel.trySend(frame.text)
                        }
                    }

                    onToolCallStarting { ctx ->
                        this@channelFlow.trySend(
                            AgentEvent.ToolCallStart(ctx.toolName, ctx.toolArgs.toString())
                        )
                    }

                    onToolCallCompleted { ctx ->
                        this@channelFlow.trySend(
                            AgentEvent.ToolCallResult(ctx.toolName, ctx.toolResult.toString(), 0L)
                        )
                    }

                    onAgentExecutionFailed { ctx ->
                        this@channelFlow.trySend(
                            AgentEvent.RunError(ctx.throwable.message ?: "Agent execution failed")
                        )
                    }
                }
            }

            // 6. Run the agent (blocking until complete)
            val result = agent.run(userMessage)

            // 7. Persist assistant response
            sessionStore?.append(
                sessionId,
                SessionMessage.Assistant(
                    id = UUID.randomUUID().toString(),
                    timestamp = Clock.System.now(),
                    text = result,
                    model = model.modelId,
                )
            )

            tokenChannel.close()
            bridgeJob?.let { waitForBridge(it) }

            send(AgentEvent.RunComplete(finalText = result))

        } catch (e: Exception) {
            logger.error(e) { "AgentSession run failed for session=${sessionId.raw}" }
            tokenChannel.close()
            bridgeJob?.cancel()
            send(AgentEvent.RunError(e.message ?: "Unknown error"))
        }
    }

    /** Clear the conversation history for a session. */
    suspend fun clearSession(sessionId: SessionId) {
        sessionStore?.clear(sessionId)
    }

    private suspend fun waitForBridge(job: Job) {
        val joined = withTimeoutOrNull(2.seconds) { job.join() }
        if (joined == null) {
            logger.warn { "Bridge job timed out, cancelling" }
            job.cancel()
        }
    }

    private fun buildExecutor(config: ModelConfig): SingleLLMPromptExecutor =
        when (config.provider) {
            ModelProvider.ANTHROPIC -> SingleLLMPromptExecutor(AnthropicLLMClient(config.apiKey))
            ModelProvider.OPENAI -> SingleLLMPromptExecutor(OpenAILLMClient(config.apiKey))
        }

    private fun resolveModel(config: ModelConfig): LLModel =
        when (config.provider) {
            ModelProvider.ANTHROPIC -> when {
                config.modelId.contains("haiku") -> AnthropicModels.Haiku_4_5
                config.modelId.contains("opus") -> AnthropicModels.Opus_4
                else -> AnthropicModels.Sonnet_4_5
            }
            ModelProvider.OPENAI -> when {
                config.modelId.contains("mini") -> OpenAIModels.Chat.GPT4oMini
                else -> OpenAIModels.Chat.GPT4o
            }
        }
}
