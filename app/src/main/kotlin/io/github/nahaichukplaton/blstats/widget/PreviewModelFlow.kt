// В файле главная — функция previewModelFlow, а PreviewInputs только её вход.
@file:Suppress("MatchingDeclarationName")

package io.github.nahaichukplaton.blstats.widget

import io.github.nahaichukplaton.blstats.core.data.repository.Appearance
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onStart

/** Всё, из чего собирается модель превью: настройка, данные игрока (или пары) и внешний вид. */
internal class PreviewInputs<C : Any, S>(val config: C, val state: S, val appearance: Appearance)

/**
 * Поток моделей превью для обоих экранов настройки. Картинки грузятся в своей стадии: она перезапускается, только
 * когда поменялся [imagesKey], поэтому правка, не задевающая картинки (непрозрачность, переключатель текста), не
 * отменяет загрузку и применяется сразу. Пока картинки не готовы (первое открытие, смена аватара), модель
 * собирается с [noImages]: превью появляется без ожидания сети. Картинки от прежнего ключа в новую модель не
 * попадают. `null` — пока настройка читается; первым значением идёт `null`.
 */
// Входы, ключ, загрузка и сборка — разные роли одной функции; в один объект их группировать незачем.
@Suppress("LongParameterList")
@OptIn(ExperimentalCoroutinesApi::class)
internal fun <C : Any, S, K : Any, I : Any, M : Any> previewModelFlow(
    config: Flow<C?>,
    state: Flow<S>,
    appearance: Flow<Appearance>,
    noImages: I,
    imagesKey: (PreviewInputs<C, S>) -> K,
    loadImages: suspend (PreviewInputs<C, S>) -> I,
    build: (PreviewInputs<C, S>, I) -> M,
): Flow<M?> {
    val inputs: Flow<PreviewInputs<C, S>?> = combine(config, state, appearance) { config, state, appearance ->
        config?.let { PreviewInputs(it, state, appearance) }
    }
    val loaded: Flow<Pair<K, I>?> = inputs
        .filterNotNull()
        .map { imagesKey(it) to it }
        .distinctUntilChangedBy { it.first }
        .mapLatest<Pair<K, PreviewInputs<C, S>>, Pair<K, I>?> { (key, input) -> key to loadImages(input) }
        .onStart { emit(null) }
    return combine(inputs, loaded) { input, images ->
        input?.let {
            val ready = images?.takeIf { (key, _) -> key == imagesKey(it) }?.second
            build(it, ready ?: noImages)
        }
    }.onStart { emit(null) }
}
