package ai.graine.demo.ui

import ai.graine.demo.platform.Platform
import ai.graine.demo.platform.PlatformBackHandler
import ai.graine.demo.ui.own.OwnBookingScreen
import ai.graine.demo.ui.own.OwnCallHost
import ai.graine.demo.ui.own.OwnChatScreen
import ai.graine.demo.ui.own.OwnTalkPanel
import ai.graine.demo.ui.own.PastSessionsScreen
import ai.graine.demo.ui.own.PublicStateScreen
import ai.graine.demo.ui.journey.JourneyApp
import ai.graine.demo.ui.journey.JourneyCallHost
import ai.graine.inapp.kmp.Graine
import ai.graine.demo.domain.DemoAgent
import ai.graine.inapp.kmp.compose.GraineAgentBar
import ai.graine.inapp.kmp.compose.GraineAvatarFace
import ai.graine.inapp.kmp.compose.GraineAvatarStage
import ai.graine.inapp.kmp.compose.GraineCallScreen
import ai.graine.inapp.kmp.compose.GraineGuidePrivate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtMost
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight

/**
 * The layers, bottom to top: the app (sign-in or the tabs), the chat, the
 * voice bar, a notice, and the call screen. Every layer is shared code. With
 * Graine's screens (Home's switch, the default) the chat, the voice bar and the
 * call screen are the SDK's own, drawn in the brand's design
 * (ai.graine:inapp-kmp-compose); with "Your own design" the app draws each of
 * them — and its own booking screen and the Public state screen — from the
 * SDK's public state (ui/own). While the pack's Journey is open it is the
 * whole app (ui/journey), with its own call screen.
 */
@Composable
fun DemoApp(model: AppModel) {
    DemoTheme(accent = model.pack?.accent) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box(Modifier.fillMaxSize()) {
                val journey = model.journey
                if (journey != null && journey.open) {
                    JourneyApp(journey)
                    // iOS draws the call screen in place, over CallKit's; Android's is the app's call activity.
                    if (Platform.ownCallScreenInPlace) JourneyCallHost(journey, Modifier.fillMaxSize())
                    return@Box
                }
                val voice = model.voiceAgent
                val faceStage = model.faceStage
                val call by Graine.calls.state.collectAsState()
                // The page guide shows what the person sees: nothing of the tabs while another of the app's screens, or a
                // call, covers them. An open chat and the face don't count: they make room when the agent shows something
                // (AppModel.stepAside, guideMayDo).
                val covered = call.showsCallScreen || model.endedCall != null || model.pastSessionsAgent != null ||
                    model.ownBooking != null || model.publicStateOpen
                // The voice bar (or the app's own voice panel) lies over the bottom of the tabs, so the tabs end where it
                // starts: a page's last button can be scrolled into sight, by the person and by the page guide.
                var ownPanel by remember { mutableStateOf(0.dp) }
                val talkRoom = when {
                    voice == null || model.chatOpen || faceStage -> 0.dp
                    model.ownDesign -> ownPanel.coerceAtMost(OWN_PANEL_ROOM)
                    else -> VOICE_BAND
                }
                when {
                    model.pack == null -> NoPacks()
                    model.user == null -> SignInScreen(model)
                    else -> GuideCovered(covered) { MainTabs(model, talkRoom) }
                }

                model.chatAgent?.let { agent ->
                    PlatformBackHandler { model.closeChat() }
                    // What is said is the person's own: the page guide sees nothing of a chat.
                    GraineGuidePrivate {
                        key(agent, model.ownDesign) { if (model.ownDesign) OwnChatScreen(model, agent) else ChatScreen(model, agent) }
                    }
                }

                // THE FACE STAGE (SDK 0.15.4): with the face switch on, Talk with the main agent is the SDK's
                // GraineAvatarStage — the agent's face edge to edge with the call drawn over it: name, role, LIVE and the
                // call's time; the line being said; the agent's component (its loading card while it is on its way);
                // Call, Mute, Chat, End (Cancel while connecting) and Speaker. The face draws inside the stage, so all of
                // it sits on the video. Before the face's first frame the brand's picture stands in. Close ends the Talk.
                val face by Graine.avatar.state.collectAsState()
                if (faceStage && voice != null) {
                    Box(
                        Modifier.fillMaxSize().background(Color(0xFF111111)).testTag("face_stage")
                            // the screen behind the stage takes no taps while the stage covers it
                            .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } },
                    ) {
                        PlatformBackHandler { model.closeTalk() }
                        GraineAvatarStage(
                            Modifier.fillMaxSize().testTag("agent_stage"),
                            name = model.nameOf(voice),
                            role = "AI assistant",
                            onChat = { model.openChat(voice) },
                            onClose = { model.closeTalk() },
                        )
                    }
                }
                if (voice != null && !model.chatOpen && !faceStage) {
                    key(voice, model.ownDesign) {
                        if (model.ownDesign) {
                            // The app's own voice panel, over the screen it talks about, above the tab bar.
                            val density = LocalDensity.current
                            GraineGuidePrivate {
                                OwnTalkPanel(
                                    model,
                                    voice,
                                    Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
                                        .padding(start = 12.dp, end = 12.dp, bottom = 88.dp)
                                        .onSizeChanged { ownPanel = with(density) { it.height.toDp() } + 16.dp },
                                )
                            }
                        } else {
                            // The bar draws itself at the bottom of the band it is given, above the tab bar.
                            GraineAgentBar(
                                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding()
                                    .padding(bottom = 80.dp).height(VOICE_BAND),
                                name = model.nameOf(voice),
                                onClose = { model.voiceBarClosed() },
                                agent = voice.sdkName,
                            )
                        }
                    }
                }

                if (model.ownDesign && model.faceShows && voice != null && !model.chatOpen && face.showsFace) {
                    // Your own design: the face where it always was, above the app's own voice panel.
                    GraineAvatarFace(
                        Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 296.dp)
                            .size(200.dp, 250.dp).clip(RoundedCornerShape(24.dp)).testTag("agent_face"),
                    )
                }

                model.pastSessionsAgent?.let { agent ->
                    PlatformBackHandler { if (model.transcript != null) model.closeTranscript() else model.closePastSessions() }
                    GraineGuidePrivate { PastSessionsScreen(model, agent) }
                }

                if (model.ownBooking != null) {
                    PlatformBackHandler { model.closeOwnBooking() }
                    OwnBookingScreen(model)
                }

                if (model.publicStateOpen) {
                    PlatformBackHandler { model.closePublicState() }
                    PublicStateScreen(model)
                }

                model.notice?.let { text ->
                    LaunchedEffect(text) {
                        delay(4_000)
                        if (model.notice == text) model.notice = null
                    }
                    Snackbar(
                        modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
                            .padding(start = 16.dp, end = 16.dp, bottom = 96.dp + if (model.chatAside != null) BACK_TO_CHAT else 0.dp),
                    ) { Text(text) }
                }

                if (model.ownDesign) {
                    // Your own design: the app's call screen, in place (iOS); Android's is its own activity, which
                    // the SDK opens for every call, ring and missed call (GraineCallsConfig.androidCallActivity).
                    if (Platform.ownCallScreenInPlace) OwnCallHost(model, Modifier.fillMaxSize())
                } else {
                    // A call — ringing, live, or a missed one to call back — on the SDK's call screen.
                    if (call.showsCallScreen) GraineCallScreen(Modifier.fillMaxSize())
                }
            }
        }
    }
}

