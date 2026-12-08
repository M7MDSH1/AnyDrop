package com.anydrop.app.ui.navigation

import android.app.Activity
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.navigation.NavBackStackEntry
import android.content.pm.ActivityInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.navArgument
import com.anydrop.app.sharedUrlFlow
import com.anydrop.app.ui.audio.AudioScreen
import com.anydrop.app.ui.browser.BrowserScreen
import com.anydrop.app.ui.browser.BrowserTabs
import com.anydrop.app.ui.edit.EditVideoScreen
import com.anydrop.app.ui.library.LibraryScreen
import com.anydrop.app.ui.player.PlayerScreen
import com.anydrop.app.ui.settings.CookieImportScreen
import com.anydrop.app.ui.settings.SettingsScreen
import com.anydrop.app.ui.statuses.StatusesScreen
import com.anydrop.app.ui.tape_deck.TapeDeckScreen
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

object Routes {
    const val TAPE_DECK = "tape_deck"
    const val BROWSER = "browser"
    const val LIBRARY = "library"
    const val AUDIO = "audio"
    /** [nowPlaying]: opened from the music notification (see [PlayerScreen]'s fromNotification). */
    const val PLAYER = "player/{mediaId}?nowPlaying={nowPlaying}"
    const val SETTINGS = "settings"
    /** [compress]: open as "Compress" instead of the editor. */
    const val EDIT = "edit/{mediaId}?compress={compress}"
    const val STATUSES = "statuses"
    const val COOKIE_IMPORT = "cookie_import"
}

@Composable
fun AnyDropNavGraph(
    navController: NavHostController,
    modifier: androidx.compose.ui.Modifier = androidx.compose.ui.Modifier,
    scrollToTopFlow: Flow<String> = emptyFlow(),
    startDestination: String = Routes.TAPE_DECK,
    browserTabs: BrowserTabs? = null
) {
    // The player's rotate button locks the screen's orientation; leaving the player
    // (Back included) hands rotation back to the phone.
    val activity = LocalContext.current as? Activity
    val backStackEntry by navController.currentBackStackEntryAsState()
    val route = backStackEntry?.destination?.route
    LaunchedEffect(route) {
        if (route != null && route != Routes.PLAYER) {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    // A video's picture can't fade with the screen: it stayed on as a box over the screen fading
    // in or out. To, from and between videos the screen changes at once; elsewhere it fades.
    fun AnimatedContentTransitionScope<NavBackStackEntry>.atOnce() =
        initialState.destination.route == Routes.PLAYER || targetState.destination.route == Routes.PLAYER
    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier,
        enterTransition = { if (atOnce()) EnterTransition.None else fadeIn(tween(250)) },
        exitTransition = { if (atOnce()) ExitTransition.None else fadeOut(tween(250)) }
    ) {
        composable(Routes.TAPE_DECK) {
            TapeDeckScreen(onOpenStatuses = { navController.navigate(Routes.STATUSES) })
        }

        composable(Routes.BROWSER) {
            if (browserTabs != null) {
                BrowserScreen(
                    tabs = browserTabs,
                    // "Analyze this page": hand the URL to the deck the same way a share does.
                    onAnalyze = { url ->
                        sharedUrlFlow.value = url
                        navController.navigate(Routes.TAPE_DECK) {
                            popUpTo(navController.graph.startDestinationId) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                )
            }
        }

        composable(Routes.LIBRARY) {
            LibraryScreen(
                onPlayMedia = { mediaItem ->
                    navController.navigate("player/${mediaItem.id}")
                },
                onEditVideo = { mediaItem, compress ->
                    navController.navigate("edit/${android.net.Uri.encode(mediaItem.id)}?compress=$compress")
                },
                scrollToTopFlow = scrollToTopFlow
            )
        }

        composable(
            route = Routes.EDIT,
            arguments = listOf(
                navArgument("mediaId") { type = NavType.StringType },
                navArgument("compress") { type = NavType.BoolType; defaultValue = false }
            )
        ) {
            // Only while the editor is still open: "Saved" can land just as the user goes back.
            EditVideoScreen(onBack = { navController.popBackStack(Routes.EDIT, inclusive = true) })
        }

        composable(Routes.STATUSES) {
            StatusesScreen(onBack = { navController.popBackStack(Routes.STATUSES, inclusive = true) })
        }

        composable(Routes.AUDIO) {
            AudioScreen(
                onPlayMedia = { mediaItem ->
                    navController.navigate("player/${mediaItem.id}")
                },
                scrollToTopFlow = scrollToTopFlow
            )
        }

        composable(
            route = Routes.PLAYER,
            arguments = listOf(
                navArgument("mediaId") { type = NavType.StringType },
                navArgument("nowPlaying") { type = NavType.BoolType; defaultValue = false }
            )
        ) { entry ->
            PlayerScreen(
                fromNotification = entry.arguments?.getBoolean("nowPlaying") == true,
                onNavigateToMedia = { targetId ->
                    navController.navigate("player/$targetId") {
                        popUpTo(Routes.PLAYER) { inclusive = true }
                    }
                },
                onExit = { navController.popBackStack() }
            )
        }

        composable(Routes.SETTINGS) {
            SettingsScreen(
                onCookieImport = { navController.navigate(Routes.COOKIE_IMPORT) }
            )
        }

        composable(Routes.COOKIE_IMPORT) {
            CookieImportScreen(
                onBack = { navController.popBackStack() }
            )
        }
    }
}
