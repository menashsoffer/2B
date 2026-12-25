package com.menash.myself.feature.money.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.menash.myself.R
import com.menash.myself.core.designsystem.component.Chip
import com.menash.myself.core.designsystem.component.ChipVariant
import com.menash.myself.core.designsystem.component.EmptyState
import com.menash.myself.core.designsystem.component.FloatingNavBarDefaults
import com.menash.myself.core.designsystem.component.LoadingState
import com.menash.myself.core.designsystem.component.LocalExpandOrigin
import com.menash.myself.core.designsystem.theme.Motion
import com.menash.myself.core.designsystem.theme.Spacing
import com.menash.myself.core.designsystem.theme.appColors
import com.menash.myself.feature.money.MoneyScreenState
import com.menash.myself.feature.money.MonthRowKind

/** One month, opened from the hub. */
const val MoneyTabMonth = 0

/** The hub: what there is, the newest month and a tile for every area. The money tab opens on it. */
const val MoneyTabBigPicture = 1

@Composable
fun MoneyContent(
    state: MoneyScreenState,
    selectedTab: Int,
    expanded: Set<MonthRowKind>,
    actions: MoneyActions,
    modifier: Modifier = Modifier,
    scrollToTop: Int = 0,
) {
    val colors = MaterialTheme.appColors
    val scroll = rememberScrollState()
    LaunchedEffect(scrollToTop, selectedTab) { if (scrollToTop > 0) scroll.scrollTo(0) }
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .verticalScroll(scroll)
            .padding(FloatingNavBarDefaults.contentPadding())
            .padding(start = Spacing.s16, end = Spacing.s16, top = Spacing.s8)
            .testTag("money_content"),
        verticalArrangement = Arrangement.spacedBy(Spacing.s16),
    ) {
        MoneyHeader(month = selectedTab == MoneyTabMonth, actions)
        val money = state.money
        when {
            money == null -> LoadingState(modifier = Modifier.fillMaxWidth())
            !state.data.householdReady -> EmptyState(
                title = stringResource(R.string.money_no_household),
                icon = Icons.Outlined.AccountBalanceWallet,
                testTag = "money_no_household",
            )
            else -> {
                val duration = Motion.duration(Motion.medium)
                val origin = LocalExpandOrigin.current
                AnimatedContent(
                    targetState = selectedTab,
                    transitionSpec = {
                        if (targetState == MoneyTabMonth) Motion.growFrom(origin.transform, duration) togetherWith Motion.fadeOut(duration)
                        else Motion.fadeIn(duration) togetherWith Motion.shrinkTo(origin.transform, duration)
                    },
                    label = "money_tabs",
                ) { tab ->
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (tab == MoneyTabBigPicture) HubContent(money.bigPicture, actions)
                        else MonthContent(money, state.months, expanded, actions, state.tasks, state.historyMonths)
                    }
                }
            }
        }
    }
}

@Composable
fun UsdMissingChip() {
    Chip(
        text = stringResource(R.string.money_usd_missing),
        variant = ChipVariant.Warning,
        leadingIcon = Icons.Outlined.Warning,
        modifier = Modifier.testTag("money_usd_missing"),
    )
}
