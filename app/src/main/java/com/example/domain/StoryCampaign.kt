package com.example.domain

enum class StoryRank(
  val level: Int,
  val minXp: Long,
) {
  APPRENTICE(1, 0L),
  EXPLORER(2, 350L),
  TACTICIAN(3, 950L),
  MASTER(4, 1900L),
  GRANDMASTER(5, 3200L);

  companion object {
    fun fromXp(xp: Long): StoryRank =
      entries.lastOrNull { xp >= it.minXp } ?: APPRENTICE

    fun nextRank(current: StoryRank): StoryRank? =
      entries.firstOrNull { it.level == current.level + 1 }
  }
}

data class StoryChapter(
  val id: Int,
  val title: String,
  val subtitle: String,
  val targetDifficulty: SudokuDifficulty,
)

data class StoryStage(
  val id: Int,
  val chapterId: Int,
  val title: String,
  val description: String,
  val variant: SudokuVariant,
  val difficulty: SudokuDifficulty,
) {
  val docId: String
    get() = StoryCampaign.stageDocId(id)
}

data class StoryProgress(
  val highestUnlockedStage: Int = 1,
  val totalXp: Long = 0L,
  val currentStreak: Int = 0,
  val stageStars: List<Int> = List(StoryCampaign.TOTAL_STAGES) { 0 },
  val stageBestScores: List<Long> = List(StoryCampaign.TOTAL_STAGES) { 0L },
  val stageBestTimes: List<Long> = List(StoryCampaign.TOTAL_STAGES) { 0L },
) {
  val totalStars: Int
    get() = stageStars.sum()

  val maxStars: Int
    get() = StoryCampaign.TOTAL_STAGES * 3

  val completedCount: Int
    get() = stageStars.count { it > 0 }

  val rank: StoryRank
    get() = StoryRank.fromXp(totalXp)

  fun starsFor(stageId: Int): Int = stageStars.getOrElse(stageId - 1) { 0 }

  fun bestScoreFor(stageId: Int): Long = stageBestScores.getOrElse(stageId - 1) { 0L }

  fun bestTimeFor(stageId: Int): Long = stageBestTimes.getOrElse(stageId - 1) { 0L }

  fun isUnlocked(stageId: Int): Boolean = stageId in 1..highestUnlockedStage
}

object StoryCampaign {
  const val TOTAL_STAGES = 20

  fun stageDocId(stageId: Int): String = "story_stage_${stageId.coerceIn(1, TOTAL_STAGES)}"

  fun parseStageIdFromDocId(docId: String): Int? {
    if (!docId.startsWith("story_stage_")) return null
    val num = docId.removePrefix("story_stage_").toIntOrNull() ?: return null
    return num.takeIf { it in 1..TOTAL_STAGES }
  }

  val chapters: List<StoryChapter> = listOf(
    StoryChapter(
      id = 1,
      title = "Capítulo 1 · Primeros Trazos",
      subtitle = "Arranca desde lo más sencillo y descubre las cuatro modalidades paso a paso.",
      targetDifficulty = SudokuDifficulty.EASY,
    ),
    StoryChapter(
      id = 2,
      title = "Capítulo 2 · Geometría y Sumas",
      subtitle = "Sube el ritmo combinando regiones irregulares, jaulas de cálculo y tableros medios.",
      targetDifficulty = SudokuDifficulty.MEDIUM,
    ),
    StoryChapter(
      id = 3,
      title = "Capítulo 3 · Mente Táctica",
      subtitle = "Pocas pistas iniciales, deducción pura y pruebas largas sin margen de azar.",
      targetDifficulty = SudokuDifficulty.HARD,
    ),
    StoryChapter(
      id = 4,
      title = "Capítulo 4 · Gran Maestro",
      subtitle = "El reto definitivo alternando todas las variantes al nivel máximo.",
      targetDifficulty = SudokuDifficulty.EXPERT,
    ),
  )

