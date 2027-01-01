package ai.graine.demo.ui

import ai.graine.demo.domain.AgentCall
import ai.graine.demo.domain.CallText
import ai.graine.demo.domain.DemoAgent
import ai.graine.demo.domain.DemoFormat
import ai.graine.demo.domain.DemoScreen
import ai.graine.demo.domain.UseCasePack
import ai.graine.inapp.GraineGuideRole

/*
 * THE PAGE GUIDE'S MARKS — all the agent may see, show and use on this app's screens while a conversation is open
 * (SDK 0.16.0; in the dashboard: Embed & Widgets → Page guide → In your apps). Every one is in this file. A screen puts
 * one on its control, beside the control's own onClick:
 *
 *     TextButton(onClick = { model.open(DemoScreen.CALL_LOG) }, modifier = Modifier.guide(GuideMarks.callActivity(model))) { … }
 *
 * Four rules, for your own app too:
 *
 *  1. A mark's name is what the person reads on the control, and nothing else on the screen has the same one.
 *  2. What the agent does with a mark is the function the control itself runs, never a second way to do it.
 *  3. What only the person does has no function here ([GuideMark.personOnly]): starting a conversation or a call,
 *     cancelling one, erasing, signing out. The agent shows where it is and asks them to tap. [GuideMarks.mayDo] is the
 *     second lock on what can't be taken back, asked before everything the agent does.
 *  4. What the agent should never see stands inside [GuidePrivate]: who the person is, what is remembered,
 *     conversations. Nothing in there is listed, marked or not.
 *
 * Left out on purpose: the buttons that ask the agent something (the person is talking to it already), the phone's own
 * settings, and signing in.
 *
 * The app's router and the chat that moves aside are in AppModel (guideOpens, stepAside); GraineService hands them to the
 * SDK (useGuide). GuideTest runs every mark of every screen.
 */

/** One control or figure as the page guide knows it. Without a function of its own, the agent only points at it. */
class GuideMark(
    /** What the person reads on it. */
    val name: String,
    /** What it is for, told to the agent only. */
    val description: String? = null,
    /** The screen it opens, as [AppModel.guideOpens] takes it. */
    val route: String? = null,
    /** What it is, when that doesn't follow from what it does. */
    val role: GraineGuideRole? = null,
    val enabled: Boolean = true,
    /** It is the one that is open. */
    val selected: Boolean = false,
    /** The words the agent may read out: a status, the next call. */
    val reads: String? = null,
    /** Only the person does it: the agent shows where it is, and never does it for them. */
    val personOnly: Boolean = false,
    val switch: Switch? = null,
    val onTap: (() -> Unit)? = null,
) {
    /** On or off, through the app's own setter. */
    class Switch(val isOn: Boolean, val onToggle: (Boolean) -> Unit)

    /** All it says: while this stays the same, so does the mark. */
    val facts: List<Any?> get() = listOf(name, description, route, role, enabled, selected, reads, personOnly, switch?.isOn, onTap != null)
}

object GuideMarks {
    // ── what only the person does ───────────────────────────────────────────

    private val CHANGES = setOf("page_click", "page_fill", "page_select")
    private val PERSONS_OWN = Regex("""^(erase|delete|sign out|cancel|clear|pay|top up)\b""")

    /**
     * The app's say before everything the agent does (GraineGuide.beforeAction): it may always show, scroll, read and
     * open a screen, and never taps, types or chooses on something that erases, cancels, pays or signs out.
     */
    fun mayDo(action: String, name: String?): Boolean =
        action !in CHANGES || (!name.isNullOrBlank() && !PERSONS_OWN.containsMatchIn(name.trim().lowercase()))

    private fun personOnly(name: String, description: String, enabled: Boolean = true) =
        GuideMark(name, "$description Only the person taps it.", enabled = enabled, personOnly = true)

    /** A conversation starts with a tap of the person's own, always. */
    fun talk(agentName: String) = personOnly("Talk", "Starts a voice conversation with $agentName.")
    fun chat(agentName: String, name: String = "Chat") = personOnly(name, "Opens the chat with $agentName.")
    fun call(agentName: String) = personOnly("Call", "Calls $agentName, like a phone call.")

    // ── around the app ──────────────────────────────────────────────────────

    private fun route(screen: DemoScreen, pack: UseCasePack?) = "/" + screen.contextName(pack)

    private fun link(model: AppModel, name: String, screen: DemoScreen, description: String? = null) =
        GuideMark(name, description, route = route(screen, model.pack)) { model.open(screen) }

    fun tab(model: AppModel, tab: DemoTab) = GuideMark(
        tab.label(model.pack),
        route = route(tab.screen, model.pack),
        role = GraineGuideRole.TAB,
        selected = model.tab == tab,
    ) { model.select(tab) }

