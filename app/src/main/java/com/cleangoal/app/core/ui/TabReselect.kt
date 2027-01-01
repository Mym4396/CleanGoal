package com.cleangoal.app.core.ui

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch

/** Pixel tolerance treated as "already aligned at the top anchor" when evaluating scroll offset. */
const val TAB_RESELECT_SCROLL_OFFSET_TOLERANCE_PX: Int = 4

/** Negative height-offset threshold below which an auto-hiding top bar is considered collapsed. */
const val TAB_RESELECT_TOP_BAR_COLLAPSE_TOLERANCE_PX: Float = -1f

/**
 * Emitted when the user taps the already-selected top-level bottom navigation tab.
 *
 * [seq] increases strictly monotonically so consecutive taps of the same [route] always produce
 * distinct events.
 */
data class TabReselectEvent(
    val route: Any,
    val seq: Long,
)

/**
 * Action chosen when the active bottom-navigation tab (or active sub-tab pill) is tapped again:
 * - [SCROLL_TO_TOP]: scroll the active list back to its top/home anchor and expand any collapsed top bar.
 * - [REFRESH]: already at the top/home anchor with an expanded top bar, so trigger a data refresh.
 * - [IGNORE]: suppress duplicate action while an auto-scroll animation or refresh is already running.
 */
enum class TabReselectAction {
    SCROLL_TO_TOP,
    REFRESH,
    IGNORE,
}

/**
 * Shell-wide event dispatcher owned by `MainActivity` and exposed via [LocalTabReselectDispatcher].
 */
