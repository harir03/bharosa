<!-- Slide number: 1 -->
![Concept screen: Bharosa finds and fixes switched-off WhatsApp notifications with zero cloud calls](phone_fix11)
![Concept screen: Bharosa opened from the assistant button over the home screen](phone_system10)
iQOO BUILDERS CUP – INDIA EDITION  ·  SMART LIVING TRACK
Bharosa
The phone that fixes itself when an elder asks. Offline, in Telugu, Hindi or English.
Fixes the phone itself
Works in airplane mode
Built for OriginOS
Team [Team name]  ·  [Member 1], [Member 2], [Member 3]

### Notes:
Bharosa means trust. It is a voice agent built into the phone for elders and first-time smartphone users. They say what is wrong in Telugu, Hindi or English, and the phone works out why and fixes itself, with no internet. It also handles everyday tasks. Screens shown are concept designs, not photos of a real device.

<!-- Slide number: 2 -->
A small phone problem shouldn't mean waiting for family
![Four stacked settings screens, from Settings to Apps to WhatsApp to Notifications](maze)
149 million
347 million
Indians aged 60 and over in 2022
projected by 2050 (20.8% of India)
The fix is buried
![preencoded.png](icon17)
When messages stop or data won't connect, the fix is a setting several screens deep, in English menus.
Daily tasks take many apps
![preencoded.png](icon20)
A medicine alarm, a doctor's appointment or the route to a hospital means several apps and steps.
Help pages only explain
![preencoded.png](icon23)
Help pages and chatbots say where to tap, mostly in English, and need the internet, which is often what's broken.
One fix, four screens deep: Settings › Apps › WhatsApp › Notifications
Source: UNFPA India Ageing Report 2023.
2

### Notes:
The 149 million and 347 million figures are from UNFPA's India Ageing Report 2023. Everything else on this slide describes the everyday problem.

<!-- Slide number: 3 -->
Built for one person: the elder holding their first smartphone
Three moments in her week
![Illustration of an older woman with glasses](avatar)
“My WhatsApp messages stopped coming.”
MONDAY
She waits for her son's call to find the switch that turned off.
“Did I take my BP tablet?”
EVERY NIGHT
Lakshmi, 67
She has no reminder, because setting a repeating alarm in English menus is hard.
ILLUSTRATIVE PERSONA
Retired teacher in Vijayawada. Speaks Telugu, reads little English. Her son lives in Bengaluru and fixes her phone on video calls.
“When is my eye doctor?”
FRIDAY
The appointment is on a paper slip, not on the phone.
3

### Notes:
Lakshmi is an illustrative persona, not a real user. The same need applies to first-time users in small towns and anyone who cannot read English menus.

<!-- Slide number: 4 -->
Fix first: it repairs the phone itself, then does daily tasks
![Concept screen: Bharosa asks for a spoken yes before deleting old videos](phone_confirm63)
Last edition's phone agents tapped through apps or changed a setting the user named. Bharosa works out why the phone broke, and fixes it.
FIX  ·  THE CORE JOB
DO  ·  SECOND
![preencoded.png](icon52)
![preencoded.png](icon47)
Finds why it broke and fixes it
Everyday tasks
Messages stopped: notifications, battery optimisation, data saver
No internet: airplane mode, mobile data, network mode
Can't hear calls: volume, Do Not Disturb
Phone full: finds old videos, asks before deleting
Daily medicine alarm
Doctor's visit in the calendar
Route to the hospital
Spoken yes before it sends, pays or deletes
Every change can be undone
Works with no internet
![preencoded.png](icon57)
![preencoded.png](icon59)
![preencoded.png](icon61)
4

### Notes:
Fix is the core job. Voice agents that tap through apps already exist (Sahayak, PhoneOS AI, Kairo), and none of last edition's entries diagnosed and repaired the phone itself. Do mode is second: alarms, calendar and routes. Anything that sends, pays, deletes or could lose data waits for a spoken yes, and every change is logged so it can be undone.

<!-- Slide number: 5 -->
Where it lives: on the phone, ready to build into OriginOS
![Concept screen: Bharosa opens as a built-in panel over the home screen](phone_system64)
THE PITCH
WORKS TODAY
Recipes vivo's own agent can call
A normal Android app, fully offline
Every recipe is also published as an Android AppFunction
vivo's Blue Heart agent platform already accepts AppFunctions in China
So vivo could ship the recipe library as a system feature, without a rebuild
Opened from the side key as the default assistant
Set as the phone's default digital assistant, plus a home-screen tile
Intents and Settings panels for alarms, calendar, maps and fixes
Secure-settings permission granted once over adb on the demo phone
Accessibility taps only where no Android API exists
Why not the Play Store?
![preencoded.png](icon74)
Google Play does not allow an AI that plans and acts through accessibility on its own. Bharosa's model only picks a tested recipe, the shape Play allows, and built-in access through AppFunctions avoids the problem altogether. Untested: side-key access and AppFunction support in India's OriginOS.
5

