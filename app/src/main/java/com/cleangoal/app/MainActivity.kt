package com.cleangoal.app

import android.content.res.Configuration
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.SportsSoccer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.cleangoal.app.core.navigation.Routes
import com.cleangoal.app.core.preferences.AppIconStyle
import com.cleangoal.app.core.preferences.DockBackdropStyle
import com.cleangoal.app.core.preferences.ThemeMode
import com.cleangoal.app.core.theme.CleanGoalTheme
import com.cleangoal.app.core.theme.colorSchemeForPalette
import com.cleangoal.app.core.ui.FloatingNavTab
import com.cleangoal.app.core.ui.FrostedFloatingNavBar
import com.cleangoal.app.core.ui.LocalAppIconStyle
import com.cleangoal.app.core.ui.LocalAutoHideTopBarOnScroll
import com.cleangoal.app.core.ui.LocalCurrentDestination
import com.cleangoal.app.core.ui.LocalFloatingNavBarBottomPadding
import com.cleangoal.app.core.ui.LocalFloatingNavBarScrollController
import com.cleangoal.app.core.ui.LocalHazeState
import com.cleangoal.app.core.ui.LocalOpenDataSourceConfig
import com.cleangoal.app.core.ui.LocalTabReselectDispatcher
import com.cleangoal.app.core.ui.TabReselectDispatcher
import com.cleangoal.app.core.ui.CleanGoalMotion
import com.cleangoal.app.core.ui.applyHighRefreshRate
import com.cleangoal.app.core.ui.convergePendingIconOnStop
import com.cleangoal.app.core.ui.rememberFloatingNavBarScrollController
import com.cleangoal.app.data.di.DataContainer
import com.cleangoal.app.feature.matches.matchFeatureGraph
import com.cleangoal.app.feature.myteam.settingsFeatureGraph
import com.cleangoal.app.feature.news.newsFeatureGraph
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource

class MainActivity : ComponentActivity() {
    private var highRefreshRateEnabled: Boolean = true

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        applyHighRefreshRate(highRefreshRateEnabled)

        val app = application as CleanGoalApp
        // Window background & status bar icon contrast match the resolved initial theme before first draw.
        val initialDark = when (app.initialPreferences.themeMode) {
            ThemeMode.SYSTEM -> {
                (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                    Configuration.UI_MODE_NIGHT_YES
            }
            ThemeMode.LIGHT -> false
            ThemeMode.OLED_DARK -> true
        }
        val initialBgColor = if (initialDark && app.initialPreferences.oledPureBlack) {
            0xFF000000.toInt()
        } else {
            colorSchemeForPalette(
                palette = app.initialPreferences.colorPalette,
                isDark = initialDark,
                oledPureBlack = app.initialPreferences.oledPureBlack,
            ).background.toArgb()
        }
        window.setBackgroundDrawable(ColorDrawable(initialBgColor))
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !initialDark
            isAppearanceLightNavigationBars = !initialDark
        }

