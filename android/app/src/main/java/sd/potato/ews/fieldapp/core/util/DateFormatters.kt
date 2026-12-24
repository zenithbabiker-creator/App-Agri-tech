package sd.potato.ews.fieldapp.core.util

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object DateFormatters {
    private val sudanZone: ZoneId = ZoneId.of("Africa/Khartoum")
    private val arabicLocale: Locale = Locale("ar", "SD")

    private val dateFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy/MM/dd", Locale.US)

    private val dateTimeFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy/MM/dd • hh:mm a", arabicLocale)

    fun formatDate(epochMillis: Long): String {
        return Instant.ofEpochMilli(epochMillis)
            .atZone(sudanZone)
            .format(dateFormatter)
    }

    fun formatDateTime(epochMillis: Long): String {
        return Instant.ofEpochMilli(epochMillis)
            .atZone(sudanZone)
            .format(dateTimeFormatter)
    }
}
