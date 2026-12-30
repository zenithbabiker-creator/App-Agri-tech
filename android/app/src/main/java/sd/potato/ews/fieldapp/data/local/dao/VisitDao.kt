package sd.potato.ews.fieldapp.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import sd.potato.ews.fieldapp.data.local.entity.VisitEntity
import sd.potato.ews.fieldapp.data.local.entity.VisitPhotoEntity
import sd.potato.ews.fieldapp.data.local.entity.VisitSymptomEntity
import sd.potato.ews.fieldapp.domain.model.PhotoSlotType
import sd.potato.ews.fieldapp.domain.model.SyncStatus

@Dao
interface VisitDao {

    @Query(
        """
        SELECT * FROM visits
        WHERE farm_id = :farmId
        ORDER BY visited_at DESC
        """
    )
    fun observeVisitsForFarm(farmId: String): Flow<List<VisitEntity>>

    @Query("SELECT * FROM visits ORDER BY visited_at DESC")
    suspend fun getAllVisitsOnce(): List<VisitEntity>

    @Query("SELECT * FROM visits WHERE visit_id = :visitId LIMIT 1")
    fun observeVisitById(visitId: String): Flow<VisitEntity?>

    @Query("SELECT * FROM visits WHERE visit_id = :visitId LIMIT 1")
    suspend fun getVisitByIdOnce(visitId: String): VisitEntity?

    @Query("SELECT COUNT(*) FROM visits WHERE farm_id = :farmId")
    fun observeCountForFarm(farmId: String): Flow<Int>

    @Query("SELECT MAX(visited_at) FROM visits WHERE farm_id = :farmId")
    fun observeLatestVisitAtForFarm(farmId: String): Flow<Long?>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertVisit(visit: VisitEntity)

    @Update
    suspend fun updateVisit(visit: VisitEntity)

    @Query("UPDATE visits SET sync_status = :status, updated_at = :updatedAt WHERE visit_id = :visitId")
    suspend fun updateSyncStatus(visitId: String, status: SyncStatus, updatedAt: Long)
}

@Dao
interface VisitSymptomDao {

    @Query(
        """
        SELECT * FROM visit_symptoms
        WHERE visit_id = :visitId
        ORDER BY created_at DESC
        """
    )
    fun observeSymptomsForVisit(visitId: String): Flow<List<VisitSymptomEntity>>

    @Query("SELECT * FROM visit_symptoms ORDER BY created_at DESC")
    suspend fun getAllSymptomsOnce(): List<VisitSymptomEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSymptom(symptom: VisitSymptomEntity)

    @Query("UPDATE visit_symptoms SET sync_status = :status, updated_at = :updatedAt WHERE symptom_id = :symptomId")
    suspend fun updateSyncStatus(symptomId: String, status: SyncStatus, updatedAt: Long)
}

@Dao
interface VisitPhotoDao {

    @Query(
        """
        SELECT * FROM visit_photos
        WHERE visit_id = :visitId AND is_active = 1
        ORDER BY slot_type ASC, captured_at DESC
        """
    )
    fun observeActivePhotosForVisit(visitId: String): Flow<List<VisitPhotoEntity>>

    @Query("SELECT * FROM visit_photos ORDER BY captured_at DESC")
    suspend fun getAllPhotosOnce(): List<VisitPhotoEntity>

    @Query(
        """
        SELECT * FROM visit_photos
        WHERE farm_id = :farmId AND is_active = 1
        ORDER BY captured_at DESC
        """
    )
    fun observeActivePhotosForFarm(farmId: String): Flow<List<VisitPhotoEntity>>

    @Query(
        """
        SELECT COUNT(*) FROM visit_photos
        WHERE farm_id = :farmId AND is_active = 1
        """
    )
    fun observeActivePhotoCountForFarm(farmId: String): Flow<Int>

    @Query(
        """
        SELECT COUNT(*) FROM visit_photos
        WHERE visit_id = :visitId AND is_active = 1
        """
    )
    suspend fun countActivePhotosForVisitOnce(visitId: String): Int

    @Query(
        """
        SELECT * FROM visit_photos
        WHERE visit_id = :visitId AND slot_type = :slotType AND is_active = 1
        LIMIT 1
        """
    )
    suspend fun getActivePhotoForSlotOnce(visitId: String, slotType: PhotoSlotType): VisitPhotoEntity?

    @Query("SELECT * FROM visit_photos WHERE photo_id = :photoId LIMIT 1")
    suspend fun getPhotoByIdOnce(photoId: String): VisitPhotoEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPhoto(photo: VisitPhotoEntity)

    @Update
    suspend fun updatePhoto(photo: VisitPhotoEntity)

    @Query(
        """
        UPDATE visit_photos
        SET upload_status = :status, updated_at = :updatedAt
        WHERE photo_id = :photoId
          AND NOT (upload_status = 'UPLOADED' AND remote_file_ref IS NOT NULL AND TRIM(remote_file_ref) != '')
        """
    )
    suspend fun updateUploadStatus(photoId: String, status: SyncStatus, updatedAt: Long): Int
}
