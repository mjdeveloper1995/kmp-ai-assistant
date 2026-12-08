package dev.mayurjain.saathi.core.data.db

import androidx.room.ConstructedBy
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.RoomDatabaseConstructor
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO

@Database(entities = [ConversationEntity::class, MessageEntity::class], version = 1, exportSchema = true)
@ConstructedBy(SaathiDatabaseConstructor::class)
abstract class SaathiDatabase : RoomDatabase() {
    abstract fun chatDao(): ChatDao

    companion object {
        const val FILE_NAME = "saathi.db"
    }
}

// Room generates the actual implementations for every target.
@Suppress("KotlinNoActualForExpect", "NO_ACTUAL_FOR_EXPECT")
expect object SaathiDatabaseConstructor : RoomDatabaseConstructor<SaathiDatabase> {
    override fun initialize(): SaathiDatabase
}

/** Same SQLite everywhere: the bundled driver ships its own SQLite build on Android, Desktop and iOS. */
fun RoomDatabase.Builder<SaathiDatabase>.buildSaathi(): SaathiDatabase =
    setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(Dispatchers.IO)
        .build()
