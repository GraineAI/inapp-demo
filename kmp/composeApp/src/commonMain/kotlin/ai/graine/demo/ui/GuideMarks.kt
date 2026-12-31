package ai.graine.demo.ui

import ai.graine.demo.domain.AgentCall
import ai.graine.demo.domain.CallText
import ai.graine.demo.domain.DemoAgent
import ai.graine.demo.domain.DemoFormat
import ai.graine.demo.domain.DemoScreen
import ai.graine.demo.domain.OwnBooking
import ai.graine.demo.domain.OwnText
import ai.graine.demo.domain.Preferences
import ai.graine.demo.domain.Storefront
import ai.graine.demo.domain.UseCasePack
import ai.graine.demo.journey.ItemRef
import ai.graine.demo.journey.JourneyModel
import ai.graine.demo.journey.JourneyRoute
import ai.graine.demo.journey.JourneyStats
import ai.graine.demo.journey.JourneyTime
import ai.graine.demo.journey.PlanItem
import ai.graine.demo.journey.Weekday
import ai.graine.inapp.kmp.GraineGuideRole
import ai.graine.inapp.kmp.compose.graineTarget
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone

/*
 * THE PAGE GUIDE'S MARKS — all the agent may see, show and use on this app's screens while a conversation is open
 * (SDK 0.16.0; in the dashboard: Embed & Widgets → Page guide → In your apps). Every one is in this file, by screen.
 * A screen puts one on its control, beside the control's own onClick:
 *
 *     TextButton(onClick = { model.open(DemoScreen.ITEMS) }, modifier = Modifier.guide(GuideMarks.edit(model))) { Text("Edit") }
 *
 * Four rules, for your own app too:
 *
 *  1. A mark's name is what the person reads on the control, and nothing else on the screen has the same one.
 *  2. What the agent does with a mark is the function the control itself runs, never a second way to do it.
 *  3. What only the person does has no function here ([GuideMark.personOnly]): starting a conversation or a call,
 *     cancelling one, paying, erasing, sending, signing out. The agent shows where it is and asks them to tap.
 *     [GuideMarks.mayDo] is the second lock on what can't be taken back, asked before everything the agent does.
 *  4. What the agent should never see stands inside the SDK's GraineGuidePrivate: who the person is, what is remembered,
 *     conversations, tokens. Nothing in there is listed, marked or not.
 *
 * Left out on purpose: the buttons that ask the agent something (the person is talking to it already), signing in, the
 * Journey's steps before its plan is ready, and the tools for testers.
 *
 * The app's router and the chat that moves aside are in AppModel (guideOpens, stepAside) and JourneyModel; GraineService
 * hands them to the SDK (useGuide). GuideMarksTest runs every mark of every screen.
 */

/** One control, a field or a figure as the page guide knows it. Without a function of its own, the agent only points at it. */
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
    /** It is the one chosen, or open. */
    val selected: Boolean = false,
    /** The words the agent may read out: a balance, a status, the next delivery. */
    val reads: String? = null,
    /** Only the person does it: the agent shows where it is, and never does it for them. */
    val personOnly: Boolean = false,
    val field: Field? = null,
    val switch: Switch? = null,
    val choice: Choice? = null,
    val onTap: (() -> Unit)? = null,
) {
    /** A text field: the agent types into it, a few letters at a time, where the person watches. [private]: never reads it. */
    class Field(val text: String, val private: Boolean = false, val onText: (String) -> Unit)

    class Switch(val isOn: Boolean, val onToggle: (Boolean) -> Unit)

    /** One of a few: chips, a list. The agent chooses by the option's words. */
    class Choice(val options: List<String>, val chosen: String?, val onChoose: (String) -> Unit)
}

/** Something the app draws over the screen hides it: its marks aren't listed. (Dialogs and sheets the SDK sees by itself.) */
private val LocalGuideCovered = compositionLocalOf { false }

