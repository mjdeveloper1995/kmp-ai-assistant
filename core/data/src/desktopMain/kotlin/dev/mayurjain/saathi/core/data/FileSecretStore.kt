package dev.mayurjain.saathi.core.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermissions
import java.util.Properties

/**
 * Desktop has no single cross-platform keychain, so keys go in a file only your user account can read
 * (`chmod 600` on macOS and Linux), next to the app data and outside any project folder.
 */
class FileSecretStore(private val file: File) : SecretStore {
    private val mutex = Mutex()

    override suspend fun get(name: String): String? = mutex.withLock {
        withContext(Dispatchers.IO) { load().getProperty(name) }
    }

    override suspend fun put(name: String, value: String?) = mutex.withLock {
        withContext(Dispatchers.IO) {
            val props = load()
            if (value.isNullOrBlank()) props.remove(name) else props.setProperty(name, value)
            file.parentFile?.mkdirs()
            if (!file.exists()) file.createNewFile()
            restrictToOwner()
            file.outputStream().use { props.store(it, "Saathi API keys. Do not share or commit this file.") }
        }
    }

    private fun load(): Properties = Properties().apply {
        if (file.exists()) file.inputStream().use { load(it) }
    }

    private fun restrictToOwner() {
        runCatching {
            Files.setPosixFilePermissions(file.toPath(), PosixFilePermissions.fromString("rw-------"))
        }.onFailure {
            // Windows: no POSIX permissions, fall back to the basic owner-only flags.
            file.setReadable(false, false); file.setReadable(true, true)
            file.setWritable(false, false); file.setWritable(true, true)
        }
    }
}
