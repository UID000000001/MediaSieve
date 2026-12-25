package com.mediasieve.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mediasieve.app.data.storage.DirectoryEntry
import com.mediasieve.app.ui.theme.AmberAccent
import com.mediasieve.app.ui.theme.VioletSecondary
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun FolderPickerDialog(
    title: String,
    initialPath: String,
    storageRootPath: String,
    showPinToHomeOption: Boolean = false,
    defaultPinToHome: Boolean = true,
    showAddAsCategoryOption: Boolean = false,
    onListChildren: suspend (String, Boolean) -> List<DirectoryEntry>,
    onCreateSubfolder: suspend (String, String) -> File?,
    onConfirmPath: (String) -> Unit = {},
    onConfirmPathWithPin: ((String, Boolean) -> Unit)? = null,
    onConfirmPathOptions: ((String, Boolean, Boolean) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    var currentPath by remember { mutableStateOf(initialPath) }
    var showHidden by remember { mutableStateOf(false) }
    var pinToHome by remember { mutableStateOf(defaultPinToHome) }
    var addAsCategory by remember { mutableStateOf(false) }
    var entries by remember { mutableStateOf<List<DirectoryEntry>>(emptyList()) }
    var showNewFolderInput by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }

    fun reload(path: String, hidden: Boolean) {
        scope.launch {
            entries = onListChildren(path, hidden)
        }
    }

    LaunchedEffect(currentPath, showHidden) {
        entries = onListChildren(currentPath, showHidden)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface.copy(alpha = 0.98f),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                IconButton(
                    onClick = { showHidden = !showHidden },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = if (showHidden) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                        contentDescription = "显示/隐藏以点开头的目录",
                        tint = if (showHidden) colors.primary else colors.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = { showNewFolderInput = !showNewFolderInput },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CreateNewFolder,
                        contentDescription = "新建子文件夹",
                        tint = colors.primary
                    )
                }
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Breadcrumb + parent button
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surfaceVariant)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val canGoUp = currentPath != storageRootPath && File(currentPath).parent != null
                    IconButton(
                        onClick = {
                            if (canGoUp) {
                                currentPath = File(currentPath).parent ?: storageRootPath
                            }
                        },
                        enabled = canGoUp,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "返回上一级",
                            tint = if (canGoUp) colors.primary else colors.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = currentPath.removePrefix(storageRootPath).ifBlank { "/内部存储" },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (showNewFolderInput) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = newFolderName,
                            onValueChange = { newFolderName = it },
                            placeholder = { Text("输入新建文件夹名") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            enabled = newFolderName.isNotBlank(),
                            onClick = {
                                val targetName = newFolderName.trim()
                                scope.launch {
                                    val created = onCreateSubfolder(currentPath, targetName)
                                    if (created != null) {
                                        newFolderName = ""
                                        showNewFolderInput = false
                                        currentPath = created.absolutePath
                                        reload(currentPath, showHidden)
                                    }
                                }
                            }
                        ) {
                            Text("创建")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (entries.isEmpty()) {
                    Text(
                        text = "当前目录下没有更多子文件夹",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 20.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 280.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(entries, key = { it.path }) { entry ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.surfaceVariant)
                                    .clickable { currentPath = entry.path }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Folder,
                                    contentDescription = null,
                                    tint = if (entry.hasNoMedia) AmberAccent else colors.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = entry.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = colors.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (entry.hasNoMedia) {
                                            Text(
                                                text = ".nomedia",
                                                fontSize = 9.sp,
                                                color = AmberAccent
                                            )
                                        }
                                    }
                                    Text(
                                        text = "${entry.directMediaCount} 个媒体 · ${entry.childDirCount} 个子目录",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                if (showPinToHomeOption) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.primaryContainer.copy(alpha = 0.45f))
                            .clickable { pinToHome = !pinToHome }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = pinToHome,
                            onCheckedChange = { pinToHome = it }
                        )
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "同时固定到首页（常驻不顶走）",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurface
                        )
                    }
                }
                if (showAddAsCategoryOption) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(VioletSecondary.copy(alpha = 0.14f))
                            .clickable { addAsCategory = !addAsCategory }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = addAsCategory,
                            onCheckedChange = { addAsCategory = it }
                        )
                        Icon(
                            imageVector = Icons.Rounded.Category,
                            contentDescription = null,
                            tint = VioletSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "同时设为分类目标（加入精分快捷槽）",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurface
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val pin = showPinToHomeOption && pinToHome
                    val cat = showAddAsCategoryOption && addAsCategory
                    when {
                        onConfirmPathOptions != null -> onConfirmPathOptions(currentPath, pin, cat)
                        onConfirmPathWithPin != null -> onConfirmPathWithPin(currentPath, pin)
                        else -> onConfirmPath(currentPath)
                    }
                }
            ) {
                Text(
                    when {
                        showPinToHomeOption && pinToHome && showAddAsCategoryOption && addAsCategory -> "固定+设目标"
                        showPinToHomeOption && pinToHome -> "固定并打开"
                        showAddAsCategoryOption && addAsCategory -> "设目标并打开"
                        else -> "选择此文件夹"
                    }
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}
