package com.lernspace.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lernspace.app.data.local.AppSettingsManager
import com.lernspace.app.data.local.Handedness
import com.lernspace.app.data.repository.AcademicWorkspaceState
import com.lernspace.app.data.repository.FocusSessionPhase
import com.lernspace.app.data.repository.FocusTimerPreset
import com.lernspace.app.navigation.Screen
import com.lernspace.app.ui.search.GlobalSearchDialog
import com.lernspace.app.ui.search.GlobalSearchPill
import com.lernspace.app.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TabletAppShell(
    currentRoute: String,
    onNavigate: (String) -> Unit,
    onQuickAdd: () -> Unit,
    onStartFocusSession: () -> Unit,
    content: @Composable () -> Unit
) {
    val isLeftHanded = AppSettingsManager.handedness == Handedness.LEFT_HANDED

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(LernspaceSurface)
    ) {
        if (!isLeftHanded) {
            TabletNavRail(currentRoute = currentRoute, onNavigate = onNavigate)
        }

        TabletMainContent(
            modifier = Modifier.weight(1f),
            onNavigate = onNavigate,
            onStartFocusSession = onStartFocusSession,
            content = content
        )

        if (isLeftHanded) {
            TabletNavRail(currentRoute = currentRoute, onNavigate = onNavigate)
        }
    }

    if (AcademicWorkspaceState.isGlobalSearchOpen) {
        GlobalSearchDialog(
            onDismiss = { AcademicWorkspaceState.isGlobalSearchOpen = false },
            onNavigate = onNavigate
        )
    }
}

@Composable
private fun TabletNavRail(
    currentRoute: String,
    onNavigate: (String) -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val density = LocalDensity.current
    val statusBarHeightPx = WindowInsets.statusBars.getTop(density)
    val dividerColor = LernspaceBorder

    Surface(
        modifier = Modifier
            .width(82.dp)
            .fillMaxHeight()
            .drawBehind {
                val x = size.width - 0.5.dp.toPx()
                drawLine(
                    color = dividerColor.copy(alpha = 0.65f),
                    start = Offset(x, statusBarHeightPx.toFloat()),
                    end = Offset(x, size.height),
                    strokeWidth = 1.dp.toPx()
                )
            },
        color = LernspaceSurface,
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(vertical = 12.dp, horizontal = 4.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // TOP SECTION: Logo + Primary Flow + Studio & Practice Hub
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                // Header Logo
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isDark) Color.White else Color.Black),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoStories,
                        contentDescription = "Logo",
                        tint = if (isDark) Color.Black else Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "Learnspace",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = LernspaceDark
                )

                Spacer(modifier = Modifier.height(14.dp))

                // 1. Primary Workflow: Home, Planner, Workspace, Learning
                Screen.primaryNavItems.forEach { screen ->
                    val isSelected = currentRoute == screen.route
                    NavRailButton(
                        screen = screen,
                        isSelected = isSelected,
                        isDark = isDark,
                        onNavigate = onNavigate
                    )
                }

                // Subtle Divider between Primary and Studio/Practice
                HorizontalDivider(
                    modifier = Modifier
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                        .fillMaxWidth(),
                    thickness = 0.8.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                )

                // 2. Studio & Practice Hub: GeoNix, Mimo Lab, Latihan
                Screen.studioNavItems.forEach { screen ->
                    val isSelected = if (screen == Screen.Practice) {
                        currentRoute in listOf(
                            Screen.Practice.route,
                            Screen.Flashcards.route,
                            Screen.Quiz.route,
                            Screen.BankSoal.route
                        )
                    } else {
                        currentRoute == screen.route
                    }
                    NavRailButton(
                        screen = screen,
                        isSelected = isSelected,
                        isDark = isDark,
                        onNavigate = onNavigate
                    )
                }
            }

            // BOTTOM PINNED SECTION: Insights & Settings (Universal pro-app standard)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                HorizontalDivider(
                    modifier = Modifier
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                        .fillMaxWidth(),
                    thickness = 0.8.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                )

                Screen.bottomNavItems.forEach { screen ->
                    val isSelected = currentRoute == screen.route
                    NavRailButton(
                        screen = screen,
                        isSelected = isSelected,
                        isDark = isDark,
                        onNavigate = onNavigate
                    )
                }
            }
        }
    }
}

