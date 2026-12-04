package com.expensetracker.app.ui.navigation

import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.ListAlt
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.expensetracker.app.ExpenseTrackerApp
import com.expensetracker.app.ui.addedit.AddEditScreen
import com.expensetracker.app.ui.addedit.AddEditViewModel
import com.expensetracker.app.ui.assistant.AssistantScreen
import com.expensetracker.app.ui.categories.CategoriesScreen
import com.expensetracker.app.ui.categories.CategoriesViewModel
import com.expensetracker.app.ui.dashboard.DashboardScreen
import com.expensetracker.app.ui.dashboard.DashboardViewModel
import com.expensetracker.app.ui.insights.InsightsScreen
import com.expensetracker.app.ui.insights.InsightsViewModel
import com.expensetracker.app.ui.settings.SettingsScreen
import com.expensetracker.app.ui.settings.SettingsViewModel
import com.expensetracker.app.ui.transactions.TransactionsScreen
import com.expensetracker.app.ui.transactions.TransactionsViewModel

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("dashboard", "Home", Icons.Rounded.Home),
    Tab("transactions", "List", Icons.Rounded.ListAlt),
    Tab("insights", "Insights", Icons.Rounded.Insights),
    Tab("settings", "Settings", Icons.Rounded.Settings)
)

@Composable
fun AppNav(app: ExpenseTrackerApp) {
    val navController = rememberNavController()
    val factory = app.viewModelFactory
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route.orEmpty()
    val showBottomBar = tabs.any { currentRoute == it.route }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    val destination = backStack?.destination
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = destination?.hierarchy?.any { it.route == tab.route } == true,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = "dashboard",
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
        ) {
            composable("dashboard") {
                DashboardScreen(
                    viewModel = viewModel(factory = factory),
                    onAddExpense = { navController.navigate("add_expense/0") },
                    onSeeAll = { navController.navigate("transactions") },
                    onOpenExpense = { id -> navController.navigate("add_expense/$id") },
                    onOpenCategories = { navController.navigate("categories") }
                )
            }
            composable("transactions") {
                TransactionsScreen(
                    viewModel = viewModel(factory = factory),
                    onAddExpense = { navController.navigate("add_expense/0") },
                    onOpenExpense = { id -> navController.navigate("add_expense/$id") }
                )
            }
            composable("insights") {
                InsightsScreen(
                    viewModel = viewModel(factory = factory),
                    onOpenAssistant = { navController.navigate("assistant") }
                )
            }
            composable("assistant") {
                AssistantScreen(
                    viewModel = viewModel(factory = factory),
                    onBack = { navController.popBackStack() }
                )
            }
            composable("settings") {
                SettingsScreen(
                    viewModel = viewModel(factory = factory),
                    onOpenCategories = { navController.navigate("categories") }
                )
            }
            composable("categories") {
                CategoriesScreen(
                    viewModel = viewModel(factory = factory),
                    onBack = { navController.popBackStack() }
                )
            }
            composable(
                route = "add_expense/{expenseId}",
                arguments = listOf(navArgument("expenseId") { type = NavType.LongType })
            ) { entry ->
                val id = entry.arguments?.getLong("expenseId") ?: 0L
                AddEditScreen(
                    expenseId = id,
                    viewModel = viewModel(factory = factory),
                    onDone = { navController.popBackStack() }
                )
            }
        }
    }
}
