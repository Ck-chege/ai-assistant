package com.aiassistant.session

import com.aiassistant.core.SessionId
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.nio.file.Path
import kotlin.io.path.*

private val logger = KotlinLogging.logger {}
private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

/**
 * JSONL-backed session store. One file per session, one message per line.
 * Zero external dependencies — works out of the box for dev and small deployments.
 *
 * Usage:
 *   val store = JsonlSessionStore(Path.of("./sessions"))
 */
class JsonlSessionStore(private val baseDir: Path) : SessionStore {

    private val mutex = Mutex()

    init {
        baseDir.createDirectories()
    }

    override suspend fun exists(sessionId: SessionId): Boolean =
        fileFor(sessionId).exists()

    override suspend fun getHistory(sessionId: SessionId): List<SessionMessage> = mutex.withLock {
        val file = fileFor(sessionId)
        if (!file.exists()) return emptyList()
        file.readLines()
            .filter { it.isNotBlank() }
            .mapNotNull { line ->
                try {
                    json.decodeFromString<SessionMessage>(line)
                } catch (e: Exception) {
                    logger.warn { "Skipping malformed session line: ${e.message}" }
                    null
                }
            }
    }

    override suspend fun append(sessionId: SessionId, message: SessionMessage) = mutex.withLock {
        val file = fileFor(sessionId)
        file.parent?.createDirectories()
        file.appendText(json.encodeToString(message) + "\n")
    }

    override suspend fun clear(sessionId: SessionId) {
        mutex.withLock {
            fileFor(sessionId).deleteIfExists()
        }
    }

    private fun fileFor(sessionId: SessionId): Path {
        // Sanitise the id so it's safe as a filename
        val safeName = sessionId.raw.replace("[^a-zA-Z0-9_\\-:]".toRegex(), "_")
        return baseDir.resolve("$safeName.jsonl")
    }
}
