package dev.mayurjain.saathi.di

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import dev.mayurjain.saathi.core.ai.ChatProvider
import dev.mayurjain.saathi.core.ai.createAiHttpClient
import dev.mayurjain.saathi.core.ai.defaultProviders
import dev.mayurjain.saathi.core.data.ChatRepository
import dev.mayurjain.saathi.core.data.DataStoreSettingsRepository
import dev.mayurjain.saathi.core.data.RoomChatRepository
import dev.mayurjain.saathi.core.data.SettingsRepository
import dev.mayurjain.saathi.core.data.db.SaathiDatabase
import dev.mayurjain.saathi.feature.chat.ChatViewModel
import dev.mayurjain.saathi.feature.chats.ChatListViewModel
import dev.mayurjain.saathi.feature.settings.SettingsViewModel
import org.koin.core.KoinApplication
import org.koin.core.context.startKoin
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.module
import kotlin.time.Clock

/** Qualifier for the settings DataStore (the Android secret store has its own). */
val SettingsStore = named("settings")

/**
 * Each platform provides three things: the Room database, the settings DataStore and a SecretStore.
 * Everything else is shared.
 */
val appModule = module {
    single { createAiHttpClient() }
    single<ChatProvider> { defaultProviders(get()) }
    single { get<SaathiDatabase>().chatDao() }
    single<ChatRepository> { RoomChatRepository(get()) { Clock.System.now().toEpochMilliseconds() } }
    single<SettingsRepository> { DataStoreSettingsRepository(get<DataStore<Preferences>>(SettingsStore), get()) }

    viewModel { ChatListViewModel(get()) }
    viewModel { params -> ChatViewModel(params.getOrNull<Long>(), get(), get(), get()) }
    viewModel { SettingsViewModel(get(), get()) }
}

fun initSaathi(platformModule: Module, extra: KoinApplication.() -> Unit = {}): KoinApplication = startKoin {
    extra()
    modules(platformModule, appModule)
}
