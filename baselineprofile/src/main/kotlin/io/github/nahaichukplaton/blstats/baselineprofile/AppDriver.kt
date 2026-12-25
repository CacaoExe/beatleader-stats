package io.github.nahaichukplaton.blstats.baselineprofile

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until

/** ID приложения, которое гоняют тесты. Совпадает с `applicationId` в `:app`. */
internal const val TARGET_PACKAGE = "io.github.nahaichukplaton.blstats"

private const val SHORT_TIMEOUT_MS = 5_000L
private const val NETWORK_TIMEOUT_MS = 30_000L

/** Сравнение догружает до сотни скоров с паузами из-за лимита API. */
private const val COMPARE_TIMEOUT_MS = 120_000L

/** Первые строки ленты приходят быстро, но лента тянет скоры подписок по одной: ждём только начала. */
private const val FEED_TIMEOUT_MS = 60_000L

/** Игроки из живого API BeatLeader: у обоих есть скоры и хотя бы одна общая карта. */
private const val PLAYER_A = "cerret"
private const val PLAYER_B = "Carret"

/**
 * «Мой профиль» для Followed Activity: игрок с подписками (47 на 2026-12-04, проверено по
 * `/player/{id}/followers?type=Following`). У `cerret` и `Carret` подписок нет, лента была бы пустой.
 * Это не PLAYER_A и не PLAYER_B: закреплённый профиль сам встаёт в слот A сравнения.
 */
private const val OWNER = "blobby56879"

/**
 * Проходит по основным экранам так, как это делает пользователь.
 *
 * Тексты кнопок берутся из ресурсов самого приложения, поэтому сценарий не зависит от языка
 * телефона. Ресурсы читаются по имени: профиль снимается с неминифицированной сборки, имена в ней
 * не меняются.
 */
@Suppress("TooManyFunctions") // Сценарий растёт по экранам, а низкоуровневые помощники общие.
internal class AppDriver(private val scope: MacrobenchmarkScope) {
    private val device = scope.device
    private val appResources = InstrumentationRegistry.getInstrumentation().context.packageManager
        .getResourcesForApplication(TARGET_PACKAGE)

    fun startApp() {
        scope.pressHome()
        scope.startActivityAndWait()
    }

