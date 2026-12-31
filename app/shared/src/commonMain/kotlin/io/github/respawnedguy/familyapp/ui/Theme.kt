package io.github.respawnedguy.familyapp.ui

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.respawnedguy.familyapp.resources.Res
import io.github.respawnedguy.familyapp.resources.rubik_bold
import io.github.respawnedguy.familyapp.resources.rubik_medium
import io.github.respawnedguy.familyapp.resources.rubik_regular
import io.github.respawnedguy.familyapp.resources.rubik_semibold
import org.jetbrains.compose.resources.Font

/**
 * Fixed colours of direction "A, organisch" (Nils, 28.11.2026, docs/gestaltung/richtungen):
 * ink #1E2333 on warm white #FBFAF8, persons as light colour lanes. All text pairs reach WCAG 2.2
 * AA (checked in jvmTest ThemeContrastTest). No Material You (D6): Lisa's orange stays Lisa's orange.
 *
 * - [card]: quiet grey surface for things that are settled (own tasks, rows, groups),
 * - [surface]: white with an [outline] for what is still open (inbox, fields),
 * - [chip]: secondary buttons and chips, [accent]: the one loud button per view,
 * - [overdue]: only for what is overdue or went wrong, never for deleting or a deadline still ahead,
 * - [persons]: dots with the initial, [lanes]: the same person as a light area.
 */
@Immutable
data class FamilyColors(
    val background: Color,
    val card: Color,
    val surface: Color,
    val chip: Color,
    val text: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val accent: Color,
    val onAccent: Color,
    val overdue: Color,
    val overdueSoft: Color,
    val dueSoon: Color,
    val persons: List<Color>,
    val lanes: List<Color>,
    val outline: Color,
    val dark: Boolean,
) {
    fun person(index: Int): Color = persons[wrap(index, persons.size)]

    /** Light area in the person's colour, text on it keeps full contrast. */
    fun lane(index: Int): Color = lanes[wrap(index, lanes.size)]

    private fun wrap(index: Int, size: Int) = ((index % size) + size) % size
}

// The colour values are the design tokens themselves (PenpotTokensTest keeps them in step).
@Suppress("MagicNumber")
val LightFamilyColors = FamilyColors(
    background = Color(0xFFFBFAF8),
    card = Color(0xFFF0F1F5),
    surface = Color(0xFFFFFFFF),
    chip = Color(0xFFE6E8EE),
    text = Color(0xFF1E2333),
    textSecondary = Color(0xFF545A6B),
    textTertiary = Color(0xFF5C6274),
    accent = Color(0xFF1E2333),
    onAccent = Color(0xFFFFFFFF),
    overdue = Color(0xFFA3241C),
    overdueSoft = Color(0xFFFBE4E1),
    dueSoon = Color(0xFF8A5300),
    persons = listOf(
        Color(0xFF2F5DA8), Color(0xFFA84B0C), Color(0xFF7B3FA0), Color(0xFF2C7A4B),
        Color(0xFF0B7285), Color(0xFFB03078), Color(0xFF6E6500), Color(0xFF6B5048),
    ),
    lanes = listOf(
        Color(0xFFE3EAF6), Color(0xFFF5E6DB), Color(0xFFEEE3F4), Color(0xFFE0EFE5),
        Color(0xFFDCEEF2), Color(0xFFF8E2EE), Color(0xFFEFEDD2), Color(0xFFEBE4E0),
    ),
    outline = Color(0xFFD9DCE4),
    dark = false,
)

// The colour values are the design tokens themselves (PenpotTokensTest keeps them in step).
@Suppress("MagicNumber")
val DarkFamilyColors = FamilyColors(
    background = Color(0xFF14161D),
    card = Color(0xFF1F222C),
    surface = Color(0xFF191C25),
    chip = Color(0xFF2C303C),
    text = Color(0xFFECEDF2),
    textSecondary = Color(0xFFAEB3C2),
    textTertiary = Color(0xFFAEB3C2),
    // Dark mode turns the loud button light (mockup "Heute, dunkel").
    accent = Color(0xFFECEDF2),
    onAccent = Color(0xFF1E2333),
    overdue = Color(0xFFFF8A80),
    overdueSoft = Color(0xFF44201E),
    dueSoon = Color(0xFFF2B85B),
    persons = listOf(
        Color(0xFF8FB0EC), Color(0xFFF0A06A), Color(0xFFC9A0E6), Color(0xFF7FCB9B),
        Color(0xFF6CC5D9), Color(0xFFF59AC4), Color(0xFFCFC65A), Color(0xFFC9AFA3),
    ),
    lanes = listOf(
        Color(0xFF1E2A40), Color(0xFF3A2A20), Color(0xFF32263E), Color(0xFF1E3328),
        Color(0xFF17323A), Color(0xFF3D2231), Color(0xFF33311A), Color(0xFF332B28),
    ),
    outline = Color(0xFF3A3F4D),
    dark = true,
)

val LocalFamilyColors = staticCompositionLocalOf { LightFamilyColors }

