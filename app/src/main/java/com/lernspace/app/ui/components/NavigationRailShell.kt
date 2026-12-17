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
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.style.TextOverflow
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
import com.lernspace.app.ui.agent.MimoFloatingOverlay
import com.lernspace.app.ui.agent.MimoOverlayState
import com.lernspace.app.ui.home.HomeHubState
import com.lernspace.app.ui.home.HomeHubTab
import com.lernspace.app.ui.labs.LabsHubState
import com.lernspace.app.ui.labs.LabsTab
import com.lernspace.app.ui.practice.PracticeHubState
import com.lernspace.app.ui.practice.PracticeTab
import com.lernspace.app.ui.workspace.StudyHubState
import com.lernspace.app.ui.workspace.StudyHubTab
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
    val isCompact = LocalConfiguration.current.screenWidthDp < 600
    var isMobileNavOpen by remember { mutableStateOf(false) }

    val shellBackdropLayer = rememberGraphicsLayer()

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithContent {
                    if (MimoOverlayState.isOpen && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                        shellBackdropLayer.record {
                            this@drawWithContent.drawContent()
                        }
                        drawLayer(shellBackdropLayer)
                    } else {
                        drawContent()
                    }
                }
        ) {
            if (isCompact) {
                TabletMainContent(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(LernspaceSurface),
                    currentRoute = currentRoute,
                    onNavigate = onNavigate,
                    onStartFocusSession = onStartFocusSession,
                    isCompact = true,
                    isLeftHanded = isLeftHanded,
                    isMobileNavOpen = isMobileNavOpen,
                    onToggleMobileNav = { isMobileNavOpen = !isMobileNavOpen },
                    onCloseMobileNav = { isMobileNavOpen = false },
                    content = content
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(LernspaceSurface)
                ) {
                    if (!isLeftHanded) {
                        TabletNavRail(currentRoute = currentRoute, onNavigate = onNavigate, isCompact = false)
                    }

                    TabletMainContent(
                        modifier = Modifier.weight(1f),
                        currentRoute = currentRoute,
                        onNavigate = onNavigate,
                        onStartFocusSession = onStartFocusSession,
                        isCompact = false,
                        content = content
                    )

                    if (isLeftHanded) {
                        TabletNavRail(currentRoute = currentRoute, onNavigate = onNavigate, isCompact = false)
                    }
                }
            }
        }

        // Global Floating Mimo AI Trigger & Liquid Glass Pop-up Panel (real-time GPU backdrop blur)
        MimoFloatingOverlay(
            onNavigate = onNavigate,
            backdropLayer = shellBackdropLayer
        )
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
    onNavigate: (String) -> Unit,
    isCompact: Boolean = false
) {
    val isDark = LocalIsDarkTheme.current
    val density = LocalDensity.current
    val statusBarHeightPx = WindowInsets.statusBars.getTop(density)
    val dividerColor = LernspaceBorder

    Surface(
        modifier = Modifier
            .width(if (isCompact) 64.dp else 82.dp)
            .fillMaxHeight()
            .then(
                if (!isCompact) {
                    Modifier.drawBehind {
                        val x = size.width - 0.5.dp.toPx()
                        drawLine(
                            color = dividerColor.copy(alpha = 0.65f),
                            start = Offset(x, statusBarHeightPx.toFloat()),
                            end = Offset(x, size.height),
                            strokeWidth = 1.dp.toPx()
                        )
                    }
                } else Modifier
            ),
        color = LernspaceSurface,
        shadowElevation = if (isCompact) 24.dp else 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(if (!isCompact) Modifier.statusBarsPadding() else Modifier)
                .navigationBarsPadding()
                .padding(vertical = if (isCompact) 8.dp else 12.dp, horizontal = 4.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (!isCompact) {
                // TOP PINNED SECTION: Learnspace Logo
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
            }

            // MIDDLE SCROLLABLE SECTION: Primary Flow + Studio & Practice Hub (keeps Logo & Bottom Insights/Settings pinned)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
            ) {

                // 1. Primary Workflow: Home, Planner, Study (Workspace + Learning)
                Screen.primaryNavItems.forEach { screen ->
                    val isSelected = when (screen) {
                        Screen.Home -> currentRoute in listOf(Screen.Home.route, Screen.Insights.route)
                        Screen.Workspace -> currentRoute in listOf(Screen.Workspace.route, Screen.Learning.route)
                        else -> currentRoute == screen.route
                    }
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

                // 2. Studio & Practice Hub: Practice, Labs
                Screen.studioNavItems.forEach { screen ->
                    val isSelected = when (screen) {
                        Screen.Practice -> currentRoute in listOf(
                            Screen.Practice.route,
                            Screen.Flashcards.route,
                            Screen.Quiz.route,
                            Screen.BankSoal.route
                        )
                        Screen.Labs -> currentRoute in listOf(
                            Screen.Labs.route,
                            Screen.MimoLab.route,
                            Screen.Handbook.route
                        )
                        else -> currentRoute == screen.route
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
            Screen.Workspace -> l10n("Study", "Belajar")
            Screen.Learning -> l10n("Learning", "Belajar")
            Screen.Handbook -> l10n("Handbook", "Buku Saku")
            Screen.Labs -> l10n("Labs", "Lab")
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
    isCompact: Boolean = false,
    isLeftHanded: Boolean = false,
    isMobileNavOpen: Boolean = false,
    onToggleMobileNav: () -> Unit = {},
    onCloseMobileNav: () -> Unit = {},
    content: @Composable () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val context = androidx.compose.ui.platform.LocalContext.current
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
        Screen.Planner.route -> l10n("Planner & Schedule", "Jadwal & Tugas") to ""
        Screen.Workspace.route -> l10n("Workspace", "Ruang Catatan") to "${AcademicWorkspaceState.notes.size} " + l10n("Notes", "Catatan")
        Screen.Learning.route -> l10n("Learning & Syllabus", "Materi & Silabus") to "${AcademicWorkspaceState.subjects.size} " + l10n("Subjects", "Mapel")
        Screen.Math3DLab.route -> "GeoNix 3D" to l10n("3D Math Studio", "Studio Matematika 3D")
        Screen.MimoLab.route -> "SimLab" to ""
        Screen.Handbook.route -> l10n("Handbook", "Buku Saku") to ""
        Screen.Labs.route -> l10n("Labs", "Lab") to ""
        Screen.Practice.route -> l10n("Practice", "Latihan") to l10n("Flashcards & Quiz", "Flashcard & Kuis")
        Screen.Insights.route -> l10n("Insights", "Analitik") to l10n("Study Analytics", "Statistik Belajar")
        Screen.Settings.route -> l10n("Settings", "Pengaturan") to ""
        else -> null
    }

    val hubSwitcherItems: List<TopBarHubItem>? = when (baseRoute) {
        Screen.Home.route, Screen.Insights.route -> listOf(
            TopBarHubItem(
                label = l10n("Today", "Hari Ini"),
                isSelected = HomeHubState.selectedTab == HomeHubTab.TODAY,
                onClick = {
                    HomeHubState.selectedTab = HomeHubTab.TODAY
                    if (baseRoute != Screen.Home.route) onNavigate(Screen.Home.route)
                }
            ),
            TopBarHubItem(
                label = l10n("Insights", "Analitik"),
                isSelected = HomeHubState.selectedTab == HomeHubTab.INSIGHTS,
                onClick = {
                    HomeHubState.selectedTab = HomeHubTab.INSIGHTS
                }
            )
        )
        Screen.Practice.route, Screen.Flashcards.route, Screen.Quiz.route, Screen.BankSoal.route -> listOf(
            TopBarHubItem(
                label = "Flashcards",
                isSelected = PracticeHubState.selectedTab == PracticeTab.FLASHCARDS,
                onClick = {
                    PracticeHubState.selectedTab = PracticeTab.FLASHCARDS
                    if (baseRoute != Screen.Practice.route) onNavigate(Screen.Practice.route)
                }
            ),
            TopBarHubItem(
                label = l10n("Quiz", "Kuis"),
                isSelected = PracticeHubState.selectedTab == PracticeTab.QUIZ,
                onClick = {
                    PracticeHubState.selectedTab = PracticeTab.QUIZ
                    if (baseRoute != Screen.Practice.route) onNavigate(Screen.Practice.route)
                }
            ),
            TopBarHubItem(
                label = l10n("Question Bank", "Bank Soal"),
                isSelected = PracticeHubState.selectedTab == PracticeTab.BANK_SOAL,
                onClick = {
                    PracticeHubState.selectedTab = PracticeTab.BANK_SOAL
                    if (baseRoute != Screen.Practice.route) onNavigate(Screen.Practice.route)
                }
            )
        )
        Screen.Labs.route, Screen.MimoLab.route, Screen.Handbook.route -> listOf(
            TopBarHubItem(
                label = "SimLab",
                isSelected = LabsHubState.selectedTab == LabsTab.SIM_LAB,
                onClick = {
                    LabsHubState.selectedTab = LabsTab.SIM_LAB
                    if (baseRoute != Screen.Labs.route) onNavigate(Screen.Labs.route)
                }
            ),
            TopBarHubItem(
                label = l10n("Handbook", "Buku Saku"),
                isSelected = LabsHubState.selectedTab == LabsTab.HANDBOOK,
                onClick = {
                    LabsHubState.selectedTab = LabsTab.HANDBOOK
                    if (baseRoute != Screen.Labs.route) onNavigate(Screen.Labs.route)
                }
            ),
            TopBarHubItem(
                label = "GeoNix 3D",
                isSelected = false,
                isExternalLaunch = true,
                onClick = { onNavigate(Screen.Math3DLab.route) }
            )
        )
        Screen.Planner.route -> listOf(
            TopBarHubItem(
                label = l10n("Calendar", "Kalender"),
                isSelected = AcademicWorkspaceState.selectedPlannerTab == 0,
                onClick = { AcademicWorkspaceState.selectedPlannerTab = 0 }
            ),
            TopBarHubItem(
                label = l10n("Tasks", "Tugas"),
                isSelected = AcademicWorkspaceState.selectedPlannerTab == 1,
                onClick = { AcademicWorkspaceState.selectedPlannerTab = 1 }
            ),
            TopBarHubItem(
                label = l10n("Timetable", "Jadwal"),
                isSelected = AcademicWorkspaceState.selectedPlannerTab == 2,
                onClick = { AcademicWorkspaceState.selectedPlannerTab = 2 }
            ),
            TopBarHubItem(
                label = l10n("Agenda", "Agenda"),
                isSelected = AcademicWorkspaceState.selectedPlannerTab == 3,
                onClick = { AcademicWorkspaceState.selectedPlannerTab = 3 }
            )
        )
        Screen.Workspace.route, Screen.Learning.route -> listOf(
            TopBarHubItem(
                label = l10n("Notes", "Catatan"),
                isSelected = StudyHubState.selectedTab == StudyHubTab.NOTES,
                onClick = {
                    StudyHubState.selectedTab = StudyHubTab.NOTES
                    if (baseRoute != Screen.Workspace.route) onNavigate(Screen.Workspace.route)
                }
            ),
            TopBarHubItem(
                label = l10n("Subjects", "Mapel & Silabus"),
                isSelected = StudyHubState.selectedTab == StudyHubTab.SYLLABUS,
                onClick = {
                    StudyHubState.selectedTab = StudyHubTab.SYLLABUS
                }
            )
        )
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
        val actionsRoute = when {
            baseRoute == Screen.Insights.route -> Screen.Home.route
            baseRoute in listOf(Screen.Workspace.route, Screen.Learning.route) ->
                if (StudyHubState.selectedTab == StudyHubTab.SYLLABUS) Screen.Learning.route else Screen.Workspace.route
            else -> baseRoute
        }
        val currentActions = routeActionsMap[actionsRoute]
        val isFocusActive = AcademicWorkspaceState.isFocusSessionActive
        val focusPhase = AcademicWorkspaceState.focusPhase
        val remainingSec = AcademicWorkspaceState.focusTimeRemainingSeconds
        val elapsedSec = AcademicWorkspaceState.focusTimeElapsedSeconds
        val preset = AcademicWorkspaceState.focusPreset
        val displayMin = if (preset == FocusTimerPreset.STOPWATCH) elapsedSec / 60 else remainingSec / 60
        val displaySec = if (preset == FocusTimerPreset.STOPWATCH) elapsedSec % 60 else remainingSec % 60
        val timeFormatted = String.format("%02d:%02d", displayMin, displaySec)

        if (isCompact) {
            CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .zIndex(50f)
                    .background(LernspaceSurface)
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(
                        onClick = onToggleMobileNav,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Menu,
                            contentDescription = "Menu",
                            tint = LernspaceDark,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    if (hubSwitcherItems != null) {
                        Box(modifier = Modifier.weight(1f)) {
                            TopBarHubSwitcher(
                                items = hubSwitcherItems,
                                isCompact = true,
                                isDark = isDark
                            )
                        }
                        IconButton(
                            onClick = { AcademicWorkspaceState.isGlobalSearchOpen = true },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = "Search",
                                tint = LernspaceTextSecondary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    } else if (topBarHeader != null) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = topBarHeader.first,
                                style = MaterialTheme.typography.titleMedium,
                                color = LernspaceDark,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (topBarHeader.second.isNotBlank()) {
                                Text(
                                    text = "· ${topBarHeader.second}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (baseRoute == Screen.Planner.route) AccentBlue else LernspaceTextSecondary,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        IconButton(
                            onClick = { AcademicWorkspaceState.isGlobalSearchOpen = true },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = "Search",
                                tint = LernspaceTextSecondary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    } else {
                        Box(modifier = Modifier.weight(1f)) {
                            GlobalSearchInlineBar(
                                searchQuery = searchQuery,
                                onSearchQueryChange = { searchQuery = it },
                                isDropdownOpen = isSearchDropdownOpen,
                                onOpenDropdown = { isSearchDropdownOpen = true },
                                onCloseDropdown = { isSearchDropdownOpen = false },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onGloballyPositioned { coords ->
                                        searchBarRootTopLeft = coords.positionInRoot()
                                        searchBarWidthPx = coords.size.width
                                        searchBarHeightPx = coords.size.height
                                    }
                            )
                        }
                    }

                    Button(
                        onClick = {
                            if (isFocusActive) {
                                AcademicWorkspaceState.isFocusSessionMinimized = false
                            } else {
                                onStartFocusSession()
                            }
                        },
                        modifier = Modifier.height(30.dp),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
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
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (!isFocusActive) "Focus" else timeFormatted,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1
                        )
                    }
                }

                if (currentActions != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        currentActions.invoke(this)
                    }
                }
            }
            }
        } else if (LocalConfiguration.current.screenWidthDp < 960) {
            CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .zIndex(50f)
                        .background(LernspaceSurface)
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (hubSwitcherItems != null) {
                            Box(modifier = Modifier.weight(1f)) {
                                TopBarHubSwitcher(
                                    items = hubSwitcherItems,
                                    isCompact = false,
                                    isDark = isDark
                                )
                            }
                            IconButton(
                                onClick = { AcademicWorkspaceState.isGlobalSearchOpen = true },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Search,
                                    contentDescription = "Search",
                                    tint = LernspaceTextSecondary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        } else if (topBarHeader != null) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = topBarHeader.first,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = LernspaceDark,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (topBarHeader.second.isNotBlank()) {
                                    Text(
                                        text = "· ${topBarHeader.second}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (baseRoute == Screen.Planner.route) AccentBlue else LernspaceTextSecondary,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            IconButton(
                                onClick = { AcademicWorkspaceState.isGlobalSearchOpen = true },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Search,
                                    contentDescription = "Search",
                                    tint = LernspaceTextSecondary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        } else {
                            Box(modifier = Modifier.weight(1f)) {
                                GlobalSearchInlineBar(
                                    searchQuery = searchQuery,
                                    onSearchQueryChange = { searchQuery = it },
                                    isDropdownOpen = isSearchDropdownOpen,
                                    onOpenDropdown = { isSearchDropdownOpen = true },
                                    onCloseDropdown = { isSearchDropdownOpen = false },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .onGloballyPositioned { coords ->
                                            searchBarRootTopLeft = coords.positionInRoot()
                                            searchBarWidthPx = coords.size.width
                                            searchBarHeightPx = coords.size.height
                                        }
                                )
                            }
                        }

                        Button(
                            onClick = {
                                if (isFocusActive) {
                                    AcademicWorkspaceState.isFocusSessionMinimized = false
                                } else {
                                    onStartFocusSession()
                                }
                            },
                            modifier = Modifier.height(32.dp),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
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
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (!isFocusActive) "Focus Session" else "$timeFormatted • ${if (focusPhase == FocusSessionPhase.BREAK) "Break" else "Focus"}",
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1
                            )
                        }
                    }

                    if (currentActions != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            currentActions.invoke(this)
                        }
                    }
                }
            }
        } else {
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
                if (hubSwitcherItems != null) {
                    TopBarHubSwitcher(
                        items = hubSwitcherItems,
                        isCompact = false,
                        isDark = isDark
                    )
                } else if (topBarHeader != null) {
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
                    AnimatedContent(
                        targetState = Pair(actionsRoute, currentActions != null),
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
        }

        HorizontalDivider(thickness = 1.dp, color = LernspaceBorder)

        // Screen content (+ animated mobile nav drawer aligned below TopBar/search bar)
        CompositionLocalProvider(LocalTopBarActionsRegistrar provides registrar) {
            Box(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            horizontal = if (isCompact) 12.dp else 24.dp,
                            vertical = if (isCompact) 8.dp else 12.dp
                        )
                ) {
                    content()
                }

                if (isCompact) {
                    if (isMobileNavOpen) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .zIndex(80f)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { onCloseMobileNav() }
                        )
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = isMobileNavOpen,
                        enter = slideInHorizontally(
                            animationSpec = tween(220, easing = FastOutSlowInEasing)
                        ) { if (isLeftHanded) it else -it } + fadeIn(tween(180)),
                        exit = slideOutHorizontally(
                            animationSpec = tween(180, easing = FastOutSlowInEasing)
                        ) { if (isLeftHanded) it else -it } + fadeOut(tween(140)),
                        modifier = Modifier
                            .align(if (isLeftHanded) Alignment.CenterEnd else Alignment.CenterStart)
                            .fillMaxHeight()
                            .zIndex(81f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxHeight(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isLeftHanded) {
                                Box(
                                    modifier = Modifier
                                        .width(26.dp)
                                        .fillMaxHeight()
                                        .background(
                                            Brush.horizontalGradient(
                                                colors = listOf(
                                                    Color.Transparent,
                                                    Color.Black.copy(alpha = 0.08f),
                                                    Color.Black.copy(alpha = 0.22f)
                                                )
                                            )
                                        )
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {}
                            ) {
                                TabletNavRail(
                                    currentRoute = currentRoute,
                                    onNavigate = { route ->
                                        onCloseMobileNav()
                                        onNavigate(route)
                                    },
                                    isCompact = true
                                )
                            }
                            if (!isLeftHanded) {
                                Box(
                                    modifier = Modifier
                                        .width(26.dp)
                                        .fillMaxHeight()
                                        .background(
                                            Brush.horizontalGradient(
                                                colors = listOf(
                                                    Color.Black.copy(alpha = 0.22f),
                                                    Color.Black.copy(alpha = 0.08f),
                                                    Color.Transparent
                                                )
                                            )
                                        )
                                )
                            }
                        }
                    }
                }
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

private data class TopBarHubItem(
    val label: String,
    val isSelected: Boolean,
    val isExternalLaunch: Boolean = false,
    val onClick: () -> Unit
)

@Composable
private fun TopBarHubSwitcher(
    items: List<TopBarHubItem>,
    isCompact: Boolean,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    if (isCompact) {
        var expanded by remember { mutableStateOf(false) }
        val activeItem = items.firstOrNull { it.isSelected } ?: items.first()

        Box(modifier = modifier) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { expanded = true }
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = activeItem.label,
                    style = MaterialTheme.typography.titleMedium,
                    color = LernspaceDark,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowDown,
                    contentDescription = "Switch tab",
                    tint = LernspaceDark,
                    modifier = Modifier.size(18.dp)
                )
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                items.forEach { item ->
                    DropdownMenuItem(
                        text = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = item.label,
                                    fontWeight = if (item.isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (item.isSelected) AccentBlue else LernspaceDark
                                )
                                if (item.isExternalLaunch) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                        contentDescription = null,
                                        tint = LernspaceTextSecondary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        },
                        trailingIcon = if (item.isSelected) {
                            {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = null,
                                    tint = AccentBlue,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        } else null,
                        onClick = {
                            expanded = false
                            item.onClick()
                        }
                    )
                }
            }
        }
    } else {
        val containerBg = LernspaceSurfaceLow
        val activePillBg = if (isDark) Color.White else Color.Black
        val activeTextColor = if (isDark) Color.Black else Color.White

        Row(
            modifier = modifier
                .height(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(containerBg)
                .border(1.dp, LernspaceBorder, RoundedCornerShape(10.dp))
                .padding(3.dp)
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            items.forEach { item ->
                val pillBg = if (item.isSelected) activePillBg else Color.Transparent
                val textColor = if (item.isSelected) activeTextColor else LernspaceTextSecondary

                Row(
                    modifier = Modifier
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(7.dp))
                        .background(pillBg)
                        .clickable { item.onClick() }
                        .padding(horizontal = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = item.label,
                        fontSize = 12.sp,
                        fontWeight = if (item.isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color = textColor,
                        maxLines = 1
                    )
                    if (item.isExternalLaunch) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null,
                            tint = textColor.copy(alpha = 0.85f),
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }
        }
    }
}

