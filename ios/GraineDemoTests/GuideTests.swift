import GraineInApp
import SwiftUI
import XCTest
@testable import GraineDemo

/**
 * THE PAGE GUIDE'S MARKS (Screens/GuideMarks.swift), screen by screen, for every pack the app ships and every person in
 * it: each has a name of its own, what the agent does with one is what the app's own control does, and what only the
 * person does stays theirs. Then the app's side of the guide: its router, its say, and the chat that moves aside.
 */
@MainActor
final class GuideTests: XCTestCase {
    private let packs = UseCasePacks.load()

    // MARK: - The app, signed in

    private struct Tour {
        let model: AppModel
        let fake: FakeGraineClient
    }

    private func tour(_ pack: UseCasePack, _ user: UseCasePack.User? = nil) async -> Tour {
        let fake = FakeGraineClient()
        fake.agents = [.main, .help]
        fake.memoriesResult = .success([GraineMemory(id: "m1", text: "Allergic to peanuts, lives on Hill Road")])
        fake.listResults[.main] = .success([GraineScheduledCall(id: "c1", at: TestClock.at(18), status: .scheduled, source: .app)])
        fake.listResults[.help] = .success([GraineScheduledCall(id: "c2", at: TestClock.at(11, day: 15), status: .scheduled, source: .app)])
        let defaults = TestClock.defaults()
        defaults.set(pack.id, forKey: UseCasePacks.choiceKey)
        let model = AppModel(
            graine: fake, config: AppConfig(baseURL: "https://www.graine.ai", publishableKey: "pk_test_x"),
            packs: packs, defaults: defaults, calendar: TestClock.calendar, now: { TestClock.at(12) }
        )
        model.signIn(user ?? pack.users[0], memory: true)
        await model.refreshCalls()
        await model.refreshMemories()
        return Tour(model: model, fake: fake)
    }

    /// One screen: how the person gets there, and what is marked on it besides the tabs.
    private struct Screen {
        let name: String
        let open: (AppModel) -> Void
        let marks: (AppModel) -> [GuideMark]
    }

    private func home(_ m: AppModel) -> [GuideMark] {
        let agent = m.name(of: .main)
        return [
            GuideMarks.profile(m), GuideMarks.memoryChip(m), GuideMarks.talk(agent), GuideMarks.chat(agent), GuideMarks.call(agent),
            GuideMarks.face(m), GuideMarks.nextCall(m), GuideMarks.book(m, .main),
        ] + m.pack!.home.cards.map { GuideMarks.homeCard(m, $0) }
    }

    private func screens(_ m: AppModel) -> [Screen] {
        let state = m.items!
        return [
            Screen(name: "Home", open: { $0.open(.home) }, marks: home),
            Screen(name: "Calls", open: { $0.open(.calls) }) { app in
                [GuideMarks.book(app, .main), GuideMarks.upcoming(app), GuideMarks.callActivity(app)] + app.upcomingCalls.map(GuideMarks.cancelCall)
            },
            Screen(name: "Call activity", open: { $0.open(.callLog) }) { _ in [GuideMarks.clearCallActivity()] },
            Screen(name: "Help", open: { $0.open(.help) }) { app in
                let desk = app.name(of: .help)
                return [GuideMarks.talk(desk), GuideMarks.chat(desk), GuideMarks.call(desk), GuideMarks.book(app, .help)]
                    + app.profile(.help)!.starters.map { GuideMarks.starter($0, desk) }
            },
            Screen(name: "Memory", open: { $0.open(.memory) }) { [GuideMarks.memorySwitch($0), GuideMarks.erase($0)] },
            Screen(name: "Profile", open: { $0.open(.profile) }) {
                [GuideMarks.memorySwitch($0), GuideMarks.remembers($0), GuideMarks.erase($0), GuideMarks.callActivity($0), GuideMarks.signOut()]
            },
            Screen(name: "A chat moved aside", open: { $0.openChat(.main); $0.stepAside() }) { self.home($0) + [GuideMarks.backToChat($0)] },
        ] + state.rows.map { row in
            Screen(name: "\(m.pack!.items.title): \(row.title)", open: { $0.open(.items); $0.expandedRowId = row.id }) { app in
                app.items!.rows.map { GuideMarks.row(app, $0) } + app.items!.buttons(for: row, pack: app.pack!).map { GuideMarks.rowAction(app, $0, row) }
            }
        }
    }

    private func all(_ screen: Screen, _ m: AppModel) -> [GuideMark] {
        screen.marks(m) + DemoTab.allCases.map { GuideMarks.tab(m, $0) }
    }

    /// Everything a mark can do, as the action the agent asks for and what the app runs.
    private func handlers(_ mark: GuideMark) -> [(String, () -> Void)] {
        var out: [(String, () -> Void)] = []
        if let tap = mark.onTap { out.append(("page_click", tap)) }
        if let isOn = mark.isOn { out.append(("page_select", { isOn.wrappedValue.toggle() })) }
        return out
    }

