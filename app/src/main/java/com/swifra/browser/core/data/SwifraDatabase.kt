package com.swifra.browser.core.data

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        BookmarkEntity::class,
        HistoryEntity::class,
        DownloadEntity::class,
        TabEntity::class,
        PasswordEntity::class,
        AddressEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class SwifraDatabase : RoomDatabase() {
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun historyDao(): HistoryDao
    abstract fun downloadDao(): DownloadDao
    abstract fun tabDao(): TabDao
    abstract fun passwordDao(): PasswordDao
    abstract fun addressDao(): AddressDao

    companion object {
        const val DATABASE_NAME = "swifra_browser.db"
    }
}
