package com.cleangoal.app.feature.myteam

import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import com.cleangoal.app.core.navigation.Routes
import com.cleangoal.app.data.di.DataContainer
import com.cleangoal.app.feature.favorites.BookmarksScreen
import com.cleangoal.app.feature.favorites.BookmarksViewModel
import com.cleangoal.app.feature.favorites.HistoryScreen
import com.cleangoal.app.feature.favorites.HistoryViewModel
import com.cleangoal.app.feature.favorites.MineScreen
import com.cleangoal.app.feature.favorites.MineViewModel
import com.cleangoal.app.feature.favorites.MutedKeywordsScreen
import com.cleangoal.app.feature.favorites.MutedKeywordsViewModel
import com.cleangoal.app.feature.settings.AboutScreen
import com.cleangoal.app.feature.settings.DataSourceConfigScreen
import com.cleangoal.app.feature.settings.SettingsScreen
import com.cleangoal.app.feature.settings.SettingsViewModel

/**
 * Registers the My Team (主队), Mine (我的), Local Library (Bookmarks/History/MutedKeywords),
 * Settings, and About destinations onto the app's root [NavGraphBuilder].
 */
fun NavGraphBuilder.settingsFeatureGraph(
    dataContainer: DataContainer,
    navController: NavHostController,
) {
    composable<Routes.MyTeam> {
        val viewModel: MyTeamViewModel = viewModel(
            factory = MyTeamViewModel.factory(dataContainer),
        )
        MyTeamScreen(
            viewModel = viewModel,
            onOpenTeamDetail = { teamId ->
                navController.navigate(Routes.TeamDetail(id = teamId))
            },
            onOpenMatchDetail = { matchId ->
                navController.navigate(Routes.MatchDetail(id = matchId))
            },
            onOpenArticleDetail = { articleId ->
                navController.navigate(Routes.ArticleDetail(id = articleId))
            },
            onOpenPlayerDetail = { playerId ->
                navController.navigate(Routes.PlayerDetail(id = playerId))
            },
        )
    }

    composable<Routes.Mine> {
        val viewModel: MineViewModel = viewModel(
            factory = MineViewModel.factory(dataContainer),
        )
        MineScreen(
            viewModel = viewModel,
            onNavigateToMyTeamTab = {
                navController.navigate(Routes.MyTeam) {
                    popUpTo(navController.graph.findStartDestination().id) {
                        saveState = true
                    }
                    launchSingleTop = true
                    restoreState = true
                }
            },
            onOpenTeamDetail = { teamId ->
                navController.navigate(Routes.TeamDetail(id = teamId))
            },
            onOpenSearch = {
                navController.navigate(Routes.Search)
            },
            onOpenBookmarks = {
                navController.navigate(Routes.Bookmarks)
            },
            onOpenHistory = {
                navController.navigate(Routes.History)
            },
            onOpenMutedKeywords = {
                navController.navigate(Routes.MutedKeywords)
            },
            onOpenSettings = {
                navController.navigate(Routes.Settings)
            },
            onOpenAbout = {
                navController.navigate(Routes.About)
            },
        )
    }

    composable<Routes.Bookmarks> {
        val viewModel: BookmarksViewModel = viewModel(
            factory = BookmarksViewModel.factory(dataContainer),
        )
        BookmarksScreen(
            viewModel = viewModel,
            onBack = { navController.popBackStack() },
            onOpenArticle = { articleId ->
                navController.navigate(Routes.ArticleDetail(id = articleId))
            },
        )
    }

    composable<Routes.History> {
        val viewModel: HistoryViewModel = viewModel(
            factory = HistoryViewModel.factory(dataContainer),
        )
        HistoryScreen(
            viewModel = viewModel,
            onBack = { navController.popBackStack() },
            onOpenArticle = { articleId ->
                navController.navigate(Routes.ArticleDetail(id = articleId))
            },
        )
    }

    composable<Routes.MutedKeywords> {
        val viewModel: MutedKeywordsViewModel = viewModel(
            factory = MutedKeywordsViewModel.factory(dataContainer),
        )
        MutedKeywordsScreen(
            viewModel = viewModel,
            onBack = { navController.popBackStack() },
        )
    }

    composable<Routes.Settings> {
        val viewModel: SettingsViewModel = viewModel(
            factory = SettingsViewModel.factory(dataContainer),
        )
        SettingsScreen(
            viewModel = viewModel,
            onBack = { navController.popBackStack() },
            onOpenMutedKeywords = {
                navController.navigate(Routes.MutedKeywords)
            },
            onOpenDataSourceConfig = {
                navController.navigate(Routes.DataSourceConfig)
            },
        )
    }

    composable<Routes.DataSourceConfig> {
        val viewModel: SettingsViewModel = viewModel(
            factory = SettingsViewModel.factory(dataContainer),
        )
        DataSourceConfigScreen(
            viewModel = viewModel,
            onBack = { navController.popBackStack() },
        )
    }

    composable<Routes.About> {
        AboutScreen(
            onBack = { navController.popBackStack() },
        )
    }
}
