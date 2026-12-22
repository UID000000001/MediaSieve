package com.mediasieve.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.FileCopy
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mediasieve.app.data.db.PinnedFolderEntity
import com.mediasieve.app.data.db.RecentFolderEntity
import com.mediasieve.app.data.model.FolderSummary
import com.mediasieve.app.data.storage.DirectoryEntry
import java.io.File

private data class QuickDestItem(
    val path: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val tag: String
)

/**
 * Dedicated Cross-Folder Move / Copy sheet so users can transfer media directly
 * between ANY two folders on their phone (e.g., 微信图片 -> QQ图片, Download -> Telegram)
 * without having to create a permanent Category target first.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CrossFolderTransferSheet(
    itemCount: Int,
    currentFolderPath: String?,
    defaultCopyMode: Boolean,
    pinnedFolders: List<PinnedFolderEntity>,
    quickFolders: List<FolderSummary>,
    recentFolders: List<RecentFolderEntity>,
    storageRootPath: String,
    onListChildren: suspend (String, Boolean) -> List<DirectoryEntry>,
    onCreateSubfolder: suspend (String, String) -> File?,
    onExecuteTransfer: (targetDirPath: String, isCopy: Boolean, ensureNoMedia: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colors = MaterialTheme.colorScheme

    var isCopyMode by remember { mutableStateOf(defaultCopyMode) }
    var ensureNoMedia by remember { mutableStateOf(false) }
    var showFullFolderBrowser by remember { mutableStateOf(false) }

    if (showFullFolderBrowser) {
        FolderPickerDialog(
            title = if (isCopyMode) "选择复制目标文件夹 ($itemCount 项)" else "选择移动目标文件夹 ($itemCount 项)",
            initialPath = storageRootPath,
            storageRootPath = storageRootPath,
            showPinToHomeOption = false,
            onListChildren = onListChildren,
            onCreateSubfolder = onCreateSubfolder,
            onConfirmPath = { pickedPath ->
                showFullFolderBrowser = false
                onExecuteTransfer(pickedPath, isCopyMode, ensureNoMedia)
                onDismiss()
            },
            onDismiss = { showFullFolderBrowser = false }
        )
    }

    // Deduplicate quick destination candidates and exclude the current folder itself
    val quickTargets = remember(currentFolderPath, pinnedFolders, quickFolders, recentFolders) {
        val seen = HashSet<String>()
        if (!currentFolderPath.isNullOrBlank()) {
            seen.add(File(currentFolderPath).absolutePath)
        }
        val list = ArrayList<QuickDestItem>()
        pinnedFolders.forEach { p ->
            val abs = File(p.path).absolutePath
            if (seen.add(abs)) {
                list.add(
                    QuickDestItem(
                        path = abs,
                        title = p.displayName,
                        subtitle = abs.removePrefix(storageRootPath).ifBlank { abs },
                        icon = Icons.Rounded.PushPin,
                        tag = "已固定"
                    )
                )
            }
        }
        quickFolders.forEach { q ->
            val abs = File(q.path).absolutePath
            if (seen.add(abs)) {
                list.add(
                    QuickDestItem(
                        path = abs,
                        title = q.displayName,
                        subtitle = abs.removePrefix(storageRootPath).ifBlank { abs },
                        icon = Icons.Rounded.Folder,
                        tag = "相册常用"
                    )
                )
            }
        }
        recentFolders.forEach { r ->
            val abs = File(r.path).absolutePath
            if (seen.add(abs)) {
                list.add(
                    QuickDestItem(
                        path = abs,
                        title = r.displayName,
                        subtitle = abs.removePrefix(storageRootPath).ifBlank { abs },
                        icon = Icons.Rounded.History,
                        tag = "最近使用"
                    )
                )
            }
        }
        list
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface.copy(alpha = 0.98f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column {
                Text(
                    text = "跨文件夹转移（已选 $itemCount 项）",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = "可直接移动或复制到微信图片、QQ图片或手机任意文件夹，并支持一键撤销",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            }

            // Explicit Move vs Copy Segmented Picker
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ModeOptionTile(
                    title = "移动到目录",
                    subtitle = "原文件夹不再保留",
                    icon = Icons.AutoMirrored.Rounded.DriveFileMove,
                    selected = !isCopyMode,
                    onClick = { isCopyMode = false },
                    modifier = Modifier.weight(1f)
                )
                ModeOptionTile(
                    title = "复制到目录",
                    subtitle = "原文件夹保留副本",
                    icon = Icons.Rounded.FileCopy,
                    selected = isCopyMode,
                    onClick = { isCopyMode = true },
                    modifier = Modifier.weight(1f)
                )
            }

            // Primary CTA: Browse ANY folder on storage
            Button(
                onClick = { showFullFolderBrowser = true },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isCopyMode) "浏览手机存储 · 复制到任意文件夹" else "浏览手机存储 · 移动到任意文件夹",
                    fontWeight = FontWeight.SemiBold
                )
            }

            // Optional .nomedia switch
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surfaceVariant)
                    .clickable { ensureNoMedia = !ensureNoMedia }
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(checked = ensureNoMedia, onCheckedChange = { ensureNoMedia = it })
                Text(
                    text = "同时在目标文件夹写入 .nomedia（防止系统相册扫描）",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurface
                )
            }

            if (quickTargets.isNotEmpty()) {
                HorizontalDivider(color = colors.outlineVariant)
                Text(
                    text = "快捷目标文件夹（点选即${if (isCopyMode) "复制" else "移动"}）",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(quickTargets, key = { it.path }) { target ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.surfaceVariant)
                                .clickable {
                                    onExecuteTransfer(target.path, isCopyMode, ensureNoMedia)
                                    onDismiss()
                                }
                                .padding(horizontal = 12.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = target.icon,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = target.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = target.tag,
                                        fontSize = 10.sp,
                                        color = colors.primary,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(colors.primaryContainer)
                                            .padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                                Text(
                                    text = target.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeOptionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) colors.primaryContainer else colors.surfaceVariant)
            .border(
                width = if (selected) 1.5.dp else 0.dp,
                color = if (selected) colors.primary else Color.Transparent,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) colors.primary else colors.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = if (selected) colors.onPrimaryContainer else colors.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) colors.onPrimaryContainer.copy(alpha = 0.8f) else colors.onSurfaceVariant
            )
        }
    }
}
