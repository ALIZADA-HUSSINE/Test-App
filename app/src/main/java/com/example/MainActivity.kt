package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.AppLayoutDirectionMode
import com.example.core.AppThemeMode
import com.example.ui.screens.AnalysisScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ExamBuilderScreen
import com.example.ui.screens.ExamRunnerScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.OfflineEngineHubScreen
import com.example.ui.screens.QuestionReviewScreen
import com.example.ui.screens.ResultsAnalyticsScreen
import com.example.ui.theme.AcademicTeal
import com.example.ui.theme.ExamForgeTheme
import com.example.ui.viewmodel.ExamForgeViewModel

object Routes {
    const val DASHBOARD = "dashboard"
    const val LIBRARY = "library"
    const val ANALYSIS = "analysis"
    const val BUILDER = "builder"
    const val RESULTS = "results"
    const val EXAM_RUNNER = "exam_runner"
    const val REVIEW = "question_review"
    const val ENGINE_HUB = "engine_hub"
}

private data class NavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

private val primaryTabs = listOf(
    NavTab(Routes.DASHBOARD, "Dashboard", Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
    NavTab(Routes.LIBRARY, "Library", Icons.AutoMirrored.Filled.MenuBook, Icons.AutoMirrored.Outlined.MenuBook),
    NavTab(Routes.ANALYSIS, "Analysis", Icons.Filled.Hub, Icons.Outlined.Hub),
    NavTab(Routes.BUILDER, "Builder", Icons.Filled.Build, Icons.Outlined.Build),
    NavTab(Routes.RESULTS, "Results", Icons.Filled.Analytics, Icons.Outlined.Analytics),
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: ExamForgeViewModel = viewModel()
            val themeMode by vm.themeMode.collectAsStateWithLifecycle()
            val directionMode by vm.directionMode.collectAsStateWithLifecycle()
            val darkTheme = when (themeMode) {
                AppThemeMode.SYSTEM -> isSystemInDarkTheme()
                AppThemeMode.LIGHT -> false
                AppThemeMode.DARK -> true
            }
            val layoutDir = when (directionMode) {
                AppLayoutDirectionMode.RTL -> LayoutDirection.Rtl
                AppLayoutDirectionMode.LTR -> LayoutDirection.Ltr
                AppLayoutDirectionMode.AUTO -> LocalLayoutDirection.current
            }
            ExamForgeTheme(darkTheme = darkTheme, layoutDirection = layoutDir) {
                ExamForgeAppRoot(vm = vm)
            }
        }
    }
}

