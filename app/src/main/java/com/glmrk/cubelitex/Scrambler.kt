package com.glmrk.cubelitex

import org.worldcubeassociation.tnoodle.puzzle.FaceTurningOctahedronPuzzle
import org.worldcubeassociation.tnoodle.puzzle.FourByFourCubePuzzle
import org.worldcubeassociation.tnoodle.puzzle.SquareOnePuzzle
import org.worldcubeassociation.tnoodle.puzzle.ThreeByThreeCubePuzzle
import org.worldcubeassociation.tnoodle.puzzle.TwoByTwoCubePuzzle

/**
 * WCA scrambles from TNoodle's split scramble libraries:
 *  - 3x3 -> lib-scrambles + scrambler-min2phase
 *  - 4x4 -> lib-scrambles + scrambler-threephase
 *  - sq1 -> lib-scrambles + scrambler-sq12phase
 *  - fto -> lib-scrambles + scrambler-fto3phase
 *  - 2x2 -> lib-scrambles alone (no separate phase solver)
 * Slow on first use (each puzzle lazily builds its move tables): call [gen] off the main thread.
 */
object Scrambler {
    private val two by lazy { TwoByTwoCubePuzzle() }
    private val three by lazy { ThreeByThreeCubePuzzle() }
    private val four by lazy { FourByFourCubePuzzle() }
    private val sq1 by lazy { SquareOnePuzzle() }
    private val fto by lazy { FaceTurningOctahedronPuzzle() }

    /** Cross trainer shares the 3x3 scrambler. */
    fun key(event: String) = if (event == "2x2" || event == "4x4" || event == "sq1" || event == "fto") event else "3x3"

    fun gen(event: String): String {
        val puzzle = when (key(event)) {
            "2x2" -> two; "4x4" -> four; "sq1" -> sq1; "fto" -> fto; else -> three
        }
        // one scramble at a time per puzzle: the TNoodle objects are shared
        return synchronized(puzzle) { puzzle.generateScramble().trim() }
    }
}
