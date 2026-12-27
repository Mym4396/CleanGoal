package com.cleangoal.app.feature.matches

import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.cleangoal.app.core.navigation.Routes
import com.cleangoal.app.data.di.DataContainer
import com.cleangoal.app.feature.competition.CompetitionScreen
import com.cleangoal.app.feature.competition.CompetitionViewModel
import com.cleangoal.app.feature.entity.PlayerDetailScreen
import com.cleangoal.app.feature.entity.PlayerDetailViewModel
import com.cleangoal.app.feature.entity.TeamDetailScreen
import com.cleangoal.app.feature.entity.TeamDetailViewModel
import com.cleangoal.app.feature.matchdetail.MatchDetailScreen
import com.cleangoal.app.feature.matchdetail.MatchDetailViewModel

/**
 * Registers all Match, Match Detail, Competition Data Hub, Team Detail, and Player Detail routes.
 */
fun NavGraphBuilder.matchFeatureGraph(
    dataContainer: DataContainer,
    navController: NavHostController,
) {
    composable<Routes.Matches> {
        val viewModel: MatchesViewModel = viewModel(
            factory = viewModelFactory {
                initializer {
                    MatchesViewModel(
                        matchRepository = dataContainer.matchRepository,
                        userLibraryRepository = dataContainer.userLibraryRepository,
                        preferencesRepository = dataContainer.coreContainer.preferencesRepository,
                    )
                }
            },
        )
        MatchesScreen(
            viewModel = viewModel,
            onMatchClick = { matchId -> navController.navigate(Routes.MatchDetail(matchId)) },
            onSearchClick = { navController.navigate(Routes.Search) },
        )
    }

    composable<Routes.MatchDetail> { backStackEntry ->
        val route = backStackEntry.toRoute<Routes.MatchDetail>()
        val viewModel: MatchDetailViewModel = viewModel(
            key = "match_detail_${route.id}",
            factory = viewModelFactory {
                initializer {
                    MatchDetailViewModel(
                        matchId = route.id,
                        matchRepository = dataContainer.matchRepository,
                        preferencesRepository = dataContainer.coreContainer.preferencesRepository,
                    )
                }
            },
        )
        MatchDetailScreen(
            viewModel = viewModel,
            onBackClick = { navController.popBackStack() },
            onTeamClick = { teamId -> navController.navigate(Routes.TeamDetail(teamId)) },
            onPlayerClick = { playerId -> navController.navigate(Routes.PlayerDetail(playerId)) },
            onCompetitionClick = { compId, compName ->
                navController.navigate(Routes.CompetitionDetail(id = compId, name = compName))
            },
            onMatchClick = { matchId -> navController.navigate(Routes.MatchDetail(matchId)) },
            onArticleClick = { articleId -> navController.navigate(Routes.ArticleDetail(articleId)) },
        )
    }

    composable<Routes.DataHub> {
        val viewModel: CompetitionViewModel = viewModel(
            key = "competition_data_hub",
            factory = viewModelFactory {
                initializer {
                    CompetitionViewModel(
                        initialCompetitionId = null,
                        initialCompetitionName = null,
                        competitionRepository = dataContainer.competitionRepository,
                        userLibraryRepository = dataContainer.userLibraryRepository,
                    )
                }
            },
        )
        CompetitionScreen(
            viewModel = viewModel,
            isTopLevelTab = true,
            onBackClick = null,
            onSearchClick = { navController.navigate(Routes.Search) },
            onTeamClick = { teamId -> navController.navigate(Routes.TeamDetail(teamId)) },
            onPlayerClick = { playerId -> navController.navigate(Routes.PlayerDetail(playerId)) },
            onMatchClick = { matchId -> navController.navigate(Routes.MatchDetail(matchId)) },
        )
    }

    composable<Routes.CompetitionDetail> { backStackEntry ->
        val route = backStackEntry.toRoute<Routes.CompetitionDetail>()
        val viewModel: CompetitionViewModel = viewModel(
            key = "competition_detail_${route.id}",
            factory = viewModelFactory {
                initializer {
                    CompetitionViewModel(
                        initialCompetitionId = route.id,
                        initialCompetitionName = route.name.takeIf { it.isNotBlank() },
                        competitionRepository = dataContainer.competitionRepository,
                        userLibraryRepository = dataContainer.userLibraryRepository,
                    )
                }
            },
        )
        CompetitionScreen(
            viewModel = viewModel,
            isTopLevelTab = false,
            onBackClick = { navController.popBackStack() },
            onSearchClick = { navController.navigate(Routes.Search) },
            onTeamClick = { teamId -> navController.navigate(Routes.TeamDetail(teamId)) },
            onPlayerClick = { playerId -> navController.navigate(Routes.PlayerDetail(playerId)) },
            onMatchClick = { matchId -> navController.navigate(Routes.MatchDetail(matchId)) },
        )
    }

    composable<Routes.TeamDetail> { backStackEntry ->
        val route = backStackEntry.toRoute<Routes.TeamDetail>()
        val viewModel: TeamDetailViewModel = viewModel(
            key = "team_detail_${route.id}",
            factory = viewModelFactory {
                initializer {
                    TeamDetailViewModel(
                        teamId = route.id,
                        entityRepository = dataContainer.entityRepository,
                        userLibraryRepository = dataContainer.userLibraryRepository,
                        preferencesRepository = dataContainer.coreContainer.preferencesRepository,
                    )
                }
            },
        )
        TeamDetailScreen(
            viewModel = viewModel,
            onBackClick = { navController.popBackStack() },
            onMatchClick = { matchId -> navController.navigate(Routes.MatchDetail(matchId)) },
            onPlayerClick = { playerId -> navController.navigate(Routes.PlayerDetail(playerId)) },
            onTeamClick = { otherTeamId ->
                if (otherTeamId != route.id) {
                    navController.navigate(Routes.TeamDetail(otherTeamId))
                }
            },
            onArticleClick = { articleId -> navController.navigate(Routes.ArticleDetail(articleId)) },
        )
    }

    composable<Routes.PlayerDetail> { backStackEntry ->
        val route = backStackEntry.toRoute<Routes.PlayerDetail>()
        val viewModel: PlayerDetailViewModel = viewModel(
            key = "player_detail_${route.id}",
            factory = viewModelFactory {
                initializer {
                    PlayerDetailViewModel(
                        playerId = route.id,
                        entityRepository = dataContainer.entityRepository,
                        userLibraryRepository = dataContainer.userLibraryRepository,
                    )
                }
            },
        )
        PlayerDetailScreen(
            viewModel = viewModel,
            onBackClick = { navController.popBackStack() },
            onTeamClick = { teamId -> navController.navigate(Routes.TeamDetail(teamId)) },
            onArticleClick = { articleId -> navController.navigate(Routes.ArticleDetail(articleId)) },
        )
    }
}
