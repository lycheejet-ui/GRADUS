package com.gradus.app.presentation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.gradus.app.GradusApplication
import com.gradus.app.ai.CoachTask
import com.gradus.app.ai.AiCoachScreen
import com.gradus.app.data.WorkoutRepository
import com.gradus.app.ui.theme.GradusTokens

private data class Tab(val route: String, val label: String, val icon: ImageVector)
private val tabs = listOf(
    Tab("home", "训练", Icons.Default.FitnessCenter),
    Tab("ranks", "等级", Icons.Default.EmojiEvents),
    Tab("coach", "教练", Icons.Default.AutoAwesome),
    Tab("insights", "洞察", Icons.Default.Insights),
    Tab("profile", "我的", Icons.Default.Person),
)

@Composable
fun GradusApp(repository: WorkoutRepository, startDestination: String = "home") {
    val context = LocalContext.current.applicationContext as GradusApplication
    val factory = remember(context) { GradusViewModelFactory(context) }
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val current = entry?.destination?.route ?: "home"
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            if (tabs.any { current == it.route || current.startsWith("${it.route}?") }) NavigationBar(containerColor = GradusTokens.navBackground) {
                tabs.forEach { tab ->
                    NavigationBarItem(
                        selected = current == tab.route || current.startsWith("${tab.route}?"),
                        onClick = { nav.navigate(tab.route) {
                            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        } },
                        icon = { Icon(tab.icon, contentDescription = null) },
                        label = { Text(tab.label) },
                    )
                }
            }
        },
    ) { padding ->
        NavHost(navController = nav, startDestination = startDestination, modifier = Modifier.fillMaxSize().padding(padding)) {
            composable("home") {
                HomeContent(viewModel(factory = factory),
                    onWorkout = { nav.navigate("workout") },
                    onLibrary = { nav.navigate("library/browse") },
                    onTemplates = { nav.navigate("templates") },
                    onHistory = { nav.navigate("history") })
            }
            composable("workout") {
                WorkoutContent(viewModel(factory = factory), onBack = { nav.popBackStack() },
                    onAddExercise = { nav.navigate("library/picker") },
                    onFinished = { nav.navigate("home") { popUpTo("home"); launchSingleTop = true } })
            }
            composable("library/{mode}", arguments = listOf(navArgument("mode") { type = NavType.StringType })) { backStack ->
                LibraryContent(viewModel(factory = factory), pickerMode = backStack.arguments?.getString("mode") == "picker",
                    onBack = { nav.popBackStack() }, onAdded = { nav.popBackStack() })
            }
            composable("templates") {
                TemplatesContent(viewModel(factory = factory), onBack = { nav.popBackStack() },
                    onCreate = { nav.navigate("template-create") }, onStarted = { nav.navigate("workout") },
                    onReorder = { id -> nav.navigate("template-order/${android.net.Uri.encode(id)}") })
            }
            composable("template-create") {
                TemplateEditorContent(viewModel(factory = factory), viewModel(factory = factory),
                    onBack = { nav.popBackStack() }, onSaved = { nav.popBackStack() })
            }
            composable("template-order/{templateId}", arguments = listOf(navArgument("templateId") { type = NavType.StringType })) { backStack ->
                TemplateOrderContent(viewModel(factory = factory), templateId = requireNotNull(backStack.arguments?.getString("templateId")),
                    onBack = { nav.popBackStack() }, onSaved = { nav.popBackStack() })
            }
            composable("history") { HistoryContent(viewModel(factory = factory), onBack = { nav.popBackStack() }) }
            composable("ranks") { RanksContent(viewModel(factory = factory), viewModel(factory = factory)) }
            composable(
                "coach?task={task}",
                arguments = listOf(navArgument("task") { type = NavType.StringType; defaultValue = CoachTask.CHAT.name }),
            ) { backStack ->
                val initialTask = CoachTask.entries.firstOrNull { it.name == backStack.arguments?.getString("task") } ?: CoachTask.CHAT
                AiCoachScreen(repository, initialTask = initialTask)
            }
            composable("insights") {
                InsightsContent(viewModel(factory = factory), onCoachTask = { task -> nav.navigate("coach?task=${task.name}") })
            }
            composable("profile") { ProfileContent(viewModel(factory = factory), viewModel(factory = factory)) }
        }
    }
}
