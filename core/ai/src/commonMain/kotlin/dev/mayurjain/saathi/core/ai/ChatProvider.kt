package dev.mayurjain.saathi.core.ai

import kotlinx.coroutines.flow.Flow

/** A model backend that streams its answer token by token. */
fun interface ChatProvider {
    /**
     * Cold flow of [StreamEvent.Delta]s ending with one [StreamEvent.Done].
     * Failures are thrown as [AiError]. Cancelling the collector cancels the HTTP call.
     */
    fun stream(request: ChatRequest): Flow<StreamEvent>
}

/** Picks the right [ChatProvider] for a request's [ProviderKind]. */
class ChatProviderRegistry(private val providers: Map<ProviderKind, ChatProvider>) : ChatProvider {
    override fun stream(request: ChatRequest): Flow<StreamEvent> {
        val provider = providers[request.config.kind]
            ?: error("No provider registered for ${request.config.kind}")
        return provider.stream(request)
    }
}
