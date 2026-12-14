# Релиз

Release-сборка подписывается **upload key**. В Google Play включён Play App Signing: Play проверяет
нашу подпись, а пользователям раздаёт приложение, подписанное своим ключом. Поэтому потеря upload key
не смертельна: его сбрасывают через поддержку Play, приложение остаётся тем же.

## 1. Создать upload key (один раз)

Ключ лежит **вне репозитория**, например в `~/keys/blstats-upload.jks`. Пароли вводите сами, в чат и в
код их не пишем.

```sh
keytool -genkeypair -v \
  -keystore ~/keys/blstats-upload.jks \
  -alias upload \
  -keyalg RSA -keysize 2048 -validity 10000
```

`keytool` лежит в `bin/` любого JDK, например `$JAVA_HOME/bin/keytool`. Файл ключа и пароли сохраните
в менеджере паролей: без них новую версию в Play не загрузить.

## 2. Ключ для сборки (в каждом терминале)

Релиз собирается локально или на GitHub (см. ниже). `app/build.gradle.kts` берёт ключ из переменных окружения.
Без них release собирается неподписанным (`app-release-unsigned.apk`), и это нормально для проверки R8.

```sh
export BLSTATS_KEYSTORE_FILE=~/keys/blstats-upload.jks
export BLSTATS_KEYSTORE_PASSWORD=...
export BLSTATS_KEY_ALIAS=upload
export BLSTATS_KEY_PASSWORD=...
```

Сверить ключ: `keytool -list -v -keystore ~/keys/blstats-upload.jks -alias upload | grep SHA256` должен
дать `BB:15:11:02:63:CC:3D:37:63:7C:02:75:78:75:A1:E3:A5:48:1D:B9:F7:A8:CD:14:91:FD:4D:DC:37:0C:9B:24`.

### Сборка на GitHub

Workflow `.github/workflows/release.yml` собирает подписанные AAB и APK по тегу `v*` или вручную
(Actions → Release build → Run workflow) и кладёт их вместе с `mapping.txt` в артефакты запуска.
Нужны включённые GitHub Actions и четыре секрета (Settings → Secrets and variables → Actions):

| Секрет | Что положить |
|---|---|
| `BLSTATS_KEYSTORE_BASE64` | файл ключа в base64: `base64 -w0 ~/keys/blstats-upload.jks` |
| `BLSTATS_KEYSTORE_PASSWORD` | пароль хранилища |
| `BLSTATS_KEY_ALIAS` | `upload` |
| `BLSTATS_KEY_PASSWORD` | пароль ключа |

## 3. Выпустить версию

1. В `gradle.properties` поднять `blstats.versionCode` на 1 и `blstats.versionName`: тег должен быть равен
   `v<versionName>`, иначе версия в приложении разойдётся с релизом.
   Play отклоняет сборку, если `versionCode` не больше, чем у прошлой загруженной.
2. Коммит `chore(release): 1.2.0`, PR, слияние в `main`.
3. Тег на коммите слияния в `main`:
   ```sh
   git tag -a v1.2.0 -m "BeatLeader Stats 1.2.0" && git push origin v1.2.0
   ```
4. Собрать подписанные AAB и APK из чистой рабочей копии на этом теге:
   ```sh
   ./gradlew lint detekt test :app:bundleRelease :app:assembleRelease
   ```
   Сохранить вместе с ними `app/build/outputs/mapping/release/mapping.txt`: без него не расшифровать падения.
5. Сверить подпись: `apksigner verify --print-certs` должен дать тот же SHA-256, что и ключ.
6. Релиз с APK под именем `BeatLeaderStats-1.2.0.apk`:
   `gh release create v1.2.0 --verify-tag --title "BeatLeader Stats 1.2.0" --notes-file notes.md BeatLeaderStats-1.2.0.apk`.

## 4. Загрузить во внутреннее тестирование

Play Console → приложение → Testing → Internal testing → Create new release → загрузить `app-release.aab`.

## Release на телефоне

Release поверх debug-сборки на телефон не встанет: у них разные подписи. Сначала
`adb uninstall io.github.nahaichukplaton.blstats`, при этом пропадут кэш и закреплённый профиль.

## Размер

Замер на версии 0.1.0 (R8 и сжатие ресурсов включены):

| Файл | Размер |
|---|---|
| `app-release.apk` | 2,7 МБ |
| `app-release.aab` | 7,0 МБ, из них 4,4 МБ — файл сопоставления R8 для Play; на устройство он не попадает |

Самое крупное в APK — код: `classes.dex` занимает 2,3 МБ в архиве и 4,5 МБ после распаковки. Размер смотрите после каждой
release-сборки.

