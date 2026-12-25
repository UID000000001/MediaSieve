package com.mediasieve.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mediasieve.app.data.model.CategoryTarget
import com.mediasieve.app.data.model.SwipeDirection
import com.mediasieve.app.data.storage.DirectoryEntry
import com.mediasieve.app.ui.theme.CategoryIcons
import com.mediasieve.app.ui.theme.RoseDanger
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryPickerSheet(
    title: String,
    categories: List<CategoryTarget>,
    isCopyMode: Boolean,
    discreetMode: Boolean,
    disguisePrivateNames: Boolean,
    onToggleCopyMode: (Boolean) -> Unit,
    onSelectCategory: (CategoryTarget) -> Unit,
    onCreateNewCategory: () -> Unit,
    onOpenCrossFolderTransfer: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colors = MaterialTheme.colorScheme

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface.copy(alpha = 0.98f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.titleLarge)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (isCopyMode) "复制模式" else "移动模式",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isCopyMode) colors.tertiary else colors.primary
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Switch(
                        checked = isCopyMode,
                        onCheckedChange = onToggleCopyMode
                    )
                }
            }

            if (onOpenCrossFolderTransfer != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = {
                        onDismiss()
                        onOpenCrossFolderTransfer()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("跨文件夹移动 / 复制到任意目录（如微信→QQ）")
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f, fill = false)
            ) {
                items(categories, key = { it.id }) { cat ->
                    val catColor = Color(cat.colorHex)
                    val shownName = cat.effectiveName(discreetMode, disguisePrivateNames)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.surfaceVariant)
                            .clickable {
                                onSelectCategory(cat)
                                onDismiss()
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(catColor.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = CategoryIcons.resolve(cat.iconKey),
                                contentDescription = null,
                                tint = catColor,
                                modifier = Modifier.size(20.dp)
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
                                if (cat.createNoMedia) {
                                    Text(
                                        text = ".nomedia",
                                        fontSize = 10.sp,
                                        color = colors.primary,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(colors.primaryContainer)
                                            .padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                                if (cat.isPrivate) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = "私密分类",
                                        tint = RoseDanger,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                            Text(
                                text = cat.targetPath,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            OutlinedButton(
                onClick = {
                    onDismiss()
                    onCreateNewCategory()
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("新建自定义分类目标")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoryEditorDialog(
    initial: CategoryTarget?,
    storageRootPath: String,
    defaultCategoryRootPath: String = "$storageRootPath/Pictures/Rayline",
    onCountDirectMedia: (suspend (String) -> Int)? = null,
    onListChildren: suspend (String, Boolean) -> List<DirectoryEntry>,
    onCreateSubfolder: suspend (String, String) -> File?,
    onSave: (CategoryTarget) -> Unit,
    onRebindWithMigration: ((CategoryTarget, String, Boolean) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val normalizedDefaultRoot = defaultCategoryRootPath.trimEnd('/')
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var disguisedName by remember { mutableStateOf(initial?.disguisedName ?: "系统备份") }
    var targetPath by remember {
        mutableStateOf(
            initial?.targetPath ?: "$normalizedDefaultRoot/新分类"
        )
    }
    var pickedExistingFolder by remember { mutableStateOf(initial != null) }
    var iconKey by remember { mutableStateOf(initial?.iconKey ?: "folder") }
    var colorHex by remember { mutableLongStateOf(initial?.colorHex ?: 0xFF3B82F6) }
    var createNoMedia by remember { mutableStateOf(initial?.createNoMedia ?: false) }
    var isPrivate by remember { mutableStateOf(initial?.isPrivate ?: false) }
    var gestureDir by remember { mutableStateOf(initial?.gestureDirection) }
    var showPathPicker by remember { mutableStateOf(false) }

    // Migration prompt state when rebinding an existing category whose old folder already holds files
    var pendingMigrationCount by remember { mutableStateOf<Int?>(null) }
    var pendingSaveTarget by remember { mutableStateOf<CategoryTarget?>(null) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    val targetDirExists = remember(targetPath) {
        val f = File(targetPath)
        f.exists() && f.isDirectory
    }

    if (showPathPicker) {
        FolderPickerDialog(
            title = "选择已有文件夹作为分类目标",
            initialPath = File(targetPath).takeIf { it.exists() && it.isDirectory }?.absolutePath
                ?: File(targetPath).parent?.takeIf { File(it).exists() }
                ?: storageRootPath,
            storageRootPath = storageRootPath,
            onListChildren = onListChildren,
            onCreateSubfolder = onCreateSubfolder,
            onConfirmPath = { picked ->
                targetPath = picked
                pickedExistingFolder = true
                if (initial == null) {
                    val pickedFile = File(picked)
                    if (name.isBlank() || name == "新分类") {
                        name = pickedFile.name
                    }
                    if (File(pickedFile, ".nomedia").exists()) {
                        createNoMedia = true
                    }
                    val inferred = com.mediasieve.app.data.storage.CategoryFolderHelper
                        .buildCategoryFromExistingFolder(picked, sortOrder = 0)
                    if (iconKey == "folder") iconKey = inferred.iconKey
                    if (colorHex == 0xFF3B82F6L) colorHex = inferred.colorHex
                }
                showPathPicker = false
            },
            onDismiss = { showPathPicker = false }
        )
    }

    val migCount = pendingMigrationCount
    val migTarget = pendingSaveTarget
    if (migCount != null && migTarget != null && initial != null) {
        AlertDialog(
            onDismissRequest = {
                pendingMigrationCount = null
                pendingSaveTarget = null
            },
            containerColor = colors.surface.copy(alpha = 0.98f),
            title = { Text("旧目标目录已有 $migCount 个文件") },
            text = {
                Text(
                    "原目录「${initial.targetPath.removePrefix(storageRootPath).ifBlank { initial.targetPath }}」" +
                        "里已有 $migCount 个图片/视频。更换到新目录「${File(migTarget.targetPath).name}」时，" +
                        "是否顺便把这 $migCount 个文件一并迁移过去？"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSave(migTarget.copy(targetPath = initial.targetPath))
                        onRebindWithMigration?.invoke(migTarget.copy(targetPath = initial.targetPath), migTarget.targetPath, true)
                        pendingMigrationCount = null
                        pendingSaveTarget = null
                        onDismiss()
                    }
                ) {
                    Text("一并迁移 ($migCount 项)")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        onSave(migTarget)
                        pendingMigrationCount = null
                        pendingSaveTarget = null
                        onDismiss()
                    }
                ) {
                    Text("仅换后续目标")
                }
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface.copy(alpha = 0.98f),
        title = {
            Text(if (initial == null) "新建 / 绑定分类目标" else "编辑分类「${initial.name}」")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Prominent folder picker FIRST so binding an existing folder is obvious & 1-tap
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "目标文件夹（可绑定任意已有目录）",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurfaceVariant
                        )
                        Text(
                            text = if (targetDirExists) "已有目录" else "将新建目录",
                            fontSize = 10.sp,
                            color = if (targetDirExists) colors.primary else colors.onSurfaceVariant,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    if (targetDirExists) colors.primaryContainer
                                    else colors.surfaceVariant
                                )
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, colors.primary.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                            .background(colors.primaryContainer.copy(alpha = 0.28f))
                            .clickable { showPathPicker = true }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = targetPath.removePrefix(storageRootPath).ifBlank { targetPath },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "选择目录",
                            fontSize = 11.sp,
                            color = colors.onPrimary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.primary)
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        if (initial == null && !pickedExistingFolder && targetPath.startsWith("$normalizedDefaultRoot/")) {
                            val clean = it.trim().ifEmpty { "新分类" }
                            targetPath = "$normalizedDefaultRoot/$clean"
                        }
                    },
                    label = { Text("分类名称") },
                    placeholder = { Text("先选上方已有目录可自动填入，或手动输入") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("自动写入 .nomedia", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "阻止系统相册扫描此目录（强烈推荐给表情包和私密图）",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                    Switch(checked = createNoMedia, onCheckedChange = { createNoMedia = it })
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.VisibilityOff,
                                contentDescription = null,
                                tint = RoseDanger,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("设为敏感/私密分类", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            "防社死模式可伪装名称或隐藏，进入目录支持密码/指纹锁",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = isPrivate,
                        onCheckedChange = {
                            isPrivate = it
                            if (it) createNoMedia = true
                        }
                    )
                }

                if (isPrivate) {
                    OutlinedTextField(
                        value = disguisedName,
                        onValueChange = { disguisedName = it },
                        label = { Text("防社死伪装名称") },
                        placeholder = { Text("例如：系统归档 / 文档缓存") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Text("全屏快划手势绑定（四向手势模式生效）", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = gestureDir == null,
                        onClick = { gestureDir = null },
                        label = { Text("不绑定") }
                    )
                    SwipeDirection.entries.forEach { dir ->
                        FilterChip(
                            selected = gestureDir == dir,
                            onClick = { gestureDir = dir },
                            label = { Text("${dir.arrow} ${dir.label}") }
                        )
                    }
                }

                Text("标签色", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CategoryIcons.colorPalette.forEach { hex ->
                        val selected = colorHex == hex
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .then(
                                    if (selected) Modifier.border(2.5.dp, colors.onSurface, CircleShape)
                                    else Modifier
                                )
                                .clickable { colorHex = hex }
                        )
                    }
                }

                Text("图标", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CategoryIcons.allChoices.forEach { choice ->
                        val selected = iconKey == choice.key
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (selected) Color(colorHex).copy(alpha = 0.25f)
                                    else colors.surfaceVariant
                                )
                                .then(
                                    if (selected) Modifier.border(1.5.dp, Color(colorHex), RoundedCornerShape(10.dp))
                                    else Modifier
                                )
                                .clickable { iconKey = choice.key },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = choice.icon,
                                contentDescription = choice.label,
                                tint = if (selected) Color(colorHex) else colors.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank() && targetPath.isNotBlank(),
                onClick = {
                    val built = CategoryTarget(
                        id = initial?.id ?: 0L,
                        name = name.trim(),
                        disguisedName = disguisedName.trim().ifEmpty { "系统归档" },
                        targetPath = targetPath.trim(),
                        iconKey = iconKey,
                        colorHex = colorHex,
                        createNoMedia = createNoMedia,
                        isPrivate = isPrivate,
                        sortOrder = initial?.sortOrder ?: 0,
                        gestureDirection = gestureDir
                    )
                    val helper = com.mediasieve.app.data.storage.CategoryFolderHelper
                    val pathChanged = initial != null &&
                        helper.normalizePath(initial.targetPath) != helper.normalizePath(built.targetPath)
                    if (pathChanged && onCountDirectMedia != null && onRebindWithMigration != null) {
                        scope.launch {
                            val oldCount = onCountDirectMedia(initial!!.targetPath)
                            if (oldCount > 0) {
                                pendingSaveTarget = built
                                pendingMigrationCount = oldCount
                            } else {
                                onSave(built)
                                onDismiss()
                            }
                        }
                    } else {
                        onSave(built)
                        onDismiss()
                    }
                }
            ) {
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}

@Composable
fun BatchImportFoldersDialog(
    title: String,
    subtitle: String,
    candidates: List<DirectoryEntry>,
    alreadyBoundPaths: Set<String>,
    storageRootPath: String,
    onImportPaths: (List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val helper = com.mediasieve.app.data.storage.CategoryFolderHelper
    val selectablePaths = remember(candidates, alreadyBoundPaths) {
        candidates
            .filter { helper.normalizePath(it.path) !in alreadyBoundPaths }
            .map { it.path }
    }
    var selected by remember(candidates) { mutableStateOf(selectablePaths.toSet()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface.copy(alpha = 0.98f),
        title = {
            Column {
                Text(title, style = MaterialTheme.typography.titleLarge)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (candidates.isEmpty()) {
                    Text(
                        text = "未找到可导入的文件夹。",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 16.dp)
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "已选 ${selected.size} / ${selectablePaths.size} 个可导入目录",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.primary
                        )
                        TextButton(
                            enabled = selectablePaths.isNotEmpty(),
                            onClick = {
                                selected = if (selected.size == selectablePaths.size) emptySet()
                                else selectablePaths.toSet()
                            }
                        ) {
                            Text(if (selected.size == selectablePaths.size) "全不选" else "全选", fontSize = 12.sp)
                        }
                    }

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(300.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(candidates, key = { it.path }) { entry ->
                            val isBound = helper.normalizePath(entry.path) in alreadyBoundPaths
                            val isChecked = entry.path in selected
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (isBound) colors.surfaceVariant.copy(alpha = 0.5f)
                                        else if (isChecked) colors.primaryContainer.copy(alpha = 0.45f)
                                        else colors.surfaceVariant
                                    )
                                    .clickable(enabled = !isBound) {
                                        selected = if (isChecked) selected - entry.path else selected + entry.path
                                    }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                androidx.compose.material3.Checkbox(
                                    checked = isBound || isChecked,
                                    enabled = !isBound,
                                    onCheckedChange = { checked ->
                                        selected = if (checked) selected + entry.path else selected - entry.path
                                    }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = entry.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (isBound) colors.onSurfaceVariant else colors.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (isBound) {
                                            Text(
                                                text = "已绑定",
                                                fontSize = 9.sp,
                                                color = colors.onSurfaceVariant
                                            )
                                        }
                                        if (entry.hasNoMedia) {
                                            Text(
                                                text = ".nomedia",
                                                fontSize = 9.sp,
                                                color = colors.primary
                                            )
                                        }
                                    }
                                    Text(
                                        text = "${entry.path.removePrefix(storageRootPath).ifBlank { entry.path }} · ${entry.directMediaCount} 项",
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
        },
        confirmButton = {
            Button(
                enabled = selected.isNotEmpty(),
                onClick = {
                    onImportPaths(selected.toList())
                    onDismiss()
                }
            ) {
                Text("批量导入 (${selected.size})")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}
