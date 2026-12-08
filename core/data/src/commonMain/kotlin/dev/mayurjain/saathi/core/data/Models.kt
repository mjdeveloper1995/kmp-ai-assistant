package dev.mayurjain.saathi.core.data

import dev.mayurjain.saathi.core.ai.ProviderKind
import dev.mayurjain.saathi.core.ai.Role

data class Conversation(
    val id: Long,
    val title: String,
    val provider: ProviderKind,
    val model: String,
    val createdAt: Long,
    val updatedAt: Long,
    val preview: String?,
)

/** How an assistant message ended. User messages are always [Complete]. */
enum class MessageStatus { Complete, Streaming, Stopped, Truncated, Refused, Error }

data class Message(
    val id: Long,
    val conversationId: Long,
    val role: Role,
    val text: String,
    val createdAt: Long,
    val status: MessageStatus = MessageStatus.Complete,
    val error: String? = null,
)

enum class ThemeMode { System, Light, Dark }

data class AppSettings(
    val provider: ProviderKind = ProviderKind.Demo,
    val models: Map<ProviderKind, String> = emptyMap(),
    val baseUrls: Map<ProviderKind, String> = emptyMap(),
    val keysSaved: Set<ProviderKind> = emptySet(),
    val theme: ThemeMode = ThemeMode.System,
    val systemPrompt: String = DEFAULT_SYSTEM_PROMPT,
) {
    fun modelFor(kind: ProviderKind) = models[kind]?.takeIf { it.isNotBlank() } ?: kind.defaultModel
    fun baseUrlFor(kind: ProviderKind) = baseUrls[kind]?.takeIf { it.isNotBlank() } ?: kind.defaultBaseUrl

    companion object {
        const val DEFAULT_SYSTEM_PROMPT =
            "You are Saathi, a friendly and practical assistant on the user's phone. " +
                "Give clear, short answers. Use Markdown lists and code blocks when they help."
    }
}
