import GraineInApp
import SwiftUI
import UIKit

/*
 * THE PAGE GUIDE'S MARKS — all the agent may see, show and use on this app's screens while a conversation is open
 * (SDK 0.16.0; in the dashboard: Embed & Widgets → Page guide → In your apps). Every one is in this file. A screen puts
 * one on its control, beside the control's own action:
 *
 *     Button("Call activity") { model.open(.callLog) }.guide(GuideMarks.callActivity(model))
 *
 * Four rules, for your own app too:
 *
 *  1. A mark's name is what the person reads on the control, and nothing else on the screen has the same one.
 *  2. What the agent does with a mark is the function the control itself runs, never a second way to do it.
 *  3. What only the person does has no function here (`GuideMark.personOnly`): starting a conversation or a call,
 *     cancelling one, erasing, signing out. The agent shows where it is and asks them to tap. `GuideMarks.mayDo` is the
 *     second lock on what can't be taken back, asked before everything the agent does.
 *  4. What the agent should never see stands under `.graineGuidePrivate()`: who the person is, what is remembered,
 *     conversations. Nothing in there is listed, marked or not.
 *
 * Left out on purpose: the buttons that ask the agent something (the person is talking to it already), and signing in.
 *
 * The app's router and the chat that moves aside are in AppModel (guideOpens, stepAside); GraineService hands them to the
 * SDK (useGuide). GuideTests runs every mark of every screen.
 */

/// One control or figure as the page guide knows it. Without a function of its own, the agent only points at it.
struct GuideMark {
    /// What the person reads on it.
    var name: String
    /// What it is for, told to the agent only.
    var description: String?
    /// The screen it opens, as `AppModel.guideOpens` takes it.
    var route: String?
    /// What it is, when that doesn't follow from what it does.
    var role: GraineGuideRole?
    var enabled = true
    /// It is the one that is open.
    var selected = false
    /// The words the agent may read out: a status, the next call.
    var reads: String?
    /// Only the person does it: the agent shows where it is, and never does it for them.
    var personOnly = false
    /// A switch, on or off through the app's own setter.
    var isOn: Binding<Bool>?
    var onTap: (() -> Void)?
}

extension View {
    /// Marks this control for the page guide. Put it before any padding: the ring goes around what it is on.
    @ViewBuilder
    func guide(_ mark: GuideMark) -> some View {
        if let isOn = mark.isOn {
            graineTarget(mark.name, isOn: isOn, description: mark.description, disabled: !mark.enabled)
        } else {
            graineTarget(
                mark.name,
                role: mark.role ?? (mark.personOnly ? .button : nil),
                description: mark.description,
                route: mark.route,
                disabled: !mark.enabled,
                selected: mark.selected,
                readable: mark.reads != nil,
                text: mark.reads,
                onTap: mark.onTap
            )
        }
    }
}

@MainActor
enum GuideMarks {
    // MARK: - What only the person does

    private static let changes: Set<String> = ["page_click", "page_fill", "page_select"]
    private static let personsOwn = #"^(erase|delete|sign out|cancel|clear|pay|top up)\b"#

    /**
     * The app's say before everything the agent does (`GraineGuide.beforeAction`): it may always show, scroll, read and
     * open a screen, and never taps, types or chooses on something that erases, cancels, pays or signs out.
     */
    static func mayDo(_ action: String, _ name: String?) -> Bool {
        guard changes.contains(action) else { return true }
        guard let name = name?.trimmingCharacters(in: .whitespacesAndNewlines).lowercased(), !name.isEmpty else { return false }
        return name.range(of: personsOwn, options: .regularExpression) == nil
    }

    private static func personOnly(_ name: String, _ description: String) -> GuideMark {
        GuideMark(name: name, description: "\(description) Only the person taps it.", personOnly: true)
    }

    /// A conversation starts with a tap of the person's own, always.
    static func talk(_ agentName: String) -> GuideMark { personOnly("Talk", "Starts a voice conversation with \(agentName).") }
    static func chat(_ agentName: String, name: String = "Chat") -> GuideMark { personOnly(name, "Opens the chat with \(agentName).") }
    static func call(_ agentName: String) -> GuideMark { personOnly("Call", "Calls \(agentName), like a phone call.") }

