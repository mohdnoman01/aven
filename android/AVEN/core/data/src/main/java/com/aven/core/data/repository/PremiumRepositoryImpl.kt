package com.aven.core.data.repository

import com.aven.core.common.result.Resource
import com.aven.core.data.error.toAppError
import com.aven.core.domain.repository.PremiumRepository
import com.aven.core.network.supabase.SupabasePremiumDataSource
import javax.inject.Inject
import kotlinx.coroutines.CancellationException

class PremiumRepositoryImpl @Inject constructor(
    private val dataSource: SupabasePremiumDataSource
) : PremiumRepository {

    override suspend fun getEntitlements(): Resource<List<String>> = guard {
        Resource.Success(dataSource.getActiveEntitlementKeys())
    }

    override suspend fun hasEntitlement(entitlementKey: String): Resource<Boolean> = guard {
        Resource.Success(dataSource.hasEntitlement(entitlementKey))
    }

    private suspend fun <T> guard(block: suspend () -> Resource<T>): Resource<T> = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Resource.Error(e.toAppError())
    }
}
