# 📱 MetersApp (Счетчики) — Полная документация проекта

## 1. Общие сведения
* **Название приложения:** MetersApp (Счетчики) / «Мои Счётчики»
* **Package Name:** `com.example.metersapp`
* **Платформа:** Android (нативно, Kotlin + XML)
* **Минимальная версия ОС:** Android 7.0 (API 24)
* **Целевая версия / Compile SDK:** API 37 (Android 16)
* **Текущая версия:** 1.6 (`versionCode = 7`)
* **Ссылка в RuStore:** https://www.rustore.ru/catalog/app/com.example.metersapp
* **Лицензия / Статус:** Бесплатная (Freemium с лимитами), закрытый исходный код (локальный/Git).

---

## 2. Технологический стек и зависимости
* **Язык:** Kotlin (Kotlin DSL для Gradle)
* **Сборка:** Android Gradle Plugin (AGP) 9.4.0, KSP (Kotlin Symbol Processing)
* **UI:** XML Views, Material Design 3, ConstraintLayout, RecyclerView
* **Архитектура:** MVVM (ViewModel + StateFlow/Flow + Coroutines)
* **База данных:** Room (SQLite) v2.8.5 (с миграциями, текущая версия БД — 4)
* **Графики:** MPAndroidChart v3.1.0 (через JitPack)
* **Фоновые задачи:** WorkManager (`androidx.work:work-runtime-ktx:2.9.0`)
* **Экспорт:** CSV (ручной парсинг/запись), PDF (встроенный `android.graphics.pdf.PdfDocument`)
* **Настройки:** SharedPreferences (`AppSettings`)
* **Lifecycle:** Lifecycle ViewModel KTX / Runtime KTX 2.8.7, Coroutines Android 1.8.1

---

## 3. История версий (Changelog)

* **v1.0** — Базовый релиз: объекты, счётчики (ХВС, ГВС, Электро, двухтарифный), показания, тарифы, расчёт расхода и стоимости, редактирование/удаление показаний, экспорт/импорт CSV, лимиты Freemium (1 объект, 2 счётчика).
* **v1.1** — Редактирование и удаление счётчиков (долгое нажатие), чередование цветов строк («зебра»), отображение единиц измерения (м³, кВт·ч), разделение расхода и стоимости на две строки.
* **v1.2** — График расхода (MPAndroidChart), блок итогов (общий расход и стоимость), поддержка газа (`MeterType.GAS`), **История тарифов** (расчёт стоимости по тарифу, действовавшему на дату показания), меню «Три точки» (Overflow), адаптация под тёмную тему, исправление сортировки.
* **v1.3** — Экран настроек (шестерёнка на главном экране): принудительный выбор темы (Системная/Светлая/Тёмная), очистка кэша, отображение версии (`BuildConfig.VERSION_NAME`). Улучшенные графики для двухтарифных счётчиков (переключатель Сумма/День/Ночь, цвет линии). Средний расход и прогноз стоимости под графиком.
* **v1.4** — Экспорт в PDF (отчёт А4 с таблицей и итогами), диалог «Информация о поверке» в меню (расчёт оставшихся дней, месяцев и лет), единицы измерения в PDF.
* **v1.5** — Push-уведомления (WorkManager): ежедневная проверка, настройка дня месяца и вкл/выкл в Настройках, запрос разрешения `POST_NOTIFICATIONS` для Android 13+.
* **v1.6** — Умные уведомления: проверка наличия показаний за текущий месяц в БД. Если показаний нет → «Пора снять и передать показания!», если есть → «Пора передать показания в УК!». Улучшенное форматирование текста уведомлений (`BigTextStyle`).

---

## 4. Структура проекта

