package com.example.data

import kotlinx.coroutines.flow.Flow

class MeshRepository(private val dao: MeshDao) {

    val meshPoints: Flow<List<MeshPointEntity>> = dao.observeAllMeshPoints()
    val speedTestResults: Flow<List<SpeedTestResultEntity>> = dao.observeAllResults()

    suspend fun addMeshPoint(point: MeshPointEntity): Long = dao.insertMeshPoint(point)

    suspend fun updateMeshPoint(point: MeshPointEntity) = dao.updateMeshPoint(point)

    suspend fun updateMeshPointPosition(id: Long, x: Float, y: Float) =
        dao.updateMeshPointPosition(id, x.coerceIn(0.08f, 0.92f), y.coerceIn(0.10f, 0.90f))

    suspend fun deleteMeshPoint(point: MeshPointEntity) = dao.deleteMeshPoint(point)

    suspend fun deleteAllMeshPoints() = dao.deleteAllMeshPoints()

    suspend fun reassignResults(fromPointId: Long, toPointId: Long, newName: String) =
        dao.reassignResults(fromPointId, toPointId, newName)

    suspend fun saveResult(result: SpeedTestResultEntity): Long = dao.insertResult(result)

    suspend fun restoreResult(result: SpeedTestResultEntity): Long = dao.insertResult(result)

    suspend fun deleteResult(id: Long) = dao.deleteResultById(id)
}
