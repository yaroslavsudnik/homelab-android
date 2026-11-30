package com.homelab.app.navigation

import android.content.res.Configuration
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.homelab.app.R
import com.homelab.core.designsystem.theme.AppSize
import com.homelab.core.designsystem.theme.HomelabTheme

/** The three MVP tabs, in the fixed order from the approved mockup. */
enum class AppTab {
    DASHBOARD,
    CHAT,
    CONNECTION,
}

/**
 * Bottom navigation bar of the app shell. Stateless: the caller owns the selection, so the bar
 * is previewable and knows nothing about the navigation graph.
 */
@Composable
fun AppBottomBar(
    selected: AppTab,
    onSelect: (AppTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    NavigationBar(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        AppTab.entries.forEach { tab ->
            NavigationBarItem(
                selected = tab == selected,
                onClick = { onSelect(tab) },
                modifier = Modifier.defaultMinSize(minHeight = AppSize.minTouchTarget),
                icon = {
                    Icon(
                        imageVector = tab.icon(),
                        contentDescription = null,
                    )
                },
                label = { Text(text = stringResource(tab.labelRes())) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    selectedTextColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            )
        }
    }
}

@StringRes
private fun AppTab.labelRes(): Int = when (this) {
    AppTab.DASHBOARD -> R.string.dashboard_title
    AppTab.CHAT -> R.string.chat_title
    AppTab.CONNECTION -> R.string.connection_tab_title
}

private fun AppTab.icon(): ImageVector = when (this) {
    AppTab.DASHBOARD -> Icons.Outlined.Dashboard
    AppTab.CHAT -> Icons.Outlined.Chat
    AppTab.CONNECTION -> Icons.Outlined.Link
}

@Preview(name = "Bottom bar light", showBackground = true)
@Preview(
    name = "Bottom bar dark",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun AppBottomBarPreview() {
    HomelabTheme {
        AppBottomBar(selected = AppTab.CONNECTION, onSelect = {})
    }
}