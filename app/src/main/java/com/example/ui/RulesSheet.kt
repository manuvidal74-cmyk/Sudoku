package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.SudokuVariant
import com.example.ui.theme.LocalSudokuBoardColors

private data class VariantRuleGuide(
  val title: String,
  val summary: String,
  val bullets: List<String>,
  val tip: String,
)

private fun ruleGuideFor(variant: SudokuVariant): VariantRuleGuide = when (variant) {
  SudokuVariant.CLASSIC -> VariantRuleGuide(
    title = "Sudoku Clásico (9×9)",
    summary = "Completa la cuadrícula de 9×9 casillas con los números del 1 al 9 sin repetir ninguno.",
    bullets = listOf(
      "Cada fila horizontal debe contener los dígitos del 1 al 9 una sola vez.",
      "Cada columna vertical debe contener los dígitos del 1 al 9 una sola vez.",
      "Cada subcuadrícula de 3×3 (delimitada por líneas gruesas) debe incluir del 1 al 9 sin repeticiones.",
    ),
    tip = "Usa el modo Notas en casillas con 2 o 3 opciones posibles y busca números que solo quepan en un sitio dentro de una caja 3×3.",
  )

  SudokuVariant.KILLER -> VariantRuleGuide(
    title = "Killer Sudoku",
    summary = "Combina el Sudoku clásico con sumas aritméticas dentro de jaulas delimitadas por líneas discontinuas.",
    bullets = listOf(
      "Se mantienen todas las reglas del Sudoku clásico en filas, columnas y cajas 3×3.",
      "La suma de los números dentro de cada jaula punteada debe ser igual al número pequeño indicado en su esquina superior izquierda.",
      "Dentro de una misma jaula nunca puede repetirse ningún dígito, aunque abarque varias cajas 3×3.",
    ),
    tip = "La suma total de cualquier fila, columna o caja 3×3 es siempre 45. Si conoces la suma de las jaulas que la forman, puedes deducir casillas que sobresalen.",
  )

  SudokuVariant.IRREGULAR -> VariantRuleGuide(
    title = "Sudoku Irregular",
    summary = "Las cajas tradicionales de 3×3 se sustituyen por 9 regiones poliformas de colores con formas únicas.",
    bullets = listOf(
      "Cada fila debe contener todos los dígitos del 1 al 9 sin repetir.",
      "Cada columna debe contener todos los dígitos del 1 al 9 sin repetir.",
      "Cada región irregular de 9 casillas (delimitada por bordes gruesos y color propio) debe contener del 1 al 9 sin repeticiones.",
    ),
    tip = "Fíjate en las regiones que sobresalen una o dos casillas hacia una fila o columna vecina: esa asimetría fuerza valores únicos rápidamente.",
  )

  SudokuVariant.SAMURAI -> VariantRuleGuide(
    title = "Sudoku Samurai",
    summary = "Cinco tableros 9×9 entrelazados en forma de cruz que comparten sus esquinas 3×3 con el tablero central.",
    bullets = listOf(
      "Cada uno de los 5 tableros (Centro y las 4 esquinas) sigue las reglas del Sudoku clásico de forma independiente.",
      "Las 4 cajas 3×3 de esquina del tablero central pertenecen simultáneamente al tablero central y al tablero exterior correspondiente.",
      "Cualquier número colocado en una zona compartida debe ser válido en ambos tableros a la vez.",
    ),
    tip = "Alterna fácilmente entre los 5 tableros desde el selector superior y empieza resolviendo las zonas compartidas, donde las restricciones dobles revelan dígitos pronto.",
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RulesBottomSheet(
  initialVariant: SudokuVariant,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var selectedVariant by remember(initialVariant) { mutableStateOf(initialVariant) }
  val guide = ruleGuideFor(selectedVariant)

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp)
        .padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Text(
        text = stringResource(R.string.rules_sheet_title),
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
      )

      LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(vertical = 2.dp),
      ) {
        items(SudokuVariant.entries, key = { it.id }) { variant ->
          FilterChip(
            selected = variant == selectedVariant,
            onClick = { selectedVariant = variant },
            label = { Text(variantLabel(variant)) },
            modifier = Modifier.testTag("rules_tab_${variant.id}"),
          )
        }
      }

      Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.padding(16.dp),
          horizontalArrangement = Arrangement.spacedBy(16.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          VariantMiniDiagram(
            variant = selectedVariant,
            modifier = Modifier.size(68.dp),
          )
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
              text = guide.title,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = guide.summary,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        guide.bullets.forEach { bullet ->
          Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top,
          ) {
            Icon(
              imageVector = Icons.Filled.CheckCircleOutline,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier
                .padding(top = 2.dp)
                .size(18.dp),
            )
            Text(
              text = bullet,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
        }
      }

      Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.padding(14.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.Top,
        ) {
          Box(
            modifier = Modifier
              .size(28.dp)
              .background(MaterialTheme.colorScheme.secondary, CircleShape),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Filled.Lightbulb,
              contentDescription = null,
              tint = Color.White,
              modifier = Modifier.size(16.dp),
            )
          }
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = stringResource(R.string.rules_tip_label),
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Text(
              text = guide.tip,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
          }
        }
      }

      Button(
        onClick = onDismiss,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
          .fillMaxWidth()
          .height(48.dp)
          .testTag("rules_close_button"),
      ) {
        Text(stringResource(R.string.rules_got_it))
      }
    }
  }
}

