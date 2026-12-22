package com.mediasieve.app.data.model

enum class OperationAction(val displayName: String) {
    MOVE("移动"),
    COPY("复制"),
    TRASH("移入回收站")
}

enum class ConflictPolicy(val displayName: String, val description: String) {
    AUTO_RENAME("自动重命名 (推荐)", "若目标已有同名文件，自动添加 (1)、(2) 后缀"),
    SKIP("跳过冲突文件", "保留原位，不覆盖目标目录已有文件"),
    OVERWRITE("覆盖目标文件", "用新文件替换目标目录中的同名文件")
}

data class TrashEntry(
    val id: Long = 0L,
    val originalPath: String,
    val trashPath: String,
    val fileName: String,
    val mediaType: MediaType,
    val sizeBytes: Long,
    val originalLastModifiedMs: Long,
    val deletedAtMs: Long
)

data class OperationRecord(
    val id: Long = 0L,
    val batchId: String,
    val action: OperationAction,
    val sourcePath: String,
    val destinationPath: String,
    val categoryName: String,
    val sizeBytes: Long,
    val originalLastModifiedMs: Long,
    val timestampMs: Long,
    val undone: Boolean = false
)

data class FolderSummary(
    val path: String,
    val displayName: String,
    val subtitle: String,
    val mediaCount: Int,
    val hasNoMedia: Boolean = false
)
