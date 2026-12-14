package io.github.nahaichukplaton.blstats.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.nahaichukplaton.blstats.core.data.repository.Appearance
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsBackground
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.feature.settings.palette
import io.github.nahaichukplaton.blstats.feature.settings.shapes
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * Общий `onCreate` двух Activity настройки: отмена по умолчанию, проверка ID, edge-to-edge, тема и выход по эффекту.
 * Звать после `super.onCreate`.
 *
 * `effects` и `state` берутся лениво: у отклонённого чужого ID ViewModel не создаётся.
 *
 * @param receiver приёмник вида виджета, который настраивает Activity.
 * @param appearance тема и форма кнопок из состояния экрана.
 * @param content сам экран: состояние и отступы под системные панели.
 */
internal fun <S> AppCompatActivity.hostWidgetConfig(
    receiver: Class<*>,
    effects: () -> Flow<WidgetConfigEffect>,
    state: () -> StateFlow<S>,
    appearance: (S) -> Appearance,
    content: @Composable (S, Modifier) -> Unit,
) {
    val appWidgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
    // Первым делом: назад, свайп и закрытие системой должны вернуть «отмену», иначе лаунчер оставит пустой виджет.
    setResult(Activity.RESULT_CANCELED, configResultIntent(appWidgetId))
    if (!acceptsWidget(appWidgetId, receiver)) {
        finish()
        return
    }
    enableEdgeToEdge()
    val effectFlow = effects()
    val stateFlow = state()
    setContent {
        val current by stateFlow.collectAsStateWithLifecycle()
        LaunchedEffect(Unit) {
            effectFlow.collect { effect ->
                when (effect) {
                    is WidgetConfigEffect.Finish -> {
                        if (effect.saved) setResult(Activity.RESULT_OK, configResultIntent(appWidgetId))
                        finish()
                    }
                }
            }
        }
        val look = appearance(current)
        BlStatsTheme(palette = look.theme.palette(), shapes = look.buttonShape.shapes()) {
            BlStatsBackground {
                content(current, Modifier.safeDrawingPadding())
            }
        }
    }
}
