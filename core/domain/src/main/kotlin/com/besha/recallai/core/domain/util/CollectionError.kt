package com.besha.recallai.core.domain.util

/** Why a collection name can't be used (M7). */
enum class CollectionNameError : Error {
    EMPTY,
    TOO_LONG,

    /** Another collection of this user already has this name (ignoring case). */
    DUPLICATE,
}

/** A collection write fails on its name or on the network. */
sealed interface CollectionError : Error {
    data class Name(val error: CollectionNameError) : CollectionError
    data class Data(val error: DataError.Network) : CollectionError
}
