# Карта приложения

Что где лежит и как связано. Прочитай до поиска по коду. Поля и параметры API описаны в [api-notes.md](api-notes.md), выпуск — в [release.md](release.md).

Обновляй карту в том же PR, где появляется новый модуль, экран, репозиторий или хранилище.

Код `:app` лежит в `app/src/main/kotlin/io/github/nahaichukplaton/blstats/`, у остальных модулей путь продолжается именем модуля: `:feature:search` — `feature/search/src/main/kotlin/io/github/nahaichukplaton/blstats/feature/search/`. Ниже пути даны от этих папок или по имени файла.

## Модули

```
:app ──► :feature:* ──► :core:data ──► :core:network  ──► :core:model
                   │              └──► :core:database ──► :core:model
                   └──► :core:designsystem ─────────────► :core:model
```

`:app` зависит от `:core:data`, `:core:designsystem` и `:core:model` и напрямую: они нужны «Главной», фону и виджетам. `:core:testing` стоит поверх `:core:data` и подключается только в тестах.

| Модуль | Что внутри |
|---|---|
| `:app` | `MainActivity`, навигация, «Главная», «Мой профиль», фоновые проверки, уведомления, виджеты |
| `:core:model` | модели без Android, `DataResult`; меняется только отдельным PR |
| `:core:network` | Retrofit, DTO и их перевод в модели; DTO наружу не выходят |
| `:core:database` | Room (`blstats.db`): таблицы, DAO, переводы |
| `:core:data` | репозитории, DataStore, поиск событий для уведомлений; единственный вход к данным для экранов |
| `:core:designsystem` | тема, палитры, формы, общие компоненты, форматирование чисел и дат |
| `:core:testing` | общие фейки репозиториев и образцы данных; фейки кланов, лидерборда карты и наград лежат в `src/test` своих feature-модулей |
| `:feature:*` | экраны; друг от друга не зависят, переходы между ними связывает `:app` |
| `:baselineprofile` | профиль запуска и замер старта на телефоне |
| `build-logic` | convention-плагины Gradle (`blstats.android.feature` и другие) |

`:core:model` и `:core:designsystem` feature-модуль получает от плагина, поэтому в его `build.gradle.kts` их не видно.

## Экраны

Граф собирает `:app`, `navigation/BlStatsApp.kt`. Обычный экран состоит из `XxxRoute` (берёт ViewModel) и `XxxScreen(state, onEvent)`.

