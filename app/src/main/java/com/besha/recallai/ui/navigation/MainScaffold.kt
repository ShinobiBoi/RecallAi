package com.besha.recallai.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.LibraryBooks
import androidx.compose.material.icons.automirrored.rounded.LibraryBooks
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.besha.recallai.R
import com.besha.recallai.ui.components.EmptyPlaceholder
import com.besha.recallai.ui.feature.profile.ProfileRoot
import kotlin.reflect.KClass

private enum class TopLevelTab(
    val route: Any,
    val routeClass: KClass<*>,
    @param:StringRes val label: Int,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
) {
    Library(LibraryRoute, LibraryRoute::class, R.string.tab_library, Icons.AutoMirrored.Outlined.LibraryBooks, Icons.AutoMirrored.Rounded.LibraryBooks),
    Search(SearchRoute, SearchRoute::class, R.string.tab_search, Icons.Outlined.Search, Icons.Rounded.Search),
    Ask(AskRoute, AskRoute::class, R.string.tab_ask, Icons.Outlined.ChatBubbleOutline, Icons.Rounded.ChatBubble),
    Profile(ProfileRoute, ProfileRoute::class, R.string.tab_profile, Icons.Outlined.Person, Icons.Rounded.Person),
}

/** Signed-in shell: 4-tab bottom navigation (design/screens/Nav.html, Study tab hidden for the MVP). */
@Composable
fun MainScaffold(modifier: Modifier = Modifier) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            RecallNavigationBar(
                isSelected = { tab -> currentDestination?.hierarchy?.any { it.hasRoute(tab.routeClass) } == true },
                onSelect = { tab ->
                    navController.navigate(tab.route) {
                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
            )
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = LibraryRoute,
            modifier = Modifier.padding(innerPadding),
        ) {
            composable<LibraryRoute> {
                EmptyPlaceholder(
                    icon = Icons.AutoMirrored.Rounded.LibraryBooks,
                    title = stringResource(R.string.library_placeholder_title),
                    body = stringResource(R.string.library_placeholder_body),
                )
            }
            composable<SearchRoute> {
                EmptyPlaceholder(
                    icon = Icons.Rounded.Search,
                    title = stringResource(R.string.search_placeholder_title),
                    body = stringResource(R.string.search_placeholder_body),
                )
            }
            composable<AskRoute> {
                EmptyPlaceholder(
                    icon = Icons.Rounded.ChatBubble,
                    title = stringResource(R.string.ask_placeholder_title),
                    body = stringResource(R.string.ask_placeholder_body),
                )
            }
            composable<ProfileRoute> { ProfileRoot() }
        }
    }
}

@Composable
private fun RecallNavigationBar(
    isSelected: (TopLevelTab) -> Boolean,
    onSelect: (TopLevelTab) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column {
    HorizontalDivider(color = colors.outlineVariant)
    NavigationBar(
        modifier = Modifier.fillMaxWidth(),
        containerColor = colors.surface,
        tonalElevation = 0.dp,
    ) {
        TopLevelTab.entries.forEach { tab ->
            val selected = isSelected(tab)
            NavigationBarItem(
                selected = selected,
                onClick = { onSelect(tab) },
                icon = { Icon(imageVector = if (selected) tab.selectedIcon else tab.icon, contentDescription = null) },
                label = {
                    Text(
                        text = stringResource(tab.label),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = colors.onPrimaryContainer,
                    selectedTextColor = colors.onSurface,
                    indicatorColor = colors.primaryContainer,
                    unselectedIconColor = colors.onSurfaceVariant,
                    unselectedTextColor = colors.onSurfaceVariant,
                ),
            )
        }
    }
    }
}
