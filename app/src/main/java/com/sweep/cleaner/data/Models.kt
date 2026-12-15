package com.sweep.cleaner.data

import java.io.File

enum class ClutterCategory(val label: String) {
    APK("APKs"),
    PDF("PDFs"),
    PHOTO("Photos"),
    DUPLICATE("Duplicates")
}

data class ClutterFile(
    val id: String,
    val file: File,
    val name: String,
    val folderDisplay: String,
    val category: ClutterCategory,
    val sizeBytes: Long,
    val daysOld: Int,
    val reason: String,
    val isDuplicate: Boolean = false,
    val modified: Long = file.lastModified(),
    val keeper: File? = null
)

data class CleanupRules(
    val flagInstalledApks: Boolean = true,
    val pdfInactivityDays: Int = 30,
    val flagDuplicates: Boolean = true,
    val flagScreenshots: Boolean = true
)

data class StorageOverview(
    val totalBytes: Long = 0L,
    val usedBytes: Long = 0L,
    val freeBytes: Long = 0L
)

data class TrashItem(val file: File, val original: File, val size: Long, val modified: Long)