| Экран | Destination | Где код | Откуда данные |
|---|---|---|---|
| Главная | `HomeDestination` | `:app` `home/`; пока профиль не закреплён, над плитками карточка `FindProfileCard` с переходом в лидерборд; плитка сравнения закреплена внизу, остальные прокручиваются над ней (на низком экране она последняя в списке) | `PinnedComparisonRepository`, `PlayerRepository`, `MyProfileRepository` |
| Мой профиль | `MyProfileDestination` | `:app` `myprofile/`; если профиль закреплён, сразу открывает поверх экран профиля | `MyProfileRepository` |
| Лидерборд и поиск | `LeaderboardDestination` | `:feature:search` `SearchScreen` | `PlayerRepository`, `MyProfileRepository`, `ListPreferencesRepository`. Рейтинг листается страницами по 50 (`RankingLoader`), номер страницы лежит в `SavedStateHandle` (`RankingPosition`) |
| Подписки | `FollowsDestination` | `:feature:search` `follows/`; без профиля — `NoProfileState` с кнопкой в лидерборд | `PlayerRepository`, `MyProfileRepository` |
| Активность подписок | `FollowedActivityDestination` | `:feature:search` `followedactivity/`; без профиля — тот же `NoProfileState` | `FollowedActivityRepository`, `MyProfileRepository` |
| Профиль игрока | `ProfileDestination` | `:feature:profile`; значок «Compare with me» в чужом профиле открывает «Сравнение» с закреплённым игроком; список скоров — из `:feature:scores` `list/`, соединяет `:app` | `PlayerRepository`, `PlayerAwardsRepository`, `MyProfileRepository`, `ListPreferencesRepository`; скоры — `ScoreRepository`, `ListPreferencesRepository` |
| Детали скора | `ScoreDetailsDestination` | `:feature:scores` `details/` | `ScoreRepository`, `PlayerRepository` (строка игрока, она открывает профиль, и ник для «Поделиться») |
| Лидерборд карты (строка открывает скор, аватар — профиль) | `MapLeaderboardDestination` | `:feature:scores` `board/` | `MapLeaderboardRepository`; «Your place» и страна — `ScoreRepository`, `PlayerRepository`, `MyProfileRepository` |
| Хайлайт и реплей | `HighlightDestination` | `:feature:highlights`, реплей в WebView | `PreviewRepository`, `replay.beatleader.com` |
| Сравнение | `CompareDestination` | `:feature:compare`, граф в `:app` `navigation/CompareNavigation.kt`; с парой в маршруте (виджет, «Compare with me») оно временное: новая запись стека поверх обычного, после «Назад» забывается вместе с сортировкой и фильтром карт | `ComparePlayersUseCase` поверх `PlayerRepository` и `ScoreRepository`; `PinnedComparisonRepository`, `MyProfileRepository`, `ListPreferencesRepository` |
| Выбор игрока для сравнения | `ComparePickDestination` | `SearchRoute` из `:feature:search`, граф в `CompareNavigation.kt` | как у поиска, но рейтинг без страниц: только первые 50 игроков |
| Рейтинг кланов | `ClanRankingDestination` | `:feature:clans` `ranking/`; вкладка «My clans» без закреплённого профиля ведёт в лидерборд | `ClanRepository`, `MyProfileRepository`, `ListPreferencesRepository` |
| Клан | `ClanDestination` | `:feature:clans` `clan/` | `ClanRepository`, `ListPreferencesRepository` |
| Карта захватов | `GlobalMapDestination` | `:feature:clans` `globalmap/` | `ClanRepository` |
| Maps | `MapsDestination` | `:feature:maps` `home/`, вход — плитка «Главной»; обложки карточек — первые карты раздела, без сети карточка работает без них | `MapCatalogRepository` |
| Список карт (Ranked, Curated, All maps) | `MapListDestination(section)` | `:feature:maps` `list/`; фильтр по звёздам и сортировка Stars только в Ranked: в других разделах сервер фильтрует по звёздам, которых не отдаёт. Заголовок панели зависит от раздела (`mapListTitleRes` в `InnerScreen.kt`) | `MapCatalogRepository`, `ListPreferencesRepository` |
| Страница карты | `MapDestination(hash, …)` | `:feature:maps` `map/`; название, авторы и обложка приходят в маршруте из строки списка, остальное грузится по hash; сложность открывает лидерборд карты | `MapCatalogRepository` |
| Избранные плейлисты | `PlaylistsDestination` | `:feature:maps` `playlists/`; число карт в строке — заявленное, на странице плейлиста оно может быть другим | `MapCatalogRepository` |
| Страница плейлиста | `PlaylistDestination(playlistId, …)` | `:feature:maps` `playlists/`; название, автор, обложка и описание (до 2000 символов) приходят в маршруте из строки списка: по ID API отдаёт только карты и их настоящее число | `MapCatalogRepository` |
| Trending | `TrendingDestination` | `:feature:maps` `trending/`; пять подборок (`TrendingKind`) грузятся независимо, у каждой своя ошибка; «Show more» раскрывает подборку на месте | `MapCatalogRepository` |
| События | `EventsDestination` | `:feature:maps` `events/` | `EventRepository` |
| Событие | `EventDestination(id, …)` | `:feature:maps` `events/`; название, картинка, дата, плейлист, единица результата (PP, очки или число скоров) и описание (до 4000 символов) приходят в маршруте из строки списка: шапка видна сразу и без лишнего запроса; вкладка Players ведёт в профиль, Maps — на страницу карты | `EventRepository`, `MapCatalogRepository` |
| История уведомлений | `NotificationsDestination` | `:feature:notifications`; пустая история при выключенных уведомлениях ведёт в настройки; уведомления включены, а профиль не закреплён — подсказка с переходом в лидерборд (вместо пустой истории или над списком) | `NotificationHistoryRepository`, `NotificationSettingsRepository`, `MyProfileRepository` |
| Настройки | `SettingsDestination` | `:feature:settings` | `ThemeRepository`, `CacheRepository`, `MediaCacheStore`, `NotificationSettingsRepository`, `WidgetPinner`, `BackgroundCheckStatus` (два последних реализованы в `:app`) |

Аргументы экрана ViewModel читает из `SavedStateHandle` по имени поля Destination (константы `ARG_…`). Переименование поля компилятор не ловит. `ScoresViewModel` читает `playerId` из `ProfileDestination`, а `SearchViewModel` — `showFollowing` из `LeaderboardDestination`; эти две пары проверяет `ArgKeysTest` в `:app`.