    /** Главная → лидерборд → профиль → график → список скоров под статистикой (сортировки PP и Date) → деталь скора. */
    fun browsePlayer() {
        // Текст чипа меню сортировки: `ds_sort_label` с подписью выбранной сортировки.
        fun sortChipText(sortName: String) = string("ds_sort_label", string(sortName))

        click(By.text(string("nav_home")))
        click(tile("home_leaderboard"))
        // Полоса страниц появляется с ответом рейтинга, а при поиске её нет: без ожидания она не попала бы в профиль.
        val pageLabel = By.textStartsWith(string("search_page_label", "1", ""))
        checkNotNull(waitFor(pageLabel, NETWORK_TIMEOUT_MS)) { "Leaderboard pages did not load" }
        pickPlayer(PLAYER_A)

        checkNotNull(waitFor(By.text(string("profile_metric_rank")), NETWORK_TIMEOUT_MS)) { "Profile did not load" }
        // Без раскрытой истории график не рисуется, и код Vico не попал бы в профиль. Приложение помнит выбор между
        // прогонами, поэтому нажимаем, только если переключателя Rank/PP нет: иначе карточка свернулась бы.
        val history = By.text(string("profile_chart_title"))
        val rankSwitch = By.text(string("profile_chart_rank"))
        scrollUntil(history)
        // Значки игрока приходят позже и сдвигают карточку вниз за край экрана: возвращаем её перед проверкой.
        bringIntoView(history)
        if (!device.hasObject(rankSwitch)) click(history, expect = rankSwitch, bringToView = true)
        // Без выбора пользователя скоры идут по дате, а после прошлого прогона — по PP: сначала включаем PP.
        val sortChip = By.textStartsWith(string("ds_sort_label", ""))
        scrollUntil(sortChip, NETWORK_TIMEOUT_MS)
        awaitScrollSettled()
        if (!device.hasObject(By.text(sortChipText("scores_sort_pp")))) {
            click(
                sortChip,
                expect = By.text(string("scores_sort_stars")),
                bringToView = true,
                openMenuMarker = By.text(string("scores_sort_accuracy")),
            )
            click(By.text(string("scores_sort_pp")), expect = By.text(sortChipText("scores_sort_pp")))
        }
        // Чип мог появиться у нижнего края: первая карточка скора ещё вне экрана и не в дереве доступности.
        scrollUntil(By.textEndsWith("pp"), NETWORK_TIMEOUT_MS)

        checkNotNull(waitFor(By.textEndsWith("pp"), NETWORK_TIMEOUT_MS)) { "Scores did not load" }
        flingList()
        // Флинг вверх и обратно несимметричен: чип мог остаться выше или ниже экрана.
        bringIntoView(By.text(sortChipText("scores_sort_pp")))
        // Нажатие в конце прокрутки только останавливает её: «Stars» есть лишь в меню, по нему click повторит нажатие.
        click(
            By.text(sortChipText("scores_sort_pp")),
            expect = By.text(string("scores_sort_stars")),
            bringToView = true,
            openMenuMarker = By.text(string("scores_sort_accuracy")),
        )
        click(By.text(string("scores_sort_date")), expect = By.text(sortChipText("scores_sort_date")))
        waitFor(By.textEndsWith("%"), NETWORK_TIMEOUT_MS)
        flingList()
        bringIntoView(By.text(sortChipText("scores_sort_date")))
        click(
            By.text(sortChipText("scores_sort_date")),
            expect = By.text(string("scores_sort_stars")),
            bringToView = true,
            openMenuMarker = By.text(string("scores_sort_accuracy")),
        )
        click(By.text(string("scores_sort_pp")), expect = By.text(sortChipText("scores_sort_pp")))
        // Чип едет вместе с профилем, а список при смене сортировки перестраивается: карточка может уйти с экрана.
        bringIntoView(By.textEndsWith("pp"), NETWORK_TIMEOUT_MS)
        click(
            By.textEndsWith("pp"),
            NETWORK_TIMEOUT_MS,
            expect = By.text(string("score_highlight")),
            bringToView = true,
        )

        swipe(up = true, steps = SLOW_SWIPE_STEPS)
        device.pressBack()
    }

    /**
     * Главная → сравнение: заполняет свободные слоты и ждёт таблицу общих карт.
     *
     * Слот A может быть уже занят закреплённым профилем, а оба слота — сохранёнными с прошлого
     * запуска игроками. Поэтому в свободный слот идёт тот из двух игроков, которого на экране ещё нет:
     * иначе вышло бы сравнение игрока с самим собой.
     */
    fun compare() {
        click(By.text(string("nav_home")))
        // Без закреплённого профиля над плитками стоит карточка, и нижняя плитка может уйти за край экрана.
        bringIntoView(tile("home_compare"))
        click(tile("home_compare"))
        repeat(2) {
            val slot = waitFor(By.text(string("compare_slot_choose")), SHORT_TIMEOUT_MS) ?: return@repeat
            val player = listOf(PLAYER_A, PLAYER_B).first { !device.hasObject(By.text(it)) }
            slot.click()
            pickPlayer(player)
        }
        checkNotNull(waitFor(By.text(string("compare_wins_title")), COMPARE_TIMEOUT_MS)) {
            "Comparison of $PLAYER_A and $PLAYER_B did not load"
        }
        swipe(up = true, steps = SLOW_SWIPE_STEPS)
    }

