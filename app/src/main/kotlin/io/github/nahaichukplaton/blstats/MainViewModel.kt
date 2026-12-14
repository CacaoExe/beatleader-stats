package io.github.nahaichukplaton.blstats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.nahaichukplaton.blstats.core.data.repository.Appearance
import io.github.nahaichukplaton.blstats.core.data.repository.ThemeRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** Держит выбранные цвета и форму кнопок между пересозданиями Activity; `null` — первое значение ещё не пришло. */
@HiltViewModel
class MainViewModel @Inject constructor(themeRepository: ThemeRepository) : ViewModel() {
    val appearance: StateFlow<Appearance?> = themeRepository.appearance
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val pendingLink = MutableStateFlow<AppLink?>(null)

    /** Ссылка из уведомления, которую экран ещё не открыл; `null`, когда её нет или она уже обработана. */
    val link: StateFlow<AppLink?> = pendingLink

    /** Запоминает ссылку из интента запуска. `null` (обычный запуск) ничего не меняет. */
    fun onLink(link: AppLink?) {
        if (link != null) pendingLink.value = link
    }

    /** Ссылка открыта: поворот экрана не должен открывать её второй раз. */
    fun onLinkHandled() {
        pendingLink.value = null
    }
}
