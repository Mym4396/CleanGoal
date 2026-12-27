package com.cleangoal.app.feature.news

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class DragRepairMoveItemInListTest {

    private val sample = listOf("北城联", "蓝湾FC", "青峰竞技", "云岭联队", "南港之星")

    @Test
    fun moveTowardStart_movesItemForwardByOneAndSeveralSlots() {
        assertEquals(
            listOf("北城联", "青峰竞技", "蓝湾FC", "云岭联队", "南港之星"),
            moveItemInList(sample, fromIndex = 2, toIndex = 1),
        )
        assertEquals(
            listOf("云岭联队", "北城联", "蓝湾FC", "青峰竞技", "南港之星"),
            moveItemInList(sample, fromIndex = 3, toIndex = 0),
        )
    }

    @Test
    fun moveTowardEnd_movesItemBackwardByOneAndSeveralSlots() {
        assertEquals(
            listOf("蓝湾FC", "北城联", "青峰竞技", "云岭联队", "南港之星"),
            moveItemInList(sample, fromIndex = 0, toIndex = 1),
        )
        assertEquals(
            listOf("北城联", "青峰竞技", "云岭联队", "蓝湾FC", "南港之星"),
            moveItemInList(sample, fromIndex = 1, toIndex = 3),
        )
    }

    @Test
    fun moveAcrossMultipleRows_matchesIncrementalSingleStepMoves() {
        // 直接跨 4 行移动，与模拟拖拽过程中逐步实时重排的结果一致
        val direct = moveItemInList(sample, fromIndex = 0, toIndex = 4)
        assertEquals(listOf("蓝湾FC", "青峰竞技", "云岭联队", "南港之星", "北城联"), direct)

        var incremental = sample
        for (nextIndex in 1..4) {
            incremental = moveItemInList(incremental, fromIndex = nextIndex - 1, toIndex = nextIndex)
        }
        assertEquals(direct, incremental)

        val upwardDirect = moveItemInList(sample, fromIndex = 4, toIndex = 1)
        assertEquals(listOf("北城联", "南港之星", "蓝湾FC", "青峰竞技", "云岭联队"), upwardDirect)

        var upwardIncremental = sample
        for (nextIndex in 3 downTo 1) {
            upwardIncremental = moveItemInList(upwardIncremental, fromIndex = nextIndex + 1, toIndex = nextIndex)
        }
        assertEquals(upwardDirect, upwardIncremental)
    }

    @Test
    fun moveToFirstAndLast_placesItemAtBoundaries() {
        assertEquals(
            listOf("南港之星", "北城联", "蓝湾FC", "青峰竞技", "云岭联队"),
            moveItemInList(sample, fromIndex = 4, toIndex = 0),
        )
        assertEquals(
            listOf("蓝湾FC", "青峰竞技", "云岭联队", "南港之星", "北城联"),
            moveItemInList(sample, fromIndex = 0, toIndex = sample.lastIndex),
        )
    }

    @Test
    fun outOfBoundsFromIndex_doesNotCrashAndReturnsOriginalList() {
        val invalidFromIndices = listOf(-1, -100, sample.size, sample.size + 1, Int.MIN_VALUE, Int.MAX_VALUE)
        for (from in invalidFromIndices) {
            val result = moveItemInList(sample, fromIndex = from, toIndex = 0)
            assertEquals(sample, result)
            assertSame(sample, result)
        }
    }

    @Test
    fun outOfBoundsToIndex_doesNotCrashAndKeepsAllElements() {
        // toIndex 越界收敛到合法边界
        assertEquals(
            listOf("青峰竞技", "北城联", "蓝湾FC", "云岭联队", "南港之星"),
            moveItemInList(sample, fromIndex = 2, toIndex = -1),
        )
        assertEquals(
            listOf("北城联", "蓝湾FC", "云岭联队", "南港之星", "青峰竞技"),
            moveItemInList(sample, fromIndex = 2, toIndex = 99),
        )

        val extremeTargets = listOf(Int.MIN_VALUE, -1, sample.size, Int.MAX_VALUE)
        for (to in extremeTargets) {
            val result = moveItemInList(sample, fromIndex = 1, toIndex = to)
            assertEquals(sample.size, result.size)
            assertEquals(sample.toSet(), result.toSet())
        }
    }

    @Test
    fun emptyAndSingleElementLists_handleIndicesSafely() {
        val empty = emptyList<String>()
        assertEquals(empty, moveItemInList(empty, fromIndex = 0, toIndex = 0))
        assertEquals(empty, moveItemInList(empty, fromIndex = -1, toIndex = 10))

        val single = listOf("林远")
        assertEquals(single, moveItemInList(single, fromIndex = 0, toIndex = 5))
        assertEquals(single, moveItemInList(single, fromIndex = 0, toIndex = -5))
        assertEquals(single, moveItemInList(single, fromIndex = 3, toIndex = 0))
    }

    @Test
    fun unchangedIndex_returnsEqualList() {
        for (index in sample.indices) {
            val result = moveItemInList(sample, fromIndex = index, toIndex = index)
            assertEquals(sample, result)
            assertSame(sample, result)
        }
        // toIndex 越界收敛后恰好等于 fromIndex 时同样不移动
        assertEquals(sample, moveItemInList(sample, fromIndex = 0, toIndex = -10))
        assertEquals(sample, moveItemInList(sample, fromIndex = sample.lastIndex, toIndex = 999))
    }

    @Test
    fun moveItem_doesNotMutateInputList() {
        val mutableInput = sample.toMutableList()
        val snapshot = mutableInput.toList()
        val result = moveItemInList(mutableInput, fromIndex = 1, toIndex = 3)

        assertEquals(snapshot, mutableInput)
        assertEquals(listOf("北城联", "青峰竞技", "云岭联队", "蓝湾FC", "南港之星"), result)
    }
}
