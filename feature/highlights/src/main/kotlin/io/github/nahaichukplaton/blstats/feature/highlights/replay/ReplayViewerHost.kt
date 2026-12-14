package io.github.nahaichukplaton.blstats.feature.highlights.replay

/**
 * Домены BeatLeader. Просмотрщик переезжал с `replay.beatleader.xyz` на `replay.beatleader.com`
 * (старый адрес отвечает редиректом), поэтому доверяем обоим доменам целиком, а не одному хосту.
 */
private val ViewerDomains = listOf("beatleader.com", "beatleader.xyz")

/**
 * Страница с этим хостом остаётся во встроенном просмотрщике; всё остальное уходит в браузер.
 *
 * @param host хост ссылки; `null`, если у ссылки его нет.
 */
internal fun isReplayViewerHost(host: String?): Boolean {
    val normalized = host?.lowercase() ?: return false
    return ViewerDomains.any { domain -> normalized == domain || normalized.endsWith(".$domain") }
}

/** Наружу, в браузер, уходят только веб-ссылки: `intent:`, `market:`, `javascript:` и прочее игнорируется. */
internal fun isWebLink(url: String): Boolean =
    url.startsWith("https://", ignoreCase = true) || url.startsWith("http://", ignoreCase = true)
