# Graine Demo — Android

A Kotlin app (Jetpack Compose, Android 8.0+, target 36) that shows every in-app feature of the Graine
SDK: the assistant in a voice bar, the chat window with components, phone-style calls rung by FCM,
identity and memory, past sessions, calls the user books, and screen context with actions. Every domain word comes from
a use-case pack in `../usecases/` (care coach by default, or banking or shopping — switch on the sign-in
screen). All people and records are fictional.

## Set up

1. Copy `local.properties.example` to `local.properties` (git-ignored) and set:
   - `graine.publishableKey` — the agent's publishable key (Agent → Embed & Widgets). Add `app://` to the
     agent's **Allowed domains**.
   - `graine.applicationId` — your application id (default `com.example.grainedemo`).
   - `graine.baseUrl` — leave out unless you were given another server.
   - `graine.helpPublishableKey` — optional: a second agent (the pack's help desk) for the **Help** tab.
     Without it, the Help tab says how to add one.
2. For calls: copy your Firebase `google-services.json` to `app/` (git-ignored; see
   `app/google-services.json.example`). The SDK registers for pushes itself — the app has no messaging
   service of its own. Without it the app builds and runs; only push ringing is off.
3. Recreate the agent from `../agent-setup/<pack>/` so its identity field, memory, actions and call
   settings match the pack you demo.
4. `./gradlew :app:installDebug`, or run the `app` configuration in Android Studio.

The packs are bundled from `../usecases/*.json` at build time (task `bundleUseCases`); edit them there.

**The app depends on `ai.graine:inapp-android:0.16.3` and its WebRTC module, `ai.graine:inapp-android-rtc:0.16.3`**,
from Graine's own Maven repository, [maven.graine.ai](https://maven.graine.ai) (one block in `settings.gradle.kts`, which brings the WebRTC engine from there too).
`gradle/verification-metadata.xml` and `gradle/verification-keyring.keys` make Gradle check Graine's signature on every one of these files: the
build stops at a file that Graine did not sign. [How your own app gets the two files](https://www.graine.ai/docs/in-app/maven#add-it-to-your-build).

To build against the SDK's sources instead — the public repository `https://github.com/GraineAI/inapp-android`, tag
`0.16.3` (or any checkout of the SDK's sources) — clone it beside this repository:

```sh
git clone --branch 0.16.3 https://github.com/GraineAI/inapp-android ../inapp-android   # from the repository root
```

and in `local.properties`:

```properties
graine.sdkDir=../../inapp-android
```

(or `-Pgraine.sdkDir=…`, or `GRAINE_ANDROID_SDK_DIR`). Gradle then builds the SDK and its WebRTC module from that
checkout in place of the published artifacts. Remove the line to go back.

## What is where

| | |
|---|---|
| `app/src/main/java/ai/graine/demo/graine/GraineService.kt` | The one file that calls the SDK (identify, memory, screen context, actions, scheduling, voice, chat, calls, past sessions) |
| `…/graine/PastSessionsSdk.kt` | Past sessions read from the SDK (`chat.pastSessions`, `sessionTranscript`) into the app's own state |
| `…/domain/` | The pack model, the Items list, call presentation, how past sessions read — no SDK rules re-implemented |
| `…/ui/AppModel.kt` | The app's state and the agent's actions, run by effect in the pack's words |
| `…/ui/*Screen.kt` | Sign in · Home · Chat · Items · Scheduled calls · Memory · Profile · Call activity · Past sessions |
| `…/ui/GuideMarks.kt` | **The page guide's marks**: everything the agent may see, show and use on each screen, and what only the person taps ([The page guide](#the-page-guide)) |
| `…/ui/GuideTarget.kt` | How a mark on a Compose control reaches the SDK, once for the whole app |
| `…/notify/NotificationAccess.kt` | Notification permission (Android 13+) and full-screen calls (Android 14+) |
| `app/src/test/` | Unit tests against a fake SDK client: `./gradlew testDebugUnitTest` |

## Two agents in one app

Home, Chat and the Items screen talk to the main agent; the **Help** tab talks to the help desk — its own
chat (`GraineChatView.source = GraineInApp.get("help").chat`), voice bar (`GraineAgentBarView.graine`) and
phone-style call (`calls.startCall(…, agent = "help")`). The user signs in once and both agents know who
they are; **Calls** lists the calls booked with either agent, each with the agent's name. Each agent is
booked with its own button: the pack's booking button on **Calls** books the main agent, the help desk's on
**Help** books the help desk. `GraineService.kt` initialises the help desk with
`GraineInApp.init(app, config, "help")`.

## Booking a call

Booking is the SDK's own booking sheet — the day, the time, the phone's time zone and an optional note,
drawn in the agent's design — so the app has no booking screen of its own. The pack's booking button
(`call.bookLabel`, or the help desk's) calls `presentBooking(activity, reason)` with the pack's first reason,
which starts the sheet's "What's it about?". The button is enabled while the agent's `bookingAvailable` is
true; otherwise it stays on screen, disabled, with "Booking needs, in Graine UI: users may book (Calls & scheduling), this app's push keys (Workspace settings → In-app calling), and Who is the user? set to this pack's ID." After a booking,
the **Calls** list is read again; there each call has its status and, while it can be, **Cancel**.

## The page guide

With the agent's page guide on for apps
([`agent-setup/SETUP.md`](../agent-setup/SETUP.md#6c-the-page-guide-in-your-app--1-minute-optional), 6c), the agent
shows people round this app while they talk: a ring on what it is talking about, the next screen opened, a card frozen
or a dose marked as taken when they ask. Every mark is in `ui/GuideMarks.kt`, and a screen puts one beside
the control's own `onClick`: `Modifier.guide(GuideMarks.callActivity(model))`. What the agent does with it is the
function the control itself runs.

- What only the person does has a mark without a function: starting a chat or a call, cancelling one, clearing the call
  list, erasing memory, signing out. The agent shows the button and asks for the tap; `GuideMarks.mayDo` refuses such a
  name by itself, as a second lock.
- Who is signed in, what is remembered and the conversations are private: the agent never sees them.
- Screens open through the app's own router (`AppModel.guideOpens`). The chat folds to **Back to the chat** while the
  agent shows something, and opens again with a tap.
- `GuideTarget.kt` joins Compose to the SDK (`GraineGuide.register`), once for the whole app. An app built with Android
  views needs only `GraineGuide.mark(view, "Save")`.
- `GuideTest` runs every mark of every screen.

## Past sessions

**Past sessions**, at the top of the chat (Chat, and the help desk's chat on **Help**), lists the signed-in user's
earlier sessions with that agent, newest first: the date and time, chat, voice or call (and who started it), how
long, how it ended, how many messages, the first words, and the session id with **Copy**. The SDK has no screen for
it: the app draws it from `chat.pastSessions` (`PastSessionsScreen.kt`), calls `refreshPastSessions()` when it opens
and `loadMorePastSessions()` at the end of the list, and says when the list is empty, loading or refused ("Sign in
to see past sessions", "Not available on this device"). A tap opens `chat.sessionTranscript(id)`, read only, each
line with its time. The session open now is never listed: a chat closes 15 seconds after its screen does (the demo
sets `GraineConfig(chatCloseDelaySeconds = 15)`, the SDK's default) and is listed once it has closed.

## Calls on a real device

1. In the dashboard, under **Workspace settings → In-app calling**, add the Android app: your
   application id and the Firebase service-account JSON. Graine then registers this device by itself
   when the app starts and FCM hands it a token.
2. Allow notifications when asked (Android 13+). On Android 14+, Home shows **Calls on this phone** if
   full-screen calls are off: **Open settings** goes straight to the switch.
3. Sign in as one of the pack's users, open **Calls**, tap the pack's booking button and, in the booking
   sheet, book a call a few minutes ahead. Lock the phone: it rings full-screen with the pack's call name.
   Answer, talk, hang up; **Call activity** shows what the SDK reported, and the call's status chip changes.
4. **Call** on Home places a call the other way: the user calls the assistant.

## Memory, in two minutes

The app identifies the user with the pack's field (`patient_id`, `customer_id` or `shopper_id`) before any chat
or call opens. The same id also goes under `user_id`, so the user is recognised whether the agent's
**Who is the user?** is the pack's field or **User ID** (the dashboard's usual choice); with any other field,
every conversation is a stranger. At the start of each chat, Talk or call, what the agent remembers about the
user goes into what the model reads, after its prompt. What is said is saved every few messages and when the
conversation ends, ready about a minute later — never contact details, ID or card numbers, codes or medical
details. More: the root README's [Memory QA script](../README.md#memory-qa-script).

Sign in with memory on, tell the assistant the pack's two `memoryExamples` (`tell`) in the chat, close the app
and wait about a minute. Open it again and sign in as the same user: the chat continues where it was. Tap **New
conversation** in the chat's header and ask "What do you remember about me?": it answers with both, and the
**Memory** tab lists them (so does the dashboard's Agent → Memory → **People**). Sign in as another user: nothing
is shared. Switch back: it is there. **Erase everything**, or erasing the user on the dashboard's **People** tab,
removes it; memory off on the sign-in screen or the **Memory** tab opts the user out.
