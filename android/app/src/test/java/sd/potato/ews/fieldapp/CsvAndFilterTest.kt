package sd.potato.ews.fieldapp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import sd.potato.ews.fieldapp.core.export.CsvDiagnosisRow
import sd.potato.ews.fieldapp.core.export.CsvFormatter
import sd.potato.ews.fieldapp.domain.model.DiagnosisStatus
import sd.potato.ews.fieldapp.domain.model.Farm
import sd.potato.ews.fieldapp.domain.model.FarmQuickFilterMode
import sd.potato.ews.fieldapp.domain.model.FieldListFilters
import sd.potato.ews.fieldapp.domain.model.FollowUpOutcome
import sd.potato.ews.fieldapp.domain.model.PhotoSlotType
import sd.potato.ews.fieldapp.domain.model.PotatoGrowthStage
import sd.potato.ews.fieldapp.domain.model.SymptomSeverity
import sd.potato.ews.fieldapp.domain.model.SymptomStatus
import sd.potato.ews.fieldapp.domain.model.SyncStatus
import sd.potato.ews.fieldapp.domain.model.Treatment
import sd.potato.ews.fieldapp.domain.model.TreatmentFilterMode
import sd.potato.ews.fieldapp.domain.model.TreatmentFollowUp
import sd.potato.ews.fieldapp.domain.model.TreatmentSource
import sd.potato.ews.fieldapp.domain.model.TreatmentStatus
import sd.potato.ews.fieldapp.domain.model.TreatmentType
import sd.potato.ews.fieldapp.domain.model.Visit
import sd.potato.ews.fieldapp.domain.model.VisitFilterMode
import sd.potato.ews.fieldapp.domain.model.VisitPhoto

class CsvAndFilterTest {

    @Test
    fun escapeCell_handlesCommasQuotesAndNewlines() {
        assertEquals("\"مزرعة, شمال\"", CsvFormatter.escapeCell("مزرعة, شمال"))
        assertEquals("\"قال \"\"ممتاز\"\"\"", CsvFormatter.escapeCell("قال \"ممتاز\""))
        assertEquals("\"سطر1\nسطر2\"", CsvFormatter.escapeCell("سطر1\nسطر2"))
        assertEquals("", CsvFormatter.escapeCell(null))
    }

    @Test
    fun neutralizeFormula_protectsExcelWithoutCorruptingNumbers() {
        assertEquals("'=SUM(A1:A2)", CsvFormatter.neutralizeFormula("=SUM(A1:A2)"))
        assertEquals("'+cmd|' /C calc", CsvFormatter.neutralizeFormula("+cmd|' /C calc"))
        assertEquals("'@bad", CsvFormatter.neutralizeFormula("@bad"))
        assertEquals("-12.5", CsvFormatter.neutralizeFormula("-12.5"))
        assertEquals("+3.2", CsvFormatter.neutralizeFormula("+3.2"))
    }

