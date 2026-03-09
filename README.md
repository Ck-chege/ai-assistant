# ai-assistant

A lightweight, embeddable AI agent library for Kotlin/JVM backends.

Drop it into any existing Ktor (or any JVM) server to add multi-turn AI agent capabilities with tool calling, streaming, and persistent session history.

## What it gives you

- **Multi-turn sessions** — conversation history persisted server-side (JSONL out of the box, swap to Postgres)
- **Streaming** — `Flow<AgentEvent>` for real-time token delivery via SSE or WebSocket
- **Tool calling** — register any KOOG `ToolSet`; the agent calls them, you own the logic
- **Multi-provider** — Anthropic or OpenAI, swap with one config line
- **Zero framework lock-in** — works with Ktor, Spring, or plain Kotlin

## Quick start

```kotlin
// 1. Define your tools (standard KOOG ToolSet)
class SchedulingTools(private val state: TemplateState) : ToolSet {
    @Tool
    @LLMDescription("Set the template title")
    fun setTitle(title: String): String {
        state.title = title
        return "Title set to \"$title\""
    }
}

// 2. Create the agent
val agent = agentSession {
    systemPrompt = "You are a scheduling assistant that helps build shift templates."
    model = ModelConfig(ModelProvider.ANTHROPIC, "claude-haiku-4-5", System.getenv("ANTHROPIC_API_KEY"))
    sessionsDir = Path.of("./sessions")   // JSONL persistence
    tools(SchedulingTools(state))
}

// 3. Send a message, get a streaming flow
val sessionId = SessionId.of("template-assistant", userId)

agent.send(sessionId, "Create a morning shift starting at 7am")
    .collect { event ->
        when (event) {
            is AgentEvent.Token -> sse.send(event.text)
            is AgentEvent.ToolCallStart -> println("Calling ${event.toolName}")
            is AgentEvent.RunComplete -> println("Done: ${event.finalText}")
            is AgentEvent.RunError -> println("Error: ${event.message}")
            else -> {}
        }
    }
```

## Ktor SSE integration

```kotlin
get("/api/agent/stream") {
    val userId = call.parameters["userId"] ?: return@get
    val message = call.receiveText()
    val sessionId = SessionId.of("my-agent", userId)

    call.respondSse {
        agent.send(sessionId, message).collect { event ->
            when (event) {
                is AgentEvent.Token -> send(ServerSentEvent(event.text))
                is AgentEvent.RunComplete -> send(ServerSentEvent("[DONE]"))
                else -> {}
            }
        }
    }
}
```

## Session storage

```kotlin
// JSONL (default — zero config, great for dev)
sessionsDir = Path.of("./sessions")

// Custom store — implement SessionStore interface
sessionStore = MyPostgresSessionStore(db)
```

## Modules

| Package | What |
|---|---|
| `com.aiassistant.core` | `AgentSession`, `AgentEvent`, `SessionId`, builder DSL |
| `com.aiassistant.session` | `SessionStore` interface + `JsonlSessionStore` |
| `com.aiassistant.model` | `ModelConfig`, `ModelProvider` |
