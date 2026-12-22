package com.mediasieve.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhonelinkLock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mediasieve.app.ui.theme.RoseDanger

@Composable
fun PinLockOverlay(
    title: String,
    subtitle: String = "请输入 4 位隐私密码",
    showBiometricButton: Boolean = false,
    allowCancel: Boolean = false,
    // Dual-method Forgot PIN recovery props
    canRecoverViaDeviceCredential: Boolean = false,
    hasSecurityQuestion: Boolean = false,
    securityQuestionText: String = "",
    hasRecoveryCode: Boolean = false,
    isRecoveryResetStepOpen: Boolean = false,
    onRequestBiometric: () -> Unit = {},
    onVerifyPin: (String) -> Boolean,
    onRequestDeviceCredentialRecovery: () -> Unit = {},
    onVerifySecurityAnswer: (String) -> Boolean = { false },
    onVerifyRecoveryCode: (String) -> Boolean = { false },
    onCompleteRecoveryWithNewPin: (String) -> Unit = {},
    onCompleteRecoveryByClearingPin: () -> Unit = {},
    onDismissRecoveryResetStep: () -> Unit = {},
    onCancel: () -> Unit = {}
) {
    val colors = MaterialTheme.colorScheme
    var entered by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var showForgotDialog by remember { mutableStateOf(false) }

    val hasAnyRecovery = canRecoverViaDeviceCredential || hasSecurityQuestion || hasRecoveryCode

    fun appendDigit(digit: String) {
        if (entered.length >= 4) return
        errorMsg = null
        val next = entered + digit
        entered = next
        if (next.length == 4) {
            val ok = onVerifyPin(next)
            if (!ok) {
                errorMsg = "密码错误，请重试"
                entered = ""
            }
        }
    }

    if (showForgotDialog && !isRecoveryResetStepOpen) {
        ForgotPinRecoveryDialog(
            canRecoverViaDeviceCredential = canRecoverViaDeviceCredential,
            hasSecurityQuestion = hasSecurityQuestion,
            securityQuestionText = securityQuestionText,
            hasRecoveryCode = hasRecoveryCode,
            onTriggerDeviceCredential = {
                showForgotDialog = false
                onRequestDeviceCredentialRecovery()
            },
            onVerifySecurityAnswer = { ans ->
                val ok = onVerifySecurityAnswer(ans)
                if (ok) showForgotDialog = false
                ok
            },
            onVerifyRecoveryCode = { code ->
                val ok = onVerifyRecoveryCode(code)
                if (ok) showForgotDialog = false
                ok
            },
            onDismiss = { showForgotDialog = false }
        )
    }

    if (isRecoveryResetStepOpen) {
        ResetPinAfterRecoveryDialog(
            onSetNewPin = onCompleteRecoveryWithNewPin,
            onClearPin = onCompleteRecoveryByClearingPin,
            onDismiss = onDismissRecoveryResetStep
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background.copy(alpha = 0.98f))
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(colors.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(28.dp)
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(title, style = MaterialTheme.typography.headlineSmall, color = colors.onBackground)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = errorMsg ?: subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (errorMsg != null) RoseDanger else colors.onSurfaceVariant
                )
            }

            // 4 PIN dots
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                repeat(4) { idx ->
                    val filled = idx < entered.length
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(if (filled) colors.primary else Color.Transparent)
                            .border(
                                2.dp,
                                if (filled) colors.primary else colors.onSurfaceVariant,
                                CircleShape
                            )
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Numeric keypad
            val rows = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9")
            )
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                rows.forEach { rowDigits ->
                    Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                        rowDigits.forEach { digit ->
                            KeypadButton(label = digit, onClick = { appendDigit(digit) })
                        }
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(22.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (showBiometricButton) {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .background(colors.surfaceVariant)
                                .clickable { onRequestBiometric() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Fingerprint,
                                contentDescription = "指纹解锁",
                                tint = colors.primary,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.size(68.dp))
                    }

                    KeypadButton(label = "0", onClick = { appendDigit("0") })

                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(colors.surfaceVariant)
                            .clickable {
                                if (entered.isNotEmpty()) {
                                    entered = entered.dropLast(1)
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Backspace,
                            contentDescription = "删除",
                            tint = colors.onSurface,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (hasAnyRecovery) {
                    TextButton(onClick = { showForgotDialog = true }) {
                        Text("忘记密码？", color = colors.primary)
                    }
                }
                if (allowCancel) {
                    TextButton(onClick = onCancel) {
                        Text("取消", color = colors.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun ForgotPinRecoveryDialog(
    canRecoverViaDeviceCredential: Boolean,
    hasSecurityQuestion: Boolean,
    securityQuestionText: String,
    hasRecoveryCode: Boolean,
    onTriggerDeviceCredential: () -> Unit,
    onVerifySecurityAnswer: (String) -> Boolean,
    onVerifyRecoveryCode: (String) -> Boolean,
    onDismiss: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var answerInput by remember { mutableStateOf("") }
    var answerError by remember { mutableStateOf<String?>(null) }
    var codeInput by remember { mutableStateOf("") }
    var codeError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface.copy(alpha = 0.98f),
        title = { Text("找回 / 重置隐私密码") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    "完成以下任意一种已启用的验证方式，即可直接重置密码并保留全部数据与分类配置。",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )

                // Method 1: Android System Device Credential (Lock screen PIN / Pattern / Fingerprint / Face)
                if (canRecoverViaDeviceCredential) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.primaryContainer.copy(alpha = 0.45f))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.PhonelinkLock,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("方式一：手机系统锁屏验证", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            "调用手机自带的锁屏密码、图案、指纹或面部验证身份。",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                        Button(
                            onClick = onTriggerDeviceCredential,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("立即使用系统锁屏验证")
                        }
                    }
                }

                // Method 2A: Security Question
                if (hasSecurityQuestion) {
                    if (canRecoverViaDeviceCredential) {
                        HorizontalDivider(color = colors.outlineVariant)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.AutoMirrored.Rounded.HelpOutline,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("方式二：回答密保问题", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            text = "问题：$securityQuestionText",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = colors.onSurface
                        )
                        OutlinedTextField(
                            value = answerInput,
                            onValueChange = {
                                answerInput = it
                                answerError = null
                            },
                            label = { Text("输入密保答案") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        answerError?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = RoseDanger)
                        }
                        OutlinedButton(
                            enabled = answerInput.isNotBlank(),
                            onClick = {
                                if (!onVerifySecurityAnswer(answerInput)) {
                                    answerError = "密保答案不正确，请检查后再试"
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("验证密保答案")
                        }
                    }
                }

                // Method 2B: Backup Recovery Code
                if (hasRecoveryCode) {
                    if (canRecoverViaDeviceCredential || hasSecurityQuestion) {
                        HorizontalDivider(color = colors.outlineVariant)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.Key,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("备用方式：输入 12 位恢复码", style = MaterialTheme.typography.titleMedium)
                        }
                        OutlinedTextField(
                            value = codeInput,
                            onValueChange = {
                                codeInput = it
                                codeError = null
                            },
                            label = { Text("例如 XXXX-XXXX-XXXX") },
                            placeholder = { Text("不区分大小写，可省略短横线") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        codeError?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = RoseDanger)
                        }
                        OutlinedButton(
                            enabled = codeInput.isNotBlank(),
                            onClick = {
                                if (!onVerifyRecoveryCode(codeInput)) {
                                    codeError = "恢复码无效，请核对后重试"
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("验证恢复码")
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("关闭") }
        }
    )
}

@Composable
private fun ResetPinAfterRecoveryDialog(
    onSetNewPin: (String) -> Unit,
    onClearPin: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var pin1 by remember { mutableStateOf("") }
    var pin2 by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface.copy(alpha = 0.98f),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("身份验证通过")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "请设置新的 4 位隐私密码，或直接清除密码锁并立即进入。",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
                OutlinedTextField(
                    value = pin1,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pin1 = it },
                    label = { Text("输入新 4 位密码") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = pin2,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pin2 = it },
                    label = { Text("再次确认新密码") },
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
                        else -> onSetNewPin(pin1)
                    }
                }
            ) { Text("保存新密码并解锁") }
        },
        dismissButton = {
            TextButton(
                colors = ButtonDefaults.textButtonColors(contentColor = RoseDanger),
                onClick = onClearPin
            ) {
                Text("直接清除密码锁")
            }
        }
    )
}

@Composable
private fun KeypadButton(label: String, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .size(68.dp)
            .clip(CircleShape)
            .background(colors.surfaceVariant)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 24.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.onSurface
        )
    }
}
