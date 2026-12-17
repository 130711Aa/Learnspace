package com.lernspace.app.ui.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.lernspace.app.navigation.Screen
import com.lernspace.app.navigation.keepAliveTab
import com.lernspace.app.ui.insights.InsightsScreen

enum class HomeHubTab {
    TODAY,
    INSIGHTS
}

object HomeHubState {
    var selectedTab by mutableStateOf(HomeHubTab.TODAY)
}

@Composable
fun HomeHubScreen(
    onNavigate: (String) -> Unit,
    onQuickAddTask: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeTab = HomeHubState.selectedTab

    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .keepAliveTab(activeTab == HomeHubTab.TODAY)
        ) {
            HomeScreen(
                onNavigateToScreen = onNavigate,
                onQuickAddTask = onQuickAddTask
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .keepAliveTab(activeTab == HomeHubTab.INSIGHTS)
        ) {
            InsightsScreen(
                onNavigateToSyllabus = { _ -> onNavigate(Screen.Learning.route) },
                onNavigateToPlanner = { onNavigate(Screen.Planner.route) },
                onNavigateToWorkspace = { onNavigate(Screen.Workspace.route) },
                onNavigateToBankSoal = { onNavigate(Screen.BankSoal.route) },
                onNavigateToFlashcards = { onNavigate(Screen.Flashcards.route) }
            )
        }
    }
}
