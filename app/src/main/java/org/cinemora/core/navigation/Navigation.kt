package org.cinemora.core.navigation
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.*
import androidx.navigation.NavType
import androidx.navigation.navArgument
import org.cinemora.feature.movies.*
import org.cinemora.feature.player.PlayerScreen
import org.cinemora.feature.series.*
import org.cinemora.feature.settings.SettingsScreen
import org.cinemora.feature.home.HomeScreen
import org.cinemora.feature.detail.DetailScreen
import org.cinemora.feature.lists.MyListScreen
import org.cinemora.core.database.MediaItemEntity
import org.cinemora.core.database.MediaType

enum class Tab(val route: String, val label: String, val icon: ImageVector) {
    Home("home", "Home", Icons.Filled.Home),
    Movies("movies", "Movies", Icons.Filled.Movie),
    Series("series", "Series", Icons.Filled.Tv),
    MyList("mylist", "My List", Icons.Filled.Bookmarks),
    Settings("settings", "Settings", Icons.Filled.Settings)
}

@Composable
fun CinemoraNavHost() {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val inPlayer = entry?.destination?.route?.startsWith("player") == true
    val openItem: (MediaItemEntity) -> Unit = { nav.navigate("detail/${it.id}") }
    Scaffold(bottomBar = {
        if (!inPlayer) NavigationBar {
            Tab.entries.forEach { t ->
                NavigationBarItem(
                    selected = entry?.destination?.hierarchy?.any { it.route == t.route } == true,
                    onClick = {
                        nav.navigate(t.route) {
                            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true; restoreState = true
                        }
                    },
                    icon = { Icon(t.icon, t.label) }, label = { Text(t.label) }
                )
            }
        }
    }) { pad ->
        NavHost(nav, Tab.Home.route, Modifier.padding(pad).consumeWindowInsets(pad)) {
            composable(Tab.Home.route) { HomeScreen(onOpen = openItem) }
            composable(Tab.MyList.route) { MyListScreen(onOpen = openItem) }
            composable(Tab.Settings.route) { SettingsScreen() }
            composable(Tab.Series.route) { SeriesScreen(onOpen = { nav.navigate(if (it == 0L) "series/edit/0" else "detail/$it") }) }
            composable("series/edit/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) {
                SeriesEditScreen(onDone = { nav.popBackStack() }, onPlay = { nav.navigate("player/$it") })
            }
            composable(Tab.Movies.route) { MoviesScreen(onOpen = { nav.navigate(if (it == 0L) "movie/edit/0" else "detail/$it") }) }
            composable("movie/edit/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) {
                MovieEditScreen(onDone = { nav.popBackStack() }, onPlay = { nav.navigate("player/$it") })
            }
            composable("detail/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) {
                DetailScreen(
                    onBack = { nav.popBackStack() },
                    onEdit = { nav.navigate(if (it.type == MediaType.MOVIE) "movie/edit/${it.id}" else "series/edit/${it.id}") },
                    onPlay = { nav.navigate("player/$it") }
                )
            }
            composable("player/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) {
                PlayerScreen(
                    onBack = { nav.popBackStack() },
                    onNext = { nav.navigate("player/$it") { popUpTo("player/{id}") { inclusive = true } } }
                )
            }
        }
    }
}

@Composable
private fun Placeholder(title: String) =
    Box(Modifier.fillMaxSize(), Alignment.Center) { Text(title, style = MaterialTheme.typography.headlineMedium) }
