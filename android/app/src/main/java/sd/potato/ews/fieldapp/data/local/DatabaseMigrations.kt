package sd.potato.ews.fieldapp.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Explicit SQLite migrations preserving all existing Farm IDs, Audit Logs, and Sync Queue items.
 */
object DatabaseMigrations {

    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `farm_boundaries` (
                    `boundary_id` TEXT NOT NULL,
                    `farm_id` TEXT NOT NULL,
                    `label` TEXT,
                    `geometry_type` TEXT NOT NULL,
                    `geometry_geojson` TEXT NOT NULL,
                    `centroid_lat` REAL NOT NULL,
                    `centroid_lon` REAL NOT NULL,
                    `computed_area_hectares` REAL,
                    `source` TEXT NOT NULL,
                    `quality` TEXT NOT NULL,
                    `notes` TEXT,
                    `is_current` INTEGER NOT NULL,
                    `installation_id` TEXT NOT NULL,
                    `created_at` INTEGER NOT NULL,
                    `updated_at` INTEGER NOT NULL,
                    `created_by` TEXT NOT NULL,
                    `updated_by` TEXT NOT NULL,
                    `sync_status` TEXT NOT NULL,
                    PRIMARY KEY(`boundary_id`),
                    FOREIGN KEY(`farm_id`) REFERENCES `farms`(`farm_id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_farm_boundaries_farm_id` ON `farm_boundaries` (`farm_id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_farm_boundaries_is_current` ON `farm_boundaries` (`is_current`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_farm_boundaries_sync_status` ON `farm_boundaries` (`sync_status`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_farm_boundaries_created_at` ON `farm_boundaries` (`created_at`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `affected_areas` (
                    `area_id` TEXT NOT NULL,
                    `farm_id` TEXT NOT NULL,
                    `visit_id` TEXT,
                    `area_type` TEXT NOT NULL,
                    `geometry_type` TEXT NOT NULL,
                    `geometry_geojson` TEXT NOT NULL,
                    `centroid_lat` REAL NOT NULL,
                    `centroid_lon` REAL NOT NULL,
                    `computed_area_hectares` REAL,
                    `drawing_quality` TEXT NOT NULL,
                    `description` TEXT,
                    `notes` TEXT,
                    `recorded_at` INTEGER NOT NULL,
                    `installation_id` TEXT NOT NULL,
                    `created_at` INTEGER NOT NULL,
                    `updated_at` INTEGER NOT NULL,
                    `created_by` TEXT NOT NULL,
                    `updated_by` TEXT NOT NULL,
                    `sync_status` TEXT NOT NULL,
                    PRIMARY KEY(`area_id`),
                    FOREIGN KEY(`farm_id`) REFERENCES `farms`(`farm_id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_affected_areas_farm_id` ON `affected_areas` (`farm_id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_affected_areas_visit_id` ON `affected_areas` (`visit_id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_affected_areas_area_type` ON `affected_areas` (`area_type`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_affected_areas_sync_status` ON `affected_areas` (`sync_status`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_affected_areas_recorded_at` ON `affected_areas` (`recorded_at`)")
        }
    }

    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `visits` (
                    `visit_id` TEXT NOT NULL,
                    `farm_id` TEXT NOT NULL,
                    `visited_at` INTEGER NOT NULL,
                    `recorded_by_name` TEXT NOT NULL,
                    `latitude` REAL,
                    `longitude` REAL,
                    `gps_accuracy_meters` REAL,
                    `location_quality` TEXT,
                    `location_captured_at` INTEGER,
                    `growth_stage` TEXT NOT NULL,
                    `symptom_status` TEXT NOT NULL,
                    `symptom_severity` TEXT,
                    `first_symptom_observed_at` INTEGER,
                    `notes` TEXT,
                    `expert_review_status` TEXT NOT NULL,
                    `installation_id` TEXT NOT NULL,
                    `created_at` INTEGER NOT NULL,
                    `updated_at` INTEGER NOT NULL,
                    `created_by` TEXT NOT NULL,
                    `updated_by` TEXT NOT NULL,
                    `sync_status` TEXT NOT NULL,
                    PRIMARY KEY(`visit_id`),
                    FOREIGN KEY(`farm_id`) REFERENCES `farms`(`farm_id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_visits_farm_id` ON `visits` (`farm_id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_visits_visited_at` ON `visits` (`visited_at`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_visits_sync_status` ON `visits` (`sync_status`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_visits_expert_review_status` ON `visits` (`expert_review_status`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `visit_symptoms` (
                    `symptom_id` TEXT NOT NULL,
                    `farm_id` TEXT NOT NULL,
                    `visit_id` TEXT NOT NULL,
                    `category` TEXT NOT NULL,
                    `description` TEXT NOT NULL,
                    `affected_part` TEXT,
                    `notes` TEXT,
                    `installation_id` TEXT NOT NULL,
                    `created_at` INTEGER NOT NULL,
                    `updated_at` INTEGER NOT NULL,
                    `created_by` TEXT NOT NULL,
                    `updated_by` TEXT NOT NULL,
                    `sync_status` TEXT NOT NULL,
                    PRIMARY KEY(`symptom_id`),
                    FOREIGN KEY(`farm_id`) REFERENCES `farms`(`farm_id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                    FOREIGN KEY(`visit_id`) REFERENCES `visits`(`visit_id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_visit_symptoms_farm_id` ON `visit_symptoms` (`farm_id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_visit_symptoms_visit_id` ON `visit_symptoms` (`visit_id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_visit_symptoms_category` ON `visit_symptoms` (`category`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_visit_symptoms_sync_status` ON `visit_symptoms` (`sync_status`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `visit_photos` (
                    `photo_id` TEXT NOT NULL,
                    `farm_id` TEXT NOT NULL,
                    `visit_id` TEXT NOT NULL,
                    `slot_type` TEXT NOT NULL,
                    `local_file_path` TEXT NOT NULL,
                    `compressed_file_path` TEXT,
                    `file_size_bytes` INTEGER NOT NULL,
                    `sha256_checksum` TEXT NOT NULL,
                    `captured_at` INTEGER NOT NULL,
                    `latitude` REAL,
                    `longitude` REAL,
                    `gps_accuracy_meters` REAL,
                    `notes` TEXT,
                    `captured_by` TEXT NOT NULL,
                    `upload_status` TEXT NOT NULL,
                    `remote_file_ref` TEXT,
                    `is_active` INTEGER NOT NULL,
                    `installation_id` TEXT NOT NULL,
                    `created_at` INTEGER NOT NULL,
                    `updated_at` INTEGER NOT NULL,
                    `created_by` TEXT NOT NULL,
                    `updated_by` TEXT NOT NULL,
                    PRIMARY KEY(`photo_id`),
                    FOREIGN KEY(`farm_id`) REFERENCES `farms`(`farm_id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                    FOREIGN KEY(`visit_id`) REFERENCES `visits`(`visit_id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_visit_photos_farm_id` ON `visit_photos` (`farm_id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_visit_photos_visit_id` ON `visit_photos` (`visit_id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_visit_photos_slot_type` ON `visit_photos` (`slot_type`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_visit_photos_upload_status` ON `visit_photos` (`upload_status`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_visit_photos_is_active` ON `visit_photos` (`is_active`)")
        }
    }

    val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `diagnoses` (
                    `diagnosis_id` TEXT NOT NULL,
                    `farm_id` TEXT NOT NULL,
                    `visit_id` TEXT NOT NULL,
                    `diagnosis_status` TEXT NOT NULL,
                    `disease_or_stress_name` TEXT,
                    `condition_category` TEXT NOT NULL,
                    `expert_name` TEXT,
                    `expert_examined_at` INTEGER,
                    `diagnosis_confirmed_at` INTEGER,
                    `diagnosis_method` TEXT NOT NULL,
                    `confidence_level` TEXT NOT NULL,
                    `expert_notes` TEXT,
                    `installation_id` TEXT NOT NULL,
                    `created_at` INTEGER NOT NULL,
                    `updated_at` INTEGER NOT NULL,
                    `created_by` TEXT NOT NULL,
                    `updated_by` TEXT NOT NULL,
                    `sync_status` TEXT NOT NULL,
                    PRIMARY KEY(`diagnosis_id`),
                    FOREIGN KEY(`farm_id`) REFERENCES `farms`(`farm_id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                    FOREIGN KEY(`visit_id`) REFERENCES `visits`(`visit_id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_diagnoses_farm_id` ON `diagnoses` (`farm_id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_diagnoses_visit_id` ON `diagnoses` (`visit_id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_diagnoses_diagnosis_status` ON `diagnoses` (`diagnosis_status`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_diagnoses_condition_category` ON `diagnoses` (`condition_category`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `expert_reviews` (
                    `review_id` TEXT NOT NULL,
                    `farm_id` TEXT NOT NULL,
                    `visit_id` TEXT NOT NULL,
                    `workflow_status` TEXT NOT NULL,
                    `expert_name` TEXT,
                    `reviewed_at` INTEGER NOT NULL,
                    `summary_notes` TEXT,
                    `installation_id` TEXT NOT NULL,
                    `created_at` INTEGER NOT NULL,
                    `updated_at` INTEGER NOT NULL,
                    `created_by` TEXT NOT NULL,
                    `updated_by` TEXT NOT NULL,
                    `sync_status` TEXT NOT NULL,
                    PRIMARY KEY(`review_id`),
                    FOREIGN KEY(`farm_id`) REFERENCES `farms`(`farm_id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                    FOREIGN KEY(`visit_id`) REFERENCES `visits`(`visit_id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_expert_reviews_farm_id` ON `expert_reviews` (`farm_id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_expert_reviews_visit_id` ON `expert_reviews` (`visit_id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_expert_reviews_workflow_status` ON `expert_reviews` (`workflow_status`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_expert_reviews_reviewed_at` ON `expert_reviews` (`reviewed_at`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `review_requests` (
                    `request_id` TEXT NOT NULL,
                    `request_number` TEXT NOT NULL,
                    `farm_id` TEXT NOT NULL,
                    `visit_id` TEXT NOT NULL,
                    `expert_name` TEXT,
                    `requested_at` INTEGER NOT NULL,
                    `requested_details` TEXT NOT NULL,
                    `status` TEXT NOT NULL,
                    `rep_response_text` TEXT,
                    `responded_at` INTEGER,
                    `responded_by` TEXT,
                    `installation_id` TEXT NOT NULL,
                    `created_at` INTEGER NOT NULL,
                    `updated_at` INTEGER NOT NULL,
                    `created_by` TEXT NOT NULL,
                    `updated_by` TEXT NOT NULL,
                    `sync_status` TEXT NOT NULL,
                    PRIMARY KEY(`request_id`),
                    FOREIGN KEY(`farm_id`) REFERENCES `farms`(`farm_id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                    FOREIGN KEY(`visit_id`) REFERENCES `visits`(`visit_id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_review_requests_farm_id` ON `review_requests` (`farm_id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_review_requests_visit_id` ON `review_requests` (`visit_id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_review_requests_status` ON `review_requests` (`status`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_review_requests_requested_at` ON `review_requests` (`requested_at`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `attachments` (
                    `attachment_id` TEXT NOT NULL,
                    `farm_id` TEXT NOT NULL,
                    `visit_id` TEXT NOT NULL,
                    `request_id` TEXT,
                    `local_file_path` TEXT NOT NULL,
                    `compressed_file_path` TEXT,
                    `file_size_bytes` INTEGER NOT NULL,
                    `sha256_checksum` TEXT NOT NULL,
                    `mime_type` TEXT NOT NULL,
                    `notes` TEXT,
                    `captured_at` INTEGER NOT NULL,
                    `captured_by` TEXT NOT NULL,
                    `upload_status` TEXT NOT NULL,
                    `remote_file_ref` TEXT,
                    `installation_id` TEXT NOT NULL,
                    `created_at` INTEGER NOT NULL,
                    `updated_at` INTEGER NOT NULL,
                    `created_by` TEXT NOT NULL,
                    `updated_by` TEXT NOT NULL,
                    PRIMARY KEY(`attachment_id`),
                    FOREIGN KEY(`farm_id`) REFERENCES `farms`(`farm_id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                    FOREIGN KEY(`visit_id`) REFERENCES `visits`(`visit_id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                    FOREIGN KEY(`request_id`) REFERENCES `review_requests`(`request_id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_attachments_farm_id` ON `attachments` (`farm_id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_attachments_visit_id` ON `attachments` (`visit_id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_attachments_request_id` ON `attachments` (`request_id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_attachments_upload_status` ON `attachments` (`upload_status`)")
        }
    }

    val MIGRATION_4_5 = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `treatments` (
                    `treatment_id` TEXT NOT NULL,
                    `farm_id` TEXT NOT NULL,
                    `visit_id` TEXT,
                    `diagnosis_id` TEXT,
                    `treatment_type` TEXT NOT NULL,
                    `status` TEXT NOT NULL,
                    `source` TEXT NOT NULL,
                    `product_name` TEXT,
                    `active_ingredient` TEXT,
                    `dosage` REAL,
                    `dosage_unit` TEXT,
                    `application_method` TEXT,
                    `water_volume_liters` REAL,
                    `target_area_description` TEXT,
                    `applied_by_name` TEXT,
                    `cost_sdg` REAL,
                    `weather_condition` TEXT,
                    `planned_at` INTEGER,
                    `applied_at` INTEGER,
                    `notes` TEXT,
                    `installation_id` TEXT NOT NULL,
                    `created_at` INTEGER NOT NULL,
                    `updated_at` INTEGER NOT NULL,
                    `created_by` TEXT NOT NULL,
                    `updated_by` TEXT NOT NULL,
                    `sync_status` TEXT NOT NULL,
                    PRIMARY KEY(`treatment_id`),
                    FOREIGN KEY(`farm_id`) REFERENCES `farms`(`farm_id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                    FOREIGN KEY(`visit_id`) REFERENCES `visits`(`visit_id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                    FOREIGN KEY(`diagnosis_id`) REFERENCES `diagnoses`(`diagnosis_id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_treatments_farm_id` ON `treatments` (`farm_id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_treatments_visit_id` ON `treatments` (`visit_id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_treatments_diagnosis_id` ON `treatments` (`diagnosis_id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_treatments_status` ON `treatments` (`status`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_treatments_treatment_type` ON `treatments` (`treatment_type`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_treatments_applied_at` ON `treatments` (`applied_at`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_treatments_sync_status` ON `treatments` (`sync_status`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `treatment_followups` (
                    `followup_id` TEXT NOT NULL,
                    `farm_id` TEXT NOT NULL,
                    `treatment_id` TEXT NOT NULL,
                    `followed_up_at` INTEGER NOT NULL,
                    `outcome` TEXT NOT NULL,
                    `symptom_status_after` TEXT NOT NULL,
                    `symptom_severity_after` TEXT,
                    `observations` TEXT NOT NULL,
                    `side_effects_observed` TEXT,
                    `next_followup_due_at` INTEGER,
                    `recorded_by_name` TEXT NOT NULL,
                    `installation_id` TEXT NOT NULL,
                    `created_at` INTEGER NOT NULL,
                    `updated_at` INTEGER NOT NULL,
                    `created_by` TEXT NOT NULL,
                    `updated_by` TEXT NOT NULL,
                    `sync_status` TEXT NOT NULL,
                    PRIMARY KEY(`followup_id`),
                    FOREIGN KEY(`farm_id`) REFERENCES `farms`(`farm_id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                    FOREIGN KEY(`treatment_id`) REFERENCES `treatments`(`treatment_id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_treatment_followups_farm_id` ON `treatment_followups` (`farm_id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_treatment_followups_treatment_id` ON `treatment_followups` (`treatment_id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_treatment_followups_followed_up_at` ON `treatment_followups` (`followed_up_at`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_treatment_followups_outcome` ON `treatment_followups` (`outcome`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_treatment_followups_sync_status` ON `treatment_followups` (`sync_status`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `followup_photos` (
                    `photo_id` TEXT NOT NULL,
                    `farm_id` TEXT NOT NULL,
                    `treatment_id` TEXT NOT NULL,
                    `followup_id` TEXT NOT NULL,
                    `local_file_path` TEXT NOT NULL,
                    `compressed_file_path` TEXT,
                    `file_size_bytes` INTEGER NOT NULL,
                    `sha256_checksum` TEXT NOT NULL,
                    `notes` TEXT,
                    `captured_at` INTEGER NOT NULL,
                    `captured_by` TEXT NOT NULL,
                    `upload_status` TEXT NOT NULL,
                    `remote_file_ref` TEXT,
                    `installation_id` TEXT NOT NULL,
                    `created_at` INTEGER NOT NULL,
                    `updated_at` INTEGER NOT NULL,
                    `created_by` TEXT NOT NULL,
                    `updated_by` TEXT NOT NULL,
                    PRIMARY KEY(`photo_id`),
                    FOREIGN KEY(`farm_id`) REFERENCES `farms`(`farm_id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                    FOREIGN KEY(`treatment_id`) REFERENCES `treatments`(`treatment_id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                    FOREIGN KEY(`followup_id`) REFERENCES `treatment_followups`(`followup_id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_followup_photos_farm_id` ON `followup_photos` (`farm_id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_followup_photos_treatment_id` ON `followup_photos` (`treatment_id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_followup_photos_followup_id` ON `followup_photos` (`followup_id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_followup_photos_upload_status` ON `followup_photos` (`upload_status`)")
        }
    }
}
