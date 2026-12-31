# API notes

> Только проверенные данные: путь, параметры, ключевые поля, ссылка на фикстуру.
> Разведка BeatLeader и BeatSaver выполнена 2026-11-13 реальными GET-запросами с `User-Agent: BeatLeaderStatsAndroid/0.1`.
> Фикстуры лежат в `core/network/src/test/resources/` (пути в таблицах даны относительно этой папки).

## BeatLeader — `https://api.beatleader.com`

Swagger UI: `https://api.beatleader.com/swagger`. Сами спецификации (OpenAPI 3.0.4):
- публичная: `/swagger/blapi/swagger.json` — 79 путей;
- полная, недокументированная: `/swagger/blapifull/swagger.json` — 446 путей.

Все нужные эндпоинты — публичные GET без авторизации.

| Назначение | Метод и путь | Параметры | Ключевые поля ответа | Фикстура |
|---|---|---|---|---|
| Поиск игроков | `GET /players` | `search`, `page` (с 1), `count` (по умолчанию 50, максимум 100), `sortBy` (по умолчанию `pp`), `order` | `metadata{itemsPerPage,page,total}`, `data[]`: `id`, `name`, `avatar`, `country`, `pp`, `rank`, `countryRank`, `platform`, `clans[]`, `scoreStats{…}` | `beatleader/players_search.json`, `beatleader/players_search_empty.json` |
| Глобальный рейтинг | `GET /players` | Без `search`: `sortBy=pp`, `order=desc`, `page`, `count` | Те же, что у поиска. `rank` идёт с 1. `metadata.total` — игроков во всём рейтинге (334 323 на 2026-12-24); `page=2&count=50` отдаёт места 51…100 | `beatleader/players_top.json` |
| Профиль | `GET /player/{id}` | `stats` (по умолчанию `true`), `leaderboardContext` | `id`, `name`, `avatar`, `country`, `pp`, `accPp`, `passPp`, `techPp`, `rank`, `countryRank`, `lastWeekPp`, `lastWeekRank`, `lastWeekCountryRank`, `level`, `prestige`, `banned`, `inactive`, `clans[]{id,tag,color}`, `scoreStats{…}` | `beatleader/player.json` |
| Подписки и подписчики | `GET /player/{id}/followers` | `type` (`Following` — на кого подписан игрок, `Followers` — кто подписан на него), `page` (с 1), `count` | Ответ в обёртке `{metadata{itemsPerPage,page,total},data[...]}` (проверено 2026-11-28); поля элемента `data`: `id`, `alias`, `name`, `avatar`, `count`, `mutual`. Страны, ранга и PP нет | `beatleader/player_following.json` (элементы из двух реальных ответов, обёртка добавлена вручную) |
| Скоры игрока | `GET /player/{id}/scores` | `sortBy` (по умолчанию `pp`), `order` (`desc`/`asc`), `page` (с 1), `count` (по умолчанию 8, максимум 100), `type`, `diff`, `mode`, `search` | `metadata{itemsPerPage,page,total}`, `data[]` — см. «Скор в списке» | `beatleader/player_scores_top.json`, `beatleader/player_scores_recent.json`, `beatleader/player_scores_empty_page.json` |
| История ранга | `GET /player/{id}/history` | `count` — число дней (по умолчанию 50) | Массив без обёртки, от новых к старым: `timestamp`, `pp`, `accPp`, `passPp`, `techPp`, `rank`, `countryRank`, `averageRankedAccuracy`, `topPp`, `totalPlayCount` | `beatleader/player_history.json`, `beatleader/player_history_unknown_player.json` |
| Скор игрока на карте | `GET /score/{playerID}/{hash}/{diff}/{mode}` | `leaderboardContext` | Плоский скор: `id`, `accuracy`, `pp`, `rank`, `modifiers`, `missedNotes`, `badCuts`, `fullCombo`, `timepost`, `leaderboardId`, `player{…}`. Поле `leaderboard` — `null` | `beatleader/score_on_map_second.json` |
| Скор по ID | `GET /score/{id}` | — | Скор + `song{id,hash,name,author,mapper,cover,downloadUrl}` + `difficulty{…}` + `player{…}` + `scoreImprovement{…}` | `beatleader/score_by_id.json` |
| Лидерборд | `GET /leaderboard/{id}` | `page` (с 1), `count` (по умолчанию 10), `sortBy` (по умолчанию `rank`), `order`, `countries` | `id`, `song{…, difficulties[]}`, `difficulty{…}`, `scores[]` (с вложенным `player`), `plays` | `beatleader/leaderboard_page_fr.json` (с `countries=fr`) |
| Рейтинг страны | `GET /players` | Как у глобального рейтинга плюс `countries` (код страны в нижнем регистре, `fr`) | Те же, что у глобального рейтинга; в `data` только игроки этой страны, `metadata.total` — сколько их (для `FR` 8555), на второй странице по 50 `countryRank` 51…100 | `beatleader/players_fr.json` |
| Достижения игрока | `GET /player/{id}/achievements` | — | Массив без обёртки: `id`, `playerId`, `achievementDescriptionId`, `achievementDescription{name, description, link, levels[]}`, `levelId`, `level{id, name, description, image, smallImage, color, level}`, `timeset`, `count`, `additionalLevels` | `beatleader/player_achievements.json`, `player_achievements_empty.json` |
| Рейтинг кланов | `GET /clans` | `page` (с 1), `count`, `sortBy` (`captures`, `pp`, `acc`, `rank`, `count`), `order`, `search` | `metadata`, `data[]`: `id`, `tag`, `name`, `color`, `icon`, `rank`, `pp`, `playersCount`, `averageAccuracy` (доля 0–1), `averageRank`, `captureLeaderboardsCount`, `rankedPoolPercentCaptured` (доля 0–1), `description`, `bio` | `beatleader/clans.json` |
| Клан и его участники | `GET /clan/{tag}` | `page`, `count`, `sortBy` (`pp`, `acc`), `order` | `container` — клан (поля как в рейтинге), `data[]` — участники (как игроки из `/players`), `metadata` (`total` — число участников) | `beatleader/clan_catt.json` |
| Карты клана | `GET /clan/{tag}/maps` | `page`, `count`, `sortBy` (`rank`, `tohold`, `toconquer`), `order` | `container`, `metadata`, `data[]`: `id`, `leaderboardId`, `leaderboard{song, difficulty, …}`, `rank`, `pp`, `averageAccuracy`, `totalScore`; в `song` `bpm` и `duration` равны 0 | `beatleader/clan_catt_maps.json` |
| История клана | `GET /clan/{id}/history` | `count` — число точек | Массив без обёртки, от новых к старым: `timestamp`, `clanId`, `pp`, `rank`, `averageRank`, `averageAccuracy`, `playersCount`, `captureLeaderboardsCount`, `globalMapCaptured` (доля 0–1) | `beatleader/clan_catt_history.json`, `clan_19_history.json`, `clan_history_unknown_clan.json` |
| Карта захватов | `GET /clans/globalmap` | — | 302 на JSON: `points[]{leaderboardId, coverImage, stars, tie, clans[]{id, pp}}`, `clans[]{id, tag, color, x, y}` | `beatleader/clans_globalmap.json` |
| Список карт | `GET /maps` | `page`, `count`, `type` (`all`, `ranked`, `ost`), `sortBy`, `order`, `search`, `stars_from`, `stars_to`, `songStatus` (`6` — отобранные кураторами), `playlistIds`, для подборок ещё `allTypes`, `allRequirements`, `duration_from`, `date_from`, `date_range` | `metadata`, `data[]`: `id`, `hash`, `name`, `subName`, `author`, `mapper`, `coverImage`, `bpm`, `duration` (с), `uploadTime` (с), `difficulties[]{leaderboardId, value, difficultyName, modeName, status, stars, attempts, plays}` | `beatleader/maps_ranked.json`, `maps_search.json`, `maps_empty.json`, `maps_trending_today.json`, `maps_playlist.json`, `maps_unknown_playlist.json` |
| Trending с BeatSaver | `GET /maps/trending/beatsaver` | — | Как у `/maps`, плюс `upvotes`; 20 карт без страниц | `beatleader/maps_trending_beatsaver.json` |
| Избранные плейлисты | `GET /playlists/featured/paged` | `page`, `count` | `metadata`, `data[]`: `id`, `playlistLink`, `cover`, `title`, `description`, `mapCount`, `owner`, `ownerCover`, `ownerLink` | `beatleader/playlists_featured.json` |
| События | `GET /events` | `page`, `count` | `metadata`, `data[]`: `id`, `name`, `endDate` (с), `playlistId`, `image`, `description`, `playerCount`, `leader`, `eventType` | `beatleader/events.json` |
| Участники события | `GET /event/{id}/players` | `page`, `count` | Как у `/players` | `beatleader/event_players.json` |
| Скорстаты | `GET https://cdn.scorestats.beatleader.xyz/{scoreId}.json` | — | `hitTracker`, `accuracyTracker` (`accLeft`, `accRight`, `gridAcc[12]`, `fcAcc`), `winTracker`, `scoreGraphTracker.graph[]` | `beatleader/scorestats.json` |

