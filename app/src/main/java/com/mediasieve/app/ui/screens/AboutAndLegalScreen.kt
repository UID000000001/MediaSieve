package com.mediasieve.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mediasieve.app.BuildConfig
import com.mediasieve.app.data.legal.LegalDocType
import com.mediasieve.app.data.legal.LegalDocuments
import com.mediasieve.app.data.model.MediaItem
import com.mediasieve.app.data.update.UpdateCheckResult
import com.mediasieve.app.ui.components.LegalDocumentDialog
import com.mediasieve.app.ui.theme.AmberAccent
import com.mediasieve.app.ui.theme.LocalAppVisualContext
import com.mediasieve.app.ui.theme.RoseDanger

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutAndLegalScreen(
    isCheckingUpdate: Boolean,
    updateResult: UpdateCheckResult?,
    onBack: () -> Unit,
    onCheckForUpdate: () -> Unit,
    onDismissUpdateResult: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onNotifyCopied: (String) -> Unit
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val visual = LocalAppVisualContext.current

    var viewingLegalDoc by remember { mutableStateOf<LegalDocType?>(null) }

    viewingLegalDoc?.let { doc ->
        LegalDocumentDialog(
            docType = doc,
            onDismiss = { viewingLegalDoc = null }
        )
    }

    // Update Available modal dialog
    if (updateResult is UpdateCheckResult.UpdateAvailable) {
        val latest = updateResult.latest
        AlertDialog(
            onDismissRequest = onDismissUpdateResult,
            containerColor = colors.surface.copy(alpha = 0.98f),
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("发现新版本 ${latest.tagName}")
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "当前版本：v${updateResult.currentVersion}  →  最新版本：${latest.tagName}",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.primary
                    )
                    if (latest.apkSizeBytes > 0L) {
                        Text(
                            text = "安装包：${latest.apkFileName ?: "APK"} (${MediaItem.formatFileSize(latest.apkSizeBytes)})" +
                                if (latest.publishedAt.isNotBlank()) " · ${latest.publishedAt}" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                    HorizontalDivider(color = colors.outlineVariant)
                    Text(
                        text = latest.releaseNotes,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurface
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onOpenUrl(latest.apkDownloadUrl ?: latest.releasePageUrl)
                        onDismissUpdateResult()
                    }
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (latest.apkDownloadUrl != null) "下载新版本 APK" else "前往 Release 页面")
                }
            },
            dismissButton = {
                Row {
                    if (latest.apkDownloadUrl != null) {
                        TextButton(
                            onClick = {
                                onOpenUrl(latest.releasePageUrl)
                                onDismissUpdateResult()
                            }
                        ) {
                            Text("查看发布页")
                        }
                    }
                    TextButton(onClick = onDismissUpdateResult) {
                        Text("稍后")
                    }
                }
            }
        )
    }

    fun copyUrl(label: String, url: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, url))
        onNotifyCopied("已复制$label：$url")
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
                        Text("关于媒筛与法律声明", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "版本更新检测 · 开源项目地址 · 协议与免责声明",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant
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
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // App Hero Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = colors.surface),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(15.dp))
                                .background(colors.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("媒筛 MediaSieve", style = MaterialTheme.typography.headlineSmall)
                            Text(
                                text = "当前版本 v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.primary
                            )
                            Text(
                                text = "离线智能预筛 · 跨目录整理 · 极速精分与隐私保护",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Section 1: Version & Update Check
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = colors.surface),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = colors.primary, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("应用版本更新检测", style = MaterialTheme.typography.titleMedium, color = colors.primary)
                        }

                        Text(
                            text = "点击检测将向 GitHub Releases 查询最新版本（仅读取公开版本号，绝不上传任何本地文件或隐私信息）。",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )

                        when (updateResult) {
                            is UpdateCheckResult.UpToDate -> {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(colors.primaryContainer.copy(alpha = 0.5f))
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = colors.primary, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "当前已是最新版本（v${updateResult.currentVersion}，最新标签 ${updateResult.latestTag}）",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.onSurface
                                    )
                                }
                            }

                            is UpdateCheckResult.Error -> {
                                Text(
                                    text = updateResult.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = RoseDanger
                                )
                            }

                            else -> Unit
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                enabled = !isCheckingUpdate,
                                onClick = onCheckForUpdate,
                                modifier = Modifier.weight(1f)
                            ) {
                                if (isCheckingUpdate) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = colors.onPrimary
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("正在检测更新…")
                                } else {
                                    Icon(Icons.Rounded.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("立即检查更新", fontWeight = FontWeight.SemiBold)
                                }
                            }
                            OutlinedButton(
                                onClick = { onOpenUrl(LegalDocuments.RELEASES_URL) }
                            ) {
                                Text("发布历史")
                            }
                        }
                    }
                }
            }

            // Section 2: Project Repository & Author Homepage
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = colors.surface),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("开源项目与作者信息", style = MaterialTheme.typography.titleMedium, color = colors.primary)

                        ExternalLinkRow(
                            title = "项目开源地址 (GitHub)",
                            subtitle = LegalDocuments.REPO_URL,
                            icon = Icons.Rounded.Code,
                            onOpen = { onOpenUrl(LegalDocuments.REPO_URL) },
                            onCopy = { copyUrl("项目地址", LegalDocuments.REPO_URL) }
                        )

                        ExternalLinkRow(
                            title = "作者首页 (${LegalDocuments.AUTHOR_NAME})",
                            subtitle = LegalDocuments.AUTHOR_URL,
                            icon = Icons.Rounded.Person,
                            onOpen = { onOpenUrl(LegalDocuments.AUTHOR_URL) },
                            onCopy = { copyUrl("作者首页", LegalDocuments.AUTHOR_URL) }
                        )

                        ExternalLinkRow(
                            title = "问题反馈与功能建议 (Issues)",
                            subtitle = LegalDocuments.ISSUES_URL,
                            icon = Icons.Rounded.BugReport,
                            onOpen = { onOpenUrl(LegalDocuments.ISSUES_URL) },
                            onCopy = { copyUrl("反馈地址", LegalDocuments.ISSUES_URL) }
                        )
                    }
                }
            }

            // Section 3: Legal Documents (User Agreement, Privacy Policy, Disclaimer)
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = colors.surface),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("用户协议、隐私政策与免责声明", style = MaterialTheme.typography.titleMedium, color = colors.primary)
                        Text(
                            text = "本应用为纯本地离线工具，点击以下条目可随时查阅完整条款：",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )

                        LegalRow(
                            docType = LegalDocType.USER_AGREEMENT,
                            icon = Icons.Rounded.Description,
                            tint = colors.primary,
                            onClick = { viewingLegalDoc = LegalDocType.USER_AGREEMENT }
                        )
                        LegalRow(
                            docType = LegalDocType.PRIVACY_POLICY,
                            icon = Icons.Rounded.PrivacyTip,
                            tint = colors.primary,
                            onClick = { viewingLegalDoc = LegalDocType.PRIVACY_POLICY }
                        )
                        LegalRow(
                            docType = LegalDocType.DISCLAIMER,
                            icon = Icons.Rounded.WarningAmber,
                            tint = AmberAccent,
                            onClick = { viewingLegalDoc = LegalDocType.DISCLAIMER }
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun ExternalLinkRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onOpen: () -> Unit,
    onCopy: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surfaceVariant)
            .clickable(onClick = onOpen)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = colors.primary, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(onClick = onCopy, modifier = Modifier.size(34.dp)) {
            Icon(
                Icons.Rounded.ContentCopy,
                contentDescription = "复制链接",
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(17.dp)
            )
        }
        Icon(
            Icons.AutoMirrored.Rounded.OpenInNew,
            contentDescription = "打开网页",
            tint = colors.primary,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun LegalRow(
    docType: LegalDocType,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text("《${docType.title}》", style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
            Text(docType.subtitle, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        Icon(
            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = colors.onSurfaceVariant
        )
    }
}
