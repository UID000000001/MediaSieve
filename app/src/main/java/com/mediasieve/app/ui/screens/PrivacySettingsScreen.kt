package com.mediasieve.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhonelinkLock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mediasieve.app.BuildConfig
import com.mediasieve.app.data.model.ConflictPolicy
import com.mediasieve.app.data.prefs.AppSettings
import com.mediasieve.app.ui.theme.LocalAppVisualContext
import com.mediasieve.app.ui.theme.RoseDanger

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacySettingsScreen(
    settings: AppSettings,
    canUseBiometrics: Boolean,
    deviceHasLockScreen: Boolean,
    latestGeneratedRecoveryCode: String?,
    onBack: () -> Unit,
    onNavigateAppearance: () -> Unit,
    onNavigateAbout: () -> Unit,
    onSetPin: (String) -> Unit,
    onClearPin: () -> Unit,
    onSetBiometric: (Boolean) -> Unit,
    onSetAppLockOnLaunch: (Boolean) -> Unit,
    onSetProtectPrivateCategories: (Boolean) -> Unit,
    onSetAllowDeviceCredentialRecovery: (Boolean) -> Unit,
    onSaveSecurityQuestion: (String, String) -> Unit,
    onClearSecurityQuestion: () -> Unit,
    onGenerateRecoveryCode: () -> Unit,
    onDismissGeneratedRecoveryCode: () -> Unit,
    onClearRecoveryCode: () -> Unit,
    onSetFlagSecure: (Boolean) -> Unit,
    onSetDefaultDiscreetBlur: (Boolean) -> Unit,
    onSetDisguisePrivateNames: (Boolean) -> Unit,
    onSetHidePrivateInDiscreet: (Boolean) -> Unit,
    onSetConflictPolicy: (ConflictPolicy) -> Unit,
    onSetCopyMode: (Boolean) -> Unit,
    onSetFourWayGesture: (Boolean) -> Unit,
    onNotifyCopied: (String) -> Unit
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val visual = LocalAppVisualContext.current

    var showPinDialog by remember { mutableStateOf(false) }
    var showSecurityQuestionDialog by remember { mutableStateOf(false) }

    if (showPinDialog) {
        SetPinDialog(
            isChanging = settings.hasPin,
            onConfirmPin = { pin ->
                onSetPin(pin)
                showPinDialog = false
            },
            onDismiss = { showPinDialog = false }
        )
    }

    if (showSecurityQuestionDialog) {
        SecurityQuestionDialog(
            initialQuestion = settings.securityQuestion,
            onConfirm = { q, a ->
                onSaveSecurityQuestion(q, a)
                showSecurityQuestionDialog = false
            },
            onDismiss = { showSecurityQuestionDialog = false }
        )
    }

    if (latestGeneratedRecoveryCode != null) {
        AlertDialog(
            onDismissRequest = onDismissGeneratedRecoveryCode,
            containerColor = colors.surface.copy(alpha = 0.98f),
            title = { Text("请妥善保存备用恢复码") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "这是你专属的 12 位一次性/备用恢复码（仅此次明文展示，应用内只保存加密哈希）。忘记密码时输入此码即可直接重置密码且不丢任何数据：",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.primaryContainer)
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = latestGeneratedRecoveryCode,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.onPrimaryContainer
                        )
                        IconButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("RaylineRecoveryCode", latestGeneratedRecoveryCode))
                                onNotifyCopied("已复制恢复码到剪贴板")
                            }
                        ) {
                            Icon(
                                Icons.Rounded.ContentCopy,
                                contentDescription = "复制恢复码",
                                tint = colors.primary
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = onDismissGeneratedRecoveryCode) {
                    Text("我已保存")
                }
            }
        )
    }

    val enabledRecoveryLabels = buildList {
        if (settings.allowDeviceCredentialRecovery && deviceHasLockScreen) add("系统锁屏")
        if (settings.hasSecurityQuestion) add("密保问题")
        if (settings.hasRecoveryCode) add("备用恢复码")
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
                        Text("隐私保护与整理设置", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "密码锁 · 双重找回 · 防社死 · 外观与文件策略",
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
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Quick link to Appearance & Custom Background Studio
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.surface)
                        .clickable(onClick = onNavigateAppearance)
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("外观、浅深色模式与自定义背景", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "切换白天/夜间主题、设置壁纸并自动取色与自适应对比度",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = colors.onSurfaceVariant
                    )
                }
            }

            // Quick link to About, Update Checker, Repo/Author & Legal Docs
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.surface)
                        .clickable(onClick = onNavigateAbout)
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "关于折光归序 · 检查更新与免责声明 (v${BuildConfig.VERSION_NAME})",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            "检测 GitHub 新版本、查看项目仓库/作者首页、用户协议与隐私政策",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = colors.onSurfaceVariant
                    )
                }
            }

            // Section 1: PIN & Biometric Lock
            item {
                SettingsCard(title = "隐私密码与生物识别锁") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { showPinDialog = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (settings.hasPin) "修改 4 位密码" else "设置 4 位隐私密码")
                        }
                        if (settings.hasPin) {
                            OutlinedButton(
                                onClick = onClearPin,
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = RoseDanger)
                            ) {
                                Text("清除密码")
                            }
                        }
                    }

                    SettingsSwitchRow(
                        title = "指纹 / 面部生物识别解锁",
                        subtitle = if (canUseBiometrics) "配合隐私密码快速解锁私密目录与应用" else "当前设备未开启或不支持生物识别",
                        checked = settings.biometricEnabled,
                        enabled = settings.hasPin && canUseBiometrics,
                        onCheckedChange = onSetBiometric
                    )
                    SettingsSwitchRow(
                        title = "保护私密分类与模糊解锁",
                        subtitle = "查看私密分类目录或关闭防社死模糊模式时需要验证密码",
                        checked = settings.protectPrivateCategories,
                        enabled = settings.hasPin,
                        onCheckedChange = onSetProtectPrivateCategories
                    )
                    SettingsSwitchRow(
                        title = "应用启动锁",
                        subtitle = "每次打开折光归序时先验证密码或指纹",
                        checked = settings.appLockOnLaunch,
                        enabled = settings.hasPin,
                        onCheckedChange = onSetAppLockOnLaunch
                    )
                }
            }

            // Section 2: Dual-Method Forgot PIN Recovery (Both configurable, either unlocks!)
            item {
                SettingsCard(title = "忘记密码找回（可同时配置，完成任一均可找回）") {
                    Text(
                        text = if (enabledRecoveryLabels.isEmpty()) {
                            "尚未启用任何找回方式。强烈建议同时开启下方多种方式，避免忘密码后需要清除应用数据。"
                        } else {
                            "当前已启用 ${enabledRecoveryLabels.size} 种找回方式：${enabledRecoveryLabels.joinToString(" + ")}。忘密码时通过任意一种验证即可直接重置密码，所有分类与数据完整保留。"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (enabledRecoveryLabels.isEmpty()) RoseDanger else colors.primary
                    )

                    // Method 1: Android System Device Credential
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.surfaceVariant)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Rounded.PhonelinkLock,
                                    contentDescription = null,
                                    tint = colors.primary,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("方式一：手机系统锁屏验证重置", style = MaterialTheme.typography.titleMedium)
                            }
                            Text(
                                text = if (deviceHasLockScreen) {
                                    "忘密码时用手机锁屏密码、图案、指纹或面部验证即可重置"
                                } else {
                                    "当前手机未设置系统锁屏密码，请先在系统设置开启或使用方式二"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.allowDeviceCredentialRecovery && deviceHasLockScreen,
                            enabled = deviceHasLockScreen,
                            onCheckedChange = onSetAllowDeviceCredentialRecovery
                        )
                    }

                    HorizontalDivider(color = colors.outlineVariant)

                    // Method 2A: Security Question
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.AutoMirrored.Rounded.HelpOutline,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("方式二（A）：自定义密保问题", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            text = if (settings.hasSecurityQuestion) {
                                "已设置问题：「${settings.securityQuestion}」（答案已加盐哈希存储）"
                            } else {
                                "未设置。可与方式一同时生效，忘密码时答对即可重置。"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { showSecurityQuestionDialog = true },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(if (settings.hasSecurityQuestion) "修改密保问题" else "设置密保问题")
                            }
                            if (settings.hasSecurityQuestion) {
                                TextButton(
                                    onClick = onClearSecurityQuestion,
                                    colors = ButtonDefaults.textButtonColors(contentColor = RoseDanger)
                                ) {
                                    Text("清除")
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = colors.outlineVariant)

                    // Method 2B: 12-char Backup Recovery Code
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.Key,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("方式二（B）：12 位备用恢复码", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            text = if (settings.hasRecoveryCode) {
                                "已生成并启用恢复码（重新生成会使旧恢复码失效）"
                            } else {
                                "可生成一个离线 12 位恢复码记在备忘录，作为最后一道保险。"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = onGenerateRecoveryCode,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(if (settings.hasRecoveryCode) "重新生成恢复码" else "生成 12 位恢复码")
                            }
                            if (settings.hasRecoveryCode) {
                                TextButton(
                                    onClick = onClearRecoveryCode,
                                    colors = ButtonDefaults.textButtonColors(contentColor = RoseDanger)
                                ) {
                                    Text("清除")
                                }
                            }
                        }
                    }
                }
            }

            // Section 3: Anti-Embarrassment / Discreet Mode
            item {
                SettingsCard(title = "防社死与屏幕保护") {
                    SettingsSwitchRow(
                        title = "防截屏与多任务后台防偷窥 (FLAG_SECURE)",
                        subtitle = "开启后禁止系统截屏，切到后台任务列表时自动隐藏画面预览",
                        checked = settings.flagSecureEnabled,
                        onCheckedChange = onSetFlagSecure
                    )
                    SettingsSwitchRow(
                        title = "启动时默认开启防社死模糊",
                        subtitle = "所有缩略图与大图默认遮罩模糊，全屏模式下按住可临时预览",
                        checked = settings.defaultDiscreetBlur,
                        onCheckedChange = onSetDefaultDiscreetBlur
                    )
                    SettingsSwitchRow(
                        title = "模糊模式下伪装敏感分类名称",
                        subtitle = "例如将「私密收藏」显示为自定义的「系统归档」",
                        checked = settings.disguisePrivateNames,
                        onCheckedChange = onSetDisguisePrivateNames
                    )
                    SettingsSwitchRow(
                        title = "模糊模式下隐藏敏感分类按钮",
                        subtitle = "开启防社死后，底部快捷栏暂不显示标记为私密的分类",
                        checked = settings.hidePrivateInDiscreet,
                        onCheckedChange = onSetHidePrivateInDiscreet
                    )
                }
            }

            // Section 4: File Operation & Triage Behavior
            item {
                SettingsCard(title = "整理与手势行为") {
                    SettingsSwitchRow(
                        title = "默认使用「复制」而非「移动」",
                        subtitle = "关闭（推荐）：直接移动文件释放原目录；开启：保留原文件并复制副本",
                        checked = settings.copyInsteadOfMove,
                        onCheckedChange = onSetCopyMode
                    )
                    SettingsSwitchRow(
                        title = "全屏模式启用「四向快划分类」",
                        subtitle = "开启后上/下/左/右滑动直接按绑定方向秒分；关闭则左右切换、上滑进回收站",
                        checked = settings.fourWayGestureMode,
                        onCheckedChange = onSetFourWayGesture
                    )

                    Spacer(modifier = Modifier.height(4.dp))
                    Text("同名文件冲突策略", style = MaterialTheme.typography.titleMedium)
                    ConflictPolicy.entries.forEach { policy ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (settings.conflictPolicy == policy) colors.primaryContainer.copy(alpha = 0.55f)
                                    else colors.surfaceVariant
                                )
                                .clickable { onSetConflictPolicy(policy) }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = settings.conflictPolicy == policy,
                                onClick = { onSetConflictPolicy(policy) }
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Column {
                                Text(policy.displayName, style = MaterialTheme.typography.bodyMedium, color = colors.onSurface)
                                Text(policy.description, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Card(
        colors = CardDefaults.cardColors(containerColor = colors.surface),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = colors.primary)
            content()
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = if (enabled) colors.onSurface else colors.onSurfaceVariant
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun SetPinDialog(
    isChanging: Boolean,
    onConfirmPin: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var pin1 by remember { mutableStateOf("") }
    var pin2 by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface.copy(alpha = 0.98f),
        title = { Text(if (isChanging) "修改 4 位隐私密码" else "设置 4 位隐私密码") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = pin1,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pin1 = it },
                    label = { Text("输入 4 位数字密码") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = pin2,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pin2 = it },
                    label = { Text("再次确认 4 位数字密码") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                error?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = RoseDanger)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        pin1.length != 4 -> error = "请输入完整的 4 位数字"
                        pin1 != pin2 -> error = "两次输入的密码不一致"
                        else -> onConfirmPin(pin1)
                    }
                }
            ) { Text("保存密码") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SecurityQuestionDialog(
    initialQuestion: String,
    onConfirm: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val suggestions = listOf(
        "我最喜欢的动漫角色是？",
        "我第一部手机的品牌？",
        "我最常去的城市是？",
        "我的宠物或昵称叫什么？"
    )
    var question by remember { mutableStateOf(initialQuestion) }
    var answer by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface.copy(alpha = 0.98f),
        title = { Text("设置自定义密保问题") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("可点选常用问题或自行输入：", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    suggestions.forEach { preset ->
                        FilterChip(
                            selected = question == preset,
                            onClick = { question = preset },
                            label = { Text(preset, fontSize = 11.sp) }
                        )
                    }
                }
                OutlinedTextField(
                    value = question,
                    onValueChange = {
                        question = it
                        error = null
                    },
                    label = { Text("密保问题") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = answer,
                    onValueChange = {
                        answer = it
                        error = null
                    },
                    label = { Text("密保答案（不区分大小写）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                error?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = RoseDanger)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        question.isBlank() -> error = "请输入密保问题"
                        answer.trim().isEmpty() -> error = "请输入密保答案"
                        else -> onConfirm(question.trim(), answer.trim())
                    }
                }
            ) { Text("保存密保") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}
