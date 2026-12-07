package com.example.appcrud.ui.navigation

import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.navigation.navDeepLink
import com.example.appcrud.features.auth.domain.model.UserRole
import kotlinx.coroutines.flow.StateFlow
import com.example.appcrud.features.auth.presentation.screens.LoginScreen
import com.example.appcrud.features.auth.presentation.screens.RegisterScreen
import com.example.appcrud.features.auth.presentation.viewmodel.SessionViewModel
import com.example.appcrud.features.contact.presentation.screens.ContactScreen
import com.example.appcrud.features.fefo.presentation.screens.BatchReceptionScreen
import com.example.appcrud.features.fefo.presentation.screens.FefoDashboardScreen
import com.example.appcrud.features.notifications.presentation.screens.NotificationsScreen
import com.example.appcrud.features.shrinkage.presentation.screens.ShrinkageReportScreen
import com.example.appcrud.features.shrinkage.presentation.screens.ShrinkageReviewScreen
import com.example.appcrud.features.staff.presentation.screens.StaffManagementScreen

private const val LOGIN_ROUTE = "login"
private const val REGISTER_ROUTE = "register"
private const val ADMIN_DASHBOARD_ROUTE = "admin/dashboard"
private const val OPERATOR_DASHBOARD_ROUTE = "operador/dashboard"
private const val RECEIVE_BATCH_ROUTE = "lotes/recepcion"
private const val SHRINKAGE_ROUTE = "mermas/reporte/{batchId}"
private const val REVIEW_SHRINKAGE_ROUTE = "mermas/revision"
private const val CONTACT_ROUTE = "contacto"
private const val STAFF_ROUTE = "admin/staff"
private const val NOTIFICATIONS_ROUTE = "notifications"

