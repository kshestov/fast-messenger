package dev.meloda.fast.data.api.account

import dev.meloda.fast.network.RestApiErrorDomain
import com.slack.eithernet.ApiResult

interface AccountRepository {

    suspend fun setOnline(
        accessToken: String? = null,
        voip: Boolean = false
    ): ApiResult<Int, RestApiErrorDomain>

    /** Puts the user in the blacklist or takes them out of it. */
    suspend fun setBlacklisted(
        userId: Long,
        isBlacklisted: Boolean
    ): ApiResult<Int, RestApiErrorDomain>

    /** Turns the notifications of one chat off for good or back on. */
    suspend fun setMuted(
        peerId: Long,
        isMuted: Boolean
    ): ApiResult<Int, RestApiErrorDomain>

    suspend fun setOffline(
        accessToken: String? = null
    ): ApiResult<Int, RestApiErrorDomain>

    suspend fun registerDevice(
        token: String,
        deviceId: String
    ): ApiResult<Int, RestApiErrorDomain>
}
