package com.lernspace.app.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import com.lernspace.app.ui.practice.PracticeHubScreen
import com.lernspace.app.ui.practice.PracticeHubState
import com.lernspace.app.ui.practice.PracticeTab
import com.lernspace.app.ui.agent.MimoOverlayState
import com.lernspace.app.ui.home.HomeHubScreen
import com.lernspace.app.ui.home.HomeHubState
import com.lernspace.app.ui.home.HomeHubTab
import com.lernspace.app.ui.home.HomeViewModel
import com.lernspace.app.ui.labs.LabsHubScreen
import com.lernspace.app.ui.labs.LabsHubState
import com.lernspace.app.ui.labs.LabsTab
import com.lernspace.app.ui.planner.PlannerScreen
import com.lernspace.app.ui.settings.SettingsScreen
import com.lernspace.app.ui.workspace.StudyHubScreen
import com.lernspace.app.ui.workspace.StudyHubState
import com.lernspace.app.ui.workspace.StudyHubTab

/**
 * High-performance tab visibility modifier that keeps composables alive in memory (tab cache).
 * When invisible:
 * - Does not place the layout node, eliminating GPU draw calls and pointer input dispatch.
 * - Retains full composition state, scroll positions, and user input so switching back is 0ms instant.
 */
fun Modifier.keepAliveTab(visible: Boolean): Modifier = this.then(
    Modifier
        .graphicsLayer {
            alpha = if (visible) 1f else 0f
        }
        .layout { measurable, constraints ->
            if (!visible) {
                layout(0, 0) {}
            } else {
                val placeable = measurable.measure(constraints)
                layout(placeable.width, placeable.height) {
                    placeable.place(0, 0)
                }
            }
        }
)

/**
 * Tab-cached host for tablet note-taking experience.
 * Replaces heavy NavHost teardown/recreation with instant, keep-alive multi-pane swapping.
 */
@Composable
fun LernspaceTabHost(
    currentRoute: String,
    visitedTabs: List<String>,
    onNavigate: (String) -> Unit,
    homeViewModel: HomeViewModel,
    modifier: Modifier = Modifier,
    onQuickAdd: () -> Unit = {}
) {
    LaunchedEffect(currentRoute) {
        when (currentRoute) {
            Screen.MimoAgent.route -> {
                MimoOverlayState.isOpen = true
                onNavigate(Screen.Home.route)
            }
            Screen.Insights.route -> HomeHubState.selectedTab = HomeHubTab.INSIGHTS
            Screen.Learning.route -> StudyHubState.selectedTab = StudyHubTab.SYLLABUS
            Screen.MimoLab.route -> LabsHubState.selectedTab = LabsTab.SIM_LAB
            Screen.Handbook.route -> LabsHubState.selectedTab = LabsTab.HANDBOOK
            Screen.Flashcards.route -> PracticeHubState.selectedTab = PracticeTab.FLASHCARDS
            Screen.Quiz.route -> PracticeHubState.selectedTab = PracticeTab.QUIZ
            Screen.BankSoal.route -> PracticeHubState.selectedTab = PracticeTab.BANK_SOAL
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Tab 1: Home Hub (Today + Insights)
        val homeRoutes = listOf(Screen.Home.route, Screen.Insights.route)
        val isHomeRoute = currentRoute in homeRoutes
        val isHomeVisited = visitedTabs.any { it in homeRoutes }
        if (isHomeVisited) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .keepAliveTab(isHomeRoute)
            ) {
                HomeHubScreen(
                    onNavigate = onNavigate,
                    onQuickAddTask = onQuickAdd
                )
            }
        }

        // Tab 2: Planner
        if (visitedTabs.contains(Screen.Planner.route)) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .keepAliveTab(currentRoute == Screen.Planner.route)
            ) {
                PlannerScreen(
                    onNavigateToSyllabus = { _ ->
                        onNavigate(Screen.Learning.route)
                    }
                )
            }
        }

        // Tab 3: Study Hub (Unified Notes Workspace + Subjects & Syllabus)
        val studyRoutes = listOf(Screen.Workspace.route, Screen.Learning.route)
        val isStudyRoute = currentRoute in studyRoutes
        val isStudyVisited = visitedTabs.any { it in studyRoutes }
        if (isStudyVisited) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .keepAliveTab(isStudyRoute)
            ) {
                StudyHubScreen()
            }
        }

        // Tab: Labs Hub (SimLab + Handbook; GeoNix 3D opens fullscreen from TopBar)
        val labsRoutes = listOf(Screen.Labs.route, Screen.MimoLab.route, Screen.Handbook.route)
        val isLabsRoute = currentRoute in labsRoutes
        val isLabsVisited = visitedTabs.any { it in labsRoutes }
        if (isLabsVisited) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .keepAliveTab(isLabsRoute)
            ) {
                LabsHubScreen(
                    isVisible = isLabsRoute,
                    onNavigateToWorkspace = {
                        onNavigate(Screen.Workspace.route)
                    }
                )
            }
        }

        // Tab: Practice Hub (Unified Flashcards, Quiz, Bank Soal)
        val practiceRoutes = listOf(
            Screen.Practice.route,
            Screen.Flashcards.route,
            Screen.Quiz.route,
            Screen.BankSoal.route
        )
        val isPracticeRoute = currentRoute in practiceRoutes
        val isPracticeVisited = visitedTabs.any { it in practiceRoutes }

        if (isPracticeVisited) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .keepAliveTab(isPracticeRoute)
            ) {
                PracticeHubScreen()
            }
        }

        // Tab 6: Settings (rendered only when active to save memory)
        if (currentRoute == Screen.Settings.route) {
            Box(modifier = Modifier.fillMaxSize()) {
                SettingsScreen()
            }
        }
    }
}



