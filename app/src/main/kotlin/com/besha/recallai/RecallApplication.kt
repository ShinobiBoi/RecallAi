package com.besha.recallai

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

/** Hilt collects every @InstallIn module from the modules :app depends on; nothing is registered here. */
@HiltAndroidApp
class RecallApplication : Application()