### Сравнение двух игроков

ID и ники двух игроков, на которых снимали ответы, в фикстурах заменены выдуманными: `76561190000000001` (первый)
и `76561190000000002` (второй). Таких игроков на сервере нет, для живого запроса берите любой настоящий ID.

`beatleader/score_on_map_second.json` — скор второго игрока на Moonfall, карте №2 из топа первого
(`GET /score/76561190000000002/4e113baf37b911240d313da330830fb873d3ab78/ExpertPlus/Standard`).

Готовый сценарий для теста сравнения по топ-3 первого игрока (`player_scores_top.json`):
- Falling (`2dddd667…`, ExpertPlus, Standard) — у второго игрока 404, карту не играл;
- Moonfall (`4e113baf…`, ExpertPlus, Standard) — 200, общая карта: acc `0.8886121` против `0.8466111`, pp `345.96365` против `317.92947`;
- Animosity (`e0ded3ed…`, ExpertPlus, Standard) — 404.

На момент разведки в топ-100 по pp у этих двух игроков 51 общая карта (`hash + diff + mode`).

Полезные эндпоинты сверх плана:
- `GET /player/{id}/exists` — 200, если игрок есть, иначе 404. Дешёвая проверка ID.
- `GET /player/{id}/history/compact` и `GET /player/{id}/scores/compact` — облегчённые варианты. Есть в Swagger, вживую не проверялись.

