package dev.mayurjain.saathi.core.ai

import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpTimeout

/** Platform HTTP engine: OkHttp on Android and Desktop, NSURLSession (Darwin) on iOS. */
expect fun defaultHttpEngine(): HttpClientEngine

fun createAiHttpClient(engine: HttpClientEngine = defaultHttpEngine()): HttpClient = HttpClient(engine) {
    expectSuccess = false
    install(HttpTimeout) {
        connectTimeoutMillis = 15_000
        // Long answers can stream for minutes, so only the gap between chunks is limited.
        socketTimeoutMillis = 90_000
        requestTimeoutMillis = Long.MAX_VALUE
    }
}

/** All real providers plus the demo one, sharing one HTTP client. */
fun defaultProviders(client: HttpClient, demo: ChatProvider = DemoProvider()): ChatProviderRegistry =
    ChatProviderRegistry(
        mapOf(
            ProviderKind.Demo to demo,
            ProviderKind.Anthropic to AnthropicProvider(client),
            ProviderKind.Gemini to GeminiProvider(client),
            ProviderKind.OpenAiCompatible to OpenAiCompatibleProvider(client),
        ),
    )
