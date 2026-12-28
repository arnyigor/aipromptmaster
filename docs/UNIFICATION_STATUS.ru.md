# Объединение приложений — состояние 2026-10-01

## Рабочие проекты

- `G:/Android/AndroidStudioProjects/aipromptmaster`: Android (`app`), Desktop (`desktop`), общий KMP-контракт (`prompt-contract`). Ветка `codex/unify-android-desktop`.
- `G:/Android/OpenideProjects/aiprompts`: 932 публичных промпта, schema/validator/package, один catalog publisher. Ветка `codex/catalog-cleanup`.

## Выполненные пункты

1. Проверены исходные Git bundles и ZIP локальных важных файлов.
2. Собраны исходные приложения и зафиксирован baseline.
3. Android-копии сверены; основной Android сохранён, старые отличия архивированы.
4. Desktop перенесён с историей Git и проверен в новом расположении; старый каталог aiprompts-kmp вынесен в архив.
5. Подготовлены отдельные Android/Desktop CI и release по точному тегу; Android/Desktop и catalog remote CI прошли в draft PR. Удалён автопуш version.properties. Signed APK проверен без публикации; сертификат совпадает с версией 2.0.0.
6. Общий DTO, legacy aliases, storage envelope, manifest и адаптеры подключены к обоим клиентам.
7. Исправлены destructive fallback и импорт: транзакции, Mutex, строгие ID/snapshot, проверки manifest/checksum, явные tombstones с защитой личных записей, избранного и заметок. Исторический DDL версий 1–3 восстановлен из выпущенного APK и Git с указанием происхождения. Все пять DatabaseMigrationTest прошли на Android 12: исторические 1/2/3→8, 4→8 и защита личных данных при обновлении каталога.
8. Личные файлы Desktop отделены от Git в `.aiprompts/personal_prompts`. Редактирование делает запись личной. JSON-экспорт исправлен и использует общий DTO. CLI candidate/stage готовит публичные записи на отдельный просмотр, снимает личные флаги и notes, не меняет исходный экспорт и не публикует автоматически.
9. Schema/validator, воспроизводимый ZIP, manifest, контрольные суммы и единственный publisher каталога готовы и проверены локально.
10. Python, исходный Desktop, orphan Kotlin и локальные входные/выходные файлы вынесены в архив. Полная копия старого Compose с Git проверена; файлы остатка и .git перенесены в архив. Исходная папка пуста; её удаление отклонено автоматической проверкой без подробной причины.
11. Удалены повторная serialization dependency, неиспользуемые kapt/viewBinding, старые wire DTO и невызываемый прямой GitHub publisher. Поддерживаемые библиотеки массово не обновлялись. Исправлены потеря переменных, author ID, UTC-даты, JSON-экспорт, сохранение избранного/рейтинга Android при редактировании и фильтрация Desktop по тегам.
12. Локальные unit/contract tests, Android lint/APK, сборка instrumentation APK, Desktop portable и изолированный runtime smoke завершены. 932 записи и 932 wire documents в изолированной БД. Продолжение: полный Desktop suite, EXE/MSI, signed APK и общая адаптивная оболочка проверены; актуальные результаты — ADAPTIVE_UI_VERIFICATION.ru.md.

## Проверка

Из корня приложения:

