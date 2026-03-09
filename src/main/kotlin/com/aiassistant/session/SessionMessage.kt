package com.aiassistant.session

import kotlinx.datetime.Instant
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A single message in a conversation session.
 * Stored as JSONL, one record per line.
 */
@Serializable
sealed class SessionMessage {

    abstract val id: String
    abstract val timestamp: Instant

    @Serializable
    @SerialName("user")
    data class User(
        override val id: String,
        override val timestamp: Instant,
        val text: String,
    ) : SessionMessage()

    @Serializable
    @SerialName("assistant")
    data class Assistant(
        override val id: String,
        override val timestamp: Instant,
        val text: String,
        val model: String = "",
    ) : SessionMessage()

    @Serializable
    @SerialName("system")
    data class System(
        override val id: String,
        override val timestamp: Instant,
        val text: String,
    ) : SessionMessage()
}
