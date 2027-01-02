<div align="center">
<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/banner-dark.png">
  <img alt="Sprout app by Karasichek — AI coding agent and OpenCode server on Android" src="docs/banner-light.png" width="100%">
</picture>
<h3>Свободный OpenCode-сервер прямо на телефоне.</h3>
<p>Запускай OpenCode локально на Android (без root и ПК) или подключайся к серверу на компьютере.</p>
<p>
<a href="https://github.com/Karasichek/sprout/releases"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/badges/release-dark.svg"><img alt="Latest release" src="docs/badges/release-light.svg" height="32"></picture></a>
<a href="https://github.com/Karasichek/sprout/releases"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/badges/downloads-dark.svg"><img alt="Downloads" src="docs/badges/downloads-light.svg" height="32"></picture></a>
<picture><source media="(prefers-color-scheme: dark)" srcset="docs/badges/android-dark.svg"><img alt="Android 8 or newer" src="docs/badges/android-light.svg" height="32"></picture>
<a href="LICENSE"><picture><source media="(prefers-color-scheme: dark)" srcset="docs/badges/license-dark.svg"><img alt="MIT license" src="docs/badges/license-light.svg" height="32"></picture></a>
</p>
<p>
<picture><source media="(prefers-color-scheme: dark)" srcset="docs/badges/kotlin-dark.svg"><img alt="Kotlin" src="docs/badges/kotlin-light.svg" height="32"></picture>
<picture><source media="(prefers-color-scheme: dark)" srcset="docs/badges/compose-dark.svg"><img alt="Jetpack Compose" src="docs/badges/compose-light.svg" height="32"></picture>
<picture><source media="(prefers-color-scheme: dark)" srcset="docs/badges/opencode-dark.svg"><img alt="OpenCode" src="docs/badges/opencode-light.svg" height="32"></picture>
</p>
</div>

# Sprout — AI coding agent for Android by Karasichek

