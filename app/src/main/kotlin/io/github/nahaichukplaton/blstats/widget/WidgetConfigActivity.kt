package io.github.nahaichukplaton.blstats.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import dagger.hilt.android.AndroidEntryPoint
import io.github.nahaichukplaton.blstats.core.data.repository.Appearance

/** Результат настройки: `RESULT_OK`/`RESULT_CANCELED` с ID виджета, как требует `android:configure`. */
internal fun configResultIntent(appWidgetId: Int): Intent =
    Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)

/**
 * Настройка виджета: система (лаунчер) открывает её при добавлении и при долгом нажатии «Reconfigure»,
 * приложение — кнопкой «Add to home screen» в настройках (без ID: виджета ещё нет).
 */
@AndroidEntryPoint
class WidgetConfigActivity : AppCompatActivity() {
    private val viewModel: WidgetConfigViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        hostWidgetConfig(
            receiver = BlStatsWidgetReceiver::class.java,
            effects = { viewModel.effect },
            state = { viewModel.uiState },
            appearance = { Appearance(it.theme, it.buttonShape) },
        ) { state, modifier ->
            WidgetConfigScreen(
                state = state,
                onEvent = viewModel::onEvent,
                modifier = modifier,
            )
        }
    }

    companion object {
        /** Интент настройки нового виджета (до его постановки), для кнопки «Add to home screen». */
        fun newWidgetIntent(context: Context): Intent =
            Intent(context, WidgetConfigActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
