package sd.potato.ews.fieldapp.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import sd.potato.ews.fieldapp.domain.model.DiagnosisStatus
import sd.potato.ews.fieldapp.domain.model.SyncStatus
import sd.potato.ews.fieldapp.ui.theme.AlertRed
import sd.potato.ews.fieldapp.ui.theme.AlertRedContainer
import sd.potato.ews.fieldapp.ui.theme.FieldGreenContainer
import sd.potato.ews.fieldapp.ui.theme.FieldGreenPrimary
import sd.potato.ews.fieldapp.ui.theme.InfoBlue
import sd.potato.ews.fieldapp.ui.theme.InfoBlueContainer
import sd.potato.ews.fieldapp.ui.theme.MutedInk
import sd.potato.ews.fieldapp.ui.theme.SoftSurfaceVariant
import sd.potato.ews.fieldapp.ui.theme.WarningAmber
import sd.potato.ews.fieldapp.ui.theme.WarningAmberContainer

@Composable
fun FieldPrimaryButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
    ) {
        Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(10.dp))
        Text(text = text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun FieldSectionCard(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
            content()
        }
    }
}

@Composable
fun SyncStatusBadge(status: SyncStatus, modifier: Modifier = Modifier) {
    val (bg, fg, icon) = when (status) {
        SyncStatus.LOCAL_ONLY -> Triple(SoftSurfaceVariant, MutedInk, Icons.Default.CloudOff)
        SyncStatus.PENDING_UPLOAD -> Triple(WarningAmberContainer, WarningAmber, Icons.Default.Schedule)
        SyncStatus.UPLOADING -> Triple(InfoBlueContainer, InfoBlue, Icons.Default.Schedule)
        SyncStatus.UPLOADED -> Triple(FieldGreenContainer, FieldGreenPrimary, Icons.Default.CloudDone)
        SyncStatus.FAILED, SyncStatus.CONFLICT -> Triple(AlertRedContainer, AlertRed, Icons.Default.WarningAmber)
    }

    StatusBadge(
        label = status.arabicLabel,
        backgroundColor = bg,
        contentColor = fg,
        icon = icon,
        modifier = modifier
    )
}

@Composable
fun DiagnosisStatusBadge(status: DiagnosisStatus, modifier: Modifier = Modifier) {
    val (bg, fg) = when (status) {
        DiagnosisStatus.UNEXAMINED -> SoftSurfaceVariant to MutedInk
        DiagnosisStatus.SUSPECTED -> WarningAmberContainer to WarningAmber
        DiagnosisStatus.CONFIRMED -> AlertRedContainer to AlertRed
        DiagnosisStatus.NO_CONFIRMED_DISEASE -> FieldGreenContainer to FieldGreenPrimary
        DiagnosisStatus.INSUFFICIENT_DATA -> InfoBlueContainer to InfoBlue
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
    ) {
        Text(
            text = status.arabicLabel,
            style = MaterialTheme.typography.labelMedium,
            color = fg,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun StatusBadge(
    label: String,
    backgroundColor: Color,
    contentColor: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    Surface(
        color = backgroundColor,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor
            )
        }
    }
}

@Composable
fun VisibleErrorBanner(
    message: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = AlertRedContainer,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, AlertRed),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.ErrorOutline,
                contentDescription = null,
                tint = AlertRed,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = AlertRed
            )
        }
    }
}
