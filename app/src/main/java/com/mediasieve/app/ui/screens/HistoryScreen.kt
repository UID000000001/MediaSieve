package com.mediasieve.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FileCopy
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mediasieve.app.data.model.MediaItem
import com.mediasieve.app.data.model.OperationAction
import com.mediasieve.app.data.model.OperationRecord
import com.mediasieve.app.ui.theme.AmberAccent
import com.mediasieve.app.ui.theme.LocalAppVisualContext
import com.mediasieve.app.ui.theme.RoseDanger
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class BatchSummary(
    val batchId: String,
    val action: OperationAction,
    val categoryName: String,
    val count: Int,
    val totalBytes: Long,
    val timestampMs: Long,
    val sampleFileName: String,
    val canUndo: Boolean
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    records: List<OperationRecord>,
    onBack: () -> Unit,
    onUndoBatch: (String) -> Unit,
    onClearHistory: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val visual = LocalAppVisualContext.current
    val formatter = remember { SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault()) }

    val batches = remember(records) {
        records.groupBy { it.batchId }
            .map { (batchId, items) ->
                val head = items.first()
                BatchSummary(
                    batchId = batchId,
                    action = head.action,
                    categoryName = head.categoryName,
                    count = items.size,
                    totalBytes = items.sumOf { it.sizeBytes },
                    timestampMs = items.maxOf { it.timestampMs },
                    sampleFileName = File(head.sourcePath).name,
                    canUndo = items.any { !it.undone }
                )
            }
            .sortedByDescending { it.timestampMs }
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
                        Text("整理历史与批量撤销", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "支持一键将整批移动/复制/删除的文件原路还原",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    if (batches.isNotEmpty()) {
                        TextButton(onClick = onClearHistory) {
                            Text("清空记录", color = colors.onSurfaceVariant)
                        }
                    }
                }
            )
        }
    ) { padding ->
        if (batches.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = null,
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(48.dp)
                    )
                    Text("暂无整理操作记录", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "整理后的每一次单张或批量操作都会安全记录在这里",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(batches, key = { it.batchId }) { batch ->
                    val (icon, tint) = when (batch.action) {
                        OperationAction.MOVE -> Icons.AutoMirrored.Rounded.DriveFileMove to colors.primary
                        OperationAction.COPY -> Icons.Rounded.FileCopy to AmberAccent
                        OperationAction.TRASH -> Icons.Rounded.DeleteOutline to RoseDanger
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.surface)
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(tint.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${batch.action.displayName} ${batch.count} 项 → 「${batch.categoryName}」",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${batch.sampleFileName}${if (batch.count > 1) " 等 ${batch.count} 个文件" else ""}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${formatter.format(Date(batch.timestampMs))} · ${MediaItem.formatFileSize(batch.totalBytes)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        if (batch.canUndo) {
                            FilledTonalButton(
                                onClick = { onUndoBatch(batch.batchId) },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.Undo,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("撤销")
                            }
                        } else {
                            Text("已撤销", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}
