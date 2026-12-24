package sd.potato.ews.fieldapp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import sd.potato.ews.fieldapp.data.mapper.toDomain
import sd.potato.ews.fieldapp.data.mapper.toEntity
import sd.potato.ews.fieldapp.domain.model.DiagnosisStatus
import sd.potato.ews.fieldapp.domain.model.Farm
import sd.potato.ews.fieldapp.domain.model.LocationQuality
import sd.potato.ews.fieldapp.domain.model.SyncStatus

class FarmEntityMapperTest {

    @Test
    fun `preserves null optional fields and unexamined status across entity mapping`() {
        val farm = Farm(
            farmId = "01934b1e-0000-7000-8000-000000000001",
            shortCode = "SD-0000-0001",
            farmNameOrCode = "مزرعة الدامر 3",
            farmerNameOrIdentifier = null,
            state = "نهر النيل",
            locality = "الدامر",
            areaName = "",
            latitude = 17.5901,
            longitude = 33.9602,
            gpsAccuracyMeters = 25.0f,
            locationQuality = LocationQuality.GOOD_APPROXIMATE,
            locationCapturedAtEpochMs = 1_730_000_000_000L,
            registeredAtEpochMs = 1_730_000_000_000L,
            registeredByName = "مندوب اختبار",
            farmAreaHectares = null,
            boundaryGeoJson = null,
            boundarySource = null,
            boundaryQuality = null,
            plantingDateEpochMs = null,
            plantingDatePrecision = null,
            plantingDateSource = null,
            cropType = "بطاطس",
            potatoVariety = null,
            notes = null,
            diagnosisSummaryStatus = DiagnosisStatus.UNEXAMINED,
            createdAtEpochMs = 1_730_000_000_000L,
            updatedAtEpochMs = 1_730_000_000_000L,
            createdBy = "مندوب اختبار",
            updatedBy = "مندوب اختبار",
            syncStatus = SyncStatus.LOCAL_ONLY,
            installationId = "11111111-1111-4111-8111-111111111111"
        )

        val roundTripped = farm.toEntity().toDomain()

        assertEquals(farm.farmId, roundTripped.farmId)
        assertEquals(farm.locationCapturedAtEpochMs, roundTripped.locationCapturedAtEpochMs)
        assertEquals(LocationQuality.GOOD_APPROXIMATE, roundTripped.locationQuality)
        assertEquals(DiagnosisStatus.UNEXAMINED, roundTripped.diagnosisSummaryStatus)
        assertEquals(SyncStatus.LOCAL_ONLY, roundTripped.syncStatus)
        assertNull(roundTripped.farmerNameOrIdentifier)
        assertNull(roundTripped.farmAreaHectares)
        assertNull(roundTripped.potatoVariety)
    }

    @Test
    fun `maps nullable locationCapturedAt accurately in both directions`() {
        val baseFarm = Farm(
            farmId = "01934b1e-0000-7000-8000-000000000002",
            shortCode = "SD-0000-0002",
            farmNameOrCode = "حقل شندي التجريبي",
            state = "نهر النيل",
            locality = "شندي",
            areaName = "البسابير",
            registeredAtEpochMs = 1_730_000_100_000L,
            registeredByName = "مندوب اختبار",
            createdAtEpochMs = 1_730_000_100_000L,
            updatedAtEpochMs = 1_730_000_100_000L,
            createdBy = "مندوب اختبار",
            updatedBy = "مندوب اختبار",
            installationId = "22222222-2222-4222-8222-222222222222"
        )

        val nullEntity = baseFarm.copy(locationCapturedAtEpochMs = null).toEntity()
        assertNull(nullEntity.locationCapturedAt)
        assertNull(nullEntity.toDomain().locationCapturedAtEpochMs)

        val capturedAt = 1_730_000_555_123L
        val nonNullEntity = baseFarm.copy(locationCapturedAtEpochMs = capturedAt).toEntity()
        assertEquals(capturedAt, nonNullEntity.locationCapturedAt)
        assertEquals(capturedAt, nonNullEntity.toDomain().locationCapturedAtEpochMs)
    }
}
