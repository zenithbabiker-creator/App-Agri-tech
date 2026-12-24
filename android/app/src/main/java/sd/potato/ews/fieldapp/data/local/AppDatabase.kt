package sd.potato.ews.fieldapp.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import sd.potato.ews.fieldapp.data.local.converter.RoomTypeConverters
import sd.potato.ews.fieldapp.data.local.dao.AffectedAreaDao
import sd.potato.ews.fieldapp.data.local.dao.AttachmentDao
import sd.potato.ews.fieldapp.data.local.dao.AuditLogDao
import sd.potato.ews.fieldapp.data.local.dao.DeviceDao
import sd.potato.ews.fieldapp.data.local.dao.DiagnosisDao
import sd.potato.ews.fieldapp.data.local.dao.ExpertReviewDao
import sd.potato.ews.fieldapp.data.local.dao.FarmBoundaryDao
import sd.potato.ews.fieldapp.data.local.dao.FarmDao
import sd.potato.ews.fieldapp.data.local.dao.FollowUpPhotoDao
import sd.potato.ews.fieldapp.data.local.dao.ReviewRequestDao
import sd.potato.ews.fieldapp.data.local.dao.SyncQueueDao
import sd.potato.ews.fieldapp.data.local.dao.TreatmentDao
import sd.potato.ews.fieldapp.data.local.dao.TreatmentFollowUpDao
import sd.potato.ews.fieldapp.data.local.dao.VisitDao
import sd.potato.ews.fieldapp.data.local.dao.VisitPhotoDao
import sd.potato.ews.fieldapp.data.local.dao.VisitSymptomDao
import sd.potato.ews.fieldapp.data.local.entity.AffectedAreaEntity
import sd.potato.ews.fieldapp.data.local.entity.AttachmentEntity
import sd.potato.ews.fieldapp.data.local.entity.AuditLogEntity
import sd.potato.ews.fieldapp.data.local.entity.DeviceEntity
import sd.potato.ews.fieldapp.data.local.entity.DiagnosisEntity
import sd.potato.ews.fieldapp.data.local.entity.ExpertReviewEntity
import sd.potato.ews.fieldapp.data.local.entity.FarmBoundaryEntity
import sd.potato.ews.fieldapp.data.local.entity.FarmEntity
import sd.potato.ews.fieldapp.data.local.entity.FollowUpPhotoEntity
import sd.potato.ews.fieldapp.data.local.entity.ReviewRequestEntity
import sd.potato.ews.fieldapp.data.local.entity.SyncQueueEntity
import sd.potato.ews.fieldapp.data.local.entity.TreatmentEntity
import sd.potato.ews.fieldapp.data.local.entity.TreatmentFollowUpEntity
import sd.potato.ews.fieldapp.data.local.entity.VisitEntity
import sd.potato.ews.fieldapp.data.local.entity.VisitPhotoEntity
import sd.potato.ews.fieldapp.data.local.entity.VisitSymptomEntity

/**
 * Local SQLite database powered by Room.
 *
 * Version 1 (Phase 1): farms, devices, audit_log, sync_queue.
 * Version 2 (Phase 2): farm_boundaries, affected_areas.
 * Version 3 (Phase 3): visits, visit_symptoms, visit_photos.
 * Version 4 (Phase 4): diagnoses, expert_reviews, review_requests, attachments.
 * Version 5 (Phase 5): treatments, treatment_followups, followup_photos.
 * Phase 6 uses this v5 schema for WorkManager REST API sync without breaking local schemas.
 */
@Database(
    entities = [
        FarmEntity::class,
        DeviceEntity::class,
        AuditLogEntity::class,
        SyncQueueEntity::class,
        FarmBoundaryEntity::class,
        AffectedAreaEntity::class,
        VisitEntity::class,
        VisitSymptomEntity::class,
        VisitPhotoEntity::class,
        DiagnosisEntity::class,
        ExpertReviewEntity::class,
        ReviewRequestEntity::class,
        AttachmentEntity::class,
        TreatmentEntity::class,
        TreatmentFollowUpEntity::class,
        FollowUpPhotoEntity::class
    ],
    version = 5,
    exportSchema = true
)
@TypeConverters(RoomTypeConverters::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun farmDao(): FarmDao
    abstract fun deviceDao(): DeviceDao
    abstract fun auditLogDao(): AuditLogDao
    abstract fun syncQueueDao(): SyncQueueDao
    abstract fun farmBoundaryDao(): FarmBoundaryDao
    abstract fun affectedAreaDao(): AffectedAreaDao
    abstract fun visitDao(): VisitDao
    abstract fun visitSymptomDao(): VisitSymptomDao
    abstract fun visitPhotoDao(): VisitPhotoDao
    abstract fun diagnosisDao(): DiagnosisDao
    abstract fun expertReviewDao(): ExpertReviewDao
    abstract fun reviewRequestDao(): ReviewRequestDao
    abstract fun attachmentDao(): AttachmentDao
    abstract fun treatmentDao(): TreatmentDao
    abstract fun treatmentFollowUpDao(): TreatmentFollowUpDao
    abstract fun followUpPhotoDao(): FollowUpPhotoDao

    companion object {
        private const val DATABASE_NAME = "sudan_potato_ews_field.db"

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    DATABASE_NAME
                )
                    .addMigrations(
                        DatabaseMigrations.MIGRATION_1_2,
                        DatabaseMigrations.MIGRATION_2_3,
                        DatabaseMigrations.MIGRATION_3_4,
                        DatabaseMigrations.MIGRATION_4_5
                    )
                    .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