### Значения параметров

- `sortBy` для скоров: `date`, `pp`, `accPP`, `passPP`, `techPP`, `acc`, `pauses`, `playCount`, `lastTryTime`, `rank`, `maxStreak`, `timing`, `stars`, `mistakes`, `replaysWatched`, `sotwNominations`, `scoreValue`.
  - `ScoreSort.Top` = `sortBy=pp&order=desc`, `ScoreSort.Recent` = `sortBy=date&order=desc`.
- `sortBy` для лидерборда: `date`, `pp`, `acc`, `pauses`, `rank`, `maxStreak`, `mistakes`, `weight`, `weightedPp`.
- `type` (статус карты): `unranked`, `nominated`, `qualified`, `ranked`, `unrankable`, `outdated`, `inevent`, `oST`.
- `leaderboardContext`: `general` (по умолчанию), `noMods`, `noPause`, `golf`, `sCPM` и другие. Для MVP хватает значения по умолчанию.
- `search` у `/player/{id}/scores` (проверено 2026-11-20): ищет по названию, исполнителю и мапперу; совпадения в названии идут первыми, `sortBy`/`order` действуют внутри групп.
- `sortBy=rank&order=asc` даёт №1 первым.
- `sortBy=mistakes` считает `missedNotes + badCuts + bombCuts + wallsHit`.
- `{diff}` в пути: `Easy`, `Normal`, `Hard`, `Expert`, `ExpertPlus`. Регистр не важен. `Expert+` даёт 404.
- `{mode}` в пути: `Standard`, `OneSaber`, `Lightshow` и т. д. — это `modeName` из скора.
- `{hash}` в пути: регистр не важен.

### Скор в списке (`/player/{id}/scores` → `data[]`)

- Сам скор: `id`, `baseScore`, `modifiedScore`, `accuracy`, `pp`, `accPP`, `passPP`, `techPP`, `weight`, `rank`, `modifiers`, `badCuts`, `missedNotes`, `bombCuts`, `wallsHit`, `pauses`, `fullCombo`, `maxCombo`, `fcAccuracy`, `fcPp`, `accLeft`, `accRight`, `hmd`, `timeset`, `timepost`, `replay`, `leaderboardId`.
- `leaderboard.id` — ID лидерборда (например, `b72491`).
- `leaderboard.song`: `id`, `hash`, `name`, `subName`, `author`, `mapper`, `coverImage`, `fullCoverImage`, `bpm`, `duration`.
- `leaderboard.difficulty`: `value`, `difficultyName`, `mode`, `modeName`, `status`, `stars`, `accRating`, `passRating`, `techRating`, `njs`, `nps`, `notes`, `maxScore`, `duration`.
- `player` в списке скоров — `null` (игрок известен из запроса).

### Форматы и единицы

