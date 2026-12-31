import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.fail

/**
 * Decided by Nils on 31.12.2026: sizes and spacings use only 1, 2, 3, 5, 8, 13 and 21 dp, plus 34 and
 * 55 for large areas (touch targets, avatars, the space above the navigation bar). Font sizes (`sp`)
 * are exempt. This guard fails on any other `dp` number, and on Material's own buttons, whose built-in
 * paddings are off the grid.
 */
class FibonacciGridTest {
    private val root = File("../../app/shared/src/commonMain/kotlin")
    private val grid = setOf("0", "1", "2", "3", "5", "8", "13", "21", "34", "55")

    /** Pictures are larger than the grid goes; the QR code has to stay easy to scan. Only in Theme.kt. */
    private val exempt = setOf("val Photo = 144.dp", "val PhotoLarge = 233.dp", "val QrCode = 280.dp")

    private val number = Regex("""(?<![\w.])(\d+(?:\.\d+)?)\)?\.dp\b""")
    private val largeAsGap = Regex("""(spacedBy|RoundedCornerShape)\([^)]*\b(34|55)\.dp""")
    private val materialButton = Regex("""^import androidx\.compose\.material3\.(Text|Outlined)?Button$""")

    private fun offGrid(line: String) = number.findAll(line).map { it.groupValues[1] }.filter { it !in grid }.toList()

    private fun problems(file: File) = file.readLines().withIndex()
        .filter { (_, line) -> line.trimStart().let { !it.startsWith("//") && !it.startsWith("*") && !it.startsWith("/*") } }
        .filterNot { (_, line) -> file.name == "Theme.kt" && line.trim() in exempt }
        .filter { (_, line) -> offGrid(line).isNotEmpty() || largeAsGap in line || materialButton.matches(line) }
        .map { (i, line) -> "${file.name}:${i + 1} ${line.trim()}" }

    @Test fun sizesAndSpacingsStayOnTheGrid() {
        val files = root.walk().filter { it.isFile && it.extension == "kt" }.toList()
        if (files.isEmpty()) fail("no app sources found, check the path")
        val hits = files.flatMap(::problems)
        if (hits.isNotEmpty()) fail("Only 1, 2, 3, 5, 8, 13, 21 (large areas 34, 55) dp:\n" + hits.joinToString("\n"))
    }

    @Test fun findsNumbersOffTheGrid() {
        assertEquals(listOf("12", "1.5", "10"), offGrid("a(12.dp, 1.5.dp, 13.dp).offset(y = (-10).dp).size(20.sp)"))
    }
}
