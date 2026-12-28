package com.cleangoal.app.feature.article

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cleangoal.app.core.preferences.UserPreferences
import com.cleangoal.app.core.theme.LocalArticleFontScale
import com.cleangoal.app.core.theme.LocalCleanGoalColors
import com.cleangoal.app.core.theme.tabular
import com.cleangoal.app.core.ui.ErrorRetryView
import com.cleangoal.app.core.ui.CleanGoalMotion
import com.cleangoal.app.core.ui.PureFloatingIconButton
import com.cleangoal.app.core.ui.SafeAsyncImage
import com.cleangoal.app.core.ui.ShimmerBox
import com.cleangoal.app.core.ui.UiState
import com.cleangoal.app.core.ui.rememberFloatingNavBarScrollController
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import com.cleangoal.app.domain.filter.IdNormalizer
import com.cleangoal.app.domain.model.ArticleDetail
import com.cleangoal.app.domain.model.EntityTag
import com.cleangoal.app.feature.news.NewsArticleCard
import com.cleangoal.app.feature.news.formatCompactCount
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private data class GalleryViewerState(
    val images: List<String>,
    val initialIndex: Int,
)

private val ArticleIdRegex = Regex("""/article/(\d+)""")
private val TeamIdRegex = Regex("""/team/(\d+)""")
private val PlayerIdRegex = Regex("""/(?:player|person)/(\d+)""")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArticleDetailScreen(
    viewModel: ArticleViewModel,
    onNavigateBack: () -> Unit,
    onOpenArticle: (String) -> Unit,
    onOpenTeam: (String) -> Unit,
    onOpenPlayer: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var showOverflowMenu by remember { mutableStateOf(false) }
    var showFontSheet by remember { mutableStateOf(false) }
    var galleryState by remember { mutableStateOf<GalleryViewerState?>(null) }

    val detail = (uiState.detailState as? UiState.Success)?.data
    val showTopBarTitle by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 0 }
    }
    val readingHazeState = remember { HazeState() }
    val readingScrollController = rememberFloatingNavBarScrollController(followFinger = false)
    val density = LocalDensity.current
    val maxReadingDockOffsetPx = with(density) { 104.dp.toPx() }
    val readingBarHideProgress by animateFloatAsState(
        targetValue = ReadingBarVisuals.targetHideProgress(
            hasDetail = detail != null,
            isScrollBarVisible = readingScrollController.isVisible,
        ),
        animationSpec = CleanGoalMotion.SpatialFastFloat,
        label = "article_mini_bar_hide",
    )
    // Whenever an article detail is loaded or swapped, ensure scroll-hide state starts revealed.
    LaunchedEffect(detail?.id) {
        if (detail != null) {
            readingScrollController.show()
        }
    }

    LaunchedEffect(uiState.snackbarMessage) {
        val message = uiState.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearSnackbar()
    }

    // Infinite scroll trigger for comments when near the bottom of the reader
    LaunchedEffect(listState, uiState.commentSection.sortMode, uiState.commentSection.isLoadingMoreActive) {
        snapshotFlow {
            val info = listState.layoutInfo
            val total = info.totalItemsCount
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 4 && lastVisible >= total - 2
        }
            .distinctUntilChanged()
            .collect { atBottom ->
                if (atBottom) {
                    viewModel.loadMoreComments()
                }
            }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.background,
                ),
                navigationIcon = {
                    PureFloatingIconButton(
                        onClick = onNavigateBack,
                        contentDescription = "返回",
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        modifier = Modifier.padding(start = 12.dp),
                    )
                },
                title = {
                    AnimatedVisibility(
                        visible = showTopBarTitle && detail != null,
                        enter = fadeIn(CleanGoalMotion.effectsEnter(180)),
                        exit = fadeOut(CleanGoalMotion.effectsExit(140)),
                    ) {
                        Text(
                            text = detail?.title.orEmpty(),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(start = 6.dp),
                        )
                    }
                },
                actions = {
                    Box(modifier = Modifier.padding(end = 12.dp)) {
                        PureFloatingIconButton(
                            onClick = { showOverflowMenu = true },
                            contentDescription = "更多选项",
                            icon = Icons.Rounded.MoreVert,
                        )
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text("在浏览器打开") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                        contentDescription = null,
                                    )
                                },
                                enabled = detail != null,
                                onClick = {
                                    showOverflowMenu = false
                                    detail?.let { openInCustomTabOrBrowser(context, it.shareUrl) }
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("复制原文链接") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.ContentCopy,
                                        contentDescription = null,
                                    )
                                },
                                enabled = detail != null,
                                onClick = {
                                    showOverflowMenu = false
                                    detail?.let {
                                        copyToClipboard(context, it.shareUrl)
                                        scope.launch {
                                            snackbarHostState.showSnackbar("已复制原文链接")
                                        }
                                    }
                                },
                            )
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        when (val detailState = uiState.detailState) {
            is UiState.Loading -> {
                ArticleLoadingSkeleton(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                )
            }
            is UiState.Error -> {
                ErrorRetryView(
                    message = detailState.message,
                    onRetry = viewModel::retryDetail,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                )
            }
            is UiState.Empty -> {
                ErrorRetryView(
                    message = detailState.message ?: "未找到文章内容",
                    onRetry = viewModel::retryDetail,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                )
            }
            is UiState.Success -> {
                val article = detailState.data
                val commentsScrollIndex = computeCommentsHeaderIndex(
                    article = article,
                    relatedCount = uiState.relatedArticles.size,
                )

                Box(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .nestedScroll(readingScrollController.nestedScrollConnection)
                            .hazeSource(state = readingHazeState),
                    ) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding),
                            contentPadding = PaddingValues(bottom = 96.dp),
                        ) {
                    item(key = "article_header_${article.id}") {
                        ArticleHeader(
                            detail = article,
                            onJumpToComments = {
                                scope.launch {
                                    listState.animateScrollToItem(commentsScrollIndex)
                                }
                            },
                        )
                    }

                    if (article.relatedEntities.isNotEmpty()) {
                        item(key = "article_entities_${article.id}") {
                            RelatedEntitiesRow(
                                entities = article.relatedEntities,
                                onEntityClick = { tag ->
                                    when (tag.entityType.uppercase()) {
                                        "TEAM" -> onOpenTeam(tag.id)
                                        "PLAYER" -> onOpenPlayer(tag.id)
                                    }
                                },
                            )
                        }
                    }

                    if (article.isBlockedPaidContent) {
                        item(key = "blocked_paid_notice") {
                            BlockedPaidContentCard(
                                showOpenInBrowser = article.shareUrl.startsWith("https://", ignoreCase = true),
                                onOpenInBrowser = { openInCustomTabOrBrowser(context, article.shareUrl) },
                            )
                        }
                    } else {
                        itemsIndexed(
                            items = article.blocks,
                            key = { idx, _ -> "block_${article.id}_$idx" },
                        ) { _, block ->
                            ArticleBlockRenderer(
                                block = block,
                                onImageClick = { galleryIdx, url ->
                                    val images = article.galleryImages.ifEmpty { listOf(url) }
                                    val targetIdx = if (galleryIdx in images.indices) {
                                        galleryIdx
                                    } else {
                                        images.indexOf(url).coerceAtLeast(0)
                                    }
                                    galleryState = GalleryViewerState(images = images, initialIndex = targetIdx)
                                },
                                onLinkClick = { rawUrl ->
                                    routeArticleLink(
                                        url = rawUrl,
                                        context = context,
                                        onOpenArticle = onOpenArticle,
                                        onOpenTeam = onOpenTeam,
                                        onOpenPlayer = onOpenPlayer,
                                    )
                                },
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                            )
                        }
                    }

                    item(key = "source_attribution_${article.id}") {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "内容来自公开网络接口，版权归原作者及原发布方所有",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(
                                    onClick = { openInCustomTabOrBrowser(context, article.shareUrl) },
                                    shape = RoundedCornerShape(999.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                ) {
                                    Text(
                                        text = "查看原文",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    )
                                }
                            }
                        }
                    }

                    if (uiState.relatedArticles.isNotEmpty()) {
                        item(key = "related_articles_header") {
                            Column(modifier = Modifier.padding(top = 18.dp)) {
                                HorizontalDivider(
                                    thickness = 6.dp,
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                )
                                Text(
                                    text = "相关推荐",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                )
                            }
                        }

                        items(
                            items = uiState.relatedArticles,
                            key = { "related_${it.id}" },
                        ) { related ->
                            NewsArticleCard(
                                article = related,
                                onClick = { onOpenArticle(related.id) },
                                compact = true,
                                modifier = Modifier.padding(bottom = 10.dp),
                            )
                        }
                    }

                    commentsSectionItems(
                        commentSection = uiState.commentSection,
                        onSelectSort = viewModel::selectCommentSort,
                        onRetryComments = viewModel::retryComments,
                        onLoadMoreComments = viewModel::loadMoreComments,
                        onOpenReplies = viewModel::openReplies,
                        onOpenCommentImage = { images, idx ->
                            galleryState = GalleryViewerState(images = images, initialIndex = idx)
                        },
                    )

                    item(key = "reader_nav_bar_spacer") {
                        Spacer(modifier = Modifier.navigationBarsPadding())
                    }
                }
                    }

                    // Mini frosted floating reading action bar matching FrostedFloatingNavBar.
                    if (ReadingBarVisuals.isBarMounted(readingBarHideProgress)) {
                        MiniFrostedReadingBar(
                            commentCount = uiState.commentSection.totalCommentCount,
                            isBookmarked = uiState.isBookmarked,
                            hazeState = readingHazeState,
                            onJumpToComments = {
                                scope.launch {
                                    listState.animateScrollToItem(commentsScrollIndex)
                                }
                            },
                            onToggleBookmark = viewModel::toggleBookmark,
                            onOpenFontSheet = { showFontSheet = true },
                            onShare = { shareArticle(context, article.title, article.shareUrl) },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .graphicsLayer {
                                    translationY = readingBarHideProgress * maxReadingDockOffsetPx
                                    alpha = ReadingBarVisuals.barAlpha(readingBarHideProgress)
                                    val scale = 1f - 0.08f * readingBarHideProgress
                                    scaleX = scale
                                    scaleY = scale
                                },
                        )
                    }
                }
            }
        }
    }

    if (showFontSheet) {
        FontScaleBottomSheet(
            currentScale = uiState.fontScale,
            onScaleChange = viewModel::updateFontScale,
            onDismiss = { showFontSheet = false },
        )
    }

    uiState.activeRepliesSheet?.let { repliesSheet ->
        CommentRepliesSheet(
            sheetState = repliesSheet,
            onDismiss = viewModel::dismissReplies,
            onRetry = viewModel::retryReplies,
            onLoadMore = viewModel::loadMoreReplies,
            onSelectSort = viewModel::selectReplySort,
            onOpenImages = { images, idx ->
                galleryState = GalleryViewerState(images = images, initialIndex = idx)
            },
        )
    }

    galleryState?.let { viewer ->
        ZoomableImageGallery(
            images = viewer.images,
            initialIndex = viewer.initialIndex,
            onDismiss = { galleryState = null },
        )
    }
}

