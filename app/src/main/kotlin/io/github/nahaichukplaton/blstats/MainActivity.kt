package io.github.nahaichukplaton.blstats

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.ReportDrawn
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.getValue
import androidx.core.os.LocaleListCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.feature.settings.palette
import io.github.nahaichukplaton.blstats.feature.settings.shapes
import io.github.nahaichukplaton.blstats.navigation.BlStatsApp

/** AppCompatActivity, а не ComponentActivity: тема приложения построена на AppCompat. */
@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModel.onLink(AppLink.from(intent))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // До super.onCreate: меняет тему окна с Theme.BlStats.Starting на Theme.BlStats (AppCompat).
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        resetLegacyAppLocale()
        // Повторно ссылку не открываем: после поворота интент тот же, а ссылка уже обработана.
        if (savedInstanceState == null) viewModel.onLink(AppLink.from(intent))
        // Системный сплэш держится, пока ViewModel не отдаст первое значение темы.
        splash.setKeepOnScreenCondition { viewModel.appearance.value == null }
        // Все темы тёмные: значки системных панелей всегда светлые.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            val link by viewModel.link.collectAsStateWithLifecycle()
            // До первого значения из хранилища висит системный сплэш; значение держит ViewModel,
            // поэтому при повороте сплэша и чёрного кадра нет.
            val appearance by viewModel.appearance.collectAsStateWithLifecycle()
            appearance?.let {
                BlStatsTheme(palette = it.theme.palette(), shapes = it.buttonShape.shapes()) {
                    BlStatsApp(link = link, onLinkHandled = viewModel::onLinkHandled)
                    // «Нарисовано» = тема прочитана и первый экран (вкладка Home) скомпонован;
                    // данные из Room на Home не ждём. После этого система считает время запуска (reportFullyDrawn).
                    ReportDrawn()
                }
            }
        }
    }
}

/**
 * Сбрасывает язык приложения, выбранный в прошлых версиях. С Android 13 система хранит такой выбор (например, «ru»)
 * сама: интерфейс остался бы английским из-за отсутствующих переводов, а в системных настройках висел бы лишний
 * язык. Вызывается при каждом запуске; на Android 13+ первый сброс может один раз пересоздать activity, но цикла
 * нет: после сброса список пуст, и проверка isEmpty отсекает повторный вызов.
 */
private fun resetLegacyAppLocale() {
    if (!AppCompatDelegate.getApplicationLocales().isEmpty) {
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.getEmptyLocaleList())
    }
}
