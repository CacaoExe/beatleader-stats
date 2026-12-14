package io.github.nahaichukplaton.blstats.widget

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import dagger.hilt.android.AndroidEntryPoint
import io.github.nahaichukplaton.blstats.core.data.repository.Appearance

/**
 * Настройка виджета сравнения: система (лаунчер) открывает её при добавлении и при долгом нажатии «Reconfigure»,
 * приложение — кнопкой «Add widget» в «Сравнении» и «Add compare widget» в настройках (без ID: виджета ещё нет).
 */
@AndroidEntryPoint
class CompareWidgetConfigActivity : AppCompatActivity() {
    private val viewModel: CompareWidgetConfigViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        hostWidgetConfig(
            receiver = CompareWidgetReceiver::class.java,
            effects = { viewModel.effect },
            state = { viewModel.uiState },
            appearance = { Appearance(it.theme, it.buttonShape) },
        ) { state, modifier ->
            CompareWidgetConfigScreen(
                state = state,
                onEvent = viewModel::onEvent,
                modifier = modifier,
            )
        }
    }

    companion object {
        /** Интент настройки нового виджета сравнения (до его постановки). */
        fun newWidgetIntent(context: Context): Intent =
            Intent(context, CompareWidgetConfigActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
