package com.mediasieve.app.data.storage

import android.content.Context
import android.media.MediaScannerConnection
import com.mediasieve.app.data.model.ConflictPolicy
import com.mediasieve.app.data.model.OperationAction
import com.mediasieve.app.data.model.OperationRecord
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.UUID

sealed class FileOpOutcome {
    data class Success(
        val sourcePath: String,
        val destinationPath: String,
        val sizeBytes: Long,
        val originalLastModifiedMs: Long
    ) : FileOpOutcome()

    data class Skipped(val sourcePath: String, val reason: String) : FileOpOutcome()
    data class Failure(val sourcePath: String, val message: String) : FileOpOutcome()
}

/**
 * High-speed direct filesystem operator built for MANAGE_EXTERNAL_STORAGE.
 * Preserves modification timestamps, handles filename conflicts safely, manages
 * `.nomedia` files automatically, and notifies Android MediaScanner.
 */
class FileOperationManager(
    private val trashRootDir: File,
    private val mediaScanCallback: (List<String>) -> Unit = {}
) {

    constructor(context: Context, externalRoot: File) : this(
        trashRootDir = File(externalRoot, ".MediaSieve_Trash"),
        mediaScanCallback = { paths ->
            if (paths.isNotEmpty()) {
                try {
                    MediaScannerConnection.scanFile(
                        context.applicationContext,
                        paths.toTypedArray(),
                        null,
                        null
                    )
                } catch (_: Throwable) {
                    // Ignore scanner failures if storage unmounts mid-operation
                }
            }
        }
    )

    fun moveOrCopy(
        sourceFile: File,
        targetDir: File,
        isCopy: Boolean,
        conflictPolicy: ConflictPolicy,
        ensureNoMedia: Boolean
    ): FileOpOutcome {
        if (!sourceFile.exists() || !sourceFile.isFile) {
            return FileOpOutcome.Failure(sourceFile.absolutePath, "源文件不存在")
        }
        if (!targetDir.exists() && !targetDir.mkdirs()) {
            return FileOpOutcome.Failure(sourceFile.absolutePath, "无法创建目标文件夹: ${targetDir.absolutePath}")
        }

        if (ensureNoMedia) {
            setNoMedia(targetDir, enabled = true, triggerScan = false)
        }

        // Prevent moving file onto itself
        if (sourceFile.parentFile?.canonicalPath == targetDir.canonicalPath && !isCopy) {
            return FileOpOutcome.Skipped(sourceFile.absolutePath, "文件已在目标文件夹中")
        }

        val resolvedTarget = resolveTargetFile(targetDir, sourceFile.name, conflictPolicy)
            ?: return FileOpOutcome.Skipped(sourceFile.absolutePath, "目标已存在同名文件（已跳过）")

        val originalSize = sourceFile.length()
        val originalMtime = sourceFile.lastModified()

        return try {
            if (isCopy) {
                copyFilePreservingTime(sourceFile, resolvedTarget, originalMtime)
                mediaScanCallback(listOf(resolvedTarget.absolutePath))
            } else {
                moveFilePreservingTime(sourceFile, resolvedTarget, originalMtime)
                mediaScanCallback(listOf(sourceFile.absolutePath, resolvedTarget.absolutePath))
            }
            FileOpOutcome.Success(
                sourcePath = sourceFile.absolutePath,
                destinationPath = resolvedTarget.absolutePath,
                sizeBytes = originalSize,
                originalLastModifiedMs = originalMtime
            )
        } catch (e: Exception) {
            FileOpOutcome.Failure(sourceFile.absolutePath, e.message ?: "文件操作失败")
        }
    }

    fun moveToTrash(sourceFile: File): FileOpOutcome {
        if (!sourceFile.exists() || !sourceFile.isFile) {
            return FileOpOutcome.Failure(sourceFile.absolutePath, "源文件不存在")
        }
        if (!trashRootDir.exists() && !trashRootDir.mkdirs()) {
            return FileOpOutcome.Failure(sourceFile.absolutePath, "无法创建回收站目录")
        }
        // Always ensure .nomedia inside trash so trashed files vanish from system gallery
        setNoMedia(trashRootDir, enabled = true, triggerScan = false)

        val uniqueName = "${UUID.randomUUID().toString().take(8)}_${sourceFile.name}"
        val targetFile = File(trashRootDir, uniqueName)
        val originalSize = sourceFile.length()
        val originalMtime = sourceFile.lastModified()

        return try {
            moveFilePreservingTime(sourceFile, targetFile, originalMtime)
            mediaScanCallback(listOf(sourceFile.absolutePath))
            FileOpOutcome.Success(
                sourcePath = sourceFile.absolutePath,
                destinationPath = targetFile.absolutePath,
                sizeBytes = originalSize,
                originalLastModifiedMs = originalMtime
            )
        } catch (e: Exception) {
            FileOpOutcome.Failure(sourceFile.absolutePath, e.message ?: "移入回收站失败")
        }
    }

    fun restoreFromTrash(
        trashFile: File,
        originalPath: String,
        originalLastModifiedMs: Long
    ): FileOpOutcome {
        if (!trashFile.exists()) {
            return FileOpOutcome.Failure(trashFile.absolutePath, "回收站中已找不到该文件")
        }
        val originalTarget = File(originalPath)
        val parent = originalTarget.parentFile
        if (parent != null && !parent.exists()) {
            parent.mkdirs()
        }
        val destination = resolveTargetFile(
            targetDir = parent ?: trashRootDir.parentFile ?: trashRootDir,
            desiredName = originalTarget.name,
            conflictPolicy = ConflictPolicy.AUTO_RENAME
        ) ?: return FileOpOutcome.Failure(trashFile.absolutePath, "无法解析还原路径")

        val size = trashFile.length()
        return try {
            moveFilePreservingTime(trashFile, destination, originalLastModifiedMs)
            mediaScanCallback(listOf(destination.absolutePath))
            FileOpOutcome.Success(
                sourcePath = trashFile.absolutePath,
                destinationPath = destination.absolutePath,
                sizeBytes = size,
                originalLastModifiedMs = originalLastModifiedMs
            )
        } catch (e: Exception) {
            FileOpOutcome.Failure(trashFile.absolutePath, e.message ?: "还原文件失败")
        }
    }

    fun permanentlyDelete(file: File): Boolean {
        if (!file.exists()) return true
        val deleted = runCatching { file.delete() }.getOrDefault(false)
        if (deleted) {
            mediaScanCallback(listOf(file.absolutePath))
        }
        return deleted
    }

    fun undoOperation(record: OperationRecord): FileOpOutcome {
        return when (record.action) {
            OperationAction.MOVE -> {
                val movedFile = File(record.destinationPath)
                if (!movedFile.exists()) {
                    return FileOpOutcome.Failure(record.destinationPath, "目标文件已不存在，无法撤销")
                }
                val originalFile = File(record.sourcePath)
                val parent = originalFile.parentFile
                if (parent != null && !parent.exists()) parent.mkdirs()
                val restoreTarget = resolveTargetFile(
                    targetDir = parent ?: movedFile.parentFile!!,
                    desiredName = originalFile.name,
                    conflictPolicy = ConflictPolicy.AUTO_RENAME
                ) ?: return FileOpOutcome.Failure(record.destinationPath, "无法确定撤销路径")

                try {
                    moveFilePreservingTime(movedFile, restoreTarget, record.originalLastModifiedMs)
                    mediaScanCallback(listOf(movedFile.absolutePath, restoreTarget.absolutePath))
                    FileOpOutcome.Success(
                        sourcePath = movedFile.absolutePath,
                        destinationPath = restoreTarget.absolutePath,
                        sizeBytes = record.sizeBytes,
                        originalLastModifiedMs = record.originalLastModifiedMs
                    )
                } catch (e: Exception) {
                    FileOpOutcome.Failure(record.destinationPath, e.message ?: "撤销移动失败")
                }
            }

            OperationAction.COPY -> {
                val copiedFile = File(record.destinationPath)
                if (!copiedFile.exists()) {
                    return FileOpOutcome.Success(
                        sourcePath = record.destinationPath,
                        destinationPath = record.sourcePath,
                        sizeBytes = record.sizeBytes,
                        originalLastModifiedMs = record.originalLastModifiedMs
                    )
                }
                if (permanentlyDelete(copiedFile)) {
                    FileOpOutcome.Success(
                        sourcePath = record.destinationPath,
                        destinationPath = record.sourcePath,
                        sizeBytes = record.sizeBytes,
                        originalLastModifiedMs = record.originalLastModifiedMs
                    )
                } else {
                    FileOpOutcome.Failure(record.destinationPath, "无法删除复制出的副本")
                }
            }

            OperationAction.TRASH -> {
                restoreFromTrash(
                    trashFile = File(record.destinationPath),
                    originalPath = record.sourcePath,
                    originalLastModifiedMs = record.originalLastModifiedMs
                )
            }
        }
    }

    fun setNoMedia(directory: File, enabled: Boolean, triggerScan: Boolean = true): Boolean {
        return runCatching {
            if (enabled && !directory.exists()) {
                directory.mkdirs()
            }
            val marker = File(directory, ".nomedia")
            val result = if (enabled) {
                if (marker.exists()) true else marker.createNewFile()
            } else {
                if (!marker.exists()) true else marker.delete()
            }
            if (triggerScan && directory.exists()) {
                val pathsToScan = buildList {
                    add(directory.absolutePath)
                    add(marker.absolutePath)
                    // When unhiding, rescan direct media children so system gallery picks them up
                    if (!enabled) {
                        directory.listFiles()?.take(50)?.forEach { child ->
                            if (child.isFile && !child.name.startsWith(".")) {
                                add(child.absolutePath)
                            }
                        }
                    }
                }
                mediaScanCallback(pathsToScan)
            }
            result
        }.getOrDefault(false)
    }

    fun hasNoMedia(directory: File): Boolean = File(directory, ".nomedia").exists()

    fun resolveTargetFile(
        targetDir: File,
        desiredName: String,
        conflictPolicy: ConflictPolicy
    ): File? {
        val candidate = File(targetDir, desiredName)
        if (!candidate.exists()) return candidate

        return when (conflictPolicy) {
            ConflictPolicy.SKIP -> null
            ConflictPolicy.OVERWRITE -> candidate
            ConflictPolicy.AUTO_RENAME -> {
                val dotIndex = desiredName.lastIndexOf('.')
                val baseName = if (dotIndex > 0) desiredName.substring(0, dotIndex) else desiredName
                val extSuffix = if (dotIndex > 0) desiredName.substring(dotIndex) else ""
                var counter = 1
                var nextCandidate: File
                do {
                    nextCandidate = File(targetDir, "$baseName ($counter)$extSuffix")
                    counter++
                } while (nextCandidate.exists() && counter < 10000)
                nextCandidate
            }
        }
    }

    private fun moveFilePreservingTime(source: File, target: File, originalMtime: Long) {
        if (target.exists() && target.canonicalPath != source.canonicalPath) {
            target.delete()
        }
        // Fast O(1) atomic rename on same filesystem
        if (source.renameTo(target)) {
            if (originalMtime > 0L) {
                runCatching { target.setLastModified(originalMtime) }
            }
            return
        }
        // Fallback for cross-volume moves (e.g. internal storage <-> SD card)
        copyFilePreservingTime(source, target, originalMtime)
        if (!source.delete()) {
            throw IllegalStateException("文件已复制但无法删除源文件: ${source.name}")
        }
    }

    private fun copyFilePreservingTime(source: File, target: File, originalMtime: Long) {
        FileInputStream(source).use { input ->
            FileOutputStream(target).use { output ->
                val buffer = ByteArray(128 * 1024)
                while (true) {
                    val bytesRead = input.read(buffer)
                    if (bytesRead <= 0) break
                    output.write(buffer, 0, bytesRead)
                }
                output.flush()
            }
        }
        if (originalMtime > 0L) {
            runCatching { target.setLastModified(originalMtime) }
        }
    }
}
