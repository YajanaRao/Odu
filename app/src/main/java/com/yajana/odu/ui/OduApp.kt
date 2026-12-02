package com.yajana.odu.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.yajana.odu.ui.home.AppViewModel
import com.yajana.odu.ui.home.HomeScreen
import com.yajana.odu.ui.reader.ReaderScreen
import com.yajana.odu.ui.theme.OduTheme
import com.yajana.odu.ui.update.UpdateHost
import com.yajana.odu.ui.update.UpdateViewModel

@Composable
fun OduApp(
    appViewModel: AppViewModel = viewModel(),
    updates: UpdateViewModel = viewModel(),
) {
    val theme by appViewModel.theme.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    LaunchedEffect(appViewModel) {
        appViewModel.opened.collect { id ->
            val current = navController.currentDestination?.route.orEmpty()
            if (current.startsWith("reader")) navController.popBackStack()
            navController.navigate("reader/$id")
        }
    }
    OduTheme(theme) {
        NavHost(navController = navController, startDestination = "home") {
            composable("home") {
                HomeScreen(
                    viewModel = appViewModel,
                    onOpen = { id -> navController.navigate("reader/$id") },
                    onCheckForUpdates = updates::checkNow,
                )
            }
            composable(
                route = "reader/{documentId}",
                arguments = listOf(navArgument("documentId") { type = NavType.StringType }),
            ) { entry ->
                ReaderScreen(
                    documentId = entry.arguments?.getString("documentId").orEmpty(),
                    onBack = { navController.popBackStack() },
                )
            }
        }
        UpdateHost(updates)
    }
}
