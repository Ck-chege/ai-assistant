package com.aiassistant.core

/**
 * Identifies a conversation session.
 * Format: "<agentId>:<userId>" e.g. "template-assistant:user-abc123"
 */
@JvmInline
value class SessionId(val raw: String) {
    companion object {
        fun of(agentId: String, userId: String) = SessionId("$agentId:$userId")
    }
}
