# AGENTS.md

Привет! Это шпаргалка для людей и AI-агентов, которые работают с кодом sprout.
Подробности — в [`docs/DEVELOPERS.md`](docs/DEVELOPERS.md) и [`docs/VERSIONING.md`](docs/VERSIONING.md).

> Это инструкции для работы **над репозиторием**. Не путайте их с `AGENTS.md`,
> который само приложение генерирует внутри Ubuntu-окружения на телефоне
> (`app/src/main/java/io/github/karasichek/sprout/data/Memory.kt`) — это разные вещи.

## Быстрый старт

```sh
./gradlew :app:testDebugUnitTest     # JVM-тесты всех слоёв
./gradlew :app:assembleDebug         # debug APK
```

Нужно: **JDK 21** и **Android SDK Platform 37.1**. Локальной Android SDK может не быть —
тогда сборку и тесты проверяет CI, а end-to-end проверяйте в GitHub Actions.

## Что нельзя ломать

- **`targetSdk = 28` намеренно.** proot запускает бинарники из app storage; на API 29+
  Android это запрещает. Не поднимайте без замены модели запуска.
- **OpenCode закреплён на 1.19.4.** API-клиент и SSE заточены под неё. Менять версию —
  только проверив сессии, сообщения, провайдеров, MCP и SSE.
- **Пути к файлам гостя** — только через `RuntimePaths.safeHost()` / `resolveGuestPath()`.
- **Все диалоги и попапы** — через `Dialog` / `Popup` из пакета `ui.components`
  (файл `AppWindows.kt`; объекта `AppWindows` нет), иначе
  игнорируется размер шрифта из настроек.
- **Оптимистичные сообщения** в чате не должны теряться при загрузке истории.
- Долгие гостевые команды — на `Sandbox.dispatcher`, не на UI-диспетчере.

## Стиль

- Kotlin, Jetpack Compose, Material 3. Правила ktlint — в `.editorconfig`;
  проверка изменённых файлов: `tools/ktlint-changed.sh origin/main`.
- Новые видимые строки — через `Txt(...)`; перевод в `app/src/main/assets/i18n/ru.tsv`
  (детали в DEVELOPERS.md, раздел Localization).
- Не добавляйте DI-фреймворк: граф зависимостей живёт в `Graph`.

## Тесты

`app/src/test/java/io/github/karasichek/sprout/` — чистые JVM-тесты, фикстуры в `app/src/test/resources/fx/`.
Инструментальных тестов и эмулятора нет: UI проверяется вручную на устройстве.

## Релизы

- Тег формата `vYY.MINOR.PATCH[-STAGE.N]` (`v26.1.0-rc-2`), где `YY` — две последние цифры года, правила — `docs/VERSIONING.md`.
- На каждый тег нужен `docs/releases/<tag>.md`; без него `release.yml` падает (так и задумано).
- Один пререлиз — одно направление (фикс **или** одна улучшалка), без смеси.
- Опубликованные теги и ассеты неизменяемы: не перезаписывайте, выпускайте следующий номер. Исключение: тег, чей Release упал до публикации ассетов, можно один раз перенести на фикс-коммит (правила — в `docs/VERSIONING.md`).
- CI: `Tests` гоняет тесты на push/PR в `main`; `Release` собирает arm64 и armv7 APK по тегу.

## Репозиторий

Один фикс или фича — один коммит; сообщения коммитов по-русски. Не коммитьте секреты
(ключи, токены, `*.keystore`). Разработка — в своей ветке, PR — в `main`.