    @Test
    fun buildUnifiedCsv_includesUtf8BomAndKeepsUnknownFieldsBlank() {
        val farm = Farm(
            farmId = "farm-1",
            shortCode = "SD-1111-2222",
            farmNameOrCode = "حقل ود مدني",
            state = "الجزيرة",
            locality = "ود مدني",
            areaName = "العيكورة",
            registeredAtEpochMs = 1734950000000L,
            registeredByName = "أحمد",
            diagnosisSummaryStatus = DiagnosisStatus.UNEXAMINED,
            createdAtEpochMs = 1734950000000L,
            updatedAtEpochMs = 1734950000000L,
            createdBy = "أحمد",
            updatedBy = "أحمد",
            syncStatus = SyncStatus.LOCAL_ONLY,
            installationId = "inst-1"
        )
        val visit = Visit(
            visitId = "visit-1",
            farmId = "farm-1",
            visitedAtEpochMs = 1734953600000L,
            recordedByName = "أحمد",
            growthStage = PotatoGrowthStage.VEGETATIVE,
            symptomStatus = SymptomStatus.EARLY_SYMPTOMS,
            symptomSeverity = SymptomSeverity.MODERATE,
            installationId = "inst-1",
            createdAtEpochMs = 1734953600000L,
            updatedAtEpochMs = 1734953600000L,
            createdBy = "أحمد",
            updatedBy = "أحمد",
            syncStatus = SyncStatus.PENDING_UPLOAD
        )
        val treatment = Treatment(
            treatmentId = "treat-1",
            farmId = "farm-1",
            visitId = "visit-1",
            treatmentType = TreatmentType.FUNGICIDE,
            status = TreatmentStatus.APPLIED,
            source = TreatmentSource.EXPERT_RECOMMENDATION,
            productName = "مبيد تجريبي",
            installationId = "inst-1",
            createdAtEpochMs = 1734957200000L,
            updatedAtEpochMs = 1734957200000L,
            createdBy = "أحمد",
            updatedBy = "أحمد",
            syncStatus = SyncStatus.UPLOADED
        )
        val followUp = TreatmentFollowUp(
            followUpId = "fu-1",
            farmId = "farm-1",
            treatmentId = "treat-1",
            followedUpAtEpochMs = 1735043600000L,
            outcome = FollowUpOutcome.APPARENT_IMPROVEMENT,
            observations = "تحسن ظاهري في الأوراق العلوية",
            recordedByName = "أحمد",
            installationId = "inst-1",
            createdAtEpochMs = 1735043600000L,
            updatedAtEpochMs = 1735043600000L,
            createdBy = "أحمد",
            updatedBy = "أحمد",
            syncStatus = SyncStatus.PENDING_UPLOAD
        )
        val diagnosis = CsvDiagnosisRow(
            diagnosisId = "diag-1",
            farmId = "farm-1",
            visitId = "visit-1",
            diagnosisStatusLabel = DiagnosisStatus.SUSPECTED.arabicLabel,
            diseaseOrStressName = null,
            conditionCategoryLabel = "مرض نباتي",
            expertName = "د. علي",
            expertExaminedAtEpochMs = null,
            diagnosisConfirmedAtEpochMs = null,
            diagnosisMethodLabel = "مراجعة الصور والبيانات الميدانية",
            confidenceLevelLabel = "متوسط",
            expertNotes = null
        )

        val (csv, rowCount) = CsvFormatter.buildUnifiedCsv(
            farms = listOf(farm),
            visits = listOf(visit),
            treatments = listOf(treatment),
            followUps = listOf(followUp),
            diagnoses = listOf(diagnosis)
        )

        assertTrue(csv.startsWith(CsvFormatter.UTF8_BOM))
        assertEquals(5, rowCount)
        assertTrue(csv.contains("FARM,farm-1"))
        assertTrue(csv.contains("VISIT,visit-1"))
        assertTrue(csv.contains("DIAGNOSIS,diag-1"))
        assertTrue(csv.contains("TREATMENT,treat-1"))
        assertTrue(csv.contains("FOLLOW_UP,fu-1"))
        assertFalse(csv.contains("0.0,0.0"))
        assertTrue(csv.contains("لم يفحص"))
        assertTrue(csv.contains("تحسن ظاهري"))
    }

    @Test
    fun filterVisits_filtersByModeAndSearchQuery() {
        val v1 = Visit(
            visitId = "v-alpha",
            farmId = "f-1",
            visitedAtEpochMs = 1000L,
            recordedByName = "سالم",
            symptomStatus = SymptomStatus.CLEAR_SYMPTOMS,
            syncStatus = SyncStatus.FAILED,
            notes = "بقع بنية واضحة",
            installationId = "i-1",
            createdAtEpochMs = 1000L,
            updatedAtEpochMs = 1000L,
            createdBy = "سالم",
            updatedBy = "سالم"
        )
        val v2 = Visit(
            visitId = "v-beta",
            farmId = "f-1",
            visitedAtEpochMs = 2000L,
            recordedByName = "منى",
            symptomStatus = SymptomStatus.NO_VISIBLE_SYMPTOMS,
            syncStatus = SyncStatus.UPLOADED,
            installationId = "i-1",
            createdAtEpochMs = 2000L,
            updatedAtEpochMs = 2000L,
            createdBy = "منى",
            updatedBy = "منى"
        )

        val all = listOf(v1, v2)
        assertEquals(1, FieldListFilters.filterVisits(all, "", VisitFilterMode.WITH_SYMPTOMS).size)
        assertEquals("v-alpha", FieldListFilters.filterVisits(all, "", VisitFilterMode.FAILED_OR_CONFLICT).single().visitId)
        assertEquals("v-beta", FieldListFilters.filterVisits(all, "منى", VisitFilterMode.SYNCED).single().visitId)
        assertEquals(1, FieldListFilters.filterVisits(all, "بقع بنية", VisitFilterMode.ALL).size)
    }