  val stages: List<StoryStage> = listOf(
    // Capítulo 1 (Nivel bajo / Fácil alternando variantes)
    StoryStage(
      id = 1,
      chapterId = 1,
      title = "El Despertar del 9×9",
      description = "Tu punto de partida clásico para afianzar filas, columnas y bloques.",
      variant = SudokuVariant.CLASSIC,
      difficulty = SudokuDifficulty.EASY,
    ),
    StoryStage(
      id = 2,
      chapterId = 1,
      title = "Formas Cambiantes",
      description = "Primer contacto con bloques irregulares de colores únicos.",
      variant = SudokuVariant.IRREGULAR,
      difficulty = SudokuDifficulty.EASY,
    ),
    StoryStage(
      id = 3,
      chapterId = 1,
      title = "Primeras Jaulas",
      description = "Combina el Sudoku clásico con sumas exactas dentro de cada jaula.",
      variant = SudokuVariant.KILLER,
      difficulty = SudokuDifficulty.EASY,
    ),
    StoryStage(
      id = 4,
      chapterId = 1,
      title = "Ritmo y Precisión",
      description = "Vuelve al 9×9 clásico buscando cero errores para subir tu maestría.",
      variant = SudokuVariant.CLASSIC,
      difficulty = SudokuDifficulty.EASY,
    ),
    StoryStage(
      id = 5,
      chapterId = 1,
      title = "Prueba del Aprendiz",
      description = "Cinco tableros conectados en cruz en dificultad accesible.",
      variant = SudokuVariant.SAMURAI,
      difficulty = SudokuDifficulty.EASY,
    ),

    // Capítulo 2 (Nivel Medio alternando variantes)
    StoryStage(
      id = 6,
      chapterId = 2,
      title = "Líneas Quebradas",
      description = "Regiones sinuosas con menos pistas para entrenar el escaneo visual.",
      variant = SudokuVariant.IRREGULAR,
      difficulty = SudokuDifficulty.MEDIUM,
    ),
    StoryStage(
      id = 7,
      chapterId = 2,
      title = "Aritmética Mental",
      description = "Jaulas más amplias donde las combinaciones de suma mandan.",
      variant = SudokuVariant.KILLER,
      difficulty = SudokuDifficulty.MEDIUM,
    ),
    StoryStage(
      id = 8,
      chapterId = 2,
      title = "Equilibrio Clásico",
      description = "Deducción intermedia con notas de candidatos bien ordenadas.",
      variant = SudokuVariant.CLASSIC,
      difficulty = SudokuDifficulty.MEDIUM,
    ),
    StoryStage(
      id = 9,
      chapterId = 2,
      title = "Laberinto Oculto",
      description = "Bordes irregulares que exigen leer las intersecciones entre zonas.",
      variant = SudokuVariant.IRREGULAR,
      difficulty = SudokuDifficulty.MEDIUM,
    ),
    StoryStage(
      id = 10,
      chapterId = 2,
      title = "El Templo Samurai",
      description = "Domina las esquinas compartidas entre los 5 tableros en nivel medio.",
      variant = SudokuVariant.SAMURAI,
      difficulty = SudokuDifficulty.MEDIUM,
    ),

    // Capítulo 3 (Nivel Difícil alternando variantes)
    StoryStage(
      id = 11,
      chapterId = 3,
      title = "Precisión Pura",
      description = "Tablero exigente donde cada nota cuenta desde el primer minuto.",
      variant = SudokuVariant.CLASSIC,
      difficulty = SudokuDifficulty.HARD,
    ),
    StoryStage(
      id = 12,
      chapterId = 3,
      title = "Sumas Silenciosas",
      description = "Tablero Killer prácticamente vacío: deduce todo por las jaulas.",
      variant = SudokuVariant.KILLER,
      difficulty = SudokuDifficulty.HARD,
    ),
    StoryStage(
      id = 13,
      chapterId = 3,
      title = "Rompecabezas Vivo",
      description = "Regiones asimétricas de nivel difícil con parejas y tríos ocultos.",
      variant = SudokuVariant.IRREGULAR,
      difficulty = SudokuDifficulty.HARD,
    ),
    StoryStage(
      id = 14,
      chapterId = 3,
      title = "Cálculo Cruzado",
      description = "Usa la regla del 45 para descifrar jaulas que cruzan varios bloques.",
      variant = SudokuVariant.KILLER,
      difficulty = SudokuDifficulty.HARD,
    ),
    StoryStage(
      id = 15,
      chapterId = 3,
      title = "Senda del Maestro",
      description = "Gran desafío Samurai: coordina los cinco subtableros sin bloquearte.",
      variant = SudokuVariant.SAMURAI,
      difficulty = SudokuDifficulty.HARD,
    ),

    // Capítulo 4 (Nivel Experto alternando variantes)
    StoryStage(
      id = 16,
      chapterId = 4,
      title = "Sin Red",
      description = "Clásico experto con un mínimo absoluto de pistas iniciales.",
      variant = SudokuVariant.CLASSIC,
      difficulty = SudokuDifficulty.EXPERT,
    ),
    StoryStage(
      id = 17,
      chapterId = 4,
      title = "Geometría Extrema",
      description = "Irregular de nivel experto para lectores avanzados de regiones.",
      variant = SudokuVariant.IRREGULAR,
      difficulty = SudokuDifficulty.EXPERT,
    ),
    StoryStage(
      id = 18,
      chapterId = 4,
      title = "Jaula Vacía",
      description = "Killer experto con jaulas grandes y deducción aritmética pura.",
      variant = SudokuVariant.KILLER,
      difficulty = SudokuDifficulty.EXPERT,
    ),
    StoryStage(
      id = 19,
      chapterId = 4,
      title = "Duelo Final",
      description = "Última prueba 9×9 irregular antes de la cumbre del modo historia.",
      variant = SudokuVariant.IRREGULAR,
      difficulty = SudokuDifficulty.EXPERT,
    ),
    StoryStage(
      id = 20,
      chapterId = 4,
      title = "La Corona Samurai",
      description = "El reto supremo: 369 casillas en nivel experto para consagrarte Gran Maestro.",
      variant = SudokuVariant.SAMURAI,
      difficulty = SudokuDifficulty.EXPERT,
    ),
  )

