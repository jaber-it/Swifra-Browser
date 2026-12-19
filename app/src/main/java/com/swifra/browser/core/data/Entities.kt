package com.swifra.browser.core.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "bookmarks")
data class BookmarkEntity(
    @PrimaryKey val id: String,
    val title: String,
    val url: String,
    val folder: String = "Default",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "history")
data class HistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val url: String,
    val visitedAt: Long = System.currentTimeMillis()
)

enum class DownloadStatus {
    QUEUED,
    RUNNING,
    PAUSED,
    COMPLETED,
    FAILED,
    CANCELLED
}

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey val id: String,
    val url: String,
    val fileName: String,
    val mimeType: String = "video/mp4",
    val localPath: String = "",
    val totalBytes: Long = -1L,
    val downloadedBytes: Long = 0L,
    val completedSegments: Int = 0,
    val totalSegments: Int = 0,
    val isPrivateVault: Boolean = false,
    val status: String = DownloadStatus.QUEUED.name,
    val errorMessage: String? = null,
    val headersJson: String = "{}",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "tabs")
data class TabEntity(
    @PrimaryKey val id: String,
    val title: String = "New Tab",
    val url: String = "about:blank",
    val isIncognito: Boolean = false,
    val isActive: Boolean = false,
    val lastAccessedAt: Long = System.currentTimeMillis()
)

/**
 * Passwords are stored strictly as AES-256-GCM ciphertext + IV (Base64).
 * Never store plaintext credentials in Room.
 */
@Entity(tableName = "passwords")
data class PasswordEntity(
    @PrimaryKey val id: String,
    val originDomain: String,
    val username: String,
    val encryptedPasswordBase64: String,
    val ivBase64: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "addresses")
data class AddressEntity(
    @PrimaryKey val id: String,
    val label: String = "Home",
    val fullName: String,
    val street: String,
    val city: String,
    val postalCode: String,
    val country: String,
    val phone: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)
