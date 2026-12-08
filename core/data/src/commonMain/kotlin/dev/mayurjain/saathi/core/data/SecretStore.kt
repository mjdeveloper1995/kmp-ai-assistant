package dev.mayurjain.saathi.core.data

/**
 * Where API keys live. Each platform uses its own safe place:
 * Android Keystore (AES-GCM), the iOS Keychain, and an owner-only file on Desktop.
 * Keys are never written to the settings file, logs or the database.
 */
interface SecretStore {
    suspend fun get(name: String): String?

    /** Saves [value], or removes the secret when it is null or blank. */
    suspend fun put(name: String, value: String?)
}

/** For tests and previews. */
class InMemorySecretStore(initial: Map<String, String> = emptyMap()) : SecretStore {
    private val values = initial.toMutableMap()
    override suspend fun get(name: String): String? = values[name]
    override suspend fun put(name: String, value: String?) {
        if (value.isNullOrBlank()) values.remove(name) else values[name] = value
    }
}
