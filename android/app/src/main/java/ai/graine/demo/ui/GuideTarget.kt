package ai.graine.demo.ui

import ai.graine.inapp.GraineGuide
import ai.graine.inapp.GraineGuideMark
import ai.graine.inapp.GraineGuideRole
import ai.graine.inapp.GraineGuideTarget
import android.graphics.Rect
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/*
 * THE PAGE GUIDE ON COMPOSE — how a GuideMark (GuideMarks.kt) reaches the SDK. A plain Android view needs none of this:
 * GraineGuide.mark(view, "Save") is all. Whatever is drawn another way says where it is and what it does through
 * GraineGuide.register; this is that for a Compose control, once for the whole app.
 */

/** The screens the agent may see: what scrolls on the one that is open, and a scope that outlives a row scrolled away. */
private class GuideArea(val scope: CoroutineScope) {
    var list: ScrollableState? = null
}

/** None: nothing here is the agent's to see. */
private val LocalGuideArea = compositionLocalOf<GuideArea?> { null }

/** The marks inside are the agent's to see, unless the app has drawn something over them ([covered]). */
@Composable
fun GuideScreens(covered: Boolean, content: @Composable () -> Unit) {
    val scope = rememberCoroutineScope()
    val area = remember { GuideArea(scope) }
    CompositionLocalProvider(LocalGuideArea provides area.takeUnless { covered }, content = content)
}

/** Nothing inside is listed for the agent, marked or not. */
@Composable
fun GuidePrivate(content: @Composable () -> Unit) = CompositionLocalProvider(LocalGuideArea provides null, content = content)

/** What scrolls on a screen, so the agent can move up and down it: `verticalScroll(guideScrolls(rememberScrollState()))`. */
@Composable
fun <S : ScrollableState> guideScrolls(state: S): S {
    val area = LocalGuideArea.current
    DisposableEffect(area, state) {
        area?.list = state
        onDispose { if (area?.list === state) area.list = null }
    }
    return state
}

/** Marks this control for the page guide. The ring goes around what the modifier is on: put it before inner padding. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Modifier.guide(mark: GuideMark): Modifier {
    val area = LocalGuideArea.current ?: return this
    val view = LocalView.current
    val latest = rememberUpdatedState(mark)
    val requester = remember { BringIntoViewRequester() }
    val place = remember { arrayOfNulls<Rect>(1) }
    val registered = remember { arrayOfNulls<GraineGuideMark>(1) }

    // The SDK hears of a mark again when its words or its state change; what it runs is always the control's latest.
    val target = remember(area, view, mark.facts) {
        GraineGuideTarget(mark.name) {
            role = mark.role ?: GraineGuideRole.BUTTON.takeIf { mark.personOnly }
            description = mark.description
            route = mark.route
            root = { view }
            bounds = { place[0] }
            disabled = { !mark.enabled }
            selected = { mark.selected }
            mark.reads?.let { words -> readable = true; text = { words } }
            if (mark.onTap != null) onTap = { latest.value.onTap?.invoke() }
            mark.switch?.let { switch ->
                isOn = { switch.isOn }
                onSwitch = { on -> latest.value.switch?.onToggle?.invoke(on) }
            }
            scrollIntoView = { area.scope.launch { requester.bringIntoView() } }
            scrollBy = { distance, done ->
                area.scope.launch {
                    var went = 0f
                    try { went = area.list?.animateScrollBy(distance) ?: 0f } finally { done(went) }
                }
            }
        }
    }
    DisposableEffect(target) {
        registered[0]?.update(target) ?: run { registered[0] = GraineGuide.register(target) }
        onDispose { }
    }
    DisposableEffect(Unit) { onDispose { registered[0]?.remove() } }

    return bringIntoViewRequester(requester).onGloballyPositioned { at ->
        // In its window's pixels, scrolled out of sight or not. It moved: the agent hears what is in sight now.
        val corner = at.positionInWindow()
        val now = Rect(corner.x.toInt(), corner.y.toInt(), corner.x.toInt() + at.size.width, corner.y.toInt() + at.size.height)
        if (now != place[0]) {
            place[0] = now
            registered[0]?.update(target)
        }
    }
}
