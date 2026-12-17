package com.lernspace.app.ui.workspace

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.lernspace.app.navigation.keepAliveTab
import com.lernspace.app.ui.learning.LearningScreen

enum class StudyHubTab {
    NOTES,
    SYLLABUS
}

object StudyHubState {
    var selectedTab by mutableStateOf(StudyHubTab.NOTES)
}

@Composable
fun StudyHubScreen(
    modifier: Modifier = Modifier
) {
    val activeTab = StudyHubState.selectedTab

    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .keepAliveTab(activeTab == StudyHubTab.NOTES)
        ) {
            WorkspaceScreen(
                onNavigateToSyllabus = { _ ->
                    StudyHubState.selectedTab = StudyHubTab.SYLLABUS
                }
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .keepAliveTab(activeTab == StudyHubTab.SYLLABUS)
        ) {
            LearningScreen(
                onNavigateToWorkspace = { _ ->
                    StudyHubState.selectedTab = StudyHubTab.NOTES
                }
            )
        }
    }
}
