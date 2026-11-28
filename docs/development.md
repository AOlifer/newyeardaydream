# Руководство по разработке

## Ветки и правила работы

| Ветка | Назначение |
|---|---|
| `develop` | Вся работа. Коммиты пишутся только сюда. |
| `master` | Релизы. Попадает только слиянием из `develop`, отдельных коммитов не бывает. |

Правила:

- Коммиты — на русском языке, от имени автора проекта.
- Один коммит — один смысл: «логика отсчёта», «сцена», «иконки». Каждый коммит должен собираться.
- Каждое заметное изменение — запись в [журнале изменений](../CHANGELOG.md), раздел «Не выпущено».
- В репозиторий не попадают `local.properties` (путь к SDK у каждого свой), ключи подписи
  и артефакты сборки — они перечислены в `.gitignore`.

## Окружение

- Android Studio с встроенным JDK 17 или новее.
- Android SDK: платформа Android 15 (API 35) и Build Tools.
- `local.properties` с параметром `sdk.dir` создаёт Android Studio при первом открытии проекта.

Версии Gradle и Android Gradle Plugin зафиксированы в `gradle/wrapper/gradle-wrapper.properties`
и `gradle/libs.versions.toml`. Обновлять их лучше отдельным коммитом: связка проверена
на реальной сборке, и её легко воспроизвести.

## Сборка и тесты

```bash
./gradlew assembleDebug       # отладочный APK: app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest   # тесты; заодно рисует кадры сцены в app/build/reports/preview/
./gradlew assembleRelease     # релизная сборка без подписи: app/build/outputs/apk/release/
./gradlew lintDebug           # статический анализ, отчёт в app/build/reports/
```

Тест-рендер `ScenePreviewTest` рисует ключевые моменты сцены (обычный отсчёт, последние секунды,
праздник, экран 4:3) в PNG. Это не сравнение «пиксель в пиксель», а способ увидеть картинку
без телевизора — после правок в рисовании откройте файлы и посмотрите на них.

Сторонних зависимостей нет: только платформа Android и стандартная библиотека Kotlin.
Для тестов подключены JUnit 4 и Robolectric.

## Установка на телевизор и проверка

```bash
adb connect <IP-телевизора>:5555
adb install -r app/build/outputs/apk/debug/app-debug.apk

# Главный экран
adb shell am start -W -n io.github.aolifer.newyeardaydream/.ui.MainActivity

# Сразу сцена в нужном режиме: live, demo_countdown (10 секунд до праздника) или demo_celebration
adb shell am start -W -n io.github.aolifer.newyeardaydream/.ui.MainActivity \
    --es io.github.aolifer.newyeardaydream.extra.MODE demo_celebration
```

Перед запуском другого режима остановите приложение (`adb shell am force-stop io.github.aolifer.newyeardaydream`):
если оно уже открыто, система может просто поднять его и выбросить новый параметр.

Заставка:

```bash
# Выбрать нашу заставку активной
adb shell settings put secure screensaver_components io.github.aolifer.newyeardaydream/.dream.NewYearDreamService

# Показать заставку сейчас, не дожидаясь бездействия
adb shell am start -n com.android.systemui/.Somnambulator

# Убедиться, что работает: mCurrentDreamName должен указывать на нашу службу
adb shell dumpsys dreams | grep mCurrentDreamName
```

`settings put` меняет настройку телевизора. Запомните прежнее значение
(`adb shell settings get secure screensaver_components`), чтобы вернуть его после проверки.

Любое нажатие на пульте закрывает заставку. Отправляя нажатия через `adb shell input keyevent`,
сначала убедитесь (`adb shell dumpsys window | grep mCurrentFocus`), что на экране ваше приложение:
на телевизоре может быть открыт экран настроек, и нажатие уйдёт в него.

## Замер плавности

Показатель «Janky frames» из `dumpsys gfxinfo` на некоторых телевизорах обманчив: в него попадает
ожидание синхроимпульса экрана, и даже пустой кадр выглядит «не уложившимся» в бюджет.
Правду говорит композитор — в какие моменты кадры действительно показаны:

```bash
adb shell dumpsys SurfaceFlinger --list | grep newyeardaydream    # имя слоя окна (в фокусе)
adb shell dumpsys SurfaceFlinger --latency-clear '<слой>'
adb shell dumpsys SurfaceFlinger --latency '<слой>' > latency.txt
python -X utf8 -I tools/perf/present-cadence.py latency.txt
```

