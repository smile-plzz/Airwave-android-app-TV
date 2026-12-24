package io.github.smileplzz.airwave

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import androidx.tv.material3.Icon
import io.github.smileplzz.airwave.core.ui.AirwaveColors
import io.github.smileplzz.airwave.core.ui.FocusSurface
import io.github.smileplzz.airwave.core.ui.Label
import io.github.smileplzz.airwave.core.ui.LocalRailFocus
import io.github.smileplzz.airwave.core.ui.SafeArea
import io.github.smileplzz.airwave.domain.model.Channel
import io.github.smileplzz.airwave.domain.model.Facet
import io.github.smileplzz.airwave.feature.browse.BrowseScreen
import io.github.smileplzz.airwave.feature.categories.DiscoverScreen
import io.github.smileplzz.airwave.feature.favourites.FavouritesScreen
import io.github.smileplzz.airwave.feature.home.FacetKind
import io.github.smileplzz.airwave.feature.home.HomeScreen
import io.github.smileplzz.airwave.feature.player.PlayerScreen
import io.github.smileplzz.airwave.feature.search.SearchScreen
import io.github.smileplzz.airwave.feature.settings.SettingsScreen
import kotlinx.serialization.Serializable

@Serializable data object HomeRoute
@Serializable data class DiscoverRoute(val kind: FacetKind = FacetKind.CATEGORY)
@Serializable data class BrowseRoute(val category: String? = null, val country: String? = null, val language: String? = null)
@Serializable data object FavouritesRoute
@Serializable data object SearchRoute
@Serializable data object SettingsRoute
@Serializable data class PlayerRoute(val channelId: String)

private enum class Section(val label: String, val icon: ImageVector, val route: Any) {
    HOME("Home", Icons.Rounded.Home, HomeRoute),
    LIVE("Live TV", Icons.Rounded.LiveTv, BrowseRoute()),
    CATEGORIES("Categories", Icons.Rounded.Category, DiscoverRoute()),
    FAVOURITES("Favourites", Icons.Rounded.Favorite, FavouritesRoute),
    SEARCH("Search", Icons.Rounded.Search, SearchRoute),
    SETTINGS("Settings", Icons.Rounded.Settings, SettingsRoute),
}

private fun NavDestination.section(): Section = when {
    hasRoute<BrowseRoute>() -> Section.LIVE
    hasRoute<DiscoverRoute>() -> Section.CATEGORIES
    hasRoute<FavouritesRoute>() -> Section.FAVOURITES
    hasRoute<SearchRoute>() -> Section.SEARCH
    hasRoute<SettingsRoute>() -> Section.SETTINGS
    else -> Section.HOME
}

private fun browse(kind: FacetKind, facet: Facet) = when (kind) {
    FacetKind.CATEGORY -> BrowseRoute(category = facet.key)
    FacetKind.COUNTRY -> BrowseRoute(country = facet.key)
    FacetKind.LANGUAGE -> BrowseRoute(language = facet.key)
}

@Composable
fun AirwaveRoot(viewModel: MainViewModel) {
    val launch by viewModel.launch.collectAsStateWithLifecycle()
    val navigation = rememberNavController()
    val entry by navigation.currentBackStackEntryAsState()
    val railFocus = remember { FocusRequester() }

    var resumed by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(launch) {
        val resume = launch ?: return@LaunchedEffect
        if (!resumed) resume.resumeChannelId?.let { navigation.navigate(PlayerRoute(it)) }
        resumed = true
    }

    CompositionLocalProvider(LocalRailFocus provides railFocus) {
        Box(Modifier.fillMaxSize().background(AirwaveColors.Background)) {
            Screens(navigation)
            val destination = entry?.destination
            if (destination != null && !destination.hasRoute<PlayerRoute>()) {
                Rail(destination.section(), railFocus) { navigation.open(it) }
            }
        }
    }
}

/** Top-level sections sit directly on Home, so Back always goes Home and then exits. */
private fun NavHostController.open(section: Section) {
    if (section == Section.HOME) {
        popBackStack(HomeRoute, inclusive = false)
        return
    }
    navigate(section.route) {
        popUpTo(graph.findStartDestination().id)
        launchSingleTop = true
    }
}

@Composable
private fun Screens(navigation: NavHostController) {
    val play: (Channel) -> Unit = {
        navigation.navigate(PlayerRoute(it.id)) { launchSingleTop = true }
    }
    NavHost(
        navigation,
        startDestination = HomeRoute,
        enterTransition = { fadeIn(tween(160)) },
        exitTransition = { fadeOut(tween(120)) },
    ) {
        composable<HomeRoute> {
            HomeScreen(
                onPlay = play,
                onOpenFacet = { kind, facet -> navigation.navigate(browse(kind, facet)) },
                onOpenAll = { navigation.navigate(DiscoverRoute(it)) },
            )
        }
        composable<DiscoverRoute> { entry ->
            var kind by rememberSaveable { mutableStateOf(entry.toRoute<DiscoverRoute>().kind) }
            DiscoverScreen(kind, { kind = it }, { navigation.navigate(browse(kind, it)) })
        }
        composable<BrowseRoute> { BrowseScreen(play) }
        composable<FavouritesRoute> { FavouritesScreen(play) }
        composable<SearchRoute> { SearchScreen(play) }
        composable<SettingsRoute> { SettingsScreen() }
        composable<PlayerRoute> { PlayerScreen(onExit = { navigation.popBackStack() }) }
    }
}

/** Icons at rest; labels appear when the rail has focus. */
@Composable
private fun Rail(current: Section, currentFocus: FocusRequester, onOpen: (Section) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val width by animateDpAsState(if (expanded) 216.dp else SafeArea.RailWidth, tween(160), label = "rail")
    val focusManager = LocalFocusManager.current

    Column(
        Modifier
            .fillMaxHeight()
            .width(width)
            .background(if (expanded) AirwaveColors.Surface else AirwaveColors.Background)
            .onFocusChanged { expanded = it.hasFocus }
            // Entering the rail always lands on the section being viewed.
            .focusProperties { onEnter = { currentFocus.requestFocus() } }
            .focusGroup()
            .padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
    ) {
        for (section in Section.entries) {
            val selected = section == current
            FocusSurface(
                onClick = { if (selected) focusManager.moveFocus(FocusDirection.Right) else onOpen(section) },
                selected = selected,
                container = Color.Transparent,
                focusedScale = 1f,
                modifier = Modifier.fillMaxWidth().then(if (selected) Modifier.focusRequester(currentFocus) else Modifier),
            ) {
                Row(
                    Modifier.height(48.dp).padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Icon(section.icon, section.label, Modifier.size(24.dp))
                    if (expanded) Label(section.label)
                }
            }
        }
    }
}
