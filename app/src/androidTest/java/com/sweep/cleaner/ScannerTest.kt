package com.sweep.cleaner

import androidx.test.platform.app.InstrumentationRegistry
import com.sweep.cleaner.data.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.util.UUID

class ScannerTest {
    @Test fun safeReview() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val root = File(context.cacheDir, UUID.randomUUID().toString())
        val folder = File(root, "Download")
        check(folder.mkdirs())
        try {
            val scanner = FileScanner(context, root)
            val a = File(folder, "a.pdf").apply { writeText("first") }
            val b = File(folder, "a(1).pdf").apply { writeText("other") }
            assertTrue(scanner.scanClutter(CleanupRules()).isEmpty())
            b.writeText(a.readText())
            assertTrue(scanner.scanClutter(CleanupRules(flagDuplicates = false)).isEmpty())
            val copy = scanner.scanClutter(CleanupRules()).single()
            copy.file.appendText("changed")
            assertEquals(0, scanner.moveToTrash(listOf(copy)))
            copy.file.writeText("first")
            val current = scanner.scanClutter(CleanupRules()).single()
            assertEquals(1, scanner.moveToTrash(listOf(current)))
            assertTrue(current.keeper!!.exists())
            val item = scanner.listTrash().single()
            item.original.writeText("replacement")
            assertTrue(runCatching { scanner.resolve(item, true) }.isFailure)
            assertEquals("replacement", item.original.readText())
            check(item.original.delete())
            scanner.resolve(item, true)
            assertEquals("first", item.original.readText())
            assertTrue(scanner.listTrash().isEmpty())
            fun fixture(name: String): File {
                val path = File(root, ".SweepTrash/v2/${UUID.randomUUID()}/Download/$name")
                check(path.parentFile!!.mkdirs())
                path.writeText("test")
                return path
            }
            val unchanged = fixture("one.pdf")
            val changed = fixture("two.pdf")
            val confirmed = scanner.listTrash()
            changed.appendText("updated")
            val later = fixture("three.pdf")
            assertEquals(1, scanner.deleteConfirmed(confirmed))
            assertFalse(unchanged.exists())
            assertTrue(changed.exists() && later.exists())
            assertEquals(2, scanner.deleteConfirmed(scanner.listTrash()))
            assertTrue(scanner.listTrash().isEmpty())
        } finally {
            root.deleteRecursively()
        }
        Unit
    }
}
