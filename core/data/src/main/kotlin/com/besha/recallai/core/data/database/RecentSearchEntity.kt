package com.besha.recallai.core.data.database

import androidx.room.Entity
import androidx.room.PrimaryKey

/** A recent search query (M5). Device-only: it is never sent to the server and is cleared at sign-out. */
@Entity(tableName = "recent_searches")
internal data class RecentSearchEntity(
    /** Trimmed, single-spaced, lowercase: "Sleep  memory" and "sleep memory" are the same recent. */
    @PrimaryKey val normalized: String,
    /** The query as the user last typed it (trimmed). */
    val query: String,
    val searchedAtMillis: Long,
)
