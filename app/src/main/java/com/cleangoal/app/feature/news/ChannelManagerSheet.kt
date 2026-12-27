package com.cleangoal.app.feature.news

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.cleangoal.app.domain.model.NewsTab
import kotlin.math.roundToInt

// 单行高度（约 52dp）与列表项间距（10dp）之和，用于把手势位移换算成目标下标
private val ChannelRowStride = 62.dp

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ChannelManagerSheet(
    allAvailableTabs: List<NewsTab>,
    enabledTabs: List<NewsTab>,
    onDismiss: () -> Unit,
    onSave: (List<String>) -> Unit,
    onResetDefault: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val orderedEnabledIds = remember(enabledTabs) {
        mutableStateListOf<String>().apply {
            addAll(enabledTabs.map { it.id })
        }
    }

    val tabsById = remember(allAvailableTabs) { allAvailableTabs.associateBy { it.id } }
    val activeTabs = orderedEnabledIds.mapNotNull { tabsById[it] }
    val activeIdSet = orderedEnabledIds.toSet()
    val inactiveTabs = allAvailableTabs.filter { it.id !in activeIdSet }

    val rowStridePx = with(LocalDensity.current) { ChannelRowStride.toPx() }
    var draggingTabId by remember { mutableStateOf<String?>(null) }
    var dragStartIndex by remember { mutableIntStateOf(0) }
    var dragTotalDeltaY by remember { mutableFloatStateOf(0f) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "频道管理",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "仅保留纯净足球频道，自动屏蔽广告、预测与游戏",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = onResetDefault) {
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("重置")
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(12.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "已开启频道 (${activeTabs.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "拖动手柄或点击箭头调整",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                activeTabs.forEachIndexed { index, tab ->
                    key(tab.id) {
                        val isDragging = draggingTabId == tab.id
                        val visualOffsetY = if (isDragging) {
                            // 扣除已交换行数带来的布局位移，使被拖动行始终贴合手指位置
                            dragTotalDeltaY - (index - dragStartIndex) * rowStridePx
                        } else {
                            0f
                        }
                        val cardScale by animateFloatAsState(
                            targetValue = if (isDragging) 1.03f else 1f,
                            label = "channelDragScale",
                        )
                        val cardElevation by animateDpAsState(
                            targetValue = if (isDragging) 8.dp else 0.dp,
                            label = "channelDragElevation",
                        )

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .zIndex(if (isDragging) 1f else 0f)
                                .graphicsLayer {
                                    translationY = visualOffsetY
                                    scaleX = cardScale
                                    scaleY = cardScale
                                },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(
                                width = if (isDragging) 1.5.dp else 0.5.dp,
                                color = if (isDragging) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                },
                            ),
                            shadowElevation = cardElevation,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 8.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .pointerInput(tab.id) {
                                            detectDragGestures(
                                                onDragStart = {
                                                    draggingTabId = tab.id
                                                    dragStartIndex = orderedEnabledIds.indexOf(tab.id)
                                                        .coerceAtLeast(0)
                                                    dragTotalDeltaY = 0f
                                                },
                                                onDragEnd = {
                                                    draggingTabId = null
                                                    dragTotalDeltaY = 0f
                                                },
                                                onDragCancel = {
                                                    draggingTabId = null
                                                    dragTotalDeltaY = 0f
                                                },
                                                onDrag = { change, dragAmount ->
                                                    change.consume()
                                                    dragTotalDeltaY += dragAmount.y
                                                    val currentIndex = orderedEnabledIds.indexOf(tab.id)
                                                    if (currentIndex >= 0 && orderedEnabledIds.isNotEmpty()) {
                                                        val stridePx = ChannelRowStride.toPx()
                                                        val targetIndex = (
                                                            dragStartIndex +
                                                                (dragTotalDeltaY / stridePx).roundToInt()
                                                            ).coerceIn(0, orderedEnabledIds.lastIndex)
                                                        if (targetIndex != currentIndex) {
                                                            val updated = moveItemInList(
                                                                orderedEnabledIds,
                                                                currentIndex,
                                                                targetIndex,
                                                            )
                                                            if (updated != orderedEnabledIds) {
                                                                orderedEnabledIds.clear()
                                                                orderedEnabledIds.addAll(updated)
                                                            }
                                                        }
                                                    }
                                                },
                                            )
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DragIndicator,
                                        contentDescription = "拖拽排序 ${tab.label}",
                                        tint = if (isDragging) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                }
                                Text(
                                    text = "${index + 1}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.width(24.dp),
                                )
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = {
                                        if (index > 0) {
                                            val moved = orderedEnabledIds.removeAt(index)
                                            orderedEnabledIds.add(index - 1, moved)
                                        }
                                    },
                                    enabled = index > 0,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowUp,
                                        contentDescription = "上移 ${tab.label}",
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        if (index < orderedEnabledIds.lastIndex) {
                                            val moved = orderedEnabledIds.removeAt(index)
                                            orderedEnabledIds.add(index + 1, moved)
                                        }
                                    },
                                    enabled = index < orderedEnabledIds.lastIndex,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = "下移 ${tab.label}",
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        if (orderedEnabledIds.size > 1) {
                                            orderedEnabledIds.removeAt(index)
                                        }
                                    },
                                    enabled = orderedEnabledIds.size > 1,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "隐藏 ${tab.label}",
                                        tint = if (orderedEnabledIds.size > 1) {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        } else {
                                            MaterialTheme.colorScheme.outline
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                if (inactiveTabs.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "更多足球频道（点击添加）",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        inactiveTabs.forEach { tab ->
                            AssistChip(
                                onClick = { orderedEnabledIds.add(tab.id) },
                                label = { Text(text = tab.label) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("取消")
                }
                Button(
                    onClick = { onSave(orderedEnabledIds.toList()) },
                    modifier = Modifier.weight(1.4f),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text("保存频道")
                }
            }
        }
    }
}
