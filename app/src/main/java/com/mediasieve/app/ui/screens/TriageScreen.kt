package com.mediasieve.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Swipe
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.imageLoader
import coil.request.ImageRequest
import com.mediasieve.app.data.db.PinnedFolderEntity
import com.mediasieve.app.data.db.RecentFolderEntity
import com.mediasieve.app.data.model.CategoryTarget
import com.mediasieve.app.data.model.FolderSummary
import com.mediasieve.app.data.model.MediaItem
import com.mediasieve.app.data.model.MediaType
import com.mediasieve.app.data.model.SwipeDirection
import com.mediasieve.app.data.storage.DirectoryEntry
import com.mediasieve.app.domain.TriageGestureMath
import com.mediasieve.app.ui.components.CrossFolderTransferSheet
import com.mediasieve.app.ui.components.VideoTriagePlayer
import com.mediasieve.app.ui.theme.AmberAccent
import com.mediasieve.app.ui.theme.CategoryIcons
import com.mediasieve.app.ui.theme.LocalAppVisualContext
import com.mediasieve.app.ui.theme.RoseDanger
import com.mediasieve.app.ui.theme.VioletSecondary
import java.io.File
import kotlin.math.hypot
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TriageScreen(
    items: List<MediaItem>,
    currentIndex: Int,
    currentFolderPath: String?,
    sessionOrganizedCount: Int,
    categories: List<CategoryTarget>,
    pinnedFolders: List<PinnedFolderEntity>,
    quickFolders: List<FolderSummary>,
    recentFolders: List<RecentFolderEntity>,
    storageRootPath: String,
    discreetMode: Boolean,
    disguisePrivateNames: Boolean,
    isCopyMode: Boolean,
    fourWayGestureMode: Boolean,
    onBack: () -> Unit,
    onIndexChange: (Int) -> Unit,
    onClassifyItem: (MediaItem, CategoryTarget) -> Unit,
    onTransferItemToFolder: (MediaItem, String, Boolean, Boolean) -> Unit,
    onTrashItem: (MediaItem) -> Unit,
    onUndoLast: () -> Unit,
    onToggleDiscreetMode: () -> Unit,
    onToggleFourWayGesture: (Boolean) -> Unit,
    onShowMessage: (String) -> Unit,
    onListChildren: suspend (String, Boolean) -> List<DirectoryEntry>,
    onCreateSubfolder: suspend (String, String) -> File?
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val visual = LocalAppVisualContext.current

    val safeIndex = if (items.isEmpty()) 0 else currentIndex.coerceIn(0, items.lastIndex)
    val currentItem = items.getOrNull(safeIndex)

    var showMetadataPanel by remember { mutableStateOf(false) }
    var showCrossFolderSheet by remember { mutableStateOf(false) }
    var videoMuted by remember { mutableStateOf(true) }
    var isPeeking by remember { mutableStateOf(false) }
    var stageSize by remember { mutableStateOf(IntSize.Zero) }

    if (showCrossFolderSheet && currentItem != null) {
        CrossFolderTransferSheet(
            itemCount = 1,
            currentFolderPath = currentFolderPath,
            defaultCopyMode = isCopyMode,
            pinnedFolders = pinnedFolders,
            quickFolders = quickFolders,
            recentFolders = recentFolders,
            storageRootPath = storageRootPath,
            onListChildren = onListChildren,
            onCreateSubfolder = onCreateSubfolder,
            onExecuteTransfer = { targetDir, copy, noMedia ->
                onTransferItemToFolder(currentItem, targetDir, copy, noMedia)
            },
            onDismiss = { showCrossFolderSheet = false }
        )
    }

    var zoomScale by remember(currentItem?.path) { mutableFloatStateOf(1f) }
    var zoomOffset by remember(currentItem?.path) { mutableStateOf(Offset.Zero) }

    var dragX by remember(currentItem?.path) { mutableFloatStateOf(0f) }
    var dragY by remember(currentItem?.path) { mutableFloatStateOf(0f) }

    val gestureMap = remember(categories) {
        categories.filter { it.gestureDirection != null }.associateBy { it.gestureDirection!! }
    }

    LaunchedEffect(safeIndex, items) {
        for (offset in 1..3) {
            val next = items.getOrNull(safeIndex + offset) ?: break
            if (next.mediaType != MediaType.VIDEO) {
                val req = ImageRequest.Builder(context)
                    .data(File(next.path))
                    .build()
                context.imageLoader.enqueue(req)
            }
        }
    }

    val effectiveBlur = discreetMode && !isPeeking
    val rootBg = if (visual.hasCustomBackground) Color.Transparent else colors.background
    val stageBg = if (visual.isDark) Color(0xCC0A0C12) else Color(0xCCE8EDF5)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(rootBg)
            .statusBarsPadding()
    ) {
        // Top HUD Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(visual.topBarContainerColor())
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "返回网格",
                    tint = colors.onSurface
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (items.isEmpty()) "全部整理完成" else "${safeIndex + 1} / ${items.size}",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface
                )
                Text(
                    text = buildString {
                        append("本次已整理 $sessionOrganizedCount")
                        if (isCopyMode) append(" · 复制模式")
                        if (fourWayGestureMode) append(" · 四向快划")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.primary
                )
            }

            IconButton(onClick = { onToggleFourWayGesture(!fourWayGestureMode) }) {
                Icon(
                    imageVector = Icons.Rounded.Swipe,
                    contentDescription = "四向手势分类模式",
                    tint = if (fourWayGestureMode) colors.primary else colors.onSurfaceVariant
                )
            }
            IconButton(onClick = { showMetadataPanel = !showMetadataPanel }) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = "文件与AI详情",
                    tint = if (showMetadataPanel) colors.primary else colors.onSurfaceVariant
                )
            }
            IconButton(onClick = onToggleDiscreetMode) {
                Icon(
                    imageVector = if (discreetMode) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    contentDescription = "防社死模糊",
                    tint = if (discreetMode) RoseDanger else colors.onSurfaceVariant
                )
            }
            IconButton(onClick = onUndoLast) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Undo,
                    contentDescription = "撤销上一步",
                    tint = colors.onSurface
                )
            }
        }

        if (currentItem == null) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(64.dp)
                    )
                    Text("当前列表已全部精分完成！", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "本次已高效整理 $sessionOrganizedCount 个媒体文件",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant
                    )
                    Button(onClick = onBack) { Text("返回目录") }
                }
            }
            return@Column
        }

        // Compact Media Intelligence Header Strip
        val bucketColor = Color(currentItem.smartBucket.colorHex)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(bucketColor.copy(alpha = 0.18f))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(bucketColor)
                )
                Text(
                    text = currentItem.smartBucket.displayName,
                    color = bucketColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Text(
                text = "${currentItem.formattedResolution} · ${currentItem.formattedSize}" +
                    if (currentItem.isVideo && currentItem.formattedDuration.isNotEmpty()) {
                        " · ${currentItem.formattedDuration}"
                    } else "",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }

        // Collapsible Metadata & AI Details Drawer
        AnimatedVisibility(visible = showMetadataPanel) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surface)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = currentItem.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "智能判定依据：${currentItem.bucketReason}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.primary
                )
                if (currentItem.cameraModel != null || currentItem.exifDate != null) {
                    Text(
                        text = "相机 EXIF：${currentItem.cameraModel ?: "未知"}  ${currentItem.exifDate ?: ""}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }
                val ai = currentItem.aiSignals
                if (ai != null && ai.summaryChips.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ai.summaryChips.forEach { chip ->
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(VioletSecondary.copy(alpha = 0.16f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = VioletSecondary,
                                    modifier = Modifier.size(11.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(chip, fontSize = 11.sp, color = VioletSecondary)
                            }
                        }
                    }
                }
            }
        }

        // Main Interactive Media Stage
        val latestCurrentItem by rememberUpdatedState(currentItem)
        val latestSafeIndex by rememberUpdatedState(safeIndex)
        val latestItemCount by rememberUpdatedState(items.size)
        val latestFourWayMode by rememberUpdatedState(fourWayGestureMode)
        val latestGestureMap by rememberUpdatedState(gestureMap)
        val latestOnClassify by rememberUpdatedState(onClassifyItem)
        val latestOnTrash by rememberUpdatedState(onTrashItem)
        val latestOnIndexChange by rememberUpdatedState(onIndexChange)
        val latestOnMessage by rememberUpdatedState(onShowMessage)

        val activeSwipeDirection: SwipeDirection? = remember(dragX, dragY) {
            TriageGestureMath.resolveActivePreviewDirection(dragX, dragY)
        }
        val tiltDegrees by animateFloatAsState(
            targetValue = (dragX / 42f).coerceIn(-10f, 10f),
            label = "card_tilt"
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(stageBg)
                .onSizeChanged { stageSize = it }
                // Double-tap to zoom in (centered around tap point) or reset to 1x
                .pointerInput(currentItem.path) {
                    detectTapGestures(
                        onDoubleTap = { tapPos ->
                            if (latestCurrentItem.isVideo) return@detectTapGestures
                            if (zoomScale > TriageGestureMath.ZOOM_ACTIVE_EPSILON) {
                                zoomScale = TriageGestureMath.MIN_ZOOM
                                zoomOffset = Offset.Zero
                            } else {
                                val targetScale = 2.5f
                                zoomScale = targetScale
                                val centerX = stageSize.width / 2f
                                val centerY = stageSize.height / 2f
                                val rawOffsetX = (centerX - tapPos.x) * (targetScale - 1f)
                                val rawOffsetY = (centerY - tapPos.y) * (targetScale - 1f)
                                val clamped = TriageGestureMath.applyZoomedPan(
                                    currentX = 0f,
                                    currentY = 0f,
                                    panScreenX = rawOffsetX,
                                    panScreenY = rawOffsetY,
                                    scale = targetScale,
                                    containerWidth = stageSize.width.toFloat(),
                                    containerHeight = stageSize.height.toFloat()
                                )
                                zoomOffset = Offset(clamped.x, clamped.y)
                            }
                        }
                    )
                }
                // Unified conflict-free gesture handler on the UNSCALED stage:
                // 1) 2-finger pinch zoom + 1:1 pan
                // 2) 1-finger 1:1 screen-pixel panning while zoomed (> 1x)
                // 3) 1-finger 4-way classify swipe OR normal browse/trash swipe at 1x zoom
                .pointerInput(currentItem.path) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)

                        val touchSlop = viewConfiguration.touchSlop
                        var totalDragX = 0f
                        var totalDragY = 0f
                        var pastTouchSlop = false
                        var wasMultiTouch = false

                        while (true) {
                            val event = awaitPointerEvent()
                            // Yield only if a child control (e.g., video seekbar Slider) consumed drag movement
                            if (event.changes.any { it.isConsumed && it.positionChanged() }) {
                                dragX = 0f
                                dragY = 0f
                                break
                            }

                            val pressedCount = event.changes.count { it.pressed }
                            if (pressedCount == 0) {
                                if (!wasMultiTouch &&
                                    zoomScale <= TriageGestureMath.ZOOM_ACTIVE_EPSILON &&
                                    pastTouchSlop
                                ) {
                                    val threshold = TriageGestureMath.computeSwipeThreshold(
                                        stageSize.width.toFloat()
                                    )
                                    val dir = TriageGestureMath.resolveSwipeDirection(
                                        totalDragX = totalDragX,
                                        totalDragY = totalDragY,
                                        thresholdPx = threshold
                                    )
                                    if (dir != null) {
                                        val itemNow = latestCurrentItem
                                        val idxNow = latestSafeIndex
                                        val totalNow = latestItemCount
                                        if (latestFourWayMode) {
                                            val bound = latestGestureMap[dir]
                                            when {
                                                bound != null -> latestOnClassify(itemNow, bound)
                                                dir == SwipeDirection.DOWN -> latestOnTrash(itemNow)
                                                else -> latestOnMessage(
                                                    "${dir.label}暂未绑定分类，可在「分类目标管理」中绑定"
                                                )
                                            }
                                        } else {
                                            when (dir) {
                                                SwipeDirection.UP -> latestOnTrash(itemNow)
                                                SwipeDirection.LEFT -> {
                                                    if (idxNow < totalNow - 1) {
                                                        latestOnIndexChange(idxNow + 1)
                                                    } else {
                                                        latestOnMessage("已是当前列表最后一项")
                                                    }
                                                }
                                                SwipeDirection.RIGHT -> {
                                                    if (idxNow > 0) {
                                                        latestOnIndexChange(idxNow - 1)
                                                    } else {
                                                        latestOnMessage("已是当前列表第一项")
                                                    }
                                                }
                                                SwipeDirection.DOWN -> showMetadataPanel = !showMetadataPanel
                                            }
                                        }
                                    }
                                }
                                dragX = 0f
                                dragY = 0f
                                break
                            }

                            if (pressedCount >= 2 && !latestCurrentItem.isVideo) {
                                wasMultiTouch = true
                                dragX = 0f
                                dragY = 0f
                                val zoomChange = event.calculateZoom()
                                val panChange = event.calculatePan()
                                val nextScale = (zoomScale * zoomChange).coerceIn(
                                    TriageGestureMath.MIN_ZOOM,
                                    TriageGestureMath.MAX_ZOOM
                                )
                                zoomScale = nextScale
                                val clamped = TriageGestureMath.applyZoomedPan(
                                    currentX = zoomOffset.x,
                                    currentY = zoomOffset.y,
                                    panScreenX = panChange.x,
                                    panScreenY = panChange.y,
                                    scale = nextScale,
                                    containerWidth = stageSize.width.toFloat(),
                                    containerHeight = stageSize.height.toFloat()
                                )
                                zoomOffset = Offset(clamped.x, clamped.y)
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            } else if (pressedCount == 1) {
                                val change = event.changes.first { it.pressed }
                                val delta = change.positionChange()
                                totalDragX += delta.x
                                totalDragY += delta.y
                                if (!pastTouchSlop && hypot(totalDragX, totalDragY) > touchSlop) {
                                    pastTouchSlop = true
                                }

                                if (pastTouchSlop && !wasMultiTouch) {
                                    if (zoomScale > TriageGestureMath.ZOOM_ACTIVE_EPSILON &&
                                        !latestCurrentItem.isVideo
                                    ) {
                                        // 1:1 physical screen-pixel panning while zoomed
                                        val clamped = TriageGestureMath.applyZoomedPan(
                                            currentX = zoomOffset.x,
                                            currentY = zoomOffset.y,
                                            panScreenX = delta.x,
                                            panScreenY = delta.y,
                                            scale = zoomScale,
                                            containerWidth = stageSize.width.toFloat(),
                                            containerHeight = stageSize.height.toFloat()
                                        )
                                        zoomOffset = Offset(clamped.x, clamped.y)
                                        change.consume()
                                    } else {
                                        // Card swipe (4-way classify or normal browse/trash)
                                        dragX = totalDragX
                                        dragY = totalDragY
                                        change.consume()
                                    }
                                }
                            }
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .offset { IntOffset((dragX * 0.45f).roundToInt(), (dragY * 0.45f).roundToInt()) }
                    .graphicsLayer { rotationZ = tiltDegrees }
            ) {
                if (currentItem.isVideo) {
                    VideoTriagePlayer(
                        videoPath = currentItem.path,
                        isMuted = videoMuted,
                        onToggleMute = { videoMuted = !videoMuted },
                        modifier = Modifier
                            .fillMaxSize()
                            .then(if (effectiveBlur) Modifier.blur(28.dp) else Modifier)
                    )
                } else {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(File(currentItem.path))
                            .crossfade(false)
                            .build(),
                        contentDescription = currentItem.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .then(if (effectiveBlur) Modifier.blur(28.dp) else Modifier)
                            .graphicsLayer {
                                scaleX = zoomScale
                                scaleY = zoomScale
                                translationX = zoomOffset.x
                                translationY = zoomOffset.y
                            }
                    )
                }
            }

            if (discreetMode) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(if (isPeeking) Color.Transparent else colors.surface.copy(alpha = 0.96f))
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onPress = {
                                    isPeeking = true
                                    tryAwaitRelease()
                                    isPeeking = false
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (!isPeeking) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VisibilityOff,
                                contentDescription = null,
                                tint = RoseDanger,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                "防社死模糊已开启",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.onSurface
                            )
                            Text(
                                "按住画面即可临时预览 · 松手立即隐藏",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (fourWayGestureMode && activeSwipeDirection == null) {
                gestureMap[SwipeDirection.UP]?.let { cat ->
                    GestureEdgeHint(
                        text = "↑ ${cat.effectiveName(discreetMode, disguisePrivateNames)}",
                        color = Color(cat.colorHex),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 10.dp)
                    )
                }
                gestureMap[SwipeDirection.LEFT]?.let { cat ->
                    GestureEdgeHint(
                        text = "← ${cat.effectiveName(discreetMode, disguisePrivateNames)}",
                        color = Color(cat.colorHex),
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = 10.dp)
                    )
                }
                gestureMap[SwipeDirection.RIGHT]?.let { cat ->
                    GestureEdgeHint(
                        text = "${cat.effectiveName(discreetMode, disguisePrivateNames)} →",
                        color = Color(cat.colorHex),
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 10.dp)
                    )
                }
                val downLabel = gestureMap[SwipeDirection.DOWN]?.effectiveName(discreetMode, disguisePrivateNames)
                    ?: "回收站"
                val downColor = gestureMap[SwipeDirection.DOWN]?.let { Color(it.colorHex) } ?: RoseDanger
                GestureEdgeHint(
                    text = "↓ $downLabel",
                    color = downColor,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 10.dp)
                )
            }

            if (activeSwipeDirection != null) {
                val (badgeText, badgeColor) = if (fourWayGestureMode) {
                    val bound = gestureMap[activeSwipeDirection]
                    when {
                        bound != null -> "${activeSwipeDirection.arrow} 松手归类到「${bound.effectiveName(discreetMode, disguisePrivateNames)}」" to Color(bound.colorHex)
                        activeSwipeDirection == SwipeDirection.DOWN -> "↓ 松手移入回收站" to RoseDanger
                        else -> "${activeSwipeDirection.label}未绑定分类" to colors.onSurfaceVariant
                    }
                } else {
                    when (activeSwipeDirection) {
                        SwipeDirection.UP -> "↑ 松手移入回收站" to RoseDanger
                        SwipeDirection.LEFT -> "← 跳过查看下一张" to colors.primary
                        SwipeDirection.RIGHT -> "→ 返回查看上一张" to colors.primary
                        SwipeDirection.DOWN -> "↓ 展开/收起详情" to AmberAccent
                    }
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 24.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(badgeColor.copy(alpha = 0.94f))
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = badgeText,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
            }
        }

        // Bottom Ergonomic Quick-Classify Dock
        Surface(
            color = colors.surface.copy(alpha = 0.95f),
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    QuickNavChip(
                        label = "上一项",
                        icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        enabled = safeIndex > 0,
                        onClick = { onIndexChange(safeIndex - 1) }
                    )

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.primaryContainer)
                            .clickable { showCrossFolderSheet = true }
                            .padding(vertical = 9.dp, horizontal = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.DriveFileMove,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "跨目录",
                            color = colors.onPrimaryContainer,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            maxLines = 1
                        )
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(RoseDanger.copy(alpha = 0.16f))
                            .clickable { onTrashItem(currentItem) }
                            .padding(vertical = 9.dp, horizontal = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = RoseDanger,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "回收站",
                            color = RoseDanger,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            maxLines = 1
                        )
                    }

                    QuickNavChip(
                        label = "跳过",
                        icon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        enabled = safeIndex < items.lastIndex,
                        onClick = { onIndexChange(safeIndex + 1) }
                    )
                }

                val firstRow = categories.take((categories.size + 1) / 2)
                val secondRow = categories.drop((categories.size + 1) / 2)

                CategoryDockRow(
                    categories = firstRow,
                    discreetMode = discreetMode,
                    disguisePrivateNames = disguisePrivateNames,
                    onClick = { cat -> onClassifyItem(currentItem, cat) }
                )
                if (secondRow.isNotEmpty()) {
                    CategoryDockRow(
                        categories = secondRow,
                        discreetMode = discreetMode,
                        disguisePrivateNames = disguisePrivateNames,
                        onClick = { cat -> onClassifyItem(currentItem, cat) }
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryDockRow(
    categories: List<CategoryTarget>,
    discreetMode: Boolean,
    disguisePrivateNames: Boolean,
    onClick: (CategoryTarget) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 2.dp)
    ) {
        items(categories, key = { it.id }) { cat ->
            val catColor = Color(cat.colorHex)
            val label = cat.effectiveName(discreetMode, disguisePrivateNames)
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(13.dp))
                    .background(catColor.copy(alpha = 0.16f))
                    .border(1.dp, catColor.copy(alpha = 0.35f), RoundedCornerShape(13.dp))
                    .clickable { onClick(cat) }
                    .padding(horizontal = 13.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = CategoryIcons.resolve(cat.iconKey),
                    contentDescription = null,
                    tint = catColor,
                    modifier = Modifier.size(17.dp)
                )
                Text(
                    text = label,
                    color = scheme.onSurface,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
                if (cat.isPrivate) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = RoseDanger,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickNavChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surfaceVariant)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (enabled) colors.onSurface else colors.onSurfaceVariant.copy(alpha = 0.4f),
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = label,
            color = if (enabled) colors.onSurface else colors.onSurfaceVariant.copy(alpha = 0.4f),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun GestureEdgeHint(
    text: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        color = color,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    )
}