    // MARK: - Around the app

    private static func route(_ screen: DemoScreen, _ pack: UseCasePack?) -> String { "/" + screen.contextName(pack) }

    private static func link(_ model: AppModel, _ name: String, _ screen: DemoScreen, _ description: String? = nil) -> GuideMark {
        GuideMark(name: name, description: description, route: route(screen, model.pack), onTap: { model.open(screen) })
    }

    /// A tab of the system's bar (`TabMarks` puts these on it).
    static func tab(_ model: AppModel, _ tab: DemoTab) -> GuideMark {
        var mark = link(model, tab.label(model.pack), tab.screen)
        mark.role = .tab
        mark.selected = model.tab == tab
        return mark
    }

    /// The chat that moved aside for the guide (`AppModel.stepAside`).
    static func backToChat(_ model: AppModel) -> GuideMark {
        GuideMark(name: "Back to the chat", onTap: { model.backToChat() })
    }

    static func profile(_ model: AppModel) -> GuideMark {
        link(model, "Profile", .profile, "Who is signed in, memory, call activity and signing out.")
    }

    // MARK: - Home

    static func memoryChip(_ model: AppModel) -> GuideMark {
        link(model, model.memoryStatus.label, .memory, "What \(model.agentName) remembers, and the switch for it.")
    }

    static func face(_ model: AppModel) -> GuideMark {
        GuideMark(
            name: "Show the agent's face",
            description: "In a voice conversation the face shows above the voice bar, and makes room when something is shown.",
            isOn: Binding(get: { model.faceOn }, set: { model.setFace($0) })
        )
    }

    /// The next booked call, with whom and how it stands.
    static func nextCall(_ model: AppModel) -> GuideMark {
        GuideMark(name: "Next scheduled call", reads: model.nextCall.map {
            "\(callTime($0)) with \(model.name(of: $0.agent)), \(CallText.label($0.call.status))"
        } ?? "No call booked.")
    }

    static func book(_ model: AppModel, _ agent: DemoAgent) -> GuideMark {
        GuideMark(
            name: model.pack?.bookLabel(agent) ?? "Book a call",
            description: "Opens booking: the person chooses the day and the time.",
            onTap: { Task { await model.book(agent) } }
        )
    }

    /// A home card opens its screen; one that opens the chat is the person's own.
    static func homeCard(_ model: AppModel, _ card: UseCasePack.HomeCard) -> GuideMark {
        guard let screen = DemoScreen.parse(card.target, pack: model.pack), screen != .chat else {
            return chat(model.agentName, name: card.title)
        }
        return GuideMark(name: card.title, description: card.body, route: route(screen, model.pack), onTap: { model.open(target: card.target) })
    }

    // MARK: - The list (deliveries, cards, medicines)

    /// A row: a tap opens it in place, and what it shows may be read.
    static func row(_ model: AppModel, _ row: UseCasePack.Row) -> GuideMark {
        let open = model.expandedRowId == row.id
        let shown = [row.subtitle, model.items?.status(of: row) ?? ""] + (open ? row.fields.map { "\($0.label): \($0.value)" } : [])
        return GuideMark(
            name: row.title,
            description: open ? "Its details are showing." : "A tap shows its details.",
            selected: open,
            reads: shown.filter { !$0.isEmpty }.joined(separator: " · "),
            onTap: { model.toggleExpanded(row) }
        )
    }

    /// A row's button, with the row's name: "Freeze card: Platinum debit card".
    static func rowAction(_ model: AppModel, _ action: UseCasePack.Action, _ row: UseCasePack.Row) -> GuideMark {
        GuideMark(name: "\(action.label): \(row.title)", onTap: { model.press(action, on: row) })
    }

    // MARK: - Calls

