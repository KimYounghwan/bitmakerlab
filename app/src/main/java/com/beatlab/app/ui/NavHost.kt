package com.beatlab.app.ui

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.beatlab.app.learn.LearnViewModel
import com.beatlab.app.studio.StudioViewModel
import com.beatlab.app.ui.screens.ClearScreen
import com.beatlab.app.ui.screens.HomeScreen
import com.beatlab.app.ui.screens.LearnScreen
import com.beatlab.app.ui.screens.MissionScreen
import com.beatlab.app.ui.screens.MyBeatsScreen
import com.beatlab.app.ui.screens.SoundsScreen
import com.beatlab.app.ui.screens.StudioScreen

object Routes {
    const val HOME = "home"
    const val STUDIO = "studio?tab={tab}&guide={guide}"
    const val LEARN = "learn"
    const val SOUNDS = "sounds"
    const val MY_BEATS = "mybeats"
    const val MISSION = "mission/{id}"
    const val CLEAR = "clear"

    fun studio(tab: Int = 0, guide: String = "") = "studio?tab=$tab&guide=$guide"
    fun mission(id: String) = "mission/$id"
}

/** Main bottom navigation items: home, studio, learn, sounds, my beats. */
fun NavHostController.goMain(index: Int) {
    val route = when (index) {
        0 -> Routes.HOME
        1 -> Routes.studio(0)
        2 -> Routes.LEARN
        3 -> Routes.SOUNDS
        else -> Routes.MY_BEATS
    }
    navigate(route) {
        popUpTo(Routes.HOME) { inclusive = index == 0 }
        launchSingleTop = true
    }
}

@Composable
fun BeatlabNavHost() {
    val nav = rememberNavController()
    // Activity-scoped view models so the studio and learning state survive navigation.
    val activity = LocalContext.current as ComponentActivity
    val studio: StudioViewModel = viewModel(activity)
    val learn: LearnViewModel = viewModel(activity)

    NavHost(navController = nav, startDestination = Routes.HOME) {
        composable(Routes.HOME) { HomeScreen(nav, studio, learn) }
        composable(
            Routes.STUDIO,
            arguments = listOf(
                navArgument("tab") { type = NavType.IntType; defaultValue = 0 },
                navArgument("guide") { type = NavType.StringType; defaultValue = "" },
            ),
        ) { entry ->
            StudioScreen(nav, studio, learn, entry.arguments?.getInt("tab") ?: 0, entry.arguments?.getString("guide"))
        }
        composable(Routes.LEARN) { LearnScreen(nav, learn) }
        composable(Routes.SOUNDS) { SoundsScreen(nav, studio) }
        composable(Routes.MY_BEATS) { MyBeatsScreen(nav, studio) }
        composable(Routes.MISSION, arguments = listOf(navArgument("id") { type = NavType.StringType })) { entry ->
            MissionScreen(nav, learn, studio, entry.arguments?.getString("id").orEmpty())
        }
        composable(Routes.CLEAR) { ClearScreen(nav, learn, studio) }
    }
}
