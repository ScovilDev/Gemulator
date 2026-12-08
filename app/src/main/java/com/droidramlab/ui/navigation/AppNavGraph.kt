package com.droidramlab.ui.navigation

import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.droidramlab.DroidRamLabApp
import androidx.compose.ui.platform.LocalContext
import com.droidramlab.ui.screens.CapabilitiesScreen
import com.droidramlab.ui.screens.ConsoleScreen
import com.droidramlab.ui.screens.CreateInstanceScreen
import com.droidramlab.ui.screens.DashboardScreen
import com.droidramlab.ui.screens.FileManagerScreen
import com.droidramlab.ui.screens.ImportImageScreen
import com.droidramlab.ui.screens.InstanceDetailScreen
import com.droidramlab.ui.screens.SettingsScreen
import com.droidramlab.ui.viewmodel.AppViewModelFactory

/**
 * Навигация (см. README §6):
 * Dashboard → CreateWizard / InstanceDetail(Boot, Files, Console, Snapshots)
 *          → ImportImage / Capabilities / Settings
 */
object Routes {
    const val DASHBOARD = "dashboard"
    const val CREATE = "create"
    const val IMPORT = "import"
    const val CAPABILITIES = "capabilities"
    const val SETTINGS = "settings"
    const val DETAIL = "instance/{id}"
    const val FILES = "files/{id}"
    const val CONSOLE = "console/{id}"
    fun detail(id: String) = "instance/$id"
    fun files(id: String) = "files/$id"
    fun console(id: String) = "console/$id"
}

@Composable
fun AppNavGraph() {
    val nav = rememberNavController()
    val app = LocalContext.current.applicationContext as DroidRamLabApp
    val factory = AppViewModelFactory(app)

    NavHost(navController = nav, startDestination = Routes.DASHBOARD) {
        composable(Routes.DASHBOARD) {
            DashboardScreen(
                vm = viewModel(factory = factory),
                onCreate = { nav.navigate(Routes.CREATE) },
                onImport = { nav.navigate(Routes.IMPORT) },
                onCapabilities = { nav.navigate(Routes.CAPABILITIES) },
                onSettings = { nav.navigate(Routes.SETTINGS) },
                onOpen = { nav.navigate(Routes.detail(it)) },
            )
        }
        composable(Routes.CREATE) {
            CreateInstanceScreen(
                vm = viewModel(factory = factory),
                onDone = { id -> nav.navigate(Routes.detail(id)) { popUpTo(Routes.DASHBOARD) } },
                onBack = { nav.popBackStack() },
            )
        }
        composable(Routes.IMPORT) {
            ImportImageScreen(
                vm = viewModel(factory = factory),
                onBack = { nav.popBackStack() },
            )
        }
        composable(Routes.CAPABILITIES) {
            CapabilitiesScreen(onBack = { nav.popBackStack() })
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(onBack = { nav.popBackStack() })
        }
        composable(
            Routes.DETAIL,
            arguments = listOf(navArgument("id") { type = NavType.StringType }),
        ) { entry ->
            InstanceDetailScreen(
                vm = viewModel(factory = factory),
                instanceId = entry.arguments?.getString("id") ?: "",
                onFiles = { nav.navigate(Routes.files(it)) },
                onConsole = { nav.navigate(Routes.console(it)) },
                onBack = { nav.popBackStack() },
            )
        }
        composable(
            Routes.FILES,
            arguments = listOf(navArgument("id") { type = NavType.StringType }),
        ) { entry ->
            FileManagerScreen(
                instanceId = entry.arguments?.getString("id") ?: "",
                onBack = { nav.popBackStack() },
            )
        }
        composable(
            Routes.CONSOLE,
            arguments = listOf(navArgument("id") { type = NavType.StringType }),
        ) { entry ->
            ConsoleScreen(
                instanceId = entry.arguments?.getString("id") ?: "",
                onBack = { nav.popBackStack() },
            )
        }
    }
}
