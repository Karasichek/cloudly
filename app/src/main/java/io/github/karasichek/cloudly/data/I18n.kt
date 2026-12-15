package io.github.karasichek.cloudly.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * English and Russian. The app is written in English; in Russian every text
 * shown through [t] is looked up in i18n/<code>.tsv (English, tab, translation), and phrases with numbers
 * or names in them go through patterns in i18n/<code>.patterns.tsv (regex, tab, replacement). A text
 * without a translation stays English; tools/i18n_check.py lists those. The computer has the same.
 */
object I18n {
    /** "system", "en" or "ru". Changing it repaints every text at once. */
    var lang by mutableStateOf("system")

    /** The languages the app speaks besides English. */
    val supported = listOf("ru")

    /** The language in use: the chosen one, or the phone's own when it is one of [supported]; else "en". */
    val code: String get() = (if (lang == "system") java.util.Locale.getDefault().language else lang).takeIf { it in supported } ?: "en"

    val ru: Boolean get() = code == "ru"

    private val dicts = java.util.concurrent.ConcurrentHashMap<String, Map<String, String>>()
    private fun dict(c: String): Map<String, String> = dicts.getOrPut(c) { lines("$c.tsv").mapNotNull { l -> split(l)?.let { (a, b) -> nl(a) to nl(b) } }.toMap() }

    /** A line break inside a text is written as \n in the files. */
    private fun nl(s: String) = if ("\\n" in s) s.replace("\\n", "\n") else s

    /** TSV rows are one line each, so newlines and tabs in a phrase are written as \n and \t. */
    private fun unescape(s: String) = s.replace("\\n", "\n").replace("\\t", "\t")

    private fun split(l: String): Pair<String, String>? { val i = l.indexOf('\t'); return if (i <= 0) null else unescape(l.substring(0, i)) to unescape(l.substring(i + 1)) }

    private fun lines(name: String): List<String> = runCatching { open(name).bufferedReader().readLines() }.getOrDefault(emptyList())

    private fun open(name: String): java.io.InputStream = io.github.karasichek.cloudly.Graph.app.assets.open("i18n/$name")

