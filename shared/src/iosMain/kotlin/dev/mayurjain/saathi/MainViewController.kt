package dev.mayurjain.saathi

import androidx.compose.ui.window.ComposeUIViewController
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import dev.mayurjain.saathi.core.data.KeychainSecretStore
import dev.mayurjain.saathi.core.data.SecretStore
import dev.mayurjain.saathi.core.data.db.SaathiDatabase
import dev.mayurjain.saathi.core.data.db.buildSaathi
import dev.mayurjain.saathi.di.SettingsStore
import dev.mayurjain.saathi.di.initSaathi
import kotlinx.cinterop.ExperimentalForeignApi
import okio.Path.Companion.toPath
import org.koin.dsl.module
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSURL
import platform.Foundation.NSUserDomainMask
import platform.UIKit.UIViewController

@OptIn(ExperimentalForeignApi::class)
private fun documentsDir(): String {
    val url: NSURL? = NSFileManager.defaultManager.URLForDirectory(
        directory = NSDocumentDirectory,
        inDomain = NSUserDomainMask,
        appropriateForURL = null,
        create = true,
        error = null,
    )
    return requireNotNull(url?.path) { "No documents directory" }
}

private val iosModule = module {
    single { Room.databaseBuilder<SaathiDatabase>(name = documentsDir() + "/" + SaathiDatabase.FILE_NAME).buildSaathi() }
    single(SettingsStore) {
        PreferenceDataStoreFactory.createWithPath { (documentsDir() + "/settings.preferences_pb").toPath() }
    }
    single<SecretStore> { KeychainSecretStore() }
}

/** Called from SwiftUI (iosApp/iosApp/ContentView.swift). */
private var koinStarted = false

@Suppress("FunctionName", "unused")
fun MainViewController(): UIViewController {
    if (!koinStarted) {
        initSaathi(iosModule)
        koinStarted = true
    }
    return ComposeUIViewController { App() }
}
