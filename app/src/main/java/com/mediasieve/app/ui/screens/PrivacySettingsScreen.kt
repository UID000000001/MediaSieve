package com.mediasieve.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.mediasieve.app.data.model.ConflictPolicy
import com.mediasieve.app.data.prefs.AppSettings
import com.mediasieve.app.ui.theme.MintPrimary
import com.mediasieve.app.ui.theme.ObsidianBg
import com.mediasieve.app.ui.theme.RoseDanger
import com.mediasieve.app.ui.theme.SurfaceCard
import com.mediasieve.app.ui.theme.SurfaceElevated
import com.mediasieve.app.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacySettingsScreen(
    settings: AppSettings,
    canUseBiometrics: Boolean,
    onBack: () -> Unit,
    onSetPin: (String) -> Unit,
    onClearPin: () -> Unit,
    onSetBiometric: (Boolean) -> Unit,
    onSetAppLockOnLaunch: (Boolean) -> Unit,
    onSetProtectPrivateCategories: (Boolean) -> Unit,
    onSetFlagSecure: (Boolean) -> Unit,
    onSetDefaultDiscreetBlur: (Boolean) -> Unit,
    onSetDisguisePrivateNames: (Boolean) -> Unit,
    onSetHidePrivateInDiscreet: (Boolean) -> Unit,
    onSetConflictPolicy: (ConflictPolicy) -> Unit,
    onSetCopyMode: (Boolean) -> Unit,
    onSetFourWayGesture: (Boolean) -> Unit
) {
    var showPinDialog by remember { mutableStateOf(false) }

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

    Scaffold(
        containerColor = ObsidianBg,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ObsidianBg),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                    }
                },
                title = {
                    Column {
                        Text("隐私保护与整理设置", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "密码锁 · 防社死模糊 · 后台防偷窥 · 文件策略",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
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
                        subtitle = "每次打开媒筛时先验证密码或指纹",
                        checked = settings.appLockOnLaunch,
                        enabled = settings.hasPin,
                        onCheckedChange = onSetAppLockOnLaunch
                    )
                }
            }

            // Section 2: Anti-Embarrassment / Discreet Mode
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

            // Section 3: File Operation & Triage Behavior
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
                                    if (settings.conflictPolicy == policy) MintPrimary.copy(alpha = 0.12f)
                                    else SurfaceElevated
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
                                Text(policy.displayName, style = MaterialTheme.typography.bodyMedium)
                                Text(policy.description, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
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
    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceCard),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MintPrimary)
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
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else TextSecondary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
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
    var pin1 by remember { mutableStateOf("") }
    var pin2 by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceCard,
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
