package io.github.nahaichukplaton.blstats.feature.profile

import androidx.compose.foundation.lazy.LazyListScope

/**
 * Блок, который другой модуль добавляет под статистику профиля (например, список скоров).
 *
 * @property refresh обновить блок; вызывается вместе с обновлением профиля.
 * @property items добавляет элементы блока в `LazyColumn` профиля. Горизонтальные и вертикальные отступы
 * блок задаёт сам, поэтому хост не должен добавлять расстояние между его элементами (`spacedBy` и т. п.).
 * Ключи элементов должны быть уникальны во всём списке хоста: начинайте их с префикса своего модуля.
 */
class ProfileSection(
    val refresh: () -> Unit,
    val items: LazyListScope.() -> Unit,
) {
    companion object {
        /** Пустой блок: профиль без списка под статистикой. */
        val None = ProfileSection(refresh = {}, items = {})
    }
}

/** Pull-to-refresh обновляет и профиль, и подключённый [section]. */
internal fun refreshProfile(onEvent: (ProfileEvent) -> Unit, section: ProfileSection) {
    onEvent(ProfileEvent.Refresh)
    section.refresh()
}
