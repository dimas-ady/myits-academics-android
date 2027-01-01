package id.its.mia.core.designsystem

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// Brand anchor: ITS Navy (single chromatic brand accent).
val ItsBlueSeed = Color(0xFF013880)
val ItsCobaltDeep = Color(0xFF002459)
val ItsCobaltMuted = Color(0xFF084290)

// Unified high-contrast disclaimer alert tokens (consistent across light & dark mode).
val ItsAlertRed = Color(0xFF9A2C2C)
val ItsAlertRedBorder = Color(0xFF7A1F1F)

val ItsLightColorScheme = lightColorScheme(
    primary = Color(0xFF013880),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE7EEF7),
    onPrimaryContainer = Color(0xFF001F4D),
    secondary = Color(0xFF3D4654),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFECEEF2),
    onSecondaryContainer = Color(0xFF1F242C),
    tertiary = Color(0xFF2A5C45),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFE9F2ED),
    onTertiaryContainer = Color(0xFF163829),
    background = Color(0xFFF5F5F4),
    onBackground = Color(0xFF111318),
    surface = Color(0xFFF5F5F4),
    onSurface = Color(0xFF111318),
    surfaceVariant = Color(0xFFE9EAEB),
    onSurfaceVariant = Color(0xFF525866),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFF0F0EE),
    surfaceContainerHigh = Color(0xFFE8E8E6),
    surfaceContainerHighest = Color(0xFFDFDFDC),
    error = Color(0xFF9A2C2C),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9EEEE),
    onErrorContainer = Color(0xFF5C1A1A),
    outline = Color(0xFF838996),
    outlineVariant = Color(0xFFE1E2E5),
)

val ItsDarkColorScheme = darkColorScheme(
    primary = Color(0xFF93B4E8),
    onPrimary = Color(0xFF0A254E),
    primaryContainer = Color(0xFF182E50),
    onPrimaryContainer = Color(0xFFDCE7F9),
    secondary = Color(0xFFB9C1CE),
    onSecondary = Color(0xFF232830),
    secondaryContainer = Color(0xFF252931),
    onSecondaryContainer = Color(0xFFE2E5EB),
    tertiary = Color(0xFF8AC4A8),
    onTertiary = Color(0xFF113123),
    tertiaryContainer = Color(0xFF1D3028),
    onTertiaryContainer = Color(0xFFD5ECDF),
    background = Color(0xFF101214),
    onBackground = Color(0xFFEDEDEC),
    surface = Color(0xFF101214),
    onSurface = Color(0xFFEDEDEC),
    surfaceVariant = Color(0xFF24282E),
    onSurfaceVariant = Color(0xFF9BA1AB),
    surfaceContainerLowest = Color(0xFF0B0C0E),
    surfaceContainerLow = Color(0xFF17191D),
    surfaceContainer = Color(0xFF1D2025),
    surfaceContainerHigh = Color(0xFF242830),
    surfaceContainerHighest = Color(0xFF2C3039),
    error = Color(0xFFEDA1A1),
    onError = Color(0xFF5A1616),
    errorContainer = Color(0xFF382020),
    onErrorContainer = Color(0xFFF5DADA),
    outline = Color(0xFF6B717C),
    outlineVariant = Color(0xFF2E323B),
)
