package com.mobile.shaya.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Paleta de la web (`tailwind.theme.js`): esmeralda de marca, grises y superficies del modo oscuro. */
object Palette {
    val Emerald50 = Color(0xFFECFDF5)
    val Emerald100 = Color(0xFFD1FAE5)
    val Emerald200 = Color(0xFFA7F3D0)
    val Emerald500 = Color(0xFF10B981)
    val Emerald600 = Color(0xFF059669)
    val Emerald700 = Color(0xFF047857)
    val Emerald800 = Color(0xFF065F46)
    val Emerald900 = Color(0xFF064E3B)
    val Emerald950 = Color(0xFF022C22)

    val Gray50 = Color(0xFFF9FAFB)
    val Gray100 = Color(0xFFF3F4F6)
    val Gray200 = Color(0xFFE5E7EB)
    val Gray400 = Color(0xFF9CA3AF)
    val Gray500 = Color(0xFF6B7280)
    val Gray700 = Color(0xFF374151)
    val Gray900 = Color(0xFF111827)

    val Red600 = Color(0xFFDC2626)
    val Amber500 = Color(0xFFF59E0B)
    val Sky600 = Color(0xFF0284C7)

    // Modo oscuro (DARK_SURFACE)
    val DarkPage = Color(0xFF0F1412)
    val DarkSurface = Color(0xFF161C19)
    val DarkSidebar = Color(0xFF0C2A21)
    val DarkSurfaceHigh = Color(0xFF212925)
    val DarkText = Color(0xFFE9EDEB)
    val DarkTextMuted = Color(0xFF99A49E)
}

/** Tonos semánticos de los chips y avisos (éxito, alerta, error, info, neutro). */
@Immutable
data class StatusColors(
    val success: Color, val onSuccess: Color,
    val warning: Color, val onWarning: Color,
    val danger: Color, val onDanger: Color,
    val info: Color, val onInfo: Color,
    val neutral: Color, val onNeutral: Color,
    val sidebar: Color,
)

private val LightStatus = StatusColors(
    success = Palette.Emerald100, onSuccess = Palette.Emerald800,
    warning = Color(0xFFFEF3C7), onWarning = Color(0xFF92400E),
    danger = Color(0xFFFEE2E2), onDanger = Color(0xFF991B1B),
    info = Color(0xFFE0F2FE), onInfo = Color(0xFF075985),
    neutral = Palette.Gray100, onNeutral = Palette.Gray700,
    sidebar = Palette.Emerald900,
)

private val DarkStatus = StatusColors(
    success = Color(0xFF12352A), onSuccess = Color(0xFF6EE7B7),
    warning = Color(0xFF3A2E12), onWarning = Color(0xFFFCD34D),
    danger = Color(0xFF3B1A1A), onDanger = Color(0xFFFCA5A5),
    info = Color(0xFF13293A), onInfo = Color(0xFF7DD3FC),
    neutral = Palette.DarkSurfaceHigh, onNeutral = Palette.DarkText,
    sidebar = Palette.DarkSidebar,
)

val LocalStatusColors = staticCompositionLocalOf { LightStatus }

private val LightColors = lightColorScheme(
    primary = Palette.Emerald800,
    onPrimary = Color.White,
    primaryContainer = Palette.Emerald100,
    onPrimaryContainer = Palette.Emerald900,
    secondary = Palette.Emerald600,
    onSecondary = Color.White,
    secondaryContainer = Palette.Emerald50,
    onSecondaryContainer = Palette.Emerald900,
    background = Palette.Gray50,
    onBackground = Palette.Gray900,
    surface = Color.White,
    onSurface = Palette.Gray900,
    surfaceVariant = Palette.Gray100,
    onSurfaceVariant = Palette.Gray500,
    surfaceContainer = Color.White,
    surfaceContainerLow = Palette.Gray50,
    surfaceContainerHigh = Palette.Gray100,
    outline = Palette.Gray200,
    outlineVariant = Palette.Gray200,
    error = Palette.Red600,
)

private val DarkColors = darkColorScheme(
    primary = Palette.Emerald500,
    onPrimary = Palette.Emerald950,
    primaryContainer = Color(0xFF12352A),
    onPrimaryContainer = Color(0xFFA7F3D0),
    secondary = Palette.Emerald500,
    onSecondary = Palette.Emerald950,
    secondaryContainer = Color(0xFF12352A),
    onSecondaryContainer = Color(0xFFA7F3D0),
    background = Palette.DarkPage,
    onBackground = Palette.DarkText,
    surface = Palette.DarkSurface,
    onSurface = Palette.DarkText,
    surfaceVariant = Palette.DarkSurfaceHigh,
    onSurfaceVariant = Palette.DarkTextMuted,
    surfaceContainer = Palette.DarkSurface,
    surfaceContainerLow = Palette.DarkPage,
    surfaceContainerHigh = Palette.DarkSurfaceHigh,
    outline = Color(0xFF3A443F),
    outlineVariant = Color(0xFF2C3531),
    error = Color(0xFFF87171),
)

private val ShayaTypography = Typography().run {
    copy(
        titleLarge = titleLarge.copy(fontWeight = FontWeight.SemiBold),
        titleMedium = titleMedium.copy(fontWeight = FontWeight.SemiBold),
        labelLarge = labelLarge.copy(fontWeight = FontWeight.Medium),
    )
}

/** Número grande de los KPI */
val KpiTextStyle = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.SemiBold)

@Composable
fun ShayaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    androidx.compose.runtime.CompositionLocalProvider(
        LocalStatusColors provides if (darkTheme) DarkStatus else LightStatus
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = ShayaTypography,
            content = content,
        )
    }
}

object ShayaTheme {
    val status: StatusColors
        @Composable get() = LocalStatusColors.current
}
