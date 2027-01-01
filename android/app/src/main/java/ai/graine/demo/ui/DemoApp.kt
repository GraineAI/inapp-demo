package ai.graine.demo.ui

import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
import android.view.ViewOutlineProvider
import android.view.View
import android.graphics.Outline
import ai.graine.inapp.GraineAvatarView
import ai.graine.demo.graine.GraineService
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.automirrored.filled.List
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
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay

/**
 * The layers, bottom to top: the app (sign-in or the tabs), the chat, the
 * voice bar, Past sessions and a notice. The call screen is the SDK's own
 * full-screen activity, so it comes up over everything by itself. What the
 * page guide may see of it is marked in GuideMarks.kt.
 */
@Composable
fun DemoApp(model: AppModel) {
    DemoTheme(accent = model.pack?.accent) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box(Modifier.fillMaxSize()) {
                when {
                    model.pack == null -> NoPacks()
                    model.user == null -> SignInScreen(model)
                    // An open chat makes room when the page guide shows something (AppModel.stepAside); Past sessions don't.
                    else -> GuideScreens(covered = model.pastSessionsAgent != null) { MainTabs(model) }
                }

                model.chatAgent?.let { agent ->
                    BackHandler { model.closeChat() }
                    key(agent) { ChatScreen(model, agent) }
                }

                val voice = model.voiceAgent
                if (voice != null && !model.chatOpen) {
                    key(voice) {
                        AndroidView(
                            factory = { ctx -> GraineService.get().voiceBar(ctx, voice, model.nameOf(voice)) { model.voiceBarClosed() } },
                            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(bottom = 80.dp),
                        )
                    }
                }

                if (model.faceOverBar) {
                    // The agent's face, above the voice bar, while a call in the bar has one: the SDK's avatar view.
                    AndroidView(
                        factory = { ctx ->
                            GraineAvatarView(ctx).apply {
                                clipToOutline = true
                                outlineProvider = object : ViewOutlineProvider() {
                                    override fun getOutline(view: View, outline: Outline) =
                                        outline.setRoundRect(0, 0, view.width, view.height, 24 * view.resources.displayMetrics.density)
                                }
                            }
                        },
                        modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 230.dp)
                            .size(200.dp, 250.dp).testTag("agent_face"),
                    )
                }

                // Past sessions, over the chat it was opened from; Back closes the transcript first.
                model.pastSessionsAgent?.let { agent ->
                    BackHandler { if (model.transcript != null) model.closeTranscript() else model.closePastSessions() }
                    PastSessionsScreen(model, agent)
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
            }
        }
    }
}

@Composable
private fun MainTabs(model: AppModel) {
    if (model.callLogOpen) BackHandler { model.closeCallLog() }
    if (model.profileOpen) BackHandler { model.closeProfile() }
    Scaffold(
        bottomBar = {
            Column {
                // Its place is there under an open chat already: what the guide shows as the chat folds is clear of it.
                if (model.chatAside != null) BackToChat(model) else if (model.chatOpen) Spacer(Modifier.height(BACK_TO_CHAT))
                NavigationBar {
                    tab(model, DemoTab.HOME) { Icon(Icons.Filled.Home, contentDescription = null) }
                    tab(model, DemoTab.ITEMS) { Icon(Icons.AutoMirrored.Filled.List, contentDescription = null) }
                    tab(model, DemoTab.CALLS) { Icon(Icons.Filled.DateRange, contentDescription = null) }
                    tab(model, DemoTab.HELP) { Icon(Icons.Filled.Call, contentDescription = null) }
                    tab(model, DemoTab.MEMORY) { Icon(Icons.Filled.Info, contentDescription = null) }
                }
            }
        },
    ) { padding ->
        // The voice bar lies over the bottom of a screen, so a screen ends where the bar starts: its last button can be
        // scrolled into sight, by the person and by the page guide.
        val talkRoom = if (model.voiceBarVisible && !model.chatOpen) VOICE_BAR else 0.dp
        Box(Modifier.padding(padding).padding(bottom = talkRoom).fillMaxSize()) {
            when (model.tab) {
                DemoTab.HOME -> if (model.profileOpen) ProfileScreen(model) else HomeScreen(model)
                DemoTab.ITEMS -> ItemsScreen(model)
                DemoTab.CALLS -> if (model.callLogOpen) CallLogScreen(model) else ScheduledCallsScreen(model)
                DemoTab.HELP -> HelpScreen(model)
                DemoTab.MEMORY -> MemoryScreen(model)
            }
        }
    }
}

/** The voice bar above the tabs, with the line being said. */
private val VOICE_BAR = 144.dp

private val BACK_TO_CHAT = 48.dp

/** The chat moved aside for the page guide (AppModel.stepAside): this strip above the tabs takes the person back to it. */
@Composable
private fun BackToChat(model: AppModel) {
    Row(
        Modifier.fillMaxWidth().height(BACK_TO_CHAT).background(MaterialTheme.colorScheme.secondaryContainer).guide(GuideMarks.backToChat(model))
            .clickable(role = Role.Button) { model.backToChat() }.testTag("back_to_chat"),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Back to the chat", color = MaterialTheme.colorScheme.onSecondaryContainer, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun RowScope.tab(model: AppModel, tab: DemoTab, icon: @Composable () -> Unit) {
    NavigationBarItem(
        selected = model.tab == tab,
        onClick = { model.select(tab) },
        icon = icon,
        label = { Text(tab.label(model.pack), maxLines = 1) },
        modifier = Modifier.guide(GuideMarks.tab(model, tab)),
    )
}

/** Shown only when the build carries no use-case pack (the usecases folder was not bundled). */
@Composable
private fun NoPacks() {
    Column(Modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.Center) {
        Text("No use-case packs in this build", style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        Text(
            "The app bundles demo/usecases/*.json. Check that the folder exists and build again.",
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        )
    }
}
