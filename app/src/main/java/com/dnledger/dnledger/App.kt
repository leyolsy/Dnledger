package com.dnledger.dnledger

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.dnledger.dnledger.ui.features.home.HomeScreen
import com.dnledger.dnledger.ui.features.ledger.AddStudentScreen
import com.dnledger.dnledger.ui.features.ledger.StudentDetailScreen
import com.dnledger.dnledger.ui.features.ledger.StudentListScreen
import com.dnledger.dnledger.ui.features.personal.PersonalListScreen
import com.dnledger.dnledger.ui.features.settings.AppThemeMode
import com.dnledger.dnledger.ui.features.settings.SettingsScreen
import com.dnledger.dnledger.ui.feedback.SuccessOverlayHost
import com.dnledger.dnledger.ui.feedback.rememberSuccessOverlay
import com.dnledger.dnledger.ui.navigation.AddStudentRoute
import com.dnledger.dnledger.ui.navigation.BottomNavBar
import com.dnledger.dnledger.ui.navigation.NavItem
import com.dnledger.dnledger.ui.navigation.StudentDetailRoute
import com.dnledger.dnledger.ui.navigation.TabsRoute
import com.dnledger.dnledger.ui.theme.DNledgerTheme
import com.dnledger.dnledger.ui.theme.spacing

@Composable
fun DNledgerApp(container: AppContainer) {
    val settingsState by container.settingsViewModel.uiState.collectAsStateWithLifecycle()
    DNledgerTheme(darkTheme = settingsState.themeMode == AppThemeMode.DARK) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.surface,
        ) {
            AppShell(container)
        }
    }
}

@Composable
private fun AppShell(container: AppContainer) {
    val overlay = rememberSuccessOverlay()
    val navController = rememberNavController()
    val rootSnackbarScope = rememberCoroutineScope()
    val rootSnackbar = remember { SnackbarHostState() }
    var pendingRecordStudentId by remember { mutableStateOf<String?>(null) }

    Box(modifier = Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = TabsRoute,
        ) {
            composable<TabsRoute> {
                TabsScreen(
                    container = container,
                    rootSnackbar = rootSnackbar,
                    pendingRecordStudentId = pendingRecordStudentId,
                    onPendingRecordStudentConsumed = { pendingRecordStudentId = null },
                    onOpenAddStudent = {
                        navController.navigate(AddStudentRoute())
                    },
                    onOpenAddStudentForRecord = {
                        navController.navigate(AddStudentRoute(forRecord = true))
                    },
                    onOpenStudentDetail = { studentId ->
                        navController.navigate(StudentDetailRoute(studentId))
                    },
                )
            }

            composable<StudentDetailRoute> { entry ->
                val route = entry.toRoute<StudentDetailRoute>()
                StudentDetailScreen(
                    studentId = route.studentId,
                    container = container,
                    overlay = overlay,
                    onBack = { navController.popBackStack() },
                )
            }

            composable<AddStudentRoute> { entry ->
                val route = entry.toRoute<AddStudentRoute>()
                AddStudentScreen(
                    container = container,
                    rootSnackbar = rootSnackbar,
                    rootSnackbarScope = rootSnackbarScope,
                    onBack = { navController.popBackStack() },
                    onStudentCreated = { studentId ->
                        if (route.forRecord) {
                            pendingRecordStudentId = studentId
                            navController.popBackStack()
                        } else {
                            navController.navigate(StudentDetailRoute(studentId)) {
                                popUpTo<AddStudentRoute> { inclusive = true }
                            }
                        }
                    },
                    onOpenExistingStudent = { studentId ->
                        navController.navigate(StudentDetailRoute(studentId)) {
                            popUpTo<AddStudentRoute> { inclusive = true }
                        }
                    },
                )
            }
        }

        SuccessOverlayHost(
            state = overlay,
            modifier = Modifier.fillMaxSize(),
        )

        SnackbarHost(
            hostState = rootSnackbar,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = MaterialTheme.spacing.bottomNavSnackbarClearance),
        )
    }
}

@Composable
private fun TabsScreen(
    container: AppContainer,
    rootSnackbar: SnackbarHostState,
    pendingRecordStudentId: String?,
    onPendingRecordStudentConsumed: () -> Unit,
    onOpenAddStudent: () -> Unit,
    onOpenAddStudentForRecord: () -> Unit,
    onOpenStudentDetail: (String) -> Unit,
) {
    var currentTab by rememberSaveable { mutableStateOf(NavItem.HOME) }
    var tabHistory by rememberSaveable { mutableStateOf(listOf(NavItem.HOME)) }

    fun selectTab(target: NavItem) {
        if (currentTab == target) return
        tabHistory = tabHistory.filter { it != target } + target
        currentTab = target
    }

    BackHandler(enabled = currentTab != NavItem.HOME) {
        val popped = tabHistory.dropLast(1)
        if (popped.isEmpty()) {
            currentTab = NavItem.HOME
            tabHistory = listOf(NavItem.HOME)
        } else {
            tabHistory = popped
            currentTab = popped.last()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when (currentTab) {
            NavItem.HOME -> HomeScreen(
                container = container,
                rootSnackbar = rootSnackbar,
                pendingRecordStudentId = pendingRecordStudentId,
                onPendingRecordStudentConsumed = onPendingRecordStudentConsumed,
                onNavigateToPersonal = { selectTab(NavItem.PERSONAL) },
                onNavigateToStudents = { selectTab(NavItem.STUDENTS) },
                onOpenAddStudentForRecord = onOpenAddStudentForRecord,
                onOpenStudentDetail = onOpenStudentDetail,
            )

            NavItem.STUDENTS -> StudentListScreen(
                container = container,
                onOpenStudentDetail = onOpenStudentDetail,
                onAddStudent = onOpenAddStudent,
            )

            NavItem.PERSONAL -> PersonalListScreen(
                container = container,
                rootSnackbar = rootSnackbar,
            )

            NavItem.SETTINGS -> SettingsScreen(
                container = container,
                rootSnackbar = rootSnackbar,
            )
        }

        BottomNavBar(
            current = currentTab,
            onTabSelected = ::selectTab,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}
