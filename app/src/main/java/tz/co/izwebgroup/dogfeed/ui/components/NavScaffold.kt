package tz.co.izwebgroup.dogfeed.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import tz.co.izwebgroup.dogfeed.R

/** Bottom-nav destinations from the mockups, in display order. */
enum class DogFeedTab(val label: String, @DrawableRes val icon: Int) {
    HOME("Home", R.drawable.ic_nav_home),
    PETS("Pets", R.drawable.ic_paw),
    HISTORY("History", R.drawable.ic_nav_history),
    SETTINGS("Settings", R.drawable.ic_nav_settings),
}

/**
 * Top bar + bottom navigation shell shared by every screen. The active tab
 * gets the mockup's treatment: primary icon/label on a primaryContainer pill
 * (M3's NavigationBar indicator, retinted). Tab switching is a callback here;
 * wiring it to Navigation-Compose happens in T0.4.
 */
@Composable
fun DogFeedNavScaffold(
    currentTab: DogFeedTab,
    onTabSelected: (DogFeedTab) -> Unit,
    title: String,
    modifier: Modifier = Modifier,
    topBarActions: @Composable RowScope.() -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(title) },
                actions = topBarActions,
            )
        },
        bottomBar = {
            NavigationBar {
                DogFeedTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = tab == currentTab,
                        onClick = { onTabSelected(tab) },
                        icon = {
                            Icon(
                                painter = painterResource(tab.icon),
                                contentDescription = tab.label,
                            )
                        },
                        label = { Text(tab.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                    )
                }
            }
        },
        floatingActionButton = floatingActionButton,
        content = content,
    )
}