@Composable
private fun VariantMiniDiagram(
  variant: SudokuVariant,
  modifier: Modifier = Modifier,
) {
  val primary = MaterialTheme.colorScheme.primary
  val secondary = MaterialTheme.colorScheme.secondary
  val boardColors = LocalSudokuBoardColors.current

  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    when (variant) {
      SudokuVariant.CLASSIC -> {
        drawRect(color = boardColors.boardSurface, size = size)
        val step = w / 3f
        for (i in 1..2) {
          drawLine(primary, Offset(i * step, 0f), Offset(i * step, h), strokeWidth = 2.dp.toPx())
          drawLine(primary, Offset(0f, i * step), Offset(w, i * step), strokeWidth = 2.dp.toPx())
        }
        drawRect(color = primary, size = size, style = Stroke(2.dp.toPx()))
      }

      SudokuVariant.KILLER -> {
        drawRect(color = boardColors.boardSurface, size = size)
        val cell = w / 3f
        drawRect(color = boardColors.thinLine, size = size, style = Stroke(1.5.dp.toPx()))
        val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 4f), 0f)
        val inset = 4.dp.toPx()
        // L-shaped cage preview
        drawRect(
          color = secondary,
          topLeft = Offset(inset, inset),
          size = Size(cell * 2 - inset * 2, cell * 2 - inset * 2),
          style = Stroke(width = 2.dp.toPx(), pathEffect = dash),
        )
        drawRect(
          color = primary,
          topLeft = Offset(cell * 2 + inset, inset),
          size = Size(cell - inset * 2, cell * 3 - inset * 2),
          style = Stroke(width = 2.dp.toPx(), pathEffect = dash),
        )
      }

      SudokuVariant.IRREGULAR -> {
        val c = w / 3f
        val tints = boardColors.irregularTints
        // Step-shaped regions
        drawRect(tints[0], Offset(0f, 0f), Size(c * 2, c))
        drawRect(tints[0], Offset(0f, c), Size(c, c))
        drawRect(tints[1], Offset(c * 2, 0f), Size(c, c * 2))
        drawRect(tints[1], Offset(c, c), Size(c, c))
        drawRect(tints[3], Offset(0f, c * 2), Size(c * 3, c))
        drawRect(color = primary, size = size, style = Stroke(2.dp.toPx()))
        drawLine(primary, Offset(c * 2, 0f), Offset(c * 2, c), 2.dp.toPx())
        drawLine(primary, Offset(c, c), Offset(c * 2, c), 2.dp.toPx())
        drawLine(primary, Offset(c, c), Offset(c, c * 2), 2.dp.toPx())
        drawLine(primary, Offset(0f, c * 2), Offset(w, c * 2), 2.dp.toPx())
      }

      SudokuVariant.SAMURAI -> {
        val u = w / 7f
        // 4 outer corners + center overlapping
        drawRect(primary.copy(alpha = 0.22f), Offset(0f, 0f), Size(u * 3, u * 3))
        drawRect(primary.copy(alpha = 0.22f), Offset(u * 4, 0f), Size(u * 3, u * 3))
        drawRect(primary.copy(alpha = 0.22f), Offset(0f, u * 4), Size(u * 3, u * 3))
        drawRect(primary.copy(alpha = 0.22f), Offset(u * 4, u * 4), Size(u * 3, u * 3))
        drawRect(secondary.copy(alpha = 0.35f), Offset(u * 2, u * 2), Size(u * 3, u * 3))
        listOf(
          Offset(0f, 0f),
          Offset(u * 4, 0f),
          Offset(0f, u * 4),
          Offset(u * 4, u * 4),
          Offset(u * 2, u * 2),
        ).forEach { tl ->
          drawRect(primary, tl, Size(u * 3, u * 3), style = Stroke(1.5.dp.toPx()))
        }
      }
    }
  }
}

@Composable
fun variantLabel(variant: SudokuVariant): String = when (variant) {
  SudokuVariant.CLASSIC -> stringResource(R.string.variant_classic)
  SudokuVariant.KILLER -> stringResource(R.string.variant_killer)
  SudokuVariant.IRREGULAR -> stringResource(R.string.variant_irregular)
  SudokuVariant.SAMURAI -> stringResource(R.string.variant_samurai)
}

@Composable
fun variantShortDescription(variant: SudokuVariant): String = when (variant) {
  SudokuVariant.CLASSIC -> stringResource(R.string.variant_classic_short)
  SudokuVariant.KILLER -> stringResource(R.string.variant_killer_short)
  SudokuVariant.IRREGULAR -> stringResource(R.string.variant_irregular_short)
  SudokuVariant.SAMURAI -> stringResource(R.string.variant_samurai_short)
}
