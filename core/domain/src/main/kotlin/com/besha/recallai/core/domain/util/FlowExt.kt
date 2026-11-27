package com.besha.recallai.core.domain.util

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch

/**
 * Runs [sideEffect] for exactly as long as this flow is collected, e.g. keeping data live while a
 * screen's state is observed (`stateIn(WhileSubscribed)` then stops it when the screen goes away).
 */
fun <T> Flow<T>.whileCollected(sideEffect: suspend () -> Unit): Flow<T> = channelFlow {
    launch { sideEffect() }
    collect { send(it) }
}
