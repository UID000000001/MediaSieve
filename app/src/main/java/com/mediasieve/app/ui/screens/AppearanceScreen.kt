package com.mediasieve.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mediasieve.app.data.prefs.AppSettings
import com.mediasieve.app.ui.theme.LocalAppVisualContext
import com.mediasieve.app.ui.theme.RoseDanger
import com.mediasieve.app.ui.theme.ThemeMode
import com.mediasieve.app.ui.theme.ThemePresets
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AppearanceScreen(
    settings: AppSettings,
    isImportingBackground: Boolean,
    onBack: () -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSelectAccentColor: (Long, Boolean) -> Unit,
    onPickBackgroundImage: () -> Unit,
    onClearBackground: () -> Unit,
    onSetScrimAlpha: (Float) -> Unit,
    onSetBlurDp: (Float) -> Unit,
    onSetCardOpacity: (Float) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val visual = LocalAppVisualContext.current

    Scaffold(
        containerColor = visual.scaffoldContainerColor(),
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = visual.topBarContainerColor()
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                    }
                },
                title = {
                    Column {
                        Text("外观、深浅模式与自定义背景", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "支持浅/深色切换、壁纸自动取色与自适应对比度优化",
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
            // Live Preview Banner
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = colors.surface),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (visual.isDark) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "实时视觉预览 · 当前为${if (visual.isDark) "深色" else "浅色"}主题",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.onSurface
                            )
                        }
                        Text(
                            text = if (visual.hasCustomBackground) {
                                val bgTone = if (settings.backgroundIsDark) "偏暗壁纸" else "偏亮壁纸"
                                "已应用自定义背景（检测为 $bgTone），已自动调整遮罩与卡片通透度确保文字清晰。"
                            } else {
                                "使用动态莫奈和谐色板，主色、容器色与中性底色自动联动协调。"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.primary)
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text("主按钮效果", color = colors.onPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.primaryContainer)
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text("标签容器", color = colors.onPrimaryContainer, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.surfaceVariant)
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text("次级卡片", color = colors.onSurface, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            // Section 1: Light / Dark / System / Auto-by-Background Mode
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
                        Text("浅色 / 深色模式", style = MaterialTheme.typography.titleMedium, color = colors.primary)
                        ThemeMode.entries.forEach { mode ->
                            val selected = settings.themeMode == mode
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (selected) colors.primaryContainer.copy(alpha = 0.55f)
                                        else colors.surfaceVariant
                                    )
                                    .clickable { onSelectThemeMode(mode) }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = selected,
                                    onClick = { onSelectThemeMode(mode) }
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(mode.displayName, style = MaterialTheme.typography.bodyMedium, color = colors.onSurface)
                                    Text(mode.description, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }

            // Section 2: Custom Background + Palette Extraction + Light/Dark Optimization Sliders
            item {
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
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Wallpaper, contentDescription = null, tint = colors.primary, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("自定义背景与智能取色", style = MaterialTheme.typography.titleMedium, color = colors.primary)
                        }
                        Text(
                            "选中任意图片作为背景后，会自动复制到应用内部安全保存（整理移动原图也不会失效），同时分析明暗度优化浅深模式并提取主题色。",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                enabled = !isImportingBackground,
                                onClick = onPickBackgroundImage,
                                modifier = Modifier.weight(1f)
                            ) {
                                if (isImportingBackground) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = colors.onPrimary
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("提取主题色中…")
                                } else {
                                    Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (visual.hasCustomBackground) "更换背景图片" else "选择背景图片")
                                }
                            }
                            if (visual.hasCustomBackground) {
                                OutlinedButton(onClick = onClearBackground) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = RoseDanger, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("恢复纯色", color = RoseDanger)
                                }
                            }
                        }

                        // Extracted Swatches from Custom Background
                        if (visual.hasCustomBackground && settings.backgroundExtractedColors.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = colors.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        "从背景提取的主题色（点选切换）",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.onSurface
                                    )
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    settings.backgroundExtractedColors.forEach { hex ->
                                        val isSelected = settings.useBackgroundAccent && settings.accentColorHex == hex
                                        ColorSwatchCircle(
                                            color = Color(hex),
                                            selected = isSelected,
                                            onClick = { onSelectAccentColor(hex, true) }
                                        )
                                    }
                                }
                            }
                        }

                        // Background Readability Sliders (Scrim, Blur, Card Opacity)
                        if (visual.hasCustomBackground) {
                            Spacer(modifier = Modifier.height(2.dp))
                            SliderSettingRow(
                                label = "背景遮罩强度（${if (visual.isDark) "深色压暗" else "浅色柔光"}）",
                                valueText = "${(settings.backgroundScrimAlpha * 100).roundToInt()}%",
                                value = settings.backgroundScrimAlpha,
                                valueRange = 0f..0.85f,
                                onValueChange = onSetScrimAlpha
                            )
                            SliderSettingRow(
                                label = "背景模糊柔化（Android 12+ 实时高斯模糊）",
                                valueText = "${settings.backgroundBlurDp.roundToInt()} dp",
                                value = settings.backgroundBlurDp,
                                valueRange = 0f..24f,
                                onValueChange = onSetBlurDp
                            )
                            SliderSettingRow(
                                label = "卡片不透明度（毛玻璃通透感调节）",
                                valueText = "${(settings.cardOpacity * 100).roundToInt()}%",
                                value = settings.cardOpacity,
                                valueRange = 0.55f..1.0f,
                                onValueChange = onSetCardOpacity
                            )
                        }
                    }
                }
            }

            // Section 3: Curated Accent Presets
            item {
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
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Palette, contentDescription = null, tint = colors.primary, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("精选预设配色", style = MaterialTheme.typography.titleMedium, color = colors.primary)
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ThemePresets.all.forEach { preset ->
                                val selected = !settings.useBackgroundAccent && settings.accentColorHex == preset.colorHex
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            if (selected) colors.primaryContainer
                                            else colors.surfaceVariant
                                        )
                                        .border(
                                            width = if (selected) 1.5.dp else 0.dp,
                                            color = if (selected) colors.primary else Color.Transparent,
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .clickable { onSelectAccentColor(preset.colorHex, false) }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(Color(preset.colorHex))
                                    )
                                    Text(
                                        text = preset.name,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) colors.onPrimaryContainer else colors.onSurface
                                    )
                                }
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
private fun ColorSwatchCircle(
    color: Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    val ringColor = MaterialTheme.colorScheme.onSurface
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(color)
            .then(if (selected) Modifier.border(2.5.dp, ringColor, CircleShape) else Modifier)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "已选中",
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun SliderSettingRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = colors.onSurface)
            Text(valueText, style = MaterialTheme.typography.labelMedium, color = colors.primary)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange
        )
    }
}
