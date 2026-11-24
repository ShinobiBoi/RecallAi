package com.besha.recallai.core.domain.util

import javax.inject.Qualifier

/** Qualifier for injected coroutine dispatchers. Inject one only where blocking work switches threads. */
@Qualifier
@Retention(AnnotationRetention.RUNTIME)
annotation class Dispatcher(val dispatcher: AppDispatchers)

enum class AppDispatchers { Default, IO }
