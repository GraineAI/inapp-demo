package ai.graine.demo

import ai.graine.demo.domain.AppConfig
import ai.graine.demo.domain.DemoAgent
import ai.graine.demo.domain.DemoScreen
import ai.graine.demo.domain.UseCasePack
import ai.graine.demo.domain.UseCasePacks
import ai.graine.demo.graine.CallEvent
import ai.graine.demo.ui.AppModel
import ai.graine.demo.ui.DemoTab
import ai.graine.demo.ui.GuideMark
import ai.graine.demo.ui.GuideMarks
import ai.graine.inapp.GraineAvatarState
import ai.graine.inapp.GraineMemory
import ai.graine.inapp.GraineScheduledCall
import android.app.Activity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * THE PAGE GUIDE'S MARKS (ui/GuideMarks.kt), screen by screen, for every pack the app ships and every person in it: each
 * has a name of its own, what the agent does with one is what the app's own control does, and what only the person does
 * stays theirs. Then the app's side of the guide: its router, its say, and the chat that moves aside.
 */
class GuideTest {
    private val dir = File(System.getProperty("demo.usecases") ?: "../../usecases")
    private val packs = UseCasePacks.load { id -> File(dir, "$id.json").takeIf { it.exists() }?.readText() }

    // ── the app, signed in ──

    private class Tour(val model: AppModel, val fake: FakeGraineClient)

    private fun tour(pack: UseCasePack, user: UseCasePack.User = pack.users[0]): Tour {
        val fake = FakeGraineClient().apply {
            agents = listOf(DemoAgent.MAIN, DemoAgent.HELP)
            memoriesResult = listOf(GraineMemory("m1", "Allergic to peanuts, lives on Hill Road")) to null
            listResults[DemoAgent.MAIN] = listOf(GraineScheduledCall("c1", TestClock.date(18))) to null
            listResults[DemoAgent.HELP] = listOf(GraineScheduledCall("c2", TestClock.date(11, day = 15))) to null
        }
        val store = MemoryStore().apply { putString(UseCasePacks.CHOICE_KEY, pack.id) }
        val model = AppModel(fake, AppConfig.of(null, "pk_test_x"), packs, store) { TestClock.at(12) }
        model.activity = Activity()
        model.signIn(user, memory = true)
        model.refreshMemories()
        return Tour(model, fake)
    }

    /** One screen: how the person gets there, and what is marked on it besides the tabs. */
    private class Screen(val name: String, val open: (AppModel) -> Unit, val marks: (AppModel) -> List<GuideMark>)

    private fun home(m: AppModel): List<GuideMark> {
        val agent = m.nameOf(DemoAgent.MAIN)
        return listOf(
            GuideMarks.profile(m), GuideMarks.memoryChip(m), GuideMarks.talk(agent), GuideMarks.chat(agent), GuideMarks.call(agent),
            GuideMarks.face(m), GuideMarks.nextCall(m), GuideMarks.book(m, DemoAgent.MAIN),
        ) + m.pack!!.home.cards.map { GuideMarks.homeCard(m, it) }
    }

    private fun screens(m: AppModel): List<Screen> = listOf(
        Screen("Home", { it.open(DemoScreen.HOME) }, ::home),
        Screen("Calls", { it.open(DemoScreen.CALLS) }) { app ->
            listOf(GuideMarks.book(app, DemoAgent.MAIN), GuideMarks.upcoming(app), GuideMarks.callActivity(app)) + app.upcomingCalls.map { GuideMarks.cancelCall(it) }
        },
        Screen("Cancel this call?", { it.open(DemoScreen.CALLS) }) { listOf(GuideMarks.cancelCallNow()) },
        Screen("Call activity", { it.open(DemoScreen.CALL_LOG) }) { app -> listOf(GuideMarks.back { app.closeCallLog() }, GuideMarks.clearCallActivity()) },
        Screen("Help", { it.open(DemoScreen.HELP) }) { app ->
            val desk = app.nameOf(DemoAgent.HELP)
            listOf(GuideMarks.talk(desk), GuideMarks.chat(desk), GuideMarks.call(desk), GuideMarks.book(app, DemoAgent.HELP)) +
                app.profile(DemoAgent.HELP)!!.starters.map { GuideMarks.starter(it, desk) }
        },
        Screen("Memory", { it.open(DemoScreen.MEMORY) }) { listOf(GuideMarks.memorySwitch(it), GuideMarks.erase(it)) },
        Screen("Erase everything?", { it.open(DemoScreen.MEMORY) }) { listOf(GuideMarks.eraseNow()) },
        Screen("Profile", { it.open(DemoScreen.PROFILE) }) { app ->
            listOf(
                GuideMarks.back { app.closeProfile() }, GuideMarks.memorySwitch(app), GuideMarks.remembers(app), GuideMarks.erase(app),
                GuideMarks.callActivity(app), GuideMarks.signOut(),
            )
        },
        Screen("A chat moved aside", { it.openChat(DemoAgent.MAIN); it.stepAside() }) { home(it) + GuideMarks.backToChat(it) },
    ) + m.items!!.rows.map { row ->
        Screen("${m.pack!!.items.title}: ${row.title}", { it.open(DemoScreen.ITEMS); if (it.expandedRowId != row.id) it.toggleExpanded(row) }) { app ->
            app.items!!.rows.map { GuideMarks.row(app, it) } + app.items!!.buttons(row, app.pack!!).map { GuideMarks.rowAction(app, it, row) }
        }
    }

