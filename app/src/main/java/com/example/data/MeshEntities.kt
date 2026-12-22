package com.example.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class MeshNodeRole(val label: String) {
    PRIMARY("Primary Router"),
    NODE("Mesh Node"),
    SPOT("Test Spot")
}

enum class RoomIconKey(val label: String) {
    ROUTER("Router"),
    LIVING("Living"),
    OFFICE("Office"),
    BEDROOM("Bedroom"),
    KITCHEN("Kitchen"),
    HALLWAY("Hallway"),
    BASEMENT("Basement"),
    PATIO("Patio")
}

@Entity(tableName = "mesh_points")
data class MeshPointEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val floorLabel: String = "Main Floor",
    val role: String = MeshNodeRole.SPOT.name,
    val iconKey: String = RoomIconKey.LIVING.name,
    val bssidHint: String? = null,
    val allBssids: String? = null,
    val knownBands: String? = null,
    val positionX: Float = 0.5f,
    val positionY: Float = 0.5f,
    val createdAtMs: Long = System.currentTimeMillis()
) {
    val nodeRole: MeshNodeRole
        get() = MeshNodeRole.entries.firstOrNull { it.name == role } ?: MeshNodeRole.SPOT

    val roomIcon: RoomIconKey
        get() = RoomIconKey.entries.firstOrNull { it.name == iconKey } ?: RoomIconKey.LIVING

    val knownBssids: List<String>
        get() = buildSet {
            bssidHint?.trim()?.takeIf { it.isNotEmpty() }?.uppercase()?.let { add(it) }
            allBssids?.split(",")?.forEach { raw ->
                raw.trim().takeIf { it.isNotEmpty() }?.uppercase()?.let { add(it) }
            }
        }.toList()

    val knownBandList: List<String>
        get() = knownBands?.split(",")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.distinct()
            ?.sortedBy {
                when (it) {
                    "6 GHz" -> 0
                    "5 GHz" -> 1
                    "2.4 GHz" -> 2
                    else -> 3
                }
            }
            .orEmpty()

    fun matchesBssid(candidate: String?): Boolean {
        val clean = candidate?.trim()?.takeIf { it.isNotEmpty() }?.uppercase() ?: return false
        return knownBssids.any { it == clean }
    }
}

@Entity(
    tableName = "speed_test_results",
    foreignKeys = [
        ForeignKey(
            entity = MeshPointEntity::class,
            parentColumns = ["id"],
            childColumns = ["meshPointId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("meshPointId"), Index("timestampMs")]
)
data class SpeedTestResultEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val meshPointId: Long? = null,
    val meshPointNameSnapshot: String? = null,
    val downloadMbps: Double,
    val uploadMbps: Double,
    val pingMs: Double,
    val jitterMs: Double,
    val packetLossPct: Double,
    val rssiDbm: Int?,
    val frequencyMhz: Int?,
    val linkSpeedMbps: Int?,
    val wifiStandard: String?,
    val ssid: String?,
    val bssid: String?,
    val localIp: String?,
    val gatewayIp: String?,
    val networkType: String,
    val testMode: String,
    val timestampMs: Long = System.currentTimeMillis()
)