@OptIn(ExperimentalHazeApi::class)
@Composable
private fun MiniFrostedReadingBar(
    commentCount: Int?,
    isBookmarked: Boolean,
    hazeState: HazeState,
    onJumpToComments: () -> Unit,
    onToggleBookmark: () -> Unit,
    onOpenFontSheet: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val pureColors = LocalCleanGoalColors.current
    val isDark = colorScheme.background.luminance() < 0.25f
    val dockShape = RoundedCornerShape(28.dp)
    val backdropColor = ReadingBarVisuals.backdropColor(colorScheme)
    val hazeBackgroundColor = ReadingBarVisuals.surfaceBaseColor(colorScheme)
    val hazeTintColor = ReadingBarVisuals.hazeTintColor(colorScheme)
    val hazeFallbackScrimColor = ReadingBarVisuals.hazeFallbackScrimColor(colorScheme)

    val borderBrush = remember(pureColors.glassBorderTop, pureColors.glassBorderBottom) {
        Brush.verticalGradient(
            colors = listOf(pureColors.glassBorderTop, pureColors.glassBorderBottom),
        )
    }
    val hazeStyle = remember(hazeBackgroundColor, hazeTintColor, hazeFallbackScrimColor) {
        HazeStyle(
            backgroundColor = hazeBackgroundColor,
            tint = HazeTint(hazeTintColor),
            blurRadius = 18.dp,
            noiseFactor = 0.02f,
            fallbackTint = HazeTint(hazeFallbackScrimColor),
        )
    }
    val supportsNativeBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 28.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .shadow(
                    elevation = if (isDark) 10.dp else 8.dp,
                    shape = dockShape,
                    ambientColor = Color.Black.copy(alpha = if (isDark) 0.50f else 0.12f),
                    spotColor = Color.Black.copy(alpha = if (isDark) 0.60f else 0.16f),
                    clip = false,
                )
                .clip(dockShape)
                // Always-present surface scrim under Haze (and the pre-Android 12 scrim). When Haze
                // draws its blurred opaque-background layer it covers this scrim; if Haze skips
                // drawing for any reason, this layer keeps the capsule readable (alpha 0.93).
                .background(backdropColor)
                .then(
                    if (supportsNativeBlur) {
                        Modifier.hazeEffect(state = hazeState, style = hazeStyle) {
                            // This bar is a sibling of readingHazeState's hazeSource, nested inside
                            // MainActivity's outer hazeSource (zIndex 0f). That outer source exposes
                            // ModifierLocalCurrentHazeZIndex = 0f here, so Haze's default filter
                            // (area.zIndex < hazeZIndex -> 0f < 0f == false) drops our source area,
                            // makes HazeEffectNode.isValid false and paints no background at all.
                            // Selecting this HazeState's areas explicitly fixes the empty capture.
                            canDrawArea = { true }
                        }
                    } else {
                        Modifier
                    },
                )
                .border(width = 0.85.dp, brush = borderBrush, shape = dockShape)
                .padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MiniReadingActionButton(
                icon = Icons.Outlined.ChatBubbleOutline,
                label = if (commentCount != null && commentCount > 0) formatCompactCount(commentCount) else "评论",
                isActive = false,
                onClick = onJumpToComments,
                modifier = Modifier.weight(1f),
            )
            MiniReadingActionButton(
                icon = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                label = if (isBookmarked) "已收藏" else "收藏",
                isActive = isBookmarked,
                onClick = onToggleBookmark,
                modifier = Modifier.weight(1f),
            )
            MiniReadingActionButton(
                icon = Icons.Outlined.FormatSize,
                label = "字号",
                isActive = false,
                onClick = onOpenFontSheet,
                modifier = Modifier.weight(1f),
            )
            MiniReadingActionButton(
                icon = Icons.Outlined.Share,
                label = "分享",
                isActive = false,
                onClick = onShare,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun MiniReadingActionButton(
    icon: ImageVector,
    label: String,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.90f else 1f,
        animationSpec = CleanGoalMotion.SpatialPressFloat,
        label = "mini_reading_btn_scale",
    )
    val contentColor by animateColorAsState(
        targetValue = ReadingBarVisuals.actionContentColor(colorScheme, isActive),
        animationSpec = tween(durationMillis = 160, easing = CleanGoalMotion.EmphasizedDecelerate),
        label = "mini_reading_btn_color",
    )
    val containerColor by animateColorAsState(
        targetValue = ReadingBarVisuals.actionContainerColor(colorScheme, isActive),
        animationSpec = tween(durationMillis = 160, easing = CleanGoalMotion.EmphasizedDecelerate),
        label = "mini_reading_btn_container",
    )

    Row(
        modifier = modifier
            .fillMaxHeight()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(20.dp))
            .background(containerColor)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = contentColor,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.tabular(),
            fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
            color = contentColor,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun ArticleHeader(
    detail: ArticleDetail,
    onJumpToComments: () -> Unit,
) {
    val fontScale = LocalArticleFontScale.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = detail.title,
            style = MaterialTheme.typography.headlineMedium.copy(
                fontSize = (22f * fontScale).sp,
                lineHeight = (30f * fontScale).sp,
                fontWeight = FontWeight.Bold,
            ),
            color = MaterialTheme.colorScheme.onSurface,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
            ) {
                if (detail.author.isNotBlank()) {
                    Text(
                        text = detail.author,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (detail.displayTime.isNotBlank()) {
                    Text(
                        text = detail.displayTime,
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                onClick = onJumpToComments,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ChatBubbleOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = "看评论",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        HorizontalDivider(
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant,
        )
    }
}

@Composable
private fun RelatedEntitiesRow(
    entities: List<EntityTag>,
    onEntityClick: (EntityTag) -> Unit,
) {
    val clickableEntities = entities.filter {
        it.entityType.equals("TEAM", ignoreCase = true) ||
            it.entityType.equals("PLAYER", ignoreCase = true)
    }
    if (clickableEntities.isEmpty()) return

    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(
            items = clickableEntities,
            key = { "${it.entityType}_${it.id}" },
        ) { entity ->
            Surface(
                onClick = { onEntityClick(entity) },
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (!entity.logoUrl.isNullOrBlank()) {
                        SafeAsyncImage(
                            url = entity.logoUrl,
                            contentDescription = entity.name,
                            contentScale = ContentScale.Fit,
                            bypassDataSaver = true,
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape),
                        )
                    }
                    Text(
                        text = entity.name,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun BlockedPaidContentCard(
    showOpenInBrowser: Boolean = true,
    onOpenInBrowser: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 20.dp),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.Block,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(40.dp),
            )
            Text(
                text = "该条目暂不支持正文预览",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Text(
                text = "该内容可能需要登录或完整网页环境才能查看，如需浏览请使用外部浏览器打开原文。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (showOpenInBrowser) {
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedButton(onClick = onOpenInBrowser) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("在浏览器查看原文")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FontScaleBottomSheet(
    currentScale: Float,
    onScaleChange: (Float) -> Unit,
    onDismiss: () -> Unit,
) {
    val presets = listOf(
        "小" to 0.90f,
        "标准" to 1.00f,
        "大" to 1.15f,
        "特大" to 1.30f,
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "正文阅读字号",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "${(currentScale * 100f).roundToInt()}%",
                    style = MaterialTheme.typography.labelLarge.tabular(),
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            Slider(
                value = currentScale,
                onValueChange = { value ->
                    val snapped = (value * 20f).roundToInt() / 20f
                    onScaleChange(snapped)
                },
                valueRange = UserPreferences.MIN_FONT_SCALE..UserPreferences.MAX_FONT_SCALE,
                steps = 11,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                presets.forEach { (label, presetScale) ->
                    val selected = kotlin.math.abs(currentScale - presetScale) < 0.03f
                    FilterChip(
                        selected = selected,
                        onClick = { onScaleChange(presetScale) },
                        label = {
                            Text(
                                text = label,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun ArticleLoadingSkeleton(
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(horizontal = 16.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ShimmerBox(modifier = Modifier.fillMaxWidth().height(24.dp))
        ShimmerBox(modifier = Modifier.fillMaxWidth(0.75f).height(24.dp))
        ShimmerBox(modifier = Modifier.width(160.dp).height(14.dp))
        Spacer(modifier = Modifier.height(6.dp))
        ShimmerBox(
            modifier = Modifier.fillMaxWidth().height(200.dp),
            shape = RoundedCornerShape(12.dp),
        )
        repeat(5) {
            ShimmerBox(modifier = Modifier.fillMaxWidth().height(16.dp))
        }
        ShimmerBox(modifier = Modifier.fillMaxWidth(0.62f).height(16.dp))
    }
}

private fun computeCommentsHeaderIndex(
    article: ArticleDetail,
    relatedCount: Int,
): Int {
    var index = 1 // header
    if (article.relatedEntities.isNotEmpty()) index += 1
    index += if (article.isBlockedPaidContent) 1 else article.blocks.size
    index += 1 // source attribution footer
    if (relatedCount > 0) index += 1 + relatedCount
    return index
}

private fun routeArticleLink(
    url: String,
    context: Context,
    onOpenArticle: (String) -> Unit,
    onOpenTeam: (String) -> Unit,
    onOpenPlayer: (String) -> Unit,
) {
    ArticleIdRegex.find(url)?.groupValues?.getOrNull(1)?.let { id ->
        onOpenArticle(id)
        return
    }
    TeamIdRegex.find(url)?.groupValues?.getOrNull(1)?.let { id ->
        onOpenTeam(IdNormalizer.toPrefixedEntityId(id))
        return
    }
    PlayerIdRegex.find(url)?.groupValues?.getOrNull(1)?.let { id ->
        onOpenPlayer(IdNormalizer.toPrefixedEntityId(id))
        return
    }
    openInCustomTabOrBrowser(context, url)
}

private fun shareArticle(context: Context, title: String, shareUrl: String) {
    val shareText = if (shareUrl.startsWith("https://", ignoreCase = true)) {
        "$title\n$shareUrl"
    } else {
        title
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, title)
        putExtra(Intent.EXTRA_TEXT, shareText)
    }
    runCatching {
        context.startActivity(Intent.createChooser(intent, "分享资讯"))
    }
}

private fun openInCustomTabOrBrowser(context: Context, url: String) {
    val trimmed = url.trim()
    if (!trimmed.startsWith("https://", ignoreCase = true)) return
    val uri = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return
    val launched = runCatching {
        CustomTabsIntent.Builder()
            .setShowTitle(true)
            .build()
            .launchUrl(context, uri)
    }.isSuccess
    if (!launched) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
        }
    }
}

private fun copyToClipboard(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText("CleanGoal Link", text))
}