### Notes:
What we say on stage: Bharosa works as an app today. Every recipe is also an AppFunction, the same standard vivo's own agent platform already accepts, so vivo could ship Bharosa's recipe library as a system feature without rebuilding it. We do not claim that iQOO or vivo has agreed to anything. Proven: vivo's Blue Heart Intelligent Open Platform takes outside tools, including Google AppFunctions, for Blue Heart Small V in China, and its docs call AppFunction the recommended path for Android 17 and later. Assumed: that iQOO 16 phones in India run an agent that calls third-party AppFunctions (India's OriginOS uses Gemini for its assistant), and that OriginOS India lets the side key open a non-Jovi, non-Gemini assistant. A true system app would need vivo's platform signing keys, which outside teams cannot get. On the demo phone, WRITE_SECURE_SETTINGS is granted over adb, and a sideloaded app needs 'Allow restricted settings' before accessibility can be turned on.

<!-- Slide number: 6 -->
How it works: listen, plan, act, check and speak, all on the phone
ON THE PHONE  ·  NOTHING LEAVES THE DEVICE
![preencoded.png](icon94)
![preencoded.png](icon95)
![preencoded.png](icon96)
![preencoded.png](icon97)
![preencoded.png](icon98)
1  Listen
2  Plan
3  Act
4  Check
5  Speak
IndicConformer speech recognition for Telugu and Hindi, on the CPU
Gemma 4 E2B on the phone turns the request into a tested recipe and its details
Intents and settings first; where it may not press, it points at the button and says the step
Reads the setting or screen again to confirm; asks a spoken yes for risky steps; logs undo
Text to speech and large captions narrate every step
Recipes first, model second
Screen read as text
Re-plan on surprise
![preencoded.png](icon99)
![preencoded.png](icon102)
![preencoded.png](icon105)
The model only picks one of 20 tested recipes and fills its details, about 20 to 40 tokens. It never drives the phone freely.
When it has to tap, the accessibility tree gives labels and buttons as text, far lighter than screenshots for a vision model.
If a screen is not what the recipe expects, Bharosa finds buttons by label and plans again, or stops and says so.
6

### Notes:
Recipes come first and the model second. The model reads the transcript and returns a recipe name and slots as JSON from a fixed list, about 20 to 40 output tokens. That keeps answers fast, keeps heat down and keeps Bharosa inside Google Play's rule against AI that plans and acts through accessibility on its own. Executors then run the recipe in this order: Android intents and Settings panels, settings writes, AppFunctions of other apps, and accessibility taps only where no API exists, with a screen check after each tap. Where Bharosa may not press a button, it rings it in yellow, draws an arrow to it and says the step aloud, then checks the screen changed (guided mode).

<!-- Slide number: 7 -->
Tech stack and how it plugs into the phone
Way in
Side key*
Home-screen tile
Floating mic
Bharosa as default digital assistant
Big, one tap
Always in reach
Hear and speak
Speech in
Telugu model*
Speech out
Silero VAD, then IndicConformer via sherpa-onnx, on the CPU
600M file; quality with elders untested
Android TTS in Telugu and Hindi; Piper fallback
Understand
Planner
Plan B
Output
Gemma 4 E2B, LiteRT-LM, GPU then CPU
Keyword matcher, then big buttons
Recipe name and slots as JSON, 20 to 40 tokens
Check and do
Risk gate
1  Intents
2  Settings writes
3  AppFunctions
4  Accessibility
Spoken yes for send, pay, delete, call, share
Alarm, calendar, maps, Settings panels
Secure settings, granted over adb
Other apps' functions
Presses, or shows you where
Built in and measured
AppFunctions out
On-screen meter
HackTracker
Every recipe callable by vivo's agent*
Time per stage, battery, °C, RAM
iQOO's own logs, side by side
iQOO 16 hardware
Snapdragon 8 Elite Extreme Gen 6*
Memory
GPU for the model, CPU for speech, no public LLM numbers yet
About 2 to 3 GB, only while listening
* Assumed or untested: side-key access and AppFunction support in India's OriginOS, Telugu speech quality, and model speed on the iQOO 16 chip.
7

