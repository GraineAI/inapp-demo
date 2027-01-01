package ai.graine.demo.platform

import ai.graine.demo.domain.AppConfig
import ai.graine.demo.journey.JourneyShare
import ai.graine.demo.journey.ReminderScheduler
import ai.graine.demo.journey.TextStore
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.ImageBitmap

/** Where the app keeps its few on-device choices (the pack, the call log): SharedPreferences on Android, UserDefaults on iOS. */
interface KeyValueStore {
    fun getString(key: String): String?
    fun putString(key: String, value: String?)
}

/** What differs between Android and iOS — and only that; every screen and rule is shared. */
expect object Platform {
    /** "Android" or "iOS". */
    val name: String
    /** Android: the monochrome status-bar icon for calls. iOS: 0 (CallKit draws its own). */
    val callIcon: Int
    val appVersion: String
    val debug: Boolean
    /** The publishable keys and base URL this build was given. */
    fun config(): AppConfig
    fun store(): KeyValueStore
    fun log(message: String)
    /** A GET's body, or null on any failure — only the demo token minter on the developer's own computer uses it. */
    suspend fun httpGet(url: String): String?
    /** A JSON POST's answer body, or null on any failure — the demo sign-in server and the demo token endpoint. */
    suspend fun httpPost(url: String, json: String): String?
    /** The picture at [url] (https; the caller checks), fetched and decoded off the main thread with no image library; null on any failure. */
    suspend fun picture(url: String): ImageBitmap?

    /**
     * Where "Your own design" draws the call screen: in place, over the app (iOS — the SDK opens no screen of its
     * own), or false where it is a screen the SDK opens for every call, ring and missed call (Android: the app's
     * OwnCallActivity, [ownCallActivity], which draws the same shared composable over the lock screen too).
     */
    val ownCallScreenInPlace: Boolean

    /**
     * The app's own call screen on Android, by its full class name, for `GraineCallsConfig.androidCallActivity`: the
     * SDK opens it instead of its own for every call, ring and missed call while the app draws its own. Null on iOS.
     */
    val ownCallActivity: String?

    /** Where the Journey keeps its files: the app's files folder on Android, Application Support on iOS. */
    fun files(): TextStore

    /** The Journey's check-in reminders, as local notifications. */
    fun reminders(): ReminderScheduler

    /** The share sheet: the plan as text, the user's data as a file. */
    fun share(): JourneyShare

    /** A debug build: the Journey offers its testing tools ("Load sample plan", "Simulate reminder"). */
    val debugTools: Boolean

    /**
     * Bring the app's own screen to the front — Android's call activity opens the app for what only it can show (a
     * missed first call's choices). iOS: nothing to do, the call screen is drawn over the app.
     */
    fun openApp()
}

/** Calls [onForeground] each time the app comes back to the front (not when it first starts). */
@Composable
expect fun OnAppForeground(onForeground: () -> Unit)

/** The system back gesture (Android). iOS has none: every screen here has its own Back or Close. */
@Composable
expect fun PlatformBackHandler(enabled: Boolean = true, onBack: () -> Unit)

/** The keyboard goes when the screen this is on goes. Android leaves it open over the next screen; iOS closes it itself. */
@Composable
expect fun KeyboardGoesWithScreen()

/**
 * Whether this phone can ring for the agent's calls: on Android, notifications
 * (13+) and full-screen calls (14+), each with a button to fix it. iOS rings
 * through CallKit and needs nothing here.
 */
@Composable
expect fun CallReadiness()