/** Material 3 motion tokens used by the design doc ("Bewegung"). */
object Motion {
    val Standard = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
    const val SHORT_MS = 200
    const val SHEET_MS = 300
    const val FEEDBACK_MS = 250
    const val UNDO_VISIBLE_MS = 6_000L
}

/**
 * Rubik (SIL Open Font License, composeResources/files/licenses/rubik-OFL.txt): round and sturdy,
 * in normal case. Sizes stay in sp, so it scales with the system font like the system font did.
 */
@Composable
fun rubik(): FontFamily = FontFamily(
    Font(Res.font.rubik_regular, FontWeight.Normal),
    Font(Res.font.rubik_medium, FontWeight.Medium),
    Font(Res.font.rubik_semibold, FontWeight.SemiBold),
    Font(Res.font.rubik_bold, FontWeight.Bold),
)

/**
 * Rubik with the Material sizes, but without Material's extra letter spacing (0.25 to 0.5 sp):
 * Rubik is drawn for normal tracking, and the spacing would cost long German words their room.
 */
private fun Typography.withFamily(f: FontFamily): Typography {
    fun TextStyle.rubik() = copy(fontFamily = f, letterSpacing = 0.sp)
    return Typography(
        displayLarge = displayLarge.rubik(), displayMedium = displayMedium.rubik(), displaySmall = displaySmall.rubik(),
        headlineLarge = headlineLarge.rubik(), headlineMedium = headlineMedium.rubik(),
        headlineSmall = headlineSmall.rubik(), titleLarge = titleLarge.rubik(), titleMedium = titleMedium.rubik(),
        titleSmall = titleSmall.rubik(), bodyLarge = bodyLarge.rubik(), bodyMedium = bodyMedium.rubik(),
        bodySmall = bodySmall.rubik(), labelLarge = labelLarge.rubik().copy(fontWeight = FontWeight.SemiBold),
        labelMedium = labelMedium.rubik(), labelSmall = labelSmall.rubik(),
    )
}

/** Radii on the Fibonacci grid: chips 8, cards and rows 13, sheets and dialogs 21. */
object Radius {
    val Chip = 8.dp
    val Card = 13.dp
    val Sheet = 21.dp
}

/** Larger than the grid goes: photos take the next numbers of the series, the QR code stays easy to scan. */
object ImageSize {
    val Photo = 144.dp
    val PhotoLarge = 233.dp
    val QrCode = 280.dp
}

/**
 * Material's roles in the app's own colours. Every tinted role is set, also those only a single
 * Material component uses (time picker: primaryContainer), or Material's violet shows through.
 */
internal fun materialColors(c: FamilyColors): ColorScheme {
    val base = if (c.dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = c.accent, onPrimary = c.onAccent, primaryContainer = c.accent, onPrimaryContainer = c.onAccent,
        inversePrimary = c.onAccent, secondary = c.textSecondary, onSecondary = c.background,
        secondaryContainer = c.chip, onSecondaryContainer = c.text,
        tertiary = c.textSecondary, onTertiary = c.background, tertiaryContainer = c.chip, onTertiaryContainer = c.text,
        background = c.background, onBackground = c.text, surface = c.surface, onSurface = c.text,
        surfaceVariant = c.card, onSurfaceVariant = c.textSecondary, surfaceTint = c.accent,
        inverseSurface = c.text, inverseOnSurface = c.background,
        error = c.overdue, onError = c.background, errorContainer = c.overdueSoft, onErrorContainer = c.overdue,
        outline = c.outline, outlineVariant = c.outline, surfaceBright = c.surface, surfaceDim = c.card,
        surfaceContainerLowest = c.surface, surfaceContainerLow = c.background, surfaceContainer = c.background,
        surfaceContainerHigh = c.background, surfaceContainerHighest = c.card,
    )
}

@Composable
fun FamilyTheme(content: @Composable () -> Unit) {
    val c = if (isSystemInDarkTheme()) DarkFamilyColors else LightFamilyColors
    val scheme = materialColors(c)
    val shapes = Shapes(
        extraSmall = RoundedCornerShape(8.dp),
        small = RoundedCornerShape(Radius.Chip),
        medium = RoundedCornerShape(Radius.Card),
        large = RoundedCornerShape(Radius.Sheet),
        extraLarge = RoundedCornerShape(Radius.Sheet),
    )
    val typography = Typography().withFamily(rubik())
    CompositionLocalProvider(
        LocalFamilyColors provides c,
        // Material's touch targets (checkboxes, chips, buttons) on the grid: 55 instead of 48 dp.
        LocalMinimumInteractiveComponentSize provides 55.dp,
    ) {
        MaterialTheme(colorScheme = scheme, shapes = shapes, typography = typography) {
            // Long German words ("Steuererklärung") in narrow columns at 200 % font size get a
            // hyphen instead of a bare break in the middle of the word (P1-4).
            val hyphenated = LocalTextStyle.current.copy(hyphens = Hyphens.Auto)
            CompositionLocalProvider(LocalTextStyle provides hyphenated, content = content)
        }
    }
}
