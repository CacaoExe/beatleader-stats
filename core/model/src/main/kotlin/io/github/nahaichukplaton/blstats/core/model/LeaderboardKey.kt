package io.github.nahaichukplaton.blstats.core.model

/**
 * Ключ «одной и той же карты» для сравнения игроков: hash + сложность + режим.
 *
 * Hash приводится к нижнему регистру: BeatLeader и BeatSaver отдают его в разном регистре.
 */
class LeaderboardKey(
    hash: String,
    val difficulty: Difficulty,
    val mode: String,
) {
    val hash: String = hash.lowercase()

    override fun equals(other: Any?): Boolean =
        other is LeaderboardKey && hash == other.hash && difficulty == other.difficulty && mode == other.mode

    override fun hashCode(): Int = listOf(hash, difficulty, mode).hashCode()

    override fun toString(): String = "LeaderboardKey(hash=$hash, difficulty=$difficulty, mode=$mode)"
}