Уведомления и виджеты открывают нужный экран внутренними ссылками `blstats://score/{id}`, `blstats://player/{id}`, `blstats://compare/{a}/{b}` и `blstats://search` (поиск игрока): разбор и создание — `AppLink.kt`, переход — `OpenLink` в `BlStatsApp.kt`. Из браузера они не работают: intent-filter в манифесте нет, интент явный, на `MainActivity`.

## Откуда берутся данные

- **Через Room** (реализации `OfflineFirst…Repository`): профиль игрока, история ранга, награды, списки скоров, активность подписок — сеть обновляет базу, экран читает `Flow` из базы. Топ для сравнения, скор на карте, карты и окна превью — разовый запрос с `DataResult`, ответ кэшируется в Room.
- **Прямо из сети, без Room**: кланы (`NetworkClanRepository`), каталог карт, подборки Trending и избранные плейлисты (`NetworkMapCatalogRepository`) и события (`NetworkEventRepository`), лидерборд карты (`NetworkMapLeaderboardRepository`), а также часть `OfflineFirst…`: в `PlayerRepository` — `search`, `topPlayers`, `following`, `followers` (экраны «Лидерборд» и «Подписки»), в `ScoreRepository` — `getScoreStats`; `getScore` берёт скор из базы, а при промахе из сети и не сохраняет. Постраничные списки кланов, карт, плейлистов, событий и лидерборда карты грузит `NetworkPagingSource`.
- **Свежесть 10 минут**: профиль, топ и скор на карте моложе 10 минут при `force = false` заново не запрашиваются (`CacheStampStore`, отметки в Room), активность подписок — так же (`FollowedRefreshTimes`, отметки в DataStore). Если «запрос не уходит», сначала смотри сюда.
- **Ошибки**: репозитории отдают `DataResult`, исключения до экрана не доходят. Сбои записи на диск гасит `StorageGuard.kt`.
- **Лимиты BeatLeader**: `RateLimitInterceptor` ждёт и повторяет запрос при ответе 429.

Базовые адреса API заданы в `NetworkFactory.kt`: `api.beatleader.com`, `api.beatsaver.com`, `cdn.scorestats.beatleader.xyz`. Остальные хосты:

- `replay.beatleader.com` — просмотрщик реплеев: `HighlightViewModel.kt` и `ScoreShare.kt`, разрешённые домены WebView — `ReplayViewerHost.kt`;
- `r2cdn.beatsaver.com` — zip карты, из него берётся `Info.dat` (`MapArchiveDataSource`); ссылка приходит в ответе BeatSaver;
- `*.r2.cloudflarestorage.com` — сюда перенаправляет `clans/globalmap`, подписанная ссылка каждый раз новая;
- CDN BeatLeader и BeatSaver — аватары и обложки, ссылки приходят в ответах API.

## Что хранится на устройстве

| Где | Что | «Clear cache» |
|---|---|---|
| Room, `blstats.db` | кэш игроков, скоров, карт, подписок | стирает |
| Room, `notification_history` | история уведомлений | **оставляет** |
| DataStore, файл `settings` | закреплённый профиль, тема и форма кнопок, закреплённое сравнение, сортировки и фильтры, настройки уведомлений и виджетов; служебное: отметки подписок для уведомлений, когда смотрели историю, время фоновой проверки, счёт напоминаний закрепить профиль (`ProfileReminder`), обновления подписок и игроков виджетов | **оставляет** |
| HTTP-кэш (10 МБ) | на деле только скорстаты: у ответов API нет заголовков кэширования | стирает |
| Coil и WebView | картинки, файлы просмотрщика реплеев | стирает (`MediaCacheStore` в `:feature:settings`; базу и HTTP — `CacheRepository`) |

«Clear cache» стирает все таблицы Room, кроме перечисленных в `KeptTables` (`DatabaseCacheStore.kt`). Новую таблицу с данными пользователя, а не с кэшем, добавь туда, иначе очистка её сотрёт.

DataStore на приложение один (`DataStoreModule`): второй на том же файле падает.

## Фон, уведомления, виджеты

Всё в `:app`:

