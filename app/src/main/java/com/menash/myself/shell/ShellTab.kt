package com.menash.myself.shell

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.ui.graphics.vector.ImageVector
import com.menash.myself.R

object ShellRoute {
    const val Home = "home"
    const val Money = "money"
    const val Me = "me"
    const val Household = "household"
}

data class ShellTab(
    val route: String,
    val labelRes: Int,
    val icon: ImageVector,
    val testTag: String,
)

/** The bar: בית · כסף · אני. */
val shellTabs: List<ShellTab> = listOf(
    ShellTab(ShellRoute.Home, R.string.nav_home, Icons.Outlined.Home, "nav_home"),
    ShellTab(ShellRoute.Money, R.string.nav_money, Icons.Outlined.AccountBalanceWallet, "nav_money"),
    ShellTab(ShellRoute.Me, R.string.nav_me, Icons.Outlined.Person, "nav_me"),
)

val shellTabRoutes = shellTabs.map { tab -> tab.route }.toSet()