    /**
     * Followed Activity: закрепляет [OWNER] как «мой профиль», открывает ленту с «Главной», ждёт первые
     * строки, листает, переключает на рейтинг, листает и возвращается. В конце открепляет профиль,
     * чтобы он не занимал слот A сравнения в следующем прогоне.
     */
    fun followedActivity() {
        setOwnerPinned(true)
        click(By.text(string("nav_home")))
        // Плитка может быть ниже первого экрана: «Главная» прокручивается.
        bringIntoView(tile("home_followed_activity"))
        click(tile("home_followed_activity"))
        // Не «pp»: свежие скоры в ленте бывают на нерейтинговых картах, там pp нет. Точность есть у любого скора.
        checkNotNull(waitFor(By.textEndsWith("%"), FEED_TIMEOUT_MS)) { "Followed scores did not load" }
        flingList()

        // Вкладки вне списка, но после флинга экран всё равно должен стоять.
        awaitScrollSettled()
        click(By.text(string("followed_tab_ranking")))
        // Строка владельца в рейтинге помечена «You»; рейтинг строится дольше ленты, поэтому ждём без проверки.
        waitFor(By.textContains(string("ds_you")), FEED_TIMEOUT_MS)
        flingList()
        device.pressBack()

        setOwnerPinned(false)
    }

    /**
     * Главная → кланы: рейтинг, листание, первый клан (место 1 — самая стабильная строка живого API),
     * вкладки «Участники» и «Захваченные карты» с листанием, назад на «Главную».
     */
    fun clans() {
        click(By.text(string("nav_home")))
        bringIntoView(tile("home_clans"))
        click(tile("home_clans"))
        val firstClan = By.text(string("clan_rank", "1"))
        checkNotNull(waitFor(firstClan, NETWORK_TIMEOUT_MS)) { "Clan ranking did not load" }
        flingList()
        bringIntoView(firstClan)
        click(firstClan, expect = By.text(string("screen_clan")))
        // Шапка клана тоже показывает pp, поэтому ждём то, что рисуют только строки списков.
        // Участники и карты приходят страницами из сети: ждём без проверки, как рейтинг в Followed Activity.
        waitFor(By.textContains(" · "), NETWORK_TIMEOUT_MS) // «#ранг · ppпп» из clan_player_summary
        flingList()
        // Строки захваченных карт места клана не пишут: вкладку узнаём по меню сортировки,
        // а строки — по звёздам.
        val mapsSort = By.text(string("ds_sort_label", string("clan_map_sort_captured_first")))
        click(By.text(string("clan_tab_maps")), NETWORK_TIMEOUT_MS, expect = mapsSort, bringToView = true)
        waitFor(By.textEndsWith("★"), NETWORK_TIMEOUT_MS)
        flingList()
        device.pressBack()
        device.pressBack()
    }

    /** Главная → колокольчик → история уведомлений (может быть пустой) → назад. */
    fun notifications() {
        click(By.text(string("nav_home")))
        // Описание колокольчика: «Notifications» или «Notifications, new», когда есть непросмотренное.
        click(By.descStartsWith(string("nav_open_notifications")), expect = By.text(string("screen_notifications")))
        device.waitForIdle()
        flingList()
        device.pressBack()
    }

    /** Ждёт, пока приложение скажет `reportFullyDrawn`: к этому моменту на экране вкладка «Главная». */
    fun awaitFullyDrawn() {
        checkNotNull(waitFor(By.textStartsWith(string("home_leaderboard")), NETWORK_TIMEOUT_MS)) {
            "Home did not appear"
        }
    }

    /**
     * Приводит «мой профиль» к [pinned] через профиль [OWNER]. Закрепление живёт в DataStore и
     * переживает прогоны, поэтому состояние читаем с экрана и нажимаем только при необходимости.
     */
    private fun setOwnerPinned(pinned: Boolean) {
        click(By.text(string("nav_home")))
        click(tile("home_leaderboard"))
        pickPlayer(OWNER)
        checkNotNull(waitFor(By.text(string("profile_metric_rank")), NETWORK_TIMEOUT_MS)) { "Profile did not load" }
        device.waitForIdle()
        val pin = By.desc(string("profile_pin_my_profile"))
        val unpin = By.desc(string("profile_unpin_my_profile"))
        val (from, to) = if (pinned) pin to unpin else unpin to pin
        if (device.hasObject(from)) click(from, expect = to)
        checkNotNull(waitFor(to, SHORT_TIMEOUT_MS)) { "Profile of $OWNER is not pinned=$pinned" }
        device.pressBack()
    }

