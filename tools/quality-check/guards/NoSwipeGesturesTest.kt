import java.io.File
import kotlin.test.Test
import kotlin.test.fail

/**
 * Decided by Nils on 28.11.2026 (design D5): the app has no swipe gestures, everything goes through
 * buttons with undo. This guard fails as soon as app code uses a Compose swipe or drag API again,
 * so a gesture cannot sneak back in through a library default (pager, dismissible sheet, swipe box).
 *
 * Scrolling lists stays allowed; it is not a gesture that triggers an action.
 */
class NoSwipeGesturesTest {
    private val roots = listOf(
        File("../../app/shared/src/commonMain/kotlin"),
        File("../../app/shared/src/androidMain/kotlin"),
        File("../../app/shared/src/iosMain/kotlin"),
        File("../../app/shared/src/jvmMain/kotlin"),
        File("../../app/androidApp/src/main/kotlin"),
    )

    /** APIs that turn a swipe or drag into an action, or that switch pages and close sheets by swiping. */
    private val forbidden = listOf(
        "SwipeToDismiss", "SwipeToDismissBox", "rememberSwipeToDismissBoxState", "swipeable", "anchoredDraggable",
        "draggable", "rememberDraggableState", "detectHorizontalDragGestures", "detectVerticalDragGestures",
        "detectDragGestures", "detectDragGesturesAfterLongPress", "HorizontalPager", "VerticalPager",
        "rememberPagerState", "ModalBottomSheet", "BottomSheetScaffold", "PullToRefreshBox", "pullToRefresh",
    ).map { Regex("""\b$it\b""") }

    @Test fun appCodeHasNoSwipeGestures() {
        val files = roots.filter { it.isDirectory }.flatMap { root -> root.walk().filter { it.isFile && it.extension == "kt" } }
        if (files.isEmpty()) fail("no app sources found, check the paths")
        val hits = files.flatMap { file ->
            file.readLines().withIndex()
                .filter { (_, line) -> !line.trimStart().startsWith("//") && !line.trimStart().startsWith("*") }
                .flatMap { (i, line) -> forbidden.filter { it.containsMatchIn(line) }.map { "${file.name}:${i + 1} ${it.pattern}" } }
        }
        if (hits.isNotEmpty()) fail("Swipe gestures are not allowed (D5, 28.11.2026), use a button: $hits")
    }
}
