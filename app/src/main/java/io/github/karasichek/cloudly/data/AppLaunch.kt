package io.github.karasichek.cloudly.data

/** The parts of the app tools that do not need Android, so the JVM tests can check them. */
object AppLaunch {
    class App(val label: String, val pkg: String)

    /** ".Settings" → "org.example.Settings"; a full class name stays as it is. */
    fun className(pkg: String, activity: String) = if (activity.startsWith(".")) pkg + activity else activity

    /** A blank query matches everything; otherwise the name or the package has to contain it. */
    fun matches(label: String, pkg: String, query: String): Boolean {
        val q = query.trim().lowercase()
        return q.isEmpty() || label.lowercase().contains(q) || pkg.lowercase().contains(q)
    }

    /** One line per app for the list tool. */
    fun listing(apps: List<App>) = apps.joinToString("\n") { "${it.label} — ${it.pkg}" }
}