```text
app/src/main/
├── AndroidManifest.xml
├── java/com/example/metersapp/ (или kotlin+java)
│   ├── MainActivity.kt                 # Главный экран (список объектов)
│   ├── MeterListActivity.kt            # Экран списка счётчиков объекта
│   ├── MeterDetailActivity.kt          # Экран счётчика (инфо, график, показания, PDF/CSV)
│   ├── SettingsActivity.kt             # Экран настроек (тема, кэш, напоминания)
│   ├── data/
│   │   ├── AppDatabase.kt              # Room DB (version = 4), миграции 2->3, 3->4
│   │   ├── entity/
│   │   │   ├── MeterObject.kt          # Таблица objects (id, name)
│   │   │   ├── Meter.kt                # Таблица meters + enum MeterType
│   │   │   ├── Reading.kt              # Таблица readings
│   │   │   └── Tariff.kt               # Таблица tariffs
│   │   └── dao/
│   │       ├── MeterObjectDao.kt
│   │       ├── MeterDao.kt
│   │       ├── ReadingDao.kt           # Включая getReadingsCountInPeriod()
│   │       └── TariffDao.kt
│   ├── ui/
│   │   ├── adapter/
│   │   │   ├── ObjectAdapter.kt
│   │   │   ├── MeterAdapter.kt
│   │   │   └── ReadingAdapter.kt       # Зебра, расчёт по историческому тарифу, единицы
│   │   └── viewmodel/
│   │       ├── MainViewModel.kt
│   │       ├── MeterListViewModel.kt
│   │       └── MeterDetailViewModel.kt # meter, readings, tariffs, importStatus
│   ├── utils/
│   │   └── AppSettings.kt              # SharedPreferences: Pro, тема, напоминания
│   └── worker/
│       └── ReminderWorker.kt           # CoroutineWorker для уведомлений
└── res/
    ├── layout/                         # activity_*, item_*, dialog_*
    ├── drawable/                       # ic_cold_water, ic_hot_water, ic_electricity, ic_gas, ic_settings
    └── values/                         # strings, colors, themes (Material3)
```

---

## 5. Модель базы данных (Room v4)

### Таблицы:
1. **`objects` (`MeterObject`)**
    * `id: Long` (PK, autoGenerate)
    * `name: String`
2. **`meters` (`Meter`)**
    * `id: Long` (PK)
    * `objectId: Long` (FK -> objects.id, CASCADE)
    * `type: MeterType` (`COLD_WATER`, `HOT_WATER`, `ELECTRICITY`, `GAS`)
    * `name: String`
    * `serialNumber: String`
    * `verificationDate: Long`, `verificationEndDate: Long` (timestamp)
    * `digits: Int = 6`
    * `isTwoTariff: Boolean = false`
    * `tariff: Double?`, `tariffNight: Double?` (устаревшие поля, оставлены для миграции; расчёт идёт по таблице `tariffs`)
3. **`readings` (`Reading`)**
    * `id: Long` (PK)
    * `meterId: Long` (FK -> meters.id, CASCADE)
    * `date: Long` (timestamp)
    * `value: Double?` (для однотарифных)
    * `valueDay: Double?`, `valueNight: Double?` (для двухтарифных)
4. **`tariffs` (`Tariff`)**
    * `id: Long` (PK)
    * `meterId: Long` (FK -> meters.id, CASCADE)
    * `dateFrom: Long` (timestamp начала действия)
    * `rate: Double` (дневной/обычный тариф)
    * `rateNight: Double?` (ночной тариф)

### Миграции:
* **2 → 3:** `ALTER TABLE meters ADD COLUMN tariff REAL`, `ADD COLUMN tariffNight REAL`.
* **3 → 4:** Создание таблицы `tariffs` и индекса `index_tariffs_meterId`.

---

## 6. Ключевые алгоритмы и особенности реализации

### 6.1. Умный расчёт стоимости по истории тарифов
Для каждого показания ищется тариф, действующий на его дату:
```kotlin
val applicableTariff = tariffs.filter { it.dateFrom <= reading.date }.maxByOrNull { it.dateFrom }
```
* Для однотарифных: `cost = (current.value - previous.value) * applicableTariff.rate`
* Для двухтарифных: `cost = diffDay * rate + diffNight * rateNight`
* Защита от отрицательного расхода: если `diff < 0`, выводится «Ошибка ввода», стоимость не начисляется.

### 6.2. Графики (MPAndroidChart)
* Используется `LineChart` с `CUBIC_BEZIER` и заливкой.
* Данные переворачиваются (`readings.reversed()`), чтобы график шёл слева направо (от старых к новым).
* Поддерживаются режимы `currentChartMode`: `0` (Сумма), `1` (День), `2` (Ночь). Для ночи линия оранжевая (`#FF9800`), иначе синяя (`#1976D2`).
* Средний расход: `totalConsumption / (chronologicalReadings.size - 1)`.
* Прогноз: `averageConsumption * currentTariff.rate` (для двухтарифного — грубое деление 50/50).

### 6.3. Экспорт и импорт
* **CSV:** Разделитель `;`, колонки: `Дата;Показание;Показание день;Показание ночь;Расход;Стоимость`. Имя файла: `Meter_<Name>_<Serial>_<timestamp>.csv`. Импорт читает позиционно (столбцы 0..3), привязывает к открытому счётчику.
* **PDF:** Рисуется через `PdfDocument` на листе A4 (595×842 px). Содержит шапку, таблицу (до 20 последних показаний), единицы измерения и итоги.