    /** Плитка «Главной»: с закреплённым сравнением в плитке есть ещё подпись, поэтому ищем по началу текста. */
    private fun tile(name: String) = By.textStartsWith(string(name))

    private fun pickPlayer(name: String) {
        val field = checkNotNull(waitFor(By.clazz("android.widget.EditText"), SHORT_TIMEOUT_MS)) {
            "Search field not found"
        }
        field.click()
        field.text = name
        // В поле ввода тот же текст, поэтому ищем именно строку результата.
        click(By.text(name).clazz("android.widget.TextView"), NETWORK_TIMEOUT_MS)
    }

    private fun string(name: String, vararg args: Any): String {
        val id = appResources.getIdentifier(name, "string", TARGET_PACKAGE)
        check(id != 0) { "String resource $name not found in $TARGET_PACKAGE" }
        return appResources.getString(id, *args)
    }

    private fun waitFor(selector: BySelector, timeoutMs: Long): UiObject2? =
        device.wait(Until.findObject(selector), timeoutMs)

    /**
     * Нажимает на [selector]. Если задан [expect], ждёт его и при неудаче нажимает ещё раз: нажатие,
     * пришедшееся на конец прокрутки, только останавливает её и до кнопки не доходит.
     *
     * Найденный элемент может пропасть до нажатия: например, после смены вкладки список скоров
     * перестраивается. Тогда ищем его заново.
     *
     * С [bringToView] перед каждой попыткой ждём остановки прокрутки и возвращаем элемент на экран:
     * после нажатия список мог уехать. Если [openMenuMarker] виден, а [expect] нет, меню осталось
     * открытым и перекроет повторное нажатие: закрываем его кнопкой «назад».
     */
    private fun click(
        selector: BySelector,
        timeoutMs: Long = SHORT_TIMEOUT_MS,
        expect: BySelector? = null,
        bringToView: Boolean = false,
        openMenuMarker: BySelector? = null,
    ) {
        repeat(MAX_CLICKS) { attempt ->
            if (attempt > 0 && openMenuMarker != null && device.hasObject(openMenuMarker)) {
                device.pressBack()
                device.waitForIdle()
            }
            if (bringToView) {
                awaitScrollSettled()
                bringIntoView(selector)
            }
            val target = waitFor(selector, timeoutMs) ?: fail("Not found on screen: $selector")
            try {
                target.click()
            } catch (_: StaleObjectException) {
                device.waitForIdle()
                return@repeat
            }
            device.waitForIdle()
            if (expect == null || waitFor(expect, SHORT_TIMEOUT_MS) != null) return
        }
        fail("Tapped $selector, but $expect did not appear")
    }

    // Листаем свайпом по экрану, а не через By.scrollable: первым прокручиваемым элементом на профиле
    // оказывается график, который листается вбок, и экран при этом не двигается.

