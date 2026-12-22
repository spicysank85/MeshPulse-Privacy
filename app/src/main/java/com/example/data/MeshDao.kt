package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MeshDao {

    @Query("SELECT * FROM mesh_points ORDER BY CASE WHEN role = 'PRIMARY' THEN 0 WHEN role = 'NODE' THEN 1 ELSE 2 END, createdAtMs ASC")
    fun observeAllMeshPoints(): Flow<List<MeshPointEntity>>

    @Query("SELECT * FROM mesh_points WHERE id = :id")
    suspend fun getMeshPointById(id: Long): MeshPointEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMeshPoint(point: MeshPointEntity): Long

    @Update
    suspend fun updateMeshPoint(point: MeshPointEntity)

    @Query("UPDATE mesh_points SET positionX = :x, positionY = :y WHERE id = :id")
    suspend fun updateMeshPointPosition(id: Long, x: Float, y: Float)

    @Delete
    suspend fun deleteMeshPoint(point: MeshPointEntity)

    @Query("DELETE FROM mesh_points")
    suspend fun deleteAllMeshPoints()

    @Query("UPDATE speed_test_results SET meshPointId = :toPointId, meshPointNameSnapshot = :newName WHERE meshPointId = :fromPointId")
    suspend fun reassignResults(fromPointId: Long, toPointId: Long, newName: String)

    @Query("SELECT * FROM speed_test_results ORDER BY timestampMs DESC")
    fun observeAllResults(): Flow<List<SpeedTestResultEntity>>

    @Query("SELECT * FROM speed_test_results WHERE meshPointId = :pointId ORDER BY timestampMs DESC")
    fun observeResultsForPoint(pointId: Long): Flow<List<SpeedTestResultEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertResult(result: SpeedTestResultEntity): Long

    @Query("DELETE FROM speed_test_results WHERE id = :id")
    suspend fun deleteResultById(id: Long)
}
