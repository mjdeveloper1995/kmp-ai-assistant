package dev.mayurjain.saathi.core.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import dev.mayurjain.saathi.core.ai.ProviderConfig
import dev.mayurjain.saathi.core.ai.ProviderKind
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

interface SettingsRepository {
    val settings: Flow<AppSettings>
    suspend fun setProvider(kind: ProviderKind)
    suspend fun setModel(kind: ProviderKind, model: String)
    suspend fun setBaseUrl(kind: ProviderKind, url: String)
    suspend fun setTheme(theme: ThemeMode)
    suspend fun setSystemPrompt(prompt: String)
    suspend fun setApiKey(kind: ProviderKind, key: String?)

    /** The full config for a provider, including its key, read only when a request is about to be sent. */
    suspend fun providerConfig(kind: ProviderKind): ProviderConfig
}

class DataStoreSettingsRepository(
    private val store: DataStore<Preferences>,
    private val secrets: SecretStore,
) : SettingsRepository {

    override val settings: Flow<AppSettings> = store.data.map { prefs ->
        AppSettings(
            provider = enumValueOrDefault(prefs[PROVIDER], ProviderKind.Demo),
            models = ProviderKind.entries.mapNotNull { k -> prefs[modelKey(k)]?.let { k to it } }.toMap(),
            baseUrls = ProviderKind.entries.mapNotNull { k -> prefs[urlKey(k)]?.let { k to it } }.toMap(),
            keysSaved = prefs[KEYS_SAVED].orEmpty().mapNotNull { name -> ProviderKind.entries.firstOrNull { it.name == name } }.toSet(),
            theme = enumValueOrDefault(prefs[THEME], ThemeMode.System),
            systemPrompt = prefs[SYSTEM_PROMPT] ?: AppSettings.DEFAULT_SYSTEM_PROMPT,
        )
    }

    override suspend fun setProvider(kind: ProviderKind) = edit { it[PROVIDER] = kind.name }
    override suspend fun setModel(kind: ProviderKind, model: String) = edit { it[modelKey(kind)] = model.trim() }
    override suspend fun setBaseUrl(kind: ProviderKind, url: String) = edit { it[urlKey(kind)] = url.trim() }
    override suspend fun setTheme(theme: ThemeMode) = edit { it[THEME] = theme.name }
    override suspend fun setSystemPrompt(prompt: String) = edit { it[SYSTEM_PROMPT] = prompt }

    override suspend fun setApiKey(kind: ProviderKind, key: String?) {
        val clean = key?.trim()?.takeIf { it.isNotEmpty() }
        secrets.put(secretName(kind), clean)
        edit { prefs ->
            val saved = prefs[KEYS_SAVED].orEmpty()
            prefs[KEYS_SAVED] = if (clean == null) saved - kind.name else saved + kind.name
        }
    }

    override suspend fun providerConfig(kind: ProviderKind): ProviderConfig {
        val current = settings.first()
        return ProviderConfig(
            kind = kind,
            apiKey = if (kind == ProviderKind.Demo) "" else secrets.get(secretName(kind)).orEmpty(),
            model = current.modelFor(kind),
            baseUrl = current.baseUrlFor(kind),
        )
    }

    private suspend fun edit(block: (MutablePreferences) -> Unit) {
        store.edit { block(it) }
    }

    private companion object {
        val PROVIDER = stringPreferencesKey("provider")
        val THEME = stringPreferencesKey("theme")
        val SYSTEM_PROMPT = stringPreferencesKey("system_prompt")
        val KEYS_SAVED = stringSetPreferencesKey("keys_saved")
        fun modelKey(kind: ProviderKind) = stringPreferencesKey("model_${kind.name}")
        fun urlKey(kind: ProviderKind) = stringPreferencesKey("base_url_${kind.name}")
        fun secretName(kind: ProviderKind) = "api_key_${kind.name}"
    }
}
