package ai.graine.demo

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * THE SCREENS' SOURCE AND THE PAGE GUIDE'S MARKS: a screen can't be drawn in a unit test, so this reads the files. Every
 * mark is made in ui/GuideMarks.kt and nowhere else, is on a screen, and is run by GuideMarksTest.
 */
class GuideSourceTest {
    private val main = File("src/commonMain/kotlin/ai/graine/demo")
    private val marks = File(main, "ui/GuideMarks.kt").readText()
    private val screens = main.walkTopDown().filter { it.extension == "kt" && it.name != "GuideMarks.kt" }.associate { it.name to it.readText() }
    private val test = File("src/commonTest/kotlin/ai/graine/demo/GuideMarksTest.kt").readText()

    /** The marks each object of GuideMarks.kt makes: its public functions, but for the two that make none. */
    private fun made(holder: String): List<String> =
        Regex("""(?m)^    fun (\w+)\(""").findAll(marks.substringAfter("\nobject $holder {").substringBefore("\n}\n")).map { it.groupValues[1] }.filter { it !in setOf("mayDo", "itemRoute") }.toList()

    @Test
    fun onlyOneFileMarksAnything() {
        assertEquals(emptyList(), screens.filterValues { "graineTarget" in it }.keys.toList(), "a mark goes in ui/GuideMarks.kt, and a screen puts it on with Modifier.guide")
    }

    @Test
    fun everyMarkIsOnAScreenAndTested() {
        for (holder in listOf("GuideMarks", "JourneyMarks")) {
            val made = made(holder)
            assertTrue(made.size > 20, "$holder: $made")
            for (name in made) {
                val used = Regex("""\b$holder\.$name(\(| \{)""")
                assertTrue(screens.values.any { used.containsMatchIn(it) }, "$holder.$name is on no screen")
                assertTrue(used.containsMatchIn(test), "GuideMarksTest runs no $holder.$name")
            }
        }
    }

    @Test
    fun whatThePersonKeepsToThemselvesIsPrivateOnItsScreen() {
        val private = mapOf(
            "DemoApp.kt" to listOf("OwnChatScreen(model, agent)", "PastSessionsScreen(model, agent)", "OwnTalkPanel("),
            "ProfileScreen.kt" to listOf("Section(\"Signed in as\")", "VariablesSection(model, agent) }", "Section(\"This device\")"),
            "MemoryScreen.kt" to listOf("Text(memory.text)"),
            "CallLogScreen.kt" to listOf("entry.callId"),
            "JourneyChat.kt" to listOf("Bubble(row.turn"),
            "LifeScreens.kt" to listOf("a.userId", "JourneySecurity(journey) }"),
        )
        for ((file, areas) in private) for (area in areas) {
            val before = screens.getValue(file).substringBefore(area)
            assertTrue(before.length < screens.getValue(file).length, "$file has no $area any more")
            // The nearest thing it stands in, looking back: the SDK's private block, opened and not yet closed.
            val open = before.substringAfterLast("GraineGuidePrivate {", "")
            assertTrue(open.isNotEmpty() && open.count { it == '{' } >= open.count { it == '}' }, "$file: $area isn't in a GraineGuidePrivate")
        }
    }
}