### 6.4. Напоминания и WorkManager
* В `MainActivity` регистрируется `PeriodicWorkRequest` на 24 часа (`enqueueUniquePeriodicWork`).
* `ReminderWorker` (наследник `CoroutineWorker`):
    * Проверяет `settings.isReminderEnabled`.
    * Сравнивает текущий день месяца с `settings.reminderDay`.
    * Вызывает `hasReadingsThisMonth()` (запрос `COUNT(*)` в `ReadingDao` за период с 1-го по последнее число месяца).
    * В зависимости от результата выбирает заголовок/текст уведомления.

### 6.5. Freemium и Pro-режим
* В `AppSettings` хранится `isProVersion: Boolean`.
* Бесплатные лимиты: **1 объект**, **2 счётчика на объект** (проверки в `MainActivity.showAddEditObjectDialog` и `MeterListActivity`).
* **Секретный переключатель для разработчика:** долгое нажатие (3 секунды) на заголовок «Мои объекты» (`R.id.titleText`) в `MainActivity`. В релизных сборках блок закомментирован (`/* ... */`).

### 6.6. Тёмная тема и Edge-to-Edge
* Тема применяется в `MainActivity.onCreate` до `setContentView` через `AppCompatDelegate.setDefaultNightMode(...)`.
* Отступы от системных панелей (статус-бар и навигация) реализованы через `ViewCompat.setOnApplyWindowInsetsListener` на корневом `R.id.main`.
* Цвета текста и фона используют системные атрибуты (`?android:attr/textColorPrimary`, `?attr/colorSurfaceVariant`, `?attr/colorPrimary`), чтобы корректно работать в обеих темах.
* Зебра в списке показаний использует `android.R.attr.windowBackground` для чётных и полупрозрачный слой `#15808080` для нечётных.

---

## 7. Конфигурация сборки

### `gradle.properties` (важно!)
Для совместимости KSP со встроенным Kotlin в AGP 9.x добавлена строка:
```properties
android.disallowKotlinSourceSets=false
```
*(Gradle будет выдавать экспериментальное предупреждение — это нормально).*

### `app/build.gradle.kts`
* Включено `buildFeatures { buildConfig = true }` (для доступа к `BuildConfig.VERSION_NAME`).
* `versionCode` / `versionName` поднимаются вручную перед каждым релизом.
* Подключены репозиторий JitPack (в `settings.gradle.kts`) и зависимость `MPAndroidChart`.

### `AndroidManifest.xml`
Разрешения:
* `android.permission.POST_NOTIFICATIONS` (Android 13+)
* `android.permission.RECEIVE_BOOT_COMPLETED`
  Активности: `MainActivity` (LAUNCHER), `MeterListActivity`, `MeterDetailActivity`, `SettingsActivity`.

---

## 8. Сборка и подписание APK
1. **Build → Generate Signed Bundle / APK...**
2. Выбрать **APK** → **Next**.
3. Указать Keystore: `my-release-key.jks`, пароль хранилища, alias (`key0`), пароль ключа.
4. Выбрать **Release** → **Create**.
5. Готовый файл: `app-release.apk` (сохранять как `MetersApp_vX.Y.apk`).

### ⚠️ Критически важно:
* Файл `my-release-key.jks` и пароли — единственный способ выпускать обновления. **Потеря ключа = невозможность обновить приложение в RuStore**.
* Перед сборкой релиза проверять, что секретный Pro-переключатель закомментирован.

---

## 9. Публикация в RuStore и монетизация
* **Магазин:** RuStore Console (console.rustore.ru), вход через VK ID.
* **Требования к скриншотам:** строго вертикальные 9:16 (например, 1080×1920 или 720×1280), без чёрных полос.
* **Верификация:** для физлиц требуется подтверждение профиля через VK Business ID / Госуслуги (для сохранения возможности загрузки версий).
* **Монетизация в RuStore:** встроенные платежи доступны только ИП/юрлицам. Для физлица возможные варианты:
    1. Бесплатное распространение (текущий вариант).
    2. Продажа ключей активации Pro-версии через почту техподдержки (офлайн-проверка подписи Ed25519/RSA + оферта, статус самозанятого для приёма платежей).
    3. Публикация в Google Play / RuStore после оформления ИП/самозанятости.

---

## 10. Резервное копирование
В папке бэкапа рекомендуется хранить:
1. Исходный код проекта + Git-репозиторий (GitHub).
2. Keystore (`my-release-key.jks`) + текстовый файл с паролями и alias.
3. Собранные APK всех версий.
4. Данную документацию (`README.md`).
5. Экспортированную историю переписки/заметок по разработке.


