package com.mediasieve.app

import com.mediasieve.app.data.model.ConflictPolicy
import com.mediasieve.app.data.model.OperationAction
import com.mediasieve.app.data.model.OperationRecord
import com.mediasieve.app.data.storage.FileOpOutcome
import com.mediasieve.app.data.storage.FileOperationManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class FileOperationManagerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `move file preserves timestamp, creates nomedia, and supports undo`() {
        val sourceDir = tempFolder.newFolder("messy")
        val targetDir = File(tempFolder.root, "private_vault")
        val trashDir = File(tempFolder.root, ".MediaSieve_Trash")
        val ops = FileOperationManager(trashDir)

        val src = File(sourceDir, "secret.jpg").apply {
            writeText("image-binary-content")
            setLastModified(1_700_000_000_000L)
        }

        val outcome = ops.moveOrCopy(
            sourceFile = src,
            targetDir = targetDir,
            isCopy = false,
            conflictPolicy = ConflictPolicy.AUTO_RENAME,
            ensureNoMedia = true
        )

        assertTrue(outcome is FileOpOutcome.Success)
        val success = outcome as FileOpOutcome.Success
        val destFile = File(success.destinationPath)
        assertFalse(src.exists())
        assertTrue(destFile.exists())
        assertEquals("image-binary-content", destFile.readText())
        assertTrue(ops.hasNoMedia(targetDir))
        assertEquals(1_700_000_000_000L, destFile.lastModified())

        // Undo move
        val undoRecord = OperationRecord(
            batchId = "b1",
            action = OperationAction.MOVE,
            sourcePath = success.sourcePath,
            destinationPath = success.destinationPath,
            categoryName = "私密收藏",
            sizeBytes = success.sizeBytes,
            originalLastModifiedMs = success.originalLastModifiedMs,
            timestampMs = System.currentTimeMillis()
        )
        val undoOutcome = ops.undoOperation(undoRecord)
        assertTrue(undoOutcome is FileOpOutcome.Success)
        assertTrue(src.exists())
        assertFalse(destFile.exists())
    }

    @Test
    fun `handles conflict policies AUTO_RENAME, SKIP, and OVERWRITE`() {
        val sourceDir = tempFolder.newFolder("src")
        val targetDir = tempFolder.newFolder("dst")
        val ops = FileOperationManager(File(tempFolder.root, ".Trash"))

        File(targetDir, "dup.png").writeText("existing")

        val src1 = File(sourceDir, "dup.png").apply { writeText("new-1") }
        val skipped = ops.moveOrCopy(src1, targetDir, isCopy = true, ConflictPolicy.SKIP, ensureNoMedia = false)
        assertTrue(skipped is FileOpOutcome.Skipped)
        assertEquals("existing", File(targetDir, "dup.png").readText())

        val renamed = ops.moveOrCopy(src1, targetDir, isCopy = true, ConflictPolicy.AUTO_RENAME, ensureNoMedia = false)
        assertTrue(renamed is FileOpOutcome.Success)
        val renamedFile = File((renamed as FileOpOutcome.Success).destinationPath)
        assertEquals("dup (1).png", renamedFile.name)
        assertEquals("new-1", renamedFile.readText())

        val overwritten = ops.moveOrCopy(src1, targetDir, isCopy = true, ConflictPolicy.OVERWRITE, ensureNoMedia = false)
        assertTrue(overwritten is FileOpOutcome.Success)
        assertEquals("new-1", File(targetDir, "dup.png").readText())
    }

    @Test
    fun `trash creates nomedia and restores cleanly to original folder`() {
        val sourceDir = tempFolder.newFolder("downloads")
        val trashDir = File(tempFolder.root, ".MediaSieve_Trash")
        val ops = FileOperationManager(trashDir)

        val src = File(sourceDir, "video.mp4").apply {
            writeText("mp4-bytes")
            setLastModified(1_690_000_000_000L)
        }

        val trashed = ops.moveToTrash(src) as FileOpOutcome.Success
        assertFalse(src.exists())
        assertTrue(File(trashed.destinationPath).exists())
        assertTrue(ops.hasNoMedia(trashDir))

        val restored = ops.restoreFromTrash(
            trashFile = File(trashed.destinationPath),
            originalPath = trashed.sourcePath,
            originalLastModifiedMs = trashed.originalLastModifiedMs
        ) as FileOpOutcome.Success

        assertTrue(File(restored.destinationPath).exists())
        assertEquals(src.absolutePath, restored.destinationPath)
        assertFalse(File(trashed.destinationPath).exists())
        assertEquals("mp4-bytes", File(restored.destinationPath).readText())
    }

    @Test
    fun `setNoMedia creates and deletes nomedia file`() {
        val dir = tempFolder.newFolder("memes")
        val ops = FileOperationManager(File(tempFolder.root, ".Trash"))

        assertFalse(ops.hasNoMedia(dir))
        assertTrue(ops.setNoMedia(dir, enabled = true))
        assertTrue(ops.hasNoMedia(dir))
        assertTrue(ops.setNoMedia(dir, enabled = false))
        assertFalse(ops.hasNoMedia(dir))
    }
}
