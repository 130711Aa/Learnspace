package com.lernspace.app.ui.labs

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.lernspace.app.navigation.keepAliveTab
import com.lernspace.app.ui.handbook.HandbookScreen
import com.lernspace.app.ui.mimolab.MimoLabScreen
import com.lernspace.app.ui.theme.LernspaceSurface

enum class LabsTab {
    SIM_LAB,
    HANDBOOK
}

object LabsHubState {
    var selectedTab by mutableStateOf(LabsTab.SIM_LAB)
}

@Composable
fun LabsHubScreen(
    isVisible: Boolean,
    onNavigateToWorkspace: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeTab = LabsHubState.selectedTab

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(LernspaceSurface)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .keepAliveTab(activeTab == LabsTab.SIM_LAB)
        ) {
            MimoLabScreen(
                isVisible = isVisible && activeTab == LabsTab.SIM_LAB,
                onNavigateToWorkspace = onNavigateToWorkspace
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .keepAliveTab(activeTab == LabsTab.HANDBOOK)
        ) {
            HandbookScreen()
        }
    }
}
