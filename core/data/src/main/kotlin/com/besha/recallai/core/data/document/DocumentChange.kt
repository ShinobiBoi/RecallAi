package com.besha.recallai.core.data.document

/** One Realtime event on the user's `documents` rows. */
internal sealed interface DocumentChange {
    data class Updated(val row: DocumentDto) : DocumentChange

    /** An insert or delete: the caller refreshes the whole list. */
    data object Other : DocumentChange
}
