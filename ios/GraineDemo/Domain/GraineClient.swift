import GraineInApp
import SwiftUI

/// What the SDK reported about a native call.
struct CallEvent: Equatable {
    let callId: String
    /// incoming, answered, declined, missed, ended or failed.
    let event: String
    let detail: String?
    /// Which of the app's agents the call is with, when known.
    let agent: DemoAgent?

    init(callId: String, event: String, detail: String?, agent: DemoAgent? = nil) {
        self.callId = callId
        self.event = event
        self.detail = detail
        self.agent = agent
    }
}

/**
 * EVERYTHING THE APP ASKS OF THE GRAINE SDK. The scheduling and memory types
 * are the SDK's own (`GraineScheduledCall`, `GraineMemory`,
 * `GraineServiceError`): booking — the sheet, its rules and its checks — and
 * status logic live in the SDK, and the app only presents them.
 *
 * Two agents: what belongs to one agent (its chat, voice, calls, actions and
 * scheduled calls) takes `agent`; what the SDK shares between them (who the
 * person is, the memory choice, the screen) does not. The real implementation
 * is `GraineService`; the tests use a fake. Main thread.
 */
@MainActor
protocol GraineClient: AnyObject {
    /// The agents configured: the main one always, the help desk when its key is set.
    var agents: [DemoAgent] { get }

    // Who the user is, and memory (shared by every agent)
    func identify(_ traits: [String: String]?, memory: Bool?)
    /// The agents' prompt {variables} — what an API call sends as `variables` — set through the SDK, for every
    /// agent: merged into each chat, voice session and call from now on; nil under a key removes it.
    func setVariables(_ values: [String: String?])
    func setMemory(_ enabled: Bool)
    var memoryChoice: Bool { get }
    var installId: String { get }
    /// How many memories were deleted (the main agent's memory).
    func forgetMemory() async throws -> Int
    /// What the main agent remembers about the signed-in user, newest first.
    func memories() async throws -> [GraineMemory]
    /// The main agent's memory switch, from its session. Nil until the session has said.
    var agentMemoryEnabled: Bool? { get }

    // Screen context (shared) and actions (per agent)
    func setScreen(_ context: DemoScreenContext?)
    func registerAction(_ name: String, agent: DemoAgent, handler: @escaping @MainActor ([String: Any]) -> DemoActionResult)
    func unregisterActions()

    // The page guide: the agent shows the person round this app's own screens (GuideMarks), for every agent
    /// `open`: the app's router, given a route or a screen's name, answering whether it opened one. `mayDo`: the app's
    /// say before everything the guide does, by the action's name and the mark's. `stepAside`: the app's own chat folds
    /// while something is shown.
    func useGuide(
        open: @escaping @MainActor (String) -> Bool,
        mayDo: @escaping @MainActor (_ action: String, _ name: String?) -> Bool,
        stepAside: @escaping @MainActor () -> Void
    )

    // Scheduled calls, per agent
    /// The agent can be booked from the app now (the SDK's `bookingAvailable`). Read again after sign-in and when a session arrives.
    func bookingAvailable(_ agent: DemoAgent) -> Bool
    /// The SDK's booking sheet for the agent, its "What's it about?" starting with `reason`: the call booked, or nil when closed without booking.
    func presentBooking(reason: String?, agent: DemoAgent) async -> GraineScheduledCall?
    func scheduledCalls(agent: DemoAgent) async throws -> [GraineScheduledCall]
    /// The call's status afterwards (cancelled).
    func cancelScheduledCall(id: String, agent: DemoAgent) async throws -> GraineCallStatus

    // Voice in the bar, chat, and native calls, per agent
    func attachVoiceEngine()
    func startVoice(agent: DemoAgent)
    func endVoice()
    /// Send a message in that agent's chat (it connects when it is opened).
    func sendChatMessage(_ text: String, agent: DemoAgent)
    /// The name a ringing call shows when the push names none.
    func setCallName(_ name: String)
    /// The call's id, or nil when another call is live.
    func startNativeCall(reason: String, variables: [String: String], agent: DemoAgent) -> String?

    // Past sessions: the signed-in user's earlier sessions with an agent, newest first, and one session's transcript
    /// The list as the SDK holds it now (`chat.pastSessions`): the sessions loaded so far, loading, more to load, the last error.
    func pastSessions(agent: DemoAgent) -> PastSessionsState
    /// Load the first page again (`chat.refreshPastSessions()`).
    func refreshPastSessions(agent: DemoAgent)
    /// Load the next page (`chat.loadMorePastSessions()`).
    func loadMorePastSessions(agent: DemoAgent)
    /// One session's lines, oldest first (`chat.sessionTranscript(id:)`); `notFound` for one that is not this user's.
    func sessionTranscript(id: String, agent: DemoAgent) async throws -> SessionTranscript

    // What the SDK reports
    var onSessionReady: (@MainActor () -> Void)? { get set }
    var onCallEvent: (@MainActor (CallEvent) -> Void)? { get set }
    var onCallScreenChange: (@MainActor (Bool) -> Void)? { get set }
    /// An agent's past sessions changed (loading, a page arrived, a refusal, or another user signed in).
    var onPastSessions: (@MainActor (DemoAgent, PastSessionsState) -> Void)? { get set }

    // The SDK's own views
    func chatView(agent: DemoAgent, onClose: @escaping () -> Void) -> AnyView
    func voiceBar(agent: DemoAgent, name: String, bottomInset: CGFloat, onClose: @escaping () -> Void) -> AnyView
    func callScreen() -> AnyView

    // The agent's face (Avatar)
    /// Whether the app shows the agent's face: its own avatar view over the voice bar, and the SDK's call screen.
    func setFaceShown(_ on: Bool)
    /// The face's state as the SDK reports it, now and on every change.
    func watchAvatar(_ onChange: @escaping @MainActor (DemoAvatar) -> Void)
    /// Where the face is drawn: the SDK's avatar view.
    func avatarView() -> AnyView
}

/// A client without the page guide or the face (the offline demo, the tests' fake): calls stay voice only.
extension GraineClient {
    func useGuide(
        open: @escaping @MainActor (String) -> Bool,
        mayDo: @escaping @MainActor (_ action: String, _ name: String?) -> Bool,
        stepAside: @escaping @MainActor () -> Void
    ) {}
    func setFaceShown(_ on: Bool) {}
    func watchAvatar(_ onChange: @escaping @MainActor (DemoAvatar) -> Void) {}
    func avatarView() -> AnyView { AnyView(EmptyView()) }
}

extension GraineMemory {
    /// When it was last learned or changed.
    var when: Date? { updatedAt ?? createdAt }
}
