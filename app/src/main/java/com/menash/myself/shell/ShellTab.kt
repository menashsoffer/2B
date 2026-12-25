package com.menash.myself.shell

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.ui.graphics.vector.ImageVector
import com.menash.myself.BuildConfig
import com.menash.myself.R

object ShellRoute {
    const val Home = "home"
    const val Money = "money"
    const val Hours = "hours"
    const val Learning = "learning"
    const val Life = "life"
    const val Me = "me"
    const val Dreams = "dreams"
    const val Shopping = "shopping"
    const val Tracking = "tracking"
    const val LegacyHome = "legacy_home"
    const val Tasks = "tasks"
    const val DreamsLegacy = "dreams_legacy"
    const val More = "more"
    const val Inbox = "inbox"
    const val Fitness = "fitness"
    const val Calendar = "calendar"
    const val Catalog = "catalog"
    const val Household = "household"
}

data class ShellTab(
    val route: String,
    val labelRes: Int,
    val icon: ImageVector,
    val testTag: String,
)

/**
 * The bar: בית · כסף · שעות · למידה · אני. חיים (old tasks, dreams, fitness, calendar) left the bar on
 * 25/12/2026 to make room for למידה; debug builds still register its routes until they are deleted.
 */
fun shellTabsFor(debug: Boolean): List<ShellTab> = listOfNotNull(
    ShellTab(ShellRoute.Home, R.string.nav_home, Icons.Outlined.Home, "nav_home"),
    ShellTab(ShellRoute.Money, R.string.nav_money, Icons.Outlined.AccountBalanceWallet, "nav_money"),
    ShellTab(ShellRoute.Hours, R.string.nav_hours, Icons.Outlined.Schedule, "nav_hours"),
    ShellTab(ShellRoute.Learning, R.string.nav_learning, Icons.Outlined.School, "nav_learning"),
    ShellTab(ShellRoute.Me, R.string.nav_me, Icons.Outlined.Person, "nav_me"),
)

val shellTabs = shellTabsFor(BuildConfig.DEBUG)

val shellTabRoutes = shellTabs.map { tab -> tab.route }.toSet()

/** The old empty tabs. Off the bar; debug builds still register them as routes. */
val placeholderTabs: List<ShellTab> = listOf(
    ShellTab(ShellRoute.Dreams, R.string.nav_dreams, Icons.Outlined.StarOutline, "nav_dreams"),
    ShellTab(ShellRoute.Shopping, R.string.nav_shopping, Icons.Outlined.ShoppingBag, "nav_shopping"),
    ShellTab(ShellRoute.Tracking, R.string.nav_tracking, Icons.Outlined.BarChart, "nav_tracking"),
)
