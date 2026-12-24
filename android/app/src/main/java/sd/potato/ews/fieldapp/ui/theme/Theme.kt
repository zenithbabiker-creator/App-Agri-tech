package sd.potato.ews.fieldapp.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

private val FieldColorScheme = lightColorScheme(
    primary = FieldGreenPrimary,
    onPrimary = FieldGreenOnPrimary,
    primaryContainer = FieldGreenContainer,
    onPrimaryContainer = FieldGreenOnContainer,
    secondary = SoilBrownSecondary,
    onSecondary = SoilBrownOnSecondary,
    secondaryContainer = SoilBrownContainer,
    onSecondaryContainer = SoilBrownOnContainer,
    background = WarmSandBackground,
    onBackground = DarkInk,
    surface = CrispSurface,
    onSurface = DarkInk,
    surfaceVariant = SoftSurfaceVariant,
    onSurfaceVariant = MutedInk,
    outline = BorderOutline,
    error = AlertRed,
    onError = FieldGreenOnPrimary,
    errorContainer = AlertRedContainer,
    onErrorContainer = AlertRed
)

@Composable
fun AlMandoobAlZiraeiTheme(
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = FieldColorScheme,
            typography = FieldAppTypography,
            content = content
        )
    }
}