### Notes:
Bharosa is a normal Kotlin Android app that runs fully offline. Proven: the Android assistant role API, IndicConformer running on Android through sherpa-onnx (Hindi: 14.2% word error on a small FLEURS test, one sentence decoded in 236 ms on a phone CPU), the Android intents, settings and AppFunctions APIs, and Gemma 4 E2B (Apache-2.0) running through LiteRT-LM on phone GPUs in Google's own published numbers; we have not run it on a phone ourselves yet. Assumed or untested: whether OriginOS India lets the side key open Bharosa; Telugu accuracy (the 120M Telugu model scored 45% word error on field clips, so we use the 600M file and will test it with elderly speakers before quoting a number); and speed on the iQOO 16's new chip. LiteRT-LM tries the GPU first and falls back to the CPU with the same model file, and if no model loads, the keyword matcher still picks the recipe. Utterances are capped at about 10 seconds to keep speech memory near 350 MB.

<!-- Slide number: 8 -->
On-device performance: reference numbers and our targets
PUBLIC NUMBERS ON LAST YEAR'S SNAPDRAGON CHIP
0
< 1 s
Speech in
IndicConformer, Hindi, phone CPU
236 ms a sentence
cloud calls, every request
to hear the request
Planner
Gemma 4 E2B on the GPU
52 tokens/s
Plan B
Keyword matcher, no model
always ships
< 1 s
1 to 5 s
Heat
8B model on the iQOO 15, 34.6 → 47.5 °C
11.8 → 5.3 tokens/s
to pick the recipe
to carry it out
Small models with short answers stay fast; big ones slow as the phone heats.
OUR TARGETS ON THE iQOO 16, NOT RESULTS YET
Model loads when the mic opens and unloads after 60 s idle
GPU for the model, CPU for speech; nothing runs with the mic closed
We run 20 tasks back to back and show the battery and peak heat
Our meter on the phone shows each stage's time, battery and temperature, beside HackTracker.
8

