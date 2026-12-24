package sd.potato.ews.fieldapp.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import sd.potato.ews.fieldapp.domain.model.UserRole

@Entity(
    tableName = "audit_log",
    indices = [
        Index(value = ["entity_type", "entity_id"]),
        Index(value = ["created_at"])
    ]
)
data class AuditLogEntity(
    @PrimaryKey
    @ColumnInfo(name = "audit_id")
    val auditId: String,

    @ColumnInfo(name = "entity_type")
    val entityType: String,

    @ColumnInfo(name = "entity_id")
    val entityId: String,

    @ColumnInfo(name = "action")
    val action: String,

    @ColumnInfo(name = "actor_name")
    val actorName: String,

    @ColumnInfo(name = "actor_role")
    val actorRole: UserRole,

    @ColumnInfo(name = "installation_id")
    val installationId: String,

    @ColumnInfo(name = "details_json")
    val detailsJson: String,

    @ColumnInfo(name = "created_at")
    val createdAt: Long
)
