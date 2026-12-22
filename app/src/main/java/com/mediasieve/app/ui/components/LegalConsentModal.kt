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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.mediasieve.app.data.legal.LegalDocType
import com.mediasieve.app.data.legal.LegalDocuments
import com.mediasieve.app.ui.theme.AmberAccent
import com.mediasieve.app.ui.theme.RoseDanger

@Composable
fun LegalDocumentDialog(
    docType: LegalDocType,
    onDismiss: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface.copy(alpha = 0.98f),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = when (docType) {
                        LegalDocType.USER_AGREEMENT -> Icons.Rounded.Description
                        LegalDocType.PRIVACY_POLICY -> Icons.Rounded.PrivacyTip
                        LegalDocType.DISCLAIMER -> Icons.Rounded.WarningAmber
                    },
                    contentDescription = null,
                    tint = if (docType == LegalDocType.DISCLAIMER) AmberAccent else colors.primary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(docType.title, style = MaterialTheme.typography.titleLarge)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = LegalDocuments.contentFor(docType),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurface
                )
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("我已知晓")
            }
        }
    )
}

/**
 * First-launch consent modal requiring explicit acknowledgement of the
 * User Agreement, Privacy Policy, and Disclaimer before operating on local files.
 */
@Composable
fun FirstLaunchLegalConsentDialog(
    onAccept: () -> Unit,
    onDeclineAndExit: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var readingDoc by remember { mutableStateOf<LegalDocType?>(null) }

    readingDoc?.let { doc ->
        LegalDocumentDialog(
            docType = doc,
            onDismiss = { readingDoc = null }
        )
    }

    AlertDialog(
        onDismissRequest = { /* Explicit decision required */ },
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false
        ),
        containerColor = colors.surface.copy(alpha = 0.99f),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Gavel,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("用户协议、隐私政策与免责声明", style = MaterialTheme.typography.titleMedium)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = LegalDocuments.CONSENT_SUMMARY,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurface
                )

                Text(
                    text = "点击下方条目可阅读完整全文：",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant
                )

                LegalDocType.entries.forEach { doc ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.surfaceVariant)
                            .clickable { readingDoc = doc }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "《${doc.title}》",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.primary
                            )
                            Text(
                                text = doc.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant
                            )
                        }
                        Text("查看全文", style = MaterialTheme.typography.labelSmall, color = colors.primary)
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "点击「同意并继续」即表示您已充分阅读、理解并同意上述全部协议与免责条款。",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(onClick = onAccept) {
                Text("同意并继续", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDeclineAndExit) {
                Text("不同意并退出", color = RoseDanger)
            }
        }
    )
}