        setContent {
            val prefs by app.coreContainer.preferencesRepository.preferences
                .collectAsStateWithLifecycle(initialValue = app.initialPreferences)

            LaunchedEffect(prefs.highRefreshRate) {
                highRefreshRateEnabled = prefs.highRefreshRate
                this@MainActivity.applyHighRefreshRate(prefs.highRefreshRate)
            }

            CleanGoalTheme(
                themeMode = prefs.themeMode,
                dynamicColor = prefs.dynamicColor,
                colorPalette = prefs.colorPalette,
                oledPureBlack = prefs.oledPureBlack,
                feedCardStyle = prefs.feedCardStyle,
                listDensity = prefs.listDensity,
                fontScale = prefs.articleFontScale,
                dataSaverNoImages = prefs.dataSaverNoImages,
            ) {
                CleanGoalRootShell(
                    dataContainer = app.dataContainer,
                    primaryTeamLogoUrl = prefs.primaryTeamLogoUrl,
                    autoHideBottomBarOnScroll = prefs.autoHideBottomBarOnScroll,
                    autoHideTopBarOnScroll = prefs.autoHideTopBarOnScroll,
                    appIconStyle = prefs.appIconStyle,
                    dockBackdropStyle = prefs.dockBackdropStyle,
                    showNavBarLabels = prefs.showNavBarLabels,
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        applyHighRefreshRate(highRefreshRateEnabled)
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            convergePendingIconOnStop(applicationContext)
        }
    }
}

@Composable
private fun CleanGoalRootShell(
    dataContainer: DataContainer,
    primaryTeamLogoUrl: String?,
    autoHideBottomBarOnScroll: Boolean,
    autoHideTopBarOnScroll: Boolean,
    appIconStyle: AppIconStyle,
    dockBackdropStyle: DockBackdropStyle,
    showNavBarLabels: Boolean,
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val hazeState = remember { HazeState() }
    val scrollController = rememberFloatingNavBarScrollController()
    val tabReselectDispatcher = remember { TabReselectDispatcher() }

    LaunchedEffect(autoHideBottomBarOnScroll) {
        scrollController.autoHideEnabled = autoHideBottomBarOnScroll
    }

    val navBarInsetBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val floatingBottomPadding = navBarInsetBottom + if (showNavBarLabels) 92.dp else 82.dp
    val density = LocalDensity.current
    val maxDockOffsetPx = with(density) { (floatingBottomPadding + 20.dp).toPx() }

    val newsLabel = stringResource(R.string.nav_news)
    val matchesLabel = stringResource(R.string.nav_matches)
    val myTeamLabel = stringResource(R.string.nav_my_team)
    val dataLabel = stringResource(R.string.nav_data)
    val mineLabel = stringResource(R.string.nav_mine)

    val tabs = remember(newsLabel, matchesLabel, myTeamLabel, dataLabel, mineLabel, primaryTeamLogoUrl) {
        listOf(
            FloatingNavTab(
                route = Routes.News,
                label = newsLabel,
                selectedIcon = Icons.Filled.Newspaper,
                unselectedIcon = Icons.Outlined.Newspaper,
            ),
            FloatingNavTab(
                route = Routes.Matches,
                label = matchesLabel,
                selectedIcon = Icons.Filled.SportsSoccer,
                unselectedIcon = Icons.Outlined.SportsSoccer,
            ),
            FloatingNavTab(
                route = Routes.MyTeam,
                label = myTeamLabel,
                selectedIcon = Icons.Filled.Shield,
                unselectedIcon = Icons.Outlined.Shield,
                badgeImageUrl = primaryTeamLogoUrl,
            ),
            FloatingNavTab(
                route = Routes.DataHub,
                label = dataLabel,
                selectedIcon = Icons.Filled.BarChart,
                unselectedIcon = Icons.Outlined.BarChart,
            ),
            FloatingNavTab(
                route = Routes.Mine,
                label = mineLabel,
                selectedIcon = Icons.Filled.Person,
                unselectedIcon = Icons.Outlined.Person,
            ),
        )
    }

    val selectedTabIndex = topLevelTabIndex(currentDestination, tabs)
    var lastSelectedTabIndex by remember { mutableIntStateOf(0) }
    LaunchedEffect(selectedTabIndex) {
        if (selectedTabIndex >= 0) {
            lastSelectedTabIndex = selectedTabIndex
        }
    }
    LaunchedEffect(currentDestination?.route, selectedTabIndex) {
        scrollController.show()
    }

    val showBottomBar = selectedTabIndex >= 0
    val dockHideProgress = if (showBottomBar) scrollController.hideProgress else 1f
    val animatedSurfaceColor by animateColorAsState(
        targetValue = MaterialTheme.colorScheme.background,
        animationSpec = CleanGoalMotion.effectsEnter(durationMillis = 200),
        label = "root_surface_bg",
    )

    CompositionLocalProvider(
        LocalHazeState provides hazeState,
        LocalFloatingNavBarBottomPadding provides floatingBottomPadding,
        LocalFloatingNavBarScrollController provides scrollController,
        LocalAppIconStyle provides appIconStyle,
        LocalAutoHideTopBarOnScroll provides autoHideTopBarOnScroll,
        LocalCurrentDestination provides currentDestination,
        LocalOpenDataSourceConfig provides {
            navController.navigate(Routes.DataSourceConfig) {
                launchSingleTop = true
            }
        },
        LocalTabReselectDispatcher provides tabReselectDispatcher,
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = animatedSurfaceColor,
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Sibling backdrop source: keep hazeSource stable while observing nested scroll.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .nestedScroll(scrollController.nestedScrollConnection)
                        .hazeSource(state = hazeState),
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = Routes.News,
                        enterTransition = {
                            val from = topLevelTabIndex(initialState.destination, tabs)
                            val to = topLevelTabIndex(targetState.destination, tabs)
                            if (from >= 0 && to >= 0) {
                                CleanGoalMotion.topLevelTabEnter(direction = to - from)
                            } else {
                                CleanGoalMotion.detailPushEnter()
                            }
                        },
                        exitTransition = {
                            val from = topLevelTabIndex(initialState.destination, tabs)
                            val to = topLevelTabIndex(targetState.destination, tabs)
                            if (from >= 0 && to >= 0) {
                                CleanGoalMotion.topLevelTabExit(direction = to - from)
                            } else {
                                CleanGoalMotion.detailPushExit()
                            }
                        },
                        popEnterTransition = {
                            val from = topLevelTabIndex(initialState.destination, tabs)
                            val to = topLevelTabIndex(targetState.destination, tabs)
                            if (from >= 0 && to >= 0) {
                                CleanGoalMotion.topLevelTabEnter(direction = to - from)
                            } else {
                                CleanGoalMotion.detailPopEnter()
                            }
                        },
                        popExitTransition = {
                            val from = topLevelTabIndex(initialState.destination, tabs)
                            val to = topLevelTabIndex(targetState.destination, tabs)
                            if (from >= 0 && to >= 0) {
                                CleanGoalMotion.topLevelTabExit(direction = to - from)
                            } else {
                                CleanGoalMotion.detailPopExit()
                            }
                        },
                    ) {
                        newsFeatureGraph(
                            dataContainer = dataContainer,
                            navController = navController,
                        )
                        matchFeatureGraph(
                            dataContainer = dataContainer,
                            navController = navController,
                        )
                        settingsFeatureGraph(
                            dataContainer = dataContainer,
                            navController = navController,
                        )
                    }
                }

