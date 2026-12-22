package com.mediasieve.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mediasieve.app.data.model.AiFilter
import com.mediasieve.app.data.model.ExifFilter
import com.mediasieve.app.data.model.FileSizeBucket
import com.mediasieve.app.data.model.FilterState
import com.mediasieve.app.data.model.MediaOrientation
import com.mediasieve.app.data.model.MediaType
import com.mediasieve.app.data.model.ResolutionTier
import com.mediasieve.app.data.model.SortOption
import com.mediasieve.app.data.model.VideoDurationBucket
import com.mediasieve.app.ui.theme.MintContainer
import com.mediasieve.app.ui.theme.MintPrimary
import com.mediasieve.app.ui.theme.SurfaceCard
import com.mediasieve.app.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FilterBottomSheet(
    filterState: FilterState,
    matchedCount: Int,
    onUpdateFilter: ((FilterState) -> FilterState) -> Unit,
    onResetFilters: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SurfaceCard
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "多维智能筛选与排序",
                    style = MaterialTheme.typography.titleLarge
                )
                TextButton(onClick = onResetFilters) {
                    Text("重置条件")
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Keyword / Regex Search
                OutlinedTextField(
                    value = filterState.searchQuery,
                    onValueChange = { q -> onUpdateFilter { it.copy(searchQuery = q) } },
                    label = { Text("文件名 / 来源 / AI标签搜索") },
                    placeholder = { Text("支持多词用 | 分隔，如 pixiv|twitter 或 /regex/") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Sort
                FilterSectionTitle("排序方式")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SortOption.entries.forEach { option ->
                        StyledFilterChip(
                            label = option.displayName,
                            selected = filterState.sortOption == option,
                            onClick = { onUpdateFilter { it.copy(sortOption = option) } }
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Media type
                FilterSectionTitle("媒体类型")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MediaType.entries.forEach { type ->
                        val selected = type in filterState.mediaTypes
                        StyledFilterChip(
                            label = type.displayName,
                            selected = selected,
                            onClick = {
                                onUpdateFilter {
                                    val next = if (selected) it.mediaTypes - type else it.mediaTypes + type
                                    it.copy(mediaTypes = next)
                                }
                            }
                        )
                    }
                }

                // Orientation
                FilterSectionTitle("画面方向比例")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        MediaOrientation.PORTRAIT,
                        MediaOrientation.LANDSCAPE,
                        MediaOrientation.SQUARE
                    ).forEach { ori ->
                        val selected = ori in filterState.orientations
                        StyledFilterChip(
                            label = ori.displayName,
                            selected = selected,
                            onClick = {
                                onUpdateFilter {
                                    val next = if (selected) it.orientations - ori else it.orientations + ori
                                    it.copy(orientations = next)
                                }
                            }
                        )
                    }
                }

                // Resolution Tier
                FilterSectionTitle("分辨率画质（筛选壁纸/小图表情包利器）")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ResolutionTier.entries.forEach { tier ->
                        val selected = filterState.resolutionTier == tier
                        StyledFilterChip(
                            label = tier.displayName,
                            selected = selected,
                            onClick = {
                                onUpdateFilter { it.copy(resolutionTier = if (selected) null else tier) }
                            }
                        )
                    }
                }

                // File size
                FilterSectionTitle("文件体积")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FileSizeBucket.entries.forEach { bucket ->
                        val selected = filterState.sizeBucket == bucket
                        StyledFilterChip(
                            label = bucket.displayName,
                            selected = selected,
                            onClick = {
                                onUpdateFilter { it.copy(sizeBucket = if (selected) null else bucket) }
                            }
                        )
                    }
                }

                // Video duration
                FilterSectionTitle("视频时长（快速区分短视频与 24 分钟番剧）")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VideoDurationBucket.entries.forEach { dur ->
                        val selected = filterState.durationBucket == dur
                        StyledFilterChip(
                            label = dur.displayName,
                            selected = selected,
                            onClick = {
                                onUpdateFilter { it.copy(durationBucket = if (selected) null else dur) }
                            }
                        )
                    }
                }

                // EXIF Filter
                FilterSectionTitle("相机 EXIF 元数据（区分真实照片与下载图）")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ExifFilter.entries.forEach { exif ->
                        StyledFilterChip(
                            label = exif.displayName,
                            selected = filterState.exifFilter == exif,
                            onClick = { onUpdateFilter { it.copy(exifFilter = exif) } }
                        )
                    }
                }

                // On-device ML Kit AI Signals
                FilterSectionTitle("端侧 AI 特征筛选（需先运行 AI 扫描）")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AiFilter.entries.forEach { ai ->
                        StyledFilterChip(
                            label = ai.displayName,
                            selected = filterState.aiFilter == ai,
                            onClick = { onUpdateFilter { it.copy(aiFilter = ai) } }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
            }

            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "应用筛选 · 共匹配 $matchedCount 项",
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun FilterSectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelMedium,
        color = TextSecondary
    )
}

@Composable
private fun StyledFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, style = MaterialTheme.typography.labelMedium) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MintContainer,
            selectedLabelColor = MintPrimary
        )
    )
}