`present-cadence.py` считает интервалы между показами и пропущенные синхроимпульсы.
`framestats.py` разбирает `dumpsys gfxinfo … framestats` и показывает, на каком этапе кадра
уходит время: поток интерфейса, синхронизация или графическая система.

Результат на Xiaomi Mi TV (Android 11, 1920 × 1080, 60 Гц):

| Сцена | Пропусков |
|---|---|
| Обычный отсчёт | 0 из 126 |
| Праздник с салютом | 0 из 125 |

## Как устроена сцена

Сцена рисуется в «виртуальном» холсте 1920 × 1080, который масштабируется на экран целиком —
все размеры заданы в одних единицах независимо от разрешения. `NewYearScene` расставляет слои
и ничего не знает про View и Service, поэтому её можно нарисовать в тесте. `SceneView` запрашивает
кадры у `Choreographer`; кисти и буферы создаются один раз, в отрисовке нет выделений памяти.

## Уроки производительности

Проверено на реальном телевизоре, цифры — из замеров выше.

- **Линии дороги, точки дёшевы.** Сглаженные линии со скруглёнными концами система превращает
  в контурные фигуры, и на слабом GPU это тяжело. Салют из 600 искр, нарисованный линиями,
  терял около 95 % кадров (31 кадр/с). Те же искры точками — 60 кадров/с.
- **Точки рисуйте группами.** Искры и звёзды группируются по цвету и яркости: у группы общие кисть
  и размер, и вся группа уходит одним вызовом `drawPoints`.
- **Не верьте первому показателю.** `gfxinfo` сообщил о 99 % «плохих» кадров у сцены, которая шла
  ровно 60 кадров/с; замер композитора это опроверг.

## Графика

Баннер Android TV (320 × 180) и значки генерирует `tools/art/generate-art.ps1` — рисунок повторяет
сцену и использует тот же шрифт Nunito. Скрипту нужна Windows (System.Drawing):

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File tools\art\generate-art.ps1
```

Адаптивную иконку для Android 8 и новее описывают векторные файлы
`app/src/main/res/drawable/ic_launcher_*.xml`; их правят вручную.

Дети хранятся в `app/src/main/res/drawable-nodpi/children_atlas.png`: это утверждённые
иллюстрированные образы по фотографиям. `Children` один раз декодирует атлас и выделяет
три фигуры. Дыхание и покачивание деформируют небольшую сетку, сохраняя стопы неподвижными;
веки рисуются отдельно поверх глаз, не затрагивая очки. В кадре нет декодирования изображений
или создания новых массивов. При замене атласа нужно заново проверить координаты глаз и границы фигур.

Чтобы экспортировать восьмисекундное GIF-превью всей сцены и крупный план детей (20 кадров/с):

```powershell
$env:NEW_YEAR_ANIMATION_PREVIEW = "1"
.\gradlew.bat :app:testDebugUnitTest --tests "*ChildrenPreviewTest" --rerun-tasks
Remove-Item Env:NEW_YEAR_ANIMATION_PREVIEW
```

Результаты — `app/build/reports/preview/children-scene.gif`, `children-closeup.gif`
и PNG нейтральной фазы и моргания. Это рендер самой Android-сцены; без переменной окружения
дорогой экспорт пропускается, обычные тесты продолжают создавать только ключевые PNG-кадры.

## Релиз

1. Перенести записи из раздела «Не выпущено» журнала изменений в раздел с номером версии и датой.
2. Поднять `versionCode` и `versionName` в `app/build.gradle.kts`.
3. Слить `develop` в `master` с коммитом слияния (`git merge --no-ff develop`) и поставить тег `vX.Y.Z`.
4. Собрать подписанный APK и приложить его к релизу.

Ключ подписи ещё не создан. Когда он появится, файл ключа и пароли хранятся вне репозитория.
Приложение, установленное отладочной сборкой, не обновится релизной: у них разные подписи —
сначала придётся удалить старую.

## Замечания lint

`lintDebug` завершается без ошибок. Предупреждения «доступна более новая версия» о Gradle,
Android Gradle Plugin и `compileSdk` оставлены сознательно: до публикации в Google Play
версии нужно обновить разом и проверить сборку.
