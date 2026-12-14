package io.github.nahaichukplaton.blstats.core.data.widget

import kotlinx.coroutines.flow.StateFlow

/** Какой из виджетов приложения ставят. */
enum class WidgetKind {
    /** Профиль: PP, ранг и недельные изменения. */
    Profile,

    /** Сравнение: закреплённая в «Сравнении» пара. */
    Compare,
}

/**
 * Просьба к системе поставить виджет приложения на главный экран; реализация живёт в `:app` рядом с виджетами.
 *
 * Постановка идёт в два шага: [startConfiguration] открывает настройку вида нового виджета, а по её «Done»
 * экран настройки зовёт [requestPin]. Оба берут вид виджета ([WidgetKind]; по умолчанию профиль).
 */
interface WidgetPinner {
    /** Умеет ли лаунчер принять запрос; если нет, пользователь ставит виджет вручную. */
    val isSupported: Boolean

    /** Отказали ли в последнем запросе [requestPin] (лаунчер или оболочка); [startConfiguration] это сбрасывает. */
    val pinRefused: StateFlow<Boolean>

    /** Открывает настройку нового виджета вида [kind] (ещё не поставленного). */
    fun startConfiguration(kind: WidgetKind = WidgetKind.Profile)

    /**
     * Просит систему поставить виджет вида [kind]. `false` — запрос не принят (лаунчер или оболочка отказали);
     * `true` не значит, что виджет уже поставлен: об этом сообщает обратный вызов системы.
     */
    fun requestPin(kind: WidgetKind = WidgetKind.Profile): Boolean
}
