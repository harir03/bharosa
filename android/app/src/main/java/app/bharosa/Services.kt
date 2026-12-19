package app.bharosa

import android.content.Context

/**
 * System services without nullable noise. Context.getSystemService(Class) is
 * annotated @Nullable, so a bare call does not compile as a non-null value.
 * Every service used here exists on every phone Bharosa supports (minSdk 29),
 * so a missing one is a real error and fails loudly.
 */
inline fun <reified T : Any> Context.service(): T =
    getSystemService(T::class.java) ?: error("System service ${T::class.java.simpleName} is missing")