    private fun all(screen: Screen, m: AppModel) = screen.marks(m) + DemoTab.values().map { GuideMarks.tab(m, it) }

    /** Everything a mark can do, as the action the agent asks for and what the app runs. */
    private fun handlers(mark: GuideMark): List<Pair<String, () -> Unit>> = listOfNotNull(
        mark.onTap?.let { "page_click" to it },
        mark.switch?.let { switch -> "page_select" to { switch.onToggle(!switch.isOn) } },
    )

    // ── every screen of every pack ──

    @Test fun everyNameOnAScreenIsItsOwn() {
        for (pack in packs) for (user in pack.users) {
            val m = tour(pack, user).model
            for (screen in screens(m)) {
                screen.open(m)
                val marks = all(screen, m)
                val names = marks.map { it.name.lowercase() }
                assertEquals("${pack.id}, ${user.id}, ${screen.name}: ${names.sorted()}", names.toSet().size, names.size)
                assertTrue("${pack.id}, ${screen.name}: what the SDK would cut", marks.all { it.name.isNotEmpty() && it.name.length <= 80 && (it.description?.length ?: 0) <= 160 })
                assertTrue("${pack.id}, ${screen.name}: at most 80 are sent", marks.size <= 80)
            }
        }
    }

    @Test fun aMarkDoesSomethingReadsSomethingOrIsThePersonsToTap() {
        for (pack in packs) {
            val m = tour(pack).model
            for (screen in screens(m)) {
                screen.open(m)
                for (mark in all(screen, m)) {
                    val at = "${pack.id}, ${screen.name}, ${mark.name}"
                    if (mark.personOnly) {
                        assertTrue("$at: nothing the agent could run", handlers(mark).isEmpty())
                        assertTrue("$at: and it is told so", mark.description!!.endsWith("Only the person taps it."))
                    } else {
                        assertTrue("$at: a control without its function", handlers(mark).isNotEmpty() || mark.reads != null)
                    }
                    for ((action, _) in handlers(mark)) assertTrue("$at: the app's own say lets it", GuideMarks.mayDo(action, mark.name))
                }
            }
        }
    }

    /** What can be seen of the app, and of what it asked the SDK. */
    private fun seen(t: Tour): String = with(t.model) {
        listOf(
            visibleScreen, tab, expandedRowId, memoryOn, faceOn, chatAgent, chatAside, notice,
            items!!.rows.map { items!!.statusOf(it) }, t.fake.bookingSheets.size, t.fake.memorySets,
        ).joinToString("|")
    }

    @Test fun whatTheAgentDoesWithAMarkTheAppDoes() {
        var ran = 0
        for (pack in packs) {
            val first = tour(pack).model
            for ((s, screen) in screens(first).withIndex()) {
                screen.open(first)
                for (i in all(screen, first).indices) {
                    val t = tour(pack)
                    val here = screens(t.model)[s].also { it.open(t.model) }
                    val mark = all(here, t.model)[i]
                    // The screen that is open already: there is nothing to change.
                    if (mark.route == "/" + t.model.visibleScreen.contextName(pack)) continue
                    for ((action, does) in handlers(mark)) {
                        val before = seen(t)
                        does()
                        assertNotEquals("${pack.id}, ${here.name}: $action on ${mark.name} changes nothing", before, seen(t))
                        ran++
                    }
                }
            }
        }
        assertTrue("$ran ran", ran > 150)
    }

    @Test fun aRowsWordsAndButtonAreWhatTheScreenShows() {
        val m = tour(packs.first { it.id == "banking-support" }).model
        val screen = screens(m).first { it.name == "Cards: Platinum debit card ···· 4821" }
        screen.open(m)
        val card = screen.marks(m).first { it.name == "Platinum debit card ···· 4821" }
        assertTrue(card.selected)
        assertTrue(card.reads, card.reads!!.contains("Daily limit: ₹2,00,000"))
        screen.marks(m).first { it.name == "Freeze card: Platinum debit card ···· 4821" }.onTap!!()
        assertNotNull("the same button the person sees changes the same way", screen.marks(m).firstOrNull { it.name.startsWith("Unfreeze") })
    }

    // ── what only the person does ──

    @Test fun theAppNeverLetsTheGuideEraseCancelPayOrSignOut() {
        val theirs = listOf("Erase everything Asha remembers", "Erase", "Cancel: Today, 6:00 pm", "Cancel call", "Clear", " sign out ", "Pay ₹260", "Top up", "Delete")
        for (name in theirs) {
            for (action in listOf("page_click", "page_fill", "page_select")) assertFalse("$action on $name", GuideMarks.mayDo(action, name))
            for (action in listOf("page_point", "page_highlight", "page_scroll", "page_read", "page_steps")) {
                assertTrue("$action on $name: it may always show it", GuideMarks.mayDo(action, name))
            }
        }
        assertFalse("nothing the app knows", GuideMarks.mayDo("page_click", null))
        assertTrue(GuideMarks.mayDo("page_navigate", null))
        for (fine in listOf("Clearance", "Payments", "Calls", "Mark as taken: Metformin 500 mg")) assertTrue(fine, GuideMarks.mayDo("page_click", fine))
    }

