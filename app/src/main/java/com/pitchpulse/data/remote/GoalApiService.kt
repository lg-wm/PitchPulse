package com.pitchpulse.data.remote

import com.pitchpulse.domain.model.QuotaStatus
import kotlinx.serialization.json.JsonElement
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import java.util.concurrent.TimeUnit

interface GoalApiService {
    @GET("leagues")
    suspend fun getLeagues(
        @Query("search") search: String? = null,
        @Query("limit") limit: Int = 50,
        @Query("offset") offset: Int = 0,
    ): JsonElement

    @GET("leagues/{id}/fixtures")
    suspend fun getLeagueFixtures(
        @Path("id") leagueId: String,
        @Query("limit") limit: Int = 50,
        @Query("offset") offset: Int = 0,
    ): JsonElement

    @GET("leagues/{id}/standings")
    suspend fun getLeagueStandings(
        @Path("id") leagueId: String,
    ): JsonElement

    @GET("leagues/{id}/top-scorers")
    suspend fun getLeagueTopScorers(
        @Path("id") leagueId: String,
        @Query("limit") limit: Int = 25,
    ): JsonElement

    @GET("standings/{leagueId}/zones")
    suspend fun getStandingsZones(
        @Path("leagueId") leagueId: String,
    ): JsonElement

    @GET("fixtures/live")
    suspend fun getLiveFixtures(
        @Query("limit") limit: Int = 100,
    ): JsonElement

    @GET("fixtures/date/{date}")
    suspend fun getFixturesByDate(
        @Path("date") dateIso: String,
        @Query("leagueId") leagueId: String? = null,
        @Query("limit") limit: Int = 100,
        @Query("offset") offset: Int = 0,
    ): JsonElement

    @GET("fixtures/{id}")
    suspend fun getFixtureDetail(
        @Path("id") fixtureId: String,
    ): JsonElement

    @GET("fixtures/{id}/events")
    suspend fun getFixtureEvents(
        @Path("id") fixtureId: String,
    ): JsonElement

    @GET("fixtures/{id}/cards")
    suspend fun getFixtureCards(
        @Path("id") fixtureId: String,
    ): JsonElement

    @GET("fixtures/{id}/substitutions")
    suspend fun getFixtureSubstitutions(
        @Path("id") fixtureId: String,
    ): JsonElement

    @GET("fixtures/{id}/lineups")
    suspend fun getFixtureLineups(
        @Path("id") fixtureId: String,
    ): JsonElement

    @GET("fixtures/{id}/statistics")
    suspend fun getFixtureStatistics(
        @Path("id") fixtureId: String,
    ): JsonElement

    @GET("fixtures/{id}/predictions")
    suspend fun getFixturePredictions(
        @Path("id") fixtureId: String,
    ): JsonElement

    @GET("h2h/{team1Id}/{team2Id}")
    suspend fun getHeadToHead(
        @Path("team1Id") team1Id: String,
        @Path("team2Id") team2Id: String,
    ): JsonElement
}

class AuthAndQuotaInterceptor(
    private val apiKeyProvider: () -> String,
    private val onQuotaUpdated: (QuotaStatus) -> Unit,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val key = apiKeyProvider().trim()
        val request = chain.request().newBuilder().apply {
            header("Accept", "application/json")
            if (key.isNotEmpty()) {
                header("Authorization", "Bearer $key")
            }
        }.build()

        val response = chain.proceed(request)

        val limit = response.header("X-RateLimit-Limit")?.toIntOrNull()
        val remaining = response.header("X-RateLimit-Remaining")?.toIntOrNull()
        val reset = response.header("X-RateLimit-Reset")?.toLongOrNull()
        val type = response.header("X-RateLimit-Type")
        if (limit != null || remaining != null || reset != null) {
            onQuotaUpdated(
                QuotaStatus(
                    limit = limit,
                    remaining = remaining,
                    resetEpochSeconds = reset,
                    windowType = type,
                ),
            )
        }
        return response
    }
}

object GoalApiClientFactory {
    const val BASE_URL = "https://api.goal-api.com/v1/"

    val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    fun create(
        apiKeyProvider: () -> String,
        onQuotaUpdated: (QuotaStatus) -> Unit,
    ): GoalApiService {
        val okHttp = OkHttpClient.Builder()
            .addInterceptor(AuthAndQuotaInterceptor(apiKeyProvider, onQuotaUpdated))
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()

        return Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttp)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(GoalApiService::class.java)
    }
}
