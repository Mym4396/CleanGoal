package com.cleangoal.app.data.di

import com.cleangoal.app.core.di.CoreContainer
import com.cleangoal.app.core.network.DataSourceConfig
import com.cleangoal.app.data.remote.FeedApiService
import com.cleangoal.app.data.remote.StatsApiService
import com.cleangoal.app.data.repository.CompetitionRepositoryImpl
import com.cleangoal.app.data.repository.EntityRepositoryImpl
import com.cleangoal.app.data.repository.MatchRepositoryImpl
import com.cleangoal.app.data.repository.NewsRepositoryImpl
import com.cleangoal.app.data.repository.SearchRepositoryImpl
import com.cleangoal.app.data.repository.UserLibraryRepositoryImpl
import com.cleangoal.app.domain.filter.ArticleHtmlCleaner
import com.cleangoal.app.domain.filter.ContentFilterEngine
import com.cleangoal.app.domain.repository.CompetitionRepository
import com.cleangoal.app.domain.repository.EntityRepository
import com.cleangoal.app.domain.repository.MatchRepository
import com.cleangoal.app.domain.repository.NewsRepository
import com.cleangoal.app.domain.repository.SearchRepository
import com.cleangoal.app.domain.repository.UserLibraryRepository
import kotlinx.coroutines.flow.first

class DataContainer(
    val coreContainer: CoreContainer,
) {
    private val strictAntiBettingProvider: suspend () -> Boolean = {
        runCatching {
            coreContainer.preferencesRepository.preferences.first().strictAntiBettingFilter
        }.getOrDefault(true)
    }

    private val mutedKeywordsProvider: suspend () -> Set<String> = {
        runCatching {
            coreContainer.database.mutedKeywordDao().getAll().map { it.keyword }.toSet()
        }.getOrDefault(emptySet())
    }

    val feedApi: FeedApiService by lazy {
        coreContainer.createRetrofit(DataSourceConfig.FEED_BASE_URL).create(FeedApiService::class.java)
    }

    val statsApi: StatsApiService by lazy {
        coreContainer.createRetrofit(DataSourceConfig.STATS_BASE_URL).create(StatsApiService::class.java)
    }

    val contentFilterEngine: ContentFilterEngine by lazy { ContentFilterEngine() }

    val articleHtmlCleaner: ArticleHtmlCleaner by lazy { ArticleHtmlCleaner(contentFilterEngine) }

    val userLibraryRepository: UserLibraryRepository by lazy {
        UserLibraryRepositoryImpl(coreContainer)
    }

    val newsRepository: NewsRepository by lazy {
        NewsRepositoryImpl(feedApi, contentFilterEngine, articleHtmlCleaner, coreContainer)
    }

    val matchRepository: MatchRepository by lazy {
        MatchRepositoryImpl(
            feedApi = feedApi,
            statsApi = statsApi,
            contentFilterEngine = contentFilterEngine,
            json = coreContainer.json,
            strictAntiBettingProvider = strictAntiBettingProvider,
            mutedKeywordsProvider = mutedKeywordsProvider,
        )
    }

    val competitionRepository: CompetitionRepository by lazy {
        CompetitionRepositoryImpl(feedApi, statsApi, contentFilterEngine)
    }

    val entityRepository: EntityRepository by lazy {
        EntityRepositoryImpl(
            feedApi = feedApi,
            statsApi = statsApi,
            contentFilterEngine = contentFilterEngine,
            strictAntiBettingProvider = strictAntiBettingProvider,
            mutedKeywordsProvider = mutedKeywordsProvider,
        )
    }

    val searchRepository: SearchRepository by lazy {
        SearchRepositoryImpl(
            feedApi = feedApi,
            entityRepository = entityRepository,
            newsRepository = newsRepository,
            contentFilterEngine = contentFilterEngine,
            json = coreContainer.json,
            strictAntiBettingProvider = strictAntiBettingProvider,
            mutedKeywordsProvider = mutedKeywordsProvider,
        )
    }
}
