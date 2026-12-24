package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.NavTab
import com.example.data.ThemeMode
import com.example.ui.components.OfflineBanner
import com.example.ui.screens.AuthGateScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ExamGeneratorScreen
import com.example.ui.screens.PdfAssistantScreen
import com.example.ui.screens.PerformanceScreen
import com.example.ui.screens.RevisionPlannerScreen
import com.example.ui.screens.TutorScreen
import com.example.ui.theme.UniMasterTheme

private data class NavDestination(
    val tab: NavTab,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val ALL_DESTINATIONS = listOf(
    NavDestination(NavTab.DASHBOARD, Icons.Rounded.Home, Icons.Outlined.Home),
    NavDestination(NavTab.TUTOR, Icons.Rounded.MenuBook, Icons.Outlined.MenuBook),
    NavDestination(NavTab.PDF, Icons.Rounded.PictureAsPdf, Icons.Outlined.PictureAsPdf),
    NavDestination(NavTab.EXAM, Icons.Rounded.FactCheck, Icons.Outlined.FactCheck),
    NavDestination(NavTab.PERFORMANCE, Icons.Rounded.BarChart, Icons.Outlined.BarChart),
    NavDestination(NavTab.PLANNER, Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth)
)

// Bottom NavigationBar stays crisp at 5 destinations per Material 3 guidelines;
// My Performance is 1 tap away from Dashboard and the TopAppBar analytics button.
private val COMPACT_DESTINATIONS = listOf(
    NavDestination(NavTab.DASHBOARD, Icons.Rounded.Home, Icons.Outlined.Home),
    NavDestination(NavTab.TUTOR, Icons.Rounded.MenuBook, Icons.Outlined.MenuBook),
    NavDestination(NavTab.PDF, Icons.Rounded.PictureAsPdf, Icons.Outlined.PictureAsPdf),
    NavDestination(NavTab.EXAM, Icons.Rounded.FactCheck, Icons.Outlined.FactCheck),
    NavDestination(NavTab.PLANNER, Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UniMasterApp(viewModel: UniMasterViewModel) {
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val systemDark = isSystemInDarkTheme()
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    UniMasterTheme(themeMode = themeMode) {
        val hydrated by viewModel.hydrated.collectAsStateWithLifecycle()
        val profile by viewModel.profile.collectAsStateWithLifecycle()
        val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
        val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
        val documents by viewModel.documents.collectAsStateWithLifecycle()
        val tutorMessages by viewModel.tutorMessages.collectAsStateWithLifecycle()
        val tutorStreaming by viewModel.tutorStreamingText.collectAsStateWithLifecycle()
        val tutorState by viewModel.tutorState.collectAsStateWithLifecycle()
        val pdfPanel by viewModel.pdfPanel.collectAsStateWithLifecycle()
        val examState by viewModel.examState.collectAsStateWithLifecycle()
        val examSession by viewModel.examSession.collectAsStateWithLifecycle()
        val examAttempts by viewModel.examAttempts.collectAsStateWithLifecycle()
        val presetWeakTopics by viewModel.presetWeakTopics.collectAsStateWithLifecycle()
        val plan by viewModel.revisionPlan.collectAsStateWithLifecycle()
        val plannerState by viewModel.plannerState.collectAsStateWithLifecycle()
        val activities by viewModel.activities.collectAsStateWithLifecycle()

        var showProfileDialog by remember { mutableStateOf(false) }

        if (!hydrated) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
            return@UniMasterTheme
        }

        val currentProfile = profile
        if (currentProfile == null) {
            AuthGateScreen(onAuthenticate = viewModel::createProfile)
            return@UniMasterTheme
        }

        BackHandler(enabled = activeTab != NavTab.DASHBOARD) {
            viewModel.selectTab(NavTab.DASHBOARD)
        }

        if (showProfileDialog) {
            AlertDialog(
                onDismissRequest = { showProfileDialog = false },
                icon = {
                    Icon(Icons.Outlined.Person, contentDescription = null)
                },
                title = { Text(currentProfile.name) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(currentProfile.email, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            currentProfile.program,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            currentProfile.level.displayName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showProfileDialog = false
                            viewModel.switchProfile()
                        },
                        modifier = Modifier.testTag("switch_profile_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Switch Profile")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showProfileDialog = false }) {
                        Text("Close")
                    }
                }
            )
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                topBar = {
                    Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            ),
                            title = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    if (!useRail) {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(MaterialTheme.colorScheme.primary),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.School,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                    Column {
                                        Text(
                                            text = if (activeTab == NavTab.DASHBOARD) "UniMaster AI" else activeTab.label,
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontWeight = FontWeight.Bold
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = currentProfile.program,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            },
                            actions = {
                                if (!useRail) {
                                    IconButton(
                                        onClick = { viewModel.selectTab(NavTab.PERFORMANCE) },
                                        modifier = Modifier.testTag("topbar_stats_button")
                                    ) {
                                        Icon(
                                            imageVector = if (activeTab == NavTab.PERFORMANCE) {
                                                Icons.Rounded.BarChart
                                            } else {
                                                Icons.Outlined.BarChart
                                            },
                                            contentDescription = "My Performance",
                                            tint = if (activeTab == NavTab.PERFORMANCE) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { viewModel.toggleTheme(isDark) },
                                    modifier = Modifier.testTag("toggle_theme_button")
                                ) {
                                    Icon(
                                        imageVector = if (isDark) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                                        contentDescription = "Toggle light or dark theme"
                                    )
                                }
                                IconButton(
                                    onClick = { showProfileDialog = true },
                                    modifier = Modifier.testTag("open_profile_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Person,
                                        contentDescription = "Student profile"
                                    )
                                }
                            }
                        )
                    }
                },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 2.dp
                        ) {
                            COMPACT_DESTINATIONS.forEach { dest ->
                                val selected = activeTab == dest.tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(dest.tab) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.tab.label
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = dest.tab.shortLabel,
                                            maxLines = 1,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    },
                                    modifier = Modifier.testTag("nav_tab_${dest.tab.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            header = {
                                Box(
                                    modifier = Modifier
                                        .padding(vertical = 8.dp)
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.primary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.School,
                                        contentDescription = "UniMaster AI",
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            ALL_DESTINATIONS.forEach { dest ->
                                val selected = activeTab == dest.tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(dest.tab) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.tab.label
                                        )
                                    },
                                    label = { Text(dest.tab.shortLabel, maxLines = 1) },
                                    modifier = Modifier.testTag("rail_tab_${dest.tab.name.lowercase()}")
                                )
                            }
                        }
                        VerticalDivider(color = MaterialTheme.colorScheme.outline)
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.background),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        OfflineBanner(isOffline = !isOnline)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .widthIn(max = 840.dp)
                        ) {
                            Crossfade(targetState = activeTab, label = "tab_crossfade") { tab ->
                                when (tab) {
                                    NavTab.DASHBOARD -> DashboardScreen(
                                        profile = currentProfile,
                                        documents = documents,
                                        attempts = examAttempts,
                                        plan = plan,
                                        activities = activities,
                                        onNavigate = viewModel::selectTab
                                    )
                                    NavTab.TUTOR -> TutorScreen(
                                        defaultLevel = currentProfile.level,
                                        documents = documents,
                                        messages = tutorMessages,
                                        streamingText = tutorStreaming,
                                        taskState = tutorState,
                                        onAskQuestion = viewModel::askTutor,
                                        onClearChat = viewModel::clearTutorChat
                                    )
                                    NavTab.PDF -> PdfAssistantScreen(
                                        documents = documents,
                                        panelState = pdfPanel,
                                        onUploadPdf = viewModel::uploadLecturePdf,
                                        onSelectDocument = viewModel::selectPdfDocument,
                                        onExplainTopic = viewModel::explainPdfTopic,
                                        onToggleTopicCompleted = viewModel::toggleTopicCompleted,
                                        onDeleteDocument = viewModel::deleteDocument,
                                        onRenderPage = viewModel::renderPdfPage
                                    )
                                    NavTab.EXAM -> ExamGeneratorScreen(
                                        documents = documents,
                                        presetWeakTopics = presetWeakTopics,
                                        examState = examState,
                                        session = examSession,
                                        onStartExam = viewModel::startExam,
                                        onSelectAnswer = viewModel::selectExamAnswer,
                                        onSubmitExam = viewModel::submitExam,
                                        onResetExam = viewModel::resetExamSession,
                                        onNavigateToPdfs = { viewModel.selectTab(NavTab.PDF) }
                                    )
                                    NavTab.PERFORMANCE -> PerformanceScreen(
                                        attempts = examAttempts,
                                        onPracticeWeakTopics = viewModel::practiceWeakTopics,
                                        onNavigateToExams = { viewModel.selectTab(NavTab.EXAM) }
                                    )
                                    NavTab.PLANNER -> RevisionPlannerScreen(
                                        plan = plan,
                                        plannerState = plannerState,
                                        onGeneratePlan = viewModel::generateRevisionPlan,
                                        onToggleTask = viewModel::toggleRevisionTask
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