```powershell
.\gradlew.bat :prompt-contract:jvmTest :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

Из `desktop`:

```powershell
.\gradlew.bat :prompt-contract:jvmTest :shared:desktopTest --tests '*UseCaseTest' --tests '*PromptSynchronizerTest' --tests '*LegacyCatalogSafetyTest' --tests '*PromptExtensionsTest' --tests '*CatalogDatabaseSafetyTest' --tests '*PromptWireRoundTripTest' :desktopApp:createDistributable
```

Реальный архив каталога проверяется common module test при `PROMPT_CATALOG_ARCHIVE=<полный путь к prompts.zip>`; файл зарегистрирован как test input, поэтому его изменение не пропускается Gradle cache. Без внешнего архива этот acceptance test skipped, остальные contract tests автономны.

Артефакты: `app/build/outputs/apk/debug`, `desktop/desktopApp/build/compose/binaries/main/app/AIPrompts`. Portable нужно переносить целой папкой с runtime, app и launcher.

Логи: `C:/Users/ArnyPC/.codex/unification-android-acceptance.log`, `unification-desktop-acceptance.log`, `desktop-real-migrations.log`. Android 12 Emulator: 7 instrumentation tests прошли. Последние логи: mobile-providers-final.log, mobile-providers-final-instrumentation.log, desktop-providers-final.log в C:/Users/ArnyPC/.codex. Android: 37 unit tests; Desktop: 151 passed / 6 skipped.

## Архивы и восстановление

`G:/Android/ProjectArchives/2026-10-01-AiPrompts` содержит полный старый Compose, исходный Desktop, Python, конфигурации и материалы. Локальные секреты не включены в новые коммиты. Исходные bundles/ZIP: `C:/Users/ArnyPC/.codex/backups/aiprompts-unification-20260930-215834`. Android master не изменён; исходная Desktop история также сохранена в Git ветке `codex/desktop-source-history` и объединена как ancestor новой ветки.

## Улучшение промпта из Python

- [x] Исходники `ai_dialog.py` и `prompt_editor.py` сохранены в архиве Python.
- [x] В Desktop добавлена кнопка «Улучшить» в карточке промпта, в широком и узком режиме.
- [x] Можно выбрать RU/EN, ID модели, пожелания, температуру, лимит токенов и потоковый ответ. Подключение берётся из настроек LLM; пользовательский OpenAI-совместимый endpoint может работать без ключа.
- [x] Есть предпросмотр, отмена, время первого ответа и общее время. Ошибочный, оборванный или обрезанный ответ нельзя применить.
- [x] «Применить к черновику» меняет только выбранный язык и делает запись личной. Сохранение выполняется отдельно; чат и публичный каталог не изменяются.
- [x] Шесть автономных тестов проверяют ответы, параметры, отмену и явное применение. Desktop portable собран.
- [x] Настоящие HTTP-запросы проверены на локальном OpenAI-совместимом сервере: streaming/non-streaming, параметры и работа без API key. Тест компонента подтверждает применение только к выбранному языку и сохранение отдельным действием.
- [x] Проверены PNG реального Compose-диалога при ширине 1100 и 480 px через ImageComposeScene, без computer-use. Предпросмотр и генерация подняты выше параметров. Исправлена видимость сохранения личного черновика публичной записи в узком режиме.
- [x] Реальная обычная генерация и streaming OpenRouter прошли с системным OPENROUTER_API_KEY. Отдельный реальный сценарий улучшения промпта не запускался; его HTTP и применение проверены автономно.

Архивирование Python не означало полного переноса всех его функций. Отдельный просмотр рассуждений и приблизительная скорость токенов Python-диалога в эту реализацию не включены.

Общая адаптивная оболочка реализована в `shared-ui`: нижняя навигация, rail и постоянная боковая панель выбираются по ширине окна. Общие тема, редактор текста, управление провайдерами и политика свайпов используются обоими клиентами. Navigation 3/Decompose и содержимое платформенных экранов остаются адаптерами. Актуальные результаты и ограничения: [ADAPTIVE_UI_VERIFICATION.ru.md](ADAPTIVE_UI_VERIFICATION.ru.md).

## Мобильная версия и провайдеры

- [x] Улучшение промпта добавлено в Android: RU/EN, предпросмотр, отмена, применение к черновику и отдельное сохранение.
- [x] Профили провайдеров доступны в обоих клиентах: OpenRouter, шаблоны OpenAI/LM Studio/Ollama и свой OpenAI-совместимый сервер.
- [x] Отдельные ключи и модели, проверка подключения, поиск моделей, шифрованное хранение; прежний OpenRouter сохранён.
- [x] Мобильные PNG и доступность кнопки при открытой клавиатуре проверены на Android 12 Emulator.

Инструкция: [PROVIDERS_AND_IMPROVEMENT.ru.md](PROVIDERS_AND_IMPROVEMENT.ru.md).

## Migration gate перед релизом (2026-10-13)

Протокол с контрольными суммами и командами: `G:/Android/OpenideProjects/aiprompts/docs/MIGRATION_GATE_2026-10-13.ru.md`.

- Схема БД, созданная опубликованным APK v0.1.0, совпадает с `legacy-schemas/1.sql` полностью (кроме `IF NOT EXISTS`) — восстановленный DDL подтверждён независимо.
- Реальные БД публичных релизов прогнаны через обновление на код HEAD: v1 (v0.1.0) → 8, v4 (v1.3.3) → 8, v6 (2.0.0) → 8. Данные сохранены: личные промпты, заметки, избранное, чаты, `systemPrompt`, вложения сообщений, избранные модели.
- Буквальный `install -r` подписанного APK поверх опубликованного 2.0.0 прошёл, БД 6→8, данные целы.
- Карта схем публичных релизов: v0.1.0 → 1, v0.3.0 → 1, v1.1.0 → 4, v1.3.3 → 4, 2.0.0 → 6. Схемы 2/3 в релизы не попадали.
- Найден блокер: signed APK из `a03cee8` падал на реальных БД v1/v4 (`no such table: models` в `MIGRATION_6_7`) из-за пустой `MIGRATION_4_5`; исправлено в `947214d`. **Релиз собирать только с коммита не старше `947214d`.**
- `models.isAvailable = NULL` после 6→7 — ожидаемо (`Boolean? = null`, «не проверена»), DAO учитывает NULL.
- Локальная сборка даёт `versionCode 20000` (из `version.properties`), равный опубликованному 2.0.0; в CI версия берётся из тега, поэтому релизный тег должен быть выше 2.0.0.
- Старые клиенты не синхронизируют каталог: их поиск папки `prompts` находит `aiprompts-kmp/…/ui/prompts` в `master` каталога. Обновляющийся пользователь приходит с пустым каталогом; импорт делает новый клиент.
- Не выполнено: сборка release-signed APK из HEAD поверх старого релиза (пароль keystore только в GitHub secrets), шаг 3 плана (unit/lint, EXE/MSI, fresh install, installer, smoke) — следующий этап.

## Итерация 2026-11-13: стабильность чата, модели и настройки

Проверено на Android 12 (AVD) и на ONEPLUS A6013 (Android 11), данные реального устройства сохранены.

### Room
- **v9**: `messages.reasoning` + `messages.reasoning_chars` — размышления модели сохраняются (троттлинг 400 мс) и восстанавливаются после перезапуска приложения.
- **v10**: `models` получила **составной ключ** `(providerId, id)`; legacy-строки с `providerId=''` нормализуются в `openrouter`. Миграция прогнана на реальной БД телефона (8 → 10) без потери данных.
- Desktop: БД **v5**, `chat_messages.reasoning`; reasoning приходит из `delta.reasoning_content` и показывается в `ThinkingBlock`.

### Чат
- Ответ модели без первого токена показывает анимированный индикатор; при наличии reasoning вместо него — сворачиваемый блок «Думает… · N симв.» (в развёрнутом виде весь текст со скроллом).
- Автоскролл: отправка всегда прокручивает вниз; ответ догоняется, только если пользователь не отлистал историю вверх.
- Заголовок чата снова показывает **имя модели** с шевроном (тап открывает выбор); отдельный чип убран. Имя сокращается (`shortModelName`): путь к `.gguf` → имя файла.
- В шапке ответа — измеренные метрики: `модель · 8.0 с · 98 симв./с`. Оценка «Примерно N токенов» удалена.
- Компактная типографика markdown (`compactMarkdownTypography`): заголовки больше не рендерятся как 45–57 sp.
- Быстрый ввод в поиске промптов и моделей больше не теряет и не переставляет символы (локальное состояние поля).

### Провайдеры и модели
- Пресет «OpenRouter — бесплатные» (`openrouter/free`).
- Список моделей читается из БД по **всем** провайдерам, с группировкой и заголовками; фильтр-чипы по провайдеру.
- Выбор модели переключает активный профиль на её владельца; избранное и доступность обновляются по паре `(providerId, id)`.
- Устаревшие модели провайдера удаляются при обновлении списка, но избранные и выбранная сохраняются.
- Ошибки провайдера показываются человеческим текстом: 401/403/403-Cloudflare/404/429/5xx (`providerHttpMessage`).

### Настройки и синхронизация
- Отдельная вкладка **«Синхронизация»** с карточкой каталога и статусом.
- Этапы `CHECKING → DOWNLOADING → VALIDATING → IMPORTING → DONE` и прогресс: проценты по байтам при известном `Content-Length`, иначе индикатор без процентов.

### Исправленные дефекты
- Английский текст при копировании промпта помечался префиксом `RU:` → исправлено на `EN:`.
- Дубль заголовка на экране «Модели»; отсутствовал пустой экран с действием «Обновить список».
- Вкладка «Синхронизация» не переключалась (`onSection` пропускал неизвестный id).
- `SettingsViewModel` не получал синхронизатор из DI.
- Тест миграций ссылался на устаревшую версию БД.

### Ограничения
- Чат через OpenRouter с мобильной сети и эмулятора получает `403 Access denied by security policy` (Cloudflare) — это сеть, а не код. Локальный OpenAI-совместимый сервер работает.
- Байтовый прогресс синхронизации невозможен без `Content-Length`.
- Reasoning не передаётся в контекст следующего запроса (по замыслу).

## Релиз v2.1.0 (2026-12-28)

- Ветка `codex/unify-android-desktop` влита в `master` (`a2ac06b42688626934fb18bc424ef2c8b80df5ef`); ветка каталога `codex/catalog-cleanup` влита в `master` репозитория `aiprompts` (`95ea6b5`). Лишние ветки удалены; 4 старые ветки с уникальными коммитами сохранены бандлом `G:/Android/ProjectArchives/2026-12-28-unmerged-branches/`.
- Тег `v2.1.0` на `a2ac06b`; GitHub Release `v2.1.0` (Latest) опубликован. APK: `versionName 2.1.0`, `versionCode 20100`, SHA-256 `88e16e211710b0412105387f091da99d416c0c0c276183e862b9e74d219786ed`, сертификат `f8485c5be4e36086dee1f3663dd3354189e395a9fd408378474a34f9474f26a8` (совпадает с 2.0.0).
- `Application checks` на `master` зелёный (Android + Desktop); release workflow для `verify_only` и тега `v2.1.0` завершились успешно.
- Живой апгрейд на Android 12 эмуляторе: опубликованный 2.0.0 (`sha256 fc7b6e93804509d2a890d111ef9365e0cc3768a594c08a5ba53bebf4998db1d9`) → засеянная БД v6 → `adb install -r` релизного 2.1.0: `user_version 6 → 10`, процесс жив, FATAL нет. Сохранены личный промпт (`notes`, `is_favorite`, `variables_json`), диалог с `systemPrompt`, сообщение с `model_id`, избранная модель (`providerId` нормализован в `openrouter`). Каталог пересинхронизирован: 932 + 1 личный = 933 записи.
- Instrumentation на Android 12: 20 тестов прошли, включая `DatabaseMigrationTest`; путь 4 → 10 теперь проверяется явно.
- P1 после релиза: `version.properties` → 2.1.0, удалён мёртвый Maven-репозиторий `maven.pkg.jetbrains.space`, в `checks.yml` и `release.yml` добавлен статический запрет `fallbackToDestructiveMigration`, в `PromptStorage` добавлены `decodeOrNull`/`decodeLenient` для чтения локальной БД (строгий `decode` сохранён для каталога).