/** [content] with nothing on it for the agent while [covered]: another screen of the app's own is drawn over it. */
@Composable
fun GuideCovered(covered: Boolean, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalGuideCovered provides (covered || LocalGuideCovered.current), content = content)
}

/** Marks this control for the page guide; null marks nothing. Put it before any padding: the ring goes around what it is on. */
@Composable
fun Modifier.guide(mark: GuideMark?): Modifier {
    if (mark == null || LocalGuideCovered.current) return this
    val field = mark.field
    val switch = mark.switch
    val choice = mark.choice
    return when {
        field != null -> graineTarget(mark.name, text = field.text, onText = field.onText, description = mark.description, enabled = mark.enabled, readable = !field.private)
        switch != null -> graineTarget(mark.name, isOn = switch.isOn, onToggle = switch.onToggle, role = mark.role ?: GraineGuideRole.SWITCH, description = mark.description, enabled = mark.enabled)
        choice != null -> graineTarget(mark.name, options = choice.options, chosen = choice.chosen, onChoose = choice.onChoose, description = mark.description, enabled = mark.enabled)
        else -> graineTarget(
            mark.name,
            role = mark.role ?: if (mark.personOnly) GraineGuideRole.BUTTON else null,
            description = mark.description,
            route = mark.route,
            enabled = mark.enabled,
            selected = mark.selected,
            text = mark.reads,
            readable = mark.reads != null,
            onTap = mark.onTap,
        )
    }
}

/** The app's screens, one mark a control. */
object GuideMarks {
    // ── what only the person does ───────────────────────────────────────────

    private val CHANGES = setOf("page_click", "page_fill", "page_select")
    private val PERSONS_OWN = Regex("""^(erase|delete|sign out|log out|cancel|clear|pay|top up|download)\b|^share$|^\+""")

    /**
     * The app's say before everything the agent does (GraineGuide.beforeAction): it may always show, scroll, read and
     * open a screen, and never taps, types or chooses on something that erases, cancels, pays, sends or signs out.
     */
    fun mayDo(action: String, name: String?): Boolean =
        action !in CHANGES || (name != null && !PERSONS_OWN.containsMatchIn(name.trim().lowercase()))

    private fun personOnly(name: String, description: String, enabled: Boolean = true, selected: Boolean = false) =
        GuideMark(name, "$description Only the person taps it.", enabled = enabled, selected = selected, personOnly = true)

    /** A conversation starts with a tap of the person's own, always. */
    fun talk(agentName: String, name: String = "Talk") = personOnly(name, "Starts a voice conversation with $agentName.")
    fun chat(agentName: String, name: String = "Chat") = personOnly(name, "Opens the chat with $agentName.")
    fun call(agentName: String, name: String = "Call") = personOnly(name, "Calls $agentName, like a phone call.")

    // ── around the app ──────────────────────────────────────────────────────

    private fun route(screen: DemoScreen, pack: UseCasePack?) = "/" + screen.contextName(pack)

    /** One item of the list, as a screen of its own: "/deliveries/wallet-ananya". */
    fun itemRoute(row: UseCasePack.Row, pack: UseCasePack?) = route(DemoScreen.ITEMS, pack) + "/" + row.id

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

    fun profile(model: AppModel) = link(model, "Profile", DemoScreen.PROFILE, "Who is signed in, preferences, memory and signing out.")

    // ── Home, on every pack ─────────────────────────────────────────────────

    fun memoryChip(model: AppModel) = link(model, model.memoryStatus.first, DemoScreen.MEMORY, "What ${model.agentName} remembers, and the switch for it.")

    fun face(model: AppModel) = GuideMark(
        "Show the agent's face",
        "In a voice conversation the face fills the screen, and makes room when something is shown.",
        switch = GuideMark.Switch(model.faceOn) { model.setFace(it) },
    )

    /** The next booked call, with whom and how it stands. */
    fun nextCall(model: AppModel, name: String) = GuideMark(
        name,
        reads = model.nextCall?.let { "${callTime(it)} with ${model.nameOf(it.agent)}, ${CallText.label(it.call.status)}" } ?: "No call booked.",
    )

