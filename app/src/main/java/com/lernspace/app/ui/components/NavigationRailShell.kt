package com.lernspace.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt
import com.lernspace.app.core.i18n.LocalAppLanguage
import com.lernspace.app.core.i18n.l10n
import com.lernspace.app.data.local.AppSettingsManager
import com.lernspace.app.data.local.Handedness
import com.lernspace.app.data.repository.AcademicWorkspaceState
import com.lernspace.app.data.repository.FocusSessionPhase
import com.lernspace.app.data.repository.FocusTimerPreset
import com.lernspace.app.navigation.Screen
import com.lernspace.app.ui.search.GlobalSearchDialog
import com.lernspace.app.ui.search.GlobalSearchDropdownPanel
import com.lernspace.app.ui.search.GlobalSearchInlineBar
import com.lernspace.app.ui.search.SearchCategory
import com.lernspace.app.ui.theme.*

class TopBarActionsRegistrar(
    val set: (route: String, actions: @Composable RowScope.() -> Unit) -> Unit
)

val LocalTopBarActionsRegistrar = compositionLocalOf {
    TopBarActionsRegistrar(set = { _, _ -> })
}

@Composable
fun RegisterTopBarActions(route: String, key: Any? = Unit, actions: @Composable RowScope.() -> Unit) {
    val registrar = LocalTopBarActionsRegistrar.current
    DisposableEffect(route, key) {
        registrar.set(route, actions)
        onDispose {}
    }
}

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
            currentRoute = currentRoute,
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
            // TOP SECTION: Logo + Primary Flow + Studio & Practice Hub (scrollable so bottom Insights/Settings never clip)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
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

                Spacer(modifier = Modifier.height(8.dp))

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
            .padding(vertical = 4.dp),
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
        val localizedLabel = when (screen) {
            Screen.Home -> l10n("Home", "Beranda")
            Screen.Planner -> l10n("Planner", "Jadwal")
            Screen.Workspace -> l10n("Workspace", "Catatan")
            Screen.Learning -> l10n("Learning", "Belajar")
            Screen.Handbook -> l10n("Handbook", "Buku Saku")
            Screen.Practice -> l10n("Practice", "Latihan")
            Screen.Insights -> l10n("Insights", "Analitik")
            Screen.Settings -> l10n("Settings", "Pengaturan")
            else -> screen.title
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = localizedLabel,
            fontSize = 10.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            color = labelColor
        )
    }
}

