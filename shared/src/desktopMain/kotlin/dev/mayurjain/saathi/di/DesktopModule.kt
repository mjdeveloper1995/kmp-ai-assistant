package dev.mayurjain.saathi.di

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import dev.mayurjain.saathi.core.data.FileSecretStore
import dev.mayurjain.saathi.core.data.SecretStore
import dev.mayurjain.saathi.core.data.db.SaathiDatabase
import dev.mayurjain.saathi.core.data.db.buildSaathi
import okio.Path.Companion.toOkioPath
import org.koin.core.module.Module
import org.koin.dsl.module
import java.io.File

/** App data lives in ~/.saathi (override with the SAATHI_HOME environment variable). */
fun desktopDataDir(): File =
    (System.getenv("SAATHI_HOME")?.let(::File) ?: File(System.getProperty("user.home"), ".saathi")).apply { mkdirs() }

fun desktopModule(dataDir: File = desktopDataDir()): Module = module {
    single { Room.databaseBuilder<SaathiDatabase>(File(dataDir, SaathiDatabase.FILE_NAME).absolutePath).buildSaathi() }
    single(SettingsStore) {
        PreferenceDataStoreFactory.createWithPath { File(dataDir, "settings.preferences_pb").toOkioPath() }
    }
    single<SecretStore> { FileSecretStore(File(dataDir, "secrets.properties")) }
}