    /// Let what a tap started (booking) finish.
    private func settle() async {
        for _ in 0..<20 { await Task.yield() }
    }

    // MARK: - Every screen of every pack

    func testEveryNameOnAScreenIsItsOwn() async {
        for pack in packs {
            for user in pack.users {
                let m = await tour(pack, user).model
                for screen in screens(m) {
                    screen.open(m)
                    let marks = all(screen, m)
                    let names = marks.map { $0.name.lowercased() }
                    XCTAssertEqual(Set(names).count, names.count, "\(pack.id), \(user.id), \(screen.name): \(names.sorted())")
                    XCTAssertTrue(marks.allSatisfy { !$0.name.isEmpty && $0.name.count <= 80 && ($0.description?.count ?? 0) <= 160 }, "\(pack.id), \(screen.name): what the SDK would cut")
                    XCTAssertLessThanOrEqual(marks.count, 80, "\(pack.id), \(screen.name): at most 80 are sent")
                }
            }
        }
    }

    func testAMarkDoesSomethingReadsSomethingOrIsThePersonsToTap() async {
        for pack in packs {
            let m = await tour(pack).model
            for screen in screens(m) {
                screen.open(m)
                for mark in all(screen, m) {
                    let at = "\(pack.id), \(screen.name), \(mark.name)"
                    if mark.personOnly {
                        XCTAssertTrue(handlers(mark).isEmpty, "\(at): nothing the agent could run")
                        XCTAssertTrue(mark.description?.hasSuffix("Only the person taps it.") == true, "\(at): and it is told so")
                    } else {
                        XCTAssertTrue(!handlers(mark).isEmpty || mark.reads != nil, "\(at): a control without its function")
                    }
                    for (action, _) in handlers(mark) { XCTAssertTrue(GuideMarks.mayDo(action, mark.name), "\(at): the app's own say lets it") }
                }
            }
        }
    }

    /// What can be seen of the app, and of what it asked the SDK.
    private func seen(_ t: Tour) -> String {
        let m = t.model
        return [
            "\(m.visibleScreen)", "\(m.tab)", "\(m.homePath)", "\(m.callsPath)", m.expandedRowId ?? "", "\(m.memoryOn)", "\(m.faceOn)",
            "\(String(describing: m.chatAgent))", "\(String(describing: m.chatAside))", m.notice ?? "",
            m.items!.rows.map { m.items!.status(of: $0) ?? "" }.joined(separator: ","), "\(t.fake.bookingSheets.count)", "\(t.fake.memorySets)",
        ].joined(separator: "|")
    }

    func testWhatTheAgentDoesWithAMarkTheAppDoes() async {
        var ran = 0
        for pack in packs {
            let first = await tour(pack).model
            for s in screens(first).indices {
                let screen = screens(first)[s]
                screen.open(first)
                for i in all(screen, first).indices {
                    let t = await tour(pack)
                    let screen = screens(t.model)[s]
                    screen.open(t.model)
                    let mark = all(screen, t.model)[i]
                    // The screen that is open already: there is nothing to change.
                    if mark.route == "/" + t.model.visibleScreen.contextName(pack) { continue }
                    for (action, does) in handlers(mark) {
                        let before = seen(t)
                        does()
                        await settle()
                        XCTAssertNotEqual(before, seen(t), "\(pack.id), \(screen.name): \(action) on \(mark.name) changes nothing")
                        ran += 1
                    }
                }
            }
        }
        XCTAssertGreaterThan(ran, 150)
    }

    func testARowsWordsAndButtonAreWhatTheScreenShows() async throws {
        let bank = try XCTUnwrap(packs.first { $0.id == "banking-support" })
        let t = await tour(bank)
        let screen = try XCTUnwrap(screens(t.model).first { $0.name == "Cards: Platinum debit card ···· 4821" })
        screen.open(t.model)
        let card = try XCTUnwrap(screen.marks(t.model).first { $0.name == "Platinum debit card ···· 4821" })
        XCTAssertTrue(card.selected)
        XCTAssertTrue(try XCTUnwrap(card.reads).contains("Daily limit: ₹2,00,000"), card.reads ?? "")
        let freeze = try XCTUnwrap(screen.marks(t.model).first { $0.name == "Freeze card: Platinum debit card ···· 4821" })
        freeze.onTap?()
        XCTAssertNotNil(screen.marks(t.model).first { $0.name.hasPrefix("Unfreeze") }, "the same button the person sees changes the same way")
    }

    // MARK: - What only the person does

