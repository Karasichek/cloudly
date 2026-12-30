package io.github.karasichek.sprout

import java.io.File
import java.nio.file.Files

internal fun <T> withTempDir(prefix: String, block: (File) -> T): T {
    val dir = Files.createTempDirectory(prefix).toFile()
    try {
        return block(dir)
    } finally {
        dir.deleteRecursively()
    }
}