@Composable
fun AppNavigation(
    deepLink: StateFlow<String?>,
    onDeepLinkHandled: () -> Unit,
    sessionViewModel: SessionViewModel = hiltViewModel(),
) {
    val sessionState by sessionViewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val startDestination = remember {
        sessionState.session?.role?.dashboardRoute() ?: LOGIN_ROUTE
    }
    val currentBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = currentBackStackEntry?.destination?.route.orEmpty()
    val pendingDeepLink by deepLink.collectAsStateWithLifecycle()

    // La notificación puede abrir un destino concreto. El dashboard se resuelve
    // por rol para que un gerente no termine en la pantalla del operador.
    LaunchedEffect(pendingDeepLink) {
        val uri = pendingDeepLink ?: return@LaunchedEffect
        if (uri == "farmastock://dashboard") {
            navController.replaceAll(
                sessionState.session?.role?.dashboardRoute() ?: LOGIN_ROUTE,
            )
        } else {
            navController.handleDeepLink(Intent(Intent.ACTION_VIEW, Uri.parse(uri)))
        }
        onDeepLinkHandled()
    }

    LaunchedEffect(currentRoute, sessionState.session) {
        val isProtectedRoute = currentRoute.startsWith("admin/") ||
            currentRoute.startsWith("operador/") ||
            currentRoute.startsWith("lotes/") ||
            currentRoute.startsWith("mermas/") ||
            currentRoute == CONTACT_ROUTE ||
            currentRoute == NOTIFICATIONS_ROUTE
        val isAdminOnlyRoute = currentRoute == REVIEW_SHRINKAGE_ROUTE ||
            currentRoute == STAFF_ROUTE
        if (sessionState.session == null && isProtectedRoute) {
            navController.replaceAll(LOGIN_ROUTE)
        } else if (isAdminOnlyRoute && sessionState.session?.role != UserRole.ADMIN) {
            // La API también rechaza estas acciones; la navegación no es la seguridad.
            navController.replaceAll(
                sessionState.session?.role?.dashboardRoute() ?: LOGIN_ROUTE,
            )
        }
    }

    NavHost(navController = navController, startDestination = startDestination) {
        composable(LOGIN_ROUTE) {
            LoginScreen(
                viewModel = hiltViewModel(),
                onGoToRegister = { navController.navigate(REGISTER_ROUTE) },
                onLoginSuccess = { role -> navController.replaceAll(role.dashboardRoute()) },
            )
        }
        composable(REGISTER_ROUTE) {
            RegisterScreen(
                viewModel = hiltViewModel(),
                onGoToLogin = { navController.popBackStack() },
                onRegisterSuccess = { role -> navController.replaceAll(role.dashboardRoute()) },
            )
        }
        composable(ADMIN_DASHBOARD_ROUTE) {
            FarmaDashboardDestination(navController)
        }
        composable(
            route = OPERATOR_DASHBOARD_ROUTE,
            deepLinks = listOf(navDeepLink { uriPattern = "farmastock://dashboard" }),
        ) {
            FarmaDashboardDestination(navController)
        }
        composable(RECEIVE_BATCH_ROUTE) {
            BatchReceptionScreen(
                viewModel = hiltViewModel(),
                onNavigateBack = { navController.popBackStack() },
            )
        }
        composable(
            route = "$SHRINKAGE_ROUTE?batchLabel={batchLabel}",
            arguments = listOf(
                navArgument("batchId") { type = NavType.StringType },
                navArgument("batchLabel") {
                    type = NavType.StringType
                    defaultValue = "Lote"
                },
            ),
            deepLinks = listOf(navDeepLink { uriPattern = "farmastock://shrinkage/{batchId}" }),
        ) {
            ShrinkageReportScreen(
                viewModel = hiltViewModel(),
                onNavigateBack = { navController.popBackStack() },
            )
        }
        composable(
            route = REVIEW_SHRINKAGE_ROUTE,
            deepLinks = listOf(navDeepLink { uriPattern = "farmastock://mermas/revision" }),
        ) {
            ShrinkageReviewScreen(
                viewModel = hiltViewModel(),
                onNavigateBack = { navController.popBackStack() },
            )
        }
        composable(
            route = STAFF_ROUTE,
            deepLinks = listOf(navDeepLink { uriPattern = "farmastock://admin/staff" }),
        ) {
            StaffManagementScreen(
                viewModel = hiltViewModel(),
                onNavigateBack = { navController.popBackStack() },
            )
        }
        composable(
            route = NOTIFICATIONS_ROUTE,
            deepLinks = listOf(navDeepLink { uriPattern = "farmastock://notifications" }),
        ) {
            NotificationsScreen(
                viewModel = hiltViewModel(),
                onNavigateBack = { navController.popBackStack() },
                onOpenNotification = { uri ->
                    if (uri == "farmastock://dashboard") {
                        navController.replaceAll(
                            sessionState.session?.role?.dashboardRoute() ?: LOGIN_ROUTE,
                        )
                    } else {
                        navController.handleDeepLink(Intent(Intent.ACTION_VIEW, Uri.parse(uri)))
                    }
                },
            )
        }
        composable(
            route = CONTACT_ROUTE,
            deepLinks = listOf(navDeepLink { uriPattern = "farmastock://contacto" }),
        ) {
            ContactScreen(
                viewModel = hiltViewModel(),
                onNavigateBack = { navController.popBackStack() },
            )
        }
    }
}

@Composable
private fun FarmaDashboardDestination(navController: NavHostController) {
    FefoDashboardScreen(
        viewModel = hiltViewModel(),
        onNavigateToReceiveBatch = { navController.navigate(RECEIVE_BATCH_ROUTE) },
        onNavigateToReportShrinkage = { batchId, batchLabel ->
            navController.navigate("mermas/reporte/$batchId?batchLabel=${Uri.encode(batchLabel)}")
        },
        onNavigateToReviewShrinkage = { navController.navigate(REVIEW_SHRINKAGE_ROUTE) },
        onNavigateToContact = { navController.navigate(CONTACT_ROUTE) },
        onNavigateToStaff = { navController.navigate(STAFF_ROUTE) },
        onNavigateToNotifications = { navController.navigate(NOTIFICATIONS_ROUTE) },
        onLogout = { navController.replaceAll(LOGIN_ROUTE) },
    )
}

private fun UserRole.dashboardRoute(): String = when (this) {
    UserRole.ADMIN -> ADMIN_DASHBOARD_ROUTE
    UserRole.OPERADOR -> OPERATOR_DASHBOARD_ROUTE
}

private fun NavHostController.replaceAll(route: String) {
    navigate(route) {
        popUpTo(0) { inclusive = true }
        launchSingleTop = true
    }
}
