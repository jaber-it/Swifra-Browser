package com.swifra.browser.core.data.di

import android.content.Context
import androidx.room.Room
import com.swifra.browser.core.adblock.AdBlockEngine
import com.swifra.browser.core.data.AddressDao
import com.swifra.browser.core.data.BookmarkDao
import com.swifra.browser.core.data.DownloadDao
import com.swifra.browser.core.data.HistoryDao
import com.swifra.browser.core.data.PasswordDao
import com.swifra.browser.core.data.SwifraDatabase
import com.swifra.browser.core.data.TabDao
import com.swifra.browser.core.engine.AndroidWebViewEngine
import com.swifra.browser.core.engine.BrowserEngine
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object CoreModule {

    @Provides
    @Singleton
    fun provideSwifraDatabase(@ApplicationContext context: Context): SwifraDatabase =
        Room.databaseBuilder(
            context,
            SwifraDatabase::class.java,
            SwifraDatabase.DATABASE_NAME
        )
            .fallbackToDestructiveMigration()
            .build()

    @Provides
    fun provideBookmarkDao(db: SwifraDatabase): BookmarkDao = db.bookmarkDao()

    @Provides
    fun provideHistoryDao(db: SwifraDatabase): HistoryDao = db.historyDao()

    @Provides
    fun provideDownloadDao(db: SwifraDatabase): DownloadDao = db.downloadDao()

    @Provides
    fun provideTabDao(db: SwifraDatabase): TabDao = db.tabDao()

    @Provides
    fun providePasswordDao(db: SwifraDatabase): PasswordDao = db.passwordDao()

    @Provides
    fun provideAddressDao(db: SwifraDatabase): AddressDao = db.addressDao()

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient =
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()

    @Provides
    fun provideBrowserEngine(adBlockEngine: AdBlockEngine): BrowserEngine =
        AndroidWebViewEngine(adBlockEngine)
}
