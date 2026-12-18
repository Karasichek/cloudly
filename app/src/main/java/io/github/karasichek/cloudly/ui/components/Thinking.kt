package io.github.karasichek.cloudly.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** What the agent is doing: the indicator's look and label depend on it. */
enum class Work(val label: String) {
    Think("Thinking"),
    Read("Reading files"),
    Write("Writing"),
    Edit("Editing code"),
    Run("Running a command"),
    Search("Searching"),
    Web("Browsing the web"),
    Plan("Planning"),
    Wait("Waiting for the provider"),
    Other("Working"),
}

@Composable
fun ThinkingIndicator(work: Work, modifier: Modifier = Modifier) {
    CloudThinking(work, modifier)
}