    static func upcoming(_ model: AppModel) -> GuideMark {
        let calls = model.upcomingCalls.map { "\(callTime($0)) with \(model.name(of: $0.agent))" }
        return GuideMark(name: "Upcoming", reads: calls.isEmpty ? "No upcoming calls." : calls.joined(separator: "; "))
    }

    static func cancelCall(_ call: AgentCall) -> GuideMark { personOnly("Cancel: \(callTime(call))", "Cancels this booked call.") }
    static func callActivity(_ model: AppModel) -> GuideMark { link(model, "Call activity", .callLog) }
    static func clearCallActivity() -> GuideMark { personOnly("Clear", "Empties the list of calls on this phone.") }

    private static func callTime(_ call: AgentCall) -> String { DemoFormat.time(call.call.at, now: Date()) }

    // MARK: - Help

    static func starter(_ text: String, _ agentName: String) -> GuideMark {
        personOnly("Ask “\(text)”", "Asks \(agentName) this, in its chat.")
    }

    // MARK: - Memory and Profile

    static func memorySwitch(_ model: AppModel) -> GuideMark {
        GuideMark(
            name: "Let \(model.agentName) remember our conversations",
            description: "From the next conversation on.",
            isOn: Binding(get: { model.memoryOn }, set: { model.setMemory($0) })
        )
    }

    static func remembers(_ model: AppModel) -> GuideMark { link(model, "What \(model.agentName) remembers", .memory) }

    static func erase(_ model: AppModel, enabled: Bool = true) -> GuideMark {
        var mark = personOnly("Erase everything \(model.agentName) remembers", "It cannot be undone.")
        mark.enabled = enabled
        return mark
    }

    static func signOut() -> GuideMark { personOnly("Sign out", "Ends the conversation and signs this phone out.") }
}

/**
 * The tab bar's marks. SwiftUI's tab items take no modifier, so the five are registered with the place of their buttons
 * on the system's bar, while the tabs are on screen.
 */
@MainActor
final class TabMarks: ObservableObject {
    private var marks: [GraineGuideMark] = []
    private weak var found: UITabBar?

    func add(_ model: AppModel) {
        remove()
        marks = DemoTab.allCases.enumerated().map { index, tab in
            let mark = GuideMarks.tab(model, tab)
            return GraineGuide.register(GraineGuideTarget(
                name: mark.name,
                role: mark.role,
                // The SDK asks all of these on the main thread.
                frame: { [weak self] in MainActor.assumeIsolated { self?.place(index) } },
                space: { [weak self] in MainActor.assumeIsolated { self?.bar } },
                shown: { [weak model] in MainActor.assumeIsolated { model.map { !$0.guideCovered } ?? false } },
                selected: { [weak model] in MainActor.assumeIsolated { model?.tab == tab } },
                route: mark.route,
                onTap: mark.onTap
            ))
        }
    }

    func remove() {
        marks.forEach { $0.remove() }
        marks = []
    }

    private var bar: UITabBar? {
        if let found, found.window != nil { return found }
        let windows = UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }.flatMap(\.windows)
        found = windows.lazy.compactMap { Self.views(in: $0).lazy.compactMap { $0 as? UITabBar }.first }.first
        return found
    }

    /// Where a tab is on the bar: its button's place, else its share of the bar's width.
    private func place(_ index: Int) -> CGRect? {
        guard let bar else { return nil }
        let count = DemoTab.allCases.count
        var places: [CGRect] = []
        for case let button as UIControl in Self.views(in: bar) where button.bounds.width > 0 {
            let place = button.convert(button.bounds, to: bar)
            if !places.contains(where: { abs($0.midX - place.midX) < 8 }) { places.append(place) }
        }
        if places.count == count { return places.sorted { $0.minX < $1.minX }[index] }
        let width = bar.bounds.width / CGFloat(count)
        return CGRect(x: width * CGFloat(index), y: 0, width: width, height: bar.bounds.height - bar.safeAreaInsets.bottom)
    }

    private static func views(in view: UIView) -> [UIView] {
        view.subviews.flatMap { [$0] + views(in: $0) }
    }
}