## 11. Предпочтения по работе с ИИ
* Я новичок в Android-разработке, объясняй шаги подробно.
* Чтобы избежать ошибок со скобками, давай изменения готовыми файлами целиком (для полной замены).
* При проблемах со сборкой проси прислать первые 5–10 строк ошибок из вкладки Build или Logcat.
* Работаем на Windows, пути к adb: C:\Users\user\AppData\Local\Android\Sdk\platform-tools\adb.exe
* Секретный Pro-режим в MainActivity.kt должен быть закомментирован в релизных сборках.


## 12. Технические нюансы, грабли и текущий статус (для ИИ)

### Легаси-поля и миграции (не удалять без необходимости!)
* В таблице `meters` остались поля `tariff` и `tariffNight` (появились в миграции 2->3). Сейчас расчёты идут через таблицу `tariffs` (миграция 3->4), но эти поля оставлены для совместимости схемы БД.
* В `AppDatabase` включён `fallbackToDestructiveMigration(dropAllTables = true)` — на этапе разработки/тестов. При релизе/обновлениях нужно помнить, что при несовпадении схемы данные могут удалиться (сейчас миграции 2->3 и 3->4 прописаны явно).
* Версия БД: 4. При добавлении новых таблиц/колонок обязательно поднимать версию и писать `Migration`.

### Известные «удалённые» или отключённые вещи
* Вибрация в секретном Pro-переключателе была удалена (вызывала вылет/ошибки на эмуляторе).
* Кнопки «Назад» в Activity убраны — используется системная навигация Android.
* Иконка настроек: стандартная `@android:drawable/ic_menu_preferences` не подошла (на некоторых версиях выглядит как ключ), поэтому создан свой вектор `res/drawable/ic_settings.xml` (шестерёнка Material).
* Иконка уведомлений: в `ReminderWorker` намеренно оставлена `R.drawable.ic_cold_water` (пользователю нравится логотип приложения в шторке), а не системный колокольчик.

### Особенности UI/UX
* Тёмная тема: все цвета текста/фона завязаны на системные атрибуты (`?android:attr/textColorPrimary`, `?attr/colorSurfaceVariant`, `?attr/colorPrimary`), чтобы работало в обеих темах. Не хардкодить `#000`/`#fff`.
* Отступы от системных панелей: используется `WindowInsetsCompat` (statusBars + navigationBars) на корневом `R.id.main`. Плюс в некоторых layout стоит `paddingTop="56dp"` для защиты от edge-to-edge.
* Зебра в `ReadingAdapter`: чётные строки — цвет `android.R.attr.windowBackground`, нечётные — полупрозрачный `#15808080`.
* Цвета графиков: сумма/день — синий `#1976D2`, ночь — оранжевый `#FF9800`, заливка — `#33E3F2FD` / `#33FF9800`.
* Строгая логика дат: расход не может быть отрицательным (если пользователь ввёл меньшее показание, показывается «Ошибка ввода», стоимость не считается).

### Статус версий и публикации (актуализировать при изменениях)
* В RuStore опубликованы: 1.0, 1.1, 1.2 (и далее по мере выкладки).
* Локально собраны и подготовлены: 1.3, 1.4, 1.5, 1.6 (версия 1.6, `versionCode = 7` — последняя собранная, с умными уведомлениями).
* Требуется подтвердить профиль RuStore через VK Business ID (для физлица, через Госуслуги), чтобы не потерять возможность загрузки новых версий.
* Встроенная монетизация RuStore для физлиц недоступна (только ИП/юрлица). Обсуждалась альтернатива: офлайн-ключи активации Pro через почту техподдержки + статус самозанятого.

### Как проверять напоминания
* В `ReminderWorker` есть лог с тегом `REMINDER_TEST` («Найдено показаний за этот месяц: N»).
* Для отладки WorkManager можно временно добавлять тестовую кнопку с `OneTimeWorkRequestBuilder<ReminderWorker>()` (после проверки удалять!).
* Проверка через ADB: `adb shell dumpsys jobscheduler` или принудительный запуск воркера; путь к adb: `C:\Users\user\AppData\Local\Android\Sdk\platform-tools\adb.exe`.

### Правила совместной работы с ИИ
1. Перед правкой файла — присылать его полный текущий код.
2. Если файл меняется сильно — просить/получать полную замену файла (чтобы не терять скобки).
3. При ошибке сборки присылать первые 5–10 строк из вкладки Build или Logcat.
4. После каждого крупного шага — коммит и push в Git.