/** [talkRoom]: how much of the bottom the voice bar or panel takes while a Talk goes on. */
@Composable
private fun MainTabs(model: AppModel, talkRoom: Dp) {
    val pack = model.pack ?: return
    if (model.callLogOpen) PlatformBackHandler { model.closeCallLog() }
    if (model.profileOpen) PlatformBackHandler { model.closeProfile() }
    Scaffold(
        bottomBar = {
            Column {
                // Its place is there under an open chat already: what the guide shows as the chat folds is clear of it.
                if (model.chatAside != null) BackToChat(model) else if (model.chatOpen) Spacer(Modifier.height(BACK_TO_CHAT))
                NavigationBar {
                    tab(model, DemoTab.HOME, DemoIcons.Home)
                    tab(model, DemoTab.ITEMS, DemoIcons.List)
                    tab(model, DemoTab.CALLS, DemoIcons.Calendar)
                    tab(model, DemoTab.HELP, DemoIcons.Call)
                    tab(model, DemoTab.MEMORY, DemoIcons.Info)
                }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding).padding(bottom = talkRoom).fillMaxSize()) {
            // A pack with a storefront draws Home and the list screen as a store's; every other pack, the generic ones.
            val storefront = pack.store != null
            when (model.tab) {
                DemoTab.HOME -> when {
                    model.profileOpen -> ProfileScreen(model)
                    storefront -> StoreHomeScreen(model)
                    else -> HomeScreen(model)
                }
                DemoTab.ITEMS -> if (storefront) StoreDeliveriesScreen(model) else ItemsScreen(model)
                DemoTab.CALLS -> if (model.callLogOpen) CallLogScreen(model) else ScheduledCallsScreen(model)
                DemoTab.HELP -> HelpScreen(model)
                DemoTab.MEMORY -> MemoryScreen(model)
            }
        }
    }
}

private val BACK_TO_CHAT = 48.dp

/** The band above the tabs the SDK's voice bar draws itself in. */
private val VOICE_BAND = 200.dp

/** The most the app's own voice panel takes from the tabs: a taller one (a card in it) lies over them, as before. */
private val OWN_PANEL_ROOM = 360.dp

/** The chat moved aside for the page guide (AppModel.stepAside): this strip above the tabs takes the person back to it. */
@Composable
private fun BackToChat(model: AppModel) {
    Row(
        Modifier.fillMaxWidth().height(BACK_TO_CHAT).background(MaterialTheme.colorScheme.secondaryContainer).guide(GuideMarks.backToChat(model))
            .clickable(role = Role.Button) { model.backToChat() }.testTag("back_to_chat"),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(DemoIcons.Chat, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(20.dp))
        Text("Back to the chat", color = MaterialTheme.colorScheme.onSecondaryContainer, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun RowScope.tab(model: AppModel, tab: DemoTab, icon: ImageVector) {
    NavigationBarItem(
        selected = model.tab == tab,
        onClick = { model.select(tab) },
        icon = { Icon(icon, contentDescription = null) },
        label = { Text(tab.label(model.pack), maxLines = 1) },
        modifier = Modifier.guide(GuideMarks.tab(model, tab)),
    )
}

/** Shown only when the build carries no use-case pack. */
@Composable
private fun NoPacks() {
    Column(Modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.Center) {
        Text("No use-case packs in this build", style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        Text(
            "The app bundles demo/usecases/*.json when it is built. Check that the folder exists and build again.",
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        )
    }
}
