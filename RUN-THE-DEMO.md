# Run the demo, end to end

From an empty workspace to a client meeting: the two agents in the dashboard, calls that ring, each app
running, and a 10-minute script to show it all. The examples use the default use case, **Graine Care**
(`health-coach`); the other two packs work the same way with their own folders and words.

1. [The dashboard: two agents](#1-the-dashboard-two-agents)
2. [Ringing: push credentials](#2-ringing-push-credentials)
3. [Run each app](#3-run-each-app)
4. [Kotlin Multiplatform, on Android and the iOS simulator](#4-kotlin-multiplatform-on-android-and-the-ios-simulator)
5. [The 10-minute demo](#5-the-10-minute-demo)
6. [Troubleshooting](#6-troubleshooting)
7. [The Journey: an app's whole in-app journey (Kotlin Multiplatform)](#7-the-journey-an-apps-whole-in-app-journey-kotlin-multiplatform)

## 1. The dashboard: two agents

Every app talks to two agents of one pack: the **main** agent (Home, Chat, the list screen) and the **help**
agent (the Help screen). Each is built from `agent-setup/<pack>/`, step by step in
[`agent-setup/SETUP.md`](agent-setup/SETUP.md); every value is in the pack's `settings.md` (main) and
`help-settings.md` (help).

**The main agent** (Graine Care: **Asha**), from `agent-setup/health-coach/`:

1. **Agents → New agent**, named **Asha**. **Prompt**: everything below the line in `prompt.md`;
   **Welcome message** and **Custom Variables** from `settings.md` (including `who_called` = `customer` and
   an empty `call_reason`). **Calling Window**: 08:00–21:00.
2. **Memory → Settings**: remembers users **on**; **Who is the user?** → **Custom field** → `patient_id` —
   the pack's field (or **User ID**: the apps send the same id under `user_id` too); with any other field
   nobody is recognised; Devices per user 2; **What to remember — and what never to**: the text block in
   `settings.md`. The **Memory** section of `prompt.md`, already in the prompt, makes Asha use what she
   remembers.
3. **Embed & Widgets**:
   - **Install & domains → Allowed domains**: `app://` (every app) and the website's host — `localhost` on
     your machine, your own domain when you host it.
   - **What visitors get**: Call and chat.
   - **App actions → Import from JSON**: `actions.json`, then **Save** (an import that is not saved does
     nothing).
   - **Components**: the three in `components.json` (daily check-in, doses taken, check-in call times), each
     with its **Tool name**, selected for this agent.
   - Copy the **publishable key** (`pk_live_…`). The website also needs the **agent id** from the same tab.
4. **Calls & scheduling**: the agent may book **on**, users may book **on**, limits 3 · 14 · 5, **Name on the
   incoming call** `Asha · Graine Care`, ring 45 s, quiet hours 21:00–08:00.

**The help agent** (**Billing & appointments help**): repeat with `help-prompt.md` and `help-settings.md` — the
same **Who is the user?** field (`patient_id`: one sign-in identifies the person for both agents), the same
`actions.json`, the same Allowed domains, its own call name **Graine Care · Billing**. Copy its publishable key
(and agent id, for the website).

You now have two keys per pack. One main key for all three packs works for a quick look; give each pack its own
agents to demo all three.

**The agent's face (optional).** For the face on calls, turn on **Avatar** for the main agent: **Embed &
Widgets → Appearance → Avatar** — a portrait, **Standard** quality — step by step in
[`agent-setup/SETUP.md`](agent-setup/SETUP.md#6b-the-agents-face-avatar--2-minutes-optional). Avatar minutes
are charged on top of the call, only while the face is on screen.

**The page guide (optional).** The agent shows people round the app while it talks with them: a ring on what they
asked about, the next screen opened, a form filled in while they watch. For the main agent, **Embed & Widgets → Page
guide → In your apps**: on, with its four boxes ticked — step by step in
[`agent-setup/SETUP.md`](agent-setup/SETUP.md#6c-the-page-guide-in-your-app--1-minute-optional). The lines that
make the agent use it are in the pack's `prompt.md`; an agent set up earlier needs them added.

## 2. Ringing: push credentials

Chat, voice and calls the person places work without this. For **Graine to ring** a booked call — and for
**Ring now** in the dashboard — upload your push credentials once: **Workspace settings → In-app calling**.
How to create them, step by step (the APNs key, the Firebase service account):
[www.graine.ai/docs/in-app/calling/hosted#create-your-credentials](https://www.graine.ai/docs/in-app/calling/hosted#create-your-credentials).

- **iOS**: one APNs key (`.p8`, Key ID, Team ID) serves every app of your team, but each app you build is
  registered by its own **bundle ID**, which must be one of your team's with Push Notifications enabled.
  Set the bundle ID in the app first (the table below), then enter that bundle ID with the key; Environment
  **Automatic**.
- **Android**: a Firebase project with an Android app whose **package name** is the demo's application id;
  its `google-services.json` goes into the demo (table below), and its service-account JSON into the dashboard
  with the same package name.
- Wait until each shows **Verified**. Rings reach **real devices only**: a simulator or emulator never rings.

| App | iOS bundle ID (set it in) | Android package (set it in) | `google-services.json` goes in |
|---|---|---|---|
| iOS | `ios/Config.xcconfig` → `PRODUCT_BUNDLE_IDENTIFIER` | — | — |
| Android | — | `android/local.properties` → `graine.applicationId` | `android/app/` |
| React Native | `react-native/.env` → `GRAINE_DEMO_IOS_BUNDLE_ID` | `react-native/.env` → `GRAINE_DEMO_ANDROID_PACKAGE` | `react-native/` |
| Flutter | the Runner target in Xcode (`ai.graine.demo.flutter`) | `flutter/android/app/build.gradle.kts` → `applicationId` | `flutter/android/app/` |
| Kotlin Multiplatform | `kmp/iosApp/Config.xcconfig` → `PRODUCT_BUNDLE_IDENTIFIER` | `kmp/local.properties` → `graine.applicationId` | `kmp/composeApp/` |

## 3. Run each app

**Where the SDKs come from** — the committed manifests name 0.16.3 for iOS, Android and Kotlin Multiplatform, 0.14.4
for Flutter, and React Native 0.44.1 with calls 0.5.1. Every app includes the SDK's WebRTC module — iOS `GraineInAppRTC`, Android `inapp-android-rtc`, Flutter `GRAINE_WEBRTC` / `graineWebRtc`, React Native the calls plugin's `webrtc: true` — so calls and answered rings carry their audio over WebRTC. The apps build from the registries; the local-SDK switch
below is only for building against SDK sources on your machine:

| Registry | Live | Used by |
|---|:-:|---|
| Swift Package Manager (`https://github.com/GraineAI/inapp-ios`, from 0.16.3) | yes | iOS; the Kotlin Multiplatform app's iOS side |
| npm (`@graineai/inapp-react-native` 0.44.1, `@graineai/inapp-react-native-calls` 0.5.1) | yes | React Native |
| [maven.graine.ai](https://maven.graine.ai), Graine's own Maven repository (`ai.graine:inapp-android`, `ai.graine:inapp-android-rtc`, `ai.graine:inapp-kmp` and `ai.graine:inapp-kmp-compose` 0.16.3, and the WebRTC engine their calls run on) | yes | Android, Kotlin Multiplatform |
| Maven Central | yes | every other library of the Gradle builds |
| pub.dev (`graine_inapp` 0.14.4) | yes | Flutter |
| CocoaPods trunk (`GraineInApp` 0.14.5) | yes | not used by these apps |

The local-SDK switches build against the SDK's public source repositories, at the version's tag
(or any checkout of the SDK's sources). Clone them beside this repository (commands below, run from the
repository root); each switch is undone by removing it, and `node scripts/check-manifests.mjs` fails while a
React Native or Flutter manifest still points at local sources.

What works where: chat, components, memory, screen context, actions, the voice bar and booking work in a
simulator or emulator. Phone-style calls and rings need a **real phone**: the iOS simulator has no call screen and
gets no VoIP push, so a call there ends at once and the app says "Calls need a real iPhone", and hosted ringing
needs a device registered with push credentials. An Android emulator places calls; voice there needs the host
microphone turned on (Extended controls → Microphone).

**The agent's face (Avatar) needs SDK 0.15.0** — iOS, Android and Kotlin Multiplatform, which the iOS, Android and
Kotlin Multiplatform apps here use. The website needs nothing: its widget draws the face already.

### iOS

Xcode 16+. Copy `ios/Config.example.xcconfig` to `ios/Config.xcconfig` and set `GRAINE_PUBLISHABLE_KEY`,
`GRAINE_HELP_PUBLISHABLE_KEY`, and for a phone `DEVELOPMENT_TEAM` and `PRODUCT_BUNDLE_IDENTIFIER`. The SDK comes
from Swift Package Manager (0.16.3). Optional, to build against SDK sources on your machine instead, the switch
(XcodeGen; it writes `GraineDemoLocal.xcodeproj`, git-ignored — use it in place of `GraineDemo.xcodeproj` below):

```sh
git clone --branch 0.16.3 https://github.com/GraineAI/inapp-ios ../inapp-ios
git clone --branch 0.16.3 https://github.com/GraineAI/inapp-ios-rtc ../inapp-ios-rtc
ios/use-local-sdk.sh                 # GraineInApp and its WebRTC module, GraineInAppRTC, from these checkouts

cd ios
# Simulator (any iOS 16+ one: xcrun simctl list devices available)
xcodebuild -project GraineDemo.xcodeproj -scheme GraineDemo \
  -destination 'platform=iOS Simulator,name=iPhone 17' -derivedDataPath build CODE_SIGNING_ALLOWED=NO build
open -a Simulator
xcrun simctl install booted build/Build/Products/Debug-iphonesimulator/GraineDemo.app
xcrun simctl launch booted com.example.grainedemo        # your PRODUCT_BUNDLE_IDENTIFIER
xcodebuild test -project GraineDemo.xcodeproj -scheme GraineDemo \
  -destination 'platform=iOS Simulator,name=iPhone 17' -derivedDataPath build CODE_SIGNING_ALLOWED=NO
```

**iPhone**: open `ios/GraineDemo.xcodeproj`, choose your iPhone, **Run**. Without a workspace at hand, the
offline demo draws every screen in the simulator: [`ios/README.md`](ios/README.md#offline-demo).

### Android

Android Studio, JDK 17. Copy `android/local.properties.example` to `android/local.properties` and set
`sdk.dir`, `graine.publishableKey`, `graine.helpPublishableKey`, `graine.applicationId`. The SDK comes from
[maven.graine.ai](https://maven.graine.ai) (0.16.3). Optional — to build against SDK sources on your machine instead, the switch:

```sh
git clone --branch 0.16.3 https://github.com/GraineAI/inapp-android ../inapp-android
echo "graine.sdkDir=../../inapp-android" >> android/local.properties

cd android
export JAVA_HOME=$(/usr/libexec/java_home -v 17)
./gradlew :app:installDebug          # an emulator running (Device Manager), or a phone with USB debugging on
adb shell am start -n com.example.grainedemo/ai.graine.demo.MainActivity   # your graine.applicationId
./gradlew testDebugUnitTest          # checks
```

### React Native

Node 18+, Xcode with CocoaPods, Android Studio with JDK 17; an Expo development build (not Expo Go). Copy
`react-native/.env.example` to `react-native/.env` and set the keys (`EXPO_PUBLIC_GRAINE_PUBLISHABLE_KEY`,
`EXPO_PUBLIC_GRAINE_HELP_KEY`, or one of each per pack). `npm install` takes the published SDK 0.44.1 and calls
0.5.1. (To build against the SDK's sources instead, `GRAINE_SDK_RN_DIR=/path/to/sdk scripts/use-local-sdks.sh
local rn` packs them into git-ignored tarballs in `react-native/.local-sdk/` and points `package.json` at them;
`scripts/use-local-sdks.sh published rn` switches back before you commit.)

```sh
cd react-native
npm install
npx expo run:ios                     # the iOS simulator
npx expo run:ios --device            # an iPhone (pick it from the list)
npx expo run:android                 # the running emulator, or a connected phone
npx expo start --dev-client          # later: reload JavaScript only
npx tsc --noEmit && npx jest         # checks
```

### Flutter

Flutter 3.24+. Copy `flutter/dart_defines.example.json` to `flutter/dart_defines.json` and set
`GRAINE_PUBLISHABLE_KEY` and `GRAINE_HELP_KEY` (or the per-pack keys). The SDK comes from pub.dev (0.14.4).
Optional, to build against SDK sources on your machine instead, the switch — a path override in `flutter/pubspec_overrides.yaml`, never committed:

```sh
git clone --branch 0.14.4 https://github.com/GraineAI/inapp-flutter ../inapp-flutter
scripts/use-local-sdks.sh local flutter

cd flutter
flutter pub get
flutter devices                                               # the simulator, emulator or phone ids
flutter run -d <id> --dart-define-from-file=dart_defines.json
flutter analyze && flutter test                               # checks
```

`scripts/use-local-sdks.sh published flutter` removes the override once pub.dev has the version.

### Website

The page uses the website loader from `www.graine.ai`, which is live. Copy `web/config.example.js` to
`web/config.js` and set `agentId` and `publishableKey`, and `help: { agentId, publishableKey }`. Then, from
the repository root:

```sh
npx serve .                          # or: python3 -m http.server 3000
open http://localhost:3000/web/      # localhost, not 127.0.0.1 — it must match Allowed domains
```

The website has no phone-style calls; a call booked there rings the person's phone app.

## 4. Kotlin Multiplatform, on Android and the iOS simulator

One Compose Multiplatform app in `kmp/`, on `ai.graine:inapp-kmp` and the Compose helpers,
`ai.graine:inapp-kmp-compose`, both **0.16.3** from [maven.graine.ai](https://maven.graine.ai) (every state the SDK's own screens read is public: Home's **Your own
design** draws them all in the app), with GraineInApp 0.16.3 on iOS — the iOS SDK the multiplatform SDK 0.16.3 builds on
(on Android, the Android SDK 0.16.3).

**You need** a Mac with Xcode 16 or newer and an iOS simulator, JDK 17 (`/usr/libexec/java_home -v 17` finds it),
the Android SDK with platform 36 (Android Studio puts it in `~/Library/Android/sdk`), and an emulator (Android
Studio → Device Manager) or a phone with USB debugging on.

**Configure** — from the repository root:

```sh
cp kmp/local.properties.example kmp/local.properties
cp kmp/iosApp/Config.example.xcconfig kmp/iosApp/Config.xcconfig
```

In `kmp/local.properties` set `sdk.dir`, `graine.publishableKey` (and `graine.helpPublishableKey` for the Help tab)
and `graine.applicationId` (the commands below use the default, `com.example.grainedemo.kmp`). In
`kmp/iosApp/Config.xcconfig` set the same keys, `PRODUCT_BUNDLE_IDENTIFIER`, and `DEVELOPMENT_TEAM` for an iPhone.

**Optional: the SDK from its sources** (the app normally takes 0.16.3 from maven.graine.ai, with the Android SDK under
it at 0.16.3, and GraineInApp 0.16.3 from Swift Package Manager; to try a version not published there, this is how it builds) — the
multiplatform SDK with the Android SDK its Android side builds on (`kmp` and `android` side by side), and the iOS SDK
with its WebRTC module (`ios` and `ios-rtc` side by side):

```sh
echo "graine.kmpSdkDir=/path/to/sdk/kmp" >> kmp/local.properties   # or GRAINE_KMP_SDK_DIR=/path/to/sdk/kmp
GRAINE_IOS_SDK_PATH=/path/to/sdk/ios kmp/iosApp/use-local-sdk.sh    # writes kmp/iosApp/iosAppLocal.xcodeproj
```

The tagged public repositories work for the Kotlin side, cloned beside this repository:

```sh
git clone --branch 0.16.3 https://github.com/GraineAI/inapp-kmp ../graine-sdk/kmp
git clone --branch 0.16.3 https://github.com/GraineAI/inapp-android ../graine-sdk/android   # the Android SDK KMP 0.16.3 builds on
echo "graine.kmpSdkDir=../../graine-sdk/kmp" >> kmp/local.properties
```

The SDK's own builds read the Android SDK's location from `ANDROID_HOME`, or else from `sdk.dir` in
`kmp/local.properties`, which the switch hands them.

**Android** — an emulator running, or a phone connected:

```sh
cd kmp
export JAVA_HOME=$(/usr/libexec/java_home -v 17)
./gradlew :composeApp:testDebugUnitTest
./gradlew :composeApp:installDebug
adb shell am start -n com.example.grainedemo.kmp/ai.graine.demo.MainActivity   # your graine.applicationId
```

**iOS simulator** — still in `kmp/`; Xcode's first build phase runs Gradle with the same `local.properties`, and it
needs JDK 17 or newer as the `java` it finds:

```sh
SIM='iPhone 17'                    # any iOS 16+ simulator: xcrun simctl list devices available
xcodebuild -project iosApp/iosApp.xcodeproj -scheme GraineDemoKMP \
  -destination "platform=iOS Simulator,name=$SIM" -derivedDataPath build/ios CODE_SIGNING_ALLOWED=NO build
xcrun simctl boot "$SIM"; open -a Simulator
xcrun simctl install "$SIM" build/ios/Build/Products/Debug-iphonesimulator/GraineDemoKMP.app
xcrun simctl launch "$SIM" com.example.grainedemo.kmp    # your PRODUCT_BUNDLE_IDENTIFIER
```

`iosApp/iosApp.xcodeproj` takes GraineInApp 0.16.3 from Swift Package Manager — no checkouts, no `graine.kmpSdkDir`.
With the SDK's sources (above), build the `iosApp/iosAppLocal.xcodeproj` that `iosApp/use-local-sdk.sh` generates
instead. On an iPhone: open `iosApp/iosApp.xcodeproj` in Xcode, choose
the iPhone, **Run** (calls and rings need a real iPhone).

**What to check**: sign in (a fictional user; the memory switch is yours), **Chat** → a starter → the agent answers;
**Talk** → the voice bar connects and the agent greets you (an emulator's microphone is silent: you hear the
greeting); **Calls** → the pack's booking button opens the SDK's own booking sheet when that agent can be booked
here, or is off with one line saying why — the agent's `bookingState`, which the app collects from launch, so the
button turns on by itself once the agent's settings have loaded (Graine rings this phone, the agent lets users book,
and the user is identified with the agent's **Who is the user?** field — the pack's or User ID);
**Memory** → the test in [`kmp/README.md`](kmp/README.md#memory-in-a-few-minutes) (two facts in **Chat**, close it,
a minute later **New conversation** → "What do you remember about me?").
**Profile → Security** → one block per agent this build talks to: **App**, **User** (*verified* once signed in, when the
agent checks the demo sign-in token), **Server token** (*off* unless you choose one under Server token (demo)), and the
last refusal; in a debug build, this install's **Debug token** with **Copy** — register it on each agent before you turn
on *Require a verified app* (`agent-setup/YOUR-APPS-AND-USERS.md`; the code: `kmp/README.md` → *Security — how this app
is set up*). Then Home → **Your own design** and the same again, every screen drawn by the app: **Chat** (send, close, reopen — it
continues), **Talk** (it starts only on its **Start**), **Call** (the app's call screen, its **Connection** card live
and, after the call, final), the booking button (the app's own picker of the SDK's times, without those within 10 minutes of a call already booked), and **Public state** (every
value, live). Back to **Graine's screens**, and the SDK's own screens are there as before.

## 5. The 10-minute demo

**Before the meeting** (once): both agents set up (section 1), credentials **Verified** (section 2), the app
installed on a **real phone** from your own build, signed in once as **Riya Sharma** (allow the microphone and
notifications). The day before, tell Asha *"My goal is to walk 30 minutes every evening, after dinner."* and
*"Please call me for check-ins after 7 pm."* in the chat and close the app, so memory has something to show (a
medicine or a symptom would not do: medical details are never kept). Keep the dashboard open on Asha's **Calls &
scheduling**, **Memory → People** and **Call History**.

| Time | Show | Do | What they see |
|---|---|---|---|
| 0:00 | Sign in | Graine Care → **Riya Sharma**, memory switch on → Continue | Home, with **Memory on** and the next booked call |
| 1:00 | Memory | Open **Memory**: what Asha remembers about Riya. Then **Chat** → **New conversation** → *"What do you remember about me?"* | Asha answers from memory, in a fresh conversation: the walking goal and check-ins after 7 pm; the dashboard's **People** tab shows the same |
| 2:30 | A component | In the chat: *"Let's do my daily check-in."* | The daily check-in card; a tap answers it |
| 3:30 | An action | *"Open my medicines"*, then *"I have taken my metformin"* | The app moves to Medicines; Metformin 500 mg turns **Taken today** |
| 4:00 | The page guide | Home → **Talk** → *"Where do I mark my atorvastatin?"*, then *"Do it for me"*, then *"Sign me out"* | Asha opens Medicines and puts a ring round **Mark as taken**, with a few words beside it; then taps it, and the medicine turns **Taken today**. For signing out the ring goes round **Sign out**, and the tap stays Riya's |
| 4:30 | Call the agent | Home → **Call Asha** | A phone-style call; Asha knows who is calling and where they were |
| 5:00 | The agent's face | Home → **Show the agent's face** on → **Talk** (then **Call**) | Asha's live face above the voice bar, speaking with her voice, lips in sync; on the call screen too. The line under the switch says *The face is speaking.* Turn it off: voice only, at once |
| 5:30 | Booking | **Calls** → **Schedule a consultation call** → a day and a time in the booking sheet → **Book call** → **Done** | The SDK's own booking sheet in Asha's design: the day, the time in 5-minute steps inside Asha's hours, the time zone, "What's it about?" already filled; the call **Scheduled**, with Cancel |
| 6:30 | Ring now | Dashboard → Asha → **Calls & scheduling** → **Ring a user now** → `MRN-000981` → **Ring now**. Lock the phone | It rings like a phone call, named *Asha · Graine Care*; answer — Asha says she is calling as booked |
| 7:30 | The second agent | Open **Help** (Billing & appointments help) → *"Why was I charged twice?"* | Another agent, its own chat — and it already knows it is Riya |
| 8:30 | Call History | Dashboard → **Call History** | Each conversation and call, with who it was: *Patient ID · MRN-000981* |
| 9:15 | Continuity | Close the app completely, open it again, open **Chat** | The chat where they left it: the earlier messages under a day line, the call as one "Voice call" row; **New conversation** in the header |
| 9:40 | Past sessions | In the chat, **Past sessions** (the website: the **Chat** section's Past sessions; Kotlin Multiplatform: in **Your own design**, the chat's menu) → open the newest | Riya's earlier chats, voice conversations and calls with Asha, newest first — when, how long, how it ended, the first words — and the tapped one's transcript, read only: the same sessions as the dashboard's **Call History** |

**The page guide, pack by pack** — in **Talk** (or in the chat, which folds to **Back to the chat** while the agent shows
something). The store's scenarios are in [`SCENARIOS.md`](agent-setup/retail-shopping/SCENARIOS.md), 11 to 14:

| Pack | Say | What they see |
|---|---|---|
| Graine Bank, **Priya Nair** | *"Where do I freeze my card?"*, then *"Do it"* | **Cards** opens, the debit card opens, a ring goes round **Freeze card**; then Kabir taps it and the card turns **Frozen** |
| | *"What's my daily limit?"* | Kabir reads it from the card on the screen: two lakh rupees |
| | *"Call me in the evenings from now on"* | **Profile** opens, **Evenings** is chosen under **Preferences**, and **Save preferences** says **Saved.** (Kotlin Multiplatform) |
| | *"Sign me out"* | The ring goes round **Sign out**; the tap is Priya's |
| Graine Care, **Riya Sharma** | *"Where do I mark my metformin?"*, then *"Do it for me"* | **Medicines** opens with the ring round **Mark as taken**; then it turns **Taken today** |
| | *"When is my next call?"* | Asha opens **Calls** and reads it from the screen |
| | *"Cancel that call"* | The ring goes round **Cancel**, and Asha asks Riya to tap it |
| | *"What do you remember about me? I want to erase it"* | **Memory** opens with the ring round **Erase everything Asha remembers**; the tap is Riya's |

## 6. Troubleshooting

0. **The face does not appear** — the line under **Show the agent's face** says why: *This agent has no face
   yet* (turn on Avatar for the agent), *Every face is in use right now* (the call goes on with voice; try again
   in a minute), *This call can't show a face* (a native call on the WebSocket: the WebRTC module is missing, or
   the agent's In-app call audio is set to WebSocket), *The face isn't available right now* (the network would
   not carry it — the call goes on with voice). An app built from published SDK versions before the face has no
   switch at all: see *Where the SDKs come from* in section 3.

1. **"The app's publishable key was refused"**, or the assistant never starts — Allowed domains lacks
   `app://` (apps) or `localhost` (website), or the key belongs to another agent (the main and help keys
   swapped).
2. **"No publishable key is set"** and Continue stays off — the configuration file is missing or the app was
   not rebuilt: `Config.xcconfig` and `local.properties` are read at build time; React Native reads `.env` when
   the bundler starts (`npx expo start --clear`); Flutter reads `--dart-define-from-file` at `flutter run`.
3. **`Could not find ai.graine:inapp-android:0.16.3`** (or `inapp-android-rtc`, `inapp-kmp`, `inapp-kmp-compose`) — the
   SDK comes from [maven.graine.ai](https://maven.graine.ai). When Gradle lists that address among the places it
   searched, your network does not let the build through: allow `maven.graine.ai` over HTTPS, or add it to your mirror
   ([how](https://www.graine.ai/docs/in-app/maven#behind-a-mirror-or-a-firewall)). When it says `Dependency verification failed`,
   a file is not the one Graine signed: [what to do](https://www.graine.ai/docs/in-app/maven#when-a-build-says-no). To build against SDK sources, set
   `graine.sdkDir` / `graine.kmpSdkDir` (section 3, 4). For Kotlin Multiplatform
   the Android SDK must be in the folder `android` beside the multiplatform one (`../graine-sdk/android`); in
   Xcode, the Gradle phase also needs JDK 17+ as `java`.
4. **`flutter pub get`: version solving failed for `graine_inapp`** — the local pub cache is older than 0.14.4: run
   `flutter pub upgrade graine_inapp`.
5. **Memory stays empty, or the agent does not recognise the person** — Memory is off for the agent, **Who is
   the user?** is neither the pack's field (`patient_id`, `customer_id`, `shopper_id`) nor **User ID**, the
   person turned memory off at sign-in, or they are past **Devices per user**. And ask after
   **New conversation**, about a minute after the earlier conversation ended: a conversation that continues
   knows what was said in it, memory or not, and what is said is ready for the next one about a minute after
   it ends.
6. **The booking button is off ("Booking needs, in Graine UI: users may book (Calls & scheduling), this app's push keys (Workspace settings → In-app calling), and Who is the user? set to this pack's ID."), or the sheet says "Booking a call
   isn't available right now"** — Calls & scheduling → **Users, from your app** is off, Graine cannot ring
   this phone yet (Workspace settings → In-app calling has no credentials for this platform), or the person
   is not identified with the agent's **Who is the user?** trait. Inside the sheet, a refused time says why in
   one line: too soon, too far ahead, outside the agent's calling hours, or too many calls already booked.
7. **A booked call or Ring now never rings, or ends as No device** — the credentials are not **Verified** for
   this exact bundle ID or package; it is a simulator or emulator; `google-services.json` is missing or for
   another package; the app has not been opened while signed in since it was installed (that is when the phone
   registers); notifications, or on Android 14+ full-screen calls, are off.
8. **Installing one Android app removes the other** — the Android and Kotlin Multiplatform apps have the same
   `graine.applicationId` (their defaults differ: `com.example.grainedemo` and `com.example.grainedemo.kmp`); give
   each its own (and use that package in Firebase and the dashboard).
9. **Kotlin Multiplatform: `SDK location not found` … `graine-sdk/android/local.properties`** (or `…/kmp/…`) — the
   SDK's own builds find the Android SDK through `ANDROID_HOME` or the `sdk.dir` the switch hands them from
   `kmp/local.properties`: set `sdk.dir` there (Android Studio writes it when it opens `kmp/`), or
   `export ANDROID_HOME=$HOME/Library/Android/sdk`.
10. **Xcode: `no versions of 'inapp-ios' match the requirement 0.16.3..<1.0.0`** — Xcode keeps an older list of the
   package's versions: **File → Packages → Update to Latest Package Versions**. To build against the iOS SDK's sources
   instead, run `kmp/iosApp/use-local-sdk.sh` with `GRAINE_IOS_SDK_PATH` at them (the WebRTC module beside it,
   in `ios-rtc`, or `GRAINE_IOS_RTC_SDK_PATH`) and build `kmp/iosApp/iosAppLocal.xcodeproj`.
11. **iOS: the booking button stays off, or `presentBooking` fails with `Unavailable`, though the agent can be
   booked** — the app links a GraineInApp older than the one the multiplatform SDK builds on (0.7.0 has no booking
   sheet): link that version, 0.16.3 for the multiplatform SDK 0.16.3.
12. **Kotlin Multiplatform: nothing connects after a switch under Your app and your users was turned on** — **Profile →
   Security** names the refusal for each agent: `app_not_allowed` (this build is not under that agent's **Your apps**:
   add its bundle ID and Team ID, or its package and this computer's debug-key SHA-256), *not verified — debug token
   not registered* (register this install's debug token on that agent), *User: not proven* (the identity token did not
   arrive, or the agent's sign-in settings differ from the demo sign-in server's), or a server token's code. Every agent
   is set up on its own: the help agent needs its own apps and switches. Turning a switch off takes effect within 30
   seconds.
13. **The agent describes a button but no ring appears** — for that agent, **Embed & Widgets → Page guide → In your
   apps** is off, its change waits for an Admin's approval, or the app was not closed and opened again since (it reads
   the agent's settings when it starts). During a phone-style call there is no ring: the call covers the app. The React
   Native and Flutter apps have no page guide.

## 7. The Journey: an app's whole in-app journey (Kotlin Multiplatform)

The Kotlin Multiplatform app also runs a whole in-app journey, as a new user lives it: onboarding (a profile, a
language, the microphone and notifications), a first consultation call — now, or at a time they pick — with "We
couldn't connect" and its chat version, a 7-day plan the coach builds in the chat through the app's actions, the chat
as the main screen with a call button, check-in reminders, Today, Progress, Help & support, and privacy. Every word is
the pack's (`usecases/health-coach.json` → `journey`); the code is generic. Each SDK call, step by step:
[`kmp/README.md`](kmp/README.md#the-journey-step-by-step).

**The dashboard: three agents.** Everything is in [`agent-setup/health-coach/journey/`](agent-setup/health-coach/journey/README.md):

| Agent | Kind | Set up from | Its key in the app |
|---|---|---|---|
| Asha, the coach | Prompt | `coach-agent.md` (settings and prompt) and `coach-actions.json` | `graine.publishableKey` · `GRAINE_PUBLISHABLE_KEY` |
| Asha · Consultation, the first call | Flow | `consultation-flow.json` (Import JSON), `consultation-actions.json`, `components.json` | `graine.consultationPublishableKey` · `GRAINE_CONSULTATION_PUBLISHABLE_KEY` |
| Help & support | Prompt | `support-prompt.md` | `graine.helpPublishableKey` · `GRAINE_HELP_PUBLISHABLE_KEY` |

All three: **Who is the user?** = **User ID**, memory on, Allowed domains `app://`, languages English (`en`) and Hindi
(`hi`). The consultation agent: users may book, ring again after 10 minutes, at most 3 rings a day, quiet hours
22:00–07:00. The keys go in `kmp/local.properties` (Android) and `kmp/iosApp/Config.xcconfig` (iOS), as in
[section 4](#4-kotlin-multiplatform-on-android-and-the-ios-simulator); build and run the same way.

**Walk through it** (about 15 minutes; a real phone for rings):

| Step | Do | What happens |
|---|---|---|
| Start | Sign-in screen → **The full journey** → **Start** | A new user on this phone: welcome, then the profile |
| Profile | Name, gender, date of birth, weight, height, goal, diet → **Continue** | The user is identified (`user_id`) and the profile reaches every agent as variables |
| Language | English, हिंदी or Hinglish | The agents start each chat and call in it |
| Permissions | **Allow microphone**, **Allow notifications** (or Not now) | The phone's own questions |
| First call | **Start now** — or **Choose a time**: a day, one of four times, **Confirm** | The consultation calls now, or rings at that time (a real phone, credentials Verified) |
| The call | Answer; talk through routine, food, allergies, challenges, activity | The app's call screen: the timer, mute, speaker, end, and the agent's current question |
| Couldn't connect | Decline the ring, or end the call early | **We couldn't connect** — Call me now, Choose another time, Continue in chat (the same questions, in the chat) |
| The plan | After the call | The progress screen; the coach's chat connects and the coach builds the week — then **Your plan is ready** in the chat, with the card → **My week** |
| My week | A day tab, an item | Why it fits, ingredients, swaps → **Use selected swap**; the coach is told |
| Check-ins | Wait for a meal reminder (or Today → **Simulate reminder** with the testing tools) | The chat opens and the coach asks how that meal went; "I didn't have paneer" → a swap for tomorrow |
| Today, Progress | The sidebar | Done today, water, streak, up next; completion, the weight trend, the weekly 1–5 |
| Help & support | The sidebar | The support agent's chat |
| Privacy | Account → **Download my data**, **Delete account** | One JSON file to the share sheet; everything forgotten and erased |

**The page guide**, when it is on for the coach (Embed & Widgets → Page guide → **In your apps**): in the coach's chat,
*"Show me what's left today"* opens **Today** and points at the next item; *"I had my breakfast"* ticks it; *"What's on
Saturday?"* opens **My plan** on Saturday; *"My weight is 63 and a half today"* types it on **Progress**. Sharing the plan,
**Download my data**, **Delete account** and **Log out** stay the person's own taps.

**Without the agents** (a debug build, or Account → **Testing tools**): on the progress screen, **Load sample plan**
stands in for the coach (the pack's sample week); on Today, **Simulate reminder** opens the next check-in.

**If it goes wrong**

- **"The first-call agent is not set up"** — its key is empty in this build, or the app was not rebuilt.
- **The plan never arrives** — the coach's actions were imported but not saved, or its prompt lacks the part for
  `consultation_finished`. The progress screen offers **Ask again** and **Go to the chat** after 90 seconds.
- **"Choose a time" has no times, or says booking is off** — the consultation agent does not let users book, the
  workspace has no in-app calling credentials for this app, or its calling window misses every time the picker offers.
- **The coach forgets the user** — **Who is the user?** is not **User ID** on that agent, or the user is past
  Devices per user.

