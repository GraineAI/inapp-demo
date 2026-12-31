import SwiftUI

/**
 * The layers, bottom to top: the app (sign-in or the tabs), the chat, Past
 * sessions, the voice bar, a notice, and the call screen. Kept in one stack
 * rather than as modal covers so a call can always come up over the chat.
 * What the page guide may see of it is marked in GuideMarks.swift.
 */
struct RootView: View {
    @EnvironmentObject private var model: AppModel

    var body: some View {
        ZStack {
            Group {
                if model.pack == nil {
                    NoPacksView()
                } else if model.user == nil {
                    SignInView()
                } else {
                    MainTabs().graineGuidePrivate(model.guideCovered)
                }
            }

            if let agent = model.chatAgent {
                ChatScreen(agent: agent)
                    .id(agent)
                    .transition(.move(edge: .bottom))
                    .zIndex(1)
            }

            // Past sessions, over the chat it was opened from.
            if let agent = model.pastSessionsAgent {
                PastSessionsView(agent: agent)
                    .id(agent)
                    .transition(.move(edge: .bottom))
                    .zIndex(1.5)
            }

            if let agent = model.voiceAgent, !model.chatOpen {
                VStack {
                    Spacer()
                    model.graine.voiceBar(agent: agent, name: model.name(of: agent), bottomInset: VoiceBarPlace.bottom) { model.voiceBarClosed() }
                }
                .id(agent)
                .zIndex(2)
            }

            if model.faceOverBar {
                // The agent's face, above the voice bar, while a call in the bar has one.
                VStack {
                    Spacer()
                    model.graine.avatarView()
                        .frame(width: 200, height: 250)
                        .background(Color(.secondarySystemBackground))
                        .clipShape(RoundedRectangle(cornerRadius: 24, style: .continuous))
                        .shadow(radius: 8)
                        .padding(.bottom, 150)
                        .accessibilityIdentifier("agent_face")
                }
                .transition(.opacity)
                .zIndex(2.5)
            }

            if let notice = model.notice {
                VStack {
                    Spacer()
                    NoticeBanner(text: notice)
                        .padding(.bottom, model.voiceBarVisible ? VoiceBarPlace.top : 72)
                        .onTapGesture { model.notice = nil }
                }
                .transition(.opacity)
                .zIndex(3)
                .task(id: notice) {
                    try? await Task.sleep(nanoseconds: 4_000_000_000)
                    if model.notice == notice { model.notice = nil }
                }
            }

            if model.callScreenVisible {
                model.graine.callScreen()
                    .ignoresSafeArea()
                    .transition(.move(edge: .bottom))
                    .zIndex(4)
            }
        }
        .animation(.easeInOut(duration: 0.25), value: model.chatAgent)
        .animation(.easeInOut(duration: 0.25), value: model.pastSessionsAgent)
        .animation(.easeInOut(duration: 0.25), value: model.callScreenVisible)
        .animation(.easeInOut(duration: 0.2), value: model.notice)
        .animation(.easeInOut(duration: 0.25), value: model.faceOverBar)
        .onAppear {
            model.graine.attachVoiceEngine()
            OfflineDemo.run(model)
        }
    }
}

struct MainTabs: View {
    @EnvironmentObject private var model: AppModel
    @StateObject private var tabMarks = TabMarks()

    var body: some View {
        TabView(selection: $model.tab) {
            NavigationStack(path: $model.homePath) {
                HomeView().modifier(AboveTheTabs())
                    .navigationDestination(for: HomeRoute.self) { _ in ProfileView().modifier(AboveTheTabs()) }
            }
            .tabItem { Label(DemoTab.home.label(model.pack), systemImage: "house") }
            .tag(DemoTab.home)
            NavigationStack { ItemsView().modifier(AboveTheTabs()) }
                .tabItem { Label(DemoTab.items.label(model.pack), systemImage: "list.bullet") }
                .tag(DemoTab.items)
            NavigationStack(path: $model.callsPath) {
                ScheduledCallsView().modifier(AboveTheTabs())
                    .navigationDestination(for: CallsRoute.self) { _ in CallLogView().modifier(AboveTheTabs()) }
            }
            .tabItem { Label(DemoTab.calls.label(model.pack), systemImage: "calendar.badge.clock") }
            .tag(DemoTab.calls)
            NavigationStack { HelpView().modifier(AboveTheTabs()) }
                .tabItem { Label(DemoTab.help.label(model.pack), systemImage: "questionmark.bubble") }
                .tag(DemoTab.help)
            NavigationStack { MemoryView().modifier(AboveTheTabs()) }
                .tabItem { Label(DemoTab.memory.label(model.pack), systemImage: "brain.head.profile") }
                .tag(DemoTab.memory)
        }
        .onAppear { tabMarks.add(model) }
        .onDisappear { tabMarks.remove() }
    }
}

/// Where the voice bar is, from the bottom of the safe area: clear of the tabs, with the line being said above it.
private enum VoiceBarPlace {
    static let tabs: CGFloat = 49
    static let bottom: CGFloat = 64
    static let top: CGFloat = 140
    static let line: CGFloat = 176
}

/**
 * Between a screen and the tabs: the way back to a chat that moved aside for the page guide (`AppModel.stepAside`), and
 * room for the voice bar during a Talk, so the end of a page can be scrolled into sight by the person and the guide.
 */
private struct AboveTheTabs: ViewModifier {
    @EnvironmentObject private var model: AppModel
    @Environment(\.demoAccent) private var accent

    func body(content: Content) -> some View {
        content.safeAreaInset(edge: .bottom, spacing: 0) {
            if model.chatOpen || model.chatAside != nil {
                // In its place under an open chat already: what the guide shows as the chat folds is clear of it.
                Button { model.backToChat() } label: {
                    Label("Back to the chat", systemImage: "bubble.left.and.bubble.right.fill")
                        .font(.subheadline.weight(.semibold))
                        .padding(.horizontal, 20)
                        .frame(minHeight: 44)
                        .foregroundColor(.white)
                        .background(accent, in: Capsule())
                }
                .buttonStyle(.plain)
                .guide(GuideMarks.backToChat(model))
                .graineGuidePrivate(model.chatAside == nil)
                .padding(.vertical, 8)
                .accessibilityIdentifier("back_to_chat")
            } else if model.voiceBarVisible {
                Color.clear.frame(height: VoiceBarPlace.line - VoiceBarPlace.tabs)
            }
        }
    }
}

/// Shown only when the build carries no use-case pack (the `usecases` folder was not bundled).
struct NoPacksView: View {
    var body: some View {
        VStack(spacing: 12) {
            Image(systemName: "shippingbox").font(.largeTitle).foregroundColor(.secondary)
            Text("No use-case packs in this build").font(.headline)
            Text("The app bundles demo/usecases/*.json. Check that the folder exists and build again.")
                .font(.subheadline)
                .foregroundColor(.secondary)
                .multilineTextAlignment(.center)
        }
        .padding(32)
    }
}