- `id` игрока — **строка** (Steam ID или короткий Oculus ID). `id` скора — число. `id` лидерборда — строка.
- `accuracy`, `fcAccuracy`, `average*Accuracy` — доля от 0 до 1, не проценты.
- `accLeft` / `accRight` — средние очки за разрез (0–115), не точность.
- `timeset` — **строка** с unix-секундами, `timepost` — **число** с unix-секундами. Для одного и того же скора `timeset` различается между эндпоинтами (в списке `1792607977`, в `/score/...` — `1792607784`), `timepost` одинаков. Для даты берём `timepost`.
- `timestamp` в истории — unix-секунды, по одной точке на сутки (00:00 UTC).
- `difficulty.value`: 1 Easy, 3 Normal, 5 Hard, 7 Expert, 9 ExpertPlus. `difficulty.mode`: 1 = Standard (другие режимы имеют свои числа, надёжнее брать `modeName`).
- `difficulty.status`: 0 — unranked, 3 — ranked, 7 — OST (проверены эти три; порядок совпадает с перечислением `type` выше).
- `stars` у нерейтинговых карт — `null`, кроме карт из игры (OST): у них звёзды есть. `pp` у нерейтинговых скоров — `0`.
- `modifiers` — строка с кодами через запятую (`"PM"`, `""`).
- `replay` — прямая ссылка на `.bsor` на `cdn.replays.beatleader.com`. В лидерборде у старых скоров бывает `null` — это признак «реплея нет».
- Многие вложенные объекты и поля приходят как `null` (`alias`, `socials`, `clans[].name`, `leaderboard`, `player`). В DTO все необязательные поля делаем nullable, в `Json` включаем `ignoreUnknownKeys`.
- Обложки: `song.coverImage` ведёт на CDN BeatSaver, `fullCoverImage` — на CDN BeatLeader. Аватары — `cdn.assets.beatleader.com`.

### Ошибки и граничные случаи

| Случай | Что возвращает API |
|---|---|
| Игрок не найден (`/player/{id}`, `/player/{id}/scores`) | 404, пустое тело |
| История несуществующего игрока | **200** и массив из одной «нулевой» точки (`playerId: null`, `rank: 0`) — см. `player_history_unknown_player.json`. Фильтруем по `playerId != null` |
| Подписки несуществующего игрока (`/player/0000000/followers`) | **200** и непустой список чужих подписок (проверено 2026-11-16), а не 404. По этому ответу нельзя понять, существует ли игрок |
| Скор на карте не найден (игрок карту не играл) | 404, пустое тело. Для сравнения это штатная ситуация, не ошибка |
| Лидерборд не найден | 404, пустое тело |
| Поиск без результатов | 200, `data: []`, `total: 0` |
| Конец мирового рейтинга (`GET /players?sortBy=pp`, проверено 2026-12-24) | 200, но страницы не по порядку. По 50 на страницу: примерно с 2978-й `pp` у всех `0`, на 3000-й и 3500-й `rank` у всех `0`, на 6000-й места есть, но идут вразброс (100957, 161251, 121139…). Это данные сервера, место показываем как пришло, а `0` — тире |
| Конец рейтинга страны (`countries=fr`, 172 страницы, проверено 2026-12-24) | То же: на 100-й странице `pp` уже `0`, на 135-й и дальше `rank` `0`. `countryRank` есть, но с пропусками и вразброс, изредка тоже `0` |
| Страница за пределами списка | 200, `data: []`, `total` остаётся верным |
| `count` > 100 для `/players` и `/player/{id}/scores` | 400, текст `Please use \`count\` value in range of 0 to 100` (`text/plain`) |
| `count` > 100 для `/leaderboard/{id}` | 200, отдаёт запрошенное количество (проверено на 101) |
| Неизвестный `sortBy` | 200, молча используется сортировка по умолчанию |
| Скорстаты несуществующего скора | 404 |
| Короткий числовой ID (`/player/1`) | 200 — это ID Oculus/Quest-аккаунта, ответ приходит с основным (Steam) `id`. ID в ответе может не совпасть с запрошенным |

Тела ошибок 404 пустые, поэтому ошибку определяем только по HTTP-коду.

### Лидерборд карты, значки, кланы (проверено 2026-12-07)

- `/leaderboard/{id}` без обёртки `metadata`. Размер списка — `plays`, и это **размер отфильтрованного списка**: для `b72491` без фильтра `plays: 3099`, с `countries=fr` — `90`. Конец списка: `page * count >= plays`.
- `friends=true` у `/leaderboard/{id}` отвечает 404, не используем.
- У скора в лидерборде два места: `rank` — место на всём лидерборде (при `countries=fr` это 38, 40, 71), `responseRank` — номер строки в ответе (1, 2, 3). В модели `LeaderboardEntry.rank` — это `rank`.
- В скоре лидерборда `timeset` — **строка** (`"1758729265"`), а `timepost` — число; время берём из `timepost`. `country` на скоре `null`, страна лежит в `player.country`.
- `/player/{id}` отдаёт `badges[]` (`id`, `description`, `image`, `link`, `hidden`, `priority`, `timeset`, `details`). Каждый значок несёт целый вложенный `player` (около 15 КБ), поэтому профиль с 8 значками весит около 130 КБ. Отдельного эндпоинта значков нет (проверено по полной спецификации). Скрытые (`hidden: true`) в приложении не показываем.
- `/player/{id}/achievements`: `level` — **объект** уровня (`level.level` — номер, `level.image` — картинка, может быть gif), а не число. Число уровней у достижения — `achievementDescription.levels[]`. Игрок без достижений (и неизвестный игрок) — 200 и `[]`.
- `/clan/{tag}`: клан в `container`, участники в `data`. Неизвестный тег — 404. У клана внутри `/clan/{tag}/maps[].clan` счётчики (`playersCount`, `captureLeaderboardsCount`) нулевые: берём их из `container`.
- Фикстуры сокращены вручную: у участников клана и игроков лидерборда убраны `socials` и `profileSettings`, у карт — `modifierValues` и `modifiersRating`, у значков — вложенный `player`.

