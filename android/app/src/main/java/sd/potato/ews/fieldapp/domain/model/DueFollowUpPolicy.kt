package sd.potato.ews.fieldapp.domain.model

enum class FollowUpUrgency(val arabicLabel: String) {
    OVERDUE("متأخرة"),
    DUE_SOON("مستحقة خلال 48 ساعة"),
    UPCOMING("قادمة")
}

enum class DueFollowUpFilterMode(val arabicLabel: String) {
    ALL("الكل"),
    OVERDUE("متأخرة"),
    DUE_SOON("خلال 48 ساعة"),
    UPCOMING("قادمة")
}

data class ScheduledFollowUpItem(
    val treatmentId: String,
    val farmId: String,
    val farmName: String,
    val farmShortCode: String,
    val state: String,
    val locality: String,
    val treatmentLabel: String,
    val treatmentStatus: TreatmentStatus,
    val lastFollowUpId: String,
    val lastFollowUpAtEpochMs: Long,
    val lastOutcome: FollowUpOutcome,
    val dueAtEpochMs: Long,
    val urgency: FollowUpUrgency
)

/**
 * Computes active scheduled follow-ups using ONLY the latest follow-up round per treatment.
 * Prevents stale reminders from earlier rounds after a new follow-up has already been logged,
 * and excludes completed or cancelled treatments.
 */
object DueFollowUpPolicy {

    const val DUE_SOON_WINDOW_MS: Long = 48L * 60L * 60L * 1000L

    fun classifyUrgency(
        dueAtEpochMs: Long,
        nowEpochMs: Long,
        windowMs: Long = DUE_SOON_WINDOW_MS
    ): FollowUpUrgency {
        return when {
            dueAtEpochMs < nowEpochMs -> FollowUpUrgency.OVERDUE
            dueAtEpochMs <= nowEpochMs + windowMs -> FollowUpUrgency.DUE_SOON
            else -> FollowUpUrgency.UPCOMING
        }
    }

    fun computeScheduledFollowUps(
        farms: List<Farm>,
        treatments: List<Treatment>,
        followUps: List<TreatmentFollowUp>,
        nowEpochMs: Long,
        windowMs: Long = DUE_SOON_WINDOW_MS
    ): List<ScheduledFollowUpItem> {
        val farmsById = farms.associateBy { it.farmId }
        val treatmentsById = treatments.associateBy { it.treatmentId }

        return followUps
            .groupBy { it.treatmentId }
            .values
            .mapNotNull { rounds ->
                val latest = rounds.maxByOrNull { it.followedUpAtEpochMs } ?: return@mapNotNull null
                val dueAt = latest.nextFollowUpDueAtEpochMs ?: return@mapNotNull null
                val treatment = treatmentsById[latest.treatmentId] ?: return@mapNotNull null
                if (treatment.status == TreatmentStatus.COMPLETED ||
                    treatment.status == TreatmentStatus.CANCELLED
                ) {
                    return@mapNotNull null
                }
                val farm = farmsById[treatment.farmId] ?: return@mapNotNull null
                ScheduledFollowUpItem(
                    treatmentId = treatment.treatmentId,
                    farmId = farm.farmId,
                    farmName = farm.farmNameOrCode,
                    farmShortCode = farm.shortCode,
                    state = farm.state,
                    locality = farm.locality,
                    treatmentLabel = treatment.productName?.takeIf { it.isNotBlank() }
                        ?: treatment.treatmentType.arabicLabel,
                    treatmentStatus = treatment.status,
                    lastFollowUpId = latest.followUpId,
                    lastFollowUpAtEpochMs = latest.followedUpAtEpochMs,
                    lastOutcome = latest.outcome,
                    dueAtEpochMs = dueAt,
                    urgency = classifyUrgency(dueAt, nowEpochMs, windowMs)
                )
            }
            .sortedBy { it.dueAtEpochMs }
    }

    fun countActionableDue(items: List<ScheduledFollowUpItem>): Int {
        return items.count { it.urgency == FollowUpUrgency.OVERDUE || it.urgency == FollowUpUrgency.DUE_SOON }
    }

    fun filter(
        items: List<ScheduledFollowUpItem>,
        mode: DueFollowUpFilterMode
    ): List<ScheduledFollowUpItem> {
        return when (mode) {
            DueFollowUpFilterMode.ALL -> items
            DueFollowUpFilterMode.OVERDUE -> items.filter { it.urgency == FollowUpUrgency.OVERDUE }
            DueFollowUpFilterMode.DUE_SOON -> items.filter { it.urgency == FollowUpUrgency.DUE_SOON }
            DueFollowUpFilterMode.UPCOMING -> items.filter { it.urgency == FollowUpUrgency.UPCOMING }
        }
    }
}