@Stable
class TabReselectDispatcher {
    private val seqCounter = AtomicLong(0L)
    private val _events = MutableSharedFlow<TabReselectEvent>(
        extraBufferCapacity = 4,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val events: SharedFlow<TabReselectEvent> = _events.asSharedFlow()

    fun dispatch(route: Any): TabReselectEvent {
        val event = TabReselectEvent(
            route = route,
            seq = seqCounter.incrementAndGet(),
        )
        _events.tryEmit(event)
        return event
    }
}

val LocalTabReselectDispatcher = staticCompositionLocalOf<TabReselectDispatcher?> { null }

/**
 * Pure decision rule for "tap active tab to scroll to top, tap again to refresh".
 *
 * Supports both standard top-anchored lists ([targetTopIndex] == 0) and bidirectional timelines
 * whose home anchor is in the middle of the list ([targetTopIndex] > 0, e.g. Matches' "Today").
 * When [targetTopIndex] > 0 and the viewport is physically clamped at the bottom or top boundary
 * before reaching [targetTopIndex], this falls through to [TabReselectAction.REFRESH] instead of
 * getting stuck trying to scroll further in an exhausted direction.
 */
fun decideTabReselectAction(
    firstVisibleItemIndex: Int,
    firstVisibleItemScrollOffset: Int,
    canScrollBackward: Boolean,
    canScrollForward: Boolean,
    targetTopIndex: Int = 0,
    topBarHeightOffset: Float = 0f,
    isAutoScrollingToTop: Boolean = false,
    isRefreshing: Boolean = false,
    hasScrollableItems: Boolean = true,
): TabReselectAction {
    if (isAutoScrollingToTop) return TabReselectAction.IGNORE

    val topBarCollapsed = topBarHeightOffset < TAB_RESELECT_TOP_BAR_COLLAPSE_TOLERANCE_PX
    if (!hasScrollableItems) {
        return when {
            topBarCollapsed -> TabReselectAction.SCROLL_TO_TOP
            isRefreshing -> TabReselectAction.IGNORE
            else -> TabReselectAction.REFRESH
        }
    }

    val safeTarget = targetTopIndex.coerceAtLeast(0)
    val needsScroll = if (safeTarget == 0) {
        canScrollBackward ||
            firstVisibleItemIndex > 0 ||
            firstVisibleItemScrollOffset > TAB_RESELECT_SCROLL_OFFSET_TOLERANCE_PX ||
            topBarCollapsed
    } else {
        when {
            firstVisibleItemIndex < safeTarget -> canScrollForward || topBarCollapsed
            firstVisibleItemIndex > safeTarget -> canScrollBackward || topBarCollapsed
            else -> firstVisibleItemScrollOffset > TAB_RESELECT_SCROLL_OFFSET_TOLERANCE_PX || topBarCollapsed
        }
    }

    return when {
        needsScroll -> TabReselectAction.SCROLL_TO_TOP
        isRefreshing -> TabReselectAction.IGNORE
        else -> TabReselectAction.REFRESH
    }
}

/**
 * Restores a collapsible Material 3 [TopAppBarState] to its fully expanded resting position.
 */
@OptIn(ExperimentalMaterial3Api::class)
fun resetTopBarState(topBarState: TopAppBarState) {
    topBarState.contentOffset = 0f
    topBarState.heightOffset = 0f
}

/**
 * Smoothly scrolls [listState] to [targetIndex] while running [onResetTopBar] (if provided) and
 * tracking in-flight auto-scroll state with cancellation safety.
 */
suspend fun scrollListToTopAndExpandBar(
    listState: LazyListState?,
    targetIndex: Int = 0,
    onResetTopBar: (() -> Unit)? = null,
    onAutoScrollingChanged: (Boolean) -> Unit = {},
) {
    onResetTopBar?.invoke()
    if (listState == null) return
    onAutoScrollingChanged(true)
    try {
        val totalItems = listState.layoutInfo.totalItemsCount
        val safeTarget = if (totalItems > 0) {
            targetIndex.coerceIn(0, totalItems - 1)
        } else {
            targetIndex.coerceAtLeast(0)
        }
        listState.animateScrollToItem(safeTarget)
        onResetTopBar?.invoke()
    } finally {
        onAutoScrollingChanged(false)
    }
}

/**
 * Convenience overload of [scrollListToTopAndExpandBar] that resets a Material 3 [TopAppBarState].
 */
@OptIn(ExperimentalMaterial3Api::class)
suspend fun scrollListToTopAndExpandBar(
    listState: LazyListState?,
    topBarState: TopAppBarState,
    targetIndex: Int = 0,
    onAutoScrollingChanged: (Boolean) -> Unit = {},
) = scrollListToTopAndExpandBar(
    listState = listState,
    targetIndex = targetIndex,
    onResetTopBar = { resetTopBarState(topBarState) },
    onAutoScrollingChanged = onAutoScrollingChanged,
)

/**
 * Per-screen controller that runs [scrollListToTopAndExpandBar] asynchronously without blocking
 * the [TabReselectDispatcher] collector, so rapid duplicate taps mid-animation are immediately
 * observed and ignored via [isAutoScrollingToTop] instead of queueing a spurious refresh.
 */
@Stable
class TabAutoScrollController(
    private val scope: CoroutineScope,
) {
    var isAutoScrollingToTop by mutableStateOf(false)
        private set

    private var scrollJob: Job? = null
    private var activeScrollToken: Long = 0L

    fun scrollToTop(
        listState: LazyListState?,
        targetIndex: Int = 0,
        onResetTopBar: (() -> Unit)? = null,
    ) {
        onResetTopBar?.invoke()
        if (listState == null) return
        scrollJob?.cancel()
        val token = ++activeScrollToken
        isAutoScrollingToTop = true
        scrollJob = scope.launch {
            scrollListToTopAndExpandBar(
                listState = listState,
                targetIndex = targetIndex,
                onResetTopBar = onResetTopBar,
                onAutoScrollingChanged = { scrolling ->
                    if (activeScrollToken == token) {
                        isAutoScrollingToTop = scrolling
                    }
                },
            )
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    fun scrollToTop(
        listState: LazyListState?,
        topBarState: TopAppBarState,
        targetIndex: Int = 0,
    ) = scrollToTop(
        listState = listState,
        targetIndex = targetIndex,
        onResetTopBar = { resetTopBarState(topBarState) },
    )

    fun cancel() {
        activeScrollToken++
        scrollJob?.cancel()
        scrollJob = null
        isAutoScrollingToTop = false
    }
}

@Composable
fun rememberTabAutoScrollController(): TabAutoScrollController {
    val scope = rememberCoroutineScope()
    return remember(scope) { TabAutoScrollController(scope) }
}

/**
 * Subscribes a top-level tab screen to [LocalTabReselectDispatcher] events matching [route].
 * No-ops safely when [enabled] is false or when no dispatcher is provided (e.g. standalone previews/tests).
 */
@Composable
fun ObserveTabReselect(
    route: Any,
    enabled: Boolean = true,
    onReselect: () -> Unit,
) {
    val dispatcher = LocalTabReselectDispatcher.current ?: return
    val latestOnReselect by rememberUpdatedState(onReselect)
    LaunchedEffect(dispatcher, route, enabled) {
        if (!enabled) return@LaunchedEffect
        dispatcher.events.collect { event ->
            if (event.route == route) {
                latestOnReselect()
            }
        }
    }
}
