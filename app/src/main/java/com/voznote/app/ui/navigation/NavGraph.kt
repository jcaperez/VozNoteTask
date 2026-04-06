package com.voznote.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.voznote.app.ui.screen.calendar.CalendarScreen
import com.voznote.app.ui.screen.categories.CategoryAdminScreen
import com.voznote.app.ui.screen.detail.DetailScreen
import com.voznote.app.ui.screen.home.HomeScreen
import com.voznote.app.ui.screen.map.MapScreen
import com.voznote.app.ui.screen.settings.SettingsScreen
import com.voznote.app.ui.screen.tasks.TasksScreen
import com.voznote.app.ui.screen.upcoming.UpcomingScreen

object Routes {
    const val HOME = "home"
    const val DETAIL = "detail/{recordingId}"
    const val TASKS = "tasks"
    const val SETTINGS = "settings"
    const val CATEGORIES = "categories"
    const val UPCOMING = "upcoming"
    const val CALENDAR = "calendar"
    const val MAP = "map"

    fun detail(recordingId: Long) = "detail/$recordingId"
}

@Composable
fun VozNoteNavGraph(navController: NavHostController) {
    NavHost(
        navController = navController,
        startDestination = Routes.HOME
    ) {
        composable(Routes.HOME) {
            HomeScreen(
                onRecordingClick = { id -> navController.navigate(Routes.detail(id)) },
                onTasksClick = { navController.navigate(Routes.TASKS) },
                onSettingsClick = { navController.navigate(Routes.SETTINGS) },
                onMapClick = { navController.navigate(Routes.MAP) }
            )
        }

        composable(
            route = Routes.DETAIL,
            arguments = listOf(navArgument("recordingId") { type = NavType.LongType })
        ) {
            DetailScreen(
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.TASKS) {
            TasksScreen(
                onBack = { navController.popBackStack() },
                onUpcomingClick = { navController.navigate(Routes.UPCOMING) },
                onCalendarClick = { navController.navigate(Routes.CALENDAR) }
            )
        }

        composable(Routes.SETTINGS) {
            SettingsScreen(
                onBack = { navController.popBackStack() },
                onCategoriesClick = { navController.navigate(Routes.CATEGORIES) }
            )
        }

        composable(Routes.CATEGORIES) {
            CategoryAdminScreen(onBack = { navController.popBackStack() })
        }

        composable(Routes.UPCOMING) {
            UpcomingScreen(
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.CALENDAR) {
            CalendarScreen(
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.MAP) {
            MapScreen(onBack = { navController.popBackStack() })
        }
    }
}
