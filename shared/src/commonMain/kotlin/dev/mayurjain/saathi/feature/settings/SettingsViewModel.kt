package dev.mayurjain.saathi.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.mayurjain.saathi.core.ai.AiError
import dev.mayurjain.saathi.core.ai.ChatProvider
import dev.mayurjain.saathi.core.ai.ChatRequest
import dev.mayurjain.saathi.core.ai.ChatTurn
import dev.mayurjain.saathi.core.ai.ProviderKind
import dev.mayurjain.saathi.core.ai.Role
import dev.mayurjain.saathi.core.ai.StopReason
import dev.mayurjain.saathi.core.ai.StreamEvent
import dev.mayurjain.saathi.core.data.AppSettings
import dev.mayurjain.saathi.core.data.SettingsRepository
import dev.mayurjain.saathi.core.data.ThemeMode
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlin.time.TimeSource

sealed interface ConnectionTest {
    data object Idle : ConnectionTest
    data object Running : ConnectionTest
    data class Success(val millis: Long, val reply: String) : ConnectionTest
    data class Failed(val message: String) : ConnectionTest
}

data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val test: ConnectionTest = ConnectionTest.Idle,
) {
    val provider: ProviderKind get() = settings.provider
    val keySaved: Boolean get() = provider in settings.keysSaved
}

class SettingsViewModel(
    private val repository: SettingsRepository,
    private val provider: ChatProvider,
) : ViewModel() {

    private val test = MutableStateFlow<ConnectionTest>(ConnectionTest.Idle)
    private var testJob: Job? = null

    val state: StateFlow<SettingsUiState> = combine(repository.settings, test) { settings, test -> SettingsUiState(settings, test) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    fun selectProvider(kind: ProviderKind) = launch {
        repository.setProvider(kind)
        resetTest()
    }

    fun saveKey(key: String) = launch {
        repository.setApiKey(repository.settings.first().provider, key)
        resetTest()
    }

    fun removeKey() = launch {
        repository.setApiKey(repository.settings.first().provider, null)
        resetTest()
    }

    fun setModel(model: String) = launch {
        repository.setModel(repository.settings.first().provider, model)
        resetTest()
    }

    fun setBaseUrl(url: String) = launch {
        repository.setBaseUrl(repository.settings.first().provider, url)
        resetTest()
    }

    fun setTheme(theme: ThemeMode) = launch { repository.setTheme(theme) }

    fun setSystemPrompt(prompt: String) = launch { repository.setSystemPrompt(prompt) }

    fun resetSystemPrompt() = setSystemPrompt(AppSettings.DEFAULT_SYSTEM_PROMPT)

    /** Sends one tiny request so the user knows the key, model and URL work before they start chatting. */
    fun testConnection() {
        testJob?.cancel()
        testJob = viewModelScope.launch {
            test.value = ConnectionTest.Running
            val mark = TimeSource.Monotonic.markNow()
            test.value = try {
                val kind = repository.settings.first().provider
                val config = repository.providerConfig(kind)
                val reply = StringBuilder()
                var refused = false
                withTimeout(30_000) {
                    provider.stream(
                        ChatRequest(config, listOf(ChatTurn(Role.User, "Reply with just: OK")), maxTokens = 1_024),
                    ).collect { event ->
                        when (event) {
                            is StreamEvent.Delta -> reply.append(event.text)
                            is StreamEvent.Done -> refused = event.reason == StopReason.Refused
                        }
                    }
                }
                if (refused) ConnectionTest.Failed("Connected, but the model declined the test message")
                else ConnectionTest.Success(mark.elapsedNow().inWholeMilliseconds, reply.toString().trim().take(40))
            } catch (e: AiError) {
                ConnectionTest.Failed(e.message ?: "Connection failed")
            } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
                ConnectionTest.Failed("No answer after 30 seconds")
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                ConnectionTest.Failed(e.message ?: "Connection failed")
            }
        }
    }

    private fun resetTest() {
        testJob?.cancel()
        test.value = ConnectionTest.Idle
    }

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }
}
