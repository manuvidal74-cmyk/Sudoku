package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
  primary = CobaltPrimary,
  onPrimary = Color.White,
  primaryContainer = CobaltContainer,
  onPrimaryContainer = OnCobaltContainer,
  secondary = AmberAccent,
  onSecondary = Color.White,
  secondaryContainer = AmberContainer,
  onSecondaryContainer = OnAmberContainer,
  tertiary = SageSuccess,
  onTertiary = Color.White,
  tertiaryContainer = SageContainer,
  onTertiaryContainer = OnSageContainer,
  background = PaperBackground,
  onBackground = PaperInkPrimary,
  surface = PaperSurface,
  onSurface = PaperInkPrimary,
  surfaceVariant = PaperSurfaceVariant,
  onSurfaceVariant = PaperInkSecondary,
  outline = PaperOutline,
  outlineVariant = Color(0xFFE7E0D5),
  error = CrimsonError,
  onError = Color.White,
  errorContainer = CrimsonContainer,
  onErrorContainer = OnCrimsonContainer,
)

private val DarkColorScheme = darkColorScheme(
  primary = SkyCobalt,
  onPrimary = Color(0xFF0A192F),
  primaryContainer = SkyCobaltContainer,
  onPrimaryContainer = OnSkyCobaltContainer,
  secondary = WarmGold,
  onSecondary = Color(0xFF281900),
  secondaryContainer = WarmGoldContainer,
  onSecondaryContainer = OnWarmGoldContainer,
  tertiary = DarkSage,
  onTertiary = Color(0xFF06210E),
  tertiaryContainer = DarkSageContainer,
  onTertiaryContainer = OnDarkSageContainer,
  background = SlateBackground,
  onBackground = SlateTextPrimary,
  surface = SlateSurface,
  onSurface = SlateTextPrimary,
  surfaceVariant = SlateSurfaceVariant,
  onSurfaceVariant = SlateTextSecondary,
  outline = SlateOutline,
  outlineVariant = Color(0xFF293445),
  error = DarkCrimson,
  onError = Color(0xFF2F0808),
  errorContainer = DarkCrimsonContainer,
  onErrorContainer = OnDarkCrimsonContainer,
)

@Immutable
data class SudokuBoardColors(
  val boardSurface: Color,
  val thinLine: Color,
  val thickLine: Color,
  val selectedCell: Color,
  val peerCell: Color,
  val sameDigitCell: Color,
  val conflictCell: Color,
  val overlapCell: Color,
  val clueText: Color,
  val userText: Color,
  val conflictText: Color,
  val noteText: Color,
  val killerCageBorder: Color,
  val killerSumText: Color,
  val irregularTints: List<Color>,
  val easyBadgeBg: Color,
  val easyBadgeFg: Color,
  val mediumBadgeBg: Color,
  val mediumBadgeFg: Color,
  val hardBadgeBg: Color,
  val hardBadgeFg: Color,
  val expertBadgeBg: Color,
  val expertBadgeFg: Color,
)

private val LightBoardColors = SudokuBoardColors(
  boardSurface = Color(0xFFFFFFFF),
  thinLine = Color(0xFFD9D1C5),
  thickLine = Color(0xFF2B3445),
  selectedCell = Color(0xFFBFDBFE),
  peerCell = Color(0xFFEFF4FC),
  sameDigitCell = Color(0xFFDBEAFE),
  conflictCell = Color(0xFFFEE2E2),
  overlapCell = Color(0xFFFDF2D6),
  clueText = Color(0xFF1A202C),
  userText = Color(0xFF1D4ED8),
  conflictText = Color(0xFFDC2626),
  noteText = Color(0xFF64748B),
  killerCageBorder = Color(0xFF64748B),
  killerSumText = Color(0xFF334155),
  irregularTints = listOf(
    Color(0xFFEEF2FF),
    Color(0xFFFEF7DC),
    Color(0xFFE9FBF0),
    Color(0xFFFDF0F6),
    Color(0xFFE8F6FE),
    Color(0xFFF5EEFE),
    Color(0xFFFFF2E5),
    Color(0xFFE4FBF7),
    Color(0xFFF3F4F6),
  ),
  easyBadgeBg = Color(0xFFDCFCE7),
  easyBadgeFg = Color(0xFF166534),
  mediumBadgeBg = Color(0xFFDBEAFE),
  mediumBadgeFg = Color(0xFF1E40AF),
  hardBadgeBg = Color(0xFFFEF3C7),
  hardBadgeFg = Color(0xFF92400E),
  expertBadgeBg = Color(0xFFFEE2E2),
  expertBadgeFg = Color(0xFF991B1B),
)

private val DarkBoardColors = SudokuBoardColors(
  boardSurface = Color(0xFF161D27),
  thinLine = Color(0xFF2E3A4C),
  thickLine = Color(0xFF94A3B8),
  selectedCell = Color(0xFF1E40AF),
  peerCell = Color(0xFF1D283A),
  sameDigitCell = Color(0xFF23385B),
  conflictCell = Color(0xFF4C1D1D),
  overlapCell = Color(0xFF292418),
  clueText = Color(0xFFF8FAFC),
  userText = Color(0xFF60A5FA),
  conflictText = Color(0xFFF87171),
  noteText = Color(0xFF94A3B8),
  killerCageBorder = Color(0xFF94A3B8),
  killerSumText = Color(0xFFCBD5E1),
  irregularTints = listOf(
    Color(0xFF192234),
    Color(0xFF262118),
    Color(0xFF172720),
    Color(0xFF291D28),
    Color(0xFF172633),
    Color(0xFF231E31),
    Color(0xFF292119),
    Color(0xFF152726),
    Color(0xFF1E242E),
  ),
  easyBadgeBg = Color(0xFF143622),
  easyBadgeFg = Color(0xFF4ADE80),
  mediumBadgeBg = Color(0xFF1E3A5F),
  mediumBadgeFg = Color(0xFF60A5FA),
  hardBadgeBg = Color(0xFF452B0B),
  hardBadgeFg = Color(0xFFFBBF24),
  expertBadgeBg = Color(0xFF4C1D1D),
  expertBadgeFg = Color(0xFFF87171),
)

val LocalSudokuBoardColors = staticCompositionLocalOf { LightBoardColors }

val AppShapes = Shapes(
  small = RoundedCornerShape(10.dp),
  medium = RoundedCornerShape(16.dp),
  large = RoundedCornerShape(24.dp),
)

@Composable
fun SudokuTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
  val boardColors = if (darkTheme) DarkBoardColors else LightBoardColors

  CompositionLocalProvider(LocalSudokuBoardColors provides boardColors) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = AppTypography,
      shapes = AppShapes,
      content = content,
    )
  }
}