### Кланы (проверено 2026-12-24)

- `/clans`: `sortBy=rank` — средний ранг игроков (`averageRank`), а не место клана; лучшие первыми при `order=desc`. При `acc` и `rank` сервер отсекает маленькие кланы (694 и 693 из 2549). `search` ищет по тегу и названию и сочетается с сортировкой.
- `/clan/{tag}`: параметр `sort` игнорируется, работает `sortBy`. `acc` — это `averageRankedAccuracy` игрока, самого значения в ответе нет.
- `/clan/{tag}/maps` отдаёт все карты со скорами клана; захваченная — `rank == 1`. `sortBy=rank&order=asc`: захваченные первыми. `sortBy=tohold` без `order`: только захваченные, `pp` — запас над вторым местом. `sortBy=toconquer` без `order`: только незахваченные, `pp` — отставание, отрицательное.
- `/clan/{id}/history`: `id` только числовой. На тег или неизвестный id приходит 200 и одна точка с `clanId: 0` и нулями, её отбрасываем. Дни бывают пропущены.
- `/clans/globalmap`: 302 на `*.r2.cloudflarestorage.com`, подписанная ссылка живёт 300 с и каждый раз новая, поэтому запрос идёт с `Cache-Control: no-store`. Файл 0,94 МБ (около 160 КБ в gzip), 3987 точек, 35 кланов. У 13 кланов `x` и `y` равны 0, в том числе у CATT и NFL. `tie: true` не встретилось ни разу.

### Карты, плейлисты, события (проверено 2026-12-31)

- `/maps`: `sortBy` проверены `timestamp`, `stars`, `playcount`, `voting`, `duration`, `name`; по названию от A к Z — `order=asc`. В `type=ranked` порядок `timestamp` не совпадает с `uploadTime`: похоже, сервер берёт дату, когда карта стала рейтинговой.
- `search` ищет и по `id`, и по `hash`. Первыми идут лучшие совпадения, а не порядок `sortBy`; строгая сортировка — с `noSearchSort=true` (приложение его не передаёт). У 73 карт из игры `hash` — это имя, часто обычное слово (`Ghost`, `Magic`, `Escape`): с `type=all` такой поиск отдаёт сотни чужих карт, и нужной нет даже в первой сотне. С `type=ost` он находит каждую из 73, поэтому hash не из 40 hex-символов ищем сначала там.
- `GET /map/hash/{hash}` есть, но `leaderboardId` и `attempts` в сложностях там нет, поэтому карту берём поиском по hash.
- Порядок сложностей в ответе произвольный. Моды добавляют режимы вроде `Standard-PinkPlay_Controllable`, `ReBeat_Standard`, `Generated360Degree`.
- `status` сложности: `0` — обычная, `3` — рейтинговая, `5` — `outdated`, `7` — карта из игры (OST). У OST `stars` заполнены, хотя карта не рейтинговая.
- `plays` считается **только** при `sortBy=playcount`, иначе там `0`. Число стоит у каждой сложности, у карты суммы нет: `TrendingMap.plays` складывает все сложности ответа. С `date_range=score` это игры за период от `date_from`, без дат — за всё время. В `/maps/trending/beatsaver` и при `sortBy=voting` всегда `0`.
- `stars_from`/`stars_to`: карта подходит, если в диапазоне хотя бы одна сложность; приходят все её сложности. При `type=all` (в том числе с `songStatus=6`) сервер отбирает и нерейтинговые карты, по звёздам, которых не отдаёт: в ответе `stars: null`. Например, `stars_from=15` даёт 10 235 карт при `type=all` и 1 при `type=ranked`.
- **Неизвестный плейлист в `playlistIds` не ошибка: сервер отдаёт весь каталог** (133 529 карт). Так отвечают `0`, несуществующие ID и плейлисты двух старых событий (`33` у события 1, `11503` у события 32), хотя `/playlist/33` отвечает 200. Источник данных считает плейлистом только ответ с `total` меньше 50 000, иначе отдаёт `NotFound`; в самом большом плейлисте среди избранных и событий 162 карты.
- У плейлиста `total` карт не всегда равен `mapCount`: у 11 из 77 избранных он отличается, обычно меньше (карт нет на BeatLeader), но бывает и больше (71835: 8 и 9).
- `id` в `/playlists/featured/paged` — номер записи, а не плейлиста. ID плейлиста — последний сегмент `playlistLink`.
- `/maps/trending/beatsaver`: `metadata` от другого списка (`itemsPerPage: 5`, `total: 311981`), не использовать.
- `/events`: у `leader` мировые `pp` и `rank`, а у участников `/event/{id}/players` — `pp`, `rank` и `countryRank` в событии. `leader` бывает `null`, `playlistId` без карт — `0`. Участников бывает меньше, чем `playerCount` (140 и 245).
- `eventType` приходит и в `/events`, и в `/event/{id}`. На 2026-12-31 у 73 событий он `0`, ещё по одному: `1` (77, каждый день новая карта), `2` (87, танцы), `3` (88, Better Faster Song). На сайте есть ещё `4` (Better Super Fast), в списке он не встретился.
- Единицу `pp` у участников сервер не присылает, она прописана в коде сайта. При `eventType` `1` и `2` это очки, у событий 32 и 48 (`eventType` `0`) — число скоров, у остальных — PP. У события 62 (Project Tree) значения 5, 2, 1, но особой единицы в общей таблице сайта для него нет (у события своя страница), поэтому оставлено PP.
- `GET /event/{id}` — 200, поля `id`, `name`, `endDate`, `playlistId`, `image`, `description`, `eventType`. `playerCount` и `leader` там нет, приложение этот запрос не использует.
- У события 81 `/event/81/players` отдаёт 336 571 игрока, то есть почти весь рейтинг, хотя `playlistId` у него `0`.
- Участники неизвестного события — 200 и пустой список, а не 404.
- Фикстуры сокращены вручную; мапперы, ники, ID и аватары игроков выдуманы.