### Notes:
60 of the 100 finale points depend on how Bharosa runs on the iQOO 16: working on the phone 30, AI and phone use 20, HackTracker 10. Sources for the left-hand numbers: IndicConformer Hindi decode of 236 ms on a OnePlus CPU (community pack); Gemma 4 E2B at 52 tokens per second and 0.3 s to first token on the GPU of a Galaxy S26 Ultra (Google's LiteRT-LM page); MeshAI's 8B model slowing from 11.8 to 5.3 tokens per second as an iQOO 15 heated from 34.6 to 47.5 °C. The iQOO 16 uses the newer Snapdragon 8 Elite Extreme Gen 6, which has no public LLM numbers yet, so these are our floor, not a claim. The four numbers on the right are targets. Before the demo we will run 20 tasks back to back and quote the battery and peak temperature from our own log.

<!-- Slide number: 9 -->
The demo: a judge breaks the phone, Bharosa fixes it offline
![Concept screen of the Fix demo](phone_fix209)
![Concept screen of the Do demo](phone_do210)
ACT 1  ·  FIX
ACT 2  ·  DO
A judge breaks it
One Telugu sentence
Airplane mode on for the whole demo
A judge picks a fault: notifications off, data saver, Do Not Disturb or volume muted
They say what's wrong, in their own words
Bharosa checks the likely causes aloud and fixes the right one
Target: under a minute
A judge says in Telugu: “Remind me to take my BP tablet at 8 every night and add my eye doctor on Friday”
Bharosa sets a daily 8 PM alarm
It adds Friday's appointment to the calendar
It reads both back for a yes
Big screen: each step, a live timer, cloud calls 0, tokens/s and phone temperature.
9

### Notes:
The judge breaks the phone, so the audience knows nothing is staged. A big screen beside the stage mirrors the step log: what Bharosa detected, what it changed, the time taken, a cloud-call counter that stays at zero, the model speed and the phone temperature. HackTracker records battery and heat independently. 'Under a minute' is our target, not a measured result yet. The demo uses test accounts and sample data only.

<!-- Slide number: 10 -->
Why it has to run on the phone
![preencoded.png](icon222)
![preencoded.png](icon226)
![preencoded.png](icon230)
It works when the internet is the problem
Private screens stay private
Repair needs the phone's own settings
Data saver, airplane mode or the wrong network is often the fault. Speech, planning and voice all run offline.
Bharosa reads screens with contacts and messages on them. None of it is uploaded, and it never acts inside banking apps.
It works through the phone's own settings, assistant role and apps. A website or a chatbot cannot.
Why not just Gemini?
Gemini's new app automation on Pixel 10 and Galaxy S26 relies on the cloud, drives apps for you, and is a preview in the US and Korea only. Bharosa runs with no internet, speaks Telugu and Hindi, and repairs the phone itself.
10

### Notes:
These three reasons are why the phone is central, as the track asks. On 'why not Gemini': Google added UI automation for Gemini on the Galaxy S26 and Pixel 10 in February 2026. Our difference is offline use, Telugu and Hindi voice, and repairing the phone itself rather than only driving apps. Android 16 already hides sensitive screens such as banking from accessibility services, and Bharosa never acts on them.

<!-- Slide number: 11 -->
What's new: it diagnoses and repairs the phone, offline

|  | Help pages and chatbots | General phone agents e.g. Gemini, Sahayak, PhoneOS AI | Elder helpers e.g. Kairo, AASRA | Bharosa |
| --- | --- | --- | --- | --- |
| Does the task itself | No | Yes | Some | Yes |
| Works out why it broke and fixes it | Explains | Not the focus | Changes a setting you name | Yes, core job |
| Works with no internet | No | Mostly no | Varies | Yes |
| Voice in Telugu and Hindi | Some | Varies | Some | Yes |
| Built into the phone | No | Gemini only | No | Ready, as AppFunctions |
| Spoken yes for risky steps, undo | Not needed | Varies | Varies | Yes |

Our assessment of typical tools in each group, from public write-ups.
Last edition, PhoneOS AI drove apps through intents and Kairo changed settings an elder named. Bharosa asks why the phone broke, checks the likely causes, and fixes the right one.
![preencoded.png](icon237)
11

### Notes:
The comparison is our own assessment of typical tools in each group, based on public write-ups, not a test of each product. PhoneOS AI placed third in Bengaluru last edition; Kairo and AASRA did not place. Sahayak is from Google DeepMind Bangalore, at about 2.3 seconds per step.

<!-- Slide number: 12 -->
Impact: independence for elders, fewer service visits for iQOO
Elders
HOW IT CREATES VALUE
![preencoded.png](icon240)
Fix small phone problems and handle daily tasks without waiting for family or visiting a service centre.
A system feature that sets the phone apart
For India's 149 million people over 60 and the families who buy their phones.
 
Lower support costs
Common problems fixed on the phone, before a call or a visit.
 
Licence the agent and recipes
For other models and support apps, for example a fee per active device.
Families
![preencoded.png](icon244)
Fewer “can you fix my phone” calls, and a parent who keeps their medicine reminders and appointments.
iQOO and vivo
Our hypothesis. We plan to try it with a few elders in Round 2 and track fixes without help and time to fix.
![preencoded.png](icon248)
Each fix is a support call or service-centre visit avoided, and a reason families buy the same phone for their parents.
12

### Notes:
The value to iQOO and vivo is a hypothesis, not validated. Ship it as a system feature, or license the agent and recipe library. Testing with elders before 20 December is planned only if the team can arrange it.

<!-- Slide number: 13 -->
Feasibility: a narrow first version, tuned on the iQOO 16
16 TO 20 DEC
26 TO 27 DEC
AFTER THE CUP
Round 2 prototype
Finale build
Toward OriginOS
5 fixes and 5 tasks end to end. Test Gemma 4 E2B on 30 Telugu and Hindi requests, and Telugu speech with elderly speakers.
Tune to the iQOO 16 and its Settings screens. 10 fixes and 10 tasks, 20-task battery and heat run, big-screen readout.
Offer the recipe library to vivo as AppFunctions. Add Tamil, Kannada and Marathi. Pilot with senior groups.
Risks we plan for
Telugu speech is untested
The iQOO 16 chip is new
Play and Android rules
A wrong step
![preencoded.png](icon266)
![preencoded.png](icon270)
![preencoded.png](icon274)
![preencoded.png](icon278)
Use the 600M Telugu model and test it with elders before quoting a number.
LiteRT-LM falls back from GPU to CPU, and the keyword matcher always ships.
The model only picks tested recipes; adb grants on the demo phone.
Screen checked after each tap, and a spoken yes before risky ones.
13

### Notes:
Version one is deliberately narrow: ten phone problems and ten everyday tasks, each a tested recipe. Risks: Telugu speech accuracy is unproven (the small Telugu model scored 45% word error on field clips); the iQOO 16 chip has no public LLM numbers, so the model runs on the GPU with a CPU fallback and the keyword matcher behind it; Google Play bans AI that acts through accessibility on its own, Android 17 Advanced Protection switches such apps off, and Android 16 lets banking screens hide from them, so Bharosa opens banking apps and stops. A sideloaded app needs 'Allow restricted settings' before accessibility can be turned on. The finale phone is handed over only at check-in, so tuning to its screens is planned for the 30-hour build.

<!-- Slide number: 14 -->
The team
![preencoded.png](icon282)
![preencoded.png](icon287)
![preencoded.png](icon292)
[Member 1 name]
[Member 2 name]
[Member 3 name]
[Role, e.g. Team lead and Android]
[Role, e.g. On-device AI]
[Role, e.g. Speech and design]
[College or company, one line on skills]
[College or company, one line on skills]
[College or company, one line on skills]
Bharosa means trust.
Say what's wrong, in your own language, and the phone fixes itself.
[Team name]  ·  [Contact email]
14

### Notes:
Fill in team names, roles and contact before uploading.
