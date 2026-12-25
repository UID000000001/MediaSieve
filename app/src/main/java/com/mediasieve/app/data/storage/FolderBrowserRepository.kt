package com.mediasieve.app.data.storage

import android.os.Environment
import com.mediasieve.app.data.model.FolderSummary
import java.io.File

data class DirectoryEntry(
    val path: String,
    val name: String,
    val childDirCount: Int,
    val directMediaCount: Int,
    val hasNoMedia: Boolean
)

class FolderBrowserRepository {

    val storageRoot: File
        get() = Environment.getExternalStorageDirectory()

    /**
     * Discovers popular notoriously messy Android folders that exist on the device
     * and counts their immediate media files.
     */
    fun discoverQuickFolders(): List<FolderSummary> {
        val root = storageRoot
        val candidates = listOf(
            Triple("Download", "下载目录 (Download)", "浏览器/网盘/杂项下载"),
            Triple("Pictures", "图片根目录 (Pictures)", "应用保存的图片与杂图"),
            Triple("DCIM/Camera", "系统相机 (DCIM/Camera)", "拍照与录像混合目录"),
            Triple("Pictures/Screenshots", "系统截屏 (Screenshots)", "屏幕截图目录"),
            Triple("DCIM/Screenshots", "相册截屏 (DCIM/Screenshots)", "屏幕截图目录"),
            Triple("Pictures/WeiXin", "微信图片 (WeiXin)", "微信保存的图片和表情"),
            Triple("Download/WeiXin", "微信下载 (Download/WeiXin)", "微信保存的文件与视频"),
            Triple("Pictures/QQ", "QQ 图片 (Pictures/QQ)", "QQ 保存的杂图与表情包"),
            Triple("Tencent/QQ_Images", "QQ 图像缓存", "QQ 图片目录"),
            Triple("Pictures/Telegram", "Telegram 图片", "Telegram 下载的图片"),
            Triple("Movies/Telegram", "Telegram 视频", "Telegram 下载的视频"),
            Triple("Download/Telegram", "Telegram 下载", "Telegram 混合下载目录"),
            Triple("Movies", "视频目录 (Movies)", "录屏、剪辑与下载视频")
        )

        return candidates.mapNotNull { (relPath, title, subtitle) ->
            val dir = File(root, relPath)
            if (dir.exists() && dir.isDirectory && dir.canRead()) {
                val count = countDirectMedia(dir)
                FolderSummary(
                    path = dir.absolutePath,
                    displayName = title,
                    subtitle = subtitle,
                    mediaCount = count,
                    hasNoMedia = File(dir, ".nomedia").exists()
                )
            } else {
                null
            }
        }.sortedByDescending { it.mediaCount }
    }

    fun listSubdirectories(parentPath: String, showHidden: Boolean = false): List<DirectoryEntry> {
        val dir = File(parentPath)
        if (!dir.exists() || !dir.isDirectory) return emptyList()
        val children = dir.listFiles() ?: return emptyList()

        return children
            .filter { child ->
                child.isDirectory &&
                    child.canRead() &&
                    child.name != ".MediaSieve_Trash" &&
                    (showHidden || !child.name.startsWith("."))
            }
            .sortedBy { it.name.lowercase() }
            .map { sub ->
                val subChildren = sub.listFiles().orEmpty()
                val dirCount = subChildren.count { it.isDirectory && (showHidden || !it.name.startsWith(".")) }
                val mediaCount = subChildren.count { MediaMetadataExtractor.isSupportedMediaFile(it) }
                DirectoryEntry(
                    path = sub.absolutePath,
                    name = sub.name,
                    childDirCount = dirCount,
                    directMediaCount = mediaCount,
                    hasNoMedia = File(sub, ".nomedia").exists()
                )
            }
    }

    fun createSubfolder(parentPath: String, folderName: String): File? {
        val cleanName = folderName.trim().replace("/", "_").replace("\\", "_")
        if (cleanName.isEmpty()) return null
        val target = File(parentPath, cleanName)
        return if (target.exists() || target.mkdirs()) target else null
    }

    /**
     * Collects all supported image & video files in [folderPath].
     * Always skips `.MediaSieve_Trash` and `Android/data` system noise.
     */
    fun collectMediaFiles(folderPath: String, includeSubfolders: Boolean): List<File> {
        val root = File(folderPath)
        if (!root.exists() || !root.isDirectory) return emptyList()

        val result = ArrayList<File>(256)
        if (!includeSubfolders) {
            root.listFiles()?.forEach { file ->
                if (MediaMetadataExtractor.isSupportedMediaFile(file)) {
                    result.add(file)
                }
            }
            return result
        }

        val queue = ArrayDeque<File>()
        queue.add(root)
        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            val files = current.listFiles() ?: continue
            for (child in files) {
                if (child.isDirectory) {
                    val n = child.name
                    if (n != ".MediaSieve_Trash" && !n.startsWith(".") &&
                        !(current.name == "Android" && (n == "data" || n == "obb"))
                    ) {
                        queue.add(child)
                    }
                } else if (MediaMetadataExtractor.isSupportedMediaFile(child)) {
                    result.add(child)
                }
            }
        }
        return result
    }

    /**
     * Scans common media roots (DCIM, Pictures, Movies, Download, Tencent) up to 2 levels deep
     * to discover existing user albums/folders containing media files for one-click category import.
     */
    fun discoverExistingMediaFolders(): List<DirectoryEntry> {
        val root = storageRoot
        val scanRoots = listOf("DCIM", "Pictures", "Movies", "Download", "Tencent")
        val seen = LinkedHashSet<String>()
        val results = ArrayList<DirectoryEntry>()

        fun inspectDir(dir: File, depth: Int) {
            if (!dir.exists() || !dir.isDirectory || !dir.canRead()) return
            val name = dir.name
            if (name == ".MediaSieve_Trash" || name.startsWith(".") || name == "Android") return
            val canonical = runCatching { dir.canonicalPath }.getOrElse { dir.absolutePath }
            if (!seen.add(canonical)) return

            val children = dir.listFiles().orEmpty()
            val mediaCount = children.count { MediaMetadataExtractor.isSupportedMediaFile(it) }
            val childDirs = children.filter { it.isDirectory && !it.name.startsWith(".") && it.name != ".MediaSieve_Trash" }
            if (mediaCount > 0) {
                results.add(
                    DirectoryEntry(
                        path = dir.absolutePath,
                        name = dir.name,
                        childDirCount = childDirs.size,
                        directMediaCount = mediaCount,
                        hasNoMedia = File(dir, ".nomedia").exists()
                    )
                )
            }
            if (depth < 2) {
                childDirs.forEach { inspectDir(it, depth + 1) }
            }
        }

        scanRoots.forEach { rel ->
            inspectDir(File(root, rel), 0)
        }
        return results.sortedByDescending { it.directMediaCount }
    }

    fun countDirectMedia(dir: File): Int {
        return dir.listFiles()?.count { MediaMetadataExtractor.isSupportedMediaFile(it) } ?: 0
    }
}
