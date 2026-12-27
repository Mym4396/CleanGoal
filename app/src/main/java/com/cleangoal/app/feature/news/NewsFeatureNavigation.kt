package com.cleangoal.app.feature.news

import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.cleangoal.app.core.navigation.Routes
import com.cleangoal.app.data.di.DataContainer
import com.cleangoal.app.feature.article.ArticleDetailScreen
import com.cleangoal.app.feature.article.ArticleViewModel
import com.cleangoal.app.feature.search.SearchScreen
import com.cleangoal.app.feature.search.SearchViewModel

fun NavGraphBuilder.newsFeatureGraph(
    dataContainer: DataContainer,
    navController: NavHostController,
) {
    composable<Routes.News> {
        val viewModel: NewsViewModel = viewModel(
            factory = NewsViewModel.factory(dataContainer),
        )
        NewsScreen(
            viewModel = viewModel,
            onOpenArticle = { articleId ->
                navController.navigate(Routes.ArticleDetail(id = articleId))
            },
            onOpenSearch = {
                navController.navigate(Routes.Search)
            },
        )
    }

    composable<Routes.ArticleDetail> { backStackEntry ->
        val route = backStackEntry.toRoute<Routes.ArticleDetail>()
        val viewModel: ArticleViewModel = viewModel(
            key = "article_${route.id}",
            factory = ArticleViewModel.factory(
                articleId = route.id,
                dataContainer = dataContainer,
            ),
        )
        ArticleDetailScreen(
            viewModel = viewModel,
            onNavigateBack = { navController.popBackStack() },
            onOpenArticle = { targetId ->
                if (targetId != route.id) {
                    navController.navigate(Routes.ArticleDetail(id = targetId))
                }
            },
            onOpenTeam = { teamId ->
                navController.navigate(Routes.TeamDetail(id = teamId))
            },
            onOpenPlayer = { playerId ->
                navController.navigate(Routes.PlayerDetail(id = playerId))
            },
        )
    }

    composable<Routes.Search> {
        val viewModel: SearchViewModel = viewModel(
            factory = SearchViewModel.factory(dataContainer),
        )
        SearchScreen(
            viewModel = viewModel,
            onNavigateBack = { navController.popBackStack() },
            onOpenTeam = { teamId ->
                navController.navigate(Routes.TeamDetail(id = teamId))
            },
            onOpenPlayer = { playerId ->
                navController.navigate(Routes.PlayerDetail(id = playerId))
            },
            onOpenMatch = { matchId ->
                navController.navigate(Routes.MatchDetail(id = matchId))
            },
            onOpenArticle = { articleId ->
                navController.navigate(Routes.ArticleDetail(id = articleId))
            },
        )
    }
}
