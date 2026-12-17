package com.lernspace.app.ui.practice

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Style
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.lernspace.app.navigation.keepAliveTab
import com.lernspace.app.ui.banksoal.BankSoalScreen
import com.lernspace.app.ui.flashcards.FlashcardsScreen
import com.lernspace.app.ui.quiz.QuizScreen
import com.lernspace.app.ui.theme.LernspaceSurface

enum class PracticeTab(val label: String, val icon: ImageVector) {
    FLASHCARDS("Flashcards", Icons.Filled.Style),
    QUIZ("Kuis Interaktif", Icons.Filled.Quiz),
    BANK_SOAL("Bank Soal", Icons.Filled.FolderCopy)
}

object PracticeHubState {
    var selectedTab by mutableStateOf(PracticeTab.FLASHCARDS)
}

@Composable
fun PracticeHubScreen(
    modifier: Modifier = Modifier
) {
    val activeTab = PracticeHubState.selectedTab

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(LernspaceSurface)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .keepAliveTab(activeTab == PracticeTab.FLASHCARDS)
        ) {
            FlashcardsScreen()
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .keepAliveTab(activeTab == PracticeTab.QUIZ)
        ) {
            QuizScreen()
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .keepAliveTab(activeTab == PracticeTab.BANK_SOAL)
        ) {
            BankSoalScreen(
                onNavigateToQuiz = {
                    PracticeHubState.selectedTab = PracticeTab.QUIZ
                }
            )
        }
    }
}
