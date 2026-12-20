package com.finwise.app.navigation

import androidx.annotation.StringRes
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import com.finwise.app.R
import com.finwise.app.presentation.screens.*

object Routes {
    const val HOME = "home"; const val TXS = "transactions"; const val BUDGET = "budget"; const val GOALS = "goals"; const val MORE = "more"
    const val TX_EDIT = "tx_edit?id={id}&type={type}"
    const val ASSISTANT = "assistant"; const val EDUCATION = "education"; const val LESSON = "lesson/{index}"
    const val STATS = "stats"; const val RECURRING = "recurring"; const val SETTINGS = "settings"; const val CATEGORIES = "categories"
    fun txEdit(id: Long = 0, type: String = "EXPENSE") = "tx_edit?id=$id&type=$type"
    fun lesson(i: Int) = "lesson/$i"
}

private data class Tab(val route: String, @StringRes val label: Int, val icon: ImageVector)
private val tabs = listOf(
    Tab(Routes.HOME, R.string.nav_home, Icons.Filled.Home),
    Tab(Routes.TXS, R.string.nav_transactions, Icons.Filled.SwapVert),
    Tab(Routes.BUDGET, R.string.nav_budget, Icons.Filled.PieChart),
    Tab(Routes.GOALS, R.string.nav_goals, Icons.Filled.Savings),
    Tab(Routes.MORE, R.string.nav_more, Icons.Filled.GridView),
)

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun FinWiseNavHost(nav: NavHostController = rememberNavController()) {
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    Scaffold(bottomBar = {
        if (tabs.any { it.route == route }) NavigationBar {
            tabs.forEach { t ->
                NavigationBarItem(selected = route == t.route, onClick = {
                    nav.navigate(t.route) { popUpTo(nav.graph.findStartDestination().id) { saveState = true }; launchSingleTop = true; restoreState = true }
                }, icon = { Icon(t.icon, null) }, label = { Text(stringResource(t.label)) })
            }
        }
    }) { pad ->
        NavHost(nav, Routes.HOME, Modifier.padding(bottom = pad.calculateBottomPadding()).consumeWindowInsets(pad),
            enterTransition = { fadeIn() }, exitTransition = { fadeOut() }) {
            composable(Routes.HOME) { DashboardScreen(nav) }
            composable(Routes.TXS) { TransactionsScreen(nav) }
            composable(Routes.BUDGET) { BudgetScreen() }
            composable(Routes.GOALS) { GoalsScreen() }
            composable(Routes.MORE) { MoreScreen(nav) }
            composable(Routes.TX_EDIT, arguments = listOf(
                navArgument("id") { type = NavType.LongType; defaultValue = 0L },
                navArgument("type") { type = NavType.StringType; defaultValue = "EXPENSE" })) { e ->
                TransactionEditScreen(nav, e.arguments?.getLong("id") ?: 0L, e.arguments?.getString("type") ?: "EXPENSE")
            }
            composable(Routes.ASSISTANT) { AssistantScreen(nav) }
            composable(Routes.EDUCATION) { EducationScreen(nav) }
            composable(Routes.LESSON, arguments = listOf(navArgument("index") { type = NavType.IntType })) { e ->
                LessonScreen(nav, e.arguments?.getInt("index") ?: 0)
            }
            composable(Routes.STATS) { StatsScreen(nav) }
            composable(Routes.RECURRING) { RecurringScreen(nav) }
            composable(Routes.SETTINGS) { SettingsScreen(nav) }
            composable(Routes.CATEGORIES) { CategoriesScreen(nav) }
        }
    }
}
