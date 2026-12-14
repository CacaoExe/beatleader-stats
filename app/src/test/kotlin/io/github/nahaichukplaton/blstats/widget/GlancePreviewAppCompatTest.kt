package io.github.nahaichukplaton.blstats.widget

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import io.github.nahaichukplaton.blstats.R
import io.github.nahaichukplaton.blstats.core.designsystem.component.SkillValues
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant

/** Хозяин превью как у экранов настройки: `AppCompatActivity` на теме приложения, у него есть фабрика AppCompat. */
class AppCompatTestActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(R.style.Theme_BlStats)
        super.onCreate(savedInstanceState)
    }
}

/**
 * Превью внутри `AppCompatActivity`, как в `WidgetConfigActivity`: фабрика AppCompat на activity превращает
 * `ImageView` разметки Glance в `AppCompatImageView`, а `RemoteViews` не умеет вызывать на нём `setImageBitmap`.
 * Лаунчер накладывает кадр с обычным контекстом, поэтому превью не должно накладывать его с контекстом activity.
 * `GlancePreviewTest` идёт на `ComponentActivity` без фабрики и этого не видит, потому нужен отдельный хозяин.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w480dp-h900dp")
class GlancePreviewAppCompatTest {
    /** Activity без записи в манифесте не запустится: регистрируем её до того, как правило её откроет. */
    private val registerActivity = object : ExternalResource() {
        override fun before() {
            val app = ApplicationProvider.getApplicationContext<Application>()
            shadowOf(app.packageManager)
                .addActivityIfNotPresent(ComponentName(app, AppCompatTestActivity::class.java))
        }
    }
    private val composeRule = createAndroidComposeRule<AppCompatTestActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(registerActivity).around(composeRule)

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val probe = PreviewProbe()
    private val size = DpSize(180.dp, 110.dp)
    private val opponent = WidgetState.Profile(
        name = "Opponent",
        pp = "9,083.81",
        rank = "#8,725",
        ppChange = WidgetChange("+74.85", WidgetTrend.Up, "74.85"),
        rankChange = WidgetChange("+1,234", WidgetTrend.Up, "1,234"),
        country = "UA #12,210",
        skills = SkillValues(acc = 6100.0, tech = 820.0, pass = 2200.0),
        lastScore = null,
        updatedAt = Instant.parse("2026-12-01T10:00:00Z"),
    )

    private fun View.imageViews(): List<ImageView> = buildList {
        if (this@imageViews is ImageView) add(this@imageViews)
        if (this@imageViews is ViewGroup) {
            for (i in 0 until childCount) addAll(getChildAt(i).imageViews())
        }
    }

    @Test
    fun `the preview shows the widget in an appcompat activity`() {
        val model = profileModel(context, opponent)
        composeRule.setContent {
            val host = LocalView.current
            SideEffect { probe.host = host }
            WidgetGlancePreview(model, size)
        }

        composeRule.awaitPreview(probe, "shows the widget in an appcompat activity") { "Opponent" in it }

        assertTrue("9,083.81 pp" in probe.texts())
        assertTrue("the frame has no images", probe.frame()!!.imageViews().isNotEmpty())
    }
}