    func testTheAppNeverLetsTheGuideEraseCancelPayOrSignOut() {
        let theirs = ["Erase everything Asha remembers", "Erase", "Cancel: Today, 6:00 pm", "Cancel call", "Clear", " sign out ", "Pay ₹260", "Top up", "Delete"]
        for name in theirs {
            for action in ["page_click", "page_fill", "page_select"] { XCTAssertFalse(GuideMarks.mayDo(action, name), "\(action) on \(name)") }
            for action in ["page_point", "page_highlight", "page_scroll", "page_read", "page_steps"] {
                XCTAssertTrue(GuideMarks.mayDo(action, name), "\(action) on \(name): it may always show it")
            }
        }
        XCTAssertFalse(GuideMarks.mayDo("page_click", nil), "nothing the app knows")
        XCTAssertTrue(GuideMarks.mayDo("page_navigate", nil))
        for fine in ["Clearance", "Payments", "Calls", "Mark as taken: Metformin 500 mg"] { XCTAssertTrue(GuideMarks.mayDo("page_click", fine), fine) }
    }

    func testAConversationOrACallNeverStartsWithoutThePersonsTap() async {
        for pack in packs {
            let t = await tour(pack)
            for screen in screens(t.model) {
                screen.open(t.model)
                for mark in screen.marks(t.model) where !mark.name.hasPrefix("Back to the chat") {
                    for (_, does) in handlers(mark) { does() }
                }
                await settle()
            }
            XCTAssertTrue(t.fake.voiceStarts.isEmpty && t.fake.nativeCalls.isEmpty && t.fake.chatMessages.isEmpty, pack.id)
            XCTAssertNil(t.model.chatAgent)
            XCTAssertNotNil(t.model.user, "\(pack.id): and nobody was signed out")
            XCTAssertEqual(t.fake.forgetCount, 0)
        }
    }

    // MARK: - The router, the say and the chat that moves aside

    func testTheRouterOpensAScreenByItsRouteOrItsNameAndNeverTheChat() async throws {
        let t = await tour(packs[0])
        let guide = try XCTUnwrap(t.fake.guide, "the SDK is given the app's own")
        let ways: [(String, DemoScreen)] = [
            ("/medicines", .items), ("Medicines", .items), ("calls", .calls), ("Check-in calls", .calls), ("/call_log", .callLog), ("Call activity", .callLog),
            ("/memory", .memory), (" Profile ", .profile), ("/help", .help), ("/home/", .home), ("Today", .home),
        ]
        for (to, screen) in ways {
            XCTAssertTrue(guide.open(to), to)
            XCTAssertEqual(t.model.visibleScreen, screen, to)
        }
        for no in ["/chat", "Asha", "/sign_in", "/orders", "", "https://example.com/memory"] {
            XCTAssertFalse(guide.open(no), no)
            XCTAssertEqual(t.model.visibleScreen, .home, no)
        }
        t.model.signOut()
        XCTAssertFalse(guide.open("/memory"), "nobody is signed in")
    }

    func testTheChatFoldsWhileSomethingIsShownAndIsOneTapAway() async throws {
        let t = await tour(packs[0])
        let guide = try XCTUnwrap(t.fake.guide)
        guide.stepAside()
        XCTAssertNil(t.model.chatAside, "no chat to fold")
        t.model.openChat(.help)
        guide.stepAside()
        XCTAssertNil(t.model.chatAgent)
        XCTAssertEqual(t.model.chatAside, .help)
        XCTAssertTrue(guide.open("/medicines"))
        XCTAssertEqual(t.model.chatAside, .help, "still one tap away on the next screen")
        t.model.backToChat()
        XCTAssertEqual(t.model.chatAgent, .help)
        XCTAssertNil(t.model.chatAside)
        guide.stepAside()
        t.model.talk()
        XCTAssertNil(t.model.chatAside, "a Talk ends it: there is no chat to go back to")
    }

    func testNothingIsDoneUnderACallAndTheFaceMakesRoom() async throws {
        let t = await tour(packs[0])
        let guide = try XCTUnwrap(t.fake.guide)
        t.model.setFace(true)
        t.fake.face?(DemoAvatar(phase: .live, reason: nil))
        t.model.talk()
        XCTAssertTrue(t.model.faceOverBar)
        XCTAssertTrue(guide.mayDo("page_read", "Next scheduled call"))
        XCTAssertTrue(t.model.faceOverBar, "reading covers nothing")
        XCTAssertFalse(guide.mayDo("page_click", "Sign out"))
        XCTAssertTrue(t.model.faceOverBar, "nor does a no")
        XCTAssertTrue(guide.mayDo("page_highlight", "Next scheduled call"))
        XCTAssertFalse(t.model.faceOverBar, "the person sees what is shown")
        t.model.talk()
        XCTAssertTrue(t.model.faceOverBar, "back at the next Talk")

        t.fake.onCallScreenChange?(true)
        XCTAssertTrue(t.model.guideCovered)
        for action in ["page_highlight", "page_click", "page_navigate"] { XCTAssertFalse(guide.mayDo(action, "Medicines"), action) }
        t.fake.onCallScreenChange?(false)
        XCTAssertTrue(guide.mayDo("page_click", "Medicines"))
        t.model.openPastSessions(.main)
        XCTAssertTrue(t.model.guideCovered, "earlier conversations are drawn over the tabs")
    }
}
