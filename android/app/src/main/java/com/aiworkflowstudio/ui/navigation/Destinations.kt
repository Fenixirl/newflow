package com.aiworkflowstudio.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.ui.graphics.vector.ImageVector

enum class StudioDestination(
    val route: String,
    val label: String,
    val icon: ImageVector,
) {
    HOME("home", "Home", Icons.Outlined.Dashboard),
    WORKFLOWS("workflows", "Workflows", Icons.Outlined.AccountTree),
    AI_STUDIO("ai_studio", "AI Studio", Icons.Outlined.Hub),
    HISTORY("history", "History", Icons.Outlined.History),
    TEMPLATES("templates", "Templates", Icons.AutoMirrored.Outlined.LibraryBooks),
    SETTINGS("settings", "Settings", Icons.Outlined.Settings),
}