## BeatSaver — `https://api.beatsaver.com`

| Назначение | Метод и путь | Ключевые поля | Фикстура |
|---|---|---|---|
| Карта по hash | `GET /maps/hash/{hash}` | `id` (ключ карты, например `b724`), `name`, `metadata{bpm,duration,songName,songSubName,songAuthorName,levelAuthorName}`, `uploader.name`, `ranked`, `blRanked`, `versions[]{hash,state,downloadURL,coverURL,previewURL,diffs[]}` | `beatsaver/map_by_hash.json` |
| Карта не найдена | то же | 404, JSON `{"success": false, "errors": ["Not Found"]}` | `beatsaver/map_not_found.json` |

- `versions[]` может содержать несколько версий. Нужную ищем по совпадению `versions[].hash` с hash из скора (без учёта регистра).
- Хосты отличаются от тех, что отдаёт BeatLeader: `downloadURL` — `r2cdn.beatsaver.com/{hash}.zip`, `coverURL` и `previewURL` — `cfcdn.beatsaver.com/{hash}.jpg|.mp3`.
- `versions[].diffs[]`: `characteristic`, `difficulty`, `njs`, `nps`, `notes`, `seconds`, `stars`, `blStars`, `label`.

Проверено 2026-11-13 (разведка превью, разработчик B):
- В `versions[]` приходят `hash`, `state`, `createdAt`, `sageScore`, `diffs`, `downloadURL`, `coverURL`, `previewURL`. Нужную версию выбираем по `hash`, а не берём `versions[0]` вслепую.
- `previewURL` → `https://cfcdn.beatsaver.com/{hash}.mp3`, `downloadURL` → `https://r2cdn.beatsaver.com/{hash}.zip`.
- HTTP Range на обоих CDN: явный диапазон `bytes=a-b` работает (`206` и `Content-Range` с полным размером). Суффиксный `bytes=-N` игнорируется: приходит `200` и файл целиком.
- **Холодный кэш CDN (проверено 2026-11-13 на 8 свежих картах):** пока zip нет в кэше Cloudflare, первый запрос с Range получает `200` без `Content-Range` и файл целиком. Если этот ответ оборвать и сразу повторить запрос, приходит `206` (`CF-Cache-Status: HIT`). `HEAD` на zip отвечает `404`, размер им не узнать.
- Размер zip на 12 картах: 1,9–13,6 МБ.
- **Можно не качать весь zip.** `Info.dat` лежит в самом конце архива: на 3 картах его запись начиналась за 789–1190 байт до конца файла, сжатый размер 488–820 байт. Схема: запрос `bytes=0-0` (узнать размер из `Content-Range`) → запрос последних ~16 КБ → central directory → запись `Info.dat`. Реализовано в `MapArchiveDataSource` (`:core:network`). Потоковое чтение всего zip (`ZipInputStream`) остаётся запасным путём, если записи в хвосте нет.