    @Test
    fun filterTreatments_filtersByModeAndProductOrIngredient() {
        val t1 = Treatment(
            treatmentId = "t-1",
            farmId = "f-1",
            treatmentType = TreatmentType.FUNGICIDE,
            status = TreatmentStatus.PLANNED,
            productName = "Ridomil Gold",
            activeIngredient = "Metalaxyl",
            syncStatus = SyncStatus.PENDING_UPLOAD,
            installationId = "i-1",
            createdAtEpochMs = 1000L,
            updatedAtEpochMs = 1000L,
            createdBy = "أحمد",
            updatedBy = "أحمد"
        )
        val t2 = Treatment(
            treatmentId = "t-2",
            farmId = "f-1",
            treatmentType = TreatmentType.IRRIGATION_ADJUSTMENT,
            status = TreatmentStatus.COMPLETED,
            syncStatus = SyncStatus.CONFLICT,
            installationId = "i-1",
            createdAtEpochMs = 2000L,
            updatedAtEpochMs = 2000L,
            createdBy = "أحمد",
            updatedBy = "أحمد"
        )

        val all = listOf(t1, t2)
        assertEquals("t-1", FieldListFilters.filterTreatments(all, "metalaxyl", TreatmentFilterMode.PLANNED).single().treatmentId)
        assertEquals("t-2", FieldListFilters.filterTreatments(all, "", TreatmentFilterMode.FAILED_OR_CONFLICT).single().treatmentId)
        assertEquals("t-2", FieldListFilters.filterTreatments(all, "الري", TreatmentFilterMode.COMPLETED).single().treatmentId)
    }

    @Test
    fun computeFilledPhotoSlots_andIncompletePhotosFilter_countsDistinctActiveSlots() {
        fun photo(id: String, visitId: String, slot: PhotoSlotType, active: Boolean = true) = VisitPhoto(
            photoId = id,
            farmId = "f-1",
            visitId = visitId,
            slotType = slot,
            localFilePath = "/tmp/$id.jpg",
            compressedFilePath = null,
            fileSizeBytes = 1024L,
            sha256Checksum = "abc",
            capturedAtEpochMs = 1000L,
            capturedBy = "أحمد",
            isActive = active,
            installationId = "i-1",
            createdAtEpochMs = 1000L,
            updatedAtEpochMs = 1000L,
            createdBy = "أحمد",
            updatedBy = "أحمد"
        )

        val photos = PhotoSlotType.entries.mapIndexed { idx, slot ->
            photo("p-full-$idx", "v-full", slot)
        } + listOf(
            photo("p-part-1", "v-part", PhotoSlotType.LEAF),
            photo("p-part-2", "v-part", PhotoSlotType.LEAF),
            photo("p-part-3", "v-part", PhotoSlotType.STEM, active = false)
        )

        val counts = FieldListFilters.computeFilledPhotoSlots(photos)
        assertEquals(6, counts["v-full"])
        assertEquals(1, counts["v-part"])

        val visits = listOf(
            Visit(
                visitId = "v-full", farmId = "f-1", visitedAtEpochMs = 1000L,
                recordedByName = "أحمد", installationId = "i-1",
                createdAtEpochMs = 1000L, updatedAtEpochMs = 1000L, createdBy = "أحمد", updatedBy = "أحمد"
            ),
            Visit(
                visitId = "v-part", farmId = "f-1", visitedAtEpochMs = 2000L,
                recordedByName = "أحمد", installationId = "i-1",
                createdAtEpochMs = 2000L, updatedAtEpochMs = 2000L, createdBy = "أحمد", updatedBy = "أحمد"
            )
        )
        val incomplete = FieldListFilters.filterVisits(visits, "", VisitFilterMode.INCOMPLETE_PHOTOS, counts)
        assertEquals(listOf("v-part"), incomplete.map { it.visitId })
    }

    @Test
    fun filterFarms_filtersBySyncAndDiagnosisStatus() {
        fun farm(id: String, sync: SyncStatus, diag: DiagnosisStatus) = Farm(
            farmId = id, shortCode = "SD-0001-$id", farmNameOrCode = "حقل $id",
            state = "الجزيرة", locality = "ود مدني", areaName = "",
            registeredAtEpochMs = 1000L, registeredByName = "أحمد",
            diagnosisSummaryStatus = diag, createdAtEpochMs = 1000L, updatedAtEpochMs = 1000L,
            createdBy = "أحمد", updatedBy = "أحمد", syncStatus = sync, installationId = "i-1"
        )
        val farms = listOf(
            farm("1", SyncStatus.LOCAL_ONLY, DiagnosisStatus.UNEXAMINED),
            farm("2", SyncStatus.CONFLICT, DiagnosisStatus.SUSPECTED),
            farm("3", SyncStatus.UPLOADED, DiagnosisStatus.CONFIRMED)
        )
        assertEquals(listOf("1"), FieldListFilters.filterFarms(farms, FarmQuickFilterMode.PENDING_SYNC).map { it.farmId })
        assertEquals(listOf("2"), FieldListFilters.filterFarms(farms, FarmQuickFilterMode.FAILED_OR_CONFLICT).map { it.farmId })
        assertEquals(listOf("1"), FieldListFilters.filterFarms(farms, FarmQuickFilterMode.UNEXAMINED).map { it.farmId })
        assertEquals(listOf("2", "3"), FieldListFilters.filterFarms(farms, FarmQuickFilterMode.SUSPECTED_OR_CONFIRMED).map { it.farmId })
    }
}
