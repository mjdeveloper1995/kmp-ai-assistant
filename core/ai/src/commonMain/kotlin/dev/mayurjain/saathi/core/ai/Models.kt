package dev.mayurjain.saathi.core.ai

/** Who wrote a turn in the conversation. */
enum class Role { User, Assistant }

/** One turn that is sent to the model. */
data class ChatTurn(val role: Role, val text: String)

/** The AI backends Saathi can talk to. */
enum class ProviderKind(
    val displayName: String,
    val defaultModel: String,
    val suggestedModels: List<String>,
    val needsKey: Boolean,
    val defaultBaseUrl: String,
) {
    Demo(
        displayName = "Demo",
        defaultModel = "saathi-demo",
        suggestedModels = listOf("saathi-demo"),
        needsKey = false,
        defaultBaseUrl = "",
    ),
    Anthropic(
        displayName = "Claude",
        defaultModel = "claude-opus-5-5",
        suggestedModels = listOf("claude-opus-5-5", "claude-sonnet-5-5", "claude-haiku-5-5"),
        needsKey = true,
        defaultBaseUrl = "https://api.anthropic.com",
    ),
    Gemini(
        displayName = "Gemini",
        defaultModel = "gemini-3.8-flash",
        suggestedModels = listOf("gemini-3.8-flash", "gemini-3.5-flash-lite", "gemini-4-argon"),
        needsKey = true,
        defaultBaseUrl = "https://generativelanguage.googleapis.com",
    ),
    OpenAiCompatible(
        displayName = "OpenAI-compatible",
        defaultModel = "llama3.2",
        suggestedModels = listOf("llama3.2", "qwen3", "gpt-oss:20b"),
        needsKey = false,
        defaultBaseUrl = "http://localhost:11434/v1",
    ),
}

/** Everything needed to reach one provider. The key never leaves the device except in the request header. */
data class ProviderConfig(
    val kind: ProviderKind,
    val apiKey: String = "",
    val model: String = kind.defaultModel,
    val baseUrl: String = kind.defaultBaseUrl,
) {
    /** Keys are masked so a config can be logged or shown safely. */
    override fun toString(): String =
        "ProviderConfig(kind=$kind, model=$model, baseUrl=$baseUrl, apiKey=${if (apiKey.isBlank()) "<none>" else "<set>"})"
}

data class ChatRequest(
    val config: ProviderConfig,
    val turns: List<ChatTurn>,
    val systemPrompt: String? = null,
    val maxTokens: Int = DEFAULT_MAX_TOKENS,
) {
    companion object {
        const val DEFAULT_MAX_TOKENS = 64_000
    }
}

/** Why the model stopped writing. */
enum class StopReason { Complete, MaxTokens, Refused }

sealed interface StreamEvent {
    data class Delta(val text: String) : StreamEvent
    data class Done(val reason: StopReason) : StreamEvent
}
