package com.sweep.cleaner.data

import android.content.Context
import android.content.pm.PackageManager
import android.os.Environment
import android.os.StatFs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

class FileScanner(private val context: Context, private val root: File = Environment.getExternalStorageDirectory()) {

    private val trashDir get() = File(root, ".SweepTrash/v2")

    fun getStorageOverview(): StorageOverview {
        val stat = StatFs(Environment.getExternalStorageDirectory().path)
        val total = stat.totalBytes
        val free = stat.availableBytes
        return StorageOverview(totalBytes = total, usedBytes = total - free, freeBytes = free)
    }

    suspend fun scanClutter(rules: CleanupRules): List<ClutterFile> = withContext(Dispatchers.IO) {
        val scanDirs = listOf(
            File(root, "Download"),
            File(root, "Documents"),
            File(root, "Pictures/Screenshots"),
            File(root, "Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Images"),
            File(root, "Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Documents")
        ).filter { it.exists() && it.isDirectory }

        val results = mutableListOf<ClutterFile>()
        val hashIndex = mutableMapOf<String, File>()
        val now = System.currentTimeMillis()
        val keepers = mutableSetOf<File>()
        for (dir in scanDirs) {
            dir.walkTopDown().maxDepth(3).onEnter {
                !it.isHidden && it.canonicalFile == it
            }.forEach { file ->
                if (!file.isFile || file.isHidden || !file.canRead() || file.canonicalFile != file) return@forEach
                val ext = file.extension.lowercase()
                val modified = file.lastModified()
                val size = file.length()
                if (modified <= 0 || size <= 0) return@forEach
                val age = TimeUnit.MILLISECONDS.toDays(now - modified).toInt().coerceAtLeast(0)
                val folder = "/" + file.parentFile!!.relativeTo(root).path
                val category = when (ext) {
                    "apk" -> ClutterCategory.APK
                    "pdf" -> ClutterCategory.PDF
                    "jpg", "jpeg", "png", "webp" -> ClutterCategory.PHOTO
                    else -> return@forEach
                }
                val limit = if (ext == "pdf") 50 else 25
                val hash = if (rules.flagDuplicates && ext != "apk" && size <= limit * 1048576L)
                    sha256(file) else null
                if (file.lastModified() != modified || file.length() != size) return@forEach
                val keeper = hash?.let { hashIndex.putIfAbsent(it, file) }
                val reason = when {
                    keeper != null -> {
                        keepers.add(keeper)
                        "Identical copy · Keep /" + keeper.relativeTo(root).path
                    }
                    ext == "apk" && rules.flagInstalledApks && isApkAlreadyInstalled(file) ->
                        "App installed · Check version before removing"
                    ext == "pdf" && age >= rules.pdfInactivityDays -> "Last modified $age days ago"
                    category == ClutterCategory.PHOTO && rules.flagScreenshots &&
                        folder.startsWith("/Pictures/Screenshots") && age >= 14 -> "Screenshot · $age days old"
                    else -> return@forEach
                }
                results += ClutterFile(file.path, file, file.name, folder, category, size,
                    age, reason, keeper != null, modified, keeper)
            }
        }
        results.filterNot { it.file in keepers }.sortedByDescending { it.sizeBytes }
    }

    private fun unchanged(file: File, size: Long, modified: Long) =
        file.canonicalFile == file && file.isFile && file.length() == size && file.lastModified() == modified

    private fun move(source: File, destination: File) {
        require(destination.canonicalFile == destination && !destination.exists())
        java.nio.file.Files.createDirectories(destination.parentFile!!.toPath())
        java.nio.file.Files.move(source.toPath(), destination.toPath())
    }

    suspend fun moveToTrash(files: List<ClutterFile>) = withContext(Dispatchers.IO) {
        files.count { item ->
            runCatching {
                item.keeper?.let {
                    require(it.isFile && it.canonicalFile == it && it.length() == item.sizeBytes)
                    require(sha256(it)?.let { digest -> digest == sha256(item.file) } == true)
                }
                require(unchanged(item.file, item.sizeBytes, item.modified))
                val batch = File(trashDir, java.util.UUID.randomUUID().toString())
                move(item.file, File(batch, item.file.relativeTo(root).path))
            }.isSuccess
        }
    }

    suspend fun listTrash() = withContext(Dispatchers.IO) {
        require(trashDir.canonicalFile == trashDir)
        trashDir.walkTopDown().maxDepth(14).onEnter { it.canonicalFile == it }
            .filter { it.isFile && it.canonicalFile == it }
            .mapNotNull { file ->
                val parts = file.relativeTo(trashDir).path.split('/')
                if (parts.size < 3 || runCatching { java.util.UUID.fromString(parts.first()) }.isFailure)
                    return@mapNotNull null
                val path = parts.drop(1).joinToString("/")
                if (listOf("Download/", "Documents/", "Pictures/Screenshots/",
                    "Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Images/",
                    "Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Documents/")
                    .none { path.startsWith(it) }) return@mapNotNull null
                TrashItem(file, File(root, path), file.length(), file.lastModified())
            }.toList()
    }

    suspend fun deleteConfirmed(confirmed: List<TrashItem>): Int = withContext(Dispatchers.IO) {
        confirmed.count { item ->
            try {
                require(item.file.toPath().normalize().startsWith(trashDir.toPath()))
                resolve(item, false)
                true
            } catch (_: java.io.IOException) {
                false
            } catch (_: SecurityException) {
                false
            } catch (_: IllegalArgumentException) {
                false
            }
        }
    }

    suspend fun resolve(item: TrashItem, restore: Boolean) = withContext(Dispatchers.IO) {
        require(unchanged(item.file, item.size, item.modified))
        if (restore) move(item.file, item.original)
        else java.nio.file.Files.delete(item.file.toPath())
    }

    private fun isApkAlreadyInstalled(apkFile: File): Boolean {
        return try {
            val pm = context.packageManager
            val archiveInfo = pm.getPackageArchiveInfo(apkFile.absolutePath, 0) ?: return false
            pm.getPackageInfo(archiveInfo.packageName, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        } catch (_: Exception) {
            false
        }
    }

    private fun sha256(file: File): String? {
        return try {
            val digest = MessageDigest.getInstance("SHA-256")
            FileInputStream(file).use { fis ->
                val buf = ByteArray(8192)
                var read = fis.read(buf)
                while (read > 0) {
                    digest.update(buf, 0, read)
                    read = fis.read(buf)
                }
            }
            digest.digest().joinToString("") { "%02x".format(it) }
        } catch (_: Exception) {
            null
        }
    }
}
