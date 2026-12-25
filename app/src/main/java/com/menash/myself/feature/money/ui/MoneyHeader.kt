package com.menash.myself.feature.money.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.menash.myself.R
import com.menash.myself.core.designsystem.component.ScreenHeader
import com.menash.myself.core.designsystem.theme.appColors

/** The title, with what can be done from anywhere in the tab as icons. A [month] was opened from the hub, so it has a way back. */
@Composable
internal fun MoneyHeader(month: Boolean, actions: MoneyActions) {
    val toHub = { actions.onSelectTab(MoneyTabBigPicture) }
    BackHandler(enabled = month && LocalMoneyBackActive.current, onBack = toHub)
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (month) HeaderIcon(Icons.AutoMirrored.Outlined.ArrowBack, R.string.money_back, "money_month_back", toHub)
        ScreenHeader(title = stringResource(if (month) R.string.money_tab_month else R.string.nav_money), modifier = Modifier.weight(1f))
        HeaderIcon(Icons.Outlined.FileUpload, R.string.month_import, "money_import_top", actions.onImport)
        HeaderIcon(Icons.Outlined.Search, R.string.search_open, "money_search", actions.onSearch)
        HeaderIcon(Icons.Outlined.Add, R.string.money_add, "money_add", actions.onAdd)
    }
}

@Composable
internal fun HeaderIcon(icon: ImageVector, label: Int, tag: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.testTag(tag)) {
        Icon(icon, contentDescription = stringResource(label), tint = MaterialTheme.appColors.textPrimary)
    }
}