    fun book(model: AppModel, agent: DemoAgent) = GuideMark(
        model.pack?.bookLabel(agent) ?: "Schedule a call",
        "Opens booking: the person chooses the day and the time.",
        enabled = !model.bookingOpen,
    ) { model.book(agent) }

    /** A home card opens its screen; one that opens the chat is the person's own. */
    fun homeCard(model: AppModel, card: UseCasePack.HomeCard): GuideMark {
        val screen = DemoScreen.parse(card.target, model.pack)
        if (screen == null || screen == DemoScreen.CHAT) return chat(model.agentName, card.title)
        return GuideMark(card.title, card.body, route = route(screen, model.pack)) { model.openTarget(card.target) }
    }

    /** "Graine's screens" or "Your own design": changing it ends what is open, the conversation with it. */
    fun design(model: AppModel, own: Boolean) = personOnly(
        if (own) "Your own design" else "Graine's screens",
        "Changes who draws the chat, the calls and booking, and ends the conversation.",
        selected = model.ownDesign == own,
    )

    fun publicState(model: AppModel) = GuideMark("Public state", "What the SDK reports about the conversation, for developers.") { model.openPublicState() }

    // ── the store ───────────────────────────────────────────────────────────

    /** The wallet's chip: the balance to read, and its details behind it. */
    fun wallet(model: AppModel, view: Storefront.View): GuideMark? = view.wallet?.row?.let { row ->
        GuideMark("Wallet", "The balance. Opens the wallet's details.", route = itemRoute(row, model.pack), reads = row.price) { model.openItem(row) }
    }

    fun week(days: List<Storefront.Day>) = GuideMark(
        "This week's deliveries",
        reads = days.firstOrNull { it.next }?.let { "${it.weekday} ${it.date.dayOfMonth}: " + if (it.nothing) "no delivery" else "the next delivery" },
    )

    /** What comes next and what it costs. */
    fun basket(store: UseCasePack.Store, view: Storefront.View) = GuideMark(
        store.basketTitle,
        store.basketNote,
        reads = if (view.nothingComing) "Nothing is coming."
        else listOfNotNull(
            view.total?.let { "Total $it" },
            view.basket.joinToString(", ") { line -> line.row.title + (line.row.price?.let { " $it" } ?: "") },
            view.notComing.takeIf { it.isNotEmpty() }?.joinToString(", ", prefix = "Not coming: ") { it.row.title },
        ).joinToString(". "),
    )

    fun edit(model: AppModel) = link(model, "Edit", DemoScreen.ITEMS, "Changes what is coming, on ${model.pack?.items?.title}.")

    fun categories(store: UseCasePack.Store, shown: List<UseCasePack.Store.Category>, chosen: String?, onChoose: (String?) -> Unit) = GuideMark(
        store.addOnsTitle,
        "The kind of add-ons to show.",
        choice = GuideMark.Choice(listOf(ALL) + shown.map { it.label }, shown.firstOrNull { it.id == chosen }?.label ?: ALL) { label ->
            onChoose(shown.firstOrNull { it.label == label }?.id)
        },
    )

    /** An add-on's button on Home: "Add Fresh paneer, 200 g" with its price, or "Remove …" while it is in the basket. */
    fun addOn(model: AppModel, pack: UseCasePack, line: Storefront.Line): GuideMark? {
        val action = Storefront.addOnButton(line, pack) ?: return null
        val verb = if (action.name == pack.store?.roles?.remove) "Remove" else "Add"
        return GuideMark("$verb ${line.row.title}", reads = words(line.row.price, line.status)) { model.press(action, line.row) }
    }

    fun banner(model: AppModel, banner: UseCasePack.Store.Banner) = GuideMark(
        banner.title,
        banner.body,
        route = DemoScreen.parse(banner.target, model.pack)?.let { route(it, model.pack) },
    ) { model.openTarget(banner.target) }

    fun seeCalls(model: AppModel) = link(model, "See calls", DemoScreen.CALLS)

