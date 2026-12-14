package io.github.nahaichukplaton.blstats.core.network.http

import okhttp3.Interceptor
import okhttp3.Response

/** Добавляет ко всем запросам `User-Agent: BeatLeaderStatsAndroid/<version>`. */
internal class UserAgentInterceptor(private val userAgent: String) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response =
        chain.proceed(chain.request().newBuilder().header("User-Agent", userAgent).build())
}