    @Test fun aConversationOrACallNeverStartsWithoutThePersonsTap() {
        for (pack in packs) {
            val t = tour(pack)
            for (screen in screens(t.model)) {
                screen.open(t.model)
                for (mark in screen.marks(t.model)) if (mark.name != "Back to the chat") handlers(mark).forEach { (_, does) -> does() }
            }
            assertTrue(pack.id, t.fake.voiceStarts.isEmpty() && t.fake.nativeCalls.isEmpty() && t.fake.chatMessages.isEmpty() && t.fake.cancelled.isEmpty())
            assertNull(t.model.chatAgent)
            assertNotNull("${pack.id}: and nobody was signed out", t.model.user)
            assertEquals(0, t.fake.forgetCount)
        }
    }

    // ── the router, the say and the chat that moves aside ──

    @Test fun theRouterOpensAScreenByItsRouteOrItsNameAndNeverTheChat() {
        val t = tour(packs[0])
        val router = t.fake.guide!!.router
        val ways = listOf(
            "/medicines" to DemoScreen.ITEMS, "Medicines" to DemoScreen.ITEMS, "calls" to DemoScreen.CALLS, "Check-in calls" to DemoScreen.CALLS,
            "/call_log" to DemoScreen.CALL_LOG, "Call activity" to DemoScreen.CALL_LOG, "/memory" to DemoScreen.MEMORY, " Profile " to DemoScreen.PROFILE,
            "/help" to DemoScreen.HELP, "/home/" to DemoScreen.HOME, "Today" to DemoScreen.HOME,
        )
        for ((to, screen) in ways) {
            assertTrue(to, router(to))
            assertEquals(to, screen, t.model.visibleScreen)
        }
        for (no in listOf("/chat", "Asha", "/sign_in", "/orders", "", "https://example.com/memory")) {
            assertFalse(no, router(no))
            assertEquals(no, DemoScreen.HOME, t.model.visibleScreen)
        }
        t.model.signOut()
        assertFalse("nobody is signed in", router("/memory"))
    }

    @Test fun theChatFoldsWhileSomethingIsShownAndIsOneTapAway() {
        val t = tour(packs[0])
        val guide = t.fake.guide!!
        guide.stepAside()
        assertNull("no chat to fold", t.model.chatAside)
        t.model.openChat(DemoAgent.HELP)
        guide.stepAside()
        assertNull(t.model.chatAgent)
        assertEquals(DemoAgent.HELP, t.model.chatAside)
        assertTrue(guide.router("/medicines"))
        assertEquals("still one tap away on the next screen", DemoAgent.HELP, t.model.chatAside)
        t.model.backToChat()
        assertEquals(DemoAgent.HELP, t.model.chatAgent)
        assertNull(t.model.chatAside)
        guide.stepAside()
        t.model.talk()
        assertNull("a Talk ends it: there is no chat to go back to", t.model.chatAside)
    }

    @Test fun nothingIsDoneUnderACallAndTheFaceMakesRoom() {
        val t = tour(packs[0])
        val mayDo = t.fake.guide!!.mayDo
        t.model.setFace(true)
        t.fake.face!!(GraineAvatarState(GraineAvatarState.Phase.LIVE))
        t.model.talk()
        assertTrue(t.model.faceOverBar)
        assertTrue(mayDo("page_read", "Next scheduled call"))
        assertTrue("reading covers nothing", t.model.faceOverBar)
        assertFalse(mayDo("page_click", "Sign out"))
        assertTrue("nor does a no", t.model.faceOverBar)
        assertTrue(mayDo("page_highlight", "Next scheduled call"))
        assertFalse("the person sees what is shown", t.model.faceOverBar)
        t.model.talk()
        assertTrue("back at the next Talk", t.model.faceOverBar)

        t.fake.onCall = true
        for (action in listOf("page_highlight", "page_click", "page_navigate")) assertFalse(action, mayDo(action, "Medicines"))
        t.fake.onCall = false
        assertTrue(mayDo("page_click", "Medicines"))
    }

    /** A chat, a switch, a new status: the SDK is told of a mark again only when what it says changed. */
    @Test fun aMarkSaysTheSameUntilItChanges() {
        val m = tour(packs[0]).model
        assertEquals(home(m).map { it.facts }, home(m).map { it.facts })
        val before = GuideMarks.face(m).facts
        m.setFace(true)
        assertNotEquals(before, GuideMarks.face(m).facts)
        m.record(CallEvent("c9", "placed", null, DemoAgent.MAIN))
        assertEquals(GuideMarks.clearCallActivity().facts, GuideMarks.clearCallActivity().facts)
    }
}
