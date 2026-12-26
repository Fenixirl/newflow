package com.aiworkflowstudio.ui.navigation

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.aiworkflowstudio.ui.MainViewModel
import com.aiworkflowstudio.ui.StudioUiState
import com.aiworkflowstudio.ui.aistudio.AiStudioScreen
import com.aiworkflowstudio.ui.auth.AuthScreen
import com.aiworkflowstudio.ui.components.FeedbackBanner
import com.aiworkflowstudio.ui.history.HistoryScreen
import com.aiworkflowstudio.ui.home.HomeScreen
import com.aiworkflowstudio.ui.settings.SettingsScreen
import com.aiworkflowstudio.ui.templates.TemplatesScreen
import com.aiworkflowstudio.ui.workflows.WorkflowsScreen
import androidx.compose.foundation.layout.fillMaxWidth

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudioRoot(
    state: StudioUiState,
    viewModel: MainViewModel,
) {
    if (!state.isAuthenticated) {
        AuthScreen(
            state = state,
            onSaveServerUrl = viewModel::saveBackendUrl,
            onTestHealth = viewModel::checkBackendHealth,
            onSignIn = viewModel::signIn,
            onRegister = viewModel::register,
            onDismissFeedback = viewModel::clearFeedback,
        )
        return
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: StudioDestination.HOME.route
    val currentDest = StudioDestination.entries.firstOrNull { it.route == currentRoute }
        ?: StudioDestination.HOME

    fun navigateTo(dest: StudioDestination) {
        navController.navigate(dest.route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isTablet = maxWidth >= 840.dp
        val destinations = StudioDestination.entries

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                Column {
                    TopAppBar(
                        title = { Text(currentDest.label) },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background,
                        ),
                    )
                    if (state.isBusy) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
            },
            bottomBar = {
                if (!isTablet) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        destinations.forEach { dest ->
                            NavigationBarItem(
                                selected = dest.route == currentRoute,
                                onClick = { navigateTo(dest) },
                                icon = { Icon(dest.icon, contentDescription = dest.label) },
                                label = { Text(dest.label, maxLines = 1) },
                            )
                        }
                    }
                }
            },
        ) { padding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
            ) {
                if (isTablet) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        destinations.forEach { dest ->
                            NavigationRailItem(
                                selected = dest.route == currentRoute,
                                onClick = { navigateTo(dest) },
                                icon = { Icon(dest.icon, contentDescription = dest.label) },
                                label = { Text(dest.label) },
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    state.errorMessage?.let { msg ->
                        FeedbackBanner(
                            message = msg,
                            isError = true,
                            onDismiss = viewModel::clearFeedback,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        )
                    }
                    state.statusBanner?.let { msg ->
                        FeedbackBanner(
                            message = msg,
                            isError = false,
                            onDismiss = viewModel::clearFeedback,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        )
                    }

                    NavHost(
                        navController = navController,
                        startDestination = StudioDestination.HOME.route,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        composable(StudioDestination.HOME.route) {
                            HomeScreen(
                                state = state,
                                onRefresh = viewModel::refreshAll,
                                onOpenWorkflows = { navigateTo(StudioDestination.WORKFLOWS) },
                                onOpenAiStudio = { navigateTo(StudioDestination.AI_STUDIO) },
                            )
                        }
                        composable(StudioDestination.WORKFLOWS.route) {
                            WorkflowsScreen(
                                state = state,
                                onRefresh = viewModel::refreshAll,
                                onCreate = viewModel::createWorkflow,
                                onToggleActive = viewModel::toggleWorkflowActive,
                                onDuplicate = viewModel::duplicateWorkflow,
                                onDelete = viewModel::deleteWorkflow,
                            )
                        }
                        composable(StudioDestination.AI_STUDIO.route) {
                            AiStudioScreen(
                                state = state,
                                onAddProvider = viewModel::addProvider,
                                onTestProvider = viewModel::testProvider,
                                onRefreshModels = viewModel::refreshModels,
                                onDeleteProvider = viewModel::deleteProvider,
                            )
                        }
                        composable(StudioDestination.HISTORY.route) {
                            HistoryScreen(state = state, onRefresh = viewModel::refreshAll)
                        }
                        composable(StudioDestination.TEMPLATES.route) {
                            TemplatesScreen(
                                templates = state.templates,
                                onClone = { template ->
                                    viewModel.cloneTemplate(template)
                                    navigateTo(StudioDestination.WORKFLOWS)
                                },
                            )
                        }
                        composable(StudioDestination.SETTINGS.route) {
                            SettingsScreen(
                                state = state,
                                onSaveUrl = viewModel::saveBackendUrl,
                                onTestHealth = viewModel::checkBackendHealth,
                                onToggleTheme = viewModel::toggleTheme,
                                onSignOut = viewModel::signOut,
                            )
                        }
                    }
                }
            }
        }
    }
}
