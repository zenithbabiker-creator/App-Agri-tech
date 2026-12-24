package sd.potato.ews.fieldapp.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import sd.potato.ews.fieldapp.domain.model.SyncStatus
import sd.potato.ews.fieldapp.domain.model.UserRole

@Entity(tableName = "devices")
data class DeviceEntity(
    @PrimaryKey
    @ColumnInfo(name = "installation_id")
    val installationId: String,

    @ColumnInfo(name = "operator_name")
    val operatorName: String,

    @ColumnInfo(name = "operator_role")
    val operatorRole: UserRole,

    @ColumnInfo(name = "device_manufacturer")
    val deviceManufacturer: String,

    @ColumnInfo(name = "device_model")
    val deviceModel: String,

    @ColumnInfo(name = "android_sdk_int")
    val androidSdkInt: Int,

    @ColumnInfo(name = "created_at")
    val createdAt: Long,

    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,

    @ColumnInfo(name = "sync_status")
    val syncStatus: SyncStatus
)
