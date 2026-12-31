package ai.graine.demo

import ai.graine.demo.domain.AppConfig
import ai.graine.demo.domain.DemoActionResult
import ai.graine.demo.domain.DemoAgent
import ai.graine.demo.domain.DemoScreen
import ai.graine.demo.domain.OwnText
import ai.graine.demo.domain.Preferences
import ai.graine.demo.domain.Storefront
import ai.graine.demo.domain.UseCasePack
import ai.graine.demo.domain.UseCasePacks
import ai.graine.demo.journey.ItemRef
import ai.graine.demo.journey.JourneyModel
import ai.graine.demo.journey.JourneyRoute
import ai.graine.demo.journey.JourneyStats
import ai.graine.demo.journey.JourneyText
import ai.graine.demo.journey.Weekday
import ai.graine.demo.ui.AppModel
import ai.graine.demo.ui.DemoTab
import ai.graine.demo.ui.GuideMark
import ai.graine.demo.ui.GuideMarks
import ai.graine.demo.ui.JourneyMarks
import ai.graine.inapp.kmp.GraineCallStatus
import ai.graine.inapp.kmp.GraineMemory
import ai.graine.inapp.kmp.GraineScheduledCall
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * THE PAGE GUIDE'S MARKS (ui/GuideMarks.kt), screen by screen, for every pack the app ships and every person in it: each
 * has a name of its own, what the agent does with one is what the app's own control does, and what only the person does
 * stays theirs. GuideSourceTest, beside the Android unit tests, checks that no screen's mark is missing here.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class GuideMarksTest {
    private val config = AppConfig.of("https://www.graine.ai", "pk_test_demo", "pk_test_help")
    private val packs = UseCasePacks.load()
    private val today = LocalDate(2026, 10, 14)

    // ── the app, signed in ──────────────────────────────────────────────────

    private class Tour(val model: AppModel, val client: FakeGraineClient)

    private fun TestScope.tour(packId: String, userId: String? = null, store: MemoryStore = MemoryStore()): Tour {
        val client = FakeGraineClient().apply {
            agents = listOf(DemoAgent.MAIN, DemoAgent.HELP)
            memoriesResult = Result.success(listOf(GraineMemory("m1", "Allergic to peanuts, lives on Hill Road")))
            listResults[DemoAgent.MAIN] = Result.success(listOf(GraineScheduledCall("c1", TestClock.instant(18), GraineCallStatus.Scheduled)))
            listResults[DemoAgent.HELP] = Result.success(listOf(GraineScheduledCall("c2", TestClock.instant(11, day = 15), GraineCallStatus.Scheduled)))
            slots = { day -> if (day == today) listOf(TestClock.instant(16), TestClock.instant(16, 5), TestClock.instant(17)) else listOf(TestClock.instant(9, day = 15)) }
        }
        store.putString(UseCasePacks.CHOICE_KEY, packId)
        val model = AppModel(
            client, config, packs, store,
            scope = this as CoroutineScope, now = { TestClock.at(12) }, zone = TestClock.zone, collectors = backgroundScope,
        )
        val pack = assertNotNull(model.pack)
        model.signIn(pack.users.first { userId == null || it.id == userId }, memory = true)
        model.refreshMemories()
        advanceUntilIdle()
        return Tour(model, client)
    }

    // ── its screens, mark by mark ───────────────────────────────────────────

    /** One screen: how the person gets there, and what is marked on it besides the tabs. */
    private class Screen(val name: String, val open: (AppModel) -> Unit, val tabs: Boolean = true, val marks: (AppModel) -> List<GuideMark?>)

    private fun Screen.all(m: AppModel): List<GuideMark> =
        (marks(m) + if (tabs) DemoTab.entries.map { GuideMarks.tab(m, it) } else emptyList()).filterNotNull()

    private fun view(m: AppModel): Storefront.View? = Storefront.view(m.pack!!, m.items!!)

    private fun home(m: AppModel): List<GuideMark?> {
        val pack = m.pack!!
        val agent = m.nameOf(DemoAgent.MAIN)
        val everywhere = listOf(
            GuideMarks.profile(m), GuideMarks.memoryChip(m), GuideMarks.face(m), GuideMarks.book(m, DemoAgent.MAIN),
            GuideMarks.design(m, own = false), GuideMarks.design(m, own = true), GuideMarks.publicState(m),
        )
        val view = view(m) ?: return everywhere + listOf(GuideMarks.talk(agent), GuideMarks.chat(agent), GuideMarks.call(agent), GuideMarks.nextCall(m, "Next scheduled call")) +
            pack.home.cards.map { GuideMarks.homeCard(m, it) }
        val store = pack.store!!
        return everywhere + listOf(
            GuideMarks.wallet(m, view), GuideMarks.talk(agent, "Talk to $agent"), GuideMarks.chat(agent, "Ask $agent"), GuideMarks.call(agent, "Call $agent"),
            GuideMarks.week(Storefront.week(today, view)), GuideMarks.basket(store, view), GuideMarks.edit(m),
            GuideMarks.categories(store, Storefront.categoriesWithAddOns(pack, view), null) {},
            store.banner?.let { GuideMarks.banner(m, it) }, GuideMarks.nextCall(m, pack.call.title), GuideMarks.seeCalls(m),
        ) + view.addOns.map { GuideMarks.addOn(m, pack, it) }
    }

    /** The list screen with [open]'s details showing: the storefront's cards, or the generic rows. */
    private fun items(m: AppModel, open: UseCasePack.Row): List<GuideMark?> {
        val pack = m.pack!!
        val state = m.items!!
        val view = view(m) ?: return state.rows.map { GuideMarks.row(m, it, it.id == open.id) } + state.buttons(open, pack).map { GuideMarks.rowAction(m, it, open) }
        val cards = view.subscriptions.map { it to Storefront.subscriptionButtons(it, pack) } +
            view.addOns.map { it to listOfNotNull(Storefront.addOnButton(it, pack)) } +
            view.deliveries.map { it to listOfNotNull(Storefront.deliveryButton(it, pack)) }
        return listOf(GuideMarks.wallet(m, view), view.wallet?.let { GuideMarks.balance(it) }) + pack.store!!.topUps.map { GuideMarks.topUp(it) } +
            cards.flatMap { (line, buttons) -> listOf(GuideMarks.row(m, line.row, line.row.id == open.id)) + buttons.map { GuideMarks.rowAction(m, it, line.row) } }
    }

    private fun screens(m: AppModel): List<Screen> = listOf(
        Screen("Home", { it.open(DemoScreen.HOME) }) { home(it) },
        Screen("Calls", { it.open(DemoScreen.CALLS) }) { app ->
            listOf(GuideMarks.book(app, DemoAgent.MAIN), GuideMarks.upcoming(app), GuideMarks.callActivity(app)) + app.upcomingCalls.map { GuideMarks.cancelCall(it) }
        },
        Screen("Call activity", { it.open(DemoScreen.CALL_LOG) }) { app -> listOf(GuideMarks.back { app.closeCallLog() }, GuideMarks.clearCallActivity()) },
        Screen("Help", { it.open(DemoScreen.HELP) }) { app ->
            val desk = app.nameOf(DemoAgent.HELP)
            listOf(GuideMarks.talk(desk), GuideMarks.chat(desk), GuideMarks.call(desk), GuideMarks.book(app, DemoAgent.HELP)) +
                app.profile(DemoAgent.HELP)!!.starters.map { GuideMarks.starter(it, desk) }
        },
        Screen("Memory", { it.open(DemoScreen.MEMORY) }) { app -> listOf(GuideMarks.memorySwitch(app), GuideMarks.erase(app)) },
        Screen("Profile", { it.open(DemoScreen.PROFILE) }) { app ->
            listOf(
                GuideMarks.back { app.closeProfile() }, GuideMarks.memorySwitch(app), GuideMarks.remembers(app), GuideMarks.erase(app), GuideMarks.callActivity(app),
                GuideMarks.bestTime("Any time") {}, GuideMarks.callMe(app, "") {}, GuideMarks.savePreferences(saved = false) { app.savePreferences(Preferences("Evenings", "Riya")) },
                GuideMarks.signOut(),
            )
        },
        Screen("Booking, drawn by the app", { it.chooseOwnDesign(true); it.book() }, tabs = false) { app ->
            val booking = app.ownBooking!!
            val hours = OwnText.byHour(booking.slots, TestClock.zone)
            listOf(
                GuideMarks.back { app.closeOwnBooking() }, GuideMarks.bookingDay(app, booking, today), GuideMarks.bookingHour(hours.map { it.first }, hours.first().first) {},
                GuideMarks.bookingTime(app, hours.first().second, booking.slot, TestClock.zone), GuideMarks.bookingReason(app, booking), GuideMarks.bookNow(app, booking, "Pick a time"),
            ) + app.upcomingCalls.filter { it.agent == booking.agent }.map { GuideMarks.cancelCall(it) }
        },
        Screen("A chat moved aside", { it.openChat(DemoAgent.MAIN); it.stepAside() }) { app -> home(app) + GuideMarks.backToChat(app) },
        // The questions the app asks, each over its screen: the SDK leaves out what is under a dialog.
        Screen("Erase?", { it.open(DemoScreen.MEMORY) }, tabs = false) { app -> listOf(GuideMarks.eraseNow(), GuideMarks.keepMemory { app.notice = "kept" }) },
        Screen("Cancel this call?", { it.open(DemoScreen.CALLS) }, tabs = false) { app -> listOf(GuideMarks.cancelCallNow(), GuideMarks.keepCall { app.notice = "kept" }) },
    ) + m.items!!.rows.map { row -> Screen("${m.pack!!.items.title}: ${row.title}", { app -> app.openItem(app.items!!.rows.first { it.id == row.id }) }) { items(it, row) } }

    /** Everything a mark can do, as (the action the agent asks for, what the app runs). */
    private fun GuideMark.handlers(): List<Pair<String, () -> Unit>> = listOfNotNull(
        onTap?.let { "page_click" to it },
        field?.let { "page_fill" to { it.onText("Evening delivery") } },
        switch?.let { "page_select" to { it.onToggle(!it.isOn) } },
        choice?.let { c -> "page_select" to { c.onChoose(c.options.first { it != c.chosen }) } },
    )

    private fun key(name: String) = name.split(Regex("\\s+")).filter { it.isNotEmpty() }.joinToString(" ").lowercase()

    // ── every screen of every pack ──────────────────────────────────────────

    @Test
    fun everyNameOnAScreenIsItsOwn() = runTest {
        for (pack in packs) for (user in pack.users) {
            val names = screens(tour(pack.id, user.id).model).map { it.name }
            for (name in names) {
                val m = tour(pack.id, user.id).model
                val screen = screens(m).first { it.name == name }
                screen.open(m)
                advanceUntilIdle()
                val marks = screen.all(m)
                val twice = marks.groupBy { key(it.name) }.filterValues { it.size > 1 }.keys
                assertEquals(emptySet(), twice, "${pack.id}, ${user.id}, $name")
                assertTrue(marks.none { it.name.isBlank() || it.name.length > 80 || (it.description?.length ?: 0) > 160 }, "${pack.id}, $name: what the SDK would cut")
                assertTrue(marks.size <= 80, "${pack.id}, $name: at most 80 are sent")
            }
        }
    }

    @Test
    fun aMarkEitherDoesSomethingReadsSomethingOrIsThePersonsToTap() = runTest {
        for (pack in packs) for (user in pack.users) {
            val m = tour(pack.id, user.id).model
            for (screen in screens(m)) {
                screen.open(m)
                advanceUntilIdle()
                for (mark in screen.all(m)) {
                    val where = "${pack.id}, ${screen.name}, ${mark.name}"
                    if (mark.personOnly) {
                        assertTrue(mark.handlers().isEmpty(), "$where: nothing the agent could run")
                        assertTrue(mark.description!!.endsWith("Only the person taps it."), "$where: and it is told so")
                    } else {
                        assertTrue(mark.handlers().isNotEmpty() || mark.reads != null, "$where: a control without its function")
                    }
                    for ((action, _) in mark.handlers()) assertTrue(GuideMarks.mayDo(action, mark.name), "$where: the app's own say lets it")
                }
            }
        }
    }

    /** What can be seen of the app and of what it asked the SDK. */
    private fun Tour.seen(): String = with(model) {
        listOf(
            visibleScreen, tab, profileOpen, callLogOpen, expandedRowId, items?.let { s -> s.rows.map { s.statusOf(it) } }, memoryOn, faceOn, publicStateOpen, chatAgent, chatAside,
            ownDesign, ownBooking, preferences, notice, client.bookings.size, client.scheduled.size, client.memorySets.size,
        ).joinToString("|")
    }

    /** The route of what is showing: a screen, or one item of the list. */
    private fun Tour.route(): String = with(model) {
        "/" + visibleScreen.contextName(pack) + (expandedRowId?.takeIf { visibleScreen == DemoScreen.ITEMS }?.let { "/$it" } ?: "")
    }

    @Test
    fun whatTheAgentDoesWithAMarkTheAppDoes() = runTest {
        // Marks whose state is the screen's own: these are given what the screen gives them, and run in the tests below.
        val local = setOf("best time to call", "what should asha call you?", "what should kabir call you?", "what should tara call you?", "hour", "add to tomorrow")
        var run = 0
        for (pack in packs) {
            val count = screens(tour(pack.id).model).size
            for (s in 0 until count) {
                val size = tour(pack.id).model.let { m -> screens(m)[s].also { it.open(m); advanceUntilIdle() }.all(m).size }
                for (i in 0 until size) {
                    val t = tour(pack.id)
                    val screen = screens(t.model)[s]
                    screen.open(t.model)
                    advanceUntilIdle()
                    val mark = screen.all(t.model)[i]
                    // Its own tab or screen already, or off just now: there is nothing to change.
                    if (mark.selected && mark.role != null || !mark.enabled || mark.route == t.route() || key(mark.name) in local) continue
                    for ((action, does) in mark.handlers()) {
                        val before = t.seen()
                        does()
                        advanceUntilIdle()
                        assertNotEquals(before, t.seen(), "${pack.id}, ${screen.name}: $action on ${mark.name} changes nothing")
                        run++
                    }
                }
            }
        }
        assertTrue(run > 200, "only $run ran")
    }

    // ── what each pack's agent can do for someone ───────────────────────────

    private fun Tour.mark(screen: String, name: String): GuideMark =
        screens(model).first { it.name == screen }.also { it.open(model) }.all(model).let { all -> all.firstOrNull { it.name == name } ?: error("no “$name” on $screen: ${all.map { it.name }}") }

    @Test
    fun theStoresGuideShowsTheWalletAndChangesTheBasketThroughTheAppsOwnButtons() = runTest {
        val t = tour("retail-shopping", "SHP-20031")
        val m = t.model
        assertEquals("₹240", t.mark("Home", "Wallet").reads, "the balance can be read out")
        assertEquals("Thu 15: the next delivery", t.mark("Home", "This week's deliveries").reads)
        assertEquals("Total ₹163. Cow milk, 1 L ₹68, Fresh curd, 400 g ₹45, Brown bread ₹50", t.mark("Home", "Tomorrow, before 7 am").reads)
        assertEquals("₹240 · About 3 days left · Covers: About 3 days of deliveries · Last top-up: ₹500, last week", t.mark("Deliveries: Wallet", "Balance").reads)

        t.mark("Home", "Wallet").onTap!!()
        assertEquals(DemoTab.ITEMS, m.tab)
        assertEquals("wallet-ananya", m.expandedRowId, "the wallet's own chip does the same")

        t.mark("Home", "Add Fresh paneer, 200 g").onTap!!()
        assertEquals("In tomorrow's basket", statusOf(m, "Fresh paneer, 200 g"))
        assertEquals("Total ₹253. Cow milk, 1 L ₹68, Fresh curd, 400 g ₹45, Brown bread ₹50, Fresh paneer, 200 g ₹90", t.mark("Home", "Tomorrow, before 7 am").reads)
        t.mark("Home", "Remove Fresh paneer, 200 g").onTap!!()
        assertNotNull(t.mark("Home", "Add Fresh paneer, 200 g").onTap, "and back again")

        // The same status the agent's own action sets.
        t.mark("Deliveries: Fresh curd, 400 g", "Pause: Fresh curd, 400 g").onTap!!()
        val byTheGuide = statusOf(m, "Fresh curd, 400 g")
        val other = tour("retail-shopping", "SHP-20031")
        assertEquals(DemoActionResult.Status.OK, other.client.run("pause_subscription", mapOf("item" to "Fresh curd, 400 g"))?.status)
        assertEquals(statusOf(other.model, "Fresh curd, 400 g"), byTheGuide)
        assertNotNull(t.mark("Deliveries: Fresh curd, 400 g", "Resume: Fresh curd, 400 g").onTap)
        assertTrue(t.mark("Deliveries: Fresh curd, 400 g", "+ ₹200").personOnly, "money is added by the person")
    }

    private fun statusOf(m: AppModel, title: String): String = m.items!!.let { s -> s.statusOf(s.rows.first { it.title == title })!! }

    @Test
    fun theBanksGuideFreezesACardAndTheCareCoachsMarksAMedicineTaken() = runTest {
        val bank = tour("banking-support", "CUST-10041")
        val card = "Platinum debit card ···· 4821"
        assertEquals("Savings account · Active · Daily limit: ₹2,00,000 · Last used: Today, 1:12 pm · Grocery", bank.mark("Cards: $card", card).reads, "what the card shows can be read out")
        bank.mark("Cards: $card", "Freeze card: $card").onTap!!()
        assertNotNull(bank.mark("Cards: $card", "Unfreeze: $card").onTap)

        val care = tour("health-coach", "MRN-000981")
        care.mark("Medicines: Metformin 500 mg", "Mark as taken: Metformin 500 mg").onTap!!()
        assertEquals("Taken today", statusOf(care.model, "Metformin 500 mg"))
    }

    @Test
    fun theSwitchesAndBookingAreTheAppsOwn() = runTest {
        for (pack in packs) {
            val t = tour(pack.id)
            t.mark("Home", "Show the agent's face").switch!!.onToggle(true)
            assertTrue(t.model.faceOn)
            t.mark("Memory", "Let ${pack.agentName} remember our conversations").switch!!.onToggle(false)
            assertEquals(listOf(false), t.client.memorySets)
            t.mark("Home", pack.call.bookLabel).onTap!!()
            t.mark("Help", pack.bookLabel(DemoAgent.HELP)).onTap!!()
            advanceUntilIdle()
            assertEquals(1, t.client.bookings.size, "one sheet at a time: the second tap opens no other")
            assertFalse(t.model.bookingOpen)
            assertTrue(t.client.voiceStarts.isEmpty() && t.client.nativeCalls.isEmpty() && t.client.chatMessages.isEmpty())
        }
    }

    // ── what only the person does ───────────────────────────────────────────

    private val shows = listOf("page_point", "page_highlight", "page_scroll", "page_read", "page_navigate", "page_steps")
    private val changes = listOf("page_click", "page_fill", "page_select")

    @Test
    fun theAppNeverLetsTheGuideEraseCancelPaySendOrSignOut() {
        val theirs = listOf(
            GuideMarks.eraseNow(), GuideMarks.cancelCallNow(), GuideMarks.clearCallActivity(), GuideMarks.topUp("₹500"), GuideMarks.signOut(),
            JourneyMarks.logOut(), JourneyMarks.deleteAccount(), JourneyMarks.deleteNow(), JourneyMarks.keepAccount(), JourneyMarks.download(), JourneyMarks.shareNow(),
        ).map { it.name } + listOf("Erase everything Tara remembers", "Cancel: Today, 6:00 pm", "ERASE", " sign out ", "Pay ₹260", "Top up", "Delete")
        for (name in theirs) {
            for (action in changes) assertFalse(GuideMarks.mayDo(action, name), "$action on $name")
            for (action in shows) assertTrue(GuideMarks.mayDo(action, name), "$action on $name: it may always show it")
        }
        for (action in changes) assertFalse(GuideMarks.mayDo(action, null), "$action on nothing the app knows")
        assertTrue(GuideMarks.mayDo("page_navigate", null))
        for (fine in listOf("Share my plan", "Remove Brown bread", "Clearance", "Payments", "Calls")) assertTrue(GuideMarks.mayDo("page_click", fine), fine)
    }

    @Test
    fun aConversationOrACallNeverStartsWithoutThePersonsTap() = runTest {
        for (pack in packs) {
            val m = tour(pack.id).model
            val starts = (home(m) + screens(m).first { it.name == "Help" }.marks(m)).filterNotNull()
                .filter { it.name in listOf("Talk", "Chat", "Call") || Regex("^(Ask|Talk to|Call) ").containsMatchIn(it.name) }
            assertTrue(starts.size >= 6, "${pack.id}: ${starts.map { it.name }}")
            for (mark in starts) assertTrue(mark.personOnly && mark.onTap == null, "${pack.id}: ${mark.name}")
        }
    }

    @Test
    fun nothingAboutThePersonOrTheirConversationsIsOnAMark() = runTest {
        for (pack in packs) for (user in pack.users) {
            val t = tour(pack.id, user.id)
            assertEquals(1, t.model.memories.size)
            val never = listOf(user.id, user.name, t.client.installId, "peanuts", "Hill Road")
            for (screen in screens(t.model)) {
                screen.open(t.model)
                advanceUntilIdle()
                for (mark in screen.all(t.model)) {
                    val words = listOfNotNull(mark.name, mark.description, mark.reads, mark.field?.text, mark.choice?.chosen).joinToString(" ")
                    for (w in never) assertFalse(w in words, "${pack.id}, ${screen.name}, ${mark.name}: $w")
                }
            }
        }
    }

    // ── its router ──────────────────────────────────────────────────────────

    @Test
    fun everyRouteOpensTheScreenItsControlOpens() = runTest {
        for (pack in packs) {
            val names = screens(tour(pack.id).model).map { it.name }
            for (name in names) {
                val n = tour(pack.id).let { t -> screens(t.model).first { it.name == name }.also { it.open(t.model) }.all(t.model).size }
                for (i in 0 until n) {
                    val (tapped, routed) = List(2) { tour(pack.id).also { t -> screens(t.model).first { it.name == name }.open(t.model); advanceUntilIdle() } }
                    val mark = screens(tapped.model).first { it.name == name }.all(tapped.model)[i]
                    val route = mark.route ?: continue
                    assertTrue(route.startsWith("/"), route)
                    mark.onTap!!()
                    assertTrue(routed.model.guideOpens(route), "${pack.id}, $name: $route")
                    assertEquals(tapped.model.visibleScreen to tapped.model.expandedRowId, routed.model.visibleScreen to routed.model.expandedRowId, "${pack.id}, $name: ${mark.name}")
                }
            }
        }
    }

    @Test
    fun anItemOpenedAgainComesIntoViewAgain() = runTest {
        val t = tour("retail-shopping", "SHP-20031")
        val m = t.model
        assertEquals(0, m.itemsOpened)
        t.mark("Home", "Wallet").onTap!!()
        assertTrue(m.guideOpens("/deliveries/wallet-ananya"))
        assertEquals(DemoActionResult.Status.OK, t.client.run("open_item", mapOf("item" to "wallet"))?.status)
        assertEquals("wallet-ananya" to 3, m.expandedRowId to m.itemsOpened, "the list looks at both")
        m.toggleExpanded(m.items!!.rows.first { it.id == "milk-ananya" })
        assertEquals(3, m.itemsOpened, "a row opened where the person is moves nothing more")
    }

    @Test
    fun theRouterKnowsAScreenByTheNameThePersonSees() = runTest {
        val t = tour("retail-shopping")
        val m = t.model
        val said = mapOf(
            "Home" to DemoScreen.HOME, "Deliveries" to DemoScreen.ITEMS, "calls" to DemoScreen.CALLS, "Calls from Tara" to DemoScreen.CALLS, "Help" to DemoScreen.HELP,
            "Freshness desk" to DemoScreen.HELP, " memory " to DemoScreen.MEMORY, "/profile/" to DemoScreen.PROFILE, "Call activity" to DemoScreen.CALL_LOG,
        )
        for ((to, screen) in said) {
            assertTrue(m.guideOpens(to), to)
            assertEquals(screen, m.visibleScreen, to)
            assertEquals(screen.contextName(m.pack), t.client.lastScreen?.screen, "the agent is told where the person is")
        }
        val before = t.seen()
        for (to in listOf("", "/", "Checkout", "sign_in", "Chat", "Tara", "/chat", "/deliveries/no-such", "/calls/wallet-ananya", "https://example.com/memory")) {
            assertFalse(m.guideOpens(to), to)
        }
        assertEquals(before, t.seen(), "a name it doesn't know moves nothing, and a chat opens with the person's tap")
        m.signOut()
        assertFalse(m.guideOpens("/calls"), "nobody is signed in")
    }

    // ── the SDK is handed the app's own rules, and the chat moves aside ─────

    @Test
    fun theSdkIsGivenTheRouterTheSayAndTheChatThatMovesAside() = runTest {
        val t = tour("retail-shopping")
        val guide = assertNotNull(t.client.guide)
        assertTrue(guide.router("/memory"))
        assertEquals(DemoScreen.MEMORY, t.model.visibleScreen)
        assertFalse(guide.mayDo("page_click", "Sign out"))
        assertTrue(guide.mayDo("page_click", "Wallet"))
        t.model.openChat(DemoAgent.MAIN)
        guide.stepAside()
        assertNull(t.model.chatAgent)
    }

    @Test
    fun theChatFoldsToAStripAndComesBack() = runTest {
        val t = tour("health-coach")
        val m = t.model
        m.stepAside()
        assertNull(m.chatAside, "no chat is open: nothing moves")

        m.open(DemoScreen.CALLS)
        m.openChat(DemoAgent.HELP)
        m.stepAside()
        assertEquals(null to DemoAgent.HELP, m.chatAgent to m.chatAside)
        assertEquals(DemoScreen.CALLS, m.visibleScreen, "the screen under it, as it was")
        assertEquals("calls", t.client.lastScreen?.screen)
        assertEquals(0, t.client.voiceEnds, "nothing ends")
        m.open(DemoScreen.MEMORY)
        assertEquals(DemoAgent.HELP, m.chatAside, "the strip stays while the person looks around")
        GuideMarks.backToChat(m).onTap!!()
        assertEquals(DemoAgent.HELP to null, m.chatAgent to m.chatAside)

        for (ends in listOf<(AppModel) -> Unit>({ it.talk() }, { it.signOut() }, { it.chooseOwnDesign(true) }, { it.startChat("Hello") })) {
            val other = tour("health-coach").model
            other.openChat(DemoAgent.MAIN)
            other.stepAside()
            assertEquals(DemoAgent.MAIN, other.chatAside)
            ends(other)
            assertNull(other.chatAside, "there is no chat to go back to, or it is open")
        }
    }

    /** The agent's face fills the screen on a Talk: it makes room for what the agent shows, and the talk goes on. */
    @Test
    fun theFaceMakesRoomForWhatTheAgentShows() = runTest {
        for (packId in listOf("retail-shopping", "banking-support", "health-coach")) {
            val t = tour(packId)
            val m = t.model
            val mayDo = assertNotNull(t.client.guide).mayDo
            assertTrue(mayDo("page_highlight", "Calls"))
            assertFalse(m.faceStage, "$packId: no Talk, no face")
            m.setFace(true)
            m.talk()
            assertTrue(m.faceStage, packId)
            assertTrue(mayDo("page_read", null))
            assertTrue(m.faceStage, "$packId: reading shows nothing")
            assertFalse(mayDo("page_click", "Erase everything ${m.agentName} remembers"))
            assertTrue(m.faceStage, "$packId: a no moves nothing")
            for ((action, name) in listOf("page_highlight" to "Calls", "page_scroll" to null, "page_navigate" to null, "page_click" to "Calls")) {
                assertTrue(mayDo(action, name), "$packId $action")
                assertFalse(m.faceStage, "$packId $action: the person sees what is shown")
                assertEquals(DemoAgent.MAIN, m.voiceAgent, "in the voice bar")
                assertEquals(0, t.client.voiceEnds, "nothing ends")
                m.setFace(true)
                assertTrue(m.faceStage, "$packId: its switch brings it back")
            }
            mayDo("page_point", "Calls")
            m.voiceBarClosed()
            m.talk()
            assertTrue(m.faceStage, "$packId: and so does the next Talk")
        }
    }

    /** The app's own design draws the face as a picture over the tabs: it makes room too. */
    @Test
    fun theFacePictureMakesRoomInTheAppsOwnDesign() = runTest {
        val t = tour("retail-shopping")
        val m = t.model
        val mayDo = assertNotNull(t.client.guide).mayDo
        m.chooseOwnDesign(true)
        m.setFace(true)
        m.talk()
        assertTrue(m.faceShows)
        assertTrue(mayDo("page_read", null))
        assertTrue(m.faceShows, "reading shows nothing")
        assertTrue(mayDo("page_point", "Wallet"))
        assertFalse(m.faceShows)
        assertTrue(m.faceOn, "the switch stays as the person left it")
        m.talk()
        assertTrue(m.faceShows, "back at the next Talk")
    }

    /** A call's screen makes no room: the agent is told no, and says where things are instead. */
    @Test
    fun nothingIsShownUnderACall() = runTest {
        val t = tour("retail-shopping")
        val mayDo = assertNotNull(t.client.guide).mayDo
        val actions = listOf("page_point", "page_highlight", "page_scroll", "page_read", "page_click", "page_fill", "page_select", "page_navigate")
        t.client.callOnScreen = true
        for (action in actions) assertFalse(mayDo(action, "Wallet"), action)
        t.client.callOnScreen = false
        for (action in actions) assertTrue(mayDo(action, "Wallet"), action)
    }

    // ── the form it fills in one go ─────────────────────────────────────────

    @Test
    fun preferencesAreFilledChosenAndKeptOnThePhoneForEachPerson() = runTest {
        val store = MemoryStore()
        val t = tour("health-coach", "MRN-000981", store)
        val m = t.model
        assertEquals(Preferences("Any time", ""), m.preferences)

        // The form's own state, as the screen keeps it.
        var time = m.preferences.bestTime
        var name = m.preferences.callMe
        GuideMarks.bestTime(time) { time = it }.choice!!.let { assertEquals(Preferences.TIMES, it.options); it.onChoose("Evenings") }
        for (typed in listOf("Ri", "Riya", "Riya ")) GuideMarks.callMe(m, name) { name = it }.field!!.onText(typed)
        GuideMarks.savePreferences(saved = false) { m.savePreferences(Preferences(time, name)) }.onTap!!()
        assertEquals(Preferences("Evenings", "Riya"), m.preferences)
        assertEquals(null to "Saved.", GuideMarks.savePreferences(saved = false) {}.reads to GuideMarks.savePreferences(saved = true) {}.reads, "the agent knows it worked")

        assertEquals(Preferences("Evenings", "Riya"), tour("health-coach", "MRN-000981", store).model.preferences, "kept")
        assertEquals(Preferences(), tour("health-coach", "MRN-000982", store).model.preferences, "someone else has their own")
        assertEquals(Preferences(), tour("retail-shopping", null, store).model.preferences, "and so does another use case")
        m.signOut()
        assertEquals(Preferences(), m.preferences)
        m.savePreferences(Preferences("Mornings", "Nobody"))
        assertEquals(Preferences(), m.preferences, "nobody is signed in")
        assertTrue(t.client.variables.none { "Riya" in it.values && it.keys.any { k -> "call_me" in k || "prefer" in k } }, "sent nowhere")
    }

    @Test
    fun preferencesKeepOnlyATimeTheAppOffersAndOneLineOfAName() {
        assertEquals(Preferences("Any time", ""), Preferences.clean(null, null))
        assertEquals(Preferences("Any time", "Asha R"), Preferences.clean("Midnight", " Asha\nR "))
        assertEquals(Preferences.CALL_ME_MAX, Preferences.clean("Mornings", "x".repeat(90)).callMe.length)
        val store = MemoryStore()
        Preferences.save(store, "p", "u", Preferences("Mornings", "Asha"))
        assertEquals(Preferences("Mornings", "Asha"), Preferences.load(store, "p", "u"))
        assertEquals(Preferences(), Preferences.load(store, "p", "someone-else"))
    }

    @Test
    fun aListsChoiceIsTheScreensOwnChoice() {
        val store = packs.first { it.store != null }.store!!
        var shown: String? = "dairy"
        val mark = GuideMarks.categories(store, store.categories, shown) { shown = it }
        assertEquals(listOf("All") + store.categories.map { it.label }, mark.choice!!.options)
        assertEquals(store.categories.first { it.id == "dairy" }.label, mark.choice!!.chosen)
        mark.choice!!.onChoose(store.categories.last().label)
        assertEquals(store.categories.last().id, shown)
        mark.choice!!.onChoose("All")
        assertNull(shown)
        var hour = 9
        GuideMarks.bookingHour(listOf(9, 16), hour) { hour = it }.choice!!.onChoose(OwnText.hourLabel(16))
        assertEquals(16, hour)
    }

    // ── the Journey ─────────────────────────────────────────────────────────

    private fun TestScope.journey(pack: UseCasePack): Pair<JourneyModel, JourneyHarness> {
        val h = JourneyHarness(this, pack = pack)
        val m = h.model()
        m.start()
        m.loadSamplePlan()
        return m to h
    }

    /** Every screen of the Journey once its plan is ready. */
    private fun journeyScreens(m: JourneyModel): List<Triple<String, (JourneyModel) -> Unit, (JourneyModel) -> List<GuideMark?>>> {
        val j = m.journey
        val wednesday = Weekday.of(today)
        fun menu() = JourneyMarks.menu {}
        val items = Weekday.entries.flatMap { day -> m.plan!!.items(day).map { ItemRef(day, it.time) } }
        return listOf<Triple<String, (JourneyModel) -> Unit, (JourneyModel) -> List<GuideMark?>>>(
            Triple("Chat", { it.go(JourneyRoute.CHAT) }, { listOf(menu(), JourneyMarks.callCoach(it), JourneyMarks.openPlan(it)) }),
            Triple("Today", { it.go(JourneyRoute.TODAY) }, { app ->
                val tracker = j.today.tracker
                val next = JourneyStats.upNext(app.plan, app.todayDate(), app.timeNow())
                listOf(menu(), JourneyMarks.doneToday(JourneyStats.today(app.plan, app.activity, app.todayDate())), JourneyMarks.streak(0), next?.let { JourneyMarks.upNext(app, it.second, "8:00 am") }) +
                    listOfNotNull(tracker).flatMap { listOf(JourneyMarks.tracker(it.label, "0 L"), JourneyMarks.trackerStep(app, it.label, -1), JourneyMarks.trackerStep(app, it.label, 1)) } +
                    app.plan!!.items(wednesday).flatMap { item ->
                        listOf(JourneyMarks.item(app, wednesday, item), JourneyMarks.itemDone(item, false) { app.markDone(ItemRef(wednesday, item.time), it) })
                    }
            }),
            Triple("Progress", { it.go(JourneyRoute.PROGRESS) }, { app ->
                val week = JourneyStats.week(app.plan, app.activity, app.todayDate(), app.timeNow())
                listOf(menu(), JourneyMarks.followed(j.progress.completion, week), JourneyMarks.weekly(app), JourneyMarks.logMeasure { app.logMeasure("70") }) +
                    listOfNotNull(j.progress.measure).map { JourneyMarks.measure(it.label, "") {} }
            }),
            Triple("Account", { it.go(JourneyRoute.ACCOUNT) }, { app ->
                listOf(
                    menu(), JourneyMarks.language(app), JourneyMarks.reminders(app), JourneyMarks.quietFrom(app, listOf("21:00", "22:00", "23:00")),
                    JourneyMarks.quietTo(app, listOf("06:00", "07:00", "08:00")), JourneyMarks.download(), JourneyMarks.deleteAccount(), JourneyMarks.logOut(),
                )
            }),
            Triple("Delete your account?", { it.go(JourneyRoute.ACCOUNT) }, { listOf(JourneyMarks.deleteNow(), JourneyMarks.keepAccount()) }),
            Triple("The menu", { it.go(JourneyRoute.TODAY) }, { app -> JourneyRoute.entries.map { r -> JourneyMarks.menuItem(app, r) { app.go(r) } } + JourneyMarks.logOut() }),
            Triple("Share", { it.go(JourneyRoute.WEEK); it.openShare(true) }, { app -> listOf(GuideMarks.back { app.openShare(false) }, JourneyMarks.shareNow()) }),
        ) + Weekday.entries.map { day ->
            Triple<String, (JourneyModel) -> Unit, (JourneyModel) -> List<GuideMark?>>("My plan, ${day.label}", { it.go(JourneyRoute.WEEK); it.showDay(day) }, { app ->
                val targets = j.plan.targets.mapNotNull { t -> app.plan!!.targets[t.key]?.let { t.label to JourneyText.figure(it, t.unit) } }
                listOf(menu(), JourneyMarks.sharePreview(app), JourneyMarks.targets(j.plan.targetsTitle, targets), JourneyMarks.day(app)) +
                    app.plan!!.items(day).map { JourneyMarks.item(app, day, it) }
            })
        } + items.map { ref ->
            Triple<String, (JourneyModel) -> Unit, (JourneyModel) -> List<GuideMark?>>("Item ${ref.day.wire} ${ref.time}", { it.go(JourneyRoute.WEEK); it.openItem(ref) }, { app ->
                val item = app.plan!!.item(ref.day, ref.time)!!
                val swap = item.swaps.firstOrNull()
                listOfNotNull(
                    GuideMarks.back { app.closeItem() }, item.why?.let { JourneyMarks.about(j.plan.item.why, it) }, item.details?.let { JourneyMarks.about(j.plan.item.details, it) },
                    swap?.let { JourneyMarks.swaps(app, item, null) {} }, swap?.let { JourneyMarks.useSwap(app, it) { app.useSwap(ref, it) } },
                )
            })
        }
    }

    @Test
    fun theJourneysMarksHaveNamesOfTheirOwnAndRunItsOwnFunctions() = runTest {
        for (pack in listOf(packs.first { it.journey != null }, TestJourney.pack)) {
            val local = setOf("menu", "swaps", "instead", "weight today", "score today")
            val count = journey(pack).let { (m, _) -> journeyScreens(m).size.also { m.close() } }
            var run = 0
            for (s in 0 until count) {
                val size = journey(pack).let { (m, _) -> journeyScreens(m)[s].let { (_, open, marks) -> open(m); marks(m).filterNotNull().size }.also { m.close() } }
                for (i in 0 until size) {
                    val (m, h) = journey(pack)
                    val (name, open, marks) = journeyScreens(m)[s]
                    open(m)
                    val all = marks(m).filterNotNull()
                    val where = "${pack.id}, $name, ${all[i].name}"
                    if (i == 0) assertEquals(emptySet(), all.groupBy { key(it.name) }.filterValues { it.size > 1 }.keys, where)
                    val mark = all[i]
                    val handlers = mark.handlers()
                    if (mark.personOnly) assertTrue(handlers.isEmpty() && mark.description!!.endsWith("Only the person taps it."), where)
                    else assertTrue(handlers.isNotEmpty() || mark.reads != null, "$where: a control without its function")
                    for ((action, does) in handlers) {
                        // The test's pack calls its preview "Share", as the button that sends: the app's say stops at the name.
                        val named = pack.id == TestJourney.pack.id && mark.name == "Share"
                        assertEquals(!named, GuideMarks.mayDo(action, mark.name), "$where: the app's own say")
                        if (key(mark.name) in local || mark.selected || !mark.enabled) continue
                        fun seen() = listOf(m.route, m.openItem, m.shareOpen, m.weekDay, m.plan, m.activity, m.settings, m.profile, m.notice, h.sdk.tracked.size).joinToString("|")
                        // "Less" stops at nothing: with something counted it takes it away.
                        if (mark.name.startsWith("Less: ")) m.addToTracker(1)
                        val before = seen()
                        does()
                        assertNotEquals(before, seen(), "$where: $action changes nothing")
                        run++
                    }
                    m.close()
                }
            }
            assertTrue(run > 20, "${pack.id}: only $run ran")
        }
    }

    @Test
    fun theJourneysRouterOpensItsScreensOnceThePlanIsReady() = runTest {
        val pack = packs.first { it.journey != null }
        val h = JourneyHarness(this, pack = pack)
        val m = h.model()
        assertFalse(m.guideOpens("Today"), "the journey isn't open")
        m.start()
        assertFalse(m.guideOpens("Today"), "its plan isn't ready")
        m.loadSamplePlan()
        val said = mapOf(
            "Today" to JourneyRoute.TODAY, "My plan" to JourneyRoute.WEEK, "my week" to JourneyRoute.WEEK, "/week" to JourneyRoute.WEEK, "Progress" to JourneyRoute.PROGRESS,
            "/account" to JourneyRoute.ACCOUNT, pack.journey!!.agents.support.name to JourneyRoute.SUPPORT, pack.journey!!.agents.coach.name to JourneyRoute.CHAT,
        )
        for ((to, route) in said) {
            assertTrue(m.guideOpens(to), to)
            assertEquals(route, m.route, to)
        }
        for (route in JourneyRoute.entries) {
            assertTrue(m.guideOpens(JourneyMarks.menuItem(m, route) {}.route!!))
            assertEquals(route, m.route)
        }
        assertFalse(m.guideOpens("Checkout"))
        assertFalse(m.guideOpens(""))
        // The figure about the person's body: the agent types the one they say, and never reads one.
        assertTrue(JourneyMarks.measure("Weight", "72") {}.field!!.private)
        assertTrue(GuideMarks.callMe(tour("health-coach").model, "Riya") {}.field!!.private.not())
        m.close()
    }

    @Test
    fun whileTheJourneyIsOpenItsRouterAnswers() = runTest {
        val pack = packs.first { it.journey != null }
        val h = JourneyHarness(this, pack = pack)
        val journey = h.model()
        val app = AppModel(
            FakeGraineClient(), config, packs, MemoryStore().apply { putString(UseCasePacks.CHOICE_KEY, pack.id) },
            scope = this as CoroutineScope, now = { TestClock.at(12) }, zone = TestClock.zone, collectors = backgroundScope,
            journeys = { p, _ -> journey.takeIf { p.id == pack.id } },
        )
        journey.start()
        journey.loadSamplePlan()
        assertTrue(app.guideOpens("Progress"))
        assertEquals(JourneyRoute.PROGRESS, journey.route)
        assertFalse(app.guideOpens("Calls"), "the tour's screens wait behind the journey")
        journey.close()
    }
}
