package dev.mayurjain.saathi.core.ai

/**
 * Typed failures, so the UI can say something useful instead of "HTTP 401".
 */
sealed class AiError(message: String, cause: Throwable? = null) : Exception(message, cause) {
    class MissingKey(val provider: ProviderKind) : AiError("Add your ${provider.displayName} API key in Settings")
    class InvalidKey(val provider: ProviderKind) : AiError("${provider.displayName} rejected the API key")
    class RateLimited(val retryAfterSeconds: Long?) : AiError("Rate limited by the provider")
    class ModelNotFound(val model: String) : AiError("Model \"$model\" was not found")
    class Offline(cause: Throwable? = null) : AiError("Can't reach the server. Check your connection.", cause)
    class Server(val code: Int, val detail: String?) : AiError(detail ?: "Server error ($code)")
    class BadResponse(detail: String) : AiError(detail)
}