  fun stageById(stageId: Int): StoryStage? = stages.firstOrNull { it.id == stageId }

  fun calculateStars(mistakes: Long, hintsUsed: Long): Int = when {
    mistakes == 0L && hintsUsed <= 1L -> 3
    mistakes <= 2L && hintsUsed <= 3L -> 2
    else -> 1
  }

  fun calculateStageXp(
    stage: StoryStage,
    stars: Int,
    mistakes: Long,
    hintsUsed: Long,
    isFirstClear: Boolean,
  ): Long {
    val base = 90L + stage.id * 18L + when (stage.variant) {
      SudokuVariant.CLASSIC -> 0L
      SudokuVariant.IRREGULAR -> 20L
      SudokuVariant.KILLER -> 35L
      SudokuVariant.SAMURAI -> 65L
    }
    val starBonus = stars * 35L
    val precisionBonus = if (mistakes == 0L && hintsUsed == 0L) 45L else 0L
    val firstClearMultiplier = if (isFirstClear) 1.0 else 0.35
    return ((base + starBonus + precisionBonus) * firstClearMultiplier).toLong().coerceAtLeast(25L)
  }

  fun recordStageCompletion(
    current: StoryProgress,
    stage: StoryStage,
    elapsedSeconds: Long,
    mistakes: Long,
    hintsUsed: Long,
    score: Long,
  ): Pair<StoryProgress, Long> {
    val idx = stage.id - 1
    if (idx !in 0 until TOTAL_STAGES) return current to 0L

    val stars = calculateStars(mistakes, hintsUsed)
    val prevStars = current.stageStars.getOrElse(idx) { 0 }
    val isFirstClear = prevStars == 0
    val earnedXp = calculateStageXp(stage, stars, mistakes, hintsUsed, isFirstClear)

    val newStars = current.stageStars.toMutableList()
    newStars[idx] = maxOf(prevStars, stars)

    val newScores = current.stageBestScores.toMutableList()
    newScores[idx] = maxOf(newScores[idx], score)

    val newTimes = current.stageBestTimes.toMutableList()
    val safeElapsed = elapsedSeconds.coerceAtLeast(1L)
    newTimes[idx] = if (newTimes[idx] <= 0L) safeElapsed else minOf(newTimes[idx], safeElapsed)

    // Unlock next stage; if player is improving fast (3 stars & 0 mistakes), also unlock cleanly
    val nextUnlocked = maxOf(
      current.highestUnlockedStage,
      (stage.id + 1).coerceAtMost(TOTAL_STAGES),
    )

    val newStreak = if (mistakes == 0L) current.currentStreak + 1 else 0

    val updated = StoryProgress(
      highestUnlockedStage = nextUnlocked,
      totalXp = (current.totalXp + earnedXp).coerceAtMost(1_000_000L),
      currentStreak = newStreak.coerceAtMost(100),
      stageStars = newStars,
      stageBestScores = newScores,
      stageBestTimes = newTimes,
    )
    return updated to earnedXp
  }

  fun merge(a: StoryProgress, b: StoryProgress): StoryProgress {
    val mergedStars = List(TOTAL_STAGES) { idx ->
      maxOf(a.stageStars.getOrElse(idx) { 0 }, b.stageStars.getOrElse(idx) { 0 })
    }
    val mergedScores = List(TOTAL_STAGES) { idx ->
      maxOf(a.stageBestScores.getOrElse(idx) { 0L }, b.stageBestScores.getOrElse(idx) { 0L })
    }
    val mergedTimes = List(TOTAL_STAGES) { idx ->
      val tA = a.stageBestTimes.getOrElse(idx) { 0L }
      val tB = b.stageBestTimes.getOrElse(idx) { 0L }
      when {
        tA <= 0L -> tB
        tB <= 0L -> tA
        else -> minOf(tA, tB)
      }
    }
    return StoryProgress(
      highestUnlockedStage = maxOf(a.highestUnlockedStage, b.highestUnlockedStage).coerceIn(1, TOTAL_STAGES),
      totalXp = maxOf(a.totalXp, b.totalXp).coerceIn(0L, 1_000_000L),
      currentStreak = maxOf(a.currentStreak, b.currentStreak).coerceIn(0, 100),
      stageStars = mergedStars,
      stageBestScores = mergedScores,
      stageBestTimes = mergedTimes,
    )
  }
}
