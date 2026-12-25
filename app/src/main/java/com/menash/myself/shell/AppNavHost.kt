package com.menash.myself.shell

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import com.menash.myself.core.auth.AuthSession
import com.menash.myself.core.designsystem.component.FloatingNavBarDefaults
import com.menash.myself.feature.household.ui.HouseholdScreen

@Composable
fun AppNavHost(
    navController: NavHostController,
    session: AuthSession?,
    onOpenRoute: (String) -> Unit,
    onRequestSignIn: () -> Unit,
    onSignedOut: () -> Unit,
    modifier: Modifier = Modifier,
    screens: ShellScreens = defaultShellScreens(),
) {
    NavHost(
        navController = navController,
        startDestination = ShellRoute.Home,
        modifier = modifier,
    ) {
        navigation(startDestination = "${ShellRoute.Home}/main", route = ShellRoute.Home) {
            composable("${ShellRoute.Home}/main") {
                screens.home(
                    session?.displayName,
                    onOpenRoute,
                    { onOpenRoute(ShellRoute.Me) },
                )
            }
        }
        navigation(startDestination = "${ShellRoute.Money}/main", route = ShellRoute.Money) {
            composable("${ShellRoute.Money}/main") {
                screens.money()
            }
        }
        navigation(startDestination = "${ShellRoute.Hours}/main", route = ShellRoute.Hours) {
            composable("${ShellRoute.Hours}/main") {
                screens.hours()
            }
        }
        navigation(startDestination = "${ShellRoute.Learning}/main", route = ShellRoute.Learning) {
            composable("${ShellRoute.Learning}/main") {
                screens.learning()
            }
        }
        navigation(startDestination = "${ShellRoute.Me}/main", route = ShellRoute.Me) {
            composable("${ShellRoute.Me}/main") {
                screens.me(
                    session,
                    onRequestSignIn,
                    onSignedOut,
                    { onOpenRoute(ShellRoute.Household) },
                )
            }
            composable(ShellRoute.Household) {
                LegacyPage {
                    HouseholdScreen(
                        onBack = { navController.popBackStack() },
                        onSignOut = onSignedOut,
                    )
                }
            }
        }
        composable(RequireSignIn.Route) {
            val closeSignIn: () -> Unit = {
                navController.popBackStack()
                Unit
            }
            val succeed: () -> Unit = {
                navController.previousBackStackEntry
                    ?.savedStateHandle
                    ?.set(RequireSignIn.ResultKey, true)
                navController.popBackStack()
                Unit
            }
            BackHandler(onBack = closeSignIn)
            Box(modifier = Modifier.fillMaxSize().testTag("screen_sign_in")) {
                screens.signIn(succeed, closeSignIn)
            }
        }
    }
}

@Composable
private fun LegacyPage(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(FloatingNavBarDefaults.contentPadding()),
    ) {
        content()
    }
}
