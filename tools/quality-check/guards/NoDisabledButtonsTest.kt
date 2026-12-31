import java.io.File
import kotlin.test.Test
import kotlin.test.fail

/**
 * Decided by Nils on 31.12.2026: "Funktion und Button nur dort wo man sie braucht und nutzen kann,
 * ansonsten weg damit." A greyed-out button shows something that cannot be used, so the UI code has
 * no `enabled = …` at all: the button is left out with an `if` until it can do something.
 */
class NoDisabledButtonsTest {
    private val code = File("../../app/shared/src/commonMain/kotlin/io/github/respawnedguy/familyapp")

    @Test fun uiCodeHasNoDisabledButtons() {
        val files = (code.walk() + File("../../app/androidApp/src/main/kotlin").walk())
            .filter { it.isFile && it.extension == "kt" && "androidx.compose" in it.readText() }.toList()
        if (files.isEmpty()) fail("no UI sources found, check the paths")
        val hits = files.flatMap { file ->
            file.readLines().withIndex()
                .filter { (_, line) -> !line.trimStart().startsWith("//") && !line.trimStart().startsWith("*") }
                .filter { (_, line) -> Regex("""\benabled\s*=(?!=)""").containsMatchIn(line) }
                .map { (i, _) -> "${file.name}:${i + 1}" }
        }
        if (hits.isNotEmpty()) fail("Leave a button out while it cannot be used instead of disabling it: $hits")
    }
}