    private val ruPatterns = listOf(
        "Edited (.+) · \\+(\\d+) −(\\d+)" to "Изменено $1 · +$2 −$3",
        "Read (.+)" to "Прочитал $1", "Edited (.+)" to "Изменил $1", "Wrote (.+)" to "Записал $1",
        "Searched for (.+)" to "Искал $1", "Opened (.+)" to "Открыл $1", "Frees up in (.+)" to "Освободится через $1", "(\\d+) chats deleted" to "Удалено чатов: $1", "Plan (\\d+)/(\\d+)" to "План $1/$2", "Show hidden providers \\((\\d+)\\)" to "Показать скрытых провайдеров ($1)",
        "Next attempt in (\\d+) h (\\d+) min" to "Следующая попытка через $1 ч $2 мин", "Next attempt in (\\d+) min" to "Следующая попытка через $1 мин", "Next attempt in (\\d+) s" to "Следующая попытка через $1 с",
        "You have v(\\S+)\\. GitHub didn't answer, so it's not known yet if there is a newer one\\." to "У тебя v$1. GitHub не ответил, так что пока неизвестно, есть ли версия новее.",
        "(\\d+(?:[.,]\\d)?) (MB|GB), (\\d+(?:[.,]\\d)?) (MB|GB) can be freed" to "$1 $2, можно освободить $3 $4", "Free (\\d+(?:[.,]\\d)?) (MB|GB)" to "Освободить $1 $2",
        "Today ≈ (.+)" to "Сегодня ≈ $1", "14 days ≈ (.+)" to "14 дней ≈ $1", "≈ (\\S+) of (\\S+)" to "≈ $1 из $2",
        "Limits from opencode\\.ai, updated just now\\. Costs below are list prices of (\\d+) repl(?:y|ies) seen here, about (\\S+) in 30 days\\." to
            "Лимиты с opencode.ai, обновлены только что. Расходы ниже посчитаны по прайсу из ответов здесь ($1), за 30 дней около $2.",
        "Limits from opencode\\.ai, updated (\\d+) min ago\\. Costs below are list prices of (\\d+) repl(?:y|ies) seen here, about (\\S+) in 30 days\\." to
            "Лимиты с opencode.ai, обновлены $1 мин назад. Расходы ниже посчитаны по прайсу из ответов здесь ($2), за 30 дней около $3.",
        "Limits estimated on this device\\. Costs below are list prices of (\\d+) repl(?:y|ies) seen here, about (\\S+) in 30 days\\." to
            "Лимиты посчитаны на этом устройстве. Расходы ниже посчитаны по прайсу из ответов здесь ($1), за 30 дней около $2.",
        "Imported (\\d+) notes into memory" to "В память добавлено заметок: $1", "Saved to (.+)" to "Сохранено в $1",
        "Couldn't import: (.+)" to "Не получилось импортировать: $1", "Couldn't save: (.+)" to "Не получилось сохранить: $1",
        "Updated to v(.+)" to "Обновлено до v$1", "(v\\S+) is out" to "Вышла $1",
        "(\\d+) helpers?" to "Помощников: $1", "(\\d+) on" to "$1 вкл.", "(\\d+) facts on (\\d+) shelves" to "$1 фактов на $2 полках",
        "(.+), too much for every chat: chats get a map of it, and OpenCode opens the shelves it needs" to "$1, слишком много для каждого чата: в чат уходит её карта, а нужные полки OpenCode открывает сам",
        "(.+), loaded into every chat, so OpenCode answers without opening files" to "$1, загружается в каждый чат, так что OpenCode отвечает, не открывая файлы",
        "level (\\d+)  ·  best (\\d+)" to "уровень $1  ·  рекорд $2", "best (\\d+)(.*)" to "рекорд $1$2", "rally (\\d+)" to "розыгрыш $1",
        "Working on (\\d+) chats?" to "В работе чатов: $1", "Yes! (\\d+) in a row" to "Да! $1 подряд",
        "Oops\\. That was (\\d+)\\. Tap to try again\\." to "Ой. Было $1. Нажми, чтобы ещё раз.",
        "(\\d+) min" to "$1 мин", "(\\d+) hr (\\d+) min" to "$1 ч $2 мин", "(\\d+) d (\\d+) hr" to "$1 д $2 ч",
        "Go on with (.+)" to "Продолжить на $1",
        "(\\d+) lines" to "строк: $1", "(\\d+) pages" to "страниц: $1", "(.+) connected" to "$1 подключён", "(.+) asks" to "$1 спрашивает",
        "Version (.+)" to "Версия $1", "OpenCode (\\S+) is kept" to "Сохранена OpenCode $1", "OpenCode updated to (.+)" to "OpenCode обновлён до $1",
        "Downloading OpenCode (\\S+)…" to "Скачиваю OpenCode $1…", "OpenCode (\\S+) is waiting for the chats to finish" to "OpenCode $1 ждёт, пока чаты закончат работу",
        "Testing OpenCode (\\S+)…" to "Проверяю OpenCode $1…", "Switching to OpenCode (\\S+)…" to "Переключаюсь на OpenCode $1…", "Going back to OpenCode (\\S+)…" to "Возвращаю OpenCode $1…",
        "OpenCode (\\S+) stays off: (.+)" to "OpenCode $1 не включена: $2", "OpenCode (\\S+) did not start, back on the previous one: (.+)" to "OpenCode $1 не запустилась, вернул прошлую: $2",
        "Could not update OpenCode: (.+)" to "Не получилось обновить OpenCode: $1", "Could not go back: (.+)" to "Не получилось вернуть: $1",
        "it reports version (.+)" to "она называет себя версией $1", "its API changed \\(the app speaks OpenCode (.+)\\)" to "у неё другой API (приложение работает с OpenCode $1)",
        "the server did not answer(.*)" to "сервер не ответил$1",
        "(\\d+)% of the 5-hour limit is used\\. Free models keep working when it runs out\\." to "Потрачено $1% пятичасового лимита. Когда он кончится, бесплатные модели продолжат работать.",
        "(\\d+)% of the weekly limit is used\\. Free models keep working when it runs out\\." to "Потрачено $1% недельного лимита. Когда он кончится, бесплатные модели продолжат работать.",
        "(\\d+)% of the monthly limit is used\\. Free models keep working when it runs out\\." to "Потрачено $1% месячного лимита. Когда он кончится, бесплатные модели продолжат работать.",
        "Today (.+)" to "Сегодня $1", "14 days (.+)" to "За 14 дней $1", "Last 14 days (.+)" to "За 14 дней $1",
        "Edited (.+) · \\+(\\d+) −(\\d+)" to "Изменено $1 · +$2 −$3",
        "Read (.+)" to "Прочитал $1", "Edited (.+)" to "Изменил $1", "Wrote (.+)" to "Записал $1",
        "Searched for (.+)" to "Искал $1", "Opened (.+)" to "Открыл $1", "Frees up in (.+)" to "Освободится через $1",
        "(\\d+(?:[.,]\\d)?) (MB|GB), (\\d+(?:[.,]\\d)?) (MB|GB) can be freed" to "$1 $2, можно освободить $3 $4", "Free (\\d+(?:[.,]\\d)?) (MB|GB)" to "Освободить $1 $2",
        "Today ≈ (.+)" to "Сегодня ≈ $1", "14 days ≈ (.+)" to "14 дней ≈ $1", "≈ (\\S+) of (\\S+)" to "≈ $1 из $2",
        "Limits from opencode\\.ai, updated just now\\. Costs below are list prices of (\\d+) repl(?:y|ies) seen here, about (\\S+) in 30 days\\." to
            "Лимиты с opencode.ai, обновлены только что. Расходы ниже посчитаны по прайсу из ответов здесь ($1), за 30 дней около $2.",
        "Limits from opencode\\.ai, updated (\\d+) min ago\\. Costs below are list prices of (\\d+) repl(?:y|ies) seen here, about (\\S+) in 30 days\\." to
            "Лимиты с opencode.ai, обновлены $1 мин назад. Расходы ниже посчитаны по прайсу из ответов здесь ($2), за 30 дней около $3.",
        "Limits estimated on this device\\. Costs below are list prices of (\\d+) repl(?:y|ies) seen here, about (\\S+) in 30 days\\." to
            "Лимиты посчитаны на этом устройстве. Расходы ниже посчитаны по прайсу из ответов здесь ($1), за 30 дней около $2.",
        "Imported (\\d+) notes into memory" to "В память добавлено заметок: $1", "Saved to (.+)" to "Сохранено в $1",
        "Couldn't import: (.+)" to "Не получилось импортировать: $1", "Couldn't save: (.+)" to "Не получилось сохранить: $1",
        "Updated to v(.+)" to "Обновлено до v$1", "(v\\S+) is out" to "Вышла $1",
        "(\\d+) helpers?" to "Помощников: $1", "(\\d+) on" to "$1 вкл.", "(\\d+) facts on (\\d+) shelves" to "$1 фактов на $2 полках",
        "(.+), too much for every chat: chats get a map of it, and OpenCode opens the shelves it needs" to "$1, слишком много для каждого чата: в чат уходит её карта, а нужные полки OpenCode открывает сам",
        "(.+), loaded into every chat, so OpenCode answers without opening files" to "$1, загружается в каждый чат, так что OpenCode отвечает, не открывая файлы",
        "level (\\d+)  ·  best (\\d+)" to "уровень $1  ·  рекорд $2", "best (\\d+)(.*)" to "рекорд $1$2", "rally (\\d+)" to "розыгрыш $1",
        "Working on (\\d+) chats?" to "В работе чатов: $1", "Yes! (\\d+) in a row" to "Да! $1 подряд",
        "Oops\\. That was (\\d+)\\. Tap to try again\\." to "Ой. Было $1. Нажми, чтобы ещё раз.",
        "(\\d+) min" to "$1 мин", "(\\d+) hr (\\d+) min" to "$1 ч $2 мин", "(\\d+) d (\\d+) hr" to "$1 д $2 ч",
        "Go on with (.+)" to "Продолжить на $1",
        "Already done: (.+)" to "Уже сделано: $1",
        "Version (.+)" to "Версия $1", "OpenCode (\\S+) is kept" to "Сохранена OpenCode $1", "OpenCode updated to (.+)" to "OpenCode обновлён до $1",
        "Downloading OpenCode (\\S+)…" to "Скачиваю OpenCode $1…", "OpenCode (\\S+) is waiting for the chats to finish" to "OpenCode $1 ждёт, пока чаты закончат работу",
        "Testing OpenCode (\\S+)…" to "Проверяю OpenCode $1…", "Switching to OpenCode (\\S+)…" to "Переключаюсь на OpenCode $1…", "Going back to OpenCode (\\S+)…" to "Возвращаю OpenCode $1…",
        "OpenCode (\\S+) stays off: (.+)" to "OpenCode $1 не включена: $2", "OpenCode (\\S+) did not start, back on the previous one: (.+)" to "OpenCode $1 не запустилась, вернул прошлую: $2",
        "Could not update OpenCode: (.+)" to "Не получилось обновить OpenCode: $1", "Could not go back: (.+)" to "Не получилось вернуть: $1",
        "it reports version (.+)" to "она называет себя версией $1", "its API changed \\(the app speaks OpenCode (.+)\\)" to "у неё другой API (приложение работает с OpenCode $1)",
        "the server did not answer(.*)" to "сервер не ответил$1",
        "(\\d+)% of the 5-hour limit is used\\. Free models keep working when it runs out\\." to "Потрачено $1% пятичасового лимита. Когда он кончится, бесплатные модели продолжат работать.",
        "(\\d+)% of the weekly limit is used\\. Free models keep working when it runs out\\." to "Потрачено $1% недельного лимита. Когда он кончится, бесплатные модели продолжат работать.",
        "(\\d+)% of the monthly limit is used\\. Free models keep working when it runs out\\." to "Потрачено $1% месячного лимита. Когда он кончится, бесплатные модели продолжат работать.",
        "Today (.+)" to "Сегодня $1", "14 days (.+)" to "За 14 дней $1", "Last 14 days (.+)" to "За 14 дней $1",
        "Reply to (.+)…" to "Ответить $1…",
        "(.+) can make mistakes\\. Check important changes\\." to "$1 может ошибаться. Проверяйте важные изменения.",
        "The computer sent nothing for (.+)" to "Компьютер ничего не прислал для $1",
        "Server stopped \\(code (-?\\d+)\\)\\. Restarting…" to "Сервер остановился (код $1). Перезапускаю…",
        "Can't open (.+)" to "Не удалось открыть $1",
        "Show all (\\d+) lines" to "Показать все $1 строк",
        "Next attempt in (.+)" to "Следующая попытка через $1",
        "Preview (.+)" to "Просмотр $1",
        "Open (.+) again" to "Открыть $1 снова",
        "Reconnecting to (.+)" to "Переподключение к $1",
        "Ask (.+) for help\\?" to "Попросить помощь у $1?",
        "Allow (.+)\\?" to "Разрешить $1?",
        "Runs: (.+)" to "Запуски: $1",
        "Sign in with (.+) in your browser" to "Войти через $1 в браузере",
        "Sign in with (.+)" to "Войти через $1",
        "Connected · (\\d+) tools" to "Подключено · инструментов: $1",
        "Status: (.+)" to "Статус: $1",
        "Live · reloaded (.+)" to "Вживую · обновлено $1",
        "Interrupted: (.+)" to "Прервано: $1",
        "Subtask: (.+)" to "Подзадача: $1",
        "Plan usage limits · (.+)" to "Лимиты плана · $1",
        "(\\d+) lines" to "Строк: $1", "(\\d+) pages" to "Страниц: $1", "(\\d+) shelves?" to "Полок: $1",
        "and (\\d+) more" to "и ещё $1", "Plus (\\d+) more files in (.+)" to "Ещё файлов: $1 в $2",
        "Petted (\\d+) times? · best rally (\\d+)" to "Погладил раз: $1 · рекорд в ралли: $2",
        "Total (.+) · mobile (.+) · Wi-Fi (.+)" to "Всего $1 · мобильные $2 · Wi-Fi $3",
        "YOU · (.+)" to "ТЫ · $1", "OPENCODE · (.+)" to "OPENCODE · $1",
        "\\s*(\\d+)s · stop to interrupt" to "$1 с · останови, чтобы прервать",
        "(\\d+) of (\\d+) sites" to "$1 из $2 сайтов",
        "Downloading… (\\d+)%  ·  (\\d+) MB" to "Скачиваю… $1% · $2 МБ",
        "Downloading… (\\d+)%" to "Скачиваю… $1%",
        "This PDF can't be opened: (.+)" to "Не удалось открыть этот PDF: $1",
        "Add a fact to (.+)" to "Добавить факт в $1",
        "Profile: (.+)" to "Профиль: $1", "Voice (\\d+)" to "Голос $1",
        "(\\d+) models" to "Моделей: $1", "(\\d+) sessions?" to "Сессий: $1",
        "Reading (.+)" to "Читаю $1", "Editing (.+)" to "Изменяю $1", "Using (.+)" to "Использую $1",
        "Request failed \\((\\d+)\\): (.+)" to "Запрос не удался ($1): $2", "Error: (.+)" to "Ошибка: $1",
        "free · asks first" to "бесплатно · сначала спрашивает", "free · helps without asking" to "бесплатно · помогает без вопросов",
        "paid: (\\S+) in, (\\S+) out per 1M tokens" to "платно: $1 вход, $2 выход за 1M токенов",
        "OpenCode is thinking…" to "OpenCode думает…", "OpenCode is reading files…" to "OpenCode читает файлы…",
        "OpenCode is typing…" to "OpenCode печатает…", "OpenCode is editing code…" to "OpenCode правит код…",
        "OpenCode is running a command…" to "OpenCode выполняет команду…", "OpenCode is searching…" to "OpenCode ищет…",
        "OpenCode is browsing the web…" to "OpenCode смотрит веб…", "OpenCode is planning…" to "OpenCode планирует…",
        "OpenCode is waiting for the provider…" to "OpenCode ждёт провайдера…", "OpenCode is working…" to "OpenCode работает…",
        "≈ (\\S+) · (\\S+) of 5h" to "≈ $1 · $2 из 5 ч",
        "Running · OpenCode (.+)" to "Работает · OpenCode $1",
        "Downloading OpenCode (\\S+)" to "Скачиваю OpenCode $1",
        "GitHub said (\\d+)" to "GitHub ответил $1",
        "Could not start proot: (.+)" to "Не удалось запустить proot: $1",
        "Could not install git and gh:(?s)(.*)" to "Не удалось установить git и gh:$1",
        "(\\d+) models · pay as you go" to "Моделей: $1 · оплата по мере использования",
        "(\\d+) models · with the Go plan" to "Моделей: $1 · с планом Go",
    ).map { (a, b) -> Regex("^$a$") to b }

