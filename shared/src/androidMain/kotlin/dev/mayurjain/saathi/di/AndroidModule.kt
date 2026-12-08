package dev.mayurjain.saathi.di

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import dev.mayurjain.saathi.core.data.KeystoreSecretStore
import dev.mayurjain.saathi.core.data.SecretStore
import dev.mayurjain.saathi.core.data.db.SaathiDatabase
import dev.mayurjain.saathi.core.data.db.buildSaathi
import okio.Path.Companion.toOkioPath
import org.koin.core.module.Module
import org.koin.dsl.module
import java.io.File

fun androidModule(context: Context): Module = module {
    val app = context.applicationContext
    single {
        Room.databaseBuilder<SaathiDatabase>(app, app.getDatabasePath(SaathiDatabase.FILE_NAME).absolutePath).buildSaathi()
    }
    single(SettingsStore) {
        PreferenceDataStoreFactory.createWithPath { File(app.filesDir, "datastore/settings.preferences_pb").toOkioPath() }
    }
    single<SecretStore> {
        KeystoreSecretStore(
            PreferenceDataStoreFactory.createWithPath { File(app.filesDir, "datastore/secrets.preferences_pb").toOkioPath() },
        )
    }
}
