package org.churchpresenter.crossword.data

enum class Direction { ACROSS, DOWN }

data class ClueEntry(
    val number: Int = 1,
    val direction: Direction = Direction.ACROSS,
    val clue: String = "",
    val answer: String = "",
)

data class GridCell(
    val letter: Char,
    val clueNumber: Int? = null,
)

data class RenderedPuzzle(
    val grid: Map<Pair<Int, Int>, GridCell>,
    val rows: Int,
    val cols: Int,
    val clues: List<ClueEntry>,
    // clue numbers actually placed in the grid
    val placedNumbers: Set<Int>,
    // final direction used per clue number
    val placedDirections: Map<Int, Direction> = emptyMap(),
    // final (row, col) per clue number, normalized to (0,0)
    val placedPositions: Map<Int, Pair<Int, Int>> = emptyMap(),
)
