package com.besha.recallai.feature.collections.presentation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.besha.recallai.feature.collections.presentation.detail.CollectionDetailRoot
import com.besha.recallai.feature.collections.presentation.list.CollectionsRoot
import kotlinx.serialization.Serializable

/** All collections (design `Collections`, Tags hidden). [createNew] opens the "New collection" dialog. */
@Serializable
data class CollectionsRoute(val createNew: Boolean = false)

/** One collection: its documents, Add documents, Ask and Search on it. */
@Serializable
data class CollectionDetailRoute(val collectionId: String)

/** Must match the property names above: type-safe navigation keys arguments by them. */
internal const val ARG_CREATE_NEW = "createNew"
internal const val ARG_COLLECTION_ID = "collectionId"

/**
 * [onOpenCollection] opens [CollectionDetailRoute]; [onOpenDocument] opens Detail, [onAsk] and [onSearch] switch
 * to the Ask and Search tabs scoped to the collection (other features). All wired in :app.
 */
fun NavGraphBuilder.collectionsGraph(
    onBack: () -> Unit,
    onOpenCollection: (collectionId: String) -> Unit,
    onOpenDocument: (documentId: String) -> Unit,
    onAsk: (collectionId: String) -> Unit,
    onSearch: (collectionId: String) -> Unit,
) {
    composable<CollectionsRoute> {
        CollectionsRoot(onBack = onBack, onOpenCollection = onOpenCollection)
    }
    composable<CollectionDetailRoute> { entry ->
        val collectionId = entry.toRoute<CollectionDetailRoute>().collectionId
        CollectionDetailRoot(
            onBack = onBack,
            onOpenDocument = onOpenDocument,
            onAsk = { onAsk(collectionId) },
            onSearch = { onSearch(collectionId) },
        )
    }
}
