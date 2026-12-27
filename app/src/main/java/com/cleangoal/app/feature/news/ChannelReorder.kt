package com.cleangoal.app.feature.news

/**
 * 返回将 [list] 中 [fromIndex] 位置的频道 id 移动到最终下标 [toIndex] 后的新列表。
 *
 * 契约说明：
 * - 纯函数，不修改传入的 [list]。
 * - [list] 为空或 [fromIndex] 越界（不在 `0 until list.size` 内）时，不做任何移动，原样返回 [list]。
 * - [toIndex] 越界时收敛到合法下标范围 `[0, list.lastIndex]`。
 * - 收敛后的目标下标与 [fromIndex] 相同时，原样返回 [list]。
 */
fun moveItemInList(
    list: List<String>,
    fromIndex: Int,
    toIndex: Int,
): List<String> {
    if (list.isEmpty() || fromIndex !in list.indices) {
        return list
    }
    val targetIndex = toIndex.coerceIn(0, list.lastIndex)
    if (targetIndex == fromIndex) {
        return list
    }
    return list.toMutableList().apply {
        val moved = removeAt(fromIndex)
        add(targetIndex, moved)
    }
}