    private val otherPatterns = java.util.concurrent.ConcurrentHashMap<String, List<Pair<Regex, String>>>()
    private fun patterns(c: String): List<Pair<Regex, String>> =
        (if (c == "ru") ruPatterns else emptyList()) + otherPatterns.getOrPut(c) { lines("$c.patterns.tsv").mapNotNull { l -> split(l)?.let { (a, b) -> runCatching { Regex("^$a$") to nl(b) }.getOrNull() } } }

    private val cache = object : LinkedHashMap<String, String>(256, 0.75f, true) {
        override fun removeEldestEntry(e: MutableMap.MutableEntry<String, String>) = size > 3000
    }

    /** [s] in the chosen language. */
    fun t(s: String): String {
        val c = code
        if (c == "en" || s.length < 2) return s
        dict(c)[s]?.let { return it }
        // "Read " and " · asks first" are glued to other text: the key is the words without the spaces around them
        val core = s.trim()
        if (core.length != s.length && core.length >= 2) dict(c)[core]?.let { return s.substring(0, s.indexOf(core)) + it + s.substring(s.indexOf(core) + core.length) }
        val key = c + "\u0000" + s
        synchronized(cache) { cache[key]?.let { return it } }
        val out = patterns(c).firstNotNullOfOrNull { (re, to) -> re.find(s)?.let { m -> re.replace(s, to).takeIf { m.value.isNotEmpty() } } } ?: s
        synchronized(cache) { cache[key] = out }
        return out
    }
}
