package com.cleangoal.app.feature.article

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.cleangoal.app.core.preferences.UserPreferences
import com.cleangoal.app.core.preferences.UserPreferencesRepository
import com.cleangoal.app.core.ui.UiState
import com.cleangoal.app.data.di.DataContainer
import com.cleangoal.app.domain.model.ArticleDetail
import com.cleangoal.app.domain.model.Comment
import com.cleangoal.app.domain.model.CommentPage
import com.cleangoal.app.domain.model.CommentRepliesPage
import com.cleangoal.app.domain.model.NewsArticle
import com.cleangoal.app.domain.repository.NewsRepository
import com.cleangoal.app.domain.repository.UserLibraryRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class CommentSortMode(val label: String) {
    HOT("热门评论"),
    LATEST("最新评论"),
}

// Matches the server's reply sort keys: `up` = 默认排序, `down` = 查看最新, `hot` = 查看最热.
enum class ReplySortMode(val apiValue: String, val label: String) {
    DEFAULT("up", "默认"),
    LATEST("down", "最新"),
    HOTTEST("hot", "最热"),
}

data class CommentSectionState(
    val sortMode: CommentSortMode = CommentSortMode.HOT,
    val hotComments: UiState<CommentPage> = UiState.Loading,
    val latestComments: UiState<CommentPage> = UiState.Loading,
    val totalCommentCount: Int? = null,
    val isLoadingMoreHot: Boolean = false,
    val isLoadingMoreLatest: Boolean = false,
    val loadMoreError: String? = null,
) {
    val activeCommentsState: UiState<CommentPage>
        get() = when (sortMode) {
            CommentSortMode.HOT -> hotComments
            CommentSortMode.LATEST -> latestComments
        }

    val isLoadingMoreActive: Boolean
        get() = when (sortMode) {
            CommentSortMode.HOT -> isLoadingMoreHot
            CommentSortMode.LATEST -> isLoadingMoreLatest
        }
}

data class RepliesSheetState(
    val rootComment: Comment,
    val repliesState: UiState<CommentRepliesPage> = UiState.Loading,
    val sortMode: ReplySortMode = ReplySortMode.DEFAULT,
    val isLoadingMore: Boolean = false,
    val loadMoreError: String? = null,
)

data class ArticleScreenUiState(
    val articleId: String,
    val detailState: UiState<ArticleDetail> = UiState.Loading,
    val relatedArticles: List<NewsArticle> = emptyList(),
    val isBookmarked: Boolean = false,
    val fontScale: Float = 1.0f,
    val commentSection: CommentSectionState = CommentSectionState(),
    val activeRepliesSheet: RepliesSheetState? = null,
    val snackbarMessage: String? = null,
)

private data class ArticleInternalState(
    val detailState: UiState<ArticleDetail> = UiState.Loading,
    val rawRelatedArticles: List<NewsArticle> = emptyList(),
    val commentSection: CommentSectionState = CommentSectionState(),
    val activeRepliesSheet: RepliesSheetState? = null,
    val snackbarMessage: String? = null,
)