@Composable
private fun NavRailButton(
    screen: Screen,
    isSelected: Boolean,
    isDark: Boolean,
    onNavigate: (String) -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.9f else 1f,
        label = "navRailPressScale"
    )
    val selectedBackground = if (isDark) Color.White else Color.Black
    val pressedBackground = LernspaceSurfaceLow
    val iconTint = if (isSelected) {
        if (isDark) Color.Black else Color.White
    } else {
        LernspaceTextSecondary
    }
    val labelColor = if (isSelected) {
        if (isDark) Color.White else Color.Black
    } else {
        LernspaceTextSecondary
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(
                selected = isSelected,
                onClick = { onNavigate(screen.route) },
                role = Role.Tab,
                interactionSource = interactionSource,
                indication = null
            )
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                }
                .clip(RoundedCornerShape(11.dp))
                .background(
                    when {
                        isSelected -> selectedBackground
                        isPressed -> pressedBackground
                        else -> Color.Transparent
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            val customIcon = screen.iconRes
            if (customIcon != null) {
                Icon(
                    painter = painterResource(customIcon),
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
            } else {
                Icon(
                    imageVector = screen.icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = screen.title,
            fontSize = 10.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            color = labelColor
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TabletMainContent(
    modifier: Modifier = Modifier,
    onNavigate: (String) -> Unit,
    onStartFocusSession: () -> Unit,
    content: @Composable () -> Unit
) {
    Column(
        modifier = modifier.fillMaxHeight()
    ) {
        // Tablet TopBar with Stitch Global Search Pill
        TopAppBar(
            title = {
                GlobalSearchPill(
                    onClick = { AcademicWorkspaceState.isGlobalSearchOpen = true },
                    modifier = Modifier.width(360.dp)
                )
            },
            actions = {
                val isFocusActive = AcademicWorkspaceState.isFocusSessionActive
                val focusPhase = AcademicWorkspaceState.focusPhase
                val remainingSec = AcademicWorkspaceState.focusTimeRemainingSeconds
                val elapsedSec = AcademicWorkspaceState.focusTimeElapsedSeconds
                val preset = AcademicWorkspaceState.focusPreset
                val displayMin = if (preset == FocusTimerPreset.STOPWATCH) elapsedSec / 60 else remainingSec / 60
                val displaySec = if (preset == FocusTimerPreset.STOPWATCH) elapsedSec % 60 else remainingSec % 60
                val timeFormatted = String.format("%02d:%02d", displayMin, displaySec)

                val isDark = LocalIsDarkTheme.current
                Button(
                    onClick = {
                        if (isFocusActive) {
                            AcademicWorkspaceState.isFocusSessionMinimized = false
                        } else {
                            onStartFocusSession()
                        }
                    },
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (!isFocusActive) {
                            if (isDark) Color.White else Color.Black
                        } else if (focusPhase == FocusSessionPhase.BREAK) {
                            Color(0xFF10B981)
                        } else {
                            Color(0xFF2563EB)
                        },
                        contentColor = if (!isFocusActive) {
                            if (isDark) Color.Black else Color.White
                        } else Color.White
                    ),
                    modifier = Modifier.padding(end = 16.dp)
                ) {
                    Icon(
                        imageVector = if (!isFocusActive) Icons.Filled.PlayArrow else Icons.Filled.HourglassBottom,
                        contentDescription = "Focus",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (!isFocusActive) "Focus Session" else "$timeFormatted • ${if (focusPhase == FocusSessionPhase.BREAK) "Break" else "Focus"}",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = LernspaceSurface
            )
        )

        // Screen content
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 14.dp)
        ) {
            content()
        }
    }
}

