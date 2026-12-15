package com.example.luma.ui.app

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.luma.data.local.auth.AuthState
import com.example.luma.ui.components.LumaNavigationBar
import com.example.luma.ui.guardians.GuardiansScreen
import com.example.luma.ui.auth.LoginScreen
import com.example.luma.ui.map.MapScreen
import com.example.luma.ui.settings.SettingsScreen
import com.example.luma.ui.auth.SignUpScreen
import com.example.luma.ui.followSos.FollowSosScreen
import com.example.luma.ui.map.MapViewModel
import com.example.luma.ui.profile.ProfileScreen

@Composable
fun LumaApp(
    appViewModel: AppViewModel = viewModel(factory = AppViewModelFactory),
    mapViewModel: MapViewModel
) {
    val authState by appViewModel.authState.collectAsStateWithLifecycle()
    val pendingInvitationsCount by mapViewModel.pendingInvitationsCount.collectAsStateWithLifecycle()

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val authNavigationKey = when (val state = authState) {
        AuthState.Loading -> "loading"
        AuthState.Unauthenticated -> "unauthenticated"
        is AuthState.Authenticated -> "authenticated:${state.user.documentId}"
        is AuthState.Error -> "error:${state.message}"
    }

    LaunchedEffect(authNavigationKey) {
        when (authState) {
            AuthState.Loading -> {
                navController.navigate("loading") {
                    popUpTo(0) { inclusive = true }
                    launchSingleTop = true
                }
            }

            AuthState.Unauthenticated -> {
                navController.navigate("login") {
                    popUpTo(0) { inclusive = true }
                    launchSingleTop = true
                }
            }

            is AuthState.Authenticated -> {
                navController.navigate("map") {
                    popUpTo(0) { inclusive = true }
                    launchSingleTop = true
                }
            }

            is AuthState.Error -> Unit
        }
    }

    Scaffold(
        bottomBar = {
            if (currentRoute != null && currentRoute != "loading" && currentRoute != "login" && currentRoute != "signup") {
                LumaNavigationBar(
                    currentRoute = currentRoute,
                    onNavigate = { route ->
                        navController.navigate(route) {
                            popUpTo("map") {
                                inclusive = false
                            }
                            launchSingleTop = route != "guardians"
                        }
                    },
                    pendingGuardiansCount = pendingInvitationsCount
                )
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = "loading",
            modifier = Modifier
                .padding(
                    top = innerPadding.calculateTopPadding(),
                    bottom = if (currentRoute == "map") 0.dp else innerPadding.calculateBottomPadding()
                )
                .fillMaxWidth(),
            enterTransition = {
                slideInHorizontally(
                    initialOffsetX = { fullWidth -> fullWidth / 4 },
                    animationSpec = tween(300)
                ) + fadeIn(
                    animationSpec = tween(300)
                )
            },

            exitTransition = {
                slideOutHorizontally(
                    targetOffsetX = { fullWidth -> -fullWidth / 4 },
                    animationSpec = tween(300)
                ) + fadeOut(
                    animationSpec = tween(300)
                )
            },

            popEnterTransition = {
                slideInHorizontally(
                    initialOffsetX = { fullWidth -> -fullWidth / 4 },
                    animationSpec = tween(300)
                ) + fadeIn(
                    animationSpec = tween(300)
                )
            },

            popExitTransition = {
                slideOutHorizontally(
                    targetOffsetX = { fullWidth -> fullWidth / 4 },
                    animationSpec = tween(300)
                ) + fadeOut(
                    animationSpec = tween(300)
                )
            }
        ) {
            composable("loading") {

            }
            composable("login") {
                LoginScreen(
                    onNavigateToSignUp = {
                        navController.navigate("signup")
                    }
                )
            }
            composable("signup") {
                SignUpScreen(
                    onNavigateToLogin = {
                        navController.popBackStack()
                    }
                )
            }
            composable("settings") {
                SettingsScreen()
            }
            composable("map") {
                MapScreen(
                    mapViewModel = mapViewModel,
                    onOpenGuardians = {
                        navController.navigate("guardians") {
                            popUpTo("map") {
                                inclusive = false
                            }
                        }
                    },
                    bottomOverlayPadding = innerPadding.calculateBottomPadding()
                )
            }
            composable("profile") {
                ProfileScreen(
                    onNavigateBack = {
                        navController.popBackStack()
                    }
                )
            }
            composable("guardians") {
                GuardiansScreen(
                    onViewWalk = { walkId ->
                        navController.navigate("followSos/$walkId")
                    },
                    onOpenProfile = {
                        navController.navigate("profile") {
                            launchSingleTop = true
                        }
                    }
                )
            }
            composable(
                "followSos/{walkId}",
                arguments = listOf(
                    navArgument("walkId"){ type = NavType.StringType }
                )
            ){ backStackEntry ->
                val walkId = backStackEntry.arguments?.getString("walkId")

                if (walkId != null){
                    FollowSosScreen(walkId)
                }
            }
        }
    }
}

@Composable
fun LumaAppPreviewScaffold(content: @Composable () -> Unit) {
    Scaffold(
        bottomBar = {
            LumaNavigationBar(
                currentRoute = "",
                onNavigate = {}
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .padding(8.dp)
                .fillMaxWidth()
        ) {
            content()
        }
    }
}
