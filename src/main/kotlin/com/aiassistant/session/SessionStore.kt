package com.aiassistant.session

import com.aiassistant.core.SessionId

/**
 * Persists conversation history per session.
 * Implement this to swap storage backends (JSONL, Postgres, Redis, etc.)
 */
interface SessionStore {
    suspend fun getHistory(sessionId: SessionId): List<SessionMessage>
    suspend fun append(sessionId: SessionId, message: SessionMessage)
    suspend fun clear(sessionId: SessionId)
    suspend fun exists(sessionId: SessionId): Boolean
}