    /**
     * Листает вниз, пока на экране не появится [selector], но не дольше [timeoutMs]. В конце списка
     * (экран после свайпа не изменился) ждёт [END_OF_LIST_WAIT_MS]: контент может догружаться из сети.
     */
    private fun scrollUntil(selector: BySelector, timeoutMs: Long = SHORT_TIMEOUT_MS) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (true) {
            if (device.hasObject(selector)) return
            if (System.currentTimeMillis() >= deadline) break
            val before = screenSnapshot()
            swipe(up = true, steps = SLOW_SWIPE_STEPS)
            if (device.hasObject(selector)) return
            if (screenSnapshot() == before) Thread.sleep(END_OF_LIST_WAIT_MS)
        }
        fail("Not found after scrolling for $timeoutMs ms: $selector")
    }

    /**
     * Находит [selector] прокруткой в обе стороны: сначала проверка, потом свайпы к началу списка,
     * потом вниз. Нужен после [flingList], который возвращает список не точно на прежнее место.
     */
    private fun bringIntoView(selector: BySelector, timeoutMs: Long = SHORT_TIMEOUT_MS) {
        awaitScrollSettled()
        if (device.hasObject(selector)) return
        repeat(MAX_SCROLLS) {
            swipe(up = false, steps = SLOW_SWIPE_STEPS)
            if (device.hasObject(selector)) return
        }
        scrollUntil(selector, timeoutMs)
    }

    /** Бросает исключение с первыми текстами экрана и сохраняет скриншот в `/sdcard/Download/`. */
    private fun fail(message: String): Nothing {
        val texts = try {
            screenSnapshot().mapNotNull { it.first }.take(SNAPSHOT_TEXTS_IN_ERROR)
        } catch (_: RuntimeException) {
            emptyList()
        }
        val path = "/sdcard/Download/blstats-fail-${System.currentTimeMillis()}.png"
        // screencap идёт от имени shell: прямая запись в Download из тест-APK на Android 11+ не гарантирована.
        val saved = try {
            device.executeShellCommand("screencap -p $path")
            path
        } catch (_: java.io.IOException) {
            "not saved"
        }
        error("$message. Screen: $texts. Screenshot: $saved")
    }

    /**
     * Ждёт, пока экран перестанет ехать по инерции: снимает положение всех видимых текстов каждые
     * [SETTLE_POLL_MS] и выходит, когда два замера подряд совпали, но не дольше [SETTLE_TIMEOUT_MS].
     * Без этого элемент «есть» на экране, а через секунду список уже уехал и нажатие промахивается.
     */
    private fun awaitScrollSettled() {
        device.waitForIdle()
        val deadline = System.currentTimeMillis() + SETTLE_TIMEOUT_MS
        var previous = screenSnapshot()
        while (System.currentTimeMillis() < deadline) {
            Thread.sleep(SETTLE_POLL_MS)
            val current = screenSnapshot()
            if (current == previous) return
            previous = current
        }
    }

    /** Тексты и границы всех видимых TextView; пропавший посреди чтения элемент пропускаем. */
    private fun screenSnapshot(): List<Pair<String?, String>> =
        device.findObjects(By.clazz("android.widget.TextView")).mapNotNull {
            try {
                it.text to it.visibleBounds.toShortString()
            } catch (_: StaleObjectException) {
                null
            }
        }

    /** Быстрый свайп вниз по списку и обратно: так прогревается код прокрутки и отрисовки строк. */
    private fun flingList() {
        swipe(up = true, steps = FAST_SWIPE_STEPS)
        swipe(up = false, steps = FAST_SWIPE_STEPS)
        awaitScrollSettled()
    }

    /** [up] — палец идёт вверх, содержимое едет вниз по списку. */
    private fun swipe(up: Boolean, steps: Int) {
        val x = device.displayWidth / 2
        val low = device.displayHeight * SWIPE_LOW / SWIPE_SCALE
        val high = device.displayHeight * SWIPE_HIGH / SWIPE_SCALE
        if (up) device.swipe(x, low, x, high, steps) else device.swipe(x, high, x, low, steps)
        awaitScrollSettled()
    }

    private companion object {
        const val MAX_SCROLLS = 5
        const val MAX_CLICKS = 3
        const val END_OF_LIST_WAIT_MS = 1_000L
        const val SNAPSHOT_TEXTS_IN_ERROR = 15
        const val SETTLE_POLL_MS = 300L
        const val SETTLE_TIMEOUT_MS = 5_000L

        // Шаг свайпа около 5 мс: 10 шагов — быстрый флинг, 40 — плавная прокрутка без инерции.
        const val FAST_SWIPE_STEPS = 10
        const val SLOW_SWIPE_STEPS = 40

        // Свайп между 70 % и 30 % высоты: ниже навигация, выше шапка экрана.
        const val SWIPE_LOW = 7
        const val SWIPE_HIGH = 3
        const val SWIPE_SCALE = 10
    }
}
