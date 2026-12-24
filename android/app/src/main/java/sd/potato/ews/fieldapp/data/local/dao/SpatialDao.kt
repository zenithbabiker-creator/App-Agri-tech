package sd.potato.ews.fieldapp.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import sd.potato.ews.fieldapp.data.local.entity.AffectedAreaEntity
import sd.potato.ews.fieldapp.data.local.entity.FarmBoundaryEntity
import sd.potato.ews.fieldapp.domain.model.SyncStatus

@Dao
interface FarmBoundaryDao {

    @Query(
        """
        SELECT * FROM farm_boundaries
        WHERE farm_id = :farmId
        ORDER BY is_current DESC, created_at DESC
        """
    )
    fun observeBoundariesForFarm(farmId: String): Flow<List<FarmBoundaryEntity>>

    @Query("SELECT * FROM farm_boundaries ORDER BY created_at DESC")
    suspend fun getAllBoundariesOnce(): List<FarmBoundaryEntity>

    @Query("SELECT COUNT(*) FROM farm_boundaries WHERE farm_id = :farmId")
    fun observeCountForFarm(farmId: String): Flow<Int>

    @Query(
        """
        SELECT computed_area_hectares FROM farm_boundaries
        WHERE farm_id = :farmId AND is_current = 1 AND computed_area_hectares IS NOT NULL
        ORDER BY created_at DESC
        LIMIT 1
        """
    )
    fun observeLatestAreaForFarm(farmId: String): Flow<Double?>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertBoundary(boundary: FarmBoundaryEntity)

    @Query("UPDATE farm_boundaries SET sync_status = :status, updated_at = :updatedAt WHERE boundary_id = :boundaryId")
    suspend fun updateSyncStatus(boundaryId: String, status: SyncStatus, updatedAt: Long)
}

@Dao
interface AffectedAreaDao {

    @Query(
        """
        SELECT * FROM affected_areas
        WHERE farm_id = :farmId
        ORDER BY recorded_at DESC
        """
    )
    fun observeAffectedAreasForFarm(farmId: String): Flow<List<AffectedAreaEntity>>

    @Query("SELECT * FROM affected_areas ORDER BY recorded_at DESC")
    suspend fun getAllAffectedAreasOnce(): List<AffectedAreaEntity>

    @Query("SELECT COUNT(*) FROM affected_areas WHERE farm_id = :farmId")
    fun observeCountForFarm(farmId: String): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAffectedArea(area: AffectedAreaEntity)

    @Query("UPDATE affected_areas SET sync_status = :status, updated_at = :updatedAt WHERE area_id = :areaId")
    suspend fun updateSyncStatus(areaId: String, status: SyncStatus, updatedAt: Long)
}
