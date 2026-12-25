package com.mediasieve.app.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.rounded.Info
import com.mediasieve.app.BuildConfig
import com.mediasieve.app.R
import com.mediasieve.app.data.db.PinnedFolderEntity
import com.mediasieve.app.data.db.RecentFolderEntity
import com.mediasieve.app.data.model.CategoryTarget
import com.mediasieve.app.data.model.FolderSummary
import com.mediasieve.app.data.model.MediaItem
import com.mediasieve.app.data.model.TrashEntry
import com.mediasieve.app.data.storage.DirectoryEntry
import com.mediasieve.app.ui.components.FolderPickerDialog
import com.mediasieve.app.ui.theme.AmberAccent
import com.mediasieve.app.ui.theme.LocalAppVisualContext
import com.mediasieve.app.ui.theme.RoseDanger
import com.mediasieve.app.ui.theme.SkyInfo
import com.mediasieve.app.ui.theme.VioletSecondary
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    hasStoragePermission: Boolean,
    quickFolders: List<FolderSummary>,
    isDiscoveringFolders: Boolean,
    pinnedFolders: List<PinnedFolderEntity>,
    pinnedFolderCounts: Map<String, Int>,
    recentFolders: List<RecentFolderEntity>,
    categories: List<CategoryTarget>,
    trashEntries: List<TrashEntry>,
    undoableCount: Int,
    discreetMode: Boolean,
    hasPin: Boolean,
    storageRootPath: String,
    onRequestPermission: () -> Unit,
    onRefreshFolders: () -> Unit,
    onToggleDiscreetMode: () -> Unit,
    onQuickToggleDayNight: (Boolean) -> Unit,
    onOpenFolder: (String, Boolean) -> Unit,
    onPinFolder: (String, Boolean) -> Unit,
    onUnpinFolder: (String) -> Unit,
    onAddFolderAsCategory: (String) -> Unit,
    onNavigateCategories: () -> Unit,
    onNavigateTrash: () -> Unit,
    onNavigateHistory: () -> Unit,
    onNavigatePrivacy: () -> Unit,
    onNavigateAppearance: () -> Unit,
    onNavigateAbout: () -> Unit,
    onListChildren: suspend (String, Boolean) -> List<DirectoryEntry>,
    onCreateSubfolder: suspend (String, String) -> File?
) {
    val colors = MaterialTheme.colorScheme
    val visual = LocalAppVisualContext.current

    var showFolderPicker by remember { mutableStateOf(false) }
    var pickerPinOnlyMode by remember { mutableStateOf(false) }
    var scanRecursive by remember { mutableStateOf(false) }
    var showAllRecent by remember { mutableStateOf(false) }

    val pinnedPaths = remember(pinnedFolders) { pinnedFolders.map { it.path }.toSet() }
    val categoryPaths = remember(categories) {
        categories.map { com.mediasieve.app.data.storage.CategoryFolderHelper.normalizePath(it.targetPath) }.toSet()
    }

    if (showFolderPicker) {
        FolderPickerDialog(
            title = if (pickerPinOnlyMode) "选择要固定到首页的文件夹" else "选择要整理的杂乱文件夹",
            initialPath = storageRootPath,
            storageRootPath = storageRootPath,
            showPinToHomeOption = !pickerPinOnlyMode,
            defaultPinToHome = true,
            showAddAsCategoryOption = true,
            onListChildren = onListChildren,
            onCreateSubfolder = onCreateSubfolder,
            onConfirmPathOptions = { picked, shouldPin, shouldAddCat ->
                showFolderPicker = false
                if (shouldAddCat) {
                    onAddFolderAsCategory(picked)
                }
                if (pickerPinOnlyMode) {
                    onPinFolder(picked, scanRecursive)
                } else {
                    if (shouldPin) {
                        onPinFolder(picked, scanRecursive)
                    }
                    onOpenFolder(picked, scanRecursive)
                }
            },
            onDismiss = { showFolderPicker = false }
        )
    }

    val trashTotalBytes = remember(trashEntries) { trashEntries.sumOf { it.sizeBytes } }
    val noMediaCatCount = remember(categories) { categories.count { it.createNoMedia } }
    val displayedRecents = if (showAllRecent) recentFolders else recentFolders.take(6)

    Scaffold(
        containerColor = visual.scaffoldContainerColor(),
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = visual.topBarContainerColor()
                ),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_rayline_logo),
                            contentDescription = "折光归序 Rayline 图标",
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text("折光归序 · Rayline", style = MaterialTheme.typography.titleLarge)
                            Text(
                                "本地智能预筛 · 极速分类整理",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { onQuickToggleDayNight(visual.isDark) }) {
                        Icon(
                            imageVector = if (visual.isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = "快速切换浅色/深色模式",
                            tint = colors.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onNavigateAppearance) {
                        Icon(
                            imageVector = Icons.Rounded.Palette,
                            contentDescription = "外观与自定义背景",
                            tint = colors.primary
                        )
                    }
                    IconButton(onClick = onToggleDiscreetMode) {
                        Icon(
                            imageVector = if (discreetMode) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = "防社死模糊模式",
                            tint = if (discreetMode) RoseDanger else colors.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onNavigatePrivacy) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = "隐私与设置",
                            tint = if (hasPin) colors.primary else colors.onSurfaceVariant
                        )
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Permission Onboarding Card
            if (!hasStoragePermission) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = colors.surface),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Security,
                                    contentDescription = null,
                                    tint = AmberAccent,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    "需要「所有文件访问权限」",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = AmberAccent
                                )
                            }
                            Text(
                                "用于直接高速移动大批量图片/视频，并为表情包与私密收藏自动写入 .nomedia（防止污染系统相册）。所有扫描与 AI 识别 100% 在本机离线完成。",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant
                            )
                            Button(
                                onClick = onRequestPermission,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("前往系统设置开启权限", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            // Hero Folder Selector CTA
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = colors.surface),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column {
                            Text("选择杂乱文件夹开始整理", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "选好文件夹可直接勾选固定到首页，随时一键进入",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.surfaceVariant)
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "同时扫描子文件夹（递归）",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurface
                            )
                            Switch(checked = scanRecursive, onCheckedChange = { scanRecursive = it })
                        }

                        Button(
                            enabled = hasStoragePermission,
                            onClick = {
                                pickerPinOnlyMode = false
                                showFolderPicker = true
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("浏览手机存储选择任意文件夹", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            // 2x2 Utility Hub Grid
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HubMiniCard(
                            title = "分类目标",
                            subtitle = "${categories.size} 个 · $noMediaCatCount 含.nomedia",
                            icon = Icons.Rounded.Category,
                            accent = VioletSecondary,
                            onClick = onNavigateCategories,
                            modifier = Modifier.weight(1f)
                        )
                        HubMiniCard(
                            title = "回收站",
                            subtitle = if (trashEntries.isEmpty()) "空 · 防误删保护"
                            else "${trashEntries.size} 项 · ${MediaItem.formatFileSize(trashTotalBytes)}",
                            icon = Icons.Rounded.DeleteOutline,
                            accent = RoseDanger,
                            onClick = onNavigateTrash,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HubMiniCard(
                            title = "整理历史",
                            subtitle = if (undoableCount > 0) "最近 $undoableCount 项可撤销" else "批量操作随时回退",
                            icon = Icons.Rounded.History,
                            accent = SkyInfo,
                            onClick = onNavigateHistory,
                            modifier = Modifier.weight(1f)
                        )
                        HubMiniCard(
                            title = "外观与主题",
                            subtitle = buildString {
                                append(if (visual.isDark) "深色" else "浅色")
                                if (visual.hasCustomBackground) append(" · 自定义背景")
                            },
                            icon = Icons.Rounded.Palette,
                            accent = colors.primary,
                            onClick = onNavigateAppearance,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // ==================== PINNED FOLDERS SECTION (Never evicted!) ====================
            if (hasStoragePermission) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.PushPin,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "已固定文件夹 (${pinnedFolders.size})",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        TextButton(
                            onClick = {
                                pickerPinOnlyMode = true
                                showFolderPicker = true
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(2.dp))
                            Text("添加固定", fontSize = 12.sp)
                        }
                    }
                }

                if (pinnedFolders.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.surface)
                                .clickable {
                                    pickerPinOnlyMode = true
                                    showFolderPicker = true
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Text(
                                text = "还没有固定目录。点击「添加固定」，或在下方列表点击图钉图标，即可将任意文件夹常驻首页。",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    items(pinnedFolders, key = { "pinned_${it.path}" }) { pinned ->
                        val count = pinnedFolderCounts[pinned.path]
                        val hasNoMedia = remember(pinned.path) { File(pinned.path, ".nomedia").exists() }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(15.dp))
                                .background(colors.surface)
                                .clickable { onOpenFolder(pinned.path, pinned.includeSubfolders) }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(colors.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PushPin,
                                    contentDescription = null,
                                    tint = colors.primary,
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
                                        text = pinned.displayName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (pinned.includeSubfolders) {
                                        Text(
                                            text = "含子目录",
                                            fontSize = 9.sp,
                                            color = colors.primary,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(colors.primaryContainer)
                                                .padding(horizontal = 5.dp, vertical = 1.dp)
                                        )
                                    }
                                    if (hasNoMedia) {
                                        Text(
                                            text = ".nomedia",
                                            fontSize = 9.sp,
                                            color = AmberAccent,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(AmberAccent.copy(alpha = 0.15f))
                                                .padding(horizontal = 4.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = pinned.path.removePrefix(storageRootPath).ifBlank { pinned.path },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            val isCategory = com.mediasieve.app.data.storage.CategoryFolderHelper.normalizePath(pinned.path) in categoryPaths
                            if (count != null) {
                                Text(
                                    text = count.toString(),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (count > 0) colors.primary else colors.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = { onAddFolderAsCategory(pinned.path) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Category,
                                    contentDescription = if (isCategory) "已是分类目标" else "设为分类目标",
                                    tint = if (isCategory) VioletSecondary else colors.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { onUnpinFolder(pinned.path) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PushPin,
                                    contentDescription = "取消固定",
                                    tint = colors.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Recent Workspaces (expandable + 1-tap pin + 1-tap category!)
            if (recentFolders.isNotEmpty() && hasStoragePermission) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("最近整理", style = MaterialTheme.typography.titleMedium)
                        if (recentFolders.size > 6) {
                            TextButton(
                                onClick = { showAllRecent = !showAllRecent },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) {
                                Text(if (showAllRecent) "收起" else "展开全部 (${recentFolders.size})", fontSize = 12.sp)
                            }
                        }
                    }
                }
                items(displayedRecents, key = { "recent_${it.path}" }) { recent ->
                    val isPinned = recent.path in pinnedPaths
                    val isCategory = com.mediasieve.app.data.storage.CategoryFolderHelper.normalizePath(recent.path) in categoryPaths
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.surface)
                            .clickable { onOpenFolder(recent.path, recent.includeSubfolders) }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = recent.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = recent.path.removePrefix(storageRootPath).ifBlank { recent.path },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = { onAddFolderAsCategory(recent.path) },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Category,
                                contentDescription = if (isCategory) "已是分类目标" else "设为分类目标",
                                tint = if (isCategory) VioletSecondary else colors.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = {
                                if (isPinned) onUnpinFolder(recent.path)
                                else onPinFolder(recent.path, recent.includeSubfolders)
                            },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = if (isPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                                contentDescription = if (isPinned) "取消固定" else "固定到首页",
                                tint = if (isPinned) colors.primary else colors.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Auto-discovered Common Messy Folders
            if (hasStoragePermission) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("常见杂乱目录（一键整理）", style = MaterialTheme.typography.titleMedium)
                        IconButton(
                            onClick = onRefreshFolders,
                            modifier = Modifier.size(32.dp)
                        ) {
                            if (isDiscoveringFolders) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = colors.primary
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "刷新",
                                    tint = colors.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                if (quickFolders.isEmpty() && !isDiscoveringFolders) {
                    item {
                        Text(
                            "未检测到常见默认目录，可点击上方按钮浏览手机存储。",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                } else {
                    items(quickFolders, key = { it.path }) { folder ->
                        val isPinned = folder.path in pinnedPaths
                        val isCategory = com.mediasieve.app.data.storage.CategoryFolderHelper.normalizePath(folder.path) in categoryPaths
                        QuickFolderCard(
                            folder = folder,
                            isPinned = isPinned,
                            isCategory = isCategory,
                            onAddAsCategory = { onAddFolderAsCategory(folder.path) },
                            onTogglePin = {
                                if (isPinned) onUnpinFolder(folder.path)
                                else onPinFolder(folder.path, scanRecursive)
                            },
                            onClick = { onOpenFolder(folder.path, scanRecursive) }
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.surface)
                        .clickable(onClick = onNavigateAbout)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "关于折光归序 · 检查更新与法律免责 (v${BuildConfig.VERSION_NAME})",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "项目开源地址 · 作者首页 · 用户协议 · 隐私政策 · 免责声明",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(20.dp)) }
        }
    }
}

@Composable
private fun HubMiniCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surface)
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = colors.onSurface, maxLines = 1)
            Text(
                subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun QuickFolderCard(
    folder: FolderSummary,
    isPinned: Boolean,
    isCategory: Boolean,
    onAddAsCategory: () -> Unit,
    onTogglePin: () -> Unit,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(15.dp))
            .background(colors.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(colors.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.FolderOpen,
                contentDescription = null,
                tint = colors.primary,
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
                    text = folder.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (folder.hasNoMedia) {
                    Text(
                        text = ".nomedia",
                        fontSize = 9.sp,
                        color = AmberAccent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(AmberAccent.copy(alpha = 0.15f))
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
            }
            Text(
                text = folder.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = "${folder.mediaCount}",
            style = MaterialTheme.typography.titleMedium,
            color = if (folder.mediaCount > 0) colors.primary else colors.onSurfaceVariant
        )
        IconButton(
            onClick = onAddAsCategory,
            modifier = Modifier.size(34.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Category,
                contentDescription = if (isCategory) "已是分类目标" else "设为分类目标",
                tint = if (isCategory) VioletSecondary else colors.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
        IconButton(
            onClick = onTogglePin,
            modifier = Modifier.size(34.dp)
        ) {
            Icon(
                imageVector = if (isPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                contentDescription = if (isPinned) "取消固定" else "固定到首页",
                tint = if (isPinned) colors.primary else colors.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = colors.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
    }
}