    /** The wallet itself: the balance, what it covers and the rest of its card. */
    fun balance(wallet: Storefront.Line) = GuideMark(
        "Balance",
        reads = words(wallet.row.price ?: wallet.row.subtitle, wallet.status, *facts(wallet.row.fields.filter { it.name != "balance" })),
    )

    fun topUp(amount: String) = personOnly("+ $amount", "Adds $amount to the wallet: a payment.")

    // ── the list (deliveries, cards, medicines) ─────────────────────────────

    /** A row: a tap opens it in place, and what it shows may be read. */
    fun row(model: AppModel, row: UseCasePack.Row, open: Boolean) = GuideMark(
        row.title,
        if (open) "Its details are showing." else "A tap shows its details.",
        selected = model.expandedRowId == row.id,
        reads = words(row.subtitle, model.items?.statusOf(row), *facts(if (open) row.fields else emptyList())),
    ) { model.toggleExpanded(row) }

    /** A row's button, with the row's name: "Pause: Fresh curd, 400 g". */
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

    // ── Help ────────────────────────────────────────────────────────────────

    fun starter(text: String, agentName: String) = personOnly("Ask “$text”", "Asks $agentName this, in its chat.")

    // ── Memory and Profile ──────────────────────────────────────────────────

    fun memorySwitch(model: AppModel) = GuideMark(
        "Let ${model.agentName} remember our conversations",
        "From the next conversation on.",
        switch = GuideMark.Switch(model.memoryOn) { model.setMemory(it) },
    )

    fun remembers(model: AppModel) = link(model, "What ${model.agentName} remembers", DemoScreen.MEMORY)
    fun erase(model: AppModel) = personOnly("Erase everything ${model.agentName} remembers", "It cannot be undone.")
    fun eraseNow() = personOnly("Erase", "Erases everything remembered.")
    fun keepMemory(onKeep: () -> Unit) = GuideMark("Keep", "Closes this and erases nothing.", onTap = onKeep)

    /** Preferences: the form the agent fills in one go, a choice, a text and Save. */
    fun bestTime(chosen: String, onChoose: (String) -> Unit) =
        GuideMark("Best time to call", choice = GuideMark.Choice(Preferences.TIMES, chosen, onChoose))
    fun callMe(model: AppModel, text: String, onText: (String) -> Unit) =
        GuideMark("What should ${model.agentName} call you?", field = GuideMark.Field(text, onText = onText))
    fun savePreferences(saved: Boolean, onSave: () -> Unit) = GuideMark("Save preferences", reads = "Saved.".takeIf { saved }, onTap = onSave)

    fun signOut() = personOnly("Sign out", "Ends the conversation and signs this phone out.")

    // ── booking drawn by the app ("Your own design") ────────────────────────

    fun bookingDay(model: AppModel, booking: OwnBooking, today: LocalDate): GuideMark {
        val days = booking.days.filter { it.slotCount > 0 }.map { it.date }
        return GuideMark("Day", choice = GuideMark.Choice(days.map { OwnText.dayLabel(it, today) }, booking.day?.let { OwnText.dayLabel(it, today) }) { label ->
            days.firstOrNull { OwnText.dayLabel(it, today) == label }?.let { model.pickBookingDay(it) }
        })
    }

    fun bookingHour(hours: List<Int>, chosen: Int?, onChoose: (Int) -> Unit) = GuideMark(
        "Hour",
        choice = GuideMark.Choice(hours.map { OwnText.hourLabel(it) }, chosen?.let { OwnText.hourLabel(it) }) { label ->
            hours.firstOrNull { OwnText.hourLabel(it) == label }?.let(onChoose)
        },
    )

    fun bookingTime(model: AppModel, times: List<Instant>, chosen: Instant?, zone: TimeZone) = GuideMark(
        "Time",
        choice = GuideMark.Choice(times.map { OwnText.slotLabel(it, zone) }, chosen?.let { OwnText.slotLabel(it, zone) }) { label ->
            times.firstOrNull { OwnText.slotLabel(it, zone) == label }?.let { model.pickBookingSlot(it) }
        },
    )

