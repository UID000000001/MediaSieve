package com.mediasieve.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mediasieve.app.data.model.CategoryTarget
import com.mediasieve.app.data.storage.CategoryFolderHelper
import com.mediasieve.app.data.storage.CategoryFolderStatus
import com.mediasieve.app.data.storage.DirectoryEntry
import com.mediasieve.app.ui.components.BatchImportFoldersDialog
import com.mediasieve.app.ui.components.CategoryEditorDialog
import com.mediasieve.app.ui.components.FolderPickerDialog
import com.mediasieve.app.ui.theme.AmberAccent
import com.mediasieve.app.ui.theme.CategoryIcons
import com.mediasieve.app.ui.theme.LocalAppVisualContext
import com.mediasieve.app.ui.theme.RoseDanger
import com.mediasieve.app.ui.theme.VioletSecondary
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriesScreen(
    categories: List<CategoryTarget>,
    discreetMode: Boolean,
    disguisePrivateNames: Boolean,
    storageRootPath: String,
    defaultCategoryRootPath: String,
    hasCustomDefaultRoot: Boolean,
    onBack: () -> Unit,
    onSaveCategory: (CategoryTarget) -> Unit,
    onRebindCategoryFolder: (CategoryTarget, String, Boolean) -> Unit,
    onImportExistingFolders: (List<String>) -> Unit,
    onRemoveUnusedEmptyDefaults: (List<Long>) -> Unit,
    onSetDefaultCategoryRoot: (String) -> Unit,
    onDeleteCategory: (CategoryTarget) -> Unit,
    onToggleNoMedia: (CategoryTarget) -> Unit,
    onMoveOrder: (Int, Int) -> Unit,
    onOpenCategoryFolder: (CategoryTarget) -> Unit,
    onDiscoverExistingMediaFolders: suspend () -> List<DirectoryEntry>,
    onInspectStatuses: suspend (List<CategoryTarget>) -> Map<Long, CategoryFolderStatus>,
    onCountDirectMedia: suspend (String) -> Int,
    onListChildren: suspend (String, Boolean) -> List<DirectoryEntry>,
    onCreateSubfolder: suspend (String, String) -> File?
) {
    val colors = MaterialTheme.colorScheme
    val visual = LocalAppVisualContext.current
    val scope = rememberCoroutineScope()

    var editingCategory by remember { mutableStateOf<CategoryTarget?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<CategoryTarget?>(null) }

    // Quick "换目录" state
    var rebindingCategory by remember { mutableStateOf<CategoryTarget?>(null) }
    var pendingMigrationInfo by remember { mutableStateOf<Triple<CategoryTarget, String, Int>?>(null) }

    // Batch import existing albums / subfolders state
    var albumCandidates by remember { mutableStateOf<List<DirectoryEntry>?>(null) }
    var showPickParentForSubfolders by remember { mutableStateOf(false) }
    var subfolderImportTitle by remember { mutableStateOf("") }
    var subfolderCandidates by remember { mutableStateOf<List<DirectoryEntry>?>(null) }

    // Default root folder picker & empty preset cleanup
    var showDefaultRootPicker by remember { mutableStateOf(false) }
    var showCleanEmptyConfirm by remember { mutableStateOf(false) }

    // Live folder existence & media counts per category
    var folderStatuses by remember { mutableStateOf<Map<Long, CategoryFolderStatus>>(emptyMap()) }
    LaunchedEffect(categories) {
        folderStatuses = onInspectStatuses(categories)
    }

    val alreadyBoundNormalized = remember(categories) {
        categories.map { CategoryFolderHelper.normalizePath(it.targetPath) }.toSet()
    }

    val emptyDefaultCategories = remember(categories, folderStatuses) {
        categories.filter { cat ->
            val st = folderStatuses[cat.id]
            val isEmpty = st != null && (!st.exists || st.mediaCount == 0)
            isEmpty && CategoryFolderHelper.isLegacyOrDefaultPresetPath(cat.targetPath)
        }
    }

    if (showCreateDialog) {
        CategoryEditorDialog(
            initial = null,
            storageRootPath = storageRootPath,
            defaultCategoryRootPath = defaultCategoryRootPath,
            onCountDirectMedia = onCountDirectMedia,
            onListChildren = onListChildren,
            onCreateSubfolder = onCreateSubfolder,
            onSave = onSaveCategory,
            onRebindWithMigration = onRebindCategoryFolder,
            onDismiss = { showCreateDialog = false }
        )
    }

    editingCategory?.let { target ->
        CategoryEditorDialog(
            initial = target,
            storageRootPath = storageRootPath,
            defaultCategoryRootPath = defaultCategoryRootPath,
            onCountDirectMedia = onCountDirectMedia,
            onListChildren = onListChildren,
            onCreateSubfolder = onCreateSubfolder,
            onSave = onSaveCategory,
            onRebindWithMigration = onRebindCategoryFolder,
            onDismiss = { editingCategory = null }
        )
    }

    rebindingCategory?.let { target ->
        FolderPickerDialog(
            title = "更换「${target.name}」的目标文件夹",
            initialPath = File(target.targetPath).takeIf { it.exists() && it.isDirectory }?.absolutePath
                ?: File(target.targetPath).parent?.takeIf { File(it).exists() }
                ?: storageRootPath,
            storageRootPath = storageRootPath,
            onListChildren = onListChildren,
            onCreateSubfolder = onCreateSubfolder,
            onConfirmPath = { picked ->
                rebindingCategory = null
                if (CategoryFolderHelper.normalizePath(picked) == CategoryFolderHelper.normalizePath(target.targetPath)) {
                    return@FolderPickerDialog
                }
                scope.launch {
                    val existingCount = onCountDirectMedia(target.targetPath)
                    if (existingCount > 0) {
                        pendingMigrationInfo = Triple(target, picked, existingCount)
                    } else {
                        onRebindCategoryFolder(target, picked, false)
                    }
                }
            },
            onDismiss = { rebindingCategory = null }
        )
    }

    pendingMigrationInfo?.let { (cat, newPath, fileCount) ->
        AlertDialog(
            onDismissRequest = { pendingMigrationInfo = null },
            containerColor = colors.surface.copy(alpha = 0.98f),
            title = { Text("旧目标目录已有 $fileCount 个文件") },
            text = {
                Text(
                    "「${cat.name}」原目录中已有 $fileCount 个图片/视频。更换到「${File(newPath).name}」时，" +
                        "是否顺便把这 $fileCount 个文件一并迁移过去？（支持随时在整理历史中撤销）"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRebindCategoryFolder(cat, newPath, true)
                        pendingMigrationInfo = null
                    }
                ) {
                    Text("一并迁移 ($fileCount 项)")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        onRebindCategoryFolder(cat, newPath, false)
                        pendingMigrationInfo = null
                    }
                ) {
                    Text("仅更换目标")
                }
            }
        )
    }

    albumCandidates?.let { candidates ->
        BatchImportFoldersDialog(
            title = "导入已有媒体文件夹",
            subtitle = "已自动发现包含图片/视频的现存目录，勾选即可一键设为分类目标",
            candidates = candidates,
            alreadyBoundPaths = alreadyBoundNormalized,
            storageRootPath = storageRootPath,
            onImportPaths = onImportExistingFolders,
            onDismiss = { albumCandidates = null }
        )
    }

    if (showPickParentForSubfolders) {
        FolderPickerDialog(
            title = "选择要批量导入子目录的父文件夹",
            initialPath = storageRootPath,
            storageRootPath = storageRootPath,
            onListChildren = onListChildren,
            onCreateSubfolder = onCreateSubfolder,
            onConfirmPath = { parentPath ->
                showPickParentForSubfolders = false
                scope.launch {
                    val kids = onListChildren(parentPath, false)
                    subfolderImportTitle = "导入「${File(parentPath).name}」的子文件夹"
                    subfolderCandidates = kids
                }
            },
            onDismiss = { showPickParentForSubfolders = false }
        )
    }

    subfolderCandidates?.let { kids ->
        BatchImportFoldersDialog(
            title = subfolderImportTitle.ifBlank { "批量导入子文件夹" },
            subtitle = "勾选需要加入快捷分类槽的子目录（自动沿用文件夹原名与配色）",
            candidates = kids,
            alreadyBoundPaths = alreadyBoundNormalized,
            storageRootPath = storageRootPath,
            onImportPaths = onImportExistingFolders,
            onDismiss = { subfolderCandidates = null }
        )
    }

    if (showDefaultRootPicker) {
        FolderPickerDialog(
            title = "设置新建分类的默认总目录",
            initialPath = File(defaultCategoryRootPath).takeIf { it.exists() && it.isDirectory }?.absolutePath
                ?: storageRootPath,
            storageRootPath = storageRootPath,
            onListChildren = onListChildren,
            onCreateSubfolder = onCreateSubfolder,
            onConfirmPath = { picked ->
                onSetDefaultCategoryRoot(picked)
                showDefaultRootPicker = false
            },
            onDismiss = { showDefaultRootPicker = false }
        )
    }

    if (showCleanEmptyConfirm) {
        AlertDialog(
            onDismissRequest = { showCleanEmptyConfirm = false },
            containerColor = colors.surface.copy(alpha = 0.98f),
            title = { Text("清理 ${emptyDefaultCategories.size} 个未使用的空默认分类？") },
            text = {
                Text(
                    "以下软件默认预设分类尚未存放任何媒体，将从快捷分类列表中移除（绝不删除磁盘上的任何文件）：\n\n" +
                        emptyDefaultCategories.joinToString("、") { it.name }
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = RoseDanger),
                    onClick = {
                        onRemoveUnusedEmptyDefaults(emptyDefaultCategories.map { it.id })
                        showCleanEmptyConfirm = false
                    }
                ) { Text("确认清理") }
            },
            dismissButton = {
                TextButton(onClick = { showCleanEmptyConfirm = false }) { Text("取消") }
            }
        )
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = colors.surface.copy(alpha = 0.98f),
            title = { Text("移除分类「${target.name}」？") },
            text = { Text("仅从快捷分类列表中移除，不会删除目标文件夹内已经整理好的任何图片或视频。") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = RoseDanger),
                    onClick = {
                        onDeleteCategory(target)
                        pendingDelete = null
                    }
                ) { Text("移除") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("取消") }
            }
        )
    }

    Scaffold(
        containerColor = visual.scaffoldContainerColor(),
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = visual.topBarContainerColor()),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                    }
                },
                title = {
                    Column {
                        Text("分类目标管理", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "支持绑定已有文件夹、批量导入子目录、换目录与 .nomedia",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = colors.primary,
                contentColor = colors.onPrimary
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "新建或绑定分类")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Quick Import & Existing-Folder Management Panel
            item(key = "existing_folder_hub") {
                Card(
                    colors = CardDefaults.cardColors(containerColor = colors.surface),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "快速绑定原本已有的文件夹",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.onSurface
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(
                                onClick = {
                                    scope.launch {
                                        albumCandidates = onDiscoverExistingMediaFolders()
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("导入已有相册", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            }
                            FilledTonalButton(
                                onClick = { showPickParentForSubfolders = true },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                Icon(Icons.Rounded.FolderCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("批量导入子目录", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            }
                        }

                        // Default root folder for new categories
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.surfaceVariant)
                                .clickable { showDefaultRootPicker = true }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CreateNewFolder,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "新建分类默认总目录",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.onSurfaceVariant
                                )
                                Text(
                                    text = defaultCategoryRootPath.removePrefix(storageRootPath).ifBlank { defaultCategoryRootPath },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (hasCustomDefaultRoot) {
                                TextButton(
                                    onClick = { onSetDefaultCategoryRoot("") },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                ) {
                                    Text("恢复默认", fontSize = 11.sp)
                                }
                            } else {
                                Text(
                                    text = "更改",
                                    fontSize = 11.sp,
                                    color = colors.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        if (emptyDefaultCategories.isNotEmpty()) {
                            OutlinedButton(
                                onClick = { showCleanEmptyConfirm = true },
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CleaningServices,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "一键清理未使用的空默认分类 (${emptyDefaultCategories.size} 个)",
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            }

            itemsIndexed(categories, key = { _, cat -> cat.id }) { index, cat ->
                val catColor = Color(cat.colorHex)
                val shownName = cat.effectiveName(discreetMode, disguisePrivateNames)
                val status = folderStatuses[cat.id]

                Card(
                    colors = CardDefaults.cardColors(containerColor = colors.surface),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(catColor.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = CategoryIcons.resolve(cat.iconKey),
                                    contentDescription = null,
                                    tint = catColor,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = shownName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (cat.isPrivate) {
                                        Icon(
                                            imageVector = Icons.Rounded.Lock,
                                            contentDescription = "私密分类",
                                            tint = RoseDanger,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                    cat.gestureDirection?.let { dir ->
                                        Text(
                                            text = "${dir.arrow}${dir.label}",
                                            fontSize = 10.sp,
                                            color = VioletSecondary,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(VioletSecondary.copy(alpha = 0.16f))
                                                .padding(horizontal = 5.dp, vertical = 1.dp)
                                        )
                                    }
                                    if (status != null) {
                                        val (badgeText, badgeColor) = when {
                                            status.exists && status.mediaCount > 0 ->
                                                "已有 · ${status.mediaCount} 项" to Color(0xFF10B981)
                                            status.exists ->
                                                "空目录" to colors.onSurfaceVariant
                                            else ->
                                                "未创建" to AmberAccent
                                        }
                                        Text(
                                            text = badgeText,
                                            fontSize = 10.sp,
                                            color = badgeColor,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(badgeColor.copy(alpha = 0.15f))
                                                .padding(horizontal = 5.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = cat.targetPath.removePrefix(storageRootPath).ifBlank { cat.targetPath },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.surfaceVariant)
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (cat.createNoMedia) ".nomedia 已开启（系统相册隐藏）"
                                else ".nomedia 关闭（系统相册可见）",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (cat.createNoMedia) colors.primary else colors.onSurfaceVariant
                            )
                            Switch(
                                checked = cat.createNoMedia,
                                onCheckedChange = { onToggleNoMedia(cat) }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(
                                    onClick = { onOpenCategoryFolder(cat) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.FolderOpen,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("查看", fontSize = 12.sp)
                                }
                                TextButton(
                                    onClick = { rebindingCategory = cat },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.DriveFileMove,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("换目录", fontSize = 12.sp)
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    enabled = index > 0,
                                    onClick = { onMoveOrder(index, index - 1) },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.ArrowUpward,
                                        contentDescription = "上移",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    enabled = index < categories.lastIndex,
                                    onClick = { onMoveOrder(index, index + 1) },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.ArrowDownward,
                                        contentDescription = "下移",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { editingCategory = cat },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Edit,
                                        contentDescription = "编辑",
                                        tint = colors.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { pendingDelete = cat },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = "删除",
                                        tint = RoseDanger,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(72.dp)) }
        }
    }
}