С baseline profile (см. ниже) APK вырос до 2,8 МБ: профиль занимает 11 КБ, остальное — `profileinstaller`.

## Baseline profile

Профиль говорит Android, какой код скомпилировать заранее, при установке: запуск и основные экраны.
Лежит в `app/src/release/generated/baselineProfiles/` и вшивается в каждую release-сборку
(`assets/dexopt/baseline.prof`). При установке из Play его применяет Play, при установке APK вручную —
`androidx.profileinstaller`.

- `baseline-prof.txt` — запуск и сценарий по экранам: поиск, профиль, скоры, деталь скора, сравнение, Followed Activity, кланы (рейтинг и клан), история уведомлений.
  `SkillTriangle` рисуется в карточке профиля и в «Maps won» сравнения, отдельного шага ему не нужно.
- `startup-prof.txt` — только запуск. По нему R8 кладёт код старта в первый DEX-файл.

Замер на Xiaomi 23117RA68G (Android 16), `benchmarkRelease`, холодный старт, медиана из 10 запусков,
метрика — время до полной отрисовки (`reportFullyDrawn`, его вызывает `ReportDrawn()`).
Дата замера 2026-12-04, профиль снят после добавления Followed Activity, кэша сравнения и сплэша:

| | Время до полной отрисовки |
|---|---|
| Без профиля (`cmd package compile -f -m verify`) | 725 мс |
| С профилем (`cmd package compile -f -m speed-profile`) | 587 мс (−138 мс, −19 %) |

Как мерили: поставили `benchmarkRelease`, запустили один раз и подождали около 10 секунд, чтобы
`profileinstaller` записал профиль. Затем выставили режим компиляции
`adb shell cmd package compile -f -m <режим> io.github.nahaichukplaton.blstats` и 10 раз сделали
`am force-stop` + `am start -W`. Время берём из строки `Fully drawn` в logcat.

Раньше, до сплэша, мерили время до первого кадра; те цифры с новыми не сравнивают.

Абсолютные числа между замерами в разные дни сравнивать не стоит: они зависят от нагрева и заряда
телефона. Сравнивается только «без профиля» и «с профилем» внутри одного замера.

### Когда обновлять

Перед релизом, если заметно менялись экраны или библиотеки (Compose, Coil, Vico, Room). Файлы
руками не правим, только перегенерируем.

### Как обновить

Нужен телефон на Android 13+ (root не нужен) с отладкой по USB.

```sh
./gradlew :app:generateReleaseBaselineProfile
```

Сценарий (`baselineprofile/.../AppDriver.kt`) сам ходит по приложению и обращается к живому API
BeatLeader (игроки `cerret`, `Carret` и `blobby56879` как «мой профиль» с подписками), занимает около 10 минут. Пока он идёт, телефон не трогаем.
«Моим профилем» становится `blobby56879` (у него есть подписки); в конце сценарий открепляет его.
Новые файлы в `app/src/release/generated/baselineProfiles/` коммитим отдельным коммитом.

Замер старта:

```sh
./gradlew :baselineprofile:connectedBenchmarkReleaseAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=io.github.nahaichukplaton.blstats.baselineprofile.StartupBenchmark
```

### Xiaomi (MIUI / HyperOS)

- В «Для разработчиков» включить «Установка через USB» и «Отладка по USB (настройки безопасности)».
- Каждую установку по USB телефон просит подтвердить, а через несколько секунд сам отменяет запрос.
  Gradle при этом пишет `BUILD SUCCESSFUL`, но в выводе есть `INSTALL_FAILED_USER_RESTRICTED`.
  Держите телефон в руках, пока не пройдут оба запроса, или поставьте APK заранее через `adb install`
  (эта команда ждёт подтверждения) и запустите тест через `adb shell am instrument`.
- Для замера старта включить приложению «Автозапуск»: Безопасность → Автозапуск → BeatLeader Stats.
  Без него замер падает с `DROP_SHADER_CACHE broadcast was not received`: MIUI не даёт будить
  остановленное приложение. После замера автозапуск можно выключить. Генерация профиля
  переустанавливает приложение, и автозапуск при этом сбрасывается: перед замером включите его снова.
- Генерация идёт около 12 минут (сам сценарий около 10), установку нужно подтвердить дважды.
  Если Gradle падает, он удаляет с телефона приложение и тест-APK.
- Если сценарий не нашёл элемент, в тексте ошибки будут первые тексты экрана, а скриншот лежит
  на телефоне в `/sdcard/Download/blstats-fail-<миллисекунды>.png` (его делает `screencap` от имени
  shell; если снять не вышло, в ошибке написано `not saved`). Забрать:
  `MSYS_NO_PATHCONV=1 adb pull /sdcard/Download/blstats-fail-<миллисекунды>.png`.