    fun bookingReason(model: AppModel, booking: OwnBooking) =
        GuideMark("What's it about?", field = GuideMark.Field(booking.reason) { model.setBookingReason(it) })

    fun bookNow(model: AppModel, booking: OwnBooking, label: String) = GuideMark(label, enabled = booking.canBook) { model.bookOwn() }

    // ── words ───────────────────────────────────────────────────────────────

    private const val ALL = "All"

    private fun callTime(call: AgentCall) = DemoFormat.time(call.call.at, nowMs())

    private fun facts(fields: List<UseCasePack.Field>): Array<String> = fields.map { "${it.label}: ${it.value}" }.toTypedArray()

    private fun words(vararg parts: String?): String? = parts.filterNot { it.isNullOrBlank() }.joinToString(" · ").ifEmpty { null }
}

/**
 * The Journey's screens (ui/journey), marked the same way. Its chats are screens of their own, with nothing under them:
 * the agent opens another screen by its name, and the chat waits.
 */
object JourneyMarks {
    fun menu(onOpen: () -> Unit) = GuideMark("Menu", "The app's screens: Today, My plan, Progress, Account.", onTap = onOpen)

    /** A line of the menu. */
    fun menuItem(journey: JourneyModel, route: JourneyRoute, onOpen: () -> Unit) = GuideMark(
        journey.screenName(route),
        route = "/" + route.name.lowercase(),
        role = GraineGuideRole.MENUITEM,
        selected = journey.route == route,
        onTap = onOpen,
    )

    fun logOut() = theirs("Log out", "Ends the conversation and signs this phone out.")
    fun callCoach(journey: JourneyModel) = GuideMarks.call(journey.journey.agents.coach.name, "Call ${journey.journey.agents.coach.name}")

    /** The plan card in the coach's chat. */
    fun openPlan(journey: JourneyModel) = GuideMark(journey.journey.plan.ready.open, route = "/week") { journey.go(JourneyRoute.WEEK) }

    // ── Today ───────────────────────────────────────────────────────────────

    fun doneToday(count: JourneyStats.Count) = GuideMark("Done today", reads = "${count.done} of ${count.of}")
    fun streak(days: Int) = GuideMark("Day streak", reads = "$days")

    /** The day's counter ("Water"): where it stands, and a step less or more. */
    fun tracker(label: String, figure: String) = GuideMark(label, reads = figure)
    fun trackerStep(journey: JourneyModel, label: String, steps: Int) =
        GuideMark((if (steps < 0) "Less: " else "More: ") + label) { journey.addToTracker(steps) }

    fun upNext(journey: JourneyModel, item: PlanItem, at: String) = GuideMark(journey.journey.today.upNext, reads = "${item.title}, $at")

    /** One timed item of the plan: "8:00 am · Vegetable poha". */
    fun item(journey: JourneyModel, day: Weekday, item: PlanItem) =
        GuideMark(itemName(item), "${journey.journey.plan.kindLabel(item.kind)}. A tap shows why it fits, its details and its swaps.") {
            journey.openItem(ItemRef(day, item.time))
        }

    fun itemDone(item: PlanItem, done: Boolean, onDone: (Boolean) -> Unit) = GuideMark(
        "Done: ${itemName(item)}",
        role = GraineGuideRole.CHECKBOX,
        switch = GuideMark.Switch(done, onDone),
    )

    // ── My plan, and one item ───────────────────────────────────────────────

    fun targets(title: String, figures: List<Pair<String, String>>) = GuideMark(title, reads = figures.joinToString(", ") { (label, figure) -> "$label $figure" })

    fun day(journey: JourneyModel) = GuideMark("Day", choice = GuideMark.Choice(Weekday.entries.map { it.label }, journey.weekDay.label) { label ->
        Weekday.entries.firstOrNull { it.label == label }?.let { journey.showDay(it) }
    })

