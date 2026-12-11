package com.lernspace.app.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.Functions
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.ui.graphics.vector.ImageVector
import com.lernspace.app.R

sealed class Screen(
    val route: String,
    val title: String,
    val icon: ImageVector,
    val iconRes: Int? = null
) {
    data object Home : Screen("home", "Home", Icons.Filled.Dashboard, R.drawable.ic_fn_home)
    data object MimoAgent : Screen("mimo_agent", "Mimo", Icons.Filled.AutoAwesome)
    data object Planner : Screen("planner", "Planner", Icons.Filled.CalendarMonth, R.drawable.ic_fn_planner)
    data object Learning : Screen("learning", "Learning", Icons.Filled.MenuBook, R.drawable.ic_fn_learning)
    data object Workspace : Screen("workspace", "Workspace", Icons.Filled.EditNote, R.drawable.ic_fn_note)
    data object MimoLab : Screen("mimo_lab", "Mimo Lab", Icons.Filled.Functions, R.drawable.ic_fn_lab)
    data object Math3DLab : Screen("math3d_lab", "GeoNix", Icons.Filled.ViewInAr, R.drawable.ic_fn_geonix)
    data object Handbook : Screen("handbook", "Handbook", Icons.Filled.AutoStories)
    data object Practice : Screen("practice", "Practice", Icons.Filled.Quiz, R.drawable.ic_fn_quiz)
    data object Flashcards : Screen("flashcards", "Cards", Icons.Filled.Style, R.drawable.ic_fn_bookmark)
    data object Quiz : Screen("quiz", "Quiz", Icons.Filled.Quiz, R.drawable.ic_fn_quiz)
    data object BankSoal : Screen("bank_soal", "Question Bank", Icons.Filled.FolderCopy, R.drawable.ic_fn_bookmark)
    data object Insights : Screen("insights", "Insights", Icons.Filled.Analytics, R.drawable.ic_fn_insight)
    data object Settings : Screen("settings", "Settings", Icons.Filled.Settings, R.drawable.ic_fn_settings)

    companion object {
        val primaryNavItems get() = listOf(Home, MimoAgent, Planner, Learning, Workspace)
        val studioNavItems get() = listOf(Math3DLab, MimoLab, Practice, Handbook)
        val bottomNavItems get() = listOf(Insights, Settings)

        val items get() = listOf(Home, MimoAgent, Planner, Learning, Workspace, Math3DLab, MimoLab, Practice, Handbook, Insights, Settings)
    }
}

