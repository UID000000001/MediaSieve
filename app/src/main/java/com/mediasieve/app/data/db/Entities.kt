package com.mediasieve.app.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.mediasieve.app.data.model.AiSignals
import com.mediasieve.app.data.model.CategoryTarget
import com.mediasieve.app.data.model.MediaType
import com.mediasieve.app.data.model.OperationAction
import com.mediasieve.app.data.model.OperationRecord
import com.mediasieve.app.data.model.SwipeDirection
import com.mediasieve.app.data.model.TrashEntry

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val disguisedName: String,
    val targetPath: String,
    val iconKey: String,
    val colorHex: Long,
    val createNoMedia: Boolean,
    val isPrivate: Boolean,
    val sortOrder: Int,
    val gestureDirection: String? = null
) {
    fun toModel(): CategoryTarget = CategoryTarget(
        id = id,
        name = name,
        disguisedName = disguisedName,
        targetPath = targetPath,
        iconKey = iconKey,
        colorHex = colorHex,
        createNoMedia = createNoMedia,
        isPrivate = isPrivate,
        sortOrder = sortOrder,
        gestureDirection = gestureDirection?.let { runCatching { SwipeDirection.valueOf(it) }.getOrNull() }
    )

    companion object {
        fun fromModel(model: CategoryTarget): CategoryEntity = CategoryEntity(
            id = model.id,
            name = model.name,
            disguisedName = model.disguisedName,
            targetPath = model.targetPath,
            iconKey = model.iconKey,
            colorHex = model.colorHex,
            createNoMedia = model.createNoMedia,
            isPrivate = model.isPrivate,
            sortOrder = model.sortOrder,
            gestureDirection = model.gestureDirection?.name
        )
    }
}

@Entity(tableName = "ai_cache")
data class AiAnalysisEntity(
    @PrimaryKey val filePath: String,
    val fileSize: Long,
    val lastModifiedMs: Long,
    val labelsJoined: String,
    val faceCount: Int,
    val textCharCount: Int,
    val isAnimeStyle: Boolean,
    val hasHeavyText: Boolean,
    val hasScenery: Boolean,
    val hasSensitiveHint: Boolean,
    val analyzedAt: Long,
    val visualAnalyzed: Boolean = false,
    val mlKitAnalyzed: Boolean = true,
    val visualAnimeScore: Float = 0f,
    val visualScreenshotScore: Float = 0f,
    val visualPhotoScore: Float = 0f,
    val visualTagsJoined: String = ""
) {
    fun toSignals(): AiSignals = AiSignals(
        labels = labelsJoined.split("|").filter { it.isNotBlank() },
        faceCount = faceCount,
        textCharCount = textCharCount,
        isAnimeStyle = isAnimeStyle,
        hasHeavyText = hasHeavyText,
        hasScenery = hasScenery,
        hasSensitiveHint = hasSensitiveHint,
        analyzedAt = analyzedAt,
        visualAnalyzed = visualAnalyzed,
        mlKitAnalyzed = mlKitAnalyzed,
        visualAnimeScore = visualAnimeScore,
        visualScreenshotScore = visualScreenshotScore,
        visualPhotoScore = visualPhotoScore,
        visualTags = visualTagsJoined.split("|").filter { it.isNotBlank() }
    )

    companion object {
        fun fromSignals(
            path: String,
            size: Long,
            lastModified: Long,
            signals: AiSignals
        ): AiAnalysisEntity = AiAnalysisEntity(
            filePath = path,
            fileSize = size,
            lastModifiedMs = lastModified,
            labelsJoined = signals.labels.joinToString("|"),
            faceCount = signals.faceCount,
            textCharCount = signals.textCharCount,
            isAnimeStyle = signals.isAnimeStyle,
            hasHeavyText = signals.hasHeavyText,
            hasScenery = signals.hasScenery,
            hasSensitiveHint = signals.hasSensitiveHint,
            analyzedAt = signals.analyzedAt,
            visualAnalyzed = signals.visualAnalyzed,
            mlKitAnalyzed = signals.mlKitAnalyzed,
            visualAnimeScore = signals.visualAnimeScore,
            visualScreenshotScore = signals.visualScreenshotScore,
            visualPhotoScore = signals.visualPhotoScore,
            visualTagsJoined = signals.visualTags.joinToString("|")
        )
    }
}

@Entity(tableName = "trash_entries")
data class TrashEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val originalPath: String,
    val trashPath: String,
    val fileName: String,
    val mediaType: String,
    val sizeBytes: Long,
    val originalLastModifiedMs: Long,
    val deletedAtMs: Long
) {
    fun toModel(): TrashEntry = TrashEntry(
        id = id,
        originalPath = originalPath,
        trashPath = trashPath,
        fileName = fileName,
        mediaType = runCatching { MediaType.valueOf(mediaType) }.getOrDefault(MediaType.IMAGE),
        sizeBytes = sizeBytes,
        originalLastModifiedMs = originalLastModifiedMs,
        deletedAtMs = deletedAtMs
    )
}

@Entity(tableName = "operation_records")
data class OperationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val batchId: String,
    val action: String,
    val sourcePath: String,
    val destinationPath: String,
    val categoryName: String,
    val sizeBytes: Long,
    val originalLastModifiedMs: Long,
    val timestampMs: Long,
    val undone: Boolean = false
) {
    fun toModel(): OperationRecord = OperationRecord(
        id = id,
        batchId = batchId,
        action = runCatching { OperationAction.valueOf(action) }.getOrDefault(OperationAction.MOVE),
        sourcePath = sourcePath,
        destinationPath = destinationPath,
        categoryName = categoryName,
        sizeBytes = sizeBytes,
        originalLastModifiedMs = originalLastModifiedMs,
        timestampMs = timestampMs,
        undone = undone
    )
}

@Entity(tableName = "recent_folders")
data class RecentFolderEntity(
    @PrimaryKey val path: String,
    val displayName: String,
    val lastOpenedMs: Long,
    val includeSubfolders: Boolean
)

@Entity(tableName = "pinned_folders")
data class PinnedFolderEntity(
    @PrimaryKey val path: String,
    val displayName: String,
    val includeSubfolders: Boolean,
    val pinnedAtMs: Long,
    val sortOrder: Int = 0
)