    fun sharePreview(journey: JourneyModel) =
        GuideMark(journey.journey.plan.shareTitle, "Shows the plan as it would be shared. Nothing is sent.") { journey.openShare(true) }
    fun shareNow() = theirs("Share", "Sends the plan out of the app.")

    /** Why the item fits, or what is in it. */
    fun about(title: String, words: String) = GuideMark(title, reads = words)

    fun swaps(journey: JourneyModel, item: PlanItem, chosen: String?, onChoose: (String) -> Unit) =
        GuideMark(journey.journey.plan.item.swaps, "What to have instead.", choice = GuideMark.Choice(item.swaps, chosen, onChoose))

    fun useSwap(journey: JourneyModel, chosen: String?, onUse: () -> Unit) =
        GuideMark(journey.journey.plan.item.useSwap, "Changes the plan to the swap chosen.", enabled = chosen != null, onTap = onUse)

    // ── Progress and Account ────────────────────────────────────────────────

    fun followed(title: String, week: JourneyStats.Count) =
        GuideMark(title, reads = (week.percent?.let { "$it%, " } ?: "") + "${week.done} of ${week.of} in the last 7 days")

    /** A figure about the person's body: the agent types the one they say, and never reads one. */
    fun measure(label: String, text: String, onText: (String) -> Unit) =
        GuideMark("$label today", field = GuideMark.Field(text, private = true, onText = onText))
    fun logMeasure(onLog: () -> Unit) = GuideMark("Log", onTap = onLog)

    fun weekly(journey: JourneyModel): GuideMark {
        val p = journey.journey.progress
        return GuideMark(p.weeklyQuestion, "From 1, “${p.weeklyLabels.first()}”, to 5, “${p.weeklyLabels.last()}”.", choice = GuideMark.Choice((1..5).map { "$it" }, journey.weeklyScore?.toString()) { score ->
            score.toIntOrNull()?.let { journey.weeklyCheckIn(it) }
        })
    }

    fun language(journey: JourneyModel): GuideMark {
        val options = journey.journey.onboarding.language.options
        return GuideMark("Language", "The agents speak it from their next conversation.", choice = GuideMark.Choice(options.map { it.label }, options.firstOrNull { it.id == journey.profile.languageId }?.label) { label ->
            options.firstOrNull { it.label == label }?.let { journey.changeLanguage(it.id) }
        })
    }

    fun reminders(journey: JourneyModel) = GuideMark("Check-in reminders", switch = GuideMark.Switch(journey.settings.reminders) { journey.setReminders(it) })

    fun quietFrom(journey: JourneyModel, starts: List<String>) = hours("Quiet hours from", starts, journey.settings.quietStart) { journey.setQuietHours(it, journey.settings.quietEnd) }
    fun quietTo(journey: JourneyModel, ends: List<String>) = hours("Quiet hours to", ends, journey.settings.quietEnd) { journey.setQuietHours(journey.settings.quietStart, it) }

    private fun hours(name: String, times: List<String>, chosen: String, onChoose: (String) -> Unit) =
        GuideMark(name, choice = GuideMark.Choice(times.map { JourneyTime.spoken(it) }, JourneyTime.spoken(chosen)) { label ->
            times.firstOrNull { JourneyTime.spoken(it) == label }?.let(onChoose)
        })

    fun download() = theirs("Download my data", "Puts the person's data in a file to send out of the app.")
    fun deleteAccount() = theirs("Delete account", "Erases the account, what is remembered and the plan.")
    fun deleteNow() = theirs("Delete", "Deletes the account. It cannot be undone.")

    /** The question's "Cancel": it closes it. The agent only points at it, as at everything called Cancel. */
    fun keepAccount() = theirs("Cancel", "Closes this and deletes nothing.")

    private fun theirs(name: String, description: String) = GuideMark(name, "$description Only the person taps it.", personOnly = true)

    private fun itemName(item: PlanItem) = "${JourneyTime.spoken(item.time)} · ${item.title}"
}
