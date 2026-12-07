package com.pointtracker.online.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PlaceDao {
    @Query("SELECT * FROM saved_places ORDER BY createdAtMs DESC")
    fun flow(): Flow<List<SavedPlace>>

    @Query("SELECT * FROM saved_places ORDER BY createdAtMs DESC")
    suspend fun allOnce(): List<SavedPlace>

    @Query("SELECT * FROM saved_places WHERE id = :id")
    suspend fun byId(id: Long): SavedPlace?

    @Insert
    suspend fun insert(place: SavedPlace): Long

    @Update
    suspend fun update(place: SavedPlace)

    @Delete
    suspend fun delete(place: SavedPlace)

    @Query("DELETE FROM saved_places")
    suspend fun clear()

    @Query("SELECT COUNT(*) FROM saved_places")
    suspend fun count(): Int
}

@Dao
interface SettingsDao {
    @Query("SELECT * FROM user_settings WHERE id = 1")
    fun flow(): Flow<UserSettings?>

    @Query("SELECT * FROM user_settings WHERE id = 1")
    suspend fun get(): UserSettings?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(settings: UserSettings)
}
