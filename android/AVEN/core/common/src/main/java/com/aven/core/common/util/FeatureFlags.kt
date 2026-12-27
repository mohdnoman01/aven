package com.aven.core.common.util

/**
 * Compile-time mirror of the server `premium_*` app_settings flags.
 * ALL false for MVP — premium is architecture-only (no payment UI, no Play
 * Billing). The server flags (app_settings) remain the authority; these
 * constants simply keep premium surfaces out of the build entirely.
 * See docs/PREMIUM_ROADMAP.md.
 */
object FeatureFlags {
    const val PREMIUM_ENABLED: Boolean = false
    const val PREMIUM_PURCHASES_ENABLED: Boolean = false
    const val PREMIUM_THEMES_ENABLED: Boolean = false
    const val PREMIUM_ANALYTICS_ENABLED: Boolean = false
}