> **Sprout app by Karasichek on GitHub:** this repository is the official home of the open-source Sprout Android app — [Karasichek/sprout](https://github.com/Karasichek/sprout). Download the [APK from Releases](https://github.com/Karasichek/sprout/releases), read the [project website](https://karasichek.github.io/) or the [developer guide](docs/DEVELOPERS.md).

**sprout** — неофициальный Android-клиент и хост для [OpenCode](https://opencode.ai/). На 64-битном телефоне он поднимает Ubuntu 24.04 в [proot](https://github.com/termux/proot) и запускает `opencode serve` локально. Можно и как удалённый клиент к OpenCode на компьютере.

[Website: karasichek.github.io](https://karasichek.github.io/) · [Source & APK on GitHub](https://github.com/Karasichek/sprout/releases)

> ⚠️ **Release candidate:** проект в активной разработке. Баги и идеи — в [Issues](https://github.com/Karasichek/sprout/issues).

<p align="center">
  <img src="docs/screenshots/readme-demo.gif" width="340" alt="sprout — демо: главный экран, ответ с графиком, провайдеры, навыки, локальный сервер">
</p>

## ✨ Возможности

- 💬 **Чат с агентом** — проекты, сессии, live-вывод, работа с файлами прямо с телефона.
- 🤖 **Субагенты и ревью** — параллельные агенты, шаги/терминал, просмотр diff и keep/undo по файлам.
- 🔌 **Провайдеры и модели** — интеграции OpenCode, вход где поддерживается, свои OpenAI/Anthropic-compatible endpoint’ы.
- 📱 **Инструменты телефона** — уведомления, буфер обмена, камера, загрузки, ссылки, запуск приложений, превью и шаринг (можно отключать).
- 🧠 **Память и usage** — память в Markdown, токены/стоимость/лимиты провайдера (где доступно).
- 🗂️ **Проекты и превью** — организация работы и просмотр локальных файлов проекта.
- 💾 **Бэкап и перенос** — экспорт чатов, логинов, памяти, навыков, проектов и настроек. Архив держи в секрете.
- 🎨 **Интерфейс** — темы/looks, включая sprout-маскота, и подходящая иконка лаунчера.

## 🖼️ Скриншоты

| 🏠 Главный экран | 🕶️ Анонимный чат | 📊 Графики и картинки |
|---|---|---|
| <img src="docs/screenshots/2.jpg" width="260" height="530" alt="Главный экран с облачком и подсказками"> | <img src="docs/screenshots/1.jpg" width="260" height="530" alt="Анонимный чат без сохранения истории"> | <img src="docs/screenshots/4.jpg" width="260" height="530" alt="Ответ с графиком-картинкой"> |
| 🔌 Провайдеры | 🧩 Навыки | 🔎 Глубокое исследование |
| <img src="docs/screenshots/3.jpg" width="260" height="530" alt="Список провайдеров и моделей"> | <img src="docs/screenshots/7.jpg" width="260" height="530" alt="Навыки: создание, импорт и встроенные"> | <img src="docs/screenshots/6.jpg" width="260" height="530" alt="Настройки глубокого исследования"> |
| 🖥️ Локальный сервер | 🌐 Удалённые устройства | 📈 Итоги |
| <img src="docs/screenshots/8.jpg" width="260" height="530" alt="Локальный сервер OpenCode"> | <img src="docs/screenshots/9.jpg" width="260" height="530" alt="Удалённые устройства и сессии"> | <img src="docs/screenshots/5.jpg" width="260" height="530" alt="Итоги использования за месяц"> |

## 📦 Установка

1. Скачай APK под своё устройство из [GitHub Releases](https://github.com/Karasichek/sprout/releases). Самые свежие сборки — сверху (RC помечены как pre-release, это нормально и стабильнее всего).
2. Установи APK (разреши установку из источника, если попросит Android).
3. Открой sprout и пройди setup. Первый локальный запуск скачает Ubuntu и OpenCode — нужен интернет и свободное место.
4. Войди в провайдер / настрой модель и начинай чат.

- 📱 **arm64-v8a** — полный локальный runtime (Android 8.0+ / API 26+).
- 🧩 **armv7** — только удалённый клиент к OpenCode на другом устройстве.

## 🔗 Подключение к компьютеру

1. Телефон и ПК — в одной доверенной локальной сети.
2. На ПК запусти:

   ```sh
   curl -fsSL https://raw.githubusercontent.com/Karasichek/sprout/main/tools/connect-qr.sh | sh
   ```

3. В sprout: **Remote devices → Add device → Scan QR code** и отсканируй QR из терминала.
4. Держи скрипт запущенным во время работы; завершение — **Ctrl+C**.

Скрипт поднимает OpenCode в локальной сети и генерирует пароль на сессию. Используй только в доверенной сети; если не подключается — проверь сеть и firewall порта.

## 🛠️ Сборка

Нужно: **JDK 21** и **Android SDK Platform 37.1**.

```sh
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`. CI гоняет тесты на push/PR в `main` и собирает релизы по тегам. Подробнее: [docs/DEVELOPERS.md](docs/DEVELOPERS.md).

## 📚 Документация

- [Developer guide](docs/DEVELOPERS.md) — архитектура, runtime, API, тесты.
- [Versioning and releases](docs/VERSIONING.md) — теги и релизный процесс.
- [Release notes](docs/releases/) — изменения по версиям.
- [Third-party notices](THIRD_PARTY_NOTICES.md) — сторонние компоненты и лицензии.

## ⚠️ Ограничения и безопасность

- 🧱 Локальный runtime только для **arm64**; armv7 — remote-only.
- 📌 OpenCode закреплён на **1.19.4** (под эту версию заточен API-клиент).
- 🔐 `targetSdk 28` намеренно: proot должен запускать бинарники из app storage (APK вне Google Play).
- 🌐 Удалённый pairing открывает сервер в локальной сети — только доверенная сеть, останавливай скрипт после работы.
- 🗄️ Архивы бэкапа приватны: в них могут быть данные авторизации.

## 📄 Лицензия

Код приложения — [MIT](LICENSE). Сторонние bundled-компоненты (PRoot GPL-2.0-or-later, talloc LGPL-3.0-or-later, libandroid-shmem BSD-3-Clause, AndroidX/Compose/OkHttp/Coil Apache-2.0, шрифты SIL OFL 1.1, CA bundle MPL-2.0) перечислены в [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md). Ubuntu Base 24.04 и OpenCode (MIT) скачиваются в рантайме, не распространяются в APK.

sprout — неофициальный клиент и не связан с разработчиками OpenCode.
