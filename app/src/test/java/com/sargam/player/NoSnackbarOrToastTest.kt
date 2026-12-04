package com.sargam.player

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class NoSnackbarOrToastTest {

    private val forbiddenPatterns = listOf(
        "Toast.makeText",
        "showSnackbar",
        "SnackbarHost",
        "Snackbar(",
        "Toasty",
        "onShowMessage"
    )

    @Test
    fun verifyNoSnackbarsOrToastsInMainSource() {
        val projectRoot = File(System.getProperty("user.dir") ?: ".")
        val mainSourceDir = File(projectRoot, "src/main")
            .takeIf { it.exists() }
            ?: File(projectRoot, "app/src/main")

        assertTrue("Main source directory should exist at ${mainSourceDir.absolutePath}", mainSourceDir.exists())

        val violations = mutableListOf<String>()

        mainSourceDir.walkTopDown()
            .filter { it.isFile && (it.extension == "kt" || it.extension == "java") }
            .forEach { file ->
                val lines = file.readLines()
                lines.forEachIndexed { index, line ->
                    // Exclude comments that may explain removal
                    val trimmed = line.trim()
                    if (!trimmed.startsWith("//") && !trimmed.startsWith("/*") && !trimmed.startsWith("*")) {
                        forbiddenPatterns.forEach { pattern ->
                            if (line.contains(pattern)) {
                                violations.add("${file.relativeTo(mainSourceDir).path}:${index + 1}: contains '$pattern' -> $trimmed")
                            }
                        }
                    }
                }
            }

        assertTrue(
            "Found ${violations.size} forbidden snackbar/toast references in app/src/main:\n" +
                violations.joinToString("\n"),
            violations.isEmpty()
        )
    }
}
