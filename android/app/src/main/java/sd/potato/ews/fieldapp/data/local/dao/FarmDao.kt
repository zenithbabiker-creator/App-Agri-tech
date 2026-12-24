package sd.potato.ews.fieldapp.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import sd.potato.ews.fieldapp.data.local.entity.FarmEntity
import sd.potato.ews.fieldapp.domain.model.SyncStatus

@Dao
interface FarmDao {

    @Query(
        """
        SELECT * FROM farms
        WHERE (:stateFilter IS NULL OR state = :stateFilter)
          AND (
            :query = ''
            OR farm_name_or_code LIKE '%' || :query || '%'
            OR short_code LIKE '%' || :query || '%'
            OR COALESCE(farmer_name_or_identifier, '') LIKE '%' || :query || '%'
            OR state LIKE '%' || :query || '%'
            OR locality LIKE '%' || :query || '%'
            OR area_name LIKE '%' || :query || '%'
            OR COALESCE(potato_variety, '') LIKE '%' || :query || '%'
          )
        ORDER BY updated_at DESC
        """
    )
    fun observeFarms(query: String, stateFilter: String?): Flow<List<FarmEntity>>

    @Query("SELECT * FROM farms ORDER BY updated_at DESC")
    suspend fun getAllFarmsOnce(): List<FarmEntity>

    @Query("SELECT * FROM farms WHERE farm_id = :farmId LIMIT 1")
    fun observeFarmById(farmId: String): Flow<FarmEntity?>

    @Query("SELECT * FROM farms WHERE farm_id = :farmId LIMIT 1")
    suspend fun getFarmByIdOnce(farmId: String): FarmEntity?

    @Query("SELECT COUNT(*) FROM farms")
    fun observeFarmsCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertFarm(farm: FarmEntity)

    @Update
    suspend fun updateFarm(farm: FarmEntity)

    @Query("UPDATE farms SET sync_status = :status, updated_at = :updatedAt WHERE farm_id = :farmId")
    suspend fun updateSyncStatus(farmId: String, status: SyncStatus, updatedAt: Long)
}