class ArticleViewModel(
    private val articleId: String,
    private val newsRepository: NewsRepository,
    private val userLibraryRepository: UserLibraryRepository,
    preferencesFlow: Flow<UserPreferences>,
    private val saveFontScale: suspend (Float) -> Unit,
) : ViewModel() {

    constructor(
        articleId: String,
        newsRepository: NewsRepository,
        userLibraryRepository: UserLibraryRepository,
        preferencesRepository: UserPreferencesRepository,
    ) : this(
        articleId = articleId,
        newsRepository = newsRepository,
        userLibraryRepository = userLibraryRepository,
        preferencesFlow = preferencesRepository.preferences,
        saveFontScale = preferencesRepository::setArticleFontScale,
    )

    private val internalState = MutableStateFlow(ArticleInternalState())
    private var hasLoadedLatestComments = false
    private var hotCommentsJob: Job? = null
    private var latestCommentsJob: Job? = null
    private var repliesJob: Job? = null

    private val mutedKeywordsFlow: Flow<Set<String>> = userLibraryRepository
        .observeMutedKeywords()
        .map { entities -> entities.map { it.keyword.trim() }.filter { it.isNotEmpty() }.toSet() }

    val uiState: StateFlow<ArticleScreenUiState> = combine(
        internalState,
        userLibraryRepository.observeIsBookmarked(articleId),
        preferencesFlow.map { it.articleFontScale },
        mutedKeywordsFlow,
    ) { state, isBookmarked, fontScale, mutedKeywords ->
        val filteredRelated = if (mutedKeywords.isEmpty()) {
            state.rawRelatedArticles
        } else {
            state.rawRelatedArticles.filterNot { article ->
                mutedKeywords.any { kw ->
                    article.title.contains(kw, ignoreCase = true) ||
                        article.description.contains(kw, ignoreCase = true)
                }
            }
        }
        ArticleScreenUiState(
            articleId = articleId,
            detailState = state.detailState,
            relatedArticles = filteredRelated,
            isBookmarked = isBookmarked,
            fontScale = fontScale,
            commentSection = state.commentSection,
            activeRepliesSheet = state.activeRepliesSheet,
            snackbarMessage = state.snackbarMessage,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = ArticleScreenUiState(articleId = articleId),
    )

    init {
        // Show the feed card's comment count immediately while the first comment page is in flight.
        val cachedTotal = newsRepository.getCachedRecentArticles()
            .firstOrNull { it.id == articleId }
            ?.commentsCount
            ?.takeIf { it > 0 }
        if (cachedTotal != null) {
            internalState.update { state ->
                state.copy(commentSection = state.commentSection.copy(totalCommentCount = cachedTotal))
            }
        }
        loadAll()
    }

    fun loadAll() {
        loadArticleDetail()
        loadRelatedArticles()
        loadComments(hot = true, reset = true)
    }

    fun retryDetail() {
        loadArticleDetail()
        if (internalState.value.rawRelatedArticles.isEmpty()) {
            loadRelatedArticles()
        }
    }

    private fun loadArticleDetail() {
        viewModelScope.launch {
            internalState.update { it.copy(detailState = UiState.Loading) }
            val result = newsRepository.getArticleDetail(articleId)
            result.fold(
                onSuccess = { detail ->
                    internalState.update { it.copy(detailState = UiState.Success(detail)) }
                    if (!detail.isBlockedPaidContent) {
                        runCatching {
                            userLibraryRepository.recordReadHistory(
                                articleId = detail.id,
                                title = detail.title,
                                coverUrl = detail.thumbUrl,
                                source = detail.author,
                            )
                        }
                    }
                },
                onFailure = { throwable ->
                    if (throwable is CancellationException) throw throwable
                    internalState.update {
                        it.copy(
                            detailState = UiState.Error(
                                message = throwable.localizedMessage ?: "文章加载失败，请检查网络后重试",
                                throwable = throwable,
                            ),
                        )
                    }
                },
            )
        }
    }

    private fun loadRelatedArticles() {
        viewModelScope.launch {
            val result = newsRepository.getRelatedArticles(articleId)
            result.onSuccess { list ->
                internalState.update {
                    it.copy(rawRelatedArticles = list.filter { item -> item.id != articleId }.distinctBy { item -> item.id })
                }
            }
        }
    }

    fun selectCommentSort(mode: CommentSortMode) {
        internalState.update {
            it.copy(
                commentSection = it.commentSection.copy(
                    sortMode = mode,
                    loadMoreError = null,
                ),
            )
        }
        if (mode == CommentSortMode.LATEST && !hasLoadedLatestComments) {
            loadComments(hot = false, reset = true)
        }
    }

    fun retryComments() {
        val isHot = internalState.value.commentSection.sortMode == CommentSortMode.HOT
        loadComments(hot = isHot, reset = true)
    }

    private fun loadComments(hot: Boolean, reset: Boolean) {
        val currentJob = if (hot) hotCommentsJob else latestCommentsJob
        if (!reset && currentJob?.isActive == true) return
        currentJob?.cancel()

        val job = viewModelScope.launch {
            if (!hot) hasLoadedLatestComments = true
            internalState.update { state ->
                val section = state.commentSection
                state.copy(
                    commentSection = if (hot) {
                        section.copy(hotComments = UiState.Loading, loadMoreError = null)
                    } else {
                        section.copy(latestComments = UiState.Loading, loadMoreError = null)
                    },
                )
            }

            val result = newsRepository.getArticleComments(
                articleId = articleId,
                hot = hot,
                nextPageUrl = null,
            )
            result.fold(
                onSuccess = { page ->
                    val resolved: UiState<CommentPage> = if (page.comments.isEmpty()) {
                        UiState.Empty(if (hot) "暂无热门评论" else "暂无最新评论")
                    } else {
                        UiState.Success(page.copy(comments = page.comments.distinctBy { it.id }))
                    }
                    internalState.update { state ->
                        val section = state.commentSection
                        val resolvedTotal = page.totalCount ?: section.totalCommentCount
                        state.copy(
                            commentSection = if (hot) {
                                section.copy(hotComments = resolved, totalCommentCount = resolvedTotal)
                            } else {
                                section.copy(latestComments = resolved, totalCommentCount = resolvedTotal)
                            },
                        )
                    }
                },
                onFailure = { throwable ->
                    if (throwable is CancellationException) throw throwable
                    val errorState = UiState.Error(
                        message = throwable.localizedMessage ?: "评论加载失败",
                        throwable = throwable,
                    )
                    internalState.update { state ->
                        val section = state.commentSection
                        state.copy(
                            commentSection = if (hot) {
                                section.copy(hotComments = errorState)
                            } else {
                                section.copy(latestComments = errorState)
                            },
                        )
                    }
                },
            )
        }
        if (hot) hotCommentsJob = job else latestCommentsJob = job
    }

    fun loadMoreComments() {
        val section = internalState.value.commentSection
        val isHot = section.sortMode == CommentSortMode.HOT
        val activeState = section.activeCommentsState as? UiState.Success ?: return
        val nextUrl = activeState.data.nextPageUrl ?: return
        if (section.isLoadingMoreActive) return

        viewModelScope.launch {
            internalState.update { state ->
                val cs = state.commentSection
                state.copy(
                    commentSection = if (isHot) {
                        cs.copy(isLoadingMoreHot = true, loadMoreError = null)
                    } else {
                        cs.copy(isLoadingMoreLatest = true, loadMoreError = null)
                    },
                )
            }

            val result = newsRepository.getArticleComments(
                articleId = articleId,
                hot = isHot,
                nextPageUrl = nextUrl,
            )
            result.fold(
                onSuccess = { nextPage ->
                    internalState.update { state ->
                        val cs = state.commentSection
                        val existingPage = ((if (isHot) cs.hotComments else cs.latestComments) as? UiState.Success)?.data
                            ?: return@update state
                        val existingIds = existingPage.comments.mapTo(HashSet()) { it.id }
                        val merged = existingPage.comments + nextPage.comments.filter { it.id !in existingIds }
                        val updatedPage = CommentPage(
                            comments = merged,
                            nextPageUrl = nextPage.nextPageUrl?.takeIf { it != nextUrl },
                            totalCount = nextPage.totalCount ?: existingPage.totalCount,
                        )
                        val resolvedTotal = nextPage.totalCount ?: cs.totalCommentCount
                        state.copy(
                            commentSection = if (isHot) {
                                cs.copy(
                                    hotComments = UiState.Success(updatedPage),
                                    totalCommentCount = resolvedTotal,
                                    isLoadingMoreHot = false,
                                    loadMoreError = null,
                                )
                            } else {
                                cs.copy(
                                    latestComments = UiState.Success(updatedPage),
                                    totalCommentCount = resolvedTotal,
                                    isLoadingMoreLatest = false,
                                    loadMoreError = null,
                                )
                            },
                        )
                    }
                },
                onFailure = { throwable ->
                    if (throwable is CancellationException) throw throwable
                    internalState.update { state ->
                        val cs = state.commentSection
                        state.copy(
                            commentSection = if (isHot) {
                                cs.copy(
                                    isLoadingMoreHot = false,
                                    loadMoreError = throwable.localizedMessage ?: "加载更多评论失败",
                                )
                            } else {
                                cs.copy(
                                    isLoadingMoreLatest = false,
                                    loadMoreError = throwable.localizedMessage ?: "加载更多评论失败",
                                )
                            },
                        )
                    }
                },
            )
        }
    }

    fun openReplies(comment: Comment) {
        loadReplies(comment, ReplySortMode.DEFAULT)
    }

    fun selectReplySort(mode: ReplySortMode) {
        val current = internalState.value.activeRepliesSheet ?: return
        if (current.sortMode == mode) return
        loadReplies(current.rootComment, mode)
    }

    fun retryReplies() {
        val current = internalState.value.activeRepliesSheet ?: return
        loadReplies(current.rootComment, current.sortMode)
    }

    private fun loadReplies(comment: Comment, sort: ReplySortMode) {
        repliesJob?.cancel()
        internalState.update {
            it.copy(
                activeRepliesSheet = RepliesSheetState(
                    rootComment = comment,
                    repliesState = UiState.Loading,
                    sortMode = sort,
                ),
            )
        }
        repliesJob = viewModelScope.launch {
            val result = newsRepository.getCommentReplies(
                commentId = comment.id,
                nextPageUrl = null,
                sort = sort.apiValue,
            )
            result.fold(
                onSuccess = { page ->
                    internalState.update { state ->
                        val currentSheet = state.activeRepliesSheet ?: return@update state
                        if (currentSheet.rootComment.id != comment.id || currentSheet.sortMode != sort) return@update state
                        state.copy(
                            activeRepliesSheet = currentSheet.copy(
                                repliesState = UiState.Success(
                                    page.copy(replies = page.replies.distinctBy { it.id }),
                                ),
                                isLoadingMore = false,
                                loadMoreError = null,
                            ),
                        )
                    }
                },
                onFailure = { throwable ->
                    if (throwable is CancellationException) throw throwable
                    internalState.update { state ->
                        val currentSheet = state.activeRepliesSheet ?: return@update state
                        if (currentSheet.rootComment.id != comment.id || currentSheet.sortMode != sort) return@update state
                        state.copy(
                            activeRepliesSheet = currentSheet.copy(
                                repliesState = UiState.Error(
                                    message = throwable.localizedMessage ?: "回复加载失败",
                                    throwable = throwable,
                                ),
                                isLoadingMore = false,
                            ),
                        )
                    }
                },
            )
        }
    }

    fun loadMoreReplies() {
        val sheet = internalState.value.activeRepliesSheet ?: return
        val currentPage = (sheet.repliesState as? UiState.Success)?.data ?: return
        val nextUrl = currentPage.nextPageUrl ?: return
        if (sheet.isLoadingMore) return
        val requestSort = sheet.sortMode
        val requestRootId = sheet.rootComment.id

        viewModelScope.launch {
            internalState.update { state ->
                val currentSheet = state.activeRepliesSheet ?: return@update state
                if (currentSheet.rootComment.id != requestRootId || currentSheet.sortMode != requestSort) return@update state
                state.copy(activeRepliesSheet = currentSheet.copy(isLoadingMore = true, loadMoreError = null))
            }
            val result = newsRepository.getCommentReplies(
                commentId = requestRootId,
                nextPageUrl = nextUrl,
                sort = requestSort.apiValue,
            )
            result.fold(
                onSuccess = { nextPage ->
                    internalState.update { state ->
                        val currentSheet = state.activeRepliesSheet ?: return@update state
                        if (currentSheet.rootComment.id != requestRootId || currentSheet.sortMode != requestSort) return@update state
                        val existing = (currentSheet.repliesState as? UiState.Success)?.data ?: return@update state
                        val existingIds = existing.replies.mapTo(HashSet()) { it.id }
                        val merged = existing.replies + nextPage.replies.filter { it.id !in existingIds }
                        state.copy(
                            activeRepliesSheet = currentSheet.copy(
                                repliesState = UiState.Success(
                                    existing.copy(
                                        replies = merged,
                                        nextPageUrl = nextPage.nextPageUrl?.takeIf { it != nextUrl },
                                    ),
                                ),
                                isLoadingMore = false,
                                loadMoreError = null,
                            ),
                        )
                    }
                },
                onFailure = { throwable ->
                    if (throwable is CancellationException) throw throwable
                    internalState.update { state ->
                        val currentSheet = state.activeRepliesSheet ?: return@update state
                        if (currentSheet.rootComment.id != requestRootId || currentSheet.sortMode != requestSort) return@update state
                        state.copy(
                            activeRepliesSheet = currentSheet.copy(
                                isLoadingMore = false,
                                loadMoreError = throwable.localizedMessage ?: "加载更多回复失败",
                            ),
                        )
                    }
                },
            )
        }
    }

    fun dismissReplies() {
        repliesJob?.cancel()
        internalState.update { it.copy(activeRepliesSheet = null) }
    }

    fun toggleBookmark() {
        val detail = (internalState.value.detailState as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            val saved = userLibraryRepository.toggleBookmark(detail)
            internalState.update {
                it.copy(snackbarMessage = if (saved) "已加入我的收藏" else "已取消收藏")
            }
        }
    }

    fun updateFontScale(scale: Float) {
        val clamped = scale.coerceIn(UserPreferences.MIN_FONT_SCALE, UserPreferences.MAX_FONT_SCALE)
        viewModelScope.launch {
            saveFontScale(clamped)
        }
    }

    fun clearSnackbar() {
        internalState.update { it.copy(snackbarMessage = null) }
    }

    companion object {
        fun factory(
            articleId: String,
            dataContainer: DataContainer,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return ArticleViewModel(
                    articleId = articleId,
                    newsRepository = dataContainer.newsRepository,
                    userLibraryRepository = dataContainer.userLibraryRepository,
                    preferencesRepository = dataContainer.coreContainer.preferencesRepository,
                ) as T
            }
        }
    }
}
