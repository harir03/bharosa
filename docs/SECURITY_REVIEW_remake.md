# Security and privacy review: the remake (build/remake)

Date: 20 Dec. Scope: `git diff edefbba..ba8854e` (new Compose screens, ways in, assistant
sheet, widget, read-aloud, trusted people, screen check, onboarding guide), and how it
meets the existing code. Reviewed by reading the code; the app parts are phone-only and
were not run on a phone here.

Threat model: Bharosa is an accessibility-service helper for older people. Attackers
are (1) other apps on the phone sending intents, (2) messages, web pages and posts shown
on screen or shared in (prompt injection into the model, words read aloud), (3) anyone
near the phone or on a call hearing what Bharosa says. Assets: OTPs, PINs, passwords,
bank and card details, private messages, and the person's yes.

Severity: High = a code or bank detail can leave the phone or be said aloud with no
mistake by the person; Medium = needs a likely mistake or timing, or exposes private data
locally; Low = defence in depth.

## Fixed in this review

| # | Severity | Finding | Fix |
|---|----------|---------|-----|
| S1 | High | "Read this" read the screen of any app behind Bharosa aloud, including bank and payment apps (balance, account number) and card or Aadhaar screens; only password boxes were refused. The screen tour already refuses these screens, so this was a new path around the same rule. The code hiding missed common forms: `G-482913`, `OTP:482913`, `482 913`, `482-913`. Scenario: a caller on speakerphone says "ask your app to read this" while the OTP SMS or the bank app is open. | `core/notify/ReadAloud.kt`: `hideCodes` now hides any 4 to 8 digit run whatever sits next to it, and 3+3 split codes, once the text talks of a code; new `screenMayBeRead`. `core/read/Reader.kt`: `ReadWords.screenRefusal` (the tour's own MONEY_APP / PRIVATE lines, three languages). Wired in `ui2/app/Session.kt onReadAsk` and `MainActivity.onReadAsk`. |
| S2 | Medium | A spoken yes could be injected by Bharosa's own voice. With "Read my messages aloud" on, a WhatsApp or SMS from anyone ("yes, do it") was read out while a mic was listening for the person's yes, or for "Do it" in a step task that presses buttons in other apps. The same for a shared text sent to the exported Read aloud alias while Bharosa waited for a yes. | New `core/voice/MicGate.kt` (open/close per mic, 20 s safety timeout). Opened by `Ear` (Voice.kt), `AutoSpeechIn` (voice/Voices.kt) and `access/StepRunner.listen`. `notify/MessageReader` drops messages while any mic listens. `Session.handle` ignores shared text and pictures while a yes is awaited; `readAloud` in both screens skips while a mic listens or a yes is awaited. |
| S3 | Medium | Shared pictures: any app could send Share with a `file://` address (Bharosa's own private files: step log, trusted list) or a `content://` address of a provider Bharosa reads with its own permissions (contacts). Bharosa read the bytes, and "Ask Ravi" then copied them into the public gallery (Pictures/Bharosa) and attached them to WhatsApp. | New `core/entry/SharedUri.kt`: only another app's `content://` address, never Bharosa's own authority or the contacts, calendar, SMS, call log or settings providers. Checked in `ui2/app/EntryIntents.parse`, `Session.onShared`, `MainActivity.onShared`. `trusted/AskTrusted.open` attaches only bytes that are a JPEG, PNG, WebP or HEIC (`AiCheck.isImage`, now public). |
| S4 | Medium | The onboarding guide may point at Allow in Android's permission dialog. It stays armed up to 90 s and waits on Bharosa's own screen first, so a permission dialog of another app shown in that time would get "Tap Allow" said and pointed at. | `core/setup/PermissionGuides.dialog` now sets `mustShow = [app name]`: the pointer only appears on a dialog that names Bharosa. The guide still never presses (only the tap job presses, and it never gets the dialog flag). |
| S5 | Medium | The message prepared for a trusted person quotes the checked message; its code hiding used a shorter word list (no "login", "do not share", "MPIN") and missed split codes. | `core/trusted/Trusted.kt TrustedMessage.quote` uses the same code words and hiding as read-aloud; a 10-digit phone number is kept so family can look the scammer's number up. |
| S6 | Medium (privacy) | A checked photo saved for WhatsApp stayed in the public gallery (Pictures/Bharosa) for a day, and was removed only when the person asked someone again; gallery backup apps could copy it. | `AskTrusted.cleanup` removes those pictures after 30 minutes, called before each new one and whenever a Bharosa screen comes back (`Session.resumed`, `MainActivity.onResume`). |
| S7 | Low | Messages an app marks "never on the lock screen" (VISIBILITY_SECRET) were read aloud on a locked phone. | `MessageReader.onNotificationPosted` skips them while the phone is locked. |

Tests: `core/src/test/kotlin/app/bharosa/core/security/SecurityReviewTest.kt` (9 tests:
code forms, read-this refusals in three languages, trusted quote, shared addresses,
picture bytes, mic gate, permission pointer). `PermissionGuidesTest` updated (the dialog
now names Bharosa). Check: `gradle -q :core:test :appcheck:compileKotlin :composecheck:compileKotlin`
passes, 783 core tests, 0 failures.

## Checked and found sound

- **Entry token** (`Entry.kt`): words said in the assistant sheet and the screen it read
  are taken only with a per-process random token, so another app cannot put words in
  Bharosa's mouth, fake a screen for the scam check, or answer a waiting yes. A widget
  shortcut is one of three fixed sentences and never answers a yes (`Session.handle`).
  `ACTION_ASSIST`/`VOICE_COMMAND`/listen extras from any app only open the mic.
- **Widget** PendingIntents are explicit and `FLAG_IMMUTABLE`; tile, accessibility,
  notification listener and voice-interaction services are bound only by the system
  permission each declares.
- **Recognition service** (`assist/BharosaRecognition`, exported for the assistant role):
  Android's RecognitionService base checks the caller holds RECORD_AUDIO before
  `onStartListening`; Bharosa only forwards to the phone's recognizer and keeps nothing.
- **Accessibility**: `Guard.refuse` still refuses locked phone, own app, installer, system
  UI, password/PIN fields and OTP/card/account labels; the permission-dialog exception is
  only for the guide (points, never presses; `Finder.find` with `whole` labels so "Allow"
  never matches "Allow all the time"). Overlays are `TYPE_ACCESSIBILITY_OVERLAY` /
  `FLAG_NOT_TOUCHABLE`. Risky labels (pay, send, delete, install, sign in, share, call...)
  are never pressed. Step tasks need "Do it" per press.
- **Screenshots** (`access/ScreenCheck.kt`): only when Guard allows the screen and it is not
  a money app; marks hidden first; JPEG in memory, bitmap recycled; the cloud AI never gets
  it (`allowCloudImage = false` from every caller) and never gets the screen's words.
- **Prompt injection**: the scam prompt fences the message and asks to ignore
  instructions in it; the model's output is parsed to one enum (`ScamPrompt.parse`,
  `ScreenImagePrompt.parse`) and can only raise a warning (`ScamCheck.withModel`), never
  lower the checklist's verdict or trigger an action. Recipe picks still go through Risk
  and the spoken or tapped yes.
- **Trusted people**: only prepared; WhatsApp/SMS opens with the text and the person
  presses Send. The step-log line names the relation and the person, never the message.
- **Logs**: new step-log lines carry readouts, counts and package names, not message text,
  codes or screen words (scam and AI checks log `readout` only).
- **Backup**: `allowBackup="false"` plus data extraction rules excluding every domain;
  no FileProvider and no URI grants except the MediaStore picture handed to WhatsApp.
  (20 Dec, later: see "Recordings and screenshots for a trusted person" below.)

## Open (not fixed here; for Hari to decide)

| # | Severity | Finding | Suggested change |
|---|----------|---------|------------------|
| O1 | Medium (pre-existing) | With the cloud AI on, step tasks (`access/StepRunner.kt:90-98`) and the screen tour (`access/ExplainRunner.kt:67-73`) send another app's visible screen words (a WhatsApp chat, a web page) over the internet. OTP/password pages are refused first, but ordinary private chats are not. The manifest comment says only that the scam check never uses the cloud. | Either keep these on the phone model only (as ScreenCheck does: `m !is CloudEngine`), or say on the cloud switch that screen words of other apps go to it. Product decision. |
| O2 | Low | Any foreground app can send text to the exported Read aloud alias and have it spoken in Bharosa's trusted voice ("Bharosa says the bank needs your PIN"). Read-aloud has no lead-in saying the words are someone else's. | Start each shared read with "Reading the text you shared:" in three languages (needs native check). |
| O3 | Low | "Read my messages aloud" reads WhatsApp and SMS messages on a locked phone to anyone nearby, ignoring the person's "hide sensitive content on lock screen" setting (only VISIBILITY_SECRET is now respected). | Hari to choose: read only "a message from Ravi" while locked, or keep as is (the person turned it on). |
| O4 | Low | The assistant sheet's privacy flag (`core/entry/AssistScreen.read`) marks only password boxes and assist-blocked views; its screenshot of an OTP or bank screen is kept in memory for 2 minutes and may go to Gemma on the phone (never to the cloud). | Apply `Guard.private` labels and the money-app list there too before keeping the screenshot. |
| O5 | Low | The Gemma model and embedding files are accepted by size only (`core/setup/SetupItems.kt:231`, `embed/EmbedEngine.dir`); a tampered file can only change picks, which still need a yes, but a pinned SHA-256 would close it. | Pin the expected SHA-256 for the download. |
| O6 | Info | `app.bharosa.MainActivity` stays exported in the Compose build with no filters (`app/src/compose/AndroidManifest.xml:22`); it applies the same token and URI rules, so nothing extra is reachable. `Session.onIntent` (`ui2/app/Session.kt:208`) is unused. Duplicate `READ_CONTACTS` in the main manifest (lines 34 and 44) is harmless. | Clean-up only. |
| O7 | Info | Step-log lines "Ignored while busy" hold the sentence the person said, as the existing "Heard" lines do. | Fine under the current log rule; listed for completeness. |

## Recordings and screenshots for a trusted person (added 20 Dec, after this review)

- **Shared audio and video** go through the same `SharedUri` rule as pictures (only another
  app's `content://`), in `EntryIntents.parse`, `Session.readRecording` and `MainActivity.onShared`;
  ignored while a yes is awaited (S2). Bharosa never judges the sound; it says so.
- **New provider** `trusted/AskFileProvider` (authority `app.bharosa.askfiles`): not exported,
  `grantUriPermissions`, read-only, serves only names core `AskFiles.valid` made from
  `cache/ask` (no paths, no other files), name and size only in `query`. Files are deleted
  after 30 min (recordings) or 15 min (screenshots) on each new file and whenever a Bharosa
  screen comes back (`AskTrusted.cleanup`). Its authority starts with Bharosa's package, so
  `SharedUri` refuses it as a shared address.
- **Only recordings are attached**: the copy must sniff as audio/video (`RecordingCheck.isRecording`,
  never a HEIC/AVIF picture), be read whole, and be at most 64 MB.
- **Screenshots** are kept only where `ScreenPicture.mayAttach` allows: Guard refuses nothing,
  not a money app, the words were read, and they show no code words, no card/account/password
  words and no 4 to 8 digit number (in doubt: words only). In memory 15 min (`ScreenPicture.Kept`);
  a screenshot is now also taken on such screens without a model that can see, for this ask only.
- The person always presses Send (WhatsApp, the messages app or the share menu).

