package dev.mayurjain.saathi.core.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import dev.mayurjain.saathi.core.ai.ProviderKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import okio.Path.Companion.toOkioPath
import java.io.File
import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermission
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SettingsRepositoryTest {
    private val dir = Files.createTempDirectory("saathi-settings").toFile()

    private fun repo(scope: CoroutineScope, secrets: SecretStore = InMemorySecretStore()) = DataStoreSettingsRepository(
        PreferenceDataStoreFactory.createWithPath(scope = scope) { File(dir, "settings.preferences_pb").toOkioPath() },
        secrets,
    )

    @Test
    fun `defaults to demo mode with no keys`() = runTest {
        val settings = repo(backgroundScope).settings.first()
        assertEquals(ProviderKind.Demo, settings.provider)
        assertEquals("claude-opus-5-5", settings.modelFor(ProviderKind.Anthropic))
        assertEquals("http://localhost:11434/v1", settings.baseUrlFor(ProviderKind.OpenAiCompatible))
        assertTrue(settings.keysSaved.isEmpty())
    }

    @Test
    fun `api keys go to the secret store, never the settings file`() = runTest {
        val secrets = InMemorySecretStore()
        val repo = repo(backgroundScope, secrets)
        repo.setApiKey(ProviderKind.Anthropic, "  sk-ant-123  ")

        assertEquals(setOf(ProviderKind.Anthropic), repo.settings.first().keysSaved)
        assertEquals("sk-ant-123", repo.providerConfig(ProviderKind.Anthropic).apiKey)
        val file = File(dir, "settings.preferences_pb").readBytes().decodeToString()
        assertFalse("sk-ant-123" in file)

        repo.setApiKey(ProviderKind.Anthropic, "")
        assertTrue(repo.settings.first().keysSaved.isEmpty())
        assertNull(secrets.get("api_key_Anthropic"))
    }

    @Test
    fun `provider config uses custom model and base url`() = runTest {
        val repo = repo(backgroundScope)
        repo.setProvider(ProviderKind.OpenAiCompatible)
        repo.setModel(ProviderKind.OpenAiCompatible, " qwen3 ")
        repo.setBaseUrl(ProviderKind.OpenAiCompatible, "http://10.0.2.2:11434/v1")

        val config = repo.providerConfig(ProviderKind.OpenAiCompatible)
        assertEquals(ProviderKind.OpenAiCompatible, repo.settings.first().provider)
        assertEquals("qwen3", config.model)
        assertEquals("http://10.0.2.2:11434/v1", config.baseUrl)
    }

    @Test
    fun `theme and system prompt persist`() = runTest {
        val repo = repo(backgroundScope)
        repo.setTheme(ThemeMode.Dark)
        repo.setSystemPrompt("Answer in Hinglish")
        val settings = repo.settings.first()
        assertEquals(ThemeMode.Dark, settings.theme)
        assertEquals("Answer in Hinglish", settings.systemPrompt)
    }

    @Test
    fun `desktop secret file is readable only by the owner`() = runTest {
        val file = File(dir, "secrets.properties")
        val store = FileSecretStore(file)
        store.put("api_key_Gemini", "g-123")
        assertEquals("g-123", FileSecretStore(file).get("api_key_Gemini"))
        val perms = runCatching { Files.getPosixFilePermissions(file.toPath()) }.getOrNull()
        if (perms != null) assertEquals(setOf(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE), perms)
        store.put("api_key_Gemini", null)
        assertNull(store.get("api_key_Gemini"))
    }
}