## Info.dat
- v2: `_previewStartTime`, `_previewDuration` (в корне). Версия в `_version` (`2.0.0`, `2.1.0`).
- v4: `audio.previewStartTime`, `audio.previewDuration`. Версия в `version` (`4.x.x`). Есть отдельное поле `songPreviewFilename`: превью может резаться из другого аудиофайла, не из `audio.songFilename`.
- Числа бывают и целыми (`12`), и дробными (`12.0`, `85.5`): парсить как `Double`.
- Оба поля могут отсутствовать: BeatSaver в этом случае считает их равными 0.
- В zip с BeatSaver файл всегда называется `Info.dat` и лежит в корне (сервер перезаписывает его при загрузке карты, на 12 картах подтверждено). Поиск без учёта регистра оставляем как защиту.
- `Info.dat` в архиве **последняя** запись (на всех 12 картах). При потоковом чтении с начала это значит прочитать почти весь zip, поэтому выгоднее Range-запрос хвоста (см. раздел BeatSaver).
- Фикстуры: [`core/network/src/test/resources/info-dat/`](../core/network/src/test/resources/info-dat/README.md) (две реальные v2 и синтетическая v4).

### Проверка: совпадает ли `previewURL` с игровым фрагментом?

**Результат: начало совпадает, длина нет.** `previewURL` — это всегда 10,2 с, вырезанные из трека начиная с `previewStartTime`. `previewDuration` сервер не учитывает.

