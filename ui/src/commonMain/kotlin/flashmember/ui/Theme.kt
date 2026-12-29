package flashmember.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * One loud colour, the yellow of a flash, on quiet ink and grey. It marks the one thing to do next and
 * the moment something is cleared, so it is never used for decoration.
 */
private val Flash = Color(0xFFFFCB1F)
private val Ink = Color(0xFF12161C)

private val Light = lightColorScheme(
    primary = Ink,
    onPrimary = Color.White,
    primaryContainer = Flash,
    onPrimaryContainer = Ink,
    secondary = Color(0xFF55606E),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE1E6EC),
    onSecondaryContainer = Ink,
    background = Color(0xFFEFF2F5),
    onBackground = Ink,
    surface = Color(0xFFEFF2F5),
    onSurface = Ink,
    onSurfaceVariant = Color(0xFF4D5764),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Color(0xFFE1E6EC),
    outline = Color(0xFF76818F),
    outlineVariant = Color(0xFFCCD3DB),
    error = Color(0xFFB3261E),
)

private val Dark = darkColorScheme(
    primary = Color(0xFFF1F4F7),
    onPrimary = Ink,
    primaryContainer = Flash,
    onPrimaryContainer = Ink,
    secondary = Color(0xFFAAB4C0),
    onSecondary = Ink,
    secondaryContainer = Color(0xFF2E3640),
    onSecondaryContainer = Color(0xFFF1F4F7),
    background = Color(0xFF0E1116),
    onBackground = Color(0xFFF1F4F7),
    surface = Color(0xFF0E1116),
    onSurface = Color(0xFFF1F4F7),
    onSurfaceVariant = Color(0xFFAAB4C0),
    surfaceContainerLowest = Color(0xFF0E1116),
    surfaceContainerLow = Color(0xFF1B2028),
    surfaceContainer = Color(0xFF1B2028),
    surfaceContainerHigh = Color(0xFF232A33),
    surfaceContainerHighest = Color(0xFF2E3640),
    outline = Color(0xFF7F8A97),
    outlineVariant = Color(0xFF38414C),
    error = Color(0xFFFFB4AB),
)

/** Big and plain, to be read at arm's length while walking around. */
private val Type = Typography().run {
    copy(
        displaySmall = TextStyle(fontSize = 40.sp, lineHeight = 46.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
        headlineMedium = TextStyle(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.25).sp),
        headlineSmall = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold),
        titleLarge = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold),
        titleMedium = TextStyle(fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
        bodyLarge = TextStyle(fontSize = 17.sp, lineHeight = 24.sp),
        bodyMedium = TextStyle(fontSize = 15.sp, lineHeight = 21.sp),
        labelLarge = TextStyle(fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
        labelMedium = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium),
    )
}

private val Corners = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun FlashmemberTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (dark) Dark else Light, typography = Type, shapes = Corners, content = content)
}
