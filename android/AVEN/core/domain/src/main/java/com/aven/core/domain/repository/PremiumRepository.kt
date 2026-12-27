package com.aven.core.domain.repository

import com.aven.core.common.result.Resource

/**
 * Server-authoritative premium entitlements. In MVP every flag is off and
 * [hasEntitlement] always returns false; the client never grants itself
 * premium access. See docs/PREMIUM_ROADMAP.md.
 */
interface PremiumRepository {
    suspend fun getEntitlements(): Resource<List<String>>
    suspend fun hasEntitlement(entitlementKey: String): Resource<Boolean>
}