                // Unmount frosted dock once fully hidden to eliminate Haze blur GPU cost while scrolling.
                if (dockHideProgress < 0.995f) {
                    FrostedFloatingNavBar(
                        tabs = tabs,
                        selectedIndex = if (selectedTabIndex >= 0) selectedTabIndex else lastSelectedTabIndex,
                        onTabSelected = { index ->
                            scrollController.show()
                            val target = tabs[index].route
                            if (index != selectedTabIndex) {
                                navController.navigate(target) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            } else if (selectedTabIndex >= 0) {
                                tabReselectDispatcher.dispatch(target)
                            }
                        },
                        hazeState = hazeState,
                        dockBackdropStyle = dockBackdropStyle,
                        showLabels = showNavBarLabels,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .graphicsLayer {
                                translationY = dockHideProgress * maxDockOffsetPx
                                alpha = (1f - dockHideProgress * 1.15f).coerceIn(0f, 1f)
                                val scale = 1f - 0.08f * dockHideProgress
                                scaleX = scale
                                scaleY = scale
                            },
                    )
                }
            }
        }
    }
}

private fun topLevelTabIndex(
    destination: NavDestination?,
    tabs: List<FloatingNavTab>,
): Int = tabs.indexOfFirst { tab ->
    destination?.hasRoute(tab.route::class) == true
}
