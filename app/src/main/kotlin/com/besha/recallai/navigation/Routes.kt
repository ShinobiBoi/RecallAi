package com.besha.recallai.navigation

import kotlinx.serialization.Serializable

// Tabs whose features don't exist yet. Each moves into its own :feature module with its milestone
// (Search in M5, Ask in M6). Library and Profile routes live in their feature modules.
@Serializable data object SearchRoute
@Serializable data object AskRoute
