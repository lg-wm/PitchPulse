package com.pitchpulse.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "cached_fixture_days")
data class CachedFixtureDayEntity(
    @PrimaryKey val dateIso: String,
    val payloadJson: String,
    val hasLive: Boolean,
    val fetchedAtMs: Long,
)

@Entity(tableName = "cached_match_details")
data class CachedMatchDetailEntity(
    @PrimaryKey val matchId: String,
    val payloadJson: String,
    val isImmutable: Boolean,
    val fetchedAtMs: Long,
)

@Entity(tableName = "cached_standings")
data class CachedStandingsEntity(
    @PrimaryKey val leagueKey: String,
    val payloadJson: String,
    val fetchedAtMs: Long,
)

@Entity(tableName = "resolved_leagues")
data class ResolvedLeagueEntity(
    @PrimaryKey val leagueKey: String,
    val goalApiId: String,
    val resolvedName: String,
    val resolvedCountry: String,
    val resolvedAtMs: Long,
)

@Entity(tableName = "favorite_teams")
data class FavoriteTeamEntity(
    @PrimaryKey val teamId: String,
    val teamName: String,
    val shortName: String,
    val leagueKey: String,
    val primaryColorHex: Long,
)

@Entity(tableName = "favorite_leagues")
data class FavoriteLeagueEntity(
    @PrimaryKey val leagueKey: String,
)

@Dao
interface PitchPulseDao {
    @Query("SELECT * FROM cached_fixture_days WHERE dateIso = :dateIso")
    suspend fun getFixtureDay(dateIso: String): CachedFixtureDayEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveFixtureDay(entity: CachedFixtureDayEntity)

    @Query("SELECT * FROM cached_match_details WHERE matchId = :matchId")
    suspend fun getMatchDetail(matchId: String): CachedMatchDetailEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveMatchDetail(entity: CachedMatchDetailEntity)

    @Query("SELECT * FROM cached_standings WHERE leagueKey = :leagueKey")
    suspend fun getStandings(leagueKey: String): CachedStandingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveStandings(entity: CachedStandingsEntity)

    @Query("SELECT * FROM resolved_leagues")
    suspend fun getResolvedLeagues(): List<ResolvedLeagueEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveResolvedLeagues(items: List<ResolvedLeagueEntity>)

    @Query("DELETE FROM resolved_leagues")
    suspend fun clearResolvedLeagues()

    @Query("DELETE FROM cached_fixture_days")
    suspend fun clearFixtureDays()

    @Query("DELETE FROM cached_match_details")
    suspend fun clearMatchDetails()

    @Query("DELETE FROM cached_standings")
    suspend fun clearStandings()

    @Query("SELECT * FROM favorite_teams ORDER BY teamName ASC")
    fun observeFavoriteTeams(): Flow<List<FavoriteTeamEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addFavoriteTeam(team: FavoriteTeamEntity)

    @Query("DELETE FROM favorite_teams WHERE teamId = :teamId")
    suspend fun removeFavoriteTeam(teamId: String)

    @Query("SELECT leagueKey FROM favorite_leagues")
    fun observeFavoriteLeagues(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addFavoriteLeague(league: FavoriteLeagueEntity)

    @Query("DELETE FROM favorite_leagues WHERE leagueKey = :leagueKey")
    suspend fun removeFavoriteLeague(leagueKey: String)
}

@Database(
    entities = [
        CachedFixtureDayEntity::class,
        CachedMatchDetailEntity::class,
        CachedStandingsEntity::class,
        ResolvedLeagueEntity::class,
        FavoriteTeamEntity::class,
        FavoriteLeagueEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class PitchPulseDatabase : RoomDatabase() {
    abstract fun dao(): PitchPulseDao

    companion object {
        @Volatile private var instance: PitchPulseDatabase? = null

        fun getInstance(context: Context): PitchPulseDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    PitchPulseDatabase::class.java,
                    "pitchpulse.db",
                ).fallbackToDestructiveMigration().build().also { instance = it }
            }
    }
}
