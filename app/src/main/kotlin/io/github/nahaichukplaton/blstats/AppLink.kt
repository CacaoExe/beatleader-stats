package io.github.nahaichukplaton.blstats

import android.content.Context
import android.content.Intent
import androidx.core.net.toUri

/**
 * Куда приложение должно перейти после запуска из уведомления.
 *
 * Ссылка кладётся в `data` интента (`blstats://score/123`), а не в extra: у интентов, равных по `data`,
 * `PendingIntent` не склеиваются, и разные уведомления открывают разные скоры. Новый экран (например,
 * лидерборд карты) добавляется новым наследником и веткой в [from] и в `BlStatsApp`.
 */
sealed interface AppLink {
    /** Экран деталей скора. */
    data class ScoreDetails(val scoreId: Long) : AppLink

    /** Профиль игрока (`blstats://player/{id}`); ID только из цифр (Steam и Oculus). */
    data class PlayerProfile(val playerId: String) : AppLink

    /** Сравнение пары игроков (`blstats://compare/{a}/{b}`); ID только из цифр. */
    data class Comparison(val playerAId: String, val playerBId: String) : AppLink

    /** Поиск игрока (`blstats://search`): оттуда закрепляют профиль. */
    data object FindPlayer : AppLink

    companion object {
        private const val SCHEME = "blstats"
        private const val HOST_SCORE = "score"
        private const val HOST_PLAYER = "player"
        private const val HOST_COMPARE = "compare"
        private const val HOST_SEARCH = "search"
        private const val MAX_PLAYER_ID_LENGTH = 20

        /** Ссылка из интента запуска; `null` для обычного запуска и незнакомых ссылок. */
        fun from(intent: Intent?): AppLink? {
            val uri = intent?.data?.takeIf { it.scheme == SCHEME } ?: return null
            return when (uri.host) {
                HOST_SCORE -> uri.pathSegments?.singleOrNull()?.toLongOrNull()?.takeIf { it > 0 }?.let(::ScoreDetails)
                HOST_PLAYER -> uri.pathSegments?.singleOrNull()?.takeIf(::isPlayerId)?.let(::PlayerProfile)
                HOST_COMPARE -> uri.pathSegments?.takeIf { it.size == 2 && it.all(::isPlayerId) }
                    ?.let { (a, b) -> Comparison(a, b) }
                HOST_SEARCH -> FindPlayer.takeIf { uri.pathSegments.isNullOrEmpty() }
                else -> null
            }
        }

        /** Допустимый ID игрока: от 1 до 20 цифр. */
        internal fun isPlayerId(id: String) = id.length in 1..MAX_PLAYER_ID_LENGTH && id.all { it in '0'..'9' }

        /** Интент запуска приложения на профиле игрока [playerId] (цифры, как в [PlayerProfile]). */
        fun playerIntent(context: Context, playerId: String): Intent =
            launchIntent(context, HOST_PLAYER, playerId)

        /** Интент запуска приложения на сравнении игроков [playerAId] и [playerBId] (цифры, как в [PlayerProfile]). */
        fun compareIntent(context: Context, playerAId: String, playerBId: String): Intent =
            launchIntent(context, HOST_COMPARE, "$playerAId/$playerBId")

        /** Интент запуска приложения на скоре [scoreId]. */
        fun scoreIntent(context: Context, scoreId: Long): Intent =
            launchIntent(context, HOST_SCORE, "$scoreId")

        /** Интент запуска приложения на поиске игрока. */
        fun findPlayerIntent(context: Context): Intent = launchIntent(context, HOST_SEARCH, path = "")

        private fun launchIntent(context: Context, host: String, path: String): Intent =
            Intent(context, MainActivity::class.java)
                .setData("$SCHEME://$host/$path".toUri())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    }
}
