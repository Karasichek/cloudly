## Что и зачем

<!-- Коротко: что меняется и какую задачу решает. -->

## Как проверяли

- [ ] `./gradlew :app:testDebugUnitTest`
- [ ] `./gradlew :app:assembleDebug`
- [ ] Изменённые Kotlin-файлы проходят ktlint (`tools/ktlint-changed.sh origin/main`)
- [ ] Проверено на устройстве (для UI)

## Чек-лист

- [ ] Одна цель: фикс **или** одна фича, без посторонних изменений
- [ ] Новые видимые строки переведены (`app/src/main/assets/i18n/ru.tsv`)
- [ ] Не менял `targetSdk` (28 — намеренно) и закреплённую версию OpenCode
- [ ] Секреты в код/логи не попали
- [ ] Если это релизный PR: notes `docs/releases/<tag>.md` и бамп `versionName`+бейджа по `docs/VERSIONING.md`

## Скриншоты (если UI)

<!-- Перетащите сюда картинки до/после. -->