@Composable
private fun ExamForgeAppRoot(vm: ExamForgeViewModel) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: Routes.DASHBOARD

    val textbooks by vm.textbooks.collectAsStateWithLifecycle()
    val exams by vm.exams.collectAsStateWithLifecycle()
    val allConcepts by vm.allConcepts.collectAsStateWithLifecycle()
    val allQuestions by vm.allQuestions.collectAsStateWithLifecycle()
    val validationLogs by vm.validationLogs.collectAsStateWithLifecycle()
    val selectedTextbookId by vm.selectedTextbookId.collectAsStateWithLifecycle()
    val selectedChapters by vm.selectedChapters.collectAsStateWithLifecycle()
    val selectedPages by vm.selectedPages.collectAsStateWithLifecycle()
    val selectedConcepts by vm.selectedConcepts.collectAsStateWithLifecycle()
    val selectedEdges by vm.selectedEdges.collectAsStateWithLifecycle()
    val activeExam by vm.activeExam.collectAsStateWithLifecycle()
    val activeQuestions by vm.activeQuestions.collectAsStateWithLifecycle()
    val processing by vm.processing.collectAsStateWithLifecycle()
    val bannerMessage by vm.bannerMessage.collectAsStateWithLifecycle()
    val pendingOcr by vm.pendingOcr.collectAsStateWithLifecycle()
    val hardware by vm.hardwareProfile.collectAsStateWithLifecycle()
    val selfTest by vm.selfTestSummary.collectAsStateWithLifecycle()
    val logs by vm.diagnosticLogs.collectAsStateWithLifecycle()
    val themeMode by vm.themeMode.collectAsStateWithLifecycle()
    val directionMode by vm.directionMode.collectAsStateWithLifecycle()
    val localModelName by vm.localModelName.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(bannerMessage) {
        bannerMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            vm.clearBanner()
        }
    }

    val showChrome = currentRoute in primaryTabs.map { it.route }

    fun switchTab(route: String) {
        navController.navigate(route) {
            popUpTo(Routes.DASHBOARD) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 720.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (showChrome && !useRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface,
                    ) {
                        primaryTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { switchTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    indicatorColor = AcademicTeal.copy(alpha = 0.16f),
                                    selectedIconColor = AcademicTeal,
                                    selectedTextColor = AcademicTeal,
                                ),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (showChrome && useRail) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight(),
                        containerColor = MaterialTheme.colorScheme.surface,
                    ) {
                        primaryTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { switchTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label) },
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    NavHost(navController = navController, startDestination = Routes.DASHBOARD) {
                        composable(Routes.DASHBOARD) {
                            DashboardScreen(
                                textbooks = textbooks,
                                exams = exams,
                                highValueConceptCount = allConcepts.count { it.importanceScore >= 4 },
                                onNavigateToLibrary = { switchTab(Routes.LIBRARY) },
                                onNavigateToBuilder = { switchTab(Routes.BUILDER) },
                                onNavigateToAnalysis = { switchTab(Routes.ANALYSIS) },
                                onOpenEngineHub = { navController.navigate(Routes.ENGINE_HUB) },
                                onLoadCorpus = { vm.loadTestCorpus() },
                                onStartExam = { id ->
                                    vm.openExam(id)
                                    navController.navigate(Routes.EXAM_RUNNER)
                                },
                                onReviewExam = { id ->
                                    vm.openExam(id)
                                    navController.navigate(Routes.REVIEW)
                                },
                            )
                        }

                        composable(Routes.LIBRARY) {
                            LibraryScreen(
                                textbooks = textbooks,
                                selectedTextbookId = selectedTextbookId,
                                chapters = selectedChapters,
                                pages = selectedPages,
                                pendingOcr = pendingOcr,
                                onSelectTextbook = vm::selectTextbook,
                                onImportPdf = vm::importPdfFromUri,
                                onImportImage = vm::importPageImageFromUri,
                                onPasteTextbook = vm::importTextDocument,
                                onLoadCorpus = vm::loadTestCorpus,
                                onDeleteTextbook = vm::deleteTextbook,
                                onDismissOcr = vm::dismissPendingOcr,
                                onNavigateToAnalysis = { switchTab(Routes.ANALYSIS) },
                            )
                        }

                        composable(Routes.ANALYSIS) {
                            AnalysisScreen(
                                textbooks = textbooks,
                                selectedTextbookId = selectedTextbookId,
                                chapters = selectedChapters,
                                concepts = selectedConcepts,
                                edges = selectedEdges,
                                onSelectTextbook = vm::selectTextbook,
                                onNavigateToLibrary = { switchTab(Routes.LIBRARY) },
                            )
                        }

                        composable(Routes.BUILDER) {
                            ExamBuilderScreen(
                                textbooks = textbooks,
                                selectedTextbookId = selectedTextbookId,
                                chapters = selectedChapters,
                                onSelectTextbook = vm::selectTextbook,
                                onGenerateExam = { cfg ->
                                    vm.generateAndSaveExam(cfg) { _ ->
                                        navController.navigate(Routes.EXAM_RUNNER)
                                    }
                                },
                                onNavigateToLibrary = { switchTab(Routes.LIBRARY) },
                            )
                        }

                        composable(Routes.RESULTS) {
                            ResultsAnalyticsScreen(
                                exams = exams,
                                allQuestions = allQuestions,
                                validationLogs = validationLogs,
                                onOpenExam = { id ->
                                    vm.openExam(id)
                                    navController.navigate(Routes.EXAM_RUNNER)
                                },
                                onReviewExam = { id ->
                                    vm.openExam(id)
                                    navController.navigate(Routes.REVIEW)
                                },
                            )
                        }

                        composable(Routes.EXAM_RUNNER) {
                            ExamRunnerScreen(
                                exam = activeExam,
                                questions = activeQuestions,
                                onMarkInProgress = vm::markExamInProgress,
                                onSaveAnswer = vm::saveAnswer,
                                onToggleReviewFlag = vm::toggleMarkForReview,
                                onSubmitExam = { examId, spent ->
                                    vm.submitExam(examId, spent) {
                                        navController.navigate(Routes.REVIEW) {
                                            popUpTo(Routes.EXAM_RUNNER) { inclusive = true }
                                        }
                                    }
                                },
                                onExit = { navController.popBackStack() },
                            )
                        }

                        composable(Routes.REVIEW) {
                            QuestionReviewScreen(
                                exam = activeExam,
                                questions = activeQuestions,
                                onReportQuestion = vm::reportQuestion,
                                onRetakeExam = { id ->
                                    vm.openExam(id)
                                    navController.navigate(Routes.EXAM_RUNNER) {
                                        popUpTo(Routes.REVIEW) { inclusive = true }
                                    }
                                },
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(Routes.ENGINE_HUB) {
                            OfflineEngineHubScreen(
                                hardware = hardware,
                                themeMode = themeMode,
                                directionMode = directionMode,
                                localModelName = localModelName,
                                selfTest = selfTest,
                                logs = logs,
                                onChangeTheme = vm::setThemeMode,
                                onChangeDirection = vm::setDirectionMode,
                                onRegisterModelUri = vm::registerLocalModelUri,
                                onClearModel = vm::clearLocalModel,
                                onRunSelfTest = vm::runSelfTest,
                                onBack = { navController.popBackStack() },
                            )
                        }
                    }
                }
            }
        }

        // Global Offline Pipeline Processing Overlay
        AnimatedVisibility(
            visible = processing.isBusy,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.45f))
                    .windowInsetsPadding(WindowInsets.safeDrawing),
                contentAlignment = Alignment.Center,
            ) {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, AcademicTeal.copy(alpha = 0.5f)),
                ) {
                    Row(
                        modifier = Modifier.padding(22.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        CircularProgressIndicator(color = AcademicTeal, modifier = Modifier.size(32.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(processing.title, style = MaterialTheme.typography.titleMedium)
                            Text(
                                processing.detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}