Источник: исходники BeatSaver, [`ZipHelperWithAudio.generatePreview`](https://github.com/beatmaps-io/beatsaver-common-mp/blob/master/src/jvmMain/kotlin/io/beatmaps/common/zip/ZipHelperWithAudio.kt): пропускает `previewInfo.start` секунд (или 0, если старт больше длины трека), берёт `10.2f` секунд, кодирует в mp3 128 кбит/с стерео без фейдов.

Замер на 12 картах (длина mp3 посчитана по MPEG-фреймам; на слух с игрой не сравнивал):

| Карта | Info.dat | `previewStart` | `previewDuration` | Длина mp3 |
|---|---|---|---|---|
| `43a1f` | 2.1.0 | 12 | 10 | 10,19 с |
| `1a0b6` | 2.0.0 | 12 | 10 | 10,19 с |
| `1e6ff` | 2.0.0 | 85,5 | 10 | 10,19 с |
| `d7fa` | 2.0.0 | 12 | **30** | 10,19 с |
| `55b77` | 2.1.0 | 10,95 | 10 | 10,19 с |
| `55b76` | 2.1.0 | 35 | **20** | 10,19 с |
| `55b75` | 2.0.0 | 61 | 10 | 10,18 с |
| `55b72` | 2.1.0 | 20 | **20** | 10,18 с |
| `55b6d` | 2.1.0 | 194 | **18** | 10,21 с |
| `556e9` | 2.1.0 | 52,5 | **70,5** | 10,19 с |
| `559eb` | 2.1.0 | 174 | 10 | 10,18 с |
| `55b60` | 2.1.0 | 77 | 10 | 10,18 с |

У 5 карт из 12 `previewDuration` больше 10 с, и mp3 покрывает только начало окна.

Что из этого следует для хайлайта:
- Запасной вариант «полный трек и seek» с `previewURL` невозможен: полного трека на CDN нет, он есть только внутри zip (`song.egg`, это ogg).
- Аудио в MVP: играем `previewURL` целиком с нуля, без seek. Длина окна аудио = `min(previewDuration, 10,2)`.
- Реплей: стартуем с `time = previewStart * 1000` и держим окно `previewDuration` из `Info.dat`. Если `previewDuration` равно 0 или отсутствует, берём 10 с.
- Чтобы просто проиграть аудио, `Info.dat` не нужен. Он нужен только ради точки старта и длины окна реплея.
- Если понадобится аудио на всё окно длиннее 10,2 с, придётся доставать `song.egg` из zip. В MVP не делаем.

## Replay viewer
`https://replay.beatleader.com/?scoreId={id}&time={ms}&speed={%}`

**Домен (проверено 2026-11-14):** `replay.beatleader.xyz` отвечает `301` на `replay.beatleader.com` с теми же параметрами. В приложении ссылка строится сразу на `.com`, а WebView оставляет у себя оба домена BeatLeader (`isReplayViewerHost`): пока он пропускал только `.xyz`, редирект уходил в браузер.

Параметры по [README просмотрщика](https://github.com/BeatLeader/BeatSaber-Web-Replays):

| Параметр | Значение |
|---|---|
| `scoreId` | ID скора BeatLeader |
| `time` | старт, миллисекунды, целое, от 0 до длины песни |
| `speed` | скорость, проценты, целое, 0–200 |
| `jd` | jump distance, метры, дробное, 5–50 |
| `link` | прямая ссылка на `.bsor` вместо `scoreId` |
| `playlist` | ID плейлиста BeatLeader, реплеи подряд |

- Встраивание в iframe README разрешает. JS API, `postMessage` и параметра автопаузы в документации нет, поэтому авто-пауза по `previewDuration` делается своим таймером в приложении (или JS-инъекцией в `<audio>`/плеер, это надо пробовать на устройстве).
- **Внутреннее устройство страницы (по исходникам, 2026-11-14; на устройстве не проверено).** Публичного API нет, но сценой A-Frame можно управлять из `evaluateJavascript`. Так сделан `ReplayScript` в `:feature:highlights`:
  - с параметром `time` реплей открывается **на паузе** (`song.js`: `isPaused: {default: queryParams.time !== undefined}`), сам он не стартует;
  - запуск: `scene.emit('usergesturereceive')` + `scene.emit('gamemenuresume')`, пауза: `scene.emit('pausegame')`, где `scene = document.querySelector('a-scene')`;
  - время песни в секундах: `scene.components.song.getCurrentTime()`; играет ли: `scene.components.song.data.isPlaying`; грузится ли реплей: `...data.isReplayLoading`.
  - Это не контракт: при обновлении просмотрщика скрипт может тихо перестать работать. Тогда реплей остаётся на паузе на точке превью и управляется кнопками самой страницы.
- Сравнение двух реплеев (`scoreId` + `scoreId2`) умеет только неофициальный форк [Web-Replays-Compare](https://github.com/Byaidu/BeatSaber-Web-Replays-Compare), у официального просмотрщика такого параметра нет.

Проверка в Android WebView (JS, WebGL, производительность) → результат: **не проверено**, нужен реальный телефон или эмулятор. Что проверить: грузится ли сцена с `javaScriptEnabled` и `domStorageEnabled`, стартует ли звук без жеста (`mediaPlaybackRequiresUserGesture = false`), срабатывает ли `time`, FPS на слабом устройстве.

## Rate limits / ограничения

- **BeatLeader API** в каждом ответе отдаёт заголовки `X-Rate-Limit-Limit: 10s`, `X-Rate-Limit-Remaining: <n>`, `X-Rate-Limit-Reset: <ISO-время>`. Наблюдаемое значение `Remaining` сразу после запроса — 48–49, то есть лимит около 50 запросов за 10 секунд на IP. Ответ 429 в ходе разведки не получали (≈45 запросов с паузой 1 с).
- Интерцептор может читать `X-Rate-Limit-Remaining` и `X-Rate-Limit-Reset`, чтобы притормаживать до 429.
- **Пагинация BeatLeader**: `page` с 1, `count` до 100, общий размер — в `metadata.total`. Конец списка: `page * itemsPerPage >= total` либо пустой `data`.
- **История**: `count` — число дней, верхнего ограничения не нашли (`count=1000` вернул 200).
- **CDN скорстатов** отдаёт `ETag` и `Last-Modified` — можно кэшировать через OkHttp. Заголовков лимита нет.
- **HTTP-кэш** (проверено 2026-11-14): `api.beatleader.com` и `api.beatsaver.com` не присылают ни `Cache-Control`, ни `ETag`, ни `Last-Modified`, поэтому их ответы в дисковый кэш OkHttp не попадают — для них кэшем служит Room. Кэш работает только для скорстатов: без `Cache-Control` OkHttp считает ответ свежим 10 % времени, прошедшего с `Last-Modified`. Запросы zip-архива карты идут с `Cache-Control: no-store`.
- **BeatSaver API** заголовков лимита не отдаёт. Точный лимит вживую не проверяли.
- User-Agent сервером не проверяется (запрос без него тоже проходит), но мы отправляем его всегда.

## Что не очевидно из Swagger

- Параметр `stats=true` у профиля можно не передавать: это значение по умолчанию.
- Сортировке нужен ещё `order` (`desc`/`asc`), в плане его нет.
- `GET /score/{playerId}/{hash}/{diff}/{mode}` есть только в полной (недокументированной) спецификации. Работает, но формально не часть публичного API и может измениться.
- В ответе этого эндпоинта нет данных о карте (`leaderboard: null`). Для сравнения название и обложку берём из скора первого игрока.
- `GET /leaderboard/{id}` принимает ID лидерборда (`b72491`), а не hash. ID берём из `leaderboardId` скора.