    fun back(onBack: () -> Unit) = GuideMark("Back", onTap = onBack)

    /** The chat that moved aside for the guide (AppModel.stepAside). */
    fun backToChat(model: AppModel) = GuideMark("Back to the chat") { model.backToChat() }

    fun profile(model: AppModel) = link(model, "Profile", DemoScreen.PROFILE, "Who is signed in, memory, call activity and signing out.")

    // ── Home ────────────────────────────────────────────────────────────────

    fun memoryChip(model: AppModel) = link(model, model.memoryStatus.first, DemoScreen.MEMORY, "What ${model.agentName} remembers, and the switch for it.")

    fun face(model: AppModel) = GuideMark(
        "Show the agent's face",
        "In a voice conversation the face shows above the voice bar, and makes room when something is shown.",
        switch = GuideMark.Switch(model.faceOn) { model.setFace(it) },
    )

    /** The next booked call, with whom and how it stands. */
    fun nextCall(model: AppModel) = GuideMark(
        "Next scheduled call",
        reads = model.nextCall?.let { "${callTime(it)} with ${model.nameOf(it.agent)}, ${CallText.label(it.call.status)}" } ?: "No call booked.",
    )

    fun book(model: AppModel, agent: DemoAgent) =
        GuideMark(model.pack?.bookLabel(agent) ?: "Book a call", "Opens booking: the person chooses the day and the time.") { model.book(agent) }

    /** A home card opens its screen; one that opens the chat is the person's own. */
    fun homeCard(model: AppModel, card: UseCasePack.HomeCard): GuideMark {
        val screen = DemoScreen.parse(card.target, model.pack)
        if (screen == null || screen == DemoScreen.CHAT) return chat(model.agentName, card.title)
        return GuideMark(card.title, card.body, route = route(screen, model.pack)) { model.openTarget(card.target) }
    }

    // ── the list (deliveries, cards, medicines) ─────────────────────────────

    /** A row: a tap opens it in place, and what it shows may be read. */
    fun row(model: AppModel, row: UseCasePack.Row): GuideMark {
        val open = model.expandedRowId == row.id
        val shown = listOfNotNull(row.subtitle, model.items?.statusOf(row)) + if (open) row.fields.map { "${it.label}: ${it.value}" } else emptyList()
        return GuideMark(
            row.title,
            if (open) "Its details are showing." else "A tap shows its details.",
            selected = open,
            reads = shown.filter { it.isNotBlank() }.joinToString(" · "),
        ) { model.toggleExpanded(row) }
    }

    /** A row's button, with the row's name: "Freeze card: Platinum debit card". */
    fun rowAction(model: AppModel, action: UseCasePack.Action, row: UseCasePack.Row) =
        GuideMark("${action.label}: ${row.title}") { model.press(action, row) }

    // ── Calls ───────────────────────────────────────────────────────────────

    fun upcoming(model: AppModel) = GuideMark(
        "Upcoming",
        reads = model.upcomingCalls.joinToString("; ") { "${callTime(it)} with ${model.nameOf(it.agent)}" }.ifEmpty { "No upcoming calls." },
    )

    fun cancelCall(call: AgentCall) = personOnly("Cancel: ${callTime(call)}", "Cancels this booked call.")
    fun cancelCallNow() = personOnly("Cancel call", "Cancels the booked call.")
    fun keepCall(onKeep: () -> Unit) = GuideMark("Keep it", "Leaves the call booked.", onTap = onKeep)
    fun callActivity(model: AppModel) = link(model, "Call activity", DemoScreen.CALL_LOG)
    fun clearCallActivity() = personOnly("Clear", "Empties the list of calls on this phone.")

    private fun callTime(call: AgentCall) = DemoFormat.time(call.call.at, System.currentTimeMillis())

    // ── Help ────────────────────────────────────────────────────────────────

    fun starter(text: String, agentName: String) = personOnly("Ask “$text”", "Asks $agentName this, in its chat.")

    // ── Memory and Profile ──────────────────────────────────────────────────

    fun memorySwitch(model: AppModel) = GuideMark(
        "Let ${model.agentName} remember our conversations",
        "From the next conversation on.",
        switch = GuideMark.Switch(model.memoryOn) { model.setMemory(it) },
    )

    fun remembers(model: AppModel) = link(model, "What ${model.agentName} remembers", DemoScreen.MEMORY)
    fun erase(model: AppModel, enabled: Boolean = true) = personOnly("Erase everything ${model.agentName} remembers", "It cannot be undone.", enabled)
    fun eraseNow() = personOnly("Erase", "Erases everything remembered.")
    fun keepMemory(onKeep: () -> Unit) = GuideMark("Keep", "Closes this and erases nothing.", onTap = onKeep)
    fun signOut() = personOnly("Sign out", "Ends the conversation and signs this phone out.")
}
