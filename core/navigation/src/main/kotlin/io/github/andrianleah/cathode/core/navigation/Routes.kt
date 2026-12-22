package io.github.andrianleah.cathode.core.navigation

import kotlinx.serialization.Serializable

// The pages that others than their own feature open.

/** Where the app starts, and where Back leads from every other section. */
@Serializable
data object HomeRoute

/** Signs in with a phone, then goes back to the page that opened it. */
@Serializable
data object SignInRoute

/** The accounts of this TV. */
@Serializable
data object AccountsRoute
