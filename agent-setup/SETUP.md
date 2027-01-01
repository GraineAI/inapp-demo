# Recreate a demo agent in 10 minutes

One folder per use case — pick the one closest to your business; the steps are the same for each:

| Folder | Agent | The person is identified by |
|---|---|---|
| `health-coach/` (default) | Asha, care coach | `patient_id` |
| `banking-support/` | Kabir, account assistant | `customer_id` |
| `retail-shopping/` | Tara, store assistant | `shopper_id` |

Each folder has `prompt.md` (the agent's instructions), `actions.json` (what the agent may do in the app),
`components.json` (the cards it can show) and `settings.md` (every setting and its value) for the **main**
agent, and `help-prompt.md` and `help-settings.md` for the **help** agent — the second agent the apps use on
their Help screen. The apps read
the matching file in `../usecases/`; the names here must stay identical to it.

`health-coach/journey/` sets up the three agents of the Kotlin Multiplatform app's **Journey** (onboarding, a first
consultation call, a plan the coach builds through the app's actions, check-ins): its `README.md` has every setting,
`coach-agent.md` the coach's settings and prompt, `consultation-flow.json` the first call's flow to import, and the
action files. `node scripts/build-agent-setup.mjs` writes the flow file from the pack.

## 1. Create the agent — 2 minutes
1. Dashboard → **Agents → New agent**. Name it exactly as `settings.md` says (for example **Asha**).
2. **Prompt**: paste everything below the line in `prompt.md`. Set the **Welcome message** from
   `settings.md`.
3. **Custom Variables**: add the defaults listed in `settings.md` (including `who_called` = `customer`
   and an empty `call_reason`, which the platform fills in on calls).
4. Pick any voice in **Voice Settings**. Under **Calling Window**, allow 08:00–21:00.

## 2. Embed & Widgets — 3 minutes
1. **Agent → Embed & Widgets**. If the agent has no in-app set-up yet, create it.
2. **Install & domains → Allowed domains**: add `app://`. Without it every request from a mobile app is
   refused. For the website demo add `localhost` (it runs on your machine), and your site's domain when
   you host it.
3. **What visitors get**: **Call and chat**.
4. Copy the **publishable key** (`pk_live_…`). You will paste it into the apps.
5. **App actions → Import from JSON**: choose `actions.json`, then **Save**. Saving is what gives the
   agent its actions; an import that is not saved changes nothing.
6. **Components**: create the three components in `components.json`. For each: *New component* → the
   template named by `kind` (Quick actions, Product list, Calendar slots, Lead form) → fill in the title,
   items or slots exactly as in the file → **Tool name** = `toolName` → **When they tap** as in `onSelect`
   (*Open a screen* with the path, or leave *Tell the agent*) → **Look & feel** as in `style` → Save.
   Make sure all three are selected for this agent. The prompt already names them.

## 3. Memory — 1 minute
**Agent → Memory → Settings** (the same page as Embed & Widgets → **Users & memory**):
- **Remembers users across chats and calls**: on.
- **Who is the user?** → **Custom field** → the field from `settings.md` (`patient_id`, `customer_id` or
  `shopper_id`). The apps identify the user with that field and with the same id under `user_id`, so **User ID**
  works too; with any other field nobody is recognised and nothing is remembered. Keep it once real users are
  on it: a new field starts new people. Phone calls are recognised by the caller's number, so the app user and
  the caller are one person only with **Phone number** here (and an app that identifies people by their number).
- **Devices per user**: 2 — so the same person can use the website and a phone (or two phones); a third
  device still works, without that person's memory. **Shared with**: this agent only. **Keep memories for**:
  365 days.
- **What to remember — and what never to**: paste the text block from `settings.md` (at most 1,000
  characters; it replaces the default rules). Contact details, ID and card numbers, passwords and codes,
  dates of birth, and medical conditions, prescriptions and diagnoses are removed before anything is saved,
  whatever the rules say.
- **The prompt** from step 1 already has the lines that make the agent use what it remembers: its **Memory**
  section (the preferred language, a fact confirmed instead of asked again, a follow-up on what was agreed).
  Memory gives the agent facts, placed after its prompt at the start of each chat, Talk or call; the prompt
  decides what it does with them. For a flow agent, put those lines in the flow's **Agent information**
  (every node reads it, and the memory goes there too), and node-specific ones in that node.

## 4. Calls & scheduling — 1 minute
**Agent → Calls & scheduling**: the agent may book **on**, users may book **on** (the app's booking sheet —
for example *Schedule a consultation call* — needs it), limits 3 · 14 · 5,
**Name on the incoming call** exactly as in `settings.md` (for example **Asha · Graine Care**), ring
45 s, ring again after 10 min, 3 rings per day, **quiet hours 21:00–08:00**.

## 5. In-app calling — 2 minutes (only for calls Graine rings)
**Workspace settings → In-app calling**: upload your APNs key (`.p8`, Team ID, Key ID, environment
Sandbox for development builds) for the iOS bundle ID you build, and your Firebase service-account JSON
for the Android package. Wait for **verified**. Chat, voice and calls the user places work without this.

## 6. The help agent — 3 minutes (optional)
Each app talks to two agents: the main one on Home and Chat, and a help desk on the Help screen (for example
*Billing & appointments help* beside Asha). Create the second agent in the same workspace by repeating steps
1–4 with `help-prompt.md` and `help-settings.md`: the same identifier field (one sign-in identifies the user
for both), the same `actions.json`, its own name on incoming calls. Copy its publishable key into the apps'
**help** key. Without one, the Help screen says how to add it and everything else works.

## 6b. The agent's face (Avatar) — 2 minutes (optional)
A live talking face for the main agent on voice calls in the apps and on the website. **Agent → Embed &
Widgets → Appearance → Avatar**:
- **Show a live face on calls**: on.
- **Portrait**: one person, facing the camera, head and shoulders in the frame, even light, nothing
  covering the face; PNG, JPG or WEBP up to 2 MB. A PNG with its background removed lets your own
  **Background** show behind the face. Use only a photo of someone who has agreed to be the face of the
  agent, or an image you own — the demo's fictional agents need a fictional or licensed portrait.
- **Quality**: **Standard** for the demo (smooth on any connection, quickest to appear); **High** for a
  sharper face on a good connection.
- **Save**. It applies from the next call. Avatar minutes are charged on top of the call, only while the
  face is on screen.

In the apps, turn on **Show the agent's face** on Home (iOS, Android, Kotlin Multiplatform), then **Talk** —
the face appears above the voice bar — or **Call**, where the call screen draws it. The website shows it in
the voice panel by itself. Native calls show the face only with the WebRTC module (every demo app includes
it) and a call on WebRTC.

## 6c. The page guide in your app — 1 minute (optional)
The agent shows people round the app while it talks with them: a ring on the button they asked about, with a few
words beside it; the next screen opened; an item added, or a form filled in, while they watch. It sees only what
the app marked for it, and what it taps is the app's own button. **Agent → Embed & Widgets → Page guide**, the
card **In your apps**:
- Switch it on, then tick the four boxes:
  - **Tap buttons, links and tabs**: opens the wallet, adds an item to tomorrow, freezes a card, marks a dose as
    taken, when the person asks.
  - **Type into fields**: what the agent should call them, in Profile → Preferences.
  - **Choose options, tick boxes and switches**: the best time to call, one kind of add-on.
  - **Open other screens**: "Show me my calls", from anywhere in the app.
- **Name** and **Cursor colour**, on the same page, are the name on the ring and its colour. A phone shows no
  cursor: the ring marks the place.
- **Save**. If your workspace asks an Admin to approve changes to a live agent, the guide starts once they have.
  Then close the app and open it again: it reads the agent's settings when it starts.
- **An agent you set up earlier**: copy the lines that begin *When what is on the screen is listed for you* from the
  pack's `prompt.md` (under **Using the app**) into its prompt, so that it shows instead of only describing.

With a box left off, the agent still shows where things are, scrolls, and reads out what the app lets it read.
Whatever the boxes say, some taps stay the person's own: starting a chat or a call, topping up, cancelling a call,
erasing memory, deleting an account and signing out. There the agent puts the ring on the button and asks them to
tap it.

The iPhone, Android and Kotlin Multiplatform apps have it (SDK 0.16.0 and later); the form in Profile →
Preferences is in the Kotlin Multiplatform app. Each agent has its own switch: turn it on for the help agent too
if you want it on the **Help** screen. With the agent's face on, the face makes room while something is shown. A
phone-style call covers the app, so there the agent says where things are. The website has its own switch, on the
same page ([`web/README.md`](../web/README.md#the-page-guide)).

## 7. Run an app — 1 minute
Put the publishable key into the app's configuration and start it (root `README.md`, *Run*). Sign in as
one of the fictional people, then run the QA checklist in the root README.

## 8. Your apps and your users — optional
To let only the demo apps use the agent's key, and to see what Graine proves about each build: the demo's bundle ID,
Team ID, package name and fingerprints, debug tokens for simulators and emulators, and the order to turn the
switches on are in [`YOUR-APPS-AND-USERS.md`](YOUR-APPS-AND-USERS.md). Set them up on **every** agent whose key is in an
app — the main agent, the help agent and the first-call agent each have their own.

**Verified users** use the sign-in token (JWT) method: the demo apps get each person's ID token from Graine's **demo
sign-in server**, and the demo agents check it against that server's JWKS (section 4 there). Graine enables the demo
sign-in server for its own demo workspace only; any other workspace's key is refused. It signs for whatever user id it is
given, so it is a stand-in, never a proof. Your own app proves its users with **its own** sign-in — an ID token your
identity provider signs for the person who signed in, checked against its JWKS URL — or, recommended for sensitive data,
with **server tokens** minted by your own server (section 9). See
[Secure your agent](https://www.graine.ai/docs/in-app/secure-your-agent).

## 9. Server tokens and key rotation — optional

The demo apps never carry a secret. Their user's server token comes from a server:

- **Graine's demo agents — the demo token endpoint.** `POST https://www.graine.ai/api/demo/client-token` with
  `{ "publishableKey": "<the agent's key>", "userId": "<the signed-in user>" }` answers `{ token, expires_at }`. Graine
  enables it for its own demo workspace only: the workspace's secret API key stays on Graine's server, and any other key
  is refused. If it answers `not_configured`, choose **Local minter** or **Paste a token** instead. Server tokens are
  **Off** in the demo apps until you choose one: Profile → Server token (demo). The Kotlin Multiplatform demo asks the
  endpoint for every agent it talks to, each with its own key. (Verified users already work without them — the sign-in
  token, section 8.)
- **Your own agent — your own server.** In a real app your server mints the token for the user its sign-in proved,
  with your secret API key: `POST /v2/client-tokens`, one token per agent. To try that with the demo, run
  `token-minter.mjs` (beside this file) on your computer with **your** key and choose **Local minter** (debug builds
  reach your computer over plain http), or mint one with curl and choose **Paste a token** — both for the main agent.
- **Turn it on:** Embed & Widgets → Install → Server tokens → **Report only**, then **Enforce** once What we've seen
  shows only valid tokens — on each agent. In the Kotlin Multiplatform demo, Profile → Security then shows **Server
  token: ok** for each agent that gets one, and a refused token's code (`token_required`, `token_invalid`,
  `token_expired`, `token_scope`).
- **Rotating the key:** Embed & Widgets → Install → Keys → Create a new key, update the apps' configuration, revoke the
  old key (Report only first, then Refuse it now: apps still on it get `key_revoked`). Details: kmp/README.md "Rotating
  the publishable key".
- **Website bot check:** Embed & Widgets → Install → Website bot check — for the website demo only; apps are not affected.

## Check your set-up
- **The app says the key was refused** → Allowed domains lacks `app://`, or the key is from another agent.
- **The agent says it cannot do something the app shows** → App actions were imported but not saved.
- **Memory stays empty** → Memory is off, *Who is the user?* is neither the pack's field nor User ID, or the
  person turned memory off on the sign-in screen. What is said is ready about a minute after the conversation
  ends: ask after **New conversation**, not in the same chat.
- **The agent remembers a fact but does not act on it** → the prompt's **Memory** section is missing.
- **Booking says "does not take bookings from the app"** → *Users, from your app* is off.
- **A booked call never rings** → In-app calling is not verified for this app's bundle ID / package, or
  the phone is a simulator (rings need a real device).
- **The agent describes a button but no ring appears** → Page guide → **In your apps** is off for that agent, its
  change waits for an Admin's approval, or the app was not closed and opened again since.
