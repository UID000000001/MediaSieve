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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.History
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mediasieve.app.data.db.RecentFolderEntity
import com.mediasieve.app.data.model.CategoryTarget
import com.mediasieve.app.data.model.FolderSummary
import com.mediasieve.app.data.model.MediaItem
import com.mediasieve.app.data.model.TrashEntry
import com.mediasieve.app.data.storage.DirectoryEntry
import com.mediasieve.app.ui.components.FolderPickerDialog
import com.mediasieve.app.ui.theme.AmberAccent
import com.mediasieve.app.ui.theme.MintContainer
import com.mediasieve.app.ui.theme.MintPrimary
import com.mediasieve.app.ui.theme.ObsidianBg
import com.mediasieve.app.ui.theme.RoseDanger
import com.mediasieve.app.ui.theme.SkyInfo
import com.mediasieve.app.ui.theme.SurfaceCard
import com.mediasieve.app.ui.theme.SurfaceElevated
import com.mediasieve.app.ui.theme.TextSecondary
import com.mediasieve.app.ui.theme.VioletSecondary
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    hasStoragePermission: Boolean,
    quickFolders: List<FolderSummary>,
    isDiscoveringFolders: Boolean,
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
    onOpenFolder: (String, Boolean) -> Unit,
    onNavigateCategories: () -> Unit,
    onNavigateTrash: () -> Unit,
    onNavigateHistory: () -> Unit,
    onNavigatePrivacy: () -> Unit,
    onListChildren: suspend (String, Boolean) -> List<DirectoryEntry>,
    onCreateSubfolder: suspend (String, String) -> File?
) {
    var showFolderPicker by remember { mutableStateOf(false) }
    var scanRecursive by remember { mutableStateOf(false) }

    if (showFolderPicker) {
        FolderPickerDialog(
            title = "选择要整理的杂乱文件夹",
            initialPath = storageRootPath,
            storageRootPath = storageRootPath,
            onListChildren = onListChildren,
            onCreateSubfolder = onCreateSubfolder,
            onConfirmPath = { picked ->
                showFolderPicker = false
                onOpenFolder(picked, scanRecursive)
            },
            onDismiss = { showFolderPicker = false }
        )
    }

    val trashTotalBytes = remember(trashEntries) { trashEntries.sumOf { it.sizeBytes } }
    val noMediaCatCount = remember(categories) { categories.count { it.createNoMedia } }

    Scaffold(
        containerColor = ObsidianBg,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ObsidianBg),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MintContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MintPrimary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text("媒筛 MediaSieve", style = MaterialTheme.typography.titleLarge)
                            Text(
                                "本地智能预筛 · 极速分类整理",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = onToggleDiscreetMode) {
                        Icon(
                            imageVector = if (discreetMode) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = "防社死模糊模式",
                            tint = if (discreetMode) RoseDanger else TextSecondary
                        )
                    }
                    IconButton(onClick = onNavigatePrivacy) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = "隐私与设置",
                            tint = if (hasPin) MintPrimary else TextSecondary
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
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF1D2436)),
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
                                color = Color(0xFFCBD5E1)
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
                    colors = CardDefaults.cardColors(containerColor = SurfaceCard),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("选择杂乱文件夹开始整理", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "自动按 EXIF/分辨率/时长/AI 分桶 + 全屏极速精分",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(SurfaceElevated)
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "同时扫描子文件夹（递归）",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFCBD5E1)
                            )
                            Switch(checked = scanRecursive, onCheckedChange = { scanRecursive = it })
                        }

                        Button(
                            enabled = hasStoragePermission,
                            onClick = { showFolderPicker = true },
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
                            title = "隐私保护",
                            subtitle = buildString {
                                append(if (hasPin) "已加锁" else "未设密码")
                                append(" · ")
                                append(if (discreetMode) "防社死开启" else "正常预览")
                            },
                            icon = Icons.Rounded.Shield,
                            accent = MintPrimary,
                            onClick = onNavigatePrivacy,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Recent Workspaces
            if (recentFolders.isNotEmpty() && hasStoragePermission) {
                item {
                    Text(
                        "最近整理",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                items(recentFolders.take(4), key = { "recent_${it.path}" }) { recent ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(SurfaceCard)
                            .clickable { onOpenFolder(recent.path, recent.includeSubfolders) }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            tint = MintPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = recent.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = recent.path.removePrefix(storageRootPath).ifBlank { recent.path },
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = TextSecondary
                        )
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
                                    color = MintPrimary
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "刷新",
                                    tint = TextSecondary,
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
                            color = TextSecondary
                        )
                    }
                } else {
                    items(quickFolders, key = { it.path }) { folder ->
                        QuickFolderCard(
                            folder = folder,
                            onClick = { onOpenFolder(folder.path, scanRecursive) }
                        )
                    }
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
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceCard)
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
            Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
            Text(
                subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun QuickFolderCard(
    folder: FolderSummary,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(15.dp))
            .background(SurfaceCard)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(MintPrimary.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.FolderOpen,
                contentDescription = null,
                tint = MintPrimary,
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
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "${folder.mediaCount}",
            style = MaterialTheme.typography.titleMedium,
            color = if (folder.mediaCount > 0) MintPrimary else TextSecondary
        )
        Spacer(modifier = Modifier.width(4.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = TextSecondary,
            modifier = Modifier.size(18.dp)
        )
    }
}
