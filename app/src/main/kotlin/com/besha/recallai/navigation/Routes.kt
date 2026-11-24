package com.besha.recallai.navigation

import kotlinx.serialization.Serializable

// Tabs whose features don't exist yet. Each moves into its own :feature module with its milestone
// (Library in M2, Search in M5, Ask in M6). Profile's route lives in :feature:profile.
@Serializable data object LibraryRoute
@Serializable data object SearchRoute
@Serializable data object AskRoute