@Composable
private fun TabletMainContent(
    modifier: Modifier = Modifier,
    currentRoute: String = "",
    onNavigate: (String) -> Unit,
    onStartFocusSession: () -> Unit,
    content: @Composable () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val baseRoute = currentRoute.substringBefore("?")
    val routeActionsMap = remember { mutableStateMapOf<String, @Composable RowScope.() -> Unit>() }
    val registrar = remember {
        TopBarActionsRegistrar(
            set = { route, actions ->
                routeActionsMap[route] = actions
            }
        )
    }
    val activeLanguage = LocalAppLanguage.current
    val formattedShortDate = remember(activeLanguage) {
        val locale = java.util.Locale.forLanguageTag(activeLanguage.code)
        val sdf = java.text.SimpleDateFormat("EEE, d MMM yyyy", locale)
        sdf.format(java.util.Date())
    }
    val topBarHeader: Pair<String, String>? = when (baseRoute) {
        Screen.Home.route -> l10n("Dashboard", "Beranda") to formattedShortDate
        Screen.Planner.route -> l10n("Planner & Schedule", "Jadwal & Tugas") to "${AcademicWorkspaceState.tasks.count { !it.isCompleted }} " + l10n("Active Tasks", "Tugas Aktif")
        Screen.Workspace.route -> l10n("Workspace", "Ruang Catatan") to "${AcademicWorkspaceState.notes.size} " + l10n("Notes", "Catatan")
        Screen.Learning.route -> l10n("Learning & Syllabus", "Materi & Silabus") to "${AcademicWorkspaceState.subjects.size} " + l10n("Subjects", "Mapel")
        Screen.Math3DLab.route -> "GeoNix 3D" to l10n("3D Math Studio", "Studio Matematika 3D")
        Screen.MimoLab.route -> "Mimo Lab" to ""
        Screen.Handbook.route -> l10n("Handbook", "Buku Saku") to ""
        Screen.Practice.route -> l10n("Practice", "Latihan") to l10n("Flashcards & Quiz", "Flashcard & Kuis")
        Screen.Insights.route -> l10n("Insights", "Analitik") to l10n("Study Analytics", "Statistik Belajar")
        Screen.Settings.route -> l10n("Settings", "Pengaturan") to l10n("Preferences", "Preferensi")
        else -> null
    }

    val focusManager = LocalFocusManager.current
    val density = LocalDensity.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(SearchCategory.ALL) }
    var isSearchDropdownOpen by remember { mutableStateOf(false) }
    var containerRootTopLeft by remember { mutableStateOf(Offset.Zero) }
    var searchBarRootTopLeft by remember { mutableStateOf(Offset.Zero) }
    var searchBarWidthPx by remember { mutableIntStateOf(0) }
    var searchBarHeightPx by remember { mutableIntStateOf(0) }

    Box(
        modifier = modifier
            .fillMaxHeight()
            .onGloballyPositioned { coords ->
                containerRootTopLeft = coords.positionInRoot()
            }
    ) {
    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        // Unified Compact Tablet TopBar: Left Title | Flexible-Center Search | Right [Screen Actions + Focus Session]
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .zIndex(50f)
                .background(LernspaceSurface)
                .statusBarsPadding()
                .padding(horizontal = 24.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (topBarHeader != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = topBarHeader.first,
                        style = MaterialTheme.typography.titleLarge,
                        color = LernspaceDark,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    if (topBarHeader.second.isNotBlank()) {
                        Text(
                            text = "·  ${topBarHeader.second}",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (baseRoute == Screen.Planner.route) AccentBlue else LernspaceTextSecondary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }

            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.Center
            ) {
                GlobalSearchInlineBar(
                    searchQuery = searchQuery,
                    onSearchQueryChange = { searchQuery = it },
                    isDropdownOpen = isSearchDropdownOpen,
                    onOpenDropdown = { isSearchDropdownOpen = true },
                    onCloseDropdown = { isSearchDropdownOpen = false },
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 520.dp)
                        .onGloballyPositioned { coords ->
                            searchBarRootTopLeft = coords.positionInRoot()
                            searchBarWidthPx = coords.size.width
                            searchBarHeightPx = coords.size.height
                        }
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val currentActions = routeActionsMap[baseRoute]
                AnimatedContent(
                    targetState = Pair(baseRoute, currentActions != null),
                    transitionSpec = {
                        fadeIn(animationSpec = tween(durationMillis = 140)) togetherWith
                            fadeOut(animationSpec = tween(durationMillis = 90)) using
                            SizeTransform(clip = false)
                    },
                    label = "topBarActionsFade"
                ) { (targetRoute, hasActions) ->
                    if (hasActions) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            routeActionsMap[targetRoute]?.invoke(this)
                        }
                    }
                }

                val isFocusActive = AcademicWorkspaceState.isFocusSessionActive
                val focusPhase = AcademicWorkspaceState.focusPhase
                val remainingSec = AcademicWorkspaceState.focusTimeRemainingSeconds
                val elapsedSec = AcademicWorkspaceState.focusTimeElapsedSeconds
                val preset = AcademicWorkspaceState.focusPreset
                val displayMin = if (preset == FocusTimerPreset.STOPWATCH) elapsedSec / 60 else remainingSec / 60
                val displaySec = if (preset == FocusTimerPreset.STOPWATCH) elapsedSec % 60 else remainingSec % 60
                val timeFormatted = String.format("%02d:%02d", displayMin, displaySec)

                Button(
                    onClick = {
                        if (isFocusActive) {
                            AcademicWorkspaceState.isFocusSessionMinimized = false
                        } else {
                            onStartFocusSession()
                        }
                    },
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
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
                    )
                ) {
                    Icon(
                        imageVector = if (!isFocusActive) Icons.Filled.PlayArrow else Icons.Filled.HourglassBottom,
                        contentDescription = "Focus",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = if (!isFocusActive) "Focus Session" else "$timeFormatted • ${if (focusPhase == FocusSessionPhase.BREAK) "Break" else "Focus"}",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1
                    )
                }
            }
        }

        HorizontalDivider(thickness = 1.dp, color = LernspaceBorder)

        // Screen content
        CompositionLocalProvider(LocalTopBarActionsRegistrar provides registrar) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 12.dp)
            ) {
                content()
            }
        }
    }

    // Same-window outside-tap scrim & animated dropdown panel (never dismisses soft keyboard)
    if (isSearchDropdownOpen) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .zIndex(40f)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    isSearchDropdownOpen = false
                    focusManager.clearFocus()
                }
        )
    }

    val dropdownOffsetX = (searchBarRootTopLeft.x - containerRootTopLeft.x).roundToInt()
    val dropdownOffsetY = (searchBarRootTopLeft.y - containerRootTopLeft.y + searchBarHeightPx + with(density) { 6.dp.toPx() }).roundToInt()
    val dropdownWidthDp = if (searchBarWidthPx > 0) with(density) { searchBarWidthPx.toDp() } else 480.dp

    AnimatedVisibility(
        visible = isSearchDropdownOpen,
        enter = fadeIn(tween(180, easing = FastOutSlowInEasing)) +
            expandVertically(expandFrom = Alignment.Top, animationSpec = tween(180, easing = FastOutSlowInEasing)),
        exit = fadeOut(tween(120)) +
            shrinkVertically(shrinkTowards = Alignment.Top, animationSpec = tween(140)),
        modifier = Modifier
            .offset { IntOffset(dropdownOffsetX, dropdownOffsetY) }
            .zIndex(60f)
    ) {
        GlobalSearchDropdownPanel(
            searchQuery = searchQuery,
            onSearchQueryChange = { searchQuery = it },
            selectedCategory = selectedCategory,
            onSelectCategory = { selectedCategory = it },
            onDismiss = {
                isSearchDropdownOpen = false
                focusManager.clearFocus()
            },
            onNavigate = { route ->
                isSearchDropdownOpen = false
                searchQuery = ""
                focusManager.clearFocus()
                onNavigate(route)
            },
            modifier = Modifier.width(dropdownWidthDp)
        )
    }
    }
}

