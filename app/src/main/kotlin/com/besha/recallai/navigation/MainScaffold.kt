package com.besha.recallai.navigation

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.besha.recallai.R
import com.besha.recallai.core.designsystem.theme.RecallIcons
import com.besha.recallai.feature.ask.presentation.AskRoute
import com.besha.recallai.feature.ask.presentation.DocumentChatRoute
import com.besha.recallai.feature.ask.presentation.askGraph
import com.besha.recallai.feature.collections.presentation.CollectionDetailRoute
import com.besha.recallai.feature.collections.presentation.CollectionsRoute
import com.besha.recallai.feature.collections.presentation.collectionsGraph
import com.besha.recallai.feature.detail.presentation.DetailRoute
import com.besha.recallai.feature.detail.presentation.detailGraph
import com.besha.recallai.feature.library.presentation.LibraryRoute
import com.besha.recallai.feature.library.presentation.libraryGraph
import com.besha.recallai.feature.profile.presentation.ProfileRoute
import com.besha.recallai.feature.profile.presentation.profileGraph
import com.besha.recallai.feature.search.presentation.SearchRoute
import com.besha.recallai.feature.search.presentation.searchGraph
import com.besha.recallai.feature.viewer.presentation.ViewerRoute
import com.besha.recallai.feature.viewer.presentation.viewerGraph
import kotlin.reflect.KClass

private enum class TopLevelTab(
    val route: Any,
    val routeClass: KClass<*>,
    @param:StringRes val label: Int,
    val icon: ImageVector,
) {
    // The design marks the selected tab with the tonal pill, not a filled icon variant.
    Library(LibraryRoute, LibraryRoute::class, R.string.tab_library, RecallIcons.Library),
    Search(SearchRoute(), SearchRoute::class, R.string.tab_search, RecallIcons.Search),
    Ask(AskRoute(), AskRoute::class, R.string.tab_ask, RecallIcons.Chat),
    Profile(ProfileRoute, ProfileRoute::class, R.string.tab_profile, RecallIcons.User),
}

/** Signed-in shell: 4-tab bottom navigation (design/screens/Nav.html, Study tab hidden for the MVP). */
@Composable
fun MainScaffold(modifier: Modifier = Modifier) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val isSelected: (TopLevelTab) -> Boolean = { tab ->
        currentDestination?.hierarchy?.any { it.hasRoute(tab.routeClass) } == true
    }
    // Pushed screens such as Detail cover the whole window, like the design (no nav bar there).
    val showNavigationBar = currentDestination == null || TopLevelTab.entries.any(isSelected)

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (showNavigationBar) {
                RecallNavigationBar(
                    isSelected = isSelected,
                    onSelect = { tab -> navController.navigateToTab(tab) },
                )
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = LibraryRoute,
            // Consumed, so screens' own Scaffolds and imePadding don't add the system bars a second time.
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding),
        ) {
            libraryGraph(
                onSearchClick = { navController.navigateToTab(TopLevelTab.Search) },
                onProfileClick = { navController.navigateToTab(TopLevelTab.Profile) },
                onDocumentClick = { documentId ->
                    navController.navigate(DetailRoute(documentId)) { launchSingleTop = true }
                },
                onCollectionsClick = { navController.navigate(CollectionsRoute()) { launchSingleTop = true } },
                onCollectionClick = { collectionId ->
                    navController.navigate(CollectionDetailRoute(collectionId)) { launchSingleTop = true }
                },
                onNewCollectionClick = {
                    navController.navigate(CollectionsRoute(createNew = true)) { launchSingleTop = true }
                },
            )
            collectionsGraph(
                onBack = { navController.popBackStack() },
                onOpenCollection = { collectionId ->
                    navController.navigate(CollectionDetailRoute(collectionId)) { launchSingleTop = true }
                },
                onOpenDocument = { documentId ->
                    navController.navigate(DetailRoute(documentId)) { launchSingleTop = true }
                },
                // A fresh tab entry scoped to the collection, like "Search everything instead" below.
                onAsk = { collectionId ->
                    navController.navigate(AskRoute(collectionId = collectionId)) {
                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                    }
                },
                onSearch = { collectionId ->
                    navController.navigate(SearchRoute(collectionId = collectionId)) {
                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                    }
                },
            )
            detailGraph(
                onBack = { navController.popBackStack() },
                onOpenPage = { documentId, page -> navController.navigate(ViewerRoute(documentId, page)) },
                onOpenChat = { documentId, question ->
                    navController.navigate(DocumentChatRoute(documentId, question)) { launchSingleTop = true }
                },
            )
            searchGraph(
                onResultClick = { result ->
                    navController.navigate(ViewerRoute(result.documentId, result.page, quote = result.quote))
                },
            )
            askGraph(
                onOpenCitation = { citation ->
                    navController.navigate(
                        ViewerRoute(
                            documentId = citation.documentId,
                            page = citation.page,
                            quote = citation.quote,
                            citationNumber = citation.citationNumber,
                            question = citation.question,
                        ),
                    )
                },
                onSearchEverything = { question ->
                    // A fresh Ask tab entry, so it asks the question in the Everything thread.
                    navController.navigate(AskRoute(question)) {
                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                    }
                },
                onAddDocument = { navController.navigateToTab(TopLevelTab.Library) },
                onBack = { navController.popBackStack() },
            )
            viewerGraph(
                onBack = { navController.popBackStack() },
                onOpenDetails = { documentId ->
                    navController.navigate(DetailRoute(documentId)) { launchSingleTop = true }
                },
            )
            profileGraph()
        }
    }
}

/** Bottom-tab navigation: one copy of each tab, its state saved and restored. */
private fun NavHostController.navigateToTab(tab: TopLevelTab) {
    navigate(tab.route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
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
                icon = { Icon(imageVector = tab.icon, contentDescription = null) },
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