- `background/`: `CheckWorker` раз в час запускает `BackgroundCheck`, расписанием управляет `WorkScheduler`. Работа стоит в расписании, только если есть виджет или включены уведомления.
- `background/ProfileReminder.kt`: шаг той же проверки, напоминание закрепить профиль, если уведомления включены, а профиля нет (раз в сутки, не больше трёх подряд, с 10 до 20 по местному времени). Закрепление профиля сбрасывает счёт и убирает напоминание сразу, через `WorkScheduler`. В историю оно не пишется.
- `notification/`: каналы и показ. Сами события ищет `NotificationDetector` в `:core:data`.
- `widget/`: два виджета на Glance, профиль (`BlStatsWidget`) и сравнение (`CompareWidget`), у каждого свой экран настройки. Файлы `Compare…` относятся только к сравнению; среди `Widget…` есть и код профиля, и общий для обоих (`WidgetController`, `WidgetConfigSession`, `WidgetImages`, `WidgetSizeSource`, `PrefixedConfigStorage`), поэтому после правки проверяй оба виджета.

Виджеты сами в сеть не ходят: рисуют то, что лежит в Room, а данные обновляет `BackgroundCheck` (раз в час или сразу через `CheckRequester.checkNow`). Счёт побед в виджете сравнения берётся из `ComparePlayersUseCase.cached`, то есть из последнего открытого сравнения. Поэтому правки `:feature:compare` `domain/` и `AppearanceMapping.kt` из `:feature:settings` меняют и виджеты.

## Хочу изменить…

| Что | Куда идти |
|---|---|
| Цвета, тему, форму кнопок | значения — `:core:designsystem` `theme/`; новый вариант — ещё `ThemeChoice` или `ButtonShapeChoice` (`:core:data` `ThemeRepository.kt`), `AppearanceMapping.kt` и `AppearanceLabels.kt` в `:feature:settings`, для формы и `:app` `widget/WidgetStyle.kt`; сетка выбора — `AppearancePicker.kt` |
| Вид плиток «Главной» | `:app` `home/HomeTile.kt`, рамка — `:core:designsystem` `component/BlStatsNeonPlate.kt` |
| Общую кнопку, карточку, меню сортировки, заглушку загрузки | `:core:designsystem` `component/` |
| Запрос к BeatLeader | `:core:network` `beatleader/`, затем репозиторий в `:core:data` |
| Поле, которое приходит с сервера | DTO → модель в `:core:model` (отдельный PR) → для кэша ещё таблица и миграция Room |
| Новый репозиторий или источник данных | привязка Hilt: `:core:data` `di/DataModule.kt` или `BoardsDataModule.kt` (уведомления — `NotificationModule.kt`), `:core:network` `di/NetworkModule.kt` или `BoardsNetworkModule.kt`, DAO — `:core:database` `di/DatabaseModule.kt`, фон и виджеты — `:app` `background/BackgroundModule.kt` |
| Запоминаемую сортировку или фильтр | `ListPreferencesRepository`: сортировка — значение `SortScope`, фильтр — отдельное свойство; ключи — `DataStoreListPreferencesRepository`; фейк — `FakeListPreferencesRepository` |
| Новый экран | Destination и функция графа в feature-модуле (образец — `ClanDestinations.kt`), подключение в `BlStatsApp.kt`, заголовок и кнопки верхней панели — запись в `:app` `navigation/InnerScreen.kt` (без неё у экрана нет панели и стрелки «назад»). Destination экранов поиска, подписок, сравнения и настроек лежат в `:app` `navigation/Destinations.kt` |
| Вид уведомления | `NotificationType` (`:core:data` `NotificationSettings.kt`), условие — `NotificationDetector`, в `:app` `NotificationChannels` и `AlertContent`, переключатель — `NotificationsSection.kt` в `:feature:settings`, строка истории — `NotificationsScreen.kt` в `:feature:notifications` |
| Описание плейлиста или события (разбор HTML, ссылки, сворачивание, обрезка для маршрута) | `:feature:maps` `description/`; у кланов своя копия в `:feature:clans` `clan/` |
| Строку карты в разделе «Maps» | `:feature:maps` `component/MapRow.kt`, одна на все списки раздела (место и подпись необязательны); состояния постраничного списка — `component/PagedList.kt` |
| Карту захватов | `:feature:clans` `globalmap/`: `GlobalMapLayout` — места и размеры точек, `MapViewport` — перевод координат и границы масштаба, `CaptureMap` — жесты и с какого масштаба нажатие открывает карту, `TagPlacer` — где и какого размера теги, `CaptureMapPainter` — рисование и цвета |
| Тексты | `values/strings.xml` нужного модуля, только на английском |